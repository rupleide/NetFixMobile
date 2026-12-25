use crate::config::*;
use crate::crypto::{MsgSplitter, TrackedStream};
use crate::proxy::{new_relay, open_next_path, session_tag, SessionTrace};
use crate::ws::{RawWebSocket, WsError};
use crate::{linfo, lwarn};
use std::future::Future;
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::{Duration, Instant};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::tcp::{OwnedReadHalf, OwnedWriteHalf};
use tokio::net::TcpStream;
use tokio_util::sync::CancellationToken;

const RETRY_WINDOW: Duration = Duration::from_secs(15);
const RETRY_OPEN_LIMIT: Duration = Duration::from_secs(10);
const REPLAY_LIMIT_BYTES: usize = 256 * 1024;

pub struct OpenedPath {
    pub ws: RawWebSocket,
    pub dst: String,
    pub name: &'static str,
}

pub struct ClientKeys {
    pub dec: TrackedStream,
    pub enc: TrackedStream,
}

pub struct ServerKeys {
    out: Outgoing,
    dec: TrackedStream,
}

struct Outgoing {
    enc: TrackedStream,
    splitter: Option<MsgSplitter>,
}

impl Outgoing {
    fn wrap(&mut self, plain: &mut [u8]) -> Vec<Vec<u8>> {
        self.enc.xor(plain);
        match self.splitter.as_mut() {
            Some(splitter) => splitter.split(plain),
            None => vec![plain.to_vec()],
        }
    }

    fn flush(&mut self) -> Vec<Vec<u8>> {
        self.splitter.as_mut().map(|splitter| splitter.flush()).unwrap_or_default()
    }
}

struct Replay {
    plain: Vec<u8>,
    recording: bool,
}

impl Replay {
    fn new(recording: bool) -> Self {
        Self { plain: Vec::new(), recording }
    }

    fn record(&mut self, chunk: &[u8]) {
        if !self.recording {
            return;
        }
        if self.plain.len() + chunk.len() > REPLAY_LIMIT_BYTES {
            self.stop();
            return;
        }
        self.plain.extend_from_slice(chunk);
    }

    fn stop(&mut self) {
        self.recording = false;
        self.plain = Vec::new();
    }
}

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
enum End {
    ClientLeft,
    ServerLeft,
    Silent,
    Stopped,
}

fn can_retry(end: End, answered: bool, replay: &Replay, lived: Duration) -> bool {
    end == End::ServerLeft && !answered && replay.recording && !replay.plain.is_empty() && lived <= RETRY_WINDOW
}

