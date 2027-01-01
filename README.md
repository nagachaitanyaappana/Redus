# Redus

Redus is an Android-first code editor built with Rust and Dioxus. The initial engineering target is responsive editing on devices with 4 GB RAM.

## Principles

- Rust for application logic and editor services.
- Dioxus components and signals for a fully Rust-authored reactive UI.
- Small, explicit dependencies and bounded background work.
- Incremental parsing and visible-range rendering as editor capabilities are added.
- No JavaScript application layer or React runtime.

## Current foundation

- Dioxus mobile application shell with a compact editor layout.
- Reactive file tabs, explorer visibility, search panel and editor buffer.
- `redus-editor-core`: dependency-light document model, UTF-8-safe edits, search and workspace path validation.
- Rust CI and Android build instructions.

This is an early foundation, not yet a complete IDE. The current editor surface is a multiline editing control; syntax-aware rendering, completion, diagnostics, persistent workspace access and terminal integration are follow-on milestones.

## Rendering note

The stable Dioxus mobile renderer uses the Android system WebView. The application and UI components are authored in Rust, but the WebView performs the UI rendering. Dioxus' WGPU/Blitz native renderer is experimental, so Redus does not depend on it for its first Android milestone. See the [Dioxus mobile guide](https://dioxuslabs.com/learn/0.7/guides/platforms/mobile/) and [renderer overview](https://dioxuslabs.com/learn/0.7/beyond/project_structure/).

## Requirements

- Rust stable (edition 2024 support)
- Android SDK and NDK
- Android platform-tools / ADB
- Dioxus CLI (`dx`)

Install the Android Rust target and Dioxus CLI:

```sh
rustup target add aarch64-linux-android
cargo install dioxus-cli --locked
```

Set `ANDROID_HOME` and `ANDROID_NDK_HOME` to your installed SDK and NDK paths, then connect an Android device with USB debugging enabled.

## Android development

```sh
cd app
dx serve --platform android
```

Build a release package:

```sh
cd app
dx build --platform android --release
```

Run core tests:

```sh
cargo test --workspace
```

## Performance policy

The 4 GB RAM goal is a test target, not a measured claim. We will measure cold start, idle memory, typing latency, scroll frame time and memory growth on physical devices before setting reliable budgets. Large-file support must use bounded buffers, incremental parsing and visible-range work rather than repeatedly processing the whole document.
