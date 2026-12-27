//! Redus core library.
//!
//! Android UI and lifecycle integration live in the Android application.
//! This crate owns project metadata, runtime contracts, and local hosting primitives.

pub mod rust_service;
pub mod static_host;

use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use rusqlite::{params, Connection};
use thiserror::Error;
use uuid::Uuid;
use jni::objects::{JObject, JString};
use jni::sys::{jboolean, jstring};
use jni::JNIEnv;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "snake_case")]
pub enum RuntimeKind {
    Static,
    Rust,
    Node,
    Python,
    Java,
    Go,
    Custom,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "snake_case")]
pub enum ProjectStatus {
    Stopped,
    Starting,
    Running,
    Failed,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Project {
    pub id: Uuid,
    pub name: String,
    pub root: PathBuf,
    pub runtime: RuntimeKind,
    pub start_command: Option<String>,
    pub port: Option<u16>,
    pub status: ProjectStatus,
}

impl Project {
    pub fn new(
        name: impl Into<String>,
        root: impl Into<PathBuf>,
        runtime: RuntimeKind,
    ) -> Result<Self, CoreError> {
        let name = name.into().trim().to_owned();
        if name.is_empty() {
            return Err(CoreError::EmptyProjectName);
        }

        Ok(Self {
            id: Uuid::new_v4(),
            name,
            root: root.into(),
            runtime,
            start_command: None,
            port: None,
            status: ProjectStatus::Stopped,
        })
    }
}

#[derive(Debug, Error)]
pub enum CoreError {
    #[error("project name cannot be empty")]
    EmptyProjectName,
    #[error("database error: {0}")]
    Database(#[from] rusqlite::Error),
    #[error("serialization error: {0}")]
    Serialization(#[from] serde_json::Error),
    #[error("invalid project identifier: {0}")]
    InvalidProjectId(#[from] uuid::Error),
}



/// SQLite-backed registry for Redus project metadata.
/// Application files and application-owned databases remain in each project directory.
pub struct ProjectStore {
    connection: Connection,
}

impl ProjectStore {
    pub fn open(path: impl AsRef<std::path::Path>) -> Result<Self, CoreError> {
        let connection = Connection::open(path)?;
        Self::from_connection(connection)
    }

    pub fn in_memory() -> Result<Self, CoreError> {
        Self::from_connection(Connection::open_in_memory()?)
    }

    fn from_connection(connection: Connection) -> Result<Self, CoreError> {
        connection.execute_batch(
            "PRAGMA foreign_keys = ON;
             CREATE TABLE IF NOT EXISTS projects (
                 id TEXT PRIMARY KEY NOT NULL,
                 name TEXT NOT NULL,
                 root TEXT NOT NULL,
                 runtime TEXT NOT NULL,
                 start_command TEXT,
                 port INTEGER,
                 status TEXT NOT NULL
             );",
        )?;
        Ok(Self { connection })
    }

    pub fn insert_project(&self, project: &Project) -> Result<(), CoreError> {
        self.connection.execute(
            "INSERT INTO projects
             (id, name, root, runtime, start_command, port, status)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
            params![
                project.id.to_string(),
                project.name,
                project.root.to_string_lossy(),
                serde_json::to_string(&project.runtime)?,
                project.start_command,
                project.port,
                serde_json::to_string(&project.status)?
            ],
        )?;
        Ok(())
    }

    pub fn list_projects(&self) -> Result<Vec<Project>, CoreError> {
        let mut statement = self.connection.prepare(
            "SELECT id, name, root, runtime, start_command, port, status
             FROM projects ORDER BY name COLLATE NOCASE",
        )?;
        let rows = statement.query_map([], |row| {
            Ok((
                row.get::<_, String>(0)?,
                row.get::<_, String>(1)?,
                row.get::<_, String>(2)?,
                row.get::<_, String>(3)?,
                row.get::<_, Option<String>>(4)?,
                row.get::<_, Option<u16>>(5)?,
                row.get::<_, String>(6)?,
            ))
        })?;

        let mut projects = Vec::new();
        for row in rows {
            let (id, name, root, runtime, start_command, port, status) = row?;
            projects.push(Project {
                id: Uuid::parse_str(&id)?,
                name,
                root: PathBuf::from(root),
                runtime: serde_json::from_str(&runtime)?,
                start_command,
                port,
                status: serde_json::from_str(&status)?,
            });
        }
        Ok(projects)
    }
}

/// A runtime capability reported by an adapter after checking the device.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct RuntimeCapability {
    pub kind: RuntimeKind,
    pub available: bool,
    pub detail: String,
}

/// Runtime adapters are responsible for detecting and managing one runtime.
/// Implementations must never assume that a host Linux environment exists.
pub trait RuntimeAdapter: Send + Sync {
    fn kind(&self) -> RuntimeKind;
    fn probe(&self) -> RuntimeCapability;
}




/// JNI entry point used by Android to verify that the Rust engine is loaded.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_redus_app_NativeBridge_engineVersion(
    env: JNIEnv,
    _this: JObject,
) -> jstring {
    env.new_string(concat!("Redus Rust engine ", env!("CARGO_PKG_VERSION")))
        .expect("could not allocate Java version string")
        .into_raw()
}

use std::collections::HashMap;
use std::sync::{Mutex, OnceLock};

static ACTIVE_STATIC_HOSTS: OnceLock<Mutex<HashMap<u16, static_host::StaticHost>>> = OnceLock::new();

/// Starts a static host on the given port; multiple hosts may run concurrently on distinct ports.
/// LAN binding is enabled only when explicitly requested.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_redus_app_NativeBridge_startStaticHost(
    mut env: JNIEnv,
    _this: JObject,
    root: JString,
    port: jni::sys::jint,
    allow_lan: jboolean,
) -> jstring {
    let result = (|| -> Result<String, String> {
        let root: String = env.get_string(&root).map_err(|error| error.to_string())?.into();
        let port = u16::try_from(port).map_err(|_| "invalid port".to_owned())?;
        let slot = ACTIVE_STATIC_HOSTS.get_or_init(|| Mutex::new(HashMap::new()));
        if port != 0 {
            let active = slot.lock().map_err(|_| "host state is unavailable".to_owned())?;
            if active.contains_key(&port) {
                return Err(format!("port {port} is already in use by another Redus project"));
            }
        }
        let host = static_host::StaticHost::start(root, port, allow_lan != 0)
            .map_err(|error| error.to_string())?;
        let bound_port = host.address().port();
        let mut active = slot.lock().map_err(|_| "host state is unavailable".to_owned())?;
        active.insert(bound_port, host);
        Ok(format!("http://127.0.0.1:{bound_port}"))
    })();

    let message = result.unwrap_or_else(|error| format!("ERROR: {error}"));
    env.new_string(message).expect("could not allocate host URL").into_raw()
}

/// Stops the static host running on a specific port.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_redus_app_NativeBridge_stopStaticHostOnPort(
    _env: JNIEnv,
    _this: JObject,
    port: jni::sys::jint,
) {
    if let Ok(port) = u16::try_from(port)
        && let Some(slot) = ACTIVE_STATIC_HOSTS.get()
        && let Ok(mut active) = slot.lock()
    {
        active.remove(&port);
    }
}