async fn pump(
    reader: &mut OwnedReadHalf,
    writer: &mut OwnedWriteHalf,
    ws: &RawWebSocket,
    client: &mut ClientKeys,
    server: &mut ServerKeys,
    replay: &mut Replay,
    trace: &SessionTrace,
    cancel: &CancellationToken,
) -> (End, bool) {
    let stop = CancellationToken::new();
    let answered = AtomicBool::new(false);
    let last_activity = parking_lot::Mutex::new(Instant::now());
    let end: parking_lot::Mutex<Option<End>> = parking_lot::Mutex::new(None);
    let finish = |how: End, reason: String| {
        {
            let mut slot = end.lock();
            if slot.is_none() {
                *slot = Some(how);
                trace.closed_by(reason);
            }
        }
        stop.cancel();
    };
    let client_dec = &mut client.dec;
    let client_enc = &mut client.enc;
    let out = &mut server.out;
    let server_dec = &mut server.dec;

    let up = async {
        let mut buf = vec![0u8; WS_BRIDGE_CHUNK_SIZE];
        loop {
            let read = tokio::select! {
                _ = cancel.cancelled() => { finish(End::Stopped, "прокси остановлен".to_string()); break },
                _ = stop.cancelled() => break,
                r = tokio::time::timeout(BRIDGE_READ_TIMEOUT, reader.read(&mut buf)) => r,
            };
            let n = match read {
                Ok(Ok(0)) => {
                    let tail = out.flush();
                    if !tail.is_empty() {
                        let _ = ws.send_batch(&tail).await;
                    }
                    finish(End::ClientLeft, "Telegram закрыл соединение".to_string());
                    break;
                }
                Ok(Ok(n)) => n,
                Ok(Err(e)) => { finish(End::ClientLeft, format!("ошибка чтения от Telegram: {}", e)); break },
                Err(_) => { finish(End::Silent, format!("Telegram молчал {} с", BRIDGE_READ_TIMEOUT.as_secs())); break },
            };
            let chunk = &mut buf[..n];
            STATS.bytes_up.fetch_add(n as i64, Ordering::Relaxed);
            trace.on_up(n);
            *last_activity.lock() = Instant::now();
            client_dec.xor(chunk);
            if answered.load(Ordering::Relaxed) {
                replay.stop();
            } else {
                replay.record(chunk);
            }
            let parts = out.wrap(chunk);
            let sent = tokio::select! {
                _ = stop.cancelled() => break,
                r = ws.send_batch(&parts) => r,
            };
            if sent.is_err() {
                finish(End::ServerLeft, "не удалось отправить серверу".to_string());
                break;
            }
        }
    };

    let down = async {
        loop {
            let received = tokio::select! {
                _ = cancel.cancelled() => { finish(End::Stopped, "прокси остановлен".to_string()); break },
                _ = stop.cancelled() => break,
                r = ws.recv_with_timeout(BRIDGE_READ_TIMEOUT) => r,
            };
            let mut data = match received {
                Ok(d) if d.is_empty() => continue,
                Ok(d) => d,
                Err(WsError::Timeout) => { finish(End::Silent, "сервер молчал".to_string()); break },
                Err(e) => { finish(End::ServerLeft, format!("сервер: {:?}", e)); break },
            };
            answered.store(true, Ordering::Relaxed);
            STATS.bytes_down.fetch_add(data.len() as i64, Ordering::Relaxed);
            *last_activity.lock() = Instant::now();
            server_dec.xor(&mut data);
            trace.on_down(&data);
            client_enc.xor(&mut data);
            if let Err(e) = writer.write_all(&data).await {
                finish(End::ClientLeft, format!("не удалось отдать Telegram: {}", e));
                break;
            }
        }
    };

    let ping = async {
        let mut interval = tokio::time::interval(BRIDGE_PING_INTERVAL);
        interval.tick().await;
        loop {
            tokio::select! {
                _ = stop.cancelled() => break,
                _ = interval.tick() => {
                    let idle = last_activity.lock().elapsed();
                    if idle > BRIDGE_PING_INTERVAL && ws.send_ping().await.is_err() {
                        finish(End::ServerLeft, "ping серверу не прошёл".to_string());
                        break;
                    }
                }
            }
        }
    };

    tokio::join!(up, down, ping);
    let how = (*end.lock()).unwrap_or(End::Stopped);
    (how, answered.load(Ordering::Relaxed))
}

async fn wait_while_client_stays<T>(
    reader: &mut OwnedReadHalf,
    cancel: &CancellationToken,
    work: impl Future<Output = Option<T>>,
) -> Option<T> {
    tokio::pin!(work);
    let deadline = tokio::time::sleep(RETRY_OPEN_LIMIT);
    tokio::pin!(deadline);
    let mut watching = true;
    let mut byte = [0u8; 1];
    loop {
        tokio::select! {
            _ = cancel.cancelled() => return None,
            _ = &mut deadline => return None,
            result = &mut work => return result,
            seen = reader.peek(&mut byte), if watching => match seen {
                Ok(0) | Err(_) => return None,
                Ok(_) => watching = false,
            },
        }
    }
}

async fn start_again(ws: &RawWebSocket, init: &[u8], server: &mut ServerKeys, mut plain: Vec<u8>) -> bool {
    if ws.send(init).await.is_err() {
        return false;
    }
    let parts = server.out.wrap(&mut plain);
    ws.send_batch(&parts).await.is_ok()
}

