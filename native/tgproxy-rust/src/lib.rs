pub mod cffront;
pub mod cfproxy;
pub mod config;
pub mod crypto;
pub mod early;
pub mod proxy;
pub mod ws;
pub mod balancer;

use config::*;
use once_cell::sync::OnceCell;
use parking_lot::Mutex;
use proxy::{parse_cidr_pool, run_proxy, WsPool};
use std::collections::HashMap;
use std::ffi::{CStr, CString};
use std::os::raw::{c_char, c_int};
use std::sync::atomic::Ordering;
use std::sync::Arc;
use tokio::runtime::Runtime;
use tokio_util::sync::CancellationToken;

// Глобальный рантайм — никогда не дропается
static RUNTIME: OnceCell<Runtime> = OnceCell::new();

struct ProxyState {
    pool: Arc<WsPool>,
    handle: tokio::task::JoinHandle<()>,
    cancel_tasks: CancellationToken,
}

static STATE: OnceCell<Mutex<Option<ProxyState>>> = OnceCell::new();

fn state_cell() -> &'static Mutex<Option<ProxyState>> {
    STATE.get_or_init(|| Mutex::new(None))
}

fn runtime() -> &'static Runtime {
    RUNTIME.get_or_init(|| {
        // Многопоточный рантайм, кол-во воркеров адекватно мобиле
        tokio::runtime::Builder::new_multi_thread()
            .worker_threads(4)
            .thread_name("tgwsproxy-rt")
            .enable_all()
            .build()
            .expect("failed to build global tokio runtime")
    })
}

fn cstr_to_string(p: *const c_char) -> String {
    if p.is_null() {
        return String::new();
    }
    unsafe { CStr::from_ptr(p).to_string_lossy().into_owned() }
}

// ---------------------------------------------------------------------------
// Exports
// ---------------------------------------------------------------------------

/// # Safety
/// Указатели должны быть валидными C-строками (или null).
#[unsafe(no_mangle)]
pub unsafe extern "C" fn StartProxy(
    c_host: *const c_char,
    port: c_int,
    c_dc_ips: *const c_char,
    c_secret: *const c_char,
    verbose: c_int,
) -> c_int {
    let cell = state_cell();
    let mut guard = cell.lock();

    if guard.is_some() {
        return -1;
    }

    let host = cstr_to_string(c_host);
    let go_port = port as u16;
    let dc_ips_str = cstr_to_string(c_dc_ips);
    let secret_str = cstr_to_string(c_secret);
    let is_verbose = verbose != 0;

    init_logging(is_verbose);
    cfproxy::clear_cfproxy_429_cooldowns();
    proxy::forget_direct_rejections();

    if secret_str.len() == 32 {
        if hex::decode(&secret_str).is_ok() {
            *PROXY_SECRET.write() = secret_str.clone();
        }
    }

    cfproxy::init_cfproxy_domains();

    let dc_opt_map: HashMap<i32, String> = parse_cidr_pool(&dc_ips_str);

    let rt = runtime();
    let cancel_tasks = CancellationToken::new();
    let pool = Arc::new(WsPool::new(cancel_tasks.clone()));

    // Канал готовности: ждём успешного bind перед возвратом
    let (tx, rx) = std::sync::mpsc::channel::<Result<(), String>>();

    let pool_task = pool.clone();
    let host_task = host.clone();
    let map_task = dc_opt_map.clone();
    let cancel_root = cancel_tasks.clone();

    let handle = rt.spawn(async move {
        // Предварительный bind для сигнала готовности
        let addr = format!("{}:{}", host_task, go_port);
        match tokio::net::TcpListener::bind(&addr).await {
            Ok(listener) => {
                let _ = tx.send(Ok(()));
                if let Err(e) =
                    run_proxy(pool_task, host_task, go_port, map_task, cancel_root, listener).await
                {
                    lerror!("listen on {}: {}", addr, e);
                }
            }
            Err(e) => {
                let _ = tx.send(Err(format!("listen on {}: {}", addr, e)));
            }
        }
    });

    // Ждём результат bind
    match rx.recv() {
        Ok(Ok(())) => {}
        Ok(Err(_)) => {
            handle.abort();
            return -3;
        }
        Err(_) => {
            handle.abort();
            return -3;
        }
    }

    *guard = Some(ProxyState {
        pool,
        handle,
        cancel_tasks,
    });

    0
}

