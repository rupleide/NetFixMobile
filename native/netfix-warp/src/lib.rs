use std::ffi::{CStr, CString, c_char};
use std::net::SocketAddr;
use std::panic::{AssertUnwindSafe, catch_unwind};
use std::sync::{Arc, Mutex, OnceLock};
use std::time::Duration;

use async_trait::async_trait;
use tokio::runtime::Runtime;
use usque_core::identity::parse_manual_warp_secret;
use usque_core::registration::{ConsumerRegistrationClient, RegistrationOptions};
use usque_core::{FrontendSettings, Profile, TransportFailureCode};
use usque_transport::{MasqueTlsIdentity, ProxyRuntime, SocketHandle, SocketProtector, TransportError};

type ProtectSocket = extern "C" fn(i64) -> i32;

struct Guard(Option<ProtectSocket>);

#[async_trait]
impl SocketProtector for Guard {
    fn protect(&self, socket: SocketHandle) -> Result<(), String> {
        match self.0 {
            Some(protect) if protect(socket.value() as i64) == 0 => Err("socket was not protected".to_owned()),
            _ => Ok(()),
        }
    }
}

static RUNTIME: OnceLock<Option<Runtime>> = OnceLock::new();
static ACTIVE: Mutex<Option<ProxyRuntime>> = Mutex::new(None);

fn runtime() -> Result<&'static Runtime, String> {
    RUNTIME
        .get_or_init(|| tokio::runtime::Builder::new_multi_thread().worker_threads(2).enable_all().build().ok())
        .as_ref()
        .ok_or_else(|| "runtime".to_owned())
}

fn active() -> std::sync::MutexGuard<'static, Option<ProxyRuntime>> {
    ACTIVE.lock().unwrap_or_else(|poisoned| poisoned.into_inner())
}

const BAD_PROFILE: &str = "profile";
const REJECTED: &str = "rejected";

fn start_error(error: &TransportError) -> String {
    match error.failure(None, None).code {
        TransportFailureCode::EndpointPinMismatch
        | TransportFailureCode::AuthenticationFailed
        | TransportFailureCode::IdentityInvalid => format!("{BAD_PROFILE}: {error}"),
        _ => error.to_string(),
    }
}

fn answer(work: impl FnOnce() -> Result<String, String>) -> *mut c_char {
    let text = match catch_unwind(AssertUnwindSafe(work)) {
        Ok(Ok(value)) => format!("ok:{value}"),
        Ok(Err(reason)) => format!("error:{reason}"),
        Err(_) => "error:panic".to_owned(),
    };
    CString::new(text.replace('\0', " ")).unwrap_or_default().into_raw()
}

#[unsafe(no_mangle)]
pub extern "C" fn netfix_warp_register(terms_accepted: i32) -> *mut c_char {
    answer(|| {
        let options = RegistrationOptions { terms_accepted: terms_accepted == 1, ..RegistrationOptions::default() };
        runtime()?.block_on(async {
            let client = ConsumerRegistrationClient::new().map_err(|error| error.to_string())?;
            let identity = client.register(&options).await.map_err(|error| error.to_string())?;
            identity.to_portable_secret_json().map(|text| text.to_string()).map_err(|error| error.to_string())
        })
    })
}

/// # Safety
/// `secret` must be a valid NUL-terminated string for the duration of the call.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn netfix_warp_renew(secret: *const c_char) -> *mut c_char {
    let secret = if secret.is_null() { None } else { unsafe { CStr::from_ptr(secret) }.to_str().ok() };
    answer(|| {
        let mut identity = parse_manual_warp_secret(secret.ok_or(REJECTED)?).map_err(|_| REJECTED.to_owned())?;
        let client = ConsumerRegistrationClient::new().map_err(|error| error.to_string())?;
        let fresh = runtime()?.block_on(client.refresh_endpoint_pin(&identity, None)).map_err(|error| {
            if error.is_credential_rejection() { REJECTED.to_owned() } else { error.to_string() }
        })?;
        identity.endpoint_pin = fresh.endpoint_pin;
        identity.assigned_ipv4 = fresh.assigned_ipv4;
        identity.assigned_ipv6 = fresh.assigned_ipv6;
        identity.to_portable_secret_json().map(|text| text.to_string()).map_err(|error| error.to_string())
    })
}

/// # Safety
/// `secret` must be a valid NUL-terminated string for the duration of the call.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn netfix_warp_start(secret: *const c_char, port: u16, protect: Option<ProtectSocket>) -> *mut c_char {
    let secret = if secret.is_null() { None } else { unsafe { CStr::from_ptr(secret) }.to_str().ok() };
    answer(|| {
        let identity = parse_manual_warp_secret(secret.ok_or(BAD_PROFILE)?).map_err(|error| format!("{BAD_PROFILE}: {error}"))?;
        let tls = MasqueTlsIdentity::from_warp_identity(&identity).map_err(|error| start_error(&error))?;
        let mut profile = Profile::default();
        profile.frontends = FrontendSettings { tunnel: false, socks5: true, http: false };
        profile.proxy.socks5_listeners = vec![SocketAddr::from(([127, 0, 0, 1], port))];
        profile.proxy.http_listeners = Vec::new();
        profile.kill_switch = false;
        let mut slot = active();
        if slot.is_some() {
            return Err("already running".to_owned());
        }
        let started = runtime()?
            .block_on(async { tokio::time::timeout(Duration::from_secs(30), ProxyRuntime::start_with_protector(&profile, tls, Arc::new(Guard(protect)))).await })
            .map_err(|_| "timeout".to_owned())?
            .map_err(|error| start_error(&error))?;
        let address = started.socks5_listeners().first().map(ToString::to_string).unwrap_or_default();
        *slot = Some(started);
        Ok(address)
    })
}

#[unsafe(no_mangle)]
pub extern "C" fn netfix_warp_status() -> *mut c_char {
    answer(|| match active().as_ref() {
        Some(running) => Ok(format!("{:?}", running.health())),
        None => Err("stopped".to_owned()),
    })
}

#[unsafe(no_mangle)]
pub extern "C" fn netfix_warp_stop() -> *mut c_char {
    answer(|| {
        let running = active().take();
        if let Some(mut running) = running {
            runtime()?.block_on(running.shutdown());
        }
        Ok(String::new())
    })
}

/// # Safety
/// `text` must be a pointer returned by this library and not freed before.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn netfix_warp_free(text: *mut c_char) {
    if !text.is_null() {
        drop(unsafe { CString::from_raw(text) });
    }
}
