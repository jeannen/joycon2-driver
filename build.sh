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
# Resolve only the Android classes used by the optional Shizuku integration.
mkdir -p build/deps "$out/lib"
while read -r digest module; do
    artifact="$module-13.1.5.aar"
    archive="build/deps/$artifact"
    if [[ ! -f "$archive" ]]; then
        curl -fsSL --retry 2 "https://repo.maven.apache.org/maven2/dev/rikka/shizuku/$module/13.1.5/$artifact" -o "$out/$artifact"
        printf '%s  %s\n' "$digest" "$out/$artifact" | shasum -a 256 -c -
        mv "$out/$artifact" "$archive"
    fi
    printf '%s  %s\n' "$digest" "$archive" | shasum -a 256 -c -
    unzip -p "$archive" classes.jar > "$out/lib/$module.jar"
done < shizuku.sha256
javac -proc:none --release 11 -cp "$api:$out/lib/*" -d "$out/classes" core/*.java android/*.java
"$bt/d8" --min-api 33 --lib "$api" --output "$out/dex" "$out"/classes/dev/joycon2/driver/*.class "$out"/lib/*.jar
"$bt/aapt2" compile --dir android/res -o "$out/resources.zip"
sed "s/android:authorities=\"dev.joycon2.driver.shizuku\"/android:authorities=\"$package.shizuku\"/" android/AndroidManifest.xml > "$out/AndroidManifest.xml"
"$bt/aapt2" link -o "$out/base.apk" -I "$api" --manifest "$out/AndroidManifest.xml" \
    --rename-manifest-package "$package" -A assets "$out/resources.zip"
(cd "$out/dex" && zip -q ../base.apk classes.dex)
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
