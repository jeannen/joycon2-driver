# Developer notes

One Android package contains the setup screen, Bluetooth listener and gamepad driver. The [release checklist](technical/release.md) tracks what needs hardware testing.

On Thor build 377, [Thor setup](player-guide.md#thor-setup) installs a [Bluetooth component](../patches/qualcomm/hci/) alongside the motion helper. The separate [Qualcomm source patch](../patches/qualcomm/) is a firmware proposal only. The APK does not apply it.

The driver queues simultaneous button wakes. Once the first link connects, the other can start while the driver discovers services. After status 62, the driver allows one early retry on a new advertisement from the same controller. It ignores queued advertisements from before the failure. SYNC is independent of this retry limit. The driver reports success only when it receives input.

- [Bridge.java:51–62](../android/Bridge.java#L51) saves `putBoolean("listen",false)` on Stop. [Listening.java:5](../core/Listening.java#L5) checks `permitted && (fromSetup || (enabled && saved))` before startup.
- [Session.java:410](../android/Session.java#L410) saves `putString("device"+index,reader.link.device.getAddress())` locally when input is ready.
- [ReconnectSetup.java:90](../android/ReconnectSetup.java#L90) calls `links[index].remember(session,host)` after confirmation. [JoyRadio.java:174](../android/JoyRadio.java#L174) saves `putString("host"+index,address)` after the controller acknowledges the exchange. [Session.java:468](../android/Session.java#L468) checks `Protocol.targets(data,host)` on later button wakes if the host is known.
- [Wake.java:31–32](../core/Wake.java#L31) checks `saved.equals(peer)` for a saved side and `setupVisible && sync` for an empty side. An address match filters nearby controllers. It cannot authenticate the sender.
- [Pad.java:95](../android/Pad.java#L95) uses `new ProcessBuilder("/system/bin/uinput","-")`. The Thor can register virtual gamepads this way. Access on other Android devices is unverified.

## Peanuts motion

**Connect before launch.** [MotionStartup.java](../core/MotionStartup.java#L9-L26) returns `0` for the paired gamepad while the combined controller starts. This prevents a second, temporary controller from taking a player slot. [CombinedPad.java](../android/CombinedPad.java#L20-L30) checks both `TYPE_ACCELEROMETER` and `TYPE_GYROSCOPE` on the same gamepad. The player lights settle when the driver connects to that gamepad. After eight seconds without a connection, the driver falls back to ordinary input for the rest of that motion request.

**Connect during play.** Android may announce the same controller twice, first with buttons and then with sensors. Peanuts 0.2.3 [records a failed sensor lookup](https://github.com/igawa6/peanuts-native/blob/v0.2.3-2/app/src/main/java/dev/peanuts/app/PadMotion.java#L54-L65) as `pads.put(deviceId, null)`. The [optional emulator patch](../patches/peanuts/) retries on a device change. It is separate from the driver.

[Session.java](../android/Session.java#L279) checks `window == MotionWindow.GAME && pad.motion` before forwarding samples. The controller profile and library licenses are in [assets](../assets/NOTICE.txt). See the [hardware test results](technical/release.md) for the offline restart test.

### Motion controls on firmware 377

[OfflineSetup](../android/OfflineSetup.java) exports a single line because the Thor runs each line independently. It checks the current APK hash before reading the [installer](../assets/offline-install.sh). The installer saves a recognized previous task before replacing it. It refuses unrelated tasks. The task uses a fixed, read-only copy and verifies its hash at each boot. App updates cannot substitute their own startup code. The [remover](../assets/offline-remove.sh) checks the file identity before deleting the task.

[OfflineMotion](../android/OfflineMotion.java) drops administrator access, checks the original app data directory and accepts connections from the driver user only. The driver checks the helper's user and group. A connection must request a controller before the helper starts one. The driver sends 21-byte input reports to the local helper. Keep version 1 compatible across updates. A new helper requires removal and setup again.

## Build

Use a JDK with Java 11 compilation support and an Android SDK with platform 33 and build tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME` for your installation. For APK builds on macOS or Linux, install Android NDK r28c (28.2.13676358) with SDK Manager or set `ANDROID_NDK_HOME` to your NDK directory. Install `zip` and `shasum`. See the [third-party notices](../assets/NOTICE.txt).

The APK also builds the [Thor Bluetooth component](../patches/qualcomm/hci/). Set `THOR_HIDL_DIR` and `THOR_VNDK_INCLUDE` as described there. The build checks the compiled component against the tested binary hash.

```sh
bash check.sh
bash build.sh
python3 tests/setup.py build/joycon2-driver-debug.apk
```

The last command tests the installer and removal in a temporary directory without administrator access. The first command runs offline tests. The second also runs them and creates `build/joycon2-driver-debug.apk`. Debug builds use a separate package and a new temporary signing key each time. Installing a new debug build requires removing the previous debug package and loses its settings.

## References

- [Android background Bluetooth](https://developer.android.com/develop/connectivity/bluetooth/ble/background) and [foreground service startup](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
- [Android uinput commands](https://github.com/aosp-mirror/platform_frameworks_base/blob/android13-release/cmds/uinput/README.md)
- [Joy-Con 2 protocol notes](https://github.com/JoeGeC/joycon2android/blob/main/docs/protocol.md) and [input reports](https://github.com/ndeadly/switch2_controller_research/blob/master/hid_reports.md)
