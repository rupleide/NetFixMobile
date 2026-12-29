use crate::cfproxy::*;
use crate::config::*;
use crate::crypto::*;
use crate::ws::*;
use crate::{ldebug, linfo, lwarn};
use byteorder::{ByteOrder, LittleEndian};
use rand::RngCore;
use sha2::{Digest, Sha256};
use once_cell::sync::Lazy;
use std::collections::{HashMap, HashSet, VecDeque};
use std::sync::atomic::{AtomicI32, AtomicI64, Ordering};
use std::sync::Arc;
use std::time::Duration;
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpListener, TcpStream};
use tokio::sync::Mutex;
use tokio_util::sync::CancellationToken;

// ---------------------------------------------------------------------------
// Target resolution
// ---------------------------------------------------------------------------

#[derive(Clone, Copy)]
pub struct SessionInfo {
    pub id: u64,
    pub started: std::time::Instant,
    pub handshake_at: Option<std::time::Instant>,
}

tokio::task_local! {
    static SESSION: std::cell::Cell<SessionInfo>;
}

static NEXT_SESSION_ID: std::sync::atomic::AtomicU64 = std::sync::atomic::AtomicU64::new(1);

pub fn new_session() -> std::cell::Cell<SessionInfo> {
    std::cell::Cell::new(SessionInfo {
        id: NEXT_SESSION_ID.fetch_add(1, Ordering::Relaxed),
        started: std::time::Instant::now(),
        handshake_at: None,
    })
}

fn current_session() -> Option<SessionInfo> {
    SESSION.try_with(|cell| cell.get()).ok()
}

fn mark_handshake_received() -> Option<Duration> {
    SESSION
        .try_with(|cell| {
            let mut info = cell.get();
            let now = std::time::Instant::now();
            info.handshake_at = Some(now);
            cell.set(info);
            now - info.started
        })
        .ok()
}

pub fn session_tag() -> String {
    current_session()
        .map(|info| {
            let since = info.handshake_at.unwrap_or(info.started);
            format!("#{} +{}мс", info.id, since.elapsed().as_millis())
        })
        .unwrap_or_else(|| "#фон".to_string())
}

const SLOW_FIRST_REPLY_MS: u128 = 1500;
const POOL_PROBE_AFTER_IDLE_SECS: i64 = 10;
const POOL_PROBE_TIMEOUT: Duration = Duration::from_millis(500);
const MEDIA_PATH_STICKY: Duration = Duration::from_secs(600);

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
enum MediaPath {
    Direct,
    Cloudflare,
}

static MEDIA_PATHS: Lazy<parking_lot::RwLock<HashMap<i32, (MediaPath, std::time::Instant)>>> =
    Lazy::new(|| parking_lot::RwLock::new(HashMap::new()));

const DIRECT_REJECTED_HOLD: Duration = Duration::from_secs(3600);

static DIRECT_REJECTED: Lazy<parking_lot::RwLock<HashMap<i32, std::time::Instant>>> =
    Lazy::new(|| parking_lot::RwLock::new(HashMap::new()));

pub(crate) fn cf_first() -> bool {
    crate::cffront::direct_fast_fail() && TG_CF_FIRST.load(Ordering::Relaxed)
}

fn cf_failover() -> bool {
    crate::cffront::direct_fast_fail() && TG_CF_FAILOVER.load(Ordering::Relaxed)
}

fn cf_priority_active() -> bool {
    cf_first()
        && CFPROXY_PRIORITY.load(Ordering::Relaxed)
        && CFPROXY_ENABLED.load(Ordering::Relaxed)
}

fn faster_fallback() -> bool {
    TG_FASTER_FALLBACK.load(Ordering::Relaxed)
        && CFPROXY_ENABLED.load(Ordering::Relaxed)
        && !cf_dead()
}

fn direct_timeout_for(faster: bool) -> f64 {
    if faster { DIRECT_SHORT_TIMEOUT } else { crate::cffront::DIRECT_FAST_TIMEOUT }
}

fn confirmed_direct_pause_for(faster: bool, spread: f64) -> f64 {
    if faster {
        DIRECT_LONG_PAUSE + DIRECT_LONG_PAUSE_SPREAD * (spread * 2.0 - 1.0)
    } else {
        crate::cffront::DIRECT_FAST_COOLDOWN
    }
}

pub(crate) fn confirmed_direct_pause() -> f64 {
    confirmed_direct_pause_for(faster_fallback(), rand::random::<f64>())
}

fn direct_rejected(dc: i32) -> bool {
    if !cf_first() {
        return false;
    }
    DIRECT_REJECTED
        .read()
        .get(&dc)
        .map_or(false, |since| since.elapsed() < DIRECT_REJECTED_HOLD)
}

fn reject_direct(dc: i32, code: i32) {
    if !cf_first() {
        return;
    }
    let first = DIRECT_REJECTED
        .write()
        .insert(dc, std::time::Instant::now())
        .map_or(true, |since| since.elapsed() >= DIRECT_REJECTED_HOLD);
    if first {
        lwarn!(
            " DC{}: Telegram ответил {} на прямом пути, DC{} идёт через Cloudflare {} мин",
            dc,
            code,
            dc,
            DIRECT_REJECTED_HOLD.as_secs() / 60
        );
    }
}

fn avoid_direct(dc: i32) -> bool {
    if cf_dead() {
        return false;
    }
    cf_priority_active() || direct_rejected(dc)
}

pub fn forget_direct_rejections() {
    DIRECT_REJECTED.write().clear();
    CF_SILENT.lock().clear();
    *CF_DEAD.lock() = CfDeadState { failures: 0, first: None, until: None };
}

const CF_DEAD_FAILURES: u32 = 2;
const CF_DEAD_WINDOW: Duration = Duration::from_secs(60);
const CF_DEAD_HOLD: Duration = Duration::from_secs(180);
const CF_DEAD_DIRECT_TIMEOUT: f64 = 8.0;

struct CfDeadState {
    failures: u32,
    first: Option<std::time::Instant>,
    until: Option<std::time::Instant>,
}

static CF_DEAD: Lazy<parking_lot::Mutex<CfDeadState>> =
    Lazy::new(|| parking_lot::Mutex::new(CfDeadState { failures: 0, first: None, until: None }));

fn cf_dead() -> bool {
    if !cf_failover() {
        return false;
    }
    CF_DEAD.lock().until.map_or(false, |until| std::time::Instant::now() < until)
}

fn note_cf_all_failed() {
    if !cf_failover() {
        return;
    }
    let now = std::time::Instant::now();
    let mut state = CF_DEAD.lock();
    if state.until.map_or(false, |until| now < until) {
        return;
    }
    if state.first.map_or(true, |first| now.duration_since(first) > CF_DEAD_WINDOW) {
        state.failures = 0;
        state.first = Some(now);
    }
    state.failures += 1;
    if state.failures >= CF_DEAD_FAILURES {
        state.until = Some(now + CF_DEAD_HOLD);
        state.failures = 0;
        state.first = None;
        lwarn!(
            " Cloudflare не отвечает ни на одном домене, Telegram идёт напрямую {} мин",
            CF_DEAD_HOLD.as_secs() / 60
        );
    }
}

fn note_cf_alive() {
    let mut state = CF_DEAD.lock();
    state.failures = 0;
    state.first = None;
}

fn note_cf_answered() {
    let mut state = CF_DEAD.lock();
    state.failures = 0;
    state.first = None;
    if state.until.take().is_some() {
        linfo!(" Telegram снова отвечает через Cloudflare, возвращаю обычный порядок");
    }
}

const DIRECT_SHORT_TIMEOUT: f64 = 1.5;
const DIRECT_LONG_PAUSE: f64 = 3600.0;
const DIRECT_LONG_PAUSE_SPREAD: f64 = 360.0;
const EARLY_DIRECT_DELAY: Duration = Duration::from_millis(2000);

enum EarlyPick {
    Cf(RawWebSocket, String),
    Direct(RawWebSocket, String),
    Nothing,
}

async fn cf_with_early_direct(
    dc: i32,
    is_media: bool,
    skip_domain: Option<&str>,
    cancel_token: &CancellationToken,
) -> (EarlyPick, bool) {
    let direct_target = if cf_failover() && !direct_rejected(dc) {
        resolve_configured_target(dc, is_media)
    } else {
        None
    };
    let cf = cfproxy_acquire_ws_except(dc, is_media, skip_domain, cancel_token);
    tokio::pin!(cf);
    let Some(target) = direct_target else {
        return match cf.await {
            Some((ws, domain)) => (EarlyPick::Cf(ws, domain), false),
            None => (EarlyPick::Nothing, false),
        };
    };
    let domains = ws_domains(dc, is_media);
    let direct = async {
        tokio::time::sleep(EARLY_DIRECT_DELAY).await;
        ldebug!("Сеанс {}: Cloudflare молчит 2 с, параллельно пробую прямой путь", session_tag());
        connect_direct_ws(&target, &domains, crate::cffront::DIRECT_FAST_TIMEOUT).await.0
    };
    tokio::pin!(direct);
    let mut cf_done = false;
    let mut direct_done = false;
    loop {
        tokio::select! {
            picked = &mut cf, if !cf_done => {
                cf_done = true;
                if let Some((ws, domain)) = picked {
                    return (EarlyPick::Cf(ws, domain), direct_done);
                }
                if direct_done {
                    return (EarlyPick::Nothing, true);
                }
            }
            picked = &mut direct, if !direct_done => {
                direct_done = true;
                if let Some(ws) = picked {
                    crate::cffront::mark_direct_ok((dc, is_media_int(is_media)));
                    return (EarlyPick::Direct(ws, target.clone()), true);
                }
                if cf_done {
                    return (EarlyPick::Nothing, true);
                }
            }
        }
    }
}

const CF_SILENT_SESSIONS: u32 = 3;
const CF_SILENT_WINDOW: Duration = Duration::from_secs(30);
const CF_SILENT_HOLD: Duration = Duration::from_secs(300);

struct CfSilence {
    count: u32,
    first: std::time::Instant,
    until: Option<std::time::Instant>,
}

static CF_SILENT: Lazy<parking_lot::Mutex<HashMap<String, CfSilence>>> =
    Lazy::new(|| parking_lot::Mutex::new(HashMap::new()));

fn cf_silence_key(domain: &str) -> String {
    domain.trim().trim_end_matches('.').to_lowercase()
}

fn cf_domain_silent(domain: &str) -> bool {
    if !cf_failover() {
        return false;
    }
    let key = cf_silence_key(domain);
    CF_SILENT
        .lock()
        .get(&key)
        .and_then(|state| state.until)
        .map_or(false, |until| std::time::Instant::now() < until)
}

