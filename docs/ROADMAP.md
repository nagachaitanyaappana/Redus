# Roadmap

## Milestone 0 — Foundation
- [x] Rust workspace, project model and SQLite metadata registry.
- [x] Android Compose shell and JNI bridge.
- [x] Android ABI build script and Rust CI.

## Milestone 1 — Static websites
- [x] Create starter sites and import built static folders.
- [x] Clone public GitHub/GitLab repository archives.
- [x] Serve static files, MIME types, HEAD requests and SPA fallback.
- [x] Per-project ports, search, rename, file browser and start/stop.
- [x] Private loopback default and opt-in LAN sharing.
- [ ] Per-project access tokens and TLS.
- [ ] Persistent foreground-service hosting and lifecycle recovery.
- [ ] Multiple concurrent HTTP worker limits and request metrics.

## Milestone 2 — Rust API projects
- [x] Create multiple Rust API project entries.
- [x] Provision one managed SQLite database per Rust API project.
- [x] Embedded Rust HTTP service with health/info/routes endpoints.
- [x] Persistent SQLite-backed item CRUD endpoints.
- [x] Per-project port, start/stop and LAN binding.
- [ ] User-defined Rust route handlers / project code compilation.
- [ ] Arbitrary precompiled Rust executable support after Android sandbox validation.
- [ ] Per-project environment variables, logs and health monitoring.

## Milestone 3 — SQLite management
- [x] Create/list SQLite databases and inspect tables/row counts.
- [x] SQL console with bounded result output.
- [x] Import/export backups, rename, delete, VACUUM and integrity check.
- [x] Associate a database with a project.
- [x] Protect active project databases from rename/delete.
- [ ] Table editor, schema designer and migration history.
- [ ] Scheduled backups and restore points.

## Milestone 4 — Other database engines
- [ ] Evaluate embedded PostgreSQL compatibility and resource cost.
- [ ] Evaluate MySQL/MariaDB and Redis feasibility on Android.
- [ ] Add real connection drivers and secret storage for remote profiles.

## Milestone 5 — Release hardening
- [ ] Android instrumentation and physical-device LAN tests.
- [ ] Request limits, authentication, TLS and safe CORS defaults.
- [ ] Background service, notification controls and restart recovery.
- [ ] Runtime resource budgets and diagnostics.
