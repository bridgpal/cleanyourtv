#!/bin/sh
set -eu
cd "$(dirname "$0")"
target=armv7-linux-androideabi
out=../app/build/rustMotion/armeabi-v7a
mkdir -p "$out"
host=$(rustc -vV | sed -n 's/^host: //p')
linker="$(rustc --print sysroot)/lib/rustlib/$host/bin/rust-lld"
rustc --edition 2021 --target "$target" --crate-type lib --emit=obj -C panic=abort -C opt-level=3 -C relocation-model=pic motion.rs -o ../app/build/motion.o
"$linker" -flavor gnu -shared --no-undefined --gc-sections -s -z max-page-size=16384 -soname libmotion.so ../app/build/motion.o -o "$out/libmotion.so"