fn note_cf_silent_session(domain: &str) {
    if !cf_failover() {
        return;
    }
    let key = cf_silence_key(domain);
    if key.is_empty() {
        return;
    }
    let now = std::time::Instant::now();
    let mut map = CF_SILENT.lock();
    let state = map.entry(key.clone()).or_insert(CfSilence { count: 0, first: now, until: None });
    if state.until.map_or(false, |until| now < until) {
        return;
    }
    if now.duration_since(state.first) > CF_SILENT_WINDOW {
        state.count = 0;
        state.first = now;
    }
    state.count += 1;
    if state.count >= CF_SILENT_SESSIONS {
        state.until = Some(now + CF_SILENT_HOLD);
        state.count = 0;
        lwarn!(
            " CF домен {} не отвечает ({} соединений без ответа), беру другой на {} мин",
            key,
            CF_SILENT_SESSIONS,
            CF_SILENT_HOLD.as_secs() / 60
        );
    }
}

fn note_cf_reply(domain: &str) {
    if !cf_failover() {
        return;
    }
    note_cf_answered();
    let key = cf_silence_key(domain);
    let mut map = CF_SILENT.lock();
    if map.get(&key).map_or(false, |state| state.until.is_none()) {
        map.remove(&key);
    }
}

fn remember_media_path(dc: i32, path: MediaPath) {
    if !cf_first() {
        return;
    }
    let mut paths = MEDIA_PATHS.write();
    let changed = paths.get(&dc).map(|(known, _)| *known != path).unwrap_or(true);
    paths.insert(dc, (path, std::time::Instant::now()));
    if changed {
        ldebug!(" DC{}m: медиа закреплены за путём {:?}", dc, path);
    }
}

fn sticky_media_path(dc: i32) -> Option<MediaPath> {
    if !cf_first() {
        return None;
    }
    MEDIA_PATHS
        .read()
        .get(&dc)
        .filter(|(_, at)| at.elapsed() < MEDIA_PATH_STICKY)
        .map(|(path, _)| *path)
}

fn forget_media_path(dc: i32) {
    MEDIA_PATHS.write().remove(&dc);
}

pub fn forget_media_paths() {
    MEDIA_PATHS.write().clear();
}

fn session_started() -> Option<std::time::Instant> {
    current_session().map(|info| info.handshake_at.unwrap_or(info.started))
}

fn transport_error_name(code: i32) -> &'static str {
    match code {
        -404 => "нет ключа авторизации",
        -429 => "слишком много соединений",
        -444 => "неверный DC",
        _ => "ошибка",
    }
}

fn seconds(duration: Duration) -> String {
    format!("{:.1} с", duration.as_secs_f64())
}

pub struct SessionTrace {
    tag: String,
    close_reason: parking_lot::Mutex<Option<String>>,
    path: &'static str,
    dc: i32,
    is_media: bool,
    dst: String,
    started: std::time::Instant,
    bridge_started: std::time::Instant,
    first_reply_at: parking_lot::Mutex<Option<std::time::Instant>>,
    bytes_up: AtomicI64,
    bytes_down: AtomicI64,
    tg_error: AtomicI32,
    reply_stream: parking_lot::Mutex<ReplyStreamScanner>,
}

const TELEGRAM_SHORT_PACKET_MAX: usize = 56;
const REPLY_SCAN_LIMIT_BYTES: u64 = 4 * 1024 * 1024;

#[derive(Default)]
struct ReplyStreamScanner {
    header: Vec<u8>,
    payload_left: usize,
    payload_head: Vec<u8>,
    payload_is_short: bool,
    scanned: u64,
}

impl ReplyStreamScanner {
    fn feed(&mut self, mut data: &[u8], found: &mut Vec<i32>) {
        if self.scanned > REPLY_SCAN_LIMIT_BYTES {
            return;
        }
        self.scanned += data.len() as u64;
        while !data.is_empty() {
            if self.payload_left == 0 {
                let need = 4 - self.header.len();
                let take = need.min(data.len());
                self.header.extend_from_slice(&data[..take]);
                data = &data[take..];
                if self.header.len() < 4 {
                    return;
                }
                let raw = u32::from_le_bytes([self.header[0], self.header[1], self.header[2], self.header[3]]);
                self.header.clear();
                let length = (raw & 0x7fff_ffff) as usize;
                if length == 0 || length > 16 * 1024 * 1024 {
                    self.scanned = REPLY_SCAN_LIMIT_BYTES + 1;
                    return;
                }
                self.payload_left = length;
                self.payload_head.clear();
                self.payload_is_short = length <= TELEGRAM_SHORT_PACKET_MAX;
                continue;
            }
            let take = self.payload_left.min(data.len());
            if self.payload_is_short && self.payload_head.len() < 4 {
                let head_take = (4 - self.payload_head.len()).min(take);
                self.payload_head.extend_from_slice(&data[..head_take]);
            }
            data = &data[take..];
            self.payload_left -= take;
            if self.payload_left == 0 && self.payload_is_short && self.payload_head.len() == 4 {
                let code = i32::from_le_bytes([self.payload_head[0], self.payload_head[1], self.payload_head[2], self.payload_head[3]]);
                if matches!(code, -404 | -429 | -444) {
                    found.push(code);
                }
            }
        }
    }
}

impl SessionTrace {
    pub(crate) fn new(path: &'static str, dc: i32, is_media: bool, dst: &str) -> Arc<Self> {
        let now = std::time::Instant::now();
        Arc::new(Self {
            tag: current_session().map(|info| format!("#{}", info.id)).unwrap_or_else(|| "#?".to_string()),
            close_reason: parking_lot::Mutex::new(None),
            path,
            dc,
            is_media,
            dst: dst.to_string(),
            started: session_started().unwrap_or(now),
            bridge_started: now,
            first_reply_at: parking_lot::Mutex::new(None),
            bytes_up: AtomicI64::new(0),
            bytes_down: AtomicI64::new(0),
            tg_error: AtomicI32::new(0),
            reply_stream: parking_lot::Mutex::new(ReplyStreamScanner::default()),
        })
    }

    fn label(&self) -> String {
        format!("{} DC{}{} {} {}", self.tag, self.dc, media_tag(self.is_media), self.path, self.dst)
    }

    pub(crate) fn closed_by(&self, reason: String) {
        let mut slot = self.close_reason.lock();
        if slot.is_none() {
            *slot = Some(reason);
        }
    }

    pub(crate) fn on_up(&self, bytes: usize) {
        self.bytes_up.fetch_add(bytes as i64, Ordering::Relaxed);
    }

    pub(crate) fn on_down(&self, plain: &[u8]) {
        self.bytes_down.fetch_add(plain.len() as i64, Ordering::Relaxed);
        let is_first_reply = {
            let mut first = self.first_reply_at.lock();
            let was_empty = first.is_none();
            if was_empty {
                *first = Some(std::time::Instant::now());
            }
            was_empty
        };
        let mut codes = Vec::new();
        self.reply_stream.lock().feed(plain, &mut codes);
        if is_first_reply && self.path == "cf" {
            note_cf_reply(&self.dst);
        }
        if is_first_reply && codes.is_empty() && self.is_media {
            match self.path {
                "direct" => remember_media_path(self.dc, MediaPath::Direct),
                "cf" => remember_media_path(self.dc, MediaPath::Cloudflare),
                _ => {}
            }
        }
        for code in codes {
            self.tg_error.store(code, Ordering::Relaxed);
            STATS.sessions_tg_error.fetch_add(1, Ordering::Relaxed);
            if code == -444 {
                STATS.sessions_tg_444.fetch_add(1, Ordering::Relaxed);
            }
            let when = if is_first_reply { "в первом ответе".to_string() } else { format!("через {} после начала", seconds(self.started.elapsed())) };
            lwarn!(
                "Сеанс {}: Telegram ответил {} ({}) {}, путь найден за {}",
                self.label(),
                code,
                transport_error_name(code),
                when,
                seconds(self.bridge_started - self.started)
            );
            if self.is_media {
                forget_media_path(self.dc);
            }
            if self.path == "direct" && (code == -404 || code == -444) {
                reject_direct(self.dc, code);
            }
        }
    }

    pub(crate) fn finish(&self) {
        let lived = self.started.elapsed();
        let path_wait = self.bridge_started - self.started;
        let up = self.bytes_up.load(Ordering::Relaxed);
        let down = self.bytes_down.load(Ordering::Relaxed);
        let first_reply = *self.first_reply_at.lock();
        let reason = self.close_reason.lock().clone().unwrap_or_else(|| "не известно".to_string());
        ldebug!(
            "Сеанс {}: закрыт ({}), путь найден за {}, первый ответ {}, ↑{} ↓{}, длился {}",
            self.label(),
            reason,
            seconds(path_wait),
            first_reply.map(|at| seconds(at - self.started)).unwrap_or_else(|| "не пришёл".to_string()),
            human_bytes(up),
            human_bytes(down),
            seconds(lived)
        );
        match first_reply {
            None => {
                STATS.sessions_empty.fetch_add(1, Ordering::Relaxed);
                if self.path == "cf" && up > 0 {
                    note_cf_silent_session(&self.dst);
                }
                lwarn!(
                    "Сеанс {}: ответа от Telegram не было, путь найден за {}, отправлено {}, длился {}",
                    self.label(),
                    seconds(path_wait),
                    human_bytes(up),
                    seconds(lived)
                );
            }
            Some(at) => {
                let reply_after = at - self.started;
                if reply_after.as_millis() > SLOW_FIRST_REPLY_MS {
                    STATS.sessions_slow.fetch_add(1, Ordering::Relaxed);
                    lwarn!(
                        "Сеанс {}: первый ответ через {}, путь найден за {}, ↑{} ↓{}, длился {}",
                        self.label(),
                        seconds(reply_after),
                        seconds(path_wait),
                        human_bytes(up),
                        human_bytes(down),
                        seconds(lived)
                    );
                }
            }
        }
    }
}

pub fn report_no_path(dc: i32, is_media: bool) {
    let waited = session_started().map(|started| started.elapsed()).unwrap_or_default();
    STATS.sessions_empty.fetch_add(1, Ordering::Relaxed);
    lwarn!(
        "Сеанс {} DC{}{}: ни один путь не открылся, клиент ждал {}",
        session_tag(),
        dc,
        media_tag(is_media),
        seconds(waited)
    );
}

pub fn resolve_configured_target(dc: i32, is_media: bool) -> Option<String> {
    let map = DC_OPT.read();
    if is_media {
        if let Some(t) = map.get(&(-dc)) {
            if !t.is_empty() {
                return Some(t.clone());
            }
        }
    }
    if let Some(t) = map.get(&dc) {
        if !t.is_empty() {
            return Some(t.clone());
        }
    }
    None
}

pub fn resolve_fallback_target(dc: i32, _is_media: bool) -> String {
    DC_DEFAULT_IPS
        .get(&dc)
        .map(|s| s.to_string())
        .unwrap_or_default()
}