#[unsafe(no_mangle)]
pub extern "C" fn StopProxy() -> c_int {
    let cell = state_cell();
    let mut guard = cell.lock();

    let state = match guard.take() {
        Some(s) => s,
        None => return -1,
    };

    // graceful shutdown — НЕ дропаем рантайм
    linfo!("StopProxy: cancelling all tasks");
    state.cancel_tasks.cancel();

    let rt = runtime();
    let pool = state.pool.clone();
    let handle = state.handle;
    let cf_sockets = proxy::cf_pool_drain();
    rt.block_on(async move {
        for ws in cf_sockets {
            tokio::spawn(async move {
                ws.close().await;
            });
        }
        linfo!("StopProxy: waiting for proxy tasks to finish (max 2s)");
        let _ = tokio::time::timeout(std::time::Duration::from_secs(2), handle).await;
        linfo!("StopProxy: closing pool connections");
        pool.close_all().await;
        linfo!("StopProxy: done");
    });

    STATS.reset();
    WS_BLACKLIST.write().clear();
    DC_FAIL_UNTIL.write().clear();
    cfproxy::clear_cfproxy_429_cooldowns();

    linfo!("StopProxy: exit");
    0
}

#[unsafe(no_mangle)]
pub extern "C" fn FlushPools() {
    let cf_sockets = proxy::cf_pool_drain();
    let ws_pool = state_cell().lock().as_ref().map(|s| s.pool.clone());
    runtime().spawn(async move {
        for ws in cf_sockets {
            ws.close().await;
        }
        if let Some(pool) = ws_pool {
            pool.close_all().await;
        }
        tokio::time::sleep(std::time::Duration::from_millis(1500)).await;
        proxy::cf_pool_refill_active();
        if let Some(pool) = state_cell().lock().as_ref().map(|s| s.pool.clone()) {
            proxy::rewarm(pool);
        }
    });
}

