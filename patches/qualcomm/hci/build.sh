#!/bin/bash
set -eu
cd "$(dirname "$0")"
build=../../../build/hci
mkdir -p "$build"
llvm=${LLVM_HOME:-/opt/homebrew/opt/llvm}
sdk=${ANDROID_HOME:-"$HOME/Library/Android/sdk"}
root=.
h=${THOR_HIDL_DIR:?Set THOR_HIDL_DIR to the generated HIDL header root with device link libraries in libs/}
v=${THOR_VNDK_INCLUDE:?Set THOR_VNDK_INCLUDE to arm64/include from VNDK 33}
incs=(-I"$root" -isystem "$h" -isystem "$v/external/libcxx/include" -isystem "$v/generated-headers/bionic/libc/libc/android_vendor.33_arm64_armv8-a_shared/gen/include")
for path in system/libhidl/base system/libhidl/transport system/core/libutils system/core/libcutils system/core/libsystem system/libbase system/logging/liblog system/libhwbinder system/libfmq; do
  incs+=(-isystem "$v/$path/include")
done
for path in "$v"/generated-headers/system/libhidl/transport/*/*/*/gen; do incs+=(-isystem "$path"); done
incs+=(-isystem "$v/system/libfmq/base" -isystem "$v/bionic/libc/kernel/uapi" -isystem "$v/bionic/libc/kernel/uapi/asm-arm64" -isystem "$v/bionic/libc/kernel/android/uapi" -isystem "$v/system/logging/liblog/include_vndk")
opts=(--target=aarch64-linux-android33 -std=c++17 -mno-outline-atomics -fPIC -fno-exceptions -fno-rtti -fvisibility=hidden -O2 -Wall -Wextra -Werror -nostdinc++ -D__ANDROID_VNDK__ -D__ANDROID_VENDOR__)
"$llvm"/bin/clang++ "${opts[@]}" "${incs[@]}" -c Thor377.cpp -o "$build/adapter.o"
out=android.hardware.bluetooth@1.1-impl-joycon2.so
"$sdk"/build-tools/35.0.0/lld -flavor gnu -shared --no-undefined -z relro -z now -z noexecstack -soname "$out" "$build/adapter.o" -L"$h/libs" -l:android.hardware.bluetooth@1.1.so -l:android.hardware.bluetooth@1.0.so -lhidlbase -lutils -lc++ -lc -llog "$h/libs/libdl.so" -o "$build/$out"
"$llvm"/bin/llvm-readelf -d "$build/$out" | grep NEEDED
