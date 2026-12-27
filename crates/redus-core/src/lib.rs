//! Redus core library.
//!
//! Android UI and lifecycle integration live in the Android application.
//! This crate owns platform-independent project and runtime domain types.

use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use thiserror::Error;
use uuid::Uuid;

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
    fn rejects_blank_project_names() {
        assert!(matches!(
            Project::new("   ", "/data/demo", RuntimeKind::Static),
            Err(CoreError::EmptyProjectName)
        ));
    }
}
