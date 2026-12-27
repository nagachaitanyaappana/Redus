use rusqlite::{params, Connection};
use serde_json::{json, Value};
use std::fs;
use std::io::{Read, Write};
use std::net::{Ipv4Addr, SocketAddr, TcpListener, TcpStream};
use std::path::Path;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;
use std::thread::{self, JoinHandle};
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum ServiceError {
    #[error("could not bind Rust service: {0}")]
    Bind(#[from] std::io::Error),
    #[error("database error: {0}")]
    Database(#[from] rusqlite::Error),
    #[error("service thread could not be started")]
    Thread,
}

pub struct RustService {
    address: SocketAddr,
    stop: Arc<AtomicBool>,
    worker: Option<JoinHandle<()>>,
}

impl RustService {
    /// Starts a per-project embedded Rust API with a persistent SQLite data file.
    pub fn start(db_path: impl AsRef<Path>, port: u16, allow_lan: bool) -> Result<Self, ServiceError> {
        let db_path = db_path.as_ref().to_path_buf();
        if let Some(parent) = db_path.parent() {
            fs::create_dir_all(parent)?;
        }
        initialize_database(&db_path)?;

        let bind_ip = if allow_lan { Ipv4Addr::UNSPECIFIED } else { Ipv4Addr::LOCALHOST };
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
                        Ok((stream, _)) => serve_api(stream, address.port(), started_at, &db_path),
                        Err(error) if error.kind() == std::io::ErrorKind::WouldBlock => {
                            thread::sleep(Duration::from_millis(35));
                        }
                        Err(_) => break,
                    }
                }
            })
            .map_err(|_| ServiceError::Thread)?;

        Ok(Self { address, stop, worker: Some(worker) })
    }

    pub fn address(&self) -> SocketAddr { self.address }

    pub fn stop(&mut self) {
        self.stop.store(true, Ordering::Relaxed);
        if let Some(worker) = self.worker.take() { let _ = worker.join(); }
    }
}

impl Drop for RustService {
    fn drop(&mut self) { self.stop(); }
}

fn initialize_database(path: &Path) -> Result<(), rusqlite::Error> {
    let db = Connection::open(path)?;
    db.execute_batch(
        "PRAGMA journal_mode=WAL;
         PRAGMA foreign_keys=ON;
         CREATE TABLE IF NOT EXISTS items (
             id INTEGER PRIMARY KEY AUTOINCREMENT,
             name TEXT NOT NULL CHECK(length(name) <= 200),
             created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
             updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
         );"
    )
}

fn read_http_request(stream: &mut TcpStream) -> std::io::Result<(String, String, Vec<u8>)> {
    let mut bytes = Vec::with_capacity(4096);
    let mut chunk = [0_u8; 4096];
    let mut header_end = None;
    let mut content_length = 0_usize;

    loop {
        let count = stream.read(&mut chunk)?;
        if count == 0 { break; }
        bytes.extend_from_slice(&chunk[..count]);

        if header_end.is_none() {
            if let Some(position) = bytes.windows(4).position(|window| window == b"\r\n\r\n") {
                header_end = Some(position + 4);
                let headers = String::from_utf8_lossy(&bytes[..position]);
                content_length = headers.lines().skip(1).find_map(|line| {
                    let (key, value) = line.split_once(':')?;
                    if key.eq_ignore_ascii_case("content-length") {
                        value.trim().parse::<usize>().ok()
                    } else { None }
                }).unwrap_or(0);
                if content_length > 64 * 1024 { return Err(std::io::Error::new(std::io::ErrorKind::InvalidData, "request body too large")); }
            }
        }

        if let Some(end) = header_end {
            if bytes.len() >= end + content_length { break; }
        }
    }

    let end = header_end.ok_or_else(|| std::io::Error::new(std::io::ErrorKind::InvalidData, "invalid HTTP request"))?;
    let header = String::from_utf8_lossy(&bytes[..end - 4]);
    let mut first = header.lines().next().unwrap_or("").split_whitespace();
    let method = first.next().unwrap_or("").to_owned();
    let target = first.next().unwrap_or("/").to_owned();
    let body_end = (end + content_length).min(bytes.len());
    Ok((method, target, bytes[end..body_end].to_vec()))
}