pub fn ws_domains(dc: i32, is_media: bool) -> Vec<String> {
    let mut effective_dc = dc;
    if let Some(o) = DC_OVERRIDES.get(&dc) {
        effective_dc = *o;
    }
    if is_media {
        vec![
            format!("kws{}-1.web.telegram.org", effective_dc),
            format!("kws{}.web.telegram.org", effective_dc),
        ]
    } else {
        vec![
            format!("kws{}.web.telegram.org", effective_dc),
            format!("kws{}-1.web.telegram.org", effective_dc),
        ]
    }
}

pub fn media_tag(is_media: bool) -> &'static str {
    if is_media {
        "m"
    } else {
        ""
    }
}

pub fn is_media_int(b: bool) -> i32 {
    if b {
        1
    } else {
        0
    }
}

// ---------------------------------------------------------------------------
// WsPool
// ---------------------------------------------------------------------------

#[derive(Clone, Copy, PartialEq, Eq, Hash)]
pub struct DcSlot {
    pub dc: i32,
    pub is_media: i32,
}

pub struct PoolEntry {
    pub ws: RawWebSocket,
    pub created: i64,
}

struct SlotState {
    queue: Mutex<std::collections::VecDeque<PoolEntry>>,
    refilling: AtomicI32,
}

pub struct WsPool {
    slots: Mutex<HashMap<DcSlot, Arc<SlotState>>>,
    cancel_token: CancellationToken,
}

impl WsPool {
    pub fn new(cancel_token: CancellationToken) -> WsPool {
        WsPool {
            slots: Mutex::new(HashMap::new()),
            cancel_token,
        }
    }

    async fn get_slot(&self, slot: DcSlot) -> Arc<SlotState> {
        let mut map = self.slots.lock().await;
        map.entry(slot)
            .or_insert_with(|| {
                Arc::new(SlotState {
                    queue: Mutex::new(std::collections::VecDeque::with_capacity(16)),
                    refilling: AtomicI32::new(0),
                })
            })
            .clone()
    }

    pub async fn get(
        self: &Arc<Self>,
        dc: i32,
        is_media: bool,
        target_ip: String,
        domains: Vec<String>,
    ) -> Option<RawWebSocket> {
        let slot = DcSlot {
            dc,
            is_media: is_media_int(is_media),
        };
        let state = self.get_slot(slot).await;
        let now = now_unix();

        let mut ws: Option<RawWebSocket> = None;
        let probe_idle = cf_first();
        loop {
            let next = state.queue.lock().await.pop_front();
            match next {
                Some(entry) => {
                    if !is_pool_entry_usable(&entry, now) || entry.ws.is_closed() {
                        let e = entry;
                        tokio::spawn(async move {
                            e.ws.close().await;
                        });
                        continue;
                    }
                    let idle_secs = now - entry.created;
                    if probe_idle && idle_secs >= POOL_PROBE_AFTER_IDLE_SECS {
                        let probe_started = std::time::Instant::now();
                        if !entry.ws.probe_alive(POOL_PROBE_TIMEOUT).await {
                            STATS.pool_dead.fetch_add(1, Ordering::Relaxed);
                            ldebug!(
                                "Сеанс {}: соединение из пула DC{}{} молчит после {} с простоя, выбросил (ping {} мс)",
                                session_tag(),
                                dc,
                                media_tag(is_media),
                                idle_secs,
                                probe_started.elapsed().as_millis()
                            );
                            let e = entry;
                            tokio::spawn(async move {
                                e.ws.close().await;
                            });
                            continue;
                        }
                    }
                    ws = Some(entry.ws);
                    STATS.pool_hits.fetch_add(1, Ordering::Relaxed);
                    break;
                }
                None => {
                    STATS.pool_misses.fetch_add(1, Ordering::Relaxed);
                    break;
                }
            }
        }

        if !POWER_SAVE.load(Ordering::Relaxed)
            && state
                .refilling
                .compare_exchange(0, 1, Ordering::SeqCst, Ordering::SeqCst)
                .is_ok()
        {
            let pool = self.clone();
            let st = state.clone();
            let fail_key = (dc, is_media_int(is_media));
            tokio::spawn(async move {
                pool.refill(st, fail_key, target_ip, domains).await;
            });
        }

        ws
    }

    async fn refill(
        self: Arc<Self>,
        state: Arc<SlotState>,
        fail_key: (i32, i32),
        target_ip: String,
        domains: Vec<String>,
    ) {
        let cur_len = state.queue.lock().await.len();
        let needed = POOL_SIZE.load(Ordering::Relaxed) as usize;
        let needed = needed.saturating_sub(cur_len);
        if needed == 0 {
            state.refilling.store(0, Ordering::SeqCst);
            return;
        }

        let mut handles = Vec::new();
        for _ in 0..needed {
            let target_ip = target_ip.clone();
            let domains = domains.clone();
            let cancel = self.cancel_token.clone();
            handles.push(tokio::spawn(async move {
                tokio::select! {
                    _ = cancel.cancelled() => None,
                    r = connect_one_ws(&target_ip, &domains) => r,
                }
            }));
        }

        let mut connected = 0usize;
        for h in handles {
            if let Ok(Some(ws)) = h.await {
                connected += 1;
                let now = now_unix();
                let mut q = state.queue.lock().await;
                if q.len() < 16 {
                    q.push_back(PoolEntry { ws, created: now });
                } else {
                    drop(q);
                    let ws = ws;
                    tokio::spawn(async move {
                        ws.close().await;
                    });
                }
            }
        }

        if connected == 0
            && !self.cancel_token.is_cancelled()
            && crate::cffront::direct_fast_fail()
        {
            DC_FAIL_UNTIL
                .write()
                .insert(fail_key, now_unix_f64() + confirmed_direct_pause());
        }

        state.refilling.store(0, Ordering::SeqCst);
    }

    pub async fn warmup(self: &Arc<Self>, dc_opt_map: &HashMap<i32, String>) {
        if POWER_SAVE.load(Ordering::Relaxed) {
            return;
        }
        let fast = crate::cffront::direct_fast_fail();
        let now = now_unix_f64();
        for (dc, target_ip) in dc_opt_map {
            if target_ip.is_empty() {
                continue;
            }
            for is_media in [false, true] {
                if fast {
                    if avoid_direct(*dc) {
                        continue;
                    }
                    let key = (*dc, is_media_int(is_media));
                    if DC_FAIL_UNTIL.read().get(&key).map_or(false, |until| now < *until) {
                        continue;
                    }
                }
                let domains = ws_domains(*dc, is_media);
                let slot = DcSlot {
                    dc: *dc,
                    is_media: is_media_int(is_media),
                };
                let state = self.get_slot(slot).await;
                if state
                    .refilling
                    .compare_exchange(0, 1, Ordering::SeqCst, Ordering::SeqCst)
                    .is_ok()
                {
                    let pool = self.clone();
                    let st = state.clone();
                    let ip = target_ip.clone();
                    let doms = domains.clone();
                    let fail_key = (*dc, is_media_int(is_media));
                    tokio::spawn(async move {
                        pool.refill(st, fail_key, ip, doms).await;
                    });
                }
            }
        }
    }

    pub async fn idle_count(&self) -> usize {
        let map = self.slots.lock().await;
        let mut count = 0;
        for s in map.values() {
            count += s.queue.lock().await.len();
        }
        count
    }

    pub async fn close_all(&self) {
        let map = self.slots.lock().await;
        for s in map.values() {
            let mut q = s.queue.lock().await;
            for e in q.drain(..) {
                tokio::spawn(async move {
                    e.ws.close().await;
                });
            }
        }
    }
}

fn is_pool_entry_usable(e: &PoolEntry, now: i64) -> bool {
    if e.ws.is_closed() {
        return false;
    }
    if now - e.created > WS_POOL_REUSE_MAX_AGE as i64 {
        return false;
    }
    true
}

// ---------------------------------------------------------------------------
// HTTP transport detection
// ---------------------------------------------------------------------------

pub fn is_http_transport(data: &[u8]) -> bool {
    if data.len() < 4 {
        return false;
    }
    &data[..4] == b"POST"
        || &data[..3] == b"GET"
        || &data[..4] == b"HEAD"
        || (data.len() >= 7 && &data[..7] == b"OPTIONS")
}

// ---------------------------------------------------------------------------
// Bridge WS
// ---------------------------------------------------------------------------

