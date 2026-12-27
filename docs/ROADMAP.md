# Roadmap

## Milestone 0 — Foundation
- [x] Define universal, adapter-based product direction.
- [x] Create Rust workspace and core project model.
- [x] Add Android application shell.
- [x] Add JNI bridge and Android ABI build instructions.

## Milestone 1 — Static website hosting
- [x] Serve a bundled static website.
- [x] Show engine and host status in the dashboard.
- [x] Start and stop the demo host from the UI.
- [x] Keep loopback hosting as the default.
- [x] Add explicit opt-in LAN binding and show device IPv4 URLs.
- [ ] Import a static website from app-accessible storage.
- [ ] Support multiple independently managed static projects.

## Milestone 2 — Runtime adapters
- [x] Define a runtime capability contract.
- [ ] Add Rust runtime after Android execution feasibility tests.
- [ ] Add Node.js and Python only after packaging and process tests.
- [ ] Add lifecycle supervision, logs, health checks, and resource controls.

## Milestone 3 — Databases
- [x] Add SQLite-backed Redus project metadata registry.
- [ ] Add app-project SQLite database management.
- [ ] Evaluate Android-compatible PostgreSQL and MySQL/MariaDB options.
- [ ] Add per-project connection settings and credentials handling.

## Milestone 4 — Project operations
- [ ] File picker and project import.
- [ ] Git-based project import.
- [ ] Environment variable editor.
- [ ] Persistent foreground hosting notification and lifecycle handling.
- [ ] Per-project network access settings and LAN access warnings.
- [ ] Automated Android build and device-level integration tests.
