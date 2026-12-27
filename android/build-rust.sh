#!/usr/bin/env bash
set -euo pipefail

ANDROID_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$ANDROID_DIR/.." && pwd)"
JNI_LIBS="$ANDROID_DIR/app/src/main/jniLibs"

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "cargo-ndk is required. Install it with: cargo install cargo-ndk" >&2
  exit 1
fi

mkdir -p "$JNI_LIBS"
cargo ndk \
  -t arm64-v8a \
  -t armeabi-v7a \
  -o "$JNI_LIBS" \
  build --release --manifest-path "$REPO_ROOT/Cargo.toml" -p redus-core

echo "Rust native libraries copied to: $JNI_LIBS"
