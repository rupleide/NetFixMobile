#!/bin/bash
set -e
if [ $# -ne 2 ] || [ -z "$ANDROID_HOME" ]; then
  echo "ANDROID_HOME=<Android SDK> build.sh <папка usque-app> <aarch64|armv7|x86_64>"
  exit 1
fi
SDK="$(cygpath -m "$ANDROID_HOME")"
cd "$1"
case "$2" in
  aarch64) TARGET=aarch64-linux-android; CLANG=aarch64-linux-android ;;
  armv7) TARGET=armv7-linux-androideabi; CLANG=armv7a-linux-androideabi ;;
  x86_64) TARGET=x86_64-linux-android; CLANG=x86_64-linux-android ;;
  *) echo "Неизвестный процессор: $2"; exit 1 ;;
esac
NDK="$SDK/ndk/30.0.14904198"
BIN="$NDK/toolchains/llvm/prebuilt/windows-x86_64/bin"
CMAKE="$SDK/cmake/3.22.1/bin"
export RUSTUP_TOOLCHAIN=stable-x86_64-pc-windows-msvc ANDROID_NDK_HOME="$NDK" ANDROID_NDK_ROOT="$NDK"
export CMAKE_GENERATOR=Ninja CMAKE_MAKE_PROGRAM="$CMAKE/ninja.exe" LIBCLANG_PATH="$BIN" CARGO_INCREMENTAL=0
export PATH="$(cygpath -u "$CMAKE"):$(cygpath -u "$BIN"):$HOME/.cargo/bin:$PATH"
LOWER="${TARGET//-/_}"
export "CARGO_TARGET_${LOWER^^}_LINKER=$BIN/${CLANG}26-clang.cmd" "CC_$LOWER=$BIN/${CLANG}26-clang.cmd"
export "CXX_$LOWER=$BIN/${CLANG}26-clang++.cmd" "AR_$LOWER=$BIN/llvm-ar.exe"
SRC="$(cygpath -m "$PWD")"
SRC_W="$(cygpath -w "$PWD")"
export CARGO_TARGET_DIR="$PWD/target-$TARGET"
export RUSTFLAGS="--remap-path-prefix=$(cygpath -w "$HOME")=home --remap-path-prefix=$(cygpath -w "$HOME/.cargo")=cargo --remap-path-prefix=$SRC_W=src --remap-path-prefix=$SRC=src"
MAP="-ffile-prefix-map=$SRC=src -ffile-prefix-map=$(cygpath -m "$HOME")=home -ffile-prefix-map=$SRC_W=src"
export "CFLAGS_$LOWER=$MAP" "CXXFLAGS_$LOWER=$MAP" NETFIX_PREFIX_MAP="-ffile-prefix-map=$SRC=src"
cargo build --release -p netfix-warp --target "$TARGET"
ls -l "target-$TARGET/$TARGET/release/libnetfix_warp.so"
