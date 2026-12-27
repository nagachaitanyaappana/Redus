# Redus

**A local-first Android hosting workspace powered by Rust.**

Redus currently focuses on static websites and per-project Rust API services. The Android app provides project operations and a local SQLite studio.

## Implemented

### Static websites
- Create a starter website, import a built website folder, or clone a public GitHub/GitLab repository archive.
- Serve HTML, CSS, JavaScript, images, fonts, JSON and WASM.
- SPA fallback for extension-less routes.
- Per-project ports, start/stop, preview, copy URL, file browser, search and rename.
- Private loopback hosting by default; opt-in LAN sharing.

### Rust API projects
- Create multiple independently managed Rust API projects.
- Each project gets its own SQLite database.
- Rust service is compiled into Redus and runs natively through JNI.
- Built-in JSON API: health, info, route listing, and persistent item CRUD.
- Routes: `GET /api/items`, `POST /api/items`, `PUT /api/items/:id`, `DELETE /api/items/:id`.
- Per-project port, start/stop and LAN setting.

**Important runtime boundary:** this is a Redus-embedded Rust API runtime/template, not yet a general runner for arbitrary Rust source repositories or uploaded ELF executables. Android app sandbox and executable-loading restrictions need a separate, tested packaging design before claiming arbitrary Rust binary support.

### SQLite studio
- Create and browse local SQLite databases.
- View table names and row counts.
- Run SQL with bounded result display.
- Create a starter schema, rename, delete, optimize (VACUUM), and run integrity checks.
- Import and export SQLite backups.
- Link databases to projects; Rust API projects are provisioned with their own database.
- Prevent rename/delete while a linked project is running.

Remote PostgreSQL/MySQL bookmarks are informational only; Redus does not run or connect to those servers yet.

## Network access

Private mode binds to `127.0.0.1`. LAN mode binds to `0.0.0.0` only when enabled before starting a project. The Projects screen displays reachable phone IPv4 URLs.

LAN HTTP currently has no TLS or visitor authentication. The embedded Rust API includes write endpoints, so only enable LAN access on a trusted network. Do not expose sensitive data. Stop the project to close its listener.

## Android constraints

Redus does not assume Docker or a conventional Linux server environment. Android app sandboxing, ABI compatibility, process restrictions, foreground-service rules, battery management and available RAM constrain arbitrary runtimes. Background hosting is not yet guaranteed after the app is swiped away or the OS reclaims it.

## Build

Requirements: Android Studio / SDK 36, JDK 17, Android NDK, Rust stable, Android Rust targets, and `cargo-ndk`.

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo install cargo-ndk
bash android/build-rust.sh
```

Open `android/` in Android Studio using Gradle 8.13, or run `gradle --no-daemon -p android assembleDebug` with Gradle 8.13 installed.

## Repository

- `android/` — native Android app and Compose UI.
- `crates/redus-core/` — Rust engine, static server and Rust API service.
- `docs/RUST_API_TEMPLATE.md` — endpoint examples and database usage.
- `docs/` — architecture and roadmap.

Redus is an early development build. Always test the generated APK on a physical device before relying on it as a server.
