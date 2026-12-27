use std::fs;
use std::io::{Read, Write};
use std::net::{Ipv4Addr, SocketAddr, TcpListener, TcpStream};
use std::path::{Component, Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;
use std::thread::{self, JoinHandle};
use std::time::Duration;
use thiserror::Error;

#[derive(Debug, Error)]
pub enum HostError {
    #[error("could not bind HTTP server: {0}")]
    Bind(#[from] std::io::Error),
    #[error("host thread could not be started")]
    Thread,
    #[error("invalid project directory")]
    InvalidRoot,
}

pub struct StaticHost {
    address: SocketAddr,
    stop: Arc<AtomicBool>,
    worker: Option<JoinHandle<()>>,
}

impl StaticHost {
    /// Starts a static file server. LAN access is deliberately opt-in.
    pub fn start(root: impl AsRef<Path>, port: u16, allow_lan: bool) -> Result<Self, HostError> {
        let root = fs::canonicalize(root).map_err(|_| HostError::InvalidRoot)?;
        if !root.is_dir() {
            return Err(HostError::InvalidRoot);
        }

        let bind_ip = if allow_lan { Ipv4Addr::UNSPECIFIED } else { Ipv4Addr::LOCALHOST };
        let listener = TcpListener::bind((bind_ip, port))?;
        listener.set_nonblocking(true)?;
        let address = listener.local_addr()?;
        let stop = Arc::new(AtomicBool::new(false));
        let thread_stop = Arc::clone(&stop);

        let worker = thread::Builder::new()
            .name("redus-static-host".into())
            .spawn(move || {
                while !thread_stop.load(Ordering::Relaxed) {
                    match listener.accept() {
                        Ok((stream, _)) => serve_connection(stream, &root),
                        Err(error) if error.kind() == std::io::ErrorKind::WouldBlock => {
                            thread::sleep(Duration::from_millis(40));
                        }
                        Err(_) => break,
                    }
                }
            })
            .map_err(|_| HostError::Thread)?;

        Ok(Self { address, stop, worker: Some(worker) })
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

impl Drop for StaticHost {
    fn drop(&mut self) {
        self.stop();
    }
}

fn serve_connection(mut stream: TcpStream, root: &Path) {
    let _ = stream.set_read_timeout(Some(Duration::from_secs(2)));
    let mut request = [0_u8; 8192];
    let count = match stream.read(&mut request) {
        Ok(count) if count > 0 => count,
        _ => return,
    };

    let request_text = String::from_utf8_lossy(&request[..count]);
    let mut parts = request_text.lines().next().unwrap_or("").split_whitespace();
    let method = parts.next().unwrap_or("");
    let target = parts.next().unwrap_or("/");

    if method != "GET" && method != "HEAD" {
        respond(&mut stream, 405, "Method Not Allowed", "text/plain", b"Method not allowed\n", method == "HEAD");
        return;
    }

    let relative = target.split('?').next().unwrap_or("/");
    let decoded = match percent_decode(relative.trim_start_matches('/')) {
        Some(value) => value,
        None => {
            respond(&mut stream, 400, "Bad Request", "text/plain", b"Bad request\n", method == "HEAD");
            return;
        }
    };

    let mut candidate = PathBuf::from(root);
    for component in Path::new(&decoded).components() {
        match component {
            Component::Normal(part) => candidate.push(part),
            Component::CurDir => {}
            _ => {
                respond(&mut stream, 403, "Forbidden", "text/plain", b"Forbidden\n", method == "HEAD");
                return;
            }
        }
    }
    if decoded.is_empty() || decoded.ends_with('/') {
        candidate.push("index.html");
    }

    let canonical = match fs::canonicalize(&candidate) {
        Ok(path) if path.starts_with(root) && path.is_file() => path,
        _ => {
            // SPA fallback: extension-less routes (e.g. /dashboard) serve index.html
            // so React, Vue, Svelte, and Astro client-side routers work on refresh.
            let is_spa_route = !decoded.is_empty()
                && Path::new(&decoded).extension().is_none();
            let fallback = root.join("index.html");
            if is_spa_route && fallback.is_file() {
                fallback
            } else {
                respond(&mut stream, 404, "Not Found", "text/plain", b"Not found\n", method == "HEAD");
                return;
            }
        }
    };

    let body = match fs::read(&canonical) {
        Ok(body) => body,
        Err(_) => {
            respond(&mut stream, 404, "Not Found", "text/plain", b"Not found\n", method == "HEAD");
            return;
        }
    };
    respond(&mut stream, 200, "OK", mime_type(&canonical), &body, method == "HEAD");
}

fn percent_decode(input: &str) -> Option<String> {
    let bytes = input.as_bytes();
    let mut output = Vec::with_capacity(bytes.len());
    let mut index = 0;
    while index < bytes.len() {
        if bytes[index] == b'%' {
            if index + 2 >= bytes.len() {
                return None;
            }
            let high = (bytes[index + 1] as char).to_digit(16)?;
            let low = (bytes[index + 2] as char).to_digit(16)?;
            output.push(((high << 4) | low) as u8);
            index += 3;
        } else {
            output.push(bytes[index]);
            index += 1;
        }
    }
    String::from_utf8(output).ok()
}

fn mime_type(path: &Path) -> &'static str {
    match path.extension().and_then(|value| value.to_str()).unwrap_or("").to_ascii_lowercase().as_str() {
        "html" | "htm" => "text/html; charset=utf-8",
        "css" => "text/css; charset=utf-8",
        "js" | "mjs" | "cjs" => "text/javascript; charset=utf-8",
        "json" | "map" => "application/json",
        "webmanifest" => "application/manifest+json",
        "xml" => "application/xml",
        "svg" => "image/svg+xml",
        "png" => "image/png",
        "jpg" | "jpeg" => "image/jpeg",
        "gif" => "image/gif",
        "webp" => "image/webp",
        "avif" => "image/avif",
        "ico" => "image/x-icon",
        "woff" => "font/woff",
        "woff2" => "font/woff2",
        "ttf" => "font/ttf",
        "txt" => "text/plain; charset=utf-8",
        "wasm" => "application/wasm",
        _ => "application/octet-stream",
    }
}

fn respond(stream: &mut TcpStream, code: u16, reason: &str, content_type: &str, body: &[u8], head_only: bool) {
    let header = format!(
        "HTTP/1.1 {code} {reason}\r\nContent-Type: {content_type}\r\nContent-Length: {}\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\n\r\n",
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
    fn percent_decode_handles_encoded_paths() {
        assert_eq!(percent_decode("assets%2Fapp.js").as_deref(), Some("assets/app.js"));
        assert_eq!(percent_decode("%2e%2e").as_deref(), Some(".."));
        assert!(percent_decode("%Q0").is_none());
    }

    #[test]
    fn loopback_mode_binds_only_to_loopback() {
        let folder = std::env::temp_dir().join(format!("redus-host-{}", std::process::id()));
        fs::create_dir_all(&folder).unwrap();
        fs::write(folder.join("index.html"), "hello").unwrap();
        let host = StaticHost::start(&folder, 0, false).unwrap();
        assert!(host.address().ip().is_loopback());
        assert_ne!(host.address().port(), 0);
        drop(host);
        let _ = fs::remove_dir_all(folder);
    }

    #[test]
    fn lan_mode_binds_all_ipv4_interfaces() {
        let folder = std::env::temp_dir().join(format!("redus-lan-host-{}", std::process::id()));
        fs::create_dir_all(&folder).unwrap();
        fs::write(folder.join("index.html"), "hello").unwrap();
        let host = StaticHost::start(&folder, 0, true).unwrap();
        assert_eq!(host.address().ip(), Ipv4Addr::UNSPECIFIED);
        drop(host);
        let _ = fs::remove_dir_all(folder);
    }
}
