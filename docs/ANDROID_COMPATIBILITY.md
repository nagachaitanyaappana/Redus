# Android compatibility policy

Redus targets Android phones, not generic Linux distributions. Runtime availability is based on what is actually packaged and tested on the device.

| Workload | Current status | Notes |
| --- | --- | --- |
| Static HTML/CSS/JS | Implemented | App-private files served by the embedded Rust HTTP server. Includes common MIME types and SPA fallback. |
| Redus Rust API template | Implemented | Rust HTTP service is packaged in `libredus_core.so`; each project has a managed SQLite database and JSON CRUD endpoints. |
| Arbitrary Rust executable | Not supported | Android executable-loading and app-sandbox restrictions need a separate validated design. |
| Arbitrary Rust source repository | Not supported | Redus does not compile user Rust source on-device or run arbitrary uploaded binaries. |
| SQLite | Implemented | Managed local database files, SQL console, import/export, VACUUM, integrity check and project association. |
| PostgreSQL / MySQL / MariaDB | Not implemented | Connection bookmarks are informational only; no embedded servers or connection drivers yet. |
| Node.js / Python / Java / Go | Not implemented | Requires Android-compatible packaging, ABI and process-lifecycle testing. |
| Redis | Not implemented | Memory and lifecycle costs need evaluation. |

## Required checks before enabling a runtime

1. Confirm the device ABI and Android API level.
2. Verify runtime binaries or libraries are legally and technically distributable.
3. Test execution under the app sandbox and SELinux policy.
4. Test foreground/background behavior and process recovery.
5. Apply project storage boundaries and port restrictions.
6. Measure memory, CPU, battery, and thermal impact on representative devices.

## Hosting constraints

- Private loopback binding is the default.
- LAN binding is opt-in and currently uses plain HTTP without visitor authentication.
- The embedded Rust API supports write routes, so LAN mode must only be used on a trusted network.
- A foreground service and restart recovery are not implemented; Android may stop hosts when reclaiming the app.

A runtime shown as unavailable must not be presented as installable or supported merely because an adapter exists in source code.
