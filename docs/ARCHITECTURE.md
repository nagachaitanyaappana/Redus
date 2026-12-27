# Redus architecture

## Product model

Redus is a local-first Android hosting manager. Kotlin + Jetpack Compose owns the interface, Android permissions, storage and lifecycle integration. Rust owns project metadata and hosting primitives through JNI.

```text
Android UI (Kotlin + Jetpack Compose)
              |
         JNI boundary
              |
      Rust core library
       /      |       \
  Projects  Runtime  Static host
  registry  adapters   HTTP
              |
      Android-compatible
       runtime processes
```

## Runtime strategy

Redus is not intended to be Rust-only. Runtime adapters report whether a technology is available on the current Android device and eventually manage its lifecycle.

Candidates include static files, Rust, Node.js, Python, Java, Go, and custom executables. Database candidates include SQLite, PostgreSQL, MariaDB/MySQL, and Redis. A technology is not considered implemented merely because it appears in the roadmap; each needs a tested Android-compatible distribution and lifecycle strategy.

## Android execution model

Do not assume a general Linux environment or Docker daemon. Runtime adapters must account for Android ABI, app sandboxing, executable-loading restrictions, scoped storage, foreground-service requirements, process death, battery management, and available RAM. Long-running hosting must be user-visible and must not promise uninterrupted background execution until foreground-service behavior is implemented and tested.

## Network model

- Loopback mode binds to `127.0.0.1` and is the default.
- LAN mode binds to `0.0.0.0` only after the user explicitly enables sharing before starting the host.
- The dashboard displays the phone's non-loopback IPv4 addresses and the selected port.
- LAN mode serves the static project only; it does not expose Redus administration endpoints.
- Current LAN HTTP traffic is unencrypted and has no per-visitor authentication. Use it only on a trusted private network and never put secrets or private files in a shared static project.
- Stopping the host closes the listening socket and revokes access.

## Security defaults

- Bind to loopback by default; LAN exposure is opt-in.
- Never expose admin controls or logs on public interfaces.
- Keep secrets out of logs and exported project metadata.
- Validate project paths and reject traversal outside approved project storage.
- Do not execute imported project commands without explicit user confirmation.
- Keep runtime installation and project execution separate.

## Current implementation boundary

Implemented: Android dashboard, JNI engine handshake, SQLite metadata registry, static GET/HEAD file server, path traversal checks, loopback hosting, and opt-in LAN binding.

Not implemented: project import, multi-project supervision, background service, authentication/TLS, arbitrary runtime execution, and hosted database administration.
