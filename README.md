# Redus

**A local web-application hosting and management platform for Android.**

Redus is built around a Rust engine and a native Android interface. Its long-term direction is a capability-based platform for managing static sites, application runtimes, and databases on Android.

## Product direction

- Rust provides the hosting engine and project primitives.
- Kotlin + Jetpack Compose provides the Android interface and lifecycle integration.
- SQLite stores Redus configuration and project metadata.
- Runtime adapters add support for hosted application technologies.
- Database adapters manage supported database engines.

Runtime support will be added incrementally and marked available only after Android compatibility testing.

## Current implementation

- Android Compose dashboard with a bundled demo website.
- Rust workspace, project model, and SQLite-backed project metadata registry.
- JNI bridge for engine status and host controls.
- Static HTTP server supporting GET and HEAD, MIME types, and path traversal protection.
- Private loopback hosting by default.
- Explicit opt-in LAN hosting, with local IPv4 addresses shown in the dashboard.
- Rust CI workflow for tests and Clippy.

## Network access

Private mode listens only on `127.0.0.1`. LAN mode listens on all IPv4 interfaces and lets devices on the same reachable network open the site using the phone's IP address and selected port.

LAN mode is opt-in and only shares the selected static website. Current LAN HTTP is unencrypted and does not authenticate visitors. Use it only on a trusted private network; do not place secrets or private files in the shared website. Stop the host to close access.

## Planned features

- Import websites from device storage or Git.
- Manage multiple projects and their ports.
- Runtime adapters for Rust, Node.js, Python, Java, and Go.
- Process supervision, logs, health checks, and resource limits.
- Foreground-service support for user-visible background hosting.
- Database management and per-project connection settings.

## Android constraints

Android is not a conventional Linux server environment. App sandboxing, executable compatibility, foreground-service rules, storage access, battery optimization, and available RAM affect which runtimes can run reliably. Redus will use capability detection and explicit runtime adapters rather than promise unrestricted Docker compatibility.

## Repository structure

- `android/` — native Android application.
- `crates/redus-core/` — Rust project and hosting primitives.
- `docs/` — architecture, compatibility matrix, and roadmap.

This is an early development build, not a release-ready hosting platform. Arbitrary runtime execution, project import, background hosting, TLS, and visitor authentication are not implemented yet.
