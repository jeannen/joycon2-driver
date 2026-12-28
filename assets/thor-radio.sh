#!/system/bin/sh
# Thor 377 only. A single startup attempt. Normal Bluetooth owns the radio.
set -eu
export PATH=/system/bin
umask 077
dir=/data/joycon2-setup
stage=/data/local/JoyConWake377
service=vendor.bluetooth-1-1-qti
module=android.hardware.bluetooth@1.1-impl-joycon2.so
vendor=/vendor/lib64/hw/android.hardware.bluetooth@1.1-impl-qti.so
log_state() { log -t JoyConWake "$1"; }
verify() { [ "$(sha256sum "$1" | cut -c1-64)" = "$2" ]; }
pid() { getprop init.svc_debug_pid.$service; }
state() { timeout 4 dumpsys bluetooth_manager | sed -n '1,6s/^ *state: *//p'; }
stock_view() { [ "$(grep ' /odm ' /proc/self/mountinfo)" = "$original" ]; }
restore_on=0
owns_stage=0
loaded=0
cleanup() {
    set +e
    if grep -q " /odm ro,.* - overlay .*lowerdir=$stage/driver:/odm" /proc/self/mountinfo; then
        umount -l /odm
    fi
    if stock_view; then
        if grep -q " $stage/joint .* - overlay " /proc/self/mountinfo; then umount -l "$stage/joint"; fi
        if grep -q " $stage .* - tmpfs " /proc/self/mountinfo; then umount -l "$stage"; fi
        if [ "$owns_stage" = 1 ]; then rmdir "$stage"; fi
        log_state "Stock file view verified"
    else
        log_state "Unexpected device file view. Restart required"
    fi
    if [ "$restore_on" = 1 ]; then
        timeout 6 cmd bluetooth_manager enable
        timeout 10 cmd bluetooth_manager wait-for-state:STATE_ON
        log_state "Bluetooth $(state)"
    fi
    if [ "$loaded" = 1 ] && stock_view && [ "$(pid)" = "$new" ] && [ "$(state)" = "$prior" ]; then
        settings get global boot_count >"$dir/ready"
        chown "0:$(stat -c %g "$dir/peers")" "$dir/ready"
        chmod 440 "$dir/ready" "$dir/peers"
        return 0
    else
        log_state "Startup did not complete"
        exit 1
    fi
}
[ "$(id -u)" = 0 ]
[ "$(getprop ro.build.display.id)" = Thor_V1.0.0.377_20260206_165408_user ]
[ "$(getenforce)" = Permissive ] || exit 1
[ "$(getprop init.svc.$service)" = running ]
[ -n "$(pid)" ]
[ ! -e /odm/lib64 ]
[ ! -e "$stage" ]
[ "$(grep -c ' /odm ' /proc/self/mountinfo)" = 1 ]
original=$(grep ' /odm ' /proc/self/mountinfo)
verify "$vendor" 08703cc523f8c215e7f4dcc0124ab3002d62f925aa6e935f8f82909f616945ed
verify "$dir/$module" 7eab3221ab4d16f48935aa40a5ff55a3135e36573ee9fb0d1e18906e7cb52385
[ "$(stat -c '%u %i' /data/user/0/dev.joycon2.driver)" = "$(cat "$dir/app")" ]
[ "$(getprop sys.boot_completed)" = 1 ]
[ "$(settings get global airplane_mode_on)" = 0 ]
prior=$(state)
case "$prior:$(settings get global bluetooth_on)" in
    ON:1|OFF:0) ;;
    *) log_state "Bluetooth state unsettled. Skipped"; exit 1 ;;
esac
mkdir "$dir/attempt"
mkdir "$stage"
owns_stage=1
trap cleanup EXIT
trap 'exit 2' HUP INT TERM
mount -t tmpfs -o mode=0755,size=2M,nosuid,nodev tmpfs "$stage"
umask 022
mkdir -p "$stage/driver/lib64/hw" "$stage/joint"
file="$stage/driver/lib64/hw/$module"
cp "$dir/$module" "$file"
chmod 644 "$file"
verify "$file" 7eab3221ab4d16f48935aa40a5ff55a3135e36573ee9fb0d1e18906e7cb52385
umask 077
cp "$dir/peers" "$stage/peers"
chown 0:1002 "$stage/peers"
chmod 440 "$stage/peers"
mount -t overlay -o ro,lowerdir="$stage/driver:/odm" overlay "$stage/joint"
cmp "$stage/joint/etc/build.prop" /odm/etc/build.prop
[ "$(ls -A "$stage/driver")" = lib64 ]
[ "$(ls -A "$stage/driver/lib64/hw")" = "$module" ]
stock_view
[ "$prior" = "$(state)" ]
if [ "$prior" = ON ]; then
    restore_on=1
    timeout 6 cmd bluetooth_manager disable
    timeout 10 cmd bluetooth_manager wait-for-state:STATE_OFF
fi
for i in $(seq 1 30); do
    if ! pidof com.android.bluetooth >/dev/null; then break; fi
    sleep 0.1
done
if pidof com.android.bluetooth >/dev/null; then exit 1; fi
[ "$(state)" = OFF ]
old=$(pid)
[ -n "$old" ]
stock_view
mount --bind "$stage/joint" /odm
grep -q " /odm ro,.* - overlay .*lowerdir=$stage/driver:/odm" /proc/self/mountinfo
test -f "/odm/lib64/hw/$module"
setprop ctl.restart "$service"
for i in $(seq 1 35); do
    sleep 0.1
    new=$(pid)
    if [ -n "$new" ] && [ "$new" != "$old" ] && [ "$(getprop init.svc.$service)" = running ]; then
        sleep 0.8
        [ "$(pid)" = "$new" ]
        logcat -d --pid="$new" -s JoyConWake:I | grep -Fq 'Thor 377 driver ready'
        loaded=1
        exit 0
    fi
done
exit 1
