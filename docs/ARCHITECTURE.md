# Redus architecture

## Current product boundary

Redus is a local-first Android hosting workspace focused on static sites and an embedded Rust API service. Kotlin + Jetpack Compose owns UI, Android storage pickers, lifecycle integration and project metadata. Rust owns HTTP serving and the embedded API runtime through JNI.

```text
Android Compose UI
    |-- project registry (SharedPreferences)
    |-- SQLite studio (Android SQLite)
    |
    +-- JNI
         +-- Rust static HTTP host
         +-- Rust API host
                +-- per-project SQLite file
```

## Static projects

A static project points at a copied app-private folder containing an `index.html`. The host supports GET/HEAD, common web MIME types, percent-decoded paths, canonical-root validation, traversal rejection and SPA fallback for extension-less paths.

## Rust API projects

Each Rust API project gets a dedicated SQLite file in Redus database storage. The Rust service is embedded in `libredus_core.so`; it is not a general-purpose executable runner. It provides health, info, route discovery, echo, and SQLite-backed item CRUD endpoints. Services are tracked independently by port.

Supporting arbitrary Rust repositories requires either compiling and packaging compatible Android native code or a constrained plugin ABI. Android's app sandbox, executable loading, ABI and linker namespace restrictions make simply running arbitrary uploaded ELF files an unsafe assumption. That capability remains unimplemented.

## Database management

The Android SQLite studio manages app-private `.db` files. It supports create, browse, SQL, backup import/export, rename, delete, VACUUM, integrity checks and project associations. Rust API services use the same managed SQLite files, so API mutations are visible in the studio.

Remote PostgreSQL/MySQL profiles are currently bookmarks only. They do not start servers or establish database connections.

## Network model

- Loopback mode binds to `127.0.0.1` and is the default.
- LAN mode binds to `0.0.0.0` only after explicit opt-in.
- The UI displays non-loopback IPv4 addresses and the selected port.
- Static content and Rust API endpoints are reachable in LAN mode.
- Current LAN HTTP has no TLS or visitor authentication. Rust API CRUD routes are writable; share only on a trusted private network.
- Stop the project to close its listener. No public-internet tunneling is provided.

## Android lifecycle constraints

Long-running servers can be stopped when Android reclaims the app. A foreground service and restart recovery are not implemented. The app must not promise continuous hosting while backgrounded.

## Security defaults

- Loopback by default; LAN opt-in.
- No administration endpoints are exposed by the HTTP hosts.
- Project imports are copied into app-private storage.
- Static host paths are canonicalized and constrained to the selected root.
- Database file names are validated and constrained to Redus database storage.
- Database rename/delete is blocked while a linked project is running.
- SQL console disables ATTACH, DETACH and extension loading.
- Do not store secrets in static project folders or expose writable APIs on untrusted networks.
