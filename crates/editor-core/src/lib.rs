#![forbid(unsafe_code)]

use std::ops::Range;
use std::path::{Component, Path, PathBuf};

#[derive(Debug, thiserror::Error, PartialEq, Eq)]
pub enum EditError {
    #[error("edit range is outside the document")]
    OutOfBounds,
    #[error("edit range is not on UTF-8 character boundaries")]
    InvalidBoundary,
    #[error("workspace path must be relative and remain inside the workspace")]
    InvalidWorkspacePath,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Document {
    text: String,
    revision: u64,
}

impl Document {
    pub fn new(text: impl Into<String>) -> Self {
        Self { text: text.into(), revision: 0 }
    }

    pub fn text(&self) -> &str { &self.text }
    pub fn revision(&self) -> u64 { self.revision }
    pub fn byte_len(&self) -> usize { self.text.len() }
    pub fn is_empty(&self) -> bool { self.text.is_empty() }

    pub fn line_count(&self) -> usize {
        if self.text.is_empty() { 1 } else {
            self.text.lines().count() + usize::from(self.text.ends_with('\n'))
        }
    }

    pub fn replace(&mut self, range: Range<usize>, replacement: &str) -> Result<(), EditError> {
        if range.start > range.end || range.end > self.text.len() {
            return Err(EditError::OutOfBounds);
        }
        if !self.text.is_char_boundary(range.start) || !self.text.is_char_boundary(range.end) {
            return Err(EditError::InvalidBoundary);
        }
        self.text.replace_range(range, replacement);
        self.revision = self.revision.saturating_add(1);
        Ok(())
    }

    /// Find non-overlapping matches. Case-insensitive matching is ASCII-folded;
    /// returned offsets always refer to the original UTF-8 document.
    pub fn find(&self, query: &str, case_sensitive: bool) -> Vec<Range<usize>> {
        if query.is_empty() { return Vec::new(); }
        let mut matches = Vec::new();
        let mut offset = 0;
        while offset + query.len() <= self.text.len() {
            let Some(end) = offset.checked_add(query.len()) else { break };
            if self.text.is_char_boundary(offset) && self.text.is_char_boundary(end) {
                let candidate = &self.text[offset..end];
                let matched = if case_sensitive { candidate == query } else { candidate.eq_ignore_ascii_case(query) };
                if matched {
                    matches.push(offset..end);
                    offset = end;
                    continue;
                }
            }
            let Some((relative, ch)) = self.text[offset..].char_indices().nth(1) else { break };
            let _ = ch;
            offset += relative;
        }
        matches
    }
}

pub fn workspace_path(root: &Path, relative: &Path) -> Result<PathBuf, EditError> {
    if relative.is_absolute() || relative.components().any(|part| {
        matches!(part, Component::ParentDir | Component::RootDir | Component::Prefix(_))
    }) {
        return Err(EditError::InvalidWorkspacePath);
    }
    Ok(root.join(relative))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn edits_increment_revision_and_preserve_utf8() {
        let mut doc = Document::new("héllo");
        doc.replace(1..2, "a").unwrap();
        assert_eq!(doc.text(), "hallo");
        assert_eq!(doc.revision(), 1);
        assert_eq!(doc.replace(1..2, "é"), Ok(()));
        assert_eq!(doc.text(), "héllo");
        assert_eq!(doc.replace(2..3, "x"), Err(EditError::InvalidBoundary));
    }

    #[test]
    fn search_returns_offsets_in_original_utf8_text() {
        let doc = Document::new("é Rust rust RUST");
        assert_eq!(doc.find("rust", false), vec![3..7, 8..12, 13..17]);
        assert_eq!(doc.find("Rust", true), vec![3..7]);
    }

    #[test]
    fn workspace_rejects_parent_traversal() {
        let root = Path::new("/workspace");
        assert_eq!(workspace_path(root, Path::new("src/main.rs")).unwrap(), root.join("src/main.rs"));
        assert_eq!(workspace_path(root, Path::new("../secrets")).unwrap_err(), EditError::InvalidWorkspacePath);
        assert_eq!(workspace_path(root, Path::new("/etc/passwd")).unwrap_err(), EditError::InvalidWorkspacePath);
    }
}