#[unsafe(no_mangle)]
pub extern "C" fn SetPowerSave(enabled: c_int) {
    let saving = enabled != 0;
    let was_saving = POWER_SAVE.swap(saving, Ordering::Relaxed);
    if saving == was_saving {
        return;
    }
    linfo!("PowerSave: {}", if saving { "on" } else { "off" });
    if saving {
        let cf_sockets = proxy::cf_pool_drain();
        let ws_pool = state_cell().lock().as_ref().map(|s| s.pool.clone());
        runtime().spawn(async move {
            for ws in cf_sockets {
                ws.close().await;
            }
            if let Some(pool) = ws_pool {
                pool.close_all().await;
            }
        });
    } else {
        let ws_pool = state_cell().lock().as_ref().map(|s| s.pool.clone());
        runtime().spawn(async move {
            proxy::cf_pool_refill_active();
            if let Some(pool) = ws_pool {
                proxy::rewarm(pool);
            }
        });
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn SetPoolSize(size: c_int) {
    let mut n = size;
    if n < 2 {
        n = 2;
    }
    if n > 16 {
        n = 16;
    }
    POOL_SIZE.store(n, Ordering::Relaxed);
}

/// # Safety
/// `c_cache_dir` — валидная C-строка или null.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn SetCfProxyCacheDir(c_cache_dir: *const c_char) {
    let dir = cstr_to_string(c_cache_dir);
    CFPROXY.write().cache_dir = dir.trim().to_string();
}

/// # Safety
/// `c_user_domain` — валидная C-строка или null.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn SetCfProxyConfig(
    enabled: c_int,
    priority: c_int,
    c_user_domain: *const c_char,
) {
    CFPROXY_ENABLED.store(enabled != 0, Ordering::Relaxed);
    CFPROXY_PRIORITY.store(priority != 0, Ordering::Relaxed);
    let user_domain = cstr_to_string(c_user_domain);
    let custom = crate::cfproxy::parse_custom_worker(&user_domain);

    let mut cfg = CFPROXY.write();
    cfg.user_domain = user_domain.clone();
    cfg.custom_worker = custom.clone();

    if let Some(cw) = custom {
        cfg.domains = vec![cw.host.clone()];
        cfg.active = cw.host.clone();
        crate::balancer::BALANCER.write().update_domains_list(&cfg.domains);
    } else if !user_domain.is_empty() {
        cfg.domains = vec![user_domain.clone()];
        cfg.active = user_domain.clone();
        crate::balancer::BALANCER.write().update_domains_list(&cfg.domains);
    } else {
        drop(cfg);
        crate::cfproxy::init_cfproxy_domains();
    }
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn SetCfFrontIps(c_ips: *const c_char) {
    let ips = cstr_to_string(c_ips)
        .split(',')
        .map(|ip| ip.trim().to_string())
        .filter(|ip| ip.parse::<std::net::IpAddr>().is_ok())
        .collect();
    cffront::set_front_ips(ips);
}

#[unsafe(no_mangle)]
pub extern "C" fn SetCfPlainFirst(enabled: c_int) {
    cffront::set_plain_first(enabled != 0);
}

#[unsafe(no_mangle)]
pub extern "C" fn ForgetCfFront() {
    cffront::forget_network_state();
}

#[unsafe(no_mangle)]
pub extern "C" fn SetDirectFastFail(enabled: c_int) {
    cffront::set_direct_fast_fail(enabled != 0);
}

#[unsafe(no_mangle)]
pub extern "C" fn SetTgCfFirst(enabled: c_int) {
    TG_CF_FIRST.store(enabled != 0, Ordering::Relaxed);
}

#[unsafe(no_mangle)]
pub extern "C" fn SetTgCfFailover(enabled: c_int) {
    TG_CF_FAILOVER.store(enabled != 0, Ordering::Relaxed);
}

#[unsafe(no_mangle)]
pub extern "C" fn SetTgEarlyRetry(enabled: c_int) {
    TG_EARLY_RETRY.store(enabled != 0, Ordering::Relaxed);
}

#[unsafe(no_mangle)]
pub extern "C" fn SetTgFasterFallback(enabled: c_int) {
    TG_FASTER_FALLBACK.store(enabled != 0, Ordering::Relaxed);
}

/// # Safety
/// `c_secret` — валидная C-строка или null.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn SetSecret(c_secret: *const c_char) {
    let s = cstr_to_string(c_secret);
    if s.len() != 32 {
        return;
    }
    if hex::decode(&s).is_err() {
        return;
    }
    *PROXY_SECRET.write() = s;
}

#[unsafe(no_mangle)]
pub extern "C" fn GetStats() -> *mut c_char {
    let s = STATS.summary();
    CString::new(s).unwrap_or_default().into_raw()
}

#[unsafe(no_mangle)]
pub extern "C" fn TakeLogs() -> *mut c_char {
    CString::new(crate::config::take_log_lines().replace(' ', "")).unwrap_or_default().into_raw()
}

#[unsafe(no_mangle)]
pub extern "C" fn GetSecretWithPrefix() -> *mut c_char {
    let sec = PROXY_SECRET.read().clone();
    CString::new(format!("dd{}", sec)).unwrap_or_default().into_raw()
}

/// # Safety
/// `p` должен быть указателем, ранее возвращённым из этой библиотеки.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn FreeString(p: *mut c_char) {
    if p.is_null() {
        return;
    }
    unsafe {
        let _ = CString::from_raw(p);
    }
}