pub async fn bridge_ws(
    conn: TcpStream,
    ws: RawWebSocket,
    _label: String,
    _dc: i32,
    _dst: String,
    _port: u16,
    _is_media: bool,
    mut splitter: Option<MsgSplitter>,
    mut clt_dec: TrackedStream,
    mut clt_enc: TrackedStream,
    mut tg_enc: TrackedStream,
    mut tg_dec: TrackedStream,
    cancel_token: CancellationToken,
    path: &'static str,
) {
    if TG_EARLY_RETRY.load(Ordering::Relaxed) {
        crate::early::bridge(
            conn,
            crate::early::OpenedPath { ws, dst: _dst, name: path },
            _dc,
            _is_media,
            crate::early::ClientKeys { dec: clt_dec, enc: clt_enc },
            crate::early::ServerKeys::new(splitter, tg_enc, tg_dec),
            cancel_token,
        )
        .await;
        return;
    }
    let trace = SessionTrace::new(path, _dc, _is_media, &_dst);
    let ws = Arc::new(ws);
    let last_activity = Arc::new(Mutex::new(std::time::Instant::now()));
    let cancel = Arc::new(tokio::sync::Notify::new());

    let (mut conn_read, mut conn_write) = conn.into_split();

    // ping keepalive
    let ws_ping = ws.clone();
    let la_ping = last_activity.clone();
    let cancel_ping = cancel.clone();
    let cancel_token_ping = cancel_token.clone();
    let ping_task = tokio::spawn(async move {
        let mut interval = tokio::time::interval(BRIDGE_PING_INTERVAL);
        interval.tick().await;
        loop {
            tokio::select! {
                _ = cancel_token_ping.cancelled() => return,
                _ = cancel_ping.notified() => return,
                _ = interval.tick() => {
                    let idle = la_ping.lock().await.elapsed();
                    if idle > BRIDGE_PING_INTERVAL {
                        if ws_ping.send_ping().await.is_err() {
                            ldebug!(" ping серверу не прошёл");
                            cancel_ping.notify_waiters();
                            return;
                        }
                    }
                }
            }
        }
    });

    // up: client -> ws
    let ws_up = ws.clone();
    let la_up = last_activity.clone();
    let cancel_up = cancel.clone();
    let cancel_token_up = cancel_token.clone();
    let trace_up = trace.clone();
    let up_task = tokio::spawn(async move {
        let mut buf = vec![0u8; WS_BRIDGE_CHUNK_SIZE];
        loop {
            let read_res = tokio::select! {
                _ = cancel_token_up.cancelled() => { trace_up.closed_by("прокси остановлен".to_string()); break },
                _ = cancel_up.notified() => break,
                r = tokio::time::timeout(BRIDGE_READ_TIMEOUT, conn_read.read(&mut buf)) => r,
            };
            let n = match read_res {
                Ok(Ok(0)) => {
                    trace_up.closed_by("Telegram закрыл соединение".to_string());
                    // EOF: flush splitter tail
                    if let Some(sp) = splitter.as_mut() {
                        let tail = sp.flush();
                        if !tail.is_empty() {
                            let r = if tail.len() > 1 {
                                ws_up.send_batch(&tail).await
                            } else {
                                ws_up.send(&tail[0]).await
                            };
                            if r.is_err() {
                                break;
                            }
                        }
                    }
                    break;
                }
                Ok(Ok(n)) => n,
                Ok(Err(e)) => { trace_up.closed_by(format!("ошибка чтения от Telegram: {}", e)); break },
                Err(_) => { trace_up.closed_by(format!("Telegram молчал {} с", BRIDGE_READ_TIMEOUT.as_secs())); break },
            };

            let chunk = &mut buf[..n];
            STATS.bytes_up.fetch_add(n as i64, Ordering::Relaxed);
            trace_up.on_up(n);
            *la_up.lock().await = std::time::Instant::now();

            clt_dec.xor(chunk);
            tg_enc.xor(chunk);

            let send_err = {
                if let Some(sp) = splitter.as_mut() {
                    let parts = sp.split(chunk);
                    if parts.len() > 1 {
                        ws_up.send_batch(&parts).await.is_err()
                    } else if parts.len() == 1 {
                        ws_up.send(&parts[0]).await.is_err()
                    } else {
                        false
                    }
                } else {
                    ws_up.send(chunk).await.is_err()
                }
            };
            if send_err {
                trace_up.closed_by("не удалось отправить серверу".to_string());
                break;
            }
        }
        cancel_up.notify_waiters();
    });

    // down: ws -> client
    let ws_down = ws.clone();
    let la_down = last_activity.clone();
    let cancel_down = cancel.clone();
    let cancel_token_down = cancel_token.clone();
    let trace_down = trace.clone();
    let down_task = tokio::spawn(async move {
        loop {
            let recv_res = tokio::select! {
                _ = cancel_token_down.cancelled() => { trace_down.closed_by("прокси остановлен".to_string()); break },
                _ = cancel_down.notified() => break,
                r = ws_down.recv_with_timeout(BRIDGE_READ_TIMEOUT) => r,
            };
            let mut data = match recv_res {
                Ok(d) => d,
                Err(e) => { trace_down.closed_by(format!("сервер: {:?}", e)); break },
            };
            let n = data.len();
            STATS.bytes_down.fetch_add(n as i64, Ordering::Relaxed);
            *la_down.lock().await = std::time::Instant::now();

            tg_dec.xor(&mut data);
            trace_down.on_down(&data);
            clt_enc.xor(&mut data);
            if let Err(e) = conn_write.write_all(&data).await {
                trace_down.closed_by(format!("не удалось отдать Telegram: {}", e));
                break;
            }
        }
        cancel_down.notify_waiters();
    });

    let _ = up_task.await;
    let _ = down_task.await;
    cancel.notify_waiters();
    ping_task.abort();

    ws.close().await;
    trace.finish();
}

// ---------------------------------------------------------------------------
// Bridge TCP
// ---------------------------------------------------------------------------

pub async fn bridge_tcp(
    mut client: TcpStream,
    mut remote: TcpStream,
    _label: String,
    _dc: i32,
    _dst: String,
    _port: u16,
    _is_media: bool,
    clt_dec: TrackedStream,
    clt_enc: TrackedStream,
    tg_enc: TrackedStream,
    tg_dec: TrackedStream,
    cancel_token: CancellationToken,
) {
    let trace = SessionTrace::new("tcp", _dc, _is_media, &_dst);
    let trace_up = trace.clone();
    let trace_down = trace.clone();
    let (mut c_read, mut c_write) = client.split();
    let (mut r_read, mut r_write) = remote.split();

    let clt_dec = Arc::new(Mutex::new(clt_dec));
    let clt_enc = Arc::new(Mutex::new(clt_enc));
    let tg_enc = Arc::new(Mutex::new(tg_enc));
    let tg_dec = Arc::new(Mutex::new(tg_dec));

    let cancel = Arc::new(tokio::sync::Notify::new());

    let cancel_up = cancel.clone();
    let cancel_token_up = cancel_token.clone();
    let clt_dec_up = clt_dec.clone();
    let tg_enc_up = tg_enc.clone();
    let up = async move {
        let mut buf = vec![0u8; 131072];
        loop {
            let n = tokio::select! {
                _ = cancel_token_up.cancelled() => break,
                _ = cancel_up.notified() => break,
                r = tokio::time::timeout(BRIDGE_READ_TIMEOUT, c_read.read(&mut buf)) => match r {
                    Ok(Ok(0)) => { trace_up.closed_by("Telegram закрыл соединение".to_string()); break },
                    Ok(Ok(n)) => n,
                    Ok(Err(e)) => { trace_up.closed_by(format!("ошибка чтения от Telegram: {}", e)); break },
                    Err(_) => { trace_up.closed_by("Telegram молчал".to_string()); break },
                },
            };
            let chunk = &mut buf[..n];
            STATS.bytes_up.fetch_add(n as i64, Ordering::Relaxed);
            trace_up.on_up(n);
            clt_dec_up.lock().await.xor(chunk);
            tg_enc_up.lock().await.xor(chunk);
            if r_write.write_all(chunk).await.is_err() {
                break;
            }
        }
        cancel_up.notify_waiters();
    };

    let cancel_down = cancel.clone();
    let cancel_token_down = cancel_token.clone();
    let tg_dec_down = tg_dec.clone();
    let clt_enc_down = clt_enc.clone();
    let down = async move {
        let mut buf = vec![0u8; 131072];
        loop {
            let n = tokio::select! {
                _ = cancel_token_down.cancelled() => break,
                _ = cancel_down.notified() => break,
                r = tokio::time::timeout(BRIDGE_READ_TIMEOUT, r_read.read(&mut buf)) => match r {
                    Ok(Ok(0)) => { trace_down.closed_by("сервер закрыл соединение".to_string()); break },
                    Ok(Ok(n)) => n,
                    Ok(Err(e)) => { trace_down.closed_by(format!("ошибка чтения от сервера: {}", e)); break },
                    Err(_) => { trace_down.closed_by("сервер молчал".to_string()); break },
                },
            };
            let chunk = &mut buf[..n];
            STATS.bytes_down.fetch_add(n as i64, Ordering::Relaxed);
            tg_dec_down.lock().await.xor(chunk);
            trace_down.on_down(chunk);
            clt_enc_down.lock().await.xor(chunk);
            if c_write.write_all(chunk).await.is_err() {
                break;
            }
        }
        cancel_down.notify_waiters();
    };

    tokio::join!(up, down);
    let _ = (clt_dec, clt_enc, tg_enc, tg_dec);
    trace.finish();
}

// ---------------------------------------------------------------------------
// TCP fallback
// ---------------------------------------------------------------------------

pub async fn tcp_fallback(
    client: TcpStream,
    dst: &str,
    port: u16,
    init: &[u8],
    label: String,
    dc: i32,
    is_media: bool,
    clt_dec: TrackedStream,
    clt_enc: TrackedStream,
    tg_enc: TrackedStream,
    tg_dec: TrackedStream,
    cancel_token: CancellationToken,
) -> bool {
    let addr = format!("{}:{}", dst, port);
    let mut remote =
        match tokio::time::timeout(Duration::from_secs(10), TcpStream::connect(&addr)).await {
            Ok(Ok(r)) => r,
            _ => return false,
        };
    let _ = remote.set_nodelay(true);

    STATS.connections_tcp_fallback.fetch_add(1, Ordering::Relaxed);
    linfo!(" DC{}{} подключен по TCP", dc, media_tag(is_media));
    if remote.write_all(init).await.is_err() {
        return false;
    }
    bridge_tcp(
        client,
        remote,
        label,
        dc,
        dst.to_string(),
        port,
        is_media,
        clt_dec,
        clt_enc,
        tg_enc,
        tg_dec,
        cancel_token,
    )
    .await;
    true
}

// ---------------------------------------------------------------------------
// Cfproxy pool: заранее открытые WS через Cloudflare для частых DC
// ---------------------------------------------------------------------------

const CF_POOL_TARGET: usize = 2;
const CF_POOL_MAX_AGE_SECS: i64 = 60;
const CF_POOL_REFRESH_INTERVAL: Duration = Duration::from_secs(15);
const CF_POOL_ACTIVE_WINDOW_SECS: i64 = 600;
const CF_POOL_WARM_DCS: [i32; 2] = [2, 4];

pub fn rewarm(pool: Arc<WsPool>) {
    if !crate::cffront::direct_fast_fail() {
        return;
    }
    {
        let now = now_unix();
        let mut used = CF_POOL_LAST_USED.lock();
        for dc in CF_POOL_WARM_DCS {
            used.insert(dc, now);
        }
    }
    cf_pool_refill_active();
    let map = DC_OPT.read().clone();
    tokio::spawn(async move {
        pool.warmup(&map).await;
    });
}

struct CfPoolEntry {
    ws: RawWebSocket,
    domain: String,
    created: i64,
}

static CF_POOL: Lazy<parking_lot::Mutex<HashMap<i32, VecDeque<CfPoolEntry>>>> =
    Lazy::new(|| parking_lot::Mutex::new(HashMap::new()));
static CF_POOL_REFILLING: Lazy<parking_lot::Mutex<HashSet<i32>>> =
    Lazy::new(|| parking_lot::Mutex::new(HashSet::new()));
static CF_POOL_LAST_USED: Lazy<parking_lot::Mutex<HashMap<i32, i64>>> =
    Lazy::new(|| parking_lot::Mutex::new(HashMap::new()));
static CF_POOL_ROOT: Lazy<parking_lot::RwLock<CancellationToken>> =
    Lazy::new(|| parking_lot::RwLock::new(CancellationToken::new()));

fn cf_entry_usable(e: &CfPoolEntry, now: i64) -> bool {
    !e.ws.is_closed() && now - e.created <= CF_POOL_MAX_AGE_SECS && !cf_domain_silent(&e.domain)
}

fn close_in_background(sockets: Vec<RawWebSocket>) {
    for ws in sockets {
        tokio::spawn(async move {
            ws.close().await;
        });
    }
}

fn cf_pool_put_front(dc: i32, ws: RawWebSocket, domain: String) {
    CF_POOL.lock().entry(dc).or_default().push_front(CfPoolEntry {
        ws,
        domain,
        created: now_unix(),
    });
}

