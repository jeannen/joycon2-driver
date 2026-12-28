#!/system/bin/sh
# One explicit setup for this signed app and this primary user. Never replace an unrelated startup file.
set -eu
export PATH=/system/bin
umask 077
dir=/data/joycon2-setup
boot=/data/boot_start.sh
pkg=dev.joycon2.driver
module=android.hardware.bluetooth@1.1-impl-joycon2.so
apkhash=$1
uid=$2
inode=$3
mode=$4
verify() { [ "$(sha256sum "$1" | cut -c1-64)" = "$2" ]; }
[ "$(id -u)" = 0 ]
[ "$(getprop ro.build.display.id)" = 'Thor_V1.0.0.377_20260206_165408_user' ]
[ "$(stat -c %g /dev/uhid)" = 3011 ]
case "$uid" in 1[0-9][0-9][0-9][0-9]) ;; *) exit 1 ;; esac
case "$inode" in ''|*[!0-9]*) exit 1 ;; esac
case "$mode" in motion|both) ;; *) exit 1 ;; esac
[ "$(stat -c '%u %i' /data/user_de/0/$pkg/files)" = "$uid $inode" ]
pm list packages -U --user 0 "$pkg" | grep -Fxq "package:$pkg uid:$uid"
apk=$(pm path --user 0 "$pkg" | sed -n '1s/^package://p')
case "$apk" in /data/app/*/base.apk) ;; *) exit 1 ;; esac
[ ! -L "$boot" ]
[ ! -e "$dir" ] && [ ! -L "$dir" ] || exit 1
previous=none
if [ -e "$boot" ]; then
    [ "$(stat -c '%u %a' "$boot")" = '0 700' ]
    if [ "$boot" -ef /data/joycon2-motion/start ] && grep -Fxq '# Joy-Con 2 Driver offline motion v1' "$boot"; then
        previous=motion
    elif [ "$boot" -ef /data/joycon2-wake/boot ] && verify "$boot" 9802f16cc99ab6e9baa82efb9b3a2cce4ca1256de43671058307e49a92d0c656; then
        previous=private
        [ "$mode" = both ]
    else
        exit 1
    fi
fi
if [ "$mode" = both ]; then
    [ "$(getenforce)" = Permissive ]
    [ ! -e /odm/lib64 ]
    [ "$(getprop init.svc.vendor.bluetooth-1-1-qti)" = running ]
    verify /vendor/lib64/hw/android.hardware.bluetooth@1.1-impl-qti.so 08703cc523f8c215e7f4dcc0124ab3002d62f925aa6e935f8f82909f616945ed
fi
mkdir "$dir"
cleanup() {
    if [ ! "$boot" -ef "$dir/start" ]; then
        for entry in previous driver.apk app peers radio "$module" start next; do
            if [ -f "$dir/$entry" ]; then rm -f "$dir/$entry"; fi
        done
        rmdir "$dir"
    fi
}
trap cleanup EXIT
if [ "$previous" != none ]; then ln "$boot" "$dir/previous"; fi
cp "$apk" "$dir/driver.apk"
verify "$dir/driver.apk" "$apkhash"
chmod 444 "$dir/driver.apk"
stat -c '%u %i' /data/user/0/$pkg >"$dir/app"
if [ "$mode" = both ]; then
    # Read only the two saved device addresses. Nothing from app storage is executed.
    prefs=/data/user/0/$pkg/shared_prefs/pad.xml
    [ -f "$prefs" ] && [ ! -L "$prefs" ] && [ "$(stat -c %u "$prefs")" = "$uid" ] || exit 1
    (
        dumpsys bluetooth_manager | sed -n '1,6s/^ *address: *//p'
        for key in device0 device1; do
            sed -n "s/.*name=\"$key\">\([^<]*\)<.*/\1/p" "$prefs"
        done
    ) | tr 'a-f' 'A-F' >"$dir/peers"
    [ "$(wc -c <"$dir/peers")" -eq 54 ]
    [ "$(grep -Ec '^([0-9A-F]{2}:){5}[0-9A-F]{2}$' "$dir/peers")" = 3 ]
    [ "$(sort -u "$dir/peers" | wc -l)" -eq 3 ]
    if grep -Eq '^(02:00:00:00:00:00|00:00:00:00:00:00|FF:FF:FF:FF:FF:FF)$' "$dir/peers"; then exit 1; fi
    chown "0:$uid" "$dir/peers"
    chmod 400 "$dir/peers"
    unzip -p "$dir/driver.apk" "assets/$module" >"$dir/$module"
    verify "$dir/$module" 7eab3221ab4d16f48935aa40a5ff55a3135e36573ee9fb0d1e18906e7cb52385
    unzip -p "$dir/driver.apk" assets/thor-radio.sh >"$dir/radio"
    [ -s "$dir/radio" ]
fi
radio=none
if [ -f "$dir/radio" ]; then radio=$(sha256sum "$dir/radio" | cut -c1-64); fi
unzip -p "$dir/driver.apk" assets/thor-start.sh | sed "s/@UID@/$uid/g;s/@INODE@/$inode/g;s/@HASH@/$apkhash/g;s/@RADIO@/$radio/g" >"$dir/start"
grep -Fxq '# Joy-Con 2 Driver shared setup v1' "$dir/start"
sh -n "$dir/start"
chmod 700 "$dir/start"
chmod 711 "$dir"
if [ "$previous" = none ]; then
    ln "$dir/start" "$boot"
else
    [ "$boot" -ef "$dir/previous" ]
    ln "$dir/start" "$dir/next"
    mv -f "$dir/next" "$boot"
fi
trap - EXIT