/// Stops all currently active static hosts.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_redus_app_NativeBridge_stopStaticHost(
    _env: JNIEnv,
    _this: JObject,
) {
    if let Some(slot) = ACTIVE_STATIC_HOSTS.get()
        && let Ok(mut active) = slot.lock()
    {
        active.clear();
    }
}

static ACTIVE_RUST_SERVICES: OnceLock<Mutex<HashMap<u16, rust_service::RustService>>> = OnceLock::new();

/// Starts the embedded Rust backend API service on the given port.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_redus_app_NativeBridge_startRustService(
    mut env: JNIEnv,
    _this: JObject,
    db_path: JString,
    port: jni::sys::jint,
    allow_lan: jboolean,
) -> jstring {
    let result = (|| -> Result<String, String> {
        let db_path: String = env.get_string(&db_path).map_err(|error| error.to_string())?.into();
        let port = u16::try_from(port).map_err(|_| "invalid port".to_owned())?;
        let slot = ACTIVE_RUST_SERVICES.get_or_init(|| Mutex::new(HashMap::new()));
        let mut active = slot.lock().map_err(|_| "service state is unavailable".to_owned())?;
        if active.contains_key(&port) {
            return Err(format!("port {port} is already used by another Redus service"));
        }
        let service = rust_service::RustService::start(db_path, port, allow_lan != 0)
            .map_err(|error| error.to_string())?;
        let bound_port = service.address().port();
        active.insert(bound_port, service);
        Ok(format!("http://127.0.0.1:{bound_port}"))
    })();

    let message = result.unwrap_or_else(|error| format!("ERROR: {error}"));
    env.new_string(message)
        .expect("could not allocate service URL")
        .into_raw()
}

/// Stops one embedded Rust backend API service by port.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_redus_app_NativeBridge_stopRustServiceOnPort(
    _env: JNIEnv,
    _this: JObject,
    port: jni::sys::jint,
) {
    if let Ok(port) = u16::try_from(port)
        && let Some(slot) = ACTIVE_RUST_SERVICES.get()
        && let Ok(mut active) = slot.lock()
    {
        active.remove(&port);
    }
}

/// Stops all embedded Rust backend API services.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_redus_app_NativeBridge_stopRustService(
    _env: JNIEnv,
    _this: JObject,
) {
    if let Some(slot) = ACTIVE_RUST_SERVICES.get()
        && let Ok(mut active) = slot.lock()
    {
        active.clear();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn creates_project_with_stopped_status() {
        let project = Project::new("demo", "/data/demo", RuntimeKind::Static).unwrap();
        assert_eq!(project.name, "demo");
        assert_eq!(project.status, ProjectStatus::Stopped);
    }

    #[test]
    fn stores_and_lists_projects_in_sqlite() {
        let store = ProjectStore::in_memory().unwrap();
        let project = Project::new("demo", "/projects/demo", RuntimeKind::Static).unwrap();
        store.insert_project(&project).unwrap();

        let projects = store.list_projects().unwrap();
        assert_eq!(projects.len(), 1);
        assert_eq!(projects[0].id, project.id);
        assert_eq!(projects[0].runtime, RuntimeKind::Static);
    }

    #[test]
    fn rejects_blank_project_names() {
        assert!(matches!(
            Project::new("   ", "/data/demo", RuntimeKind::Static),
            Err(CoreError::EmptyProjectName)
        ));
    }
}
