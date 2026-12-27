# Redus

**A local web-application hosting and management platform for Android.**

Redus turns an Android phone into a small, self-managed web host. It is built around a Rust engine and a native Android interface, with a modular runtime and database system.

## Product direction

Redus is designed as a **universal, capability-based host**, not a Rust-only hosting app.

- Rust powers the orchestration engine and local control API.
- Kotlin + Jetpack Compose provides the Android UI and lifecycle integration.
- SQLite stores Redus configuration and project metadata.
- Runtime adapters add support for hosted application technologies.
- Database adapters connect applications to supported database engines.

Runtime support will be added incrementally and only marked available when it is actually compatible with Android and the device.

## Planned features

- Import projects from device storage or Git.
- Configure project commands, working directories, ports, and environment variables.
- Start, stop, restart, and inspect hosted projects.
- View application logs and health status.
- Manage databases and project connection settings.
- Open hosted websites locally and optionally expose them to the LAN.
- Set per-project resource limits and startup behavior.

## Android constraints

Android is not a conventional Linux server environment. App sandboxing, executable compatibility, foreground-service rules, storage access, battery optimization, and available RAM affect which runtimes can run reliably. Redus will use capability detection and explicit runtime adapters rather than promise unrestricted Docker compatibility.

The initial milestone focuses on the Android shell, Rust core, project metadata, and a working static-site host. Additional language runtimes and database engines follow as separate milestones.

## Repository structure

- `android/` — native Android application.
- `crates/redus-core/` — Rust project and runtime orchestration domain.
- `docs/` — architecture, compatibility matrix, and roadmap.

## Development status

Early foundation. The repository currently contains architecture and core scaffolding; it is not yet a release-ready APK.