async fn direct_or_cf_race(
    target: &str,
    domains: &[String],
    timeout: f64,
    dc: i32,
    is_media: bool,
    cancel_token: &CancellationToken,
) -> Option<(Option<RawWebSocket>, bool, bool)> {
    let direct = connect_direct_ws(target, domains, timeout);
    tokio::pin!(direct);
    let delayed_cf = async {
        tokio::time::sleep(crate::cffront::DIRECT_RACE_HEAD_START).await;
        cfproxy_acquire_ws(dc, is_media, cancel_token).await
    };
    tokio::pin!(delayed_cf);
    let mut cf_failed = false;
    loop {
        tokio::select! {
            attempt = &mut direct => return Some(attempt),
            cf = &mut delayed_cf, if !cf_failed => match cf {
                Some((ws, domain)) => {
                    cf_pool_put_front(dc, ws, domain);
                    return None;
                }
                None => cf_failed = true,
            },
        }
    }
}

fn cf_pool_take(dc: i32) -> Option<(RawWebSocket, String)> {
    let now = now_unix();
    let mut stale: Vec<RawWebSocket> = Vec::new();
    let mut found: Option<(RawWebSocket, String)> = None;
    {
        let mut pool = CF_POOL.lock();
        if let Some(q) = pool.get_mut(&dc) {
            while let Some(e) = q.pop_front() {
                if cf_entry_usable(&e, now) {
                    found = Some((e.ws, e.domain));
                    break;
                }
                stale.push(e.ws);
            }
        }
    }
    close_in_background(stale);
    found
}

fn cf_pool_mark_used(dc: i32) {
    CF_POOL_LAST_USED.lock().insert(dc, now_unix());
}

fn cf_pool_refill_async(dc: i32) {
    if !CFPROXY_ENABLED.load(Ordering::Relaxed) || POWER_SAVE.load(Ordering::Relaxed) {
        return;
    }
    {
        let mut refilling = CF_POOL_REFILLING.lock();
        if !refilling.insert(dc) {
            return;
        }
    }
    let cancel = CF_POOL_ROOT.read().clone();
    tokio::spawn(async move {
        cf_pool_refill(dc, &cancel).await;
        CF_POOL_REFILLING.lock().remove(&dc);
    });
}

async fn cf_pool_refill(dc: i32, cancel: &CancellationToken) {
    let now = now_unix();
    let mut stale: Vec<RawWebSocket> = Vec::new();
    let have = {
        let mut pool = CF_POOL.lock();
        let q = pool.entry(dc).or_default();
        let mut kept: VecDeque<CfPoolEntry> = VecDeque::new();
        while let Some(e) = q.pop_front() {
            if cf_entry_usable(&e, now) {
                kept.push_back(e);
            } else {
                stale.push(e.ws);
            }
        }
        let len = kept.len();
        *q = kept;
        len
    };
    close_in_background(stale);

    for _ in have..CF_POOL_TARGET {
        if cancel.is_cancelled() {
            return;
        }
        let acquired = cfproxy_acquire_ws(dc, false, cancel).await;
        match acquired {
            Some((ws, domain)) => {
                let entry = CfPoolEntry {
                    ws,
                    domain,
                    created: now_unix(),
                };
                CF_POOL.lock().entry(dc).or_default().push_back(entry);
            }
            None => return,
        }
    }
}

pub fn cf_pool_drain() -> Vec<RawWebSocket> {
    let mut drained = Vec::new();
    let mut pool = CF_POOL.lock();
    for (_, q) in pool.iter_mut() {
        while let Some(e) = q.pop_front() {
            drained.push(e.ws);
        }
    }
    drained
}

pub fn cf_pool_refill_active() {
    let now = now_unix();
    let active: Vec<i32> = CF_POOL_LAST_USED
        .lock()
        .iter()
        .filter(|(_, last)| now - **last <= CF_POOL_ACTIVE_WINDOW_SECS)
        .map(|(dc, _)| *dc)
        .collect();
    for dc in active {
        cf_pool_refill_async(dc);
    }
}

fn start_cf_pool_keeper(cancel: CancellationToken) {
    *CF_POOL_ROOT.write() = cancel.clone();
    let now = now_unix();
    {
        let mut used = CF_POOL_LAST_USED.lock();
        for dc in CF_POOL_WARM_DCS {
            used.insert(dc, now);
        }
    }
    tokio::spawn(async move {
        let mut interval = tokio::time::interval(CF_POOL_REFRESH_INTERVAL);
        loop {
            tokio::select! {
                _ = cancel.cancelled() => return,
                _ = interval.tick() => {
                    let now = now_unix();
                    let active: Vec<i32> = CF_POOL_LAST_USED
                        .lock()
                        .iter()
                        .filter(|(_, last)| now - **last <= CF_POOL_ACTIVE_WINDOW_SECS)
                        .map(|(dc, _)| *dc)
                        .collect();
                    for dc in active {
                        cf_pool_refill_async(dc);
                    }
                }
            }
        }
    });
}

// ---------------------------------------------------------------------------
// Cfproxy fallback
// ---------------------------------------------------------------------------

async fn try_cfproxy_base_domain(dc: i32, base_domain: &str) -> (Option<RawWebSocket>, String) {
    let custom_worker = CFPROXY.read().custom_worker.clone();

    // Для пользовательского воркера: TLS/SNI-хост — это хост воркера, а не "kws{dc}.web.telegram.org".
    // Целевой сервер Telegram подставляется в путь по шаблону (например "/kws2.web.telegram.org").
    let (connect_host, req_path, cooldown_key) = if let Some(cw) = custom_worker {
        let tg_host = format!("kws{}.web.telegram.org", dc);
        let path = cw.path_template
            .replace("{host}", &tg_host)
            .replace("{dc}", &dc.to_string());
        (cw.host.clone(), path, cw.host)
    } else {
        let norm = normalize_cf_domain(base_domain);
        if norm.is_empty() {
            return (None, String::new());
        }
        (format!("kws{}.{}", dc, norm), "/apiws".to_string(), norm)
    };

    let remaining = cfproxy_429_cooldown_remaining(&cooldown_key);
    if remaining > Duration::ZERO {
        ldebug!(
            " CF skip {}: 429 cooldown {:.0}s",
            cooldown_key,
            remaining.as_secs_f64().ceil()
        );
        return (None, String::new());
    }
    let _permit = match acquire_cfproxy_attempt_slot().await {
        Some(p) => p,
        None => return (None, String::new()),
    };

    ldebug!(" CF try {}", connect_host);

    let (ws, resolved_ip, err) = cf_connect_domain(&connect_host, &req_path, 5.0).await;
    if let Some(e) = err {
        // ВАЖНО (как в Go): cooldown ставим ТОЛЬКО при HTTP 429, иначе
        // любой reset/timeout выжигал бы домены и плодил лавину cooldown.
        if is_http_status_error(&e, 429) {
            mark_cfproxy_429_cooldown(&cooldown_key, &e);
        }
        if !resolved_ip.is_empty() {
            log_cf_conn_error(
                &format!(" CF fail {} via {}: {}", connect_host, resolved_ip, e.compact()),
                &e,
            );
        } else {
            log_cf_conn_error(&format!(" CF fail {}: {}", connect_host, e.compact()), &e);
        }
        return (None, String::new());
    }

    clear_cfproxy_429_cooldown(&cooldown_key);
    if !resolved_ip.is_empty() {
        ldebug!(" CF ok {} via {}", connect_host, resolved_ip);
    } else {
        ldebug!(" CF ok {} via hostname", connect_host);
    }
    (ws, cooldown_key)
}

// Только устанавливает WS-соединение через CF, НЕ трогая conn.
// Возвращает (ws, chosen_domain). Это позволяет при провале CF
// переиспользовать conn для TCP fallback (семантика Go сохранена).
async fn cfproxy_acquire_ws(
    dc: i32,
    is_media: bool,
    cancel_token: &CancellationToken,
) -> Option<(RawWebSocket, String)> {
    cfproxy_acquire_ws_except(dc, is_media, None, cancel_token).await
}

async fn cfproxy_acquire_ws_except(
    dc: i32,
    is_media: bool,
    skip_domain: Option<&str>,
    cancel_token: &CancellationToken,
) -> Option<(RawWebSocket, String)> {
    let (enabled, _active, domains) = {
        let cfg = CFPROXY.read();
        (
            CFPROXY_ENABLED.load(Ordering::Relaxed),
            cfg.active.clone(),
            cfg.domains.clone(),
        )
    };
    if !enabled || domains.is_empty() {
        return None;
    }

    let mut ordered = crate::balancer::BALANCER.read().get_domains_for_dc(dc);
    if ordered.is_empty() {
        return None;
    }
    if cf_failover() {
        let answering: Vec<String> = ordered.iter().filter(|d| !cf_domain_silent(d)).cloned().collect();
        if !answering.is_empty() && answering.len() < ordered.len() {
            ldebug!(" CF: пропускаю молчащие домены ({} из {})", ordered.len() - answering.len(), ordered.len());
            ordered = answering;
        }
    }

    if let Some(skipped) = skip_domain {
        ordered = without_domain(ordered, skipped);
    }

    let m_tag = media_tag(is_media);
    ldebug!(" CF fallback DC{}{}: {} домен(ов)", dc, m_tag, ordered.len());

    let mut candidates = ordered
        .into_iter()
        .filter(|d| !d.is_empty() && cfproxy_429_cooldown_remaining(d) == Duration::ZERO)
        .take(CFPROXY_RACE_MAX_DOMAINS);

    let mut attempts: tokio::task::JoinSet<Option<(RawWebSocket, String)>> =
        tokio::task::JoinSet::new();
    let mut stagger = tokio::time::interval(CFPROXY_RACE_STAGGER);
    stagger.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
    let deadline = tokio::time::sleep(CFPROXY_RACE_DEADLINE);
    tokio::pin!(deadline);

    let mut exhausted = false;
    let mut winner: Option<(RawWebSocket, String)> = None;

    loop {
        tokio::select! {
            _ = cancel_token.cancelled() => break,
            _ = &mut deadline => break,
            _ = stagger.tick(), if !exhausted => {
                match candidates.next() {
                    Some(base_domain) => {
                        attempts.spawn(async move {
                            let (w, d) = try_cfproxy_base_domain(dc, &base_domain).await;
                            w.map(|ws| (ws, d))
                        });
                    }
                    None => exhausted = true,
                }
            }
            joined = attempts.join_next(), if !attempts.is_empty() => {
                if let Some(Ok(Some(pair))) = joined {
                    winner = Some(pair);
                    break;
                }
                if attempts.is_empty() && !exhausted {
                    stagger.reset_immediately();
                }
            }
        }
        if exhausted && attempts.is_empty() {
            break;
        }
    }
    attempts.abort_all();

    let (ws, chosen_domain) = match winner {
        Some((w, d)) => (Some(w), d),
        None => (None, String::new()),
    };

    match ws {
        Some(w) => {
            if !chosen_domain.is_empty() {
                if crate::balancer::BALANCER.write().update_domain_for_dc(dc, &chosen_domain) {
                    linfo!(" CF домен для DC{} -> {}", dc, chosen_domain);
                }
            }
            note_cf_alive();
            Some((w, chosen_domain))
        }
        None => {
            lwarn!(" CF fallback DC{}{}: все CF домены недоступны", dc, m_tag);
            if !cancel_token.is_cancelled() {
                note_cf_all_failed();
            }
            None
        }
    }
}

