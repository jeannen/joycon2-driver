#!/system/bin/sh
# Undo shared setup and restore an existing startup task if we saved it.
set -eu
export PATH=/system/bin
dir=/data/joycon2-setup
boot=/data/boot_start.sh
[ "$(id -u)" = 0 ]
[ ! -L "$boot" ] || exit 1
if [ -e "$dir" ]; then
    [ "$1" = shared ]
    [ ! -L "$dir" ] && [ "$(stat -c '%u %a' "$dir")" = '0 711' ] || exit 1
    [ "$boot" -ef "$dir/start" ]
    grep -Fxq '# Joy-Con 2 Driver shared setup v1' "$boot"
    [ ! -e /data/local/JoyConWake377 ]
    if [ -e "$dir/previous" ]; then
        [ "$dir/previous" -ef /data/joycon2-motion/start ] || [ "$dir/previous" -ef /data/joycon2-wake/boot ] || exit 1
        mv -f "$dir/previous" "$boot"
    else
        rm "$boot"
    fi
    for entry in radio peers app start driver.apk ready android.hardware.bluetooth@1.1-impl-joycon2.so; do
        if [ -f "$dir/$entry" ]; then rm "$dir/$entry"; fi
    done
    if [ -d "$dir/attempt" ]; then rmdir "$dir/attempt"; fi
    rmdir "$dir"
    exit 0
fi
[ "$1" = legacy ]
dir=/data/joycon2-motion
[ ! -L "$dir" ] && [ -f "$dir/start" ] || exit 1
grep -Fxq '# Joy-Con 2 Driver offline motion v1' "$dir/start"
if [ -e "$boot" ] || [ -L "$boot" ]; then
    [ ! -L "$boot" ] && [ "$boot" -ef "$dir/start" ] || exit 1
    rm "$boot"
fi
rm "$dir/start" "$dir/driver.apk"
rmdir "$dir"
