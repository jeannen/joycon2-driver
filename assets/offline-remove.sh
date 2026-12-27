#!/system/bin/sh
# Remove only this driver's startup task. Restart to stop the running helper.
set -eu
export PATH=/system/bin
dir=/data/joycon2-motion
boot=/data/boot_start.sh
[ "$(id -u)" = 0 ]
[ ! -L "$dir" ] && [ -f "$dir/start" ] || exit 1
grep -Fxq '# Joy-Con 2 Driver offline motion v1' "$dir/start"
if [ -e "$boot" ] || [ -L "$boot" ]; then
    [ ! -L "$boot" ] && [ "$boot" -ef "$dir/start" ] || exit 1
    rm "$boot"
fi
rm "$dir/start" "$dir/driver.apk"
rmdir "$dir"
