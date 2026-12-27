# Android application

The Android app uses Kotlin and Jetpack Compose for the dashboard. The Rust core is compiled as an Android native library and called through JNI.

## Build prerequisites

- Android Studio with Android SDK Platform 36.
- JDK 17.
- Rust stable toolchain and Android Rust targets.
- Android NDK installed through Android Studio.
- `cargo-ndk` (`cargo install cargo-ndk`).
- Gradle 8.13 through the project Gradle wrapper or Android Studio's Gradle integration.

## Build the Rust library

From the repository root:

```bash
bash android/build-rust.sh
```

The script builds `arm64-v8a` and `armeabi-v7a` and places the native libraries under `android/app/src/main/jniLibs/`.

## Build the Android app

Open this `android/` directory in Android Studio and use the project Gradle wrapper. From a terminal, once the wrapper is present:

```bash
./gradlew assembleDebug
```

## LAN sharing

The dashboard has a Share on local network switch. Enable it before starting the demo host. Redus binds the static server to `0.0.0.0` and displays reachable non-loopback IPv4 addresses with the host port. Other devices must be connected to the same Wi-Fi/LAN and the network must permit client-to-client connections.

LAN mode is HTTP without visitor authentication. Use a trusted network and only share non-sensitive static content. Stop the host to close the listening socket. The app does not expose an administration API.

## Current implementation boundary

Implemented: Compose dashboard, JNI engine handshake, Rust project metadata registry, static-site serving, loopback mode, and opt-in LAN mode.

Not implemented: project import, multiple active projects, background foreground-service hosting, runtime process supervision, Node.js/Python/Java/Go execution, TLS/authentication, and database administration.
