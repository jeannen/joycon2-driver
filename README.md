# Joy-Con 2 Driver for Android

Unofficial preview for the AYN Thor. The goal is to set up your Joy-Cons once and play in Android games without opening a controller screen again.

**No public release yet.** On the Thor, pressing a button after a restart worked with a temporary system change. The standard Android connection still needs SYNC. We are holding the Obtainium release until the same download can reconnect on its own. See the [hardware results and release checks](docs/technical/release.md).

## Setup for testers

1. Turn on Android Bluetooth. Open Joy-Con 2 Driver, tap **Start** and allow Nearby devices.
2. Keep setup open. Hold the small round **SYNC** button on the inside edge of one Joy-Con until the lights move. Repeat for the other. Keep the sticks centered until the driver sees both.
3. Close setup. Select a controller in your game if needed. The driver remembers one left and one right controller. To replace them, clear the driver's storage and repeat setup. This also clears your layout.

Bluetooth off pauses listening. **Stop** disables automatic listening until you tap **Start**. The driver requests background startup after restart or update if listening is enabled and at least one controller is saved.

## Check button reconnect

Choose **Reconnect → Left** or **Reconnect → Right**. Tap **Test** to disconnect that side. When the lights go out, tap **↑** on the left or **A** on the right. Open **Reconnect** again to see the result. If the connection fails, hold **SYNC** to resume play.

**Change console** replaces the console saved on that Joy-Con. Only use this option if you want the Joy-Con to remember this Thor. Connect with **SYNC** first, select the side, then verify the Thor’s Bluetooth address in Settings before you tap **Replace pairing**. Saving the address alone does not fix reconnect on firmware 377.

## Controls

Hold **C** for three seconds and release it. Choose a layout within ten seconds.

| What you want | What to press | Player lights |
| --- | --- | --- |
| One gamepad | L on the left and R on the right together | Both show 1 |
| Two gamepads | SL and SR together on one Joy-Con, then on the other | First gets 1, second gets 2 |
| Keep the current layout | Tap C again or let the timer expire | Unchanged |

Attach both connected halves to the charging grip to join them. With **Give C to games** enabled, hold **− and +** together instead of C to select a layout.

HOME opens the Android home screen. Capture goes back. When playing as one gamepad, hold Capture and tap + for a screenshot. GL and GR send Button 1 and Button 2 on a separate input device. Some games may ignore them.

## Build

Use a JDK with Java 11 compilation support and an Android SDK with platform 33 and build tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME` for your installation.

```sh
bash check.sh
bash build.sh
```

The first command runs offline tests. The second also runs them and creates `build/joycon2-driver-debug.apk`. Debug builds use a separate package and a new temporary signing key each time. Installing a new debug build requires removing the previous debug package and loses its settings.

See [developer notes](docs/README.md) for compatibility and distribution.