async fn run<F, Fut>(
    conn: TcpStream,
    first: OpenedPath,
    dc: i32,
    is_media: bool,
    mut client: ClientKeys,
    mut server: ServerKeys,
    cancel: CancellationToken,
    open_next: F,
) where
    F: FnOnce(&'static str, String) -> Fut,
    Fut: Future<Output = Option<OpenedPath>>,
{
    let (mut reader, mut writer) = conn.into_split();
    let proto = server.out.splitter.as_ref().map(|splitter| splitter.proto_tag());
    let mut replay = Replay::new(proto.is_some());
    let started = Instant::now();
    let trace = SessionTrace::new(first.name, dc, is_media, &first.dst);
    let (end, answered) = pump(
        &mut reader, &mut writer, &first.ws, &mut client, &mut server, &mut replay, &trace, &cancel,
    )
    .await;
    first.ws.close().await;
    trace.finish();
    let Some(proto) = proto else { return };
    if !can_retry(end, answered, &replay, started.elapsed()) {
        return;
    }

    linfo!("Сеанс {}: обрыв до первого ответа, пробую другой путь", session_tag());
    let opened = wait_while_client_stays(&mut reader, &cancel, open_next(first.name, first.dst)).await;
    let Some(next) = opened else {
        lwarn!("Сеанс {}: повтор не удался, другого пути нет", session_tag());
        return;
    };
    let (init, enc, dec) = new_relay(proto, dc, is_media);
    server = ServerKeys::new(MsgSplitter::new(&init, proto), enc, dec);
    let plain = std::mem::take(&mut replay.plain);
    replay.stop();
    if !start_again(&next.ws, &init, &mut server, plain).await {
        lwarn!("Сеанс {}: повтор не удался, новый путь тоже оборвался", session_tag());
        next.ws.close().await;
        return;
    }
    if next.name == "cf" {
        STATS.connections_cfproxy.fetch_add(1, Ordering::Relaxed);
    } else {
        STATS.connections_ws.fetch_add(1, Ordering::Relaxed);
    }
    let trace = SessionTrace::new(next.name, dc, is_media, &next.dst);
    pump(
        &mut reader, &mut writer, &next.ws, &mut client, &mut server, &mut replay, &trace, &cancel,
    )
    .await;
    next.ws.close().await;
    trace.finish();
}

impl ServerKeys {
    pub fn new(splitter: Option<MsgSplitter>, enc: TrackedStream, dec: TrackedStream) -> Self {
        Self { out: Outgoing { enc, splitter }, dec }
    }
}

pub async fn bridge(
    conn: TcpStream,
    first: OpenedPath,
    dc: i32,
    is_media: bool,
    client: ClientKeys,
    server: ServerKeys,
    cancel: CancellationToken,
) {
    let cancel_open = cancel.clone();
    run(conn, first, dc, is_media, client, server, cancel, |path, dst| async move {
        open_next_path(dc, is_media, path, &dst, &cancel_open).await
    })
    .await;
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::crypto::new_aes_ctr;
    use std::sync::Arc;

    const PADDED: u32 = 0xDDDDDDDD;
    const INTERMEDIATE: u32 = 0xEEEEEEEE;
    const ABRIDGED: u32 = 0xEFEFEFEF;

    fn packets(proto: u32, sizes: &[usize]) -> Vec<u8> {
        let mut out = Vec::new();
        for (index, size) in sizes.iter().enumerate() {
            if proto == ABRIDGED {
                let words = size / 4;
                if words < 0x7f {
                    out.push(words as u8);
                } else {
                    out.push(0x7f);
                    out.extend_from_slice(&(words as u32).to_le_bytes()[..3]);
                }
                out.extend(std::iter::repeat(index as u8 + 1).take(words * 4));
            } else {
                out.extend_from_slice(&(*size as u32).to_le_bytes());
                out.extend(std::iter::repeat(index as u8 + 1).take(*size));
            }
        }
        out
    }

    fn server_ciphers(init: &[u8]) -> (TrackedStream, TrackedStream) {
        let mut dec = new_aes_ctr(&init[8..40], &init[40..56]);
        let mut head = init.to_vec();
        dec.xor(&mut head);
        let reversed: Vec<u8> = init[8..56].iter().rev().copied().collect();
        (dec, new_aes_ctr(&reversed[..32], &reversed[32..]))
    }

    fn client_pair() -> (ClientKeys, TrackedStream, TrackedStream) {
        let (up_key, up_iv, down_key, down_iv) = ([1u8; 32], [2u8; 16], [3u8; 32], [4u8; 16]);
        (
            ClientKeys { dec: new_aes_ctr(&up_key, &up_iv), enc: new_aes_ctr(&down_key, &down_iv) },
            new_aes_ctr(&up_key, &up_iv),
            new_aes_ctr(&down_key, &down_iv),
        )
    }

    fn server_keys(proto: u32) -> (Vec<u8>, ServerKeys) {
        let (init, enc, dec) = new_relay(proto, 2, false);
        (init.to_vec(), ServerKeys::new(MsgSplitter::new(&init, proto), enc, dec))
    }

    fn ws_pair() -> (RawWebSocket, RawWebSocket) {
        let (a, b) = tokio::io::duplex(1024 * 1024);
        (RawWebSocket::from_stream(Box::new(a)), RawWebSocket::from_stream(Box::new(b)))
    }

    async fn tcp_pair() -> (TcpStream, TcpStream) {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let client = TcpStream::connect(listener.local_addr().unwrap()).await.unwrap();
        (client, listener.accept().await.unwrap().0)
    }

    async fn receive_plain(ws: &RawWebSocket, dec: &mut TrackedStream, want: usize) -> Vec<u8> {
        let mut got = Vec::new();
        while got.len() < want {
            let mut frame = ws.recv_with_timeout(Duration::from_secs(5)).await.unwrap();
            dec.xor(&mut frame);
            got.extend(frame);
        }
        got
    }

    async fn replay_after(proto: u32, dropped_after: usize) {
        let (mut app, proxy_side) = tcp_pair().await;
        let (keys, mut app_enc, mut app_dec) = client_pair();
        let (_, server) = server_keys(proto);
        let (first_ws, first_server) = ws_pair();
        let (next_ws, next_server) = ws_pair();
        let task = tokio::spawn(run(
            proxy_side,
            OpenedPath { ws: first_ws, dst: "one".to_string(), name: "test" },
            2,
            false,
            keys,
            server,
            CancellationToken::new(),
            |_, _| async move { Some(OpenedPath { ws: next_ws, dst: "two".to_string(), name: "test2" }) },
        ));

        let plain = packets(proto, &[40, 700, 20_000, 64, 1200]);
        let mut wire = plain.clone();
        app_enc.xor(&mut wire);
        app.write_all(&wire[..dropped_after]).await.unwrap();
        tokio::time::sleep(Duration::from_millis(50)).await;
        first_server.close().await;
        drop(first_server);

        let init = next_server.recv_with_timeout(Duration::from_secs(5)).await.unwrap();
        assert_eq!(init.len(), 64);
        let (mut dec, mut enc) = server_ciphers(&init);
        let mut head = init.clone();
        new_aes_ctr(&init[8..40], &init[40..56]).xor(&mut head);
        assert_eq!(&head[56..60], &proto.to_le_bytes());
        assert_eq!(&head[60..62], &2u16.to_le_bytes());

        app.write_all(&wire[dropped_after..]).await.unwrap();
        assert_eq!(receive_plain(&next_server, &mut dec, plain.len()).await, plain);

        for answer in [vec![9u8; 100], vec![8u8; 30_000]] {
            let mut sealed = answer.clone();
            enc.xor(&mut sealed);
            next_server.send(&sealed).await.unwrap();
            let mut got = vec![0u8; answer.len()];
            app.read_exact(&mut got).await.unwrap();
            app_dec.xor(&mut got);
            assert_eq!(got, answer);
        }
        drop(app);
        tokio::time::timeout(Duration::from_secs(5), task).await.unwrap().unwrap();
    }

    #[tokio::test]
    async fn replayed_stream_is_exact_for_every_transport_and_cut() {
        for proto in [PADDED, INTERMEDIATE, ABRIDGED] {
            for cut in [1, 3, 44, 45, 500, 9_000, 21_000] {
                replay_after(proto, cut).await;
            }
        }
    }

    async fn retries_when(answer_first: bool, app_leaves: bool) -> bool {
        let (mut app, proxy_side) = tcp_pair().await;
        let (keys, mut app_enc, _) = client_pair();
        let (_, server) = server_keys(PADDED);
        let (first_ws, first_server) = ws_pair();
        let called = Arc::new(AtomicBool::new(false));
        let seen = called.clone();
        let task = tokio::spawn(run(
            proxy_side,
            OpenedPath { ws: first_ws, dst: "one".to_string(), name: "test" },
            2,
            false,
            keys,
            server,
            CancellationToken::new(),
            move |_, _| async move {
                seen.store(true, Ordering::Relaxed);
                None
            },
        ));
        let mut wire = packets(PADDED, &[40]);
        app_enc.xor(&mut wire);
        app.write_all(&wire).await.unwrap();
        first_server.recv_with_timeout(Duration::from_secs(5)).await.unwrap();
        if answer_first {
            first_server.send(&[1, 2, 3, 4]).await.unwrap();
            let mut got = [0u8; 4];
            app.read_exact(&mut got).await.unwrap();
        }
        if app_leaves {
            app.shutdown().await.unwrap();
            tokio::time::sleep(Duration::from_millis(50)).await;
        }
        first_server.close().await;
        drop(first_server);
        tokio::time::timeout(Duration::from_secs(5), task).await.unwrap().unwrap();
        called.load(Ordering::Relaxed)
    }

    #[tokio::test]
    async fn retry_happens_only_before_the_first_answer() {
        assert!(retries_when(false, false).await);
        assert!(!retries_when(true, false).await);
        assert!(!retries_when(false, true).await);
    }

    #[tokio::test]
    async fn waiting_for_a_new_path_ends_when_the_app_leaves() {
        let (app, proxy_side) = tcp_pair().await;
        let (mut reader, _writer) = proxy_side.into_split();
        drop(app);
        let work = std::future::pending::<Option<()>>();
        let cancel = CancellationToken::new();
        let waited = tokio::time::timeout(Duration::from_secs(2), wait_while_client_stays(&mut reader, &cancel, work)).await;
        assert_eq!(waited.unwrap(), None);
    }

    #[test]
    fn replay_is_refused_when_it_would_be_incomplete() {
        let mut replay = Replay::new(true);
        assert!(!can_retry(End::ServerLeft, false, &replay, Duration::ZERO));
        replay.record(&[1; 100]);
        assert!(can_retry(End::ServerLeft, false, &replay, Duration::ZERO));
        assert!(!can_retry(End::ServerLeft, true, &replay, Duration::ZERO));
        assert!(!can_retry(End::ClientLeft, false, &replay, Duration::ZERO));
        assert!(!can_retry(End::Silent, false, &replay, Duration::ZERO));
        assert!(!can_retry(End::ServerLeft, false, &replay, RETRY_WINDOW + Duration::from_secs(1)));
        replay.record(&vec![1; REPLAY_LIMIT_BYTES]);
        assert!(!can_retry(End::ServerLeft, false, &replay, Duration::ZERO));
        replay.record(&[1; 10]);
        assert!(!can_retry(End::ServerLeft, false, &replay, Duration::ZERO));
    }
}
