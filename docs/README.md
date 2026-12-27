# Developer notes

One Android package contains the setup screen, Bluetooth listener and gamepad driver. The [release checklist](technical/release.md) tracks what needs hardware testing.

Only the debug build has **Test reconnect**. It lets you test a button wake or change the saved console. Changing the console can overwrite a previous pairing. You can connect with SYNC without changing the saved console.

- [Bridge.java:51–62](../android/Bridge.java#L51) saves `putBoolean("listen",false)` on Stop. [Listening.java:5](../core/Listening.java#L5) checks `permitted && (fromSetup || (enabled && saved))` before startup.
- [Session.java:192](../android/Session.java#L192) saves `putString("device"+index,reader.link.device.getAddress())` locally when input is ready.
- [ReconnectSetup.java:97](../android/ReconnectSetup.java#L97) calls `link.remember(session,value)` after confirmation. [JoyRadio.java:156](../android/JoyRadio.java#L156) saves `putString("host"+index,address)` after the controller acknowledges the exchange. [Session.java:246](../android/Session.java#L246) checks `Protocol.targets(data,host)` on later button wakes if the host is known.
- [Wake.java:6–7](../core/Wake.java#L6) checks `saved.equals(peer)` for a saved side and `setupVisible && sync` for an empty side. An address match filters nearby controllers. It cannot authenticate the sender.
- [Pad.java:36](../android/Pad.java#L36) uses `new ProcessBuilder("/system/bin/uinput","-")`. The Thor prototype could register virtual gamepads this way. Access on other Android devices is unverified.

## References

- [Android background Bluetooth](https://developer.android.com/develop/connectivity/bluetooth/ble/background) and [foreground service startup](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
- [Android uinput commands](https://github.com/aosp-mirror/platform_frameworks_base/blob/android13-release/cmds/uinput/README.md)
- [Joy-Con 2 protocol notes](https://github.com/JoeGeC/joycon2android/blob/main/docs/protocol.md) and [input reports](https://github.com/ndeadly/switch2_controller_research/blob/master/hid_reports.md)