fn serve_api(mut stream: TcpStream, port: u16, started_at: Instant, db_path: &Path) {
    let _ = stream.set_read_timeout(Some(Duration::from_secs(3)));
    let (method, target, body) = match read_http_request(&mut stream) {
        Ok(request) => request,
        Err(error) => {
            json_response(&mut stream, 400, "Bad Request", json!({"error": error.to_string()}), false);
            return;
        }
    };
    let (path, query) = target.split_once('?').unwrap_or((&target, ""));
    let uptime = started_at.elapsed().as_secs();
    let timestamp = SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0);
    let head = method == "HEAD";

    if method == "OPTIONS" {
        respond(&mut stream, 204, "No Content", "text/plain", b"", true);
        return;
    }

    match (method.as_str(), path) {
        ("GET" | "HEAD", "/") => {
            let html = format!(
                "<!doctype html><html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>Redus Rust API</title><style>body{{font-family:system-ui;background:#101828;color:#f8fafc;min-height:100vh;display:grid;place-items:center;margin:0;padding:24px}}main{{max-width:620px;width:100%;background:#1d2939;border:1px solid #344054;border-radius:20px;padding:28px}}a{{color:#84adff}}li{{line-height:2}}</style></head><body><main><small>REDUS · RUST API</small><h1>Backend is running</h1><p>Port {port} · uptime {uptime}s</p><ul><li><a href=\"/api/health\">GET /api/health</a></li><li><a href=\"/api/items\">GET /api/items</a></li><li>POST /api/items with JSON {{\"name\":\"Example\"}}</li><li>PUT /api/items/:id and DELETE /api/items/:id</li></ul></main></body></html>"
            );
            respond(&mut stream, 200, "OK", "text/html; charset=utf-8", html.as_bytes(), head);
        }
        ("GET" | "HEAD", "/api/health") => json_response(&mut stream, 200, "OK", json!({
            "status":"ok","engine":"redus-core","version":env!("CARGO_PKG_VERSION"),
            "port":port,"uptime_secs":uptime,"timestamp":timestamp
        }), head),
        ("GET" | "HEAD", "/api/info") => json_response(&mut stream, 200, "OK", json!({
            "service":"redus-rust-api","runtime":"embedded-rust","database":"sqlite",
            "port":port,"uptime_secs":uptime
        }), head),
        ("GET" | "HEAD", "/api/routes") => json_response(&mut stream, 200, "OK", json!({
            "routes":[
                "GET /api/health","GET /api/info","GET /api/routes","GET /api/items",
                "POST /api/items","PUT /api/items/:id","DELETE /api/items/:id"
            ]
        }), head),
        ("GET" | "HEAD", "/api/items") => {
            match Connection::open(db_path).and_then(|db| {
                let mut statement = db.prepare("SELECT id, name, created_at, updated_at FROM items ORDER BY id DESC LIMIT 500")?;
                let rows = statement.query_map([], |row| Ok(json!({
                    "id": row.get::<_, i64>(0)?,
                    "name": row.get::<_, String>(1)?,
                    "created_at": row.get::<_, String>(2)?,
                    "updated_at": row.get::<_, String>(3)?
                })))?;
                let mut items = Vec::new();
                for row in rows { items.push(row?); }
                Ok(items)
            }) {
                Ok(items) => {
                    let count = items.len();
                    json_response(&mut stream, 200, "OK", json!({"items":items,"count":count}), head)
                },
                Err(error) => json_response(&mut stream, 500, "Internal Server Error", json!({"error":error.to_string()}), head)
            }
        }
        ("POST", "/api/items") => {
            let payload: Value = match serde_json::from_slice(&body) {
                Ok(value) => value,
                Err(_) => { json_response(&mut stream, 400, "Bad Request", json!({"error":"body must be valid JSON"}), false); return; }
            };
            let name = payload.get("name").and_then(Value::as_str).unwrap_or("").trim();
            if name.is_empty() || name.len() > 200 {
                json_response(&mut stream, 422, "Unprocessable Entity", json!({"error":"name is required and must be at most 200 bytes"}), false);
                return;
            }
            match Connection::open(db_path).and_then(|db| {
                db.execute("INSERT INTO items(name) VALUES (?1)", params![name])?;
                let id = db.last_insert_rowid();
                db.query_row("SELECT id,name,created_at,updated_at FROM items WHERE id=?1", params![id], |row| Ok(json!({
                    "id":row.get::<_,i64>(0)?,"name":row.get::<_,String>(1)?,
                    "created_at":row.get::<_,String>(2)?,"updated_at":row.get::<_,String>(3)?
                })))
            }) {
                Ok(item) => json_response(&mut stream, 201, "Created", json!({"item":item}), false),
                Err(error) => json_response(&mut stream, 500, "Internal Server Error", json!({"error":error.to_string()}), false)
            }
        }
        ("PUT", _) if path.starts_with("/api/items/") => {
            let id = path.trim_start_matches("/api/items/").parse::<i64>();
            let payload: Value = match serde_json::from_slice(&body) {
                Ok(value) => value,
                Err(_) => { json_response(&mut stream, 400, "Bad Request", json!({"error":"body must be valid JSON"}), false); return; }
            };
            let name = payload.get("name").and_then(Value::as_str).unwrap_or("").trim();
            let id = match id { Ok(id) if id > 0 => id, _ => { json_response(&mut stream, 400, "Bad Request", json!({"error":"invalid item id"}), false); return; } };
            if name.is_empty() || name.len() > 200 {
                json_response(&mut stream, 422, "Unprocessable Entity", json!({"error":"name is required and must be at most 200 bytes"}), false);
                return;
            }
            match Connection::open(db_path).and_then(|db| {
                let changed = db.execute("UPDATE items SET name=?1, updated_at=CURRENT_TIMESTAMP WHERE id=?2", params![name,id])?;
                if changed == 0 { return Ok(None); }
                db.query_row("SELECT id,name,created_at,updated_at FROM items WHERE id=?1", params![id], |row| Ok(Some(json!({
                    "id":row.get::<_,i64>(0)?,"name":row.get::<_,String>(1)?,
                    "created_at":row.get::<_,String>(2)?,"updated_at":row.get::<_,String>(3)?
                }))))
            }) {
                Ok(Some(item)) => json_response(&mut stream, 200, "OK", json!({"item":item}), false),
                Ok(None) => json_response(&mut stream, 404, "Not Found", json!({"error":"item not found"}), false),
                Err(error) => json_response(&mut stream, 500, "Internal Server Error", json!({"error":error.to_string()}), false)
            }
        }
        ("DELETE", _) if path.starts_with("/api/items/") => {
            let id = path.trim_start_matches("/api/items/").parse::<i64>();
            match id {
                Ok(id) if id > 0 => match Connection::open(db_path).and_then(|db| db.execute("DELETE FROM items WHERE id=?1", params![id])) {
                    Ok(0) => json_response(&mut stream, 404, "Not Found", json!({"error":"item not found"}), false),
                    Ok(_) => json_response(&mut stream, 200, "OK", json!({"deleted":true,"id":id}), false),
                    Err(error) => json_response(&mut stream, 500, "Internal Server Error", json!({"error":error.to_string()}), false)
                },
                _ => json_response(&mut stream, 400, "Bad Request", json!({"error":"invalid item id"}), false)
            }
        }
        ("GET" | "HEAD", "/api/echo") => {
            let message = extract_query_param(query, "msg").unwrap_or_else(|| "hello from Rust".to_owned());
            json_response(&mut stream, 200, "OK", json!({"echo":message,"timestamp":timestamp}), head);
        }
        ("GET" | "HEAD", _) => json_response(&mut stream, 404, "Not Found", json!({"error":"route_not_found"}), head),
        _ => json_response(&mut stream, 405, "Method Not Allowed", json!({
            "error":"method_not_allowed","allowed":["GET","HEAD","POST","PUT","DELETE","OPTIONS"]
        }), false)
    }
}

