# The part of setup.ps1 that runs on the frame itself, as root. Every step can be repeated safely.
# Usage: frame.sh <step> [values]. Prints OK or FAILED for each thing it does.
dir=/data/local/tmp/ff
logo=/dev/block/platform/1021c000.rksdmmc/by-name/resource
app=com.flightframe
maker=CTylj+LTuyY+JuspYVMCOSHr2jrol9XXPZdMpy03luw/EDgo  # Part of the public key of a computer the maker left with access.

ok() { echo "OK      $1"; }
no() { echo "FAILED  $1"; }
sum() { md5sum $1 | cut -c1-32; }
off() { dumpsys package $1 | grep -qE "User 0:.*enabled=[23]"; }

case $1 in
apps)  # $2: time zone, or -
    # Flight Frame becomes the home app, with Frameo out of the way. Frameo goes first: it switches SystemUI off whenever it runs.
    pm enable $app/.HomeAlias >/dev/null
    appops set $app SYSTEM_ALERT_WINDOW allow
    for p in net.frameo.frame com.DeviceTest com.cghs.stresstest com.android.gl2jni android.rockchip.update.service \
             com.android.exchange com.android.galaxy4 com.android.phasebeam com.android.noisefield; do
        [ -n "$(pm list packages -u $p)" ] || continue  # Not on this frame.
        pm disable $p >/dev/null 2>&1
        if off $p; then ok "off: $p"; else no "off: $p"; fi
    done
    for p in com.DeviceTest com.cghs.stresstest; do pm hide $p >/dev/null 2>&1; done  # These start even when they are disabled.
    pm enable com.android.systemui >/dev/null
    if off com.android.systemui; then no "Android's own brightness slider"; else ok "Android's own brightness slider"; fi
    settings put global adb_enabled 1
    settings put global auto_time 1
    settings put global wifi_sleep_policy 2
    settings put system screen_off_timeout 90000000
    [ "$(settings get system screen_brightness)" -ge 100 ] || settings put system screen_brightness 180
    if [ "$2" != - ] && [ "$(getprop persist.sys.timezone)" != "$2" ]; then service call alarm 3 s16 "$2" >/dev/null; fi
    ok "time zone: $(getprop persist.sys.timezone)"
    sleep 12  # Android takes about 10 seconds to write these changes down.
    sync
    ;;
access)
    # The maker left another computer's key on the list of those allowed to debug the frame. It must go before that works over Wi-Fi.
    keys=/data/misc/adb/adb_keys
    if grep -qF "$maker" $keys; then
        grep -vF "$maker" $keys > $dir/adb_keys
        # Never leave the list empty: this computer is on it. Copying over the file keeps its owner and permissions.
        [ -s $dir/adb_keys ] && cp $dir/adb_keys $keys
        sync
    fi
    if grep -qF "$maker" $keys; then no "the maker's computer has no access"; else ok "the maker's computer has no access"; fi
    [ "$(grep -c . $keys)" -le 1 ] || echo "NOTE    $(grep -c . $keys) computers are allowed to debug this frame: $(cut -d' ' -f2 $keys | tr '\n' ' ')"
    # As the device owner the app may install its own updates.
    if ! dumpsys device_policy | grep -q "$app/"; then dpm set-device-owner $app/.Admin >/dev/null 2>&1; fi
    if [ -f /data/system/device_owner.xml ] && grep -q $app /data/system/device_owner.xml; then ok "updates install by themselves"; else no "updates install by themselves"; fi
    ;;
save)  # Copies of the maker's pictures, for setup.ps1 to keep.
    cat /system/media/bootanimation.zip > $dir/old-animation.zip
    dd if=$logo of=$dir/old-resource.img bs=1048576 2>/dev/null
    chmod 644 $dir/old-*
    ;;
animation)  # $2: md5 of the new one
    to=/system/media/bootanimation.zip
    if [ "$(sum $to)" = "$2" ]; then ok "startup animation (already there)"; exit; fi
    [ "$(sum $dir/bootanimation.zip)" = "$2" ] || { no "startup animation: it did not arrive whole"; exit; }
    mount -o remount,rw /system || { no "startup animation: the system is not writable"; exit; }
    cp $dir/bootanimation.zip $to.new && [ "$(sum $to.new)" = "$2" ] && chmod 644 $to.new && chcon u:object_r:system_file:s0 $to.new && mv $to.new $to
    rm -f $to.new
    sync
    mount -o remount,ro /system
    if [ "$(sum $to)" = "$2" ]; then ok "startup animation"; else no "startup animation"; fi
    ;;
logo)  # $2: md5 of the new picture, $3: md5 of the maker's, both filled up to whole blocks
    # The picture shown before Android starts, a file of its own at a fixed place. Only a frame with exactly the known one is touched.
    at=224; blocks=2003
    now() { dd if=$logo bs=512 skip=$at count=$blocks 2>/dev/null | md5sum | cut -c1-32; }
    was=$(now)
    if [ "$was" = "$2" ]; then ok "first logo (already there)"; exit; fi
    [ "$was" = "$3" ] || { no "first logo: this frame has a different one, so it was left alone"; exit; }
    [ "$(sum $dir/logo.bin)" = "$2" ] || { no "first logo: it did not arrive whole"; exit; }
    dd if=$logo of=$dir/before.bin bs=512 skip=$at count=$blocks 2>/dev/null
    dd if=$dir/logo.bin of=$logo bs=512 seek=$at 2>/dev/null
    sync
    echo 3 > /proc/sys/vm/drop_caches
    if [ "$(now)" = "$2" ]; then ok "first logo"; else
        dd if=$dir/before.bin of=$logo bs=512 seek=$at 2>/dev/null
        sync
        echo 3 > /proc/sys/vm/drop_caches
        if [ "$(now)" = "$3" ]; then no "first logo: put the old one back"; else no "first logo: DAMAGED, do not restart"; fi
    fi
    ;;
check)
    for p in net.frameo.frame com.DeviceTest com.cghs.stresstest; do
        if [ -z "$(ps | grep -F $p)" ]; then ok "not running: $p"; else no "not running: $p"; fi
    done
    if dumpsys activity activities | grep mResumedActivity | grep -q $app; then ok "the map opened by itself"; else no "the map opened by itself"; fi
    if off com.android.systemui; then no "Android's own brightness slider"; else ok "Android's own brightness slider"; fi
    if [ "$(sum /system/media/bootanimation.zip)" = "$2" ]; then ok "startup animation"; else no "startup animation"; fi
    if grep -qF "$maker" /data/misc/adb/adb_keys; then no "the maker's computer has no access"; else ok "the maker's computer has no access"; fi
    if grep -q $app /data/system/device_owner.xml; then ok "updates install by themselves"; else no "updates install by themselves"; fi
    if ping -c 1 -W 5 1.1.1.1 >/dev/null 2>&1; then ok "internet"; else no "internet: on the frame, open Settings > Frame > Wi-Fi and system"; fi
    echo "        $(date)"
    ;;
clean) rm -rf $dir ;;
esac
