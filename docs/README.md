# Developer notes

One Android package contains the setup screen, Bluetooth listener and gamepad driver. The [release checklist](technical/release.md) tracks what needs hardware testing.

Only the debug build has **Test reconnect**. It lets you test a button wake or change the saved console. Changing the console can overwrite a previous pairing. You can connect with SYNC without changing the saved console.

- [Bridge.java:51–62](../android/Bridge.java#L51) saves `putBoolean("listen",false)` on Stop. [Listening.java:5](../core/Listening.java#L5) checks `permitted && (fromSetup || (enabled && saved))` before startup.
- [Session.java:307](../android/Session.java#L307) saves `putString("device"+index,reader.link.device.getAddress())` locally when input is ready.
- [ReconnectSetup.java:97](../android/ReconnectSetup.java#L97) calls `link.remember(session,value)` after confirmation. [JoyRadio.java:170](../android/JoyRadio.java#L170) saves `putString("host"+index,address)` after the controller acknowledges the exchange. [Session.java:362](../android/Session.java#L362) checks `Protocol.targets(data,host)` on later button wakes if the host is known.
- [Wake.java:6–7](../core/Wake.java#L6) checks `saved.equals(peer)` for a saved side and `setupVisible && sync` for an empty side. An address match filters nearby controllers. It cannot authenticate the sender.
- [Pad.java:94](../android/Pad.java#L94) uses `new ProcessBuilder("/system/bin/uinput","-")`. The Thor can register virtual gamepads this way. Access on other Android devices is unverified.

## Peanuts motion

Peanuts [checks a gamepad for sensors once](https://github.com/igawa6/peanuts-native/blob/v0.2.3-2/app/src/main/java/dev/peanuts/app/PadMotion.java#L54-L65). If the controller appears first, it stores `pads.put(deviceId, null)`. [MotionWindow.java](../core/MotionWindow.java#L7-L13) returns `READY` on the launcher so Android can register both sticks and the sensor before a game starts. [Session.java](../android/Session.java#L254) checks `window==MotionWindow.GAME && combined.motion` before forwarding samples. The controller profile and library licenses are in [assets](../assets/NOTICE.txt).

## References

- [Android background Bluetooth](https://developer.android.com/develop/connectivity/bluetooth/ble/background) and [foreground service startup](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
- [Android uinput commands](https://github.com/aosp-mirror/platform_frameworks_base/blob/android13-release/cmds/uinput/README.md)
- [Joy-Con 2 protocol notes](https://github.com/JoeGeC/joycon2android/blob/main/docs/protocol.md) and [input reports](https://github.com/ndeadly/switch2_controller_research/blob/master/hid_reports.md)