fn without_domain(domains: Vec<String>, skipped: &str) -> Vec<String> {
    let key = cf_silence_key(skipped);
    let others: Vec<String> = domains.iter().filter(|d| cf_silence_key(d) != key).cloned().collect();
    if others.is_empty() { domains } else { others }
}

pub(crate) async fn open_next_path(
    dc: i32,
    is_media: bool,
    failed_path: &'static str,
    failed_dst: &str,
    cancel_token: &CancellationToken,
) -> Option<crate::early::OpenedPath> {
    let cf_failed = failed_path == "cf";
    if CFPROXY_ENABLED.load(Ordering::Relaxed) && !cf_dead() {
        let (picked, direct_tried) = if cf_failed {
            cf_with_early_direct(dc, is_media, Some(failed_dst), cancel_token).await
        } else {
            match cfproxy_acquire_ws(dc, is_media, cancel_token).await {
                Some((ws, domain)) => (EarlyPick::Cf(ws, domain), false),
                None => (EarlyPick::Nothing, false),
            }
        };
        match picked {
            EarlyPick::Cf(ws, dst) => return Some(crate::early::OpenedPath { ws, dst, name: "cf" }),
            EarlyPick::Direct(ws, dst) => return Some(crate::early::OpenedPath { ws, dst, name: "direct" }),
            EarlyPick::Nothing if direct_tried => return None,
            EarlyPick::Nothing => {}
        }
    }
    if direct_rejected(dc) || (cf_failed && !cf_failover()) {
        return None;
    }
    let target = resolve_configured_target(dc, is_media)?;
    let domains = ws_domains(dc, is_media);
    let (direct, _, _) = connect_direct_ws(&target, &domains, crate::cffront::DIRECT_FAST_TIMEOUT).await;
    direct.map(|ws| crate::early::OpenedPath { ws, dst: target, name: "direct" })
}

// ---------------------------------------------------------------------------
// doFallback — теперь CF не "съедает" conn при провале; при неуспехе CF
// тот же conn уходит в TCP fallback (1-в-1 как Go doFallback).
// ---------------------------------------------------------------------------

pub async fn do_fallback(
    conn: TcpStream,
    relay_init: &[u8],
    label: String,
    dc: i32,
    is_media: bool,
    splitter: Option<MsgSplitter>,
    clt_dec: &TrackedStream,
    clt_enc: &TrackedStream,
    tg_enc: &TrackedStream,
    tg_dec: &TrackedStream,
    cancel_token: CancellationToken,
) -> bool {
    // Clone streams (как Go Clone())
    let clt_dec = clt_dec.clone_state();
    let clt_enc = clt_enc.clone_state();
    let tg_enc = tg_enc.clone_state();
    let tg_dec = tg_dec.clone_state();

    let fallback_dst = resolve_fallback_target(dc, is_media);
    let use_cf = CFPROXY_ENABLED.load(Ordering::Relaxed);
    let skip_dead_cf = use_cf && cf_dead();
    if skip_dead_cf {
        ldebug!("Сеанс {}: Cloudflare сейчас не отвечает, сразу прямой путь", session_tag());
    }

    let mut direct_tried = false;
    let mut early_direct: Option<(RawWebSocket, String)> = None;

    if use_cf && !skip_dead_cf {
        cf_pool_mark_used(dc);

        let mut ready: Option<(RawWebSocket, String)> = None;
        while let Some((ws, domain)) = cf_pool_take(dc) {
            if ws.send(relay_init).await.is_ok() {
                ldebug!("Сеанс {}: Cloudflare из пула ({})", session_tag(), domain);
                ready = Some((ws, domain));
                break;
            }
            ldebug!("Сеанс {}: соединение Cloudflare из пула оказалось мёртвым ({})", session_tag(), domain);
            ws.close().await;
        }
        if ready.is_none() {
            let acquire_started = std::time::Instant::now();
            ldebug!("Сеанс {}: пул Cloudflare пуст, подключаюсь заново", session_tag());
            let (picked, tried) = cf_with_early_direct(dc, is_media, None, &cancel_token).await;
            direct_tried = tried;
            match picked {
                EarlyPick::Cf(ws, domain) => {
                    if ws.send(relay_init).await.is_ok() {
                        ldebug!(
                            "Сеанс {}: Cloudflare открылся за {} мс ({})",
                            session_tag(),
                            acquire_started.elapsed().as_millis(),
                            domain
                        );
                        ready = Some((ws, domain));
                    } else {
                        ldebug!("Сеанс {}: Cloudflare открылся, но отправить не вышло ({})", session_tag(), domain);
                        ws.close().await;
                    }
                }
                EarlyPick::Direct(ws, target) => {
                    ldebug!(
                        "Сеанс {}: прямой путь открылся раньше Cloudflare за {} мс",
                        session_tag(),
                        acquire_started.elapsed().as_millis()
                    );
                    early_direct = Some((ws, target));
                }
                EarlyPick::Nothing => {
                    lwarn!(
                        "Сеанс {}: Cloudflare не открылся за {} мс",
                        session_tag(),
                        acquire_started.elapsed().as_millis()
                    );
                }
            }
        }
        cf_pool_refill_async(dc);

        if let Some((ws, chosen_domain)) = ready {
            STATS.connections_cfproxy.fetch_add(1, Ordering::Relaxed);
            linfo!(" DC{}{} подключен через CF", dc, media_tag(is_media));

            bridge_ws(
                conn,
                ws,
                label,
                dc,
                chosen_domain,
                443,
                is_media,
                splitter,
                clt_dec,
                clt_enc,
                tg_enc,
                tg_dec,
                cancel_token,
                "cf",
            )
            .await;
            return true;
        }
        // CF не дал ws — conn НЕ тронут, идём в TCP fallback ниже.
    }

    if let Some((ws, target)) = early_direct {
        if ws.send(relay_init).await.is_ok() {
            STATS.connections_ws.fetch_add(1, Ordering::Relaxed);
            linfo!(" DC{}{} подключен напрямую, Cloudflare не успел", dc, media_tag(is_media));
            bridge_ws(
                conn,
                ws,
                label,
                dc,
                target,
                443,
                is_media,
                splitter,
                clt_dec,
                clt_enc,
                tg_enc,
                tg_dec,
                cancel_token,
                "direct",
            )
            .await;
            return true;
        }
        ws.close().await;
    }

    let cf_down = cf_dead();
    if cf_failover() && !direct_tried && (cf_down || !direct_rejected(dc)) {
        if let Some(target) = resolve_configured_target(dc, is_media) {
            let domains = ws_domains(dc, is_media);
            ldebug!("Сеанс {}: Cloudflare не помог, пробую прямой путь", session_tag());
            let direct_timeout = if cf_down { CF_DEAD_DIRECT_TIMEOUT } else { crate::cffront::DIRECT_FAST_TIMEOUT };
            let (direct, _, _) = connect_direct_ws(&target, &domains, direct_timeout).await;
            if let Some(ws) = direct {
                if ws.send(relay_init).await.is_ok() {
                    STATS.connections_ws.fetch_add(1, Ordering::Relaxed);
                    crate::cffront::mark_direct_ok((dc, is_media_int(is_media)));
                    linfo!(" DC{}{} подключен напрямую после Cloudflare", dc, media_tag(is_media));
                    bridge_ws(
                        conn,
                        ws,
                        label,
                        dc,
                        target,
                        443,
                        is_media,
                        splitter,
                        clt_dec,
                        clt_enc,
                        tg_enc,
                        tg_dec,
                        cancel_token,
                        "direct",
                    )
                    .await;
                    return true;
                }
                ws.close().await;
            }
        }
    }

    if !use_cf {
        ldebug!("Сеанс {}: Cloudflare выключен в настройках", session_tag());
    }
    if !fallback_dst.is_empty() {
        ldebug!("Сеанс {}: пробую TCP до {}:443", session_tag(), fallback_dst);
        let connected = tcp_fallback(
            conn,
            &fallback_dst,
            443,
            relay_init,
            label,
            dc,
            is_media,
            clt_dec,
            clt_enc,
            tg_enc,
            tg_dec,
            cancel_token,
        )
        .await;
        if !connected {
            report_no_path(dc, is_media);
        }
        return connected;
    }

    report_no_path(dc, is_media);
    false
}

// ---------------------------------------------------------------------------
// Client handler (dd-only)
// ---------------------------------------------------------------------------

const BAD_HANDSHAKE_HOLD: Duration = Duration::from_secs(4);
const BAD_HANDSHAKE_LOG_GAP_SECS: i64 = 30;
static LAST_BAD_HANDSHAKE_LOG: std::sync::atomic::AtomicI64 = std::sync::atomic::AtomicI64::new(0);

fn warn_bad_handshake_rate_limited() {
    let now = now_unix();
    let last = LAST_BAD_HANDSHAKE_LOG.load(Ordering::Relaxed);
    if now - last < BAD_HANDSHAKE_LOG_GAP_SECS {
        return;
    }
    if LAST_BAD_HANDSHAKE_LOG
        .compare_exchange(last, now, Ordering::Relaxed, Ordering::Relaxed)
        .is_ok()
    {
        lwarn!(" неверное рукопожатие: клиент подключается с другим секретом или не по MTProto (dd)");
    }
}

pub(crate) fn new_relay(proto: u32, dc: i32, is_media: bool) -> ([u8; 64], TrackedStream, TrackedStream) {
    let mut relay_init = [0u8; 64];
    loop {
        rand::thread_rng().fill_bytes(&mut relay_init);
        if relay_init[0] == 0xEF {
            continue;
        }
        let s = &relay_init[..4];
        if s == b"HEAD"
            || s == b"POST"
            || s == b"GET "
            || s == &[0xee, 0xee, 0xee, 0xee]
            || s == &[0xdd, 0xdd, 0xdd, 0xdd]
        {
            continue;
        }
        if relay_init[0] == 0x16
            && relay_init[1] == 0x03
            && relay_init[2] == 0x01
            && relay_init[3] == 0x02
        {
            continue;
        }
        if relay_init[4] == 0 && relay_init[5] == 0 && relay_init[6] == 0 && relay_init[7] == 0 {
            continue;
        }
        break;
    }

    let mut tg_dec_prekey_and_iv = [0u8; 48];
    for i in 0..48 {
        tg_dec_prekey_and_iv[i] = relay_init[8 + 47 - i];
    }

    let mut tg_encryptor = new_aes_ctr(&relay_init[8..40], &relay_init[40..56]);
    let tg_decryptor = new_aes_ctr(&tg_dec_prekey_and_iv[..32], &tg_dec_prekey_and_iv[32..]);

    let mut dc_bytes = [0u8; 2];
    let dc_idx = if is_media { -dc } else { dc };
    LittleEndian::write_u16(&mut dc_bytes, dc_idx as u16);

    let mut tail_plain = [0u8; 8];
    tail_plain[0..4].copy_from_slice(&proto.to_le_bytes());
    tail_plain[4..6].copy_from_slice(&dc_bytes);
    rand::thread_rng().fill_bytes(&mut tail_plain[6..8]);

    let mut encrypted_full = relay_init;
    tg_encryptor.xor(&mut encrypted_full);

    let mut keystream_tail = [0u8; 8];
    for i in 0..8 {
        keystream_tail[i] = encrypted_full[56 + i] ^ relay_init[56 + i];
        relay_init[56 + i] = tail_plain[i] ^ keystream_tail[i];
    }
    (relay_init, tg_encryptor, tg_decryptor)
}

