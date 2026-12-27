#!/system/bin/sh
# Joy-Con 2 Driver. Never replace an existing startup task.
set -eu
export PATH=/system/bin
umask 077
dir=/data/joycon2-motion
boot=/data/boot_start.sh
pkg=dev.joycon2.driver
[ "$(id -u)" = 0 ]
[ "$(getprop ro.build.display.id)" = 'Thor_V1.0.0.377_20260206_165408_user' ]
[ "$(stat -c %g /dev/uhid)" = 3011 ]
[ ! -e "$boot" ] && [ ! -L "$boot" ] || exit 1
pm list packages -U --user 0 "$pkg" | grep -Fxq 'package:dev.joycon2.driver uid:@UID@'
apk=$(pm path --user 0 "$pkg" | sed -n 's/^package://p' | head -1)
case "$apk" in /data/app/*/base.apk) ;; *) exit 1 ;; esac
mkdir "$dir"
trap 'rm -f "$dir/driver.apk" "$dir/start"; rmdir "$dir"' EXIT
cp "$apk" "$dir/driver.apk"
[ "$(sha256sum "$dir/driver.apk" | cut -c1-64)" = '@HASH@' ]
chmod 444 "$dir/driver.apk"
chmod 711 "$dir"
cat > "$dir/start" <<'START'
#!/system/bin/sh
# Joy-Con 2 Driver offline motion v1
export PATH=/system/bin
(
    n=0
    while [ "$(getprop sys.boot_completed)" != 1 ]; do
        n=$((n+1))
        [ "$n" -lt 120 ] || exit 1
        sleep 1
    done
    [ "$(getprop ro.build.display.id)" = 'Thor_V1.0.0.377_20260206_165408_user' ] || exit 1
    [ "$(stat -c %g /dev/uhid)" = 3011 ] || exit 1
    pm list packages -U --user 0 dev.joycon2.driver | grep -Fxq 'package:dev.joycon2.driver uid:@UID@' || exit 1
    apk=/data/joycon2-motion/driver.apk
    [ "$(sha256sum "$apk" | cut -c1-64)" = '@HASH@' ] || exit 1
    export CLASSPATH="$apk"
    exec /system/bin/app_process /system/bin dev.joycon2.driver.OfflineMotion @UID@ @INODE@
) </dev/null >/dev/null 2>&1 &
START
chmod 700 "$dir/start"
ln "$dir/start" "$boot"
trap - EXIT
