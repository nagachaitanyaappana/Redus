# Android application

The Android app will use Kotlin and Jetpack Compose for UI, permissions, storage pickers, notifications, and lifecycle integration. The Rust core will be compiled as an Android native library and called through JNI.

## Planned modules

- `app`: Android application and Compose UI.
- `native`: Rust build integration and JNI boundary.

## Build prerequisites

- Android Studio and Android SDK.
- JDK compatible with the selected Android Gradle Plugin.
- Rust toolchain with Android targets.
- cargo-ndk for producing ABI-specific native libraries.

The Gradle project and JNI implementation will be introduced in the next implementation milestone. This directory is documentation-only at present.
