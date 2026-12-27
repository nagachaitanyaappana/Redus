# Android application

The Android app uses Kotlin and Jetpack Compose for UI, permissions, storage pickers, notifications, and lifecycle integration. The Rust core is compiled as an Android native library and called through JNI.

## Modules

- `app/` — Android application and Compose dashboard.
- `../crates/redus-core/` — Rust domain model, SQLite project registry, runtime adapter contract, and JNI entry point.

## Build prerequisites

- Android Studio with Android SDK Platform 36.
- JDK 17.
- Rust stable toolchain.
- Android NDK installed through Android Studio.
- `cargo-ndk` (`cargo install cargo-ndk`).

## Build the Rust library

From this directory:

```bash
bash build-rust.sh
```

The script builds the Rust core for `arm64-v8a` and `armeabi-v7a`, then places the native libraries under `app/src/main/jniLibs/`.

## Build the Android app

Open this `android/` directory in Android Studio and build/run the `app` configuration. The project currently has no checked-in Gradle wrapper; Android Studio can import it using an installed Gradle distribution.

## Current implementation boundary

The Compose dashboard and JNI version handshake are present. The SQLite project registry and runtime adapter contract exist in the Rust core. Static-site serving, project import, process supervision, and database administration are not implemented yet.