pub async fn handle_client(pool: Arc<WsPool>, mut conn: TcpStream, cancel_token: CancellationToken) {
    STATS.connections_total.fetch_add(1, Ordering::Relaxed);
    STATS.connections_active.fetch_add(1, Ordering::Relaxed);
    struct ActiveGuard;
    impl Drop for ActiveGuard {
        fn drop(&mut self) {
            if STATS.connections_active.load(Ordering::Relaxed) > 0 {
                STATS.connections_active.fetch_sub(1, Ordering::Relaxed);
            }
        }
    }
    let _guard = ActiveGuard;

    let peer = conn
        .peer_addr()
        .map(|a| a.to_string())
        .unwrap_or_else(|_| "unknown".to_string());
    let label = peer;

    let _ = conn.set_nodelay(true);

    let current_secret = PROXY_SECRET.read().clone();
    let secret_bytes = hex::decode(&current_secret).unwrap_or_default();

    // 64-байтный handshake
    let mut handshake = [0u8; 64];
    ldebug!("Сеанс {}: Telegram подключился к прокси", session_tag());
    match tokio::time::timeout(Duration::from_secs(10), conn.read_exact(&mut handshake)).await {
        Ok(Ok(_)) => {
            if let Some(waited) = mark_handshake_received() {
                ldebug!(
                    "Сеанс {}: рукопожатие пришло через {} мс после подключения (это ждал сам Telegram)",
                    session_tag(),
                    waited.as_millis()
                );
            }
        }
        Ok(Err(e)) => {
            ldebug!("Сеанс {}: Telegram закрыл до рукопожатия: {}", session_tag(), e);
            return;
        }
        Err(_) => {
            ldebug!("Сеанс {}: рукопожатие не пришло за 10 с", session_tag());
            return;
        }
    }

    if is_http_transport(&handshake) {
        ldebug!("Сеанс {}: пришёл HTTP вместо MTProto", session_tag());
        STATS.connections_http_reject.fetch_add(1, Ordering::Relaxed);
        let _ = conn
            .write_all(b"HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n")
            .await;
        return;
    }

    let clt_dec_prekey = &handshake[8..40];
    let clt_dec_iv = &handshake[40..56];
    let mut hash_dec = Sha256::new();
    hash_dec.update(clt_dec_prekey);
    hash_dec.update(&secret_bytes);
    let mut clt_decryptor = new_aes_ctr(&hash_dec.finalize(), clt_dec_iv);

    let mut decrypted = handshake;
    clt_decryptor.xor(&mut decrypted);

    let proto_tag = &decrypted[56..60];
    let proto = LittleEndian::read_u32(proto_tag);
    if !valid_proto(proto) {
        ldebug!("Сеанс {}: неверное рукопожатие, proto=0x{:08x}", session_tag(), proto);
        STATS.connections_bad.fetch_add(1, Ordering::Relaxed);
        warn_bad_handshake_rate_limited();
        tokio::select! {
            _ = cancel_token.cancelled() => {}
            _ = tokio::time::sleep(BAD_HANDSHAKE_HOLD) => {}
        }
        return;
    }

    let dc_raw = LittleEndian::read_u16(&decrypted[60..62]) as i16;
    let mut dc = dc_raw as i32;
    if dc < 0 {
        dc = -dc;
    }
    let is_media = dc_raw < 0;
    let m_tag = media_tag(is_media);

    let mut clt_enc_prekey_and_iv = [0u8; 48];
    for i in 0..48 {
        clt_enc_prekey_and_iv[i] = handshake[8 + 47 - i];
    }
    let mut hash_enc = Sha256::new();
    hash_enc.update(&clt_enc_prekey_and_iv[..32]);
    hash_enc.update(&secret_bytes);
    let clt_encryptor = new_aes_ctr(&hash_enc.finalize(), &clt_enc_prekey_and_iv[32..]);

    let (relay_init, tg_encryptor, tg_decryptor) = new_relay(proto, dc, is_media);

    let dc_key = (dc, is_media_int(is_media));
    let now = now_unix_f64();

    let splitter = MsgSplitter::new(&relay_init, proto);

    let target_opt = resolve_configured_target(dc, is_media);
    let dc_configured = target_opt.is_some();
    let target = target_opt.unwrap_or_default();

    let blacklisted = WS_BLACKLIST.read().get(&dc_key).copied().unwrap_or(false);
    let fail_until_log = DC_FAIL_UNTIL.read().get(&dc_key).copied().unwrap_or(0.0);
    ldebug!(
        "Сеанс {}: DC{}{} (raw {}), proto=0x{:08x}, адрес {}, блок 302 {}, пауза ещё {:.0} с, быстрый режим {}, прямой работал {}, CF {}",
        session_tag(),
        dc,
        m_tag,
        dc_raw,
        proto,
        if dc_configured { target.as_str() } else { "не задан" },
        blacklisted,
        (fail_until_log - now).max(0.0),
        crate::cffront::direct_fast_fail(),
        crate::cffront::direct_ok(dc_key),
        CFPROXY_ENABLED.load(Ordering::Relaxed)
    );

    if !dc_configured || blacklisted {
        do_fallback(
            conn,
            &relay_init,
            label,
            dc,
            is_media,
            splitter,
            &clt_decryptor,
            &clt_encryptor,
            &tg_encryptor,
            &tg_decryptor,
            cancel_token,
        )
        .await;
        return;
    }

    let fail_until = DC_FAIL_UNTIL.read().get(&dc_key).copied().unwrap_or(0.0);
    let direct_fast_fail = crate::cffront::direct_fast_fail();
    let ws_timeout = if direct_fast_fail {
        direct_timeout_for(faster_fallback())
    } else if now < fail_until {
        WS_FAIL_TIMEOUT
    } else {
        10.0
    };
    let fail_cooldown = if direct_fast_fail { crate::cffront::DIRECT_FAST_COOLDOWN } else { DC_FAIL_COOLDOWN };

    let domains = ws_domains(dc, is_media);
    let (mut ws_opt, ws_failed_redirect, all_redirects) = if direct_fast_fail {
        let cooling = now < fail_until;
        let sticky = if is_media { sticky_media_path(dc) } else { None };
        let cf_only = avoid_direct(dc);
        if cf_only || sticky == Some(MediaPath::Cloudflare) {
            if cf_only {
                ldebug!(
                    "Сеанс {}: DC{} только через Cloudflare ({})",
                    session_tag(),
                    dc,
                    if cf_priority_active() { "приоритет Cloudflare" } else { "Telegram отверг прямой путь" }
                );
            } else {
                ldebug!("Сеанс {}: медиа DC{} закреплены за Cloudflare, иду туда без гонки", session_tag(), dc);
            }
            do_fallback(
                conn,
                &relay_init,
                label,
                dc,
                is_media,
                splitter,
                &clt_decryptor,
                &clt_encryptor,
                &tg_encryptor,
                &tg_decryptor,
                cancel_token,
            )
            .await;
            return;
        }
        let pooled = if cooling { None } else { pool.get(dc, is_media, target.clone(), domains.clone()).await };
        if let Some(w) = pooled {
            ldebug!("Сеанс {}: взял готовое прямое соединение из пула", session_tag());
            crate::cffront::mark_direct_ok(dc_key);
            (Some(w), false, false)
        } else if !cooling && sticky == Some(MediaPath::Direct) {
            ldebug!("Сеанс {}: медиа DC{} закреплены за прямым путём, иду напрямую без гонки", session_tag(), dc);
            let attempt = connect_direct_ws(&target, &domains, ws_timeout).await;
            if attempt.0.is_none() {
                forget_media_path(dc);
                crate::cffront::forget_direct_ok(dc_key);
            }
            attempt
        } else if !cooling && crate::cffront::direct_ok(dc_key) {
            ldebug!("Сеанс {}: пул пуст, гонка прямой против Cloudflare", session_tag());
            match direct_or_cf_race(&target, &domains, ws_timeout, dc, is_media, &cancel_token).await {
                Some(attempt) => {
                    ldebug!(
                        "Сеанс {}: гонку закончил прямой путь: {}",
                        session_tag(),
                        if attempt.0.is_some() { "открылся" } else { "не открылся" }
                    );
                    if attempt.0.is_none() {
                        crate::cffront::forget_direct_ok(dc_key);
                    }
                    attempt
                }
                None => {
                    ldebug!("Сеанс {}: DC{}{}: Cloudflare ответил раньше прямого", session_tag(), dc, m_tag);
                    do_fallback(
                        conn,
                        &relay_init,
                        label,
                        dc,
                        is_media,
                        splitter,
                        &clt_decryptor,
                        &clt_encryptor,
                        &tg_encryptor,
                        &tg_decryptor,
                        cancel_token,
                    )
                    .await;
                    return;
                }
            }
        } else {
            ldebug!(
                "Сеанс {}: прямой путь пропускаю ({}), сразу запасной",
                session_tag(),
                if cooling { "пауза после провала" } else { "прямой ещё не проверен, проверю в фоне" }
            );
            if !cooling {
                crate::cffront::check_direct_in_background(dc_key, target.clone(), domains.clone());
            }
            do_fallback(
                conn,
                &relay_init,
                label,
                dc,
                is_media,
                splitter,
                &clt_decryptor,
                &clt_encryptor,
                &tg_encryptor,
                &tg_decryptor,
                cancel_token,
            )
            .await;
            return;
        }
    } else if let Some(w) = pool.get(dc, is_media, target.clone(), domains.clone()).await {
        ldebug!("Сеанс {}: взял готовое прямое соединение из пула (старый режим)", session_tag());
        (Some(w), false, false)
    } else {
        ldebug!("Сеанс {}: пул пуст, прямой путь с таймаутом {:.1} с (старый режим)", session_tag(), ws_timeout);
        connect_direct_ws(&target, &domains, ws_timeout).await
    };

    if ws_opt.is_none() {
        lwarn!("Сеанс {}: DC{}{}: все попытки WS провалены (DPI/Интернет)", session_tag(), dc, m_tag);
        if ws_failed_redirect && all_redirects {
            WS_BLACKLIST.write().insert(dc_key, true);
            lwarn!(" DC{}{} заблокирован (302)", dc, m_tag);
        } else {
            DC_FAIL_UNTIL.write().insert(dc_key, now + fail_cooldown);
        }
        let splitter_fb = MsgSplitter::new(&relay_init, proto);
        do_fallback(
            conn,
            &relay_init,
            label,
            dc,
            is_media,
            splitter_fb,
            &clt_decryptor,
            &clt_encryptor,
            &tg_encryptor,
            &tg_decryptor,
            cancel_token,
        )
        .await;
        return;
    }

    // send direct init
    let mut ws = ws_opt.take().unwrap();
    let mut send_ok = ws.send(&relay_init).await.is_ok();
    if send_ok {
        ldebug!(" direct relayInit sent DC{}{}", dc, m_tag);
    } else {
        lwarn!(" direct relayInit write fail DC{}{}: closed", dc, m_tag);
        ws.close().await;

        DC_FAIL_UNTIL.write().insert(dc_key, now + fail_cooldown);

        lwarn!(" direct retry fresh ws DC{}{}", dc, m_tag);
        let (retry_ws, retry_failed_redirect, retry_all_redirects) =
            connect_direct_ws(&target, &domains, ws_timeout).await;
        match retry_ws {
            None => {
                if retry_failed_redirect && retry_all_redirects {
                    WS_BLACKLIST.write().insert(dc_key, true);
                    lwarn!(" DC{}{} заблокирован (302)", dc, m_tag);
                }
                lwarn!(" direct fallback DC{}{}", dc, m_tag);
                let splitter_fb = MsgSplitter::new(&relay_init, proto);
                do_fallback(
                    conn,
                    &relay_init,
                    label,
                    dc,
                    is_media,
                    splitter_fb,
                    &clt_decryptor,
                    &clt_encryptor,
                    &tg_encryptor,
                    &tg_decryptor,
                    cancel_token,
                )
                .await;
                return;
            }
            Some(rws) => {
                if rws.send(&relay_init).await.is_err() {
                    lwarn!(" direct relayInit write fail DC{}{}: closed", dc, m_tag);
                    rws.close().await;
                    lwarn!(" direct fallback DC{}{}", dc, m_tag);
                    let splitter_fb = MsgSplitter::new(&relay_init, proto);
                    do_fallback(
                        conn,
                        &relay_init,
                        label,
                        dc,
                        is_media,
                        splitter_fb,
                        &clt_decryptor,
                        &clt_encryptor,
                        &tg_encryptor,
                        &tg_decryptor,
                        cancel_token,
                    )
                    .await;
                    return;
                }
                ws = rws;
                send_ok = true;
            }
        }
    }
    let _ = send_ok;

    DC_FAIL_UNTIL.write().remove(&dc_key);
    let _ = &pool;
    STATS.connections_ws.fetch_add(1, Ordering::Relaxed);

    bridge_ws(
        conn,
        ws,
        label,
        dc,
        target,
        443,
        is_media,
        splitter,
        clt_decryptor,
        clt_encryptor,
        tg_encryptor,
        tg_decryptor,
        cancel_token,
        "direct",
    )
    .await;
}