fn json_response(stream: &mut TcpStream, code: u16, reason: &str, value: Value, head_only: bool) {
    let body = serde_json::to_vec(&value).unwrap_or_else(|_| b"{\"error\":\"serialization_error\"}".to_vec());
    respond(stream, code, reason, "application/json; charset=utf-8", &body, head_only);
}

fn extract_query_param(query: &str, key: &str) -> Option<String> {
    for pair in query.split('&') {
        if let Some((k, v)) = pair.split_once('=') && k == key {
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
            b'+' => { out.push(b' '); i += 1; }
            b'%' if i + 2 < bytes.len() => {
                if let (Some(hi), Some(lo)) = ((bytes[i + 1] as char).to_digit(16), (bytes[i + 2] as char).to_digit(16)) {
                    out.push(((hi << 4) | lo) as u8); i += 3;
                } else { out.push(bytes[i]); i += 1; }
            }
            byte => { out.push(byte); i += 1; }
        }
    }
    String::from_utf8_lossy(&out).into_owned()
}

fn respond(stream: &mut TcpStream, code: u16, reason: &str, content_type: &str, body: &[u8], head_only: bool) {
    let header = format!(
        "HTTP/1.1 {code} {reason}\r\nContent-Type: {content_type}\r\nContent-Length: {}\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, POST, PUT, DELETE, OPTIONS\r\nAccess-Control-Allow-Headers: Content-Type\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\n\r\n",
        body.len()
    );
    let _ = stream.write_all(header.as_bytes());
    if !head_only { let _ = stream.write_all(body); }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::PathBuf;

    fn temp_db(label: &str) -> PathBuf {
        std::env::temp_dir().join(format!("redus-{label}-{}.db", std::process::id()))
    }

    #[test]
    fn rust_service_starts_and_responds_health() {
        let path = temp_db("health");
        let service = RustService::start(&path, 0, false).unwrap();
        let mut stream = TcpStream::connect(service.address()).unwrap();
        stream.write_all(b"GET /api/health HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n").unwrap();
        let mut response = String::new();
        stream.read_to_string(&mut response).unwrap();
        assert!(response.contains("200 OK"));
        assert!(response.contains("\"status\":\"ok\""));
        drop(service);
        let _ = fs::remove_file(path);
    }

    #[test]
    fn rust_api_persists_items_in_sqlite() {
        let path = temp_db("items");
        let service = RustService::start(&path, 0, false).unwrap();
        let mut stream = TcpStream::connect(service.address()).unwrap();
        stream.write_all(b"POST /api/items HTTP/1.1\r\nHost: localhost\r\nContent-Type: application/json\r\nContent-Length: 15\r\n\r\n{\"name\":\"test\"}").unwrap();
        let mut response = String::new();
        stream.read_to_string(&mut response).unwrap();
        assert!(response.contains("201 Created"));
        assert!(response.contains("\"test\""));
        drop(service);
        let _ = fs::remove_file(path);
    }
}
