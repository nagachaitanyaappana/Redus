# Redus architecture

## Product model

Redus is a local-first Android hosting manager. The Android application owns user interaction, permissions, lifecycle integration, and notifications. A Rust library owns platform-independent project and runtime orchestration logic.

```text
Android UI (Kotlin + Jetpack Compose)
              |
         JNI boundary
              |
      Rust core library
       /      |       \
  Projects  Runtime  Database
             adapters adapters
              |
    Android-compatible processes
              |
       Local HTTP endpoints
```

## Why universal runtime support

The product should not impose Rust as the only application language. Each runtime is an adapter with a declared capability set. The UI must distinguish between supported, installable, unavailable, and unsupported runtimes.

Initial adapters:
- Static files: served directly by the Redus host.
- Rust: Android-ABI-compatible executable, subject to Android process and packaging constraints.

Later candidates:
- Node.js, Python, Java, and Go.
- SQLite, PostgreSQL, MariaDB/MySQL, and Redis.

A database adapter is not automatically bundled just because its name appears in the UI. Each engine needs a tested Android-compatible distribution, storage plan, lifecycle strategy, and resource budget.

## Android execution model

Do not assume a general Linux environment or Docker daemon. Runtime adapters must account for Android ABI, app sandboxing, executable-loading restrictions, scoped storage, foreground-service requirements, process death, and battery management.

Long-running hosting should be user-visible and designed around current Android foreground-service policy. The app must not silently promise uninterrupted background hosting.

## Security defaults

- Bind to loopback by default.
- LAN exposure must be an explicit per-project setting.
- Never expose admin controls or logs on public interfaces.
- Keep secrets out of logs and exported project metadata.
- Validate project paths and reject traversal outside approved project storage.
- Do not execute imported project commands without explicit user confirmation.
- Keep runtime installation and project execution separate.

## Milestones

1. Android shell and Rust/JNI bridge.
2. Project registry and SQLite metadata.
3. Static file hosting and local preview.
4. Runtime adapter contract and first executable runtime.
5. Logs, lifecycle controls, resource limits, and LAN opt-in.
6. Additional runtimes and database engines after device testing.
