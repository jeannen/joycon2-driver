#!/system/bin/sh
# Joy-Con 2 Driver shared setup v1
# Start motion separately so a failed Bluetooth check cannot prevent motion startup.
export PATH=/system/bin
umask 077
dir=/data/joycon2-setup
(
    for n in $(seq 1 120); do
        [ "$(getprop sys.boot_completed)" != 1 ] || break
        sleep 1
    done
    [ "$(getprop sys.boot_completed)" = 1 ] || exit 1
    [ "$(getprop ro.build.display.id)" = Thor_V1.0.0.377_20260206_165408_user ] || exit 1
    [ "$(stat -c '%u %a' "$dir")" = '0 711' ] || exit 1
    if [ -f "$dir/peers" ]; then chmod 400 "$dir/peers"; fi
    [ "$(stat -c '%u %i' /data/user_de/0/dev.joycon2.driver/files)" = '@UID@ @INODE@' ] || exit 1
    apk=$dir/driver.apk
    [ "$(sha256sum "$apk" | cut -c1-64)" = '@HASH@' ] || exit 1
    if [ "$(stat -c %g /dev/uhid)" = 3011 ]; then
        CLASSPATH="$apk" /system/bin/app_process /system/bin dev.joycon2.driver.OfflineMotion @UID@ @INODE@ &
    fi
    [ -f "$dir/radio" ] || exit 0
    [ "$(sha256sum "$dir/radio" | cut -c1-64)" = '@RADIO@' ] || exit 1
    sleep 3
    /system/bin/sh "$dir/radio" && rmdir "$dir/attempt"
) </dev/null >/dev/null 2>&1 &
