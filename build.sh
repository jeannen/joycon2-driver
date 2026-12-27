#!/usr/bin/env bash
# Build a single Android APK. Signing material stays outside the source tree.
set -euo pipefail
cd "$(dirname "$0")"
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-"$HOME/Library/Android/sdk"}}
bt="$sdk/build-tools/35.0.0"
api="$sdk/platforms/android-33/android.jar"
if [[ ! -f "$api" || ! -x "$bt/d8" ]]; then
    echo "Set ANDROID_HOME to an SDK with platform 33 and build tools 35.0.0." >&2
    exit 1
fi
bash check.sh
ndk=${ANDROID_NDK_HOME:-"$sdk/ndk/28.2.13676358"}
case "$(uname -s)" in
    Darwin) host=darwin-x86_64 ;;
    Linux) host=linux-x86_64 ;;
    *) echo 'Use the Android NDK on Linux or macOS.' >&2; exit 1 ;;
esac
clang="$ndk/toolchains/llvm/prebuilt/$host/bin/clang"
if [[ ! -x "$clang" ]]; then
    echo "Set ANDROID_NDK_HOME to an Android NDK installation (tested with r28c)." >&2
    exit 1
fi
out=$(mktemp -d "${TMPDIR:-/tmp}/joycon-build.XXXXXXXX")
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/classes" "$out/dex" build
case "${1:-debug}" in
    debug)
        name=joycon2-driver-debug
        package=dev.joycon2.driver.debug
        store="$out/debug.p12"
        alias=debug
        export J2_STORE_PASSWORD=android
        keytool -genkeypair -keystore "$store" -alias "$alias" -keyalg RSA -keysize 2048 \
            -dname "CN=Temporary debug build" -validity 30 -storepass:env J2_STORE_PASSWORD \
            -keypass:env J2_STORE_PASSWORD -noprompt
        ;;
    release)
        store=${J2_KEYSTORE:?Set J2_KEYSTORE to the release keystore outside the project}
        alias=${J2_KEY_ALIAS:?Set J2_KEY_ALIAS}
        : "${J2_STORE_PASSWORD:?Set J2_STORE_PASSWORD}"
        name=joycon2-driver
        package=dev.joycon2.driver
        ;;
    *) echo 'Usage: bash build.sh [debug|release]' >&2; exit 2 ;;
esac
javac -proc:none --release 11 -cp "$api" -d "$out/classes" core/*.java android/*.java
"$bt/d8" --min-api 33 --lib "$api" --output "$out/dex" "$out"/classes/dev/joycon2/driver/*.class
"$bt/aapt2" compile --dir android/res -o "$out/resources.zip"
"$bt/aapt2" link -o "$out/base.apk" -I "$api" --manifest android/AndroidManifest.xml \
    --rename-manifest-package "$package" -A assets "$out/resources.zip"
build_effects() {
    mkdir -p "$out/dex/lib/$1"
    "$clang" --target="$2" -shared -fPIC -O2 -Wall -Wextra -Werror -Wl,-z,defs \
        -o "$out/dex/lib/$1/libjoycon_effects.so" android/EffectPad.c
}
build_effects arm64-v8a aarch64-linux-android33
build_effects armeabi-v7a armv7a-linux-androideabi33
build_effects x86_64 x86_64-linux-android33
build_effects x86 i686-linux-android33
(cd "$out/dex" && zip -q ../base.apk classes.dex lib/*/*.so)
"$bt/zipalign" -f 4 "$out/base.apk" "$out/aligned.apk"
"$bt/apksigner" sign --v4-signing-enabled false --ks "$store" --ks-key-alias "$alias" \
    --ks-pass env:J2_STORE_PASSWORD --out "$out/signed.apk" "$out/aligned.apk"
"$bt/apksigner" verify --print-certs "$out/signed.apk"
metadata=$("$bt/aapt" dump badging "$out/signed.apk" | sed -n '1p')
echo "$metadata"
[[ "$metadata" == "package: name='$package' "* ]] || exit 1
if [[ "${1:-debug}" == release ]]; then
    [[ "$metadata" != *"-dev'"* ]] || { echo "Set the release version before distribution." >&2; exit 1; }
fi
mv "$out/signed.apk" "build/$name.apk"
if [[ "${1:-debug}" == release ]]; then
    (cd build && shasum -a 256 "$name.apk" > "$name.apk.sha256")
fi
echo "Built build/$name.apk"