// connectDirectWS
pub async fn connect_direct_ws(
    target: &str,
    domains: &[String],
    timeout: f64,
) -> (Option<RawWebSocket>, bool, bool) {
    if domains.is_empty() {
        return (None, false, false);
    }
    let mut ws_failed_redirect = false;
    let mut all_redirects = true;

    for dom in domains {
        let attempt_started = std::time::Instant::now();
        match ws_connect(target, dom, "/apiws", timeout).await {
            Ok(ws) => {
                ldebug!(
                    "Сеанс {}: прямой {} через {} открылся за {} мс",
                    session_tag(),
                    dom,
                    target,
                    attempt_started.elapsed().as_millis()
                );
                return (Some(ws), ws_failed_redirect, false);
            }
            Err(e) => {
                ldebug!(
                    "Сеанс {}: прямой {} через {} не открылся за {} мс: {:?}",
                    session_tag(),
                    dom,
                    target,
                    attempt_started.elapsed().as_millis(),
                    e
                );
                STATS.ws_errors.fetch_add(1, Ordering::Relaxed);
                if let Some(h) = e.handshake() {
                    if h.is_redirect() {
                        ws_failed_redirect = true;
                    } else {
                        all_redirects = false;
                    }
                } else {
                    all_redirects = false;
                }
            }
        }
    }
    (None, ws_failed_redirect, all_redirects)
}

// ---------------------------------------------------------------------------
// Server
// ---------------------------------------------------------------------------

pub async fn run_proxy(
    pool: Arc<WsPool>,
    host: String,
    port: u16,
    dc_opt_map: HashMap<i32, String>,
    cancel_root: CancellationToken,
    listener: TcpListener,
) -> std::io::Result<()> {
    {
        let mut m = DC_OPT.write();
        *m = dc_opt_map.clone();
    }

    start_cfproxy_refresh();
    start_cf_pool_keeper(cancel_root.clone());

    {
        let p = pool.clone();
        let map = dc_opt_map.clone();
        tokio::spawn(async move {
            p.warmup(&map).await;
        });
    }

    linfo!("━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
    linfo!("  TG WS Proxy запущен");
    linfo!("  Адрес: {}:{}", host, port);

    let cancel_stats = cancel_root.clone();
    tokio::spawn(async move {
        let mut interval = tokio::time::interval(Duration::from_secs(60));
        interval.tick().await;
        loop {
            tokio::select! {
                _ = cancel_stats.cancelled() => return,
                _ = interval.tick() => {
                    linfo!(" {}", STATS.summary_ru());
                }
            }
        }
    });

    loop {
        tokio::select! {
            _ = cancel_root.cancelled() => {
                break;
            }
            accept = listener.accept() => {
                match accept {
                    Ok((conn, _)) => {
                        let p = pool.clone();
                        let cancel = cancel_root.child_token();
                        tokio::spawn(SESSION.scope(new_session(), async move {
                            handle_client(p, conn, cancel).await;
                        }));
                    }
                    Err(_) => {
                        continue;
                    }
                }
            }
        }
    }

    drop(listener);
    cancel_root.cancel();
    tokio::time::sleep(Duration::from_millis(100)).await;
    pool.close_all().await;
    Ok(())
}

pub fn parse_cidr_pool(cidrs_str: &str) -> HashMap<i32, String> {
    let mut result = HashMap::new();
    if cidrs_str.trim().is_empty() {
        return result;
    }
    for pair in cidrs_str.split(',') {
        let parts: Vec<&str> = pair.split(':').collect();
        if parts.len() == 2 {
            let dc_raw = parts[0].trim();
            let ip_raw = parts[1].trim();
            if let Ok(dc) = dc_raw.parse::<i32>() {
                if !ip_raw.is_empty() {
                    if let Ok(ip) = ip_raw.parse::<std::net::IpAddr>() {
                        result.insert(dc, ip.to_string());
                    }
                }
            }
        }
    }
    result
}
#[cfg(test)]
mod tests {
    use super::*;

    fn enable_107_flags() {
        crate::cffront::set_direct_fast_fail(true);
        TG_CF_FIRST.store(true, Ordering::Relaxed);
        TG_CF_FAILOVER.store(true, Ordering::Relaxed);
    }

    #[test]
    fn faster_fallback_changes_only_its_own_values() {
        assert_eq!(direct_timeout_for(false), crate::cffront::DIRECT_FAST_TIMEOUT);
        assert_eq!(confirmed_direct_pause_for(false, 0.9), crate::cffront::DIRECT_FAST_COOLDOWN);
        assert_eq!(direct_timeout_for(true), 1.5);
        assert_eq!(confirmed_direct_pause_for(true, 0.0), 3240.0);
        assert_eq!(confirmed_direct_pause_for(true, 1.0), 3960.0);
    }

    #[test]
    fn dropped_cf_domain_is_skipped_unless_it_is_the_only_one() {
        let both = vec!["a.com".to_string(), "b.com".to_string()];
        assert_eq!(without_domain(both, "A.com."), vec!["b.com".to_string()]);
        assert_eq!(without_domain(vec!["a.com".to_string()], "a.com"), vec!["a.com".to_string()]);
    }

    fn packet(payload: &[u8]) -> Vec<u8> {
        let mut out = (payload.len() as u32).to_le_bytes().to_vec();
        out.extend_from_slice(payload);
        out
    }

    #[test]
    fn scanner_finds_444_in_a_later_short_packet() {
        let mut scanner = ReplyStreamScanner::default();
        let mut found = Vec::new();
        let mut stream = packet(&[7u8; 120]);
        stream.extend(packet(&(-444i32).to_le_bytes()));
        let (first, second) = stream.split_at(70);
        scanner.feed(first, &mut found);
        scanner.feed(second, &mut found);
        assert_eq!(found, vec![-444]);
    }

    #[test]
    fn scanner_ignores_error_like_bytes_inside_long_packets() {
        let mut scanner = ReplyStreamScanner::default();
        let mut found = Vec::new();
        let mut payload = (-444i32).to_le_bytes().to_vec();
        payload.extend_from_slice(&[1u8; 100]);
        scanner.feed(&packet(&payload), &mut found);
        assert!(found.is_empty());
    }

    #[test]
    fn dead_cloudflare_lets_direct_go_first_until_telegram_answers() {
        enable_107_flags();
        CFPROXY_PRIORITY.store(true, Ordering::Relaxed);
        CFPROXY_ENABLED.store(true, Ordering::Relaxed);
        *CF_DEAD.lock() = CfDeadState { failures: 0, first: None, until: None };
        assert!(avoid_direct(2));
        note_cf_all_failed();
        assert!(!cf_dead());
        note_cf_all_failed();
        assert!(cf_dead());
        assert!(!avoid_direct(2));
        note_cf_alive();
        assert!(cf_dead());
        note_cf_answered();
        assert!(!cf_dead());
        assert!(avoid_direct(2));
    }

    #[test]
    fn silent_cf_domain_is_skipped_after_three_empty_sessions() {
        enable_107_flags();
        let domain = "silent-test.example";
        assert!(!cf_domain_silent(domain));
        note_cf_silent_session(domain);
        note_cf_silent_session(domain);
        assert!(!cf_domain_silent(domain));
        note_cf_silent_session(domain);
        assert!(cf_domain_silent(domain));
        note_cf_reply(domain);
        assert!(cf_domain_silent(domain));
    }

    #[test]
    fn reply_before_threshold_resets_silent_count() {
        enable_107_flags();
        let domain = "reply-test.example";
        note_cf_silent_session(domain);
        note_cf_silent_session(domain);
        note_cf_reply(domain);
        note_cf_silent_session(domain);
        note_cf_silent_session(domain);
        assert!(!cf_domain_silent(domain));
    }
}
