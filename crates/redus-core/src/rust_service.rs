use std::io::{Read, Write};
use std::net::{Ipv4Addr, SocketAddr, TcpListener, TcpStream};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;
use std::thread::{self, JoinHandle};
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum ServiceError {
    #[error("could not bind Rust service: {0}")]
    Bind(#[from] std::io::Error),
    #[error("service thread could not be started")]
    Thread,
}

pub struct RustService {
    address: SocketAddr,
    stop: Arc<AtomicBool>,
    worker: Option<JoinHandle<()>>,
}

impl RustService {
    /// Starts the embedded Redus Rust API service with built-in JSON endpoints.
    pub fn start(port: u16, allow_lan: bool) -> Result<Self, ServiceError> {
        let bind_ip = if allow_lan {
            Ipv4Addr::UNSPECIFIED
        } else {
            Ipv4Addr::LOCALHOST
        };
        let listener = TcpListener::bind((bind_ip, port))?;
        listener.set_nonblocking(true)?;
        let address = listener.local_addr()?;
        let stop = Arc::new(AtomicBool::new(false));
        let thread_stop = Arc::clone(&stop);
        let started_at = Instant::now();

        let worker = thread::Builder::new()
            .name("redus-rust-service".into())
            .spawn(move || {
                while !thread_stop.load(Ordering::Relaxed) {
                    match listener.accept() {
                        Ok((stream, _)) => serve_api(stream, address.port(), started_at),
                        Err(error) if error.kind() == std::io::ErrorKind::WouldBlock => {
                            thread::sleep(Duration::from_millis(40));
                        }
                        Err(_) => break,
                    }
                }
            })
            .map_err(|_| ServiceError::Thread)?;

        Ok(Self {
            address,
            stop,
            worker: Some(worker),
        })
    }

    pub fn address(&self) -> SocketAddr {
        self.address
    }

    pub fn stop(&mut self) {
        self.stop.store(true, Ordering::Relaxed);
        if let Some(worker) = self.worker.take() {
            let _ = worker.join();
        }
    }
}

impl Drop for RustService {
    fn drop(&mut self) {
        self.stop();
    }
}

fn serve_api(mut stream: TcpStream, port: u16, started_at: Instant) {
    let _ = stream.set_read_timeout(Some(Duration::from_secs(2)));
    let mut buf = [0_u8; 8192];
    let count = match stream.read(&mut buf) {
        Ok(n) if n > 0 => n,
        _ => return,
    };

    let req = String::from_utf8_lossy(&buf[..count]);
    let mut parts = req.lines().next().unwrap_or("").split_whitespace();
    let method = parts.next().unwrap_or("");
    let target = parts.next().unwrap_or("/");

    if method == "OPTIONS" {
        respond(&mut stream, 204, "No Content", "text/plain", b"", true);
        return;
    }

    if method != "GET" && method != "HEAD" {
        let body = r#"{"error":"method_not_allowed","allowed":["GET","HEAD","OPTIONS"]}"#;
        respond(&mut stream, 405, "Method Not Allowed", "application/json", body.as_bytes(), method == "HEAD");
        return;
    }

    let (path, query) = match target.split_once('?') {
        Some((p, q)) => (p, q),
        None => (target, ""),
    };

    let uptime = started_at.elapsed().as_secs();
    let timestamp = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs())
        .unwrap_or(0);

    match path {
        "/" => {
            let html = format!(
                r#"<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Redus Rust Service</title><style>body{{margin:0;min-height:100vh;display:grid;place-items:center;font-family:system-ui,sans-serif;background:#0f172a;color:#f8fafc;padding:24px;box-sizing:border-box}}main{{max-width:560px;width:100%;background:#1e293b;border:1px solid #334155;border-radius:20px;padding:28px}}small{{color:#34d399;letter-spacing:.14em;font-weight:700}}h1{{margin:10px 0 8px}}p{{color:#cbd5e1;line-height:1.6}}a{{color:#93c5fd}}ul{{padding-left:18px;color:#e2e8f0;line-height:1.9}}</style></head><body><main><small>RUST BACKEND SERVICE LIVE</small><h1>Redus API :{port}</h1><p>Running directly inside the embedded Rust engine on Android.</p><ul><li><a href="/api/health">/api/health</a> — Health & uptime JSON</li><li><a href="/api/info">/api/info</a> — Runtime details JSON</li><li><a href="/api/routes">/api/routes</a> — Route listing JSON</li><li><a href="/api/echo?msg=hello">/api/echo?msg=hello</a> — Query echo JSON</li></ul><p>Uptime: <code>{uptime}s</code></p></main></body></html>"#
            );
            respond(&mut stream, 200, "OK", "text/html; charset=utf-8", html.as_bytes(), method == "HEAD");
        }
        "/api/health" => {
            let body = format!(
                r#"{{"status":"ok","engine":"redus-core","version":"{}","port":{port},"uptime_secs":{uptime},"timestamp":{timestamp}}}"#,
                env!("CARGO_PKG_VERSION")
            );
            respond(&mut stream, 200, "OK", "application/json", body.as_bytes(), method == "HEAD");
        }
        "/api/info" => {
            let body = format!(
                r#"{{"service":"redus-rust-backend","runtime":"embedded-rust","version":"{}","port":{port},"uptime_secs":{uptime},"cors":"*"}}"#,
                env!("CARGO_PKG_VERSION")
            );
            respond(&mut stream, 200, "OK", "application/json", body.as_bytes(), method == "HEAD");
        }
        "/api/routes" => {
            let body = r#"{"routes":["/","/api/health","/api/info","/api/routes","/api/echo?msg=hello"]}"#;
            respond(&mut stream, 200, "OK", "application/json", body.as_bytes(), method == "HEAD");
        }
        "/api/echo" => {
            let msg = extract_query_param(query, "msg").unwrap_or_else(|| "hello from rust".to_owned());
            let escaped = json_escape(&msg);
            let body = format!(r#"{{"echo":"{escaped}","timestamp":{timestamp}}}"#);
            respond(&mut stream, 200, "OK", "application/json", body.as_bytes(), method == "HEAD");
        }
        _ => {
            let body = r#"{"error":"not_found","hint":"Try /api/health or /api/routes"}"#;
            respond(&mut stream, 404, "Not Found", "application/json", body.as_bytes(), method == "HEAD");
        }
    }
}

fn extract_query_param(query: &str, key: &str) -> Option<String> {
    for pair in query.split('&') {
        if let Some((k, v)) = pair.split_once('=')
            && k == key
        {
            return Some(percent_decode_plus(v));
        }
    }
    None
}

fn percent_decode_plus(input: &str) -> String {
    let bytes = input.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        match bytes[i] {
            b'+' => {
                out.push(b' ');
                i += 1;
            }
            b'%' if i + 2 < bytes.len() => {
                if let (Some(hi), Some(lo)) = (
                    (bytes[i + 1] as char).to_digit(16),
                    (bytes[i + 2] as char).to_digit(16),
                ) {
                    out.push(((hi << 4) | lo) as u8);
                    i += 3;
                } else {
                    out.push(bytes[i]);
                    i += 1;
                }
            }
            b => {
                out.push(b);
                i += 1;
            }
        }
    }
    String::from_utf8_lossy(&out).into_owned()
}

fn json_escape(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    for ch in input.chars() {
        match ch {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\t' => out.push_str("\\t"),
            c => out.push(c),
        }
    }
    out
}

fn respond(
    stream: &mut TcpStream,
    code: u16,
    reason: &str,
    content_type: &str,
    body: &[u8],
    head_only: bool,
) {
    let header = format!(
        "HTTP/1.1 {code} {reason}\r\nContent-Type: {content_type}\r\nContent-Length: {}\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\n\r\n",
        body.len()
    );
    let _ = stream.write_all(header.as_bytes());
    if !head_only {
        let _ = stream.write_all(body);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rust_service_starts_and_responds_health() {
        let service = RustService::start(0, false).unwrap();
        let addr = service.address();
        let mut stream = TcpStream::connect(addr).unwrap();
        stream
            .write_all(b"GET /api/health HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
            .unwrap();
        let mut response = String::new();
        stream.read_to_string(&mut response).unwrap();
        assert!(response.contains("200 OK"));
        assert!(response.contains("\"status\":\"ok\""));
        drop(service);
    }

    #[test]
    fn json_escape_handles_quotes_and_newlines() {
        assert_eq!(json_escape("a\"b\nc"), "a\\\"b\\nc");
    }
}
