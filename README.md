# Joy-Con 2 Driver for Android

Use two Joy-Con 2 controllers as one gamepad or two separate gamepads on an AYN Thor. This unofficial Android 13 preview uses normal Bluetooth. No root or firmware changes are required.

**To reconnect, hold SYNC on each Joy-Con until the lights move.** You can do both at the same time. The driver listens in the background with setup closed. On Thor firmware 377, tapping a regular button such as A does not reliably reconnect a controller.

## Install

In [Obtainium](https://github.com/ImranR98/Obtainium), tap **Add App** and paste this URL. Choose **Add**, then **Install**.

```text
https://github.com/jeannen/joycon2-driver
```

You can also [download the APK directly](https://github.com/jeannen/joycon2-driver/releases/latest/download/joycon2-driver.apk).

## First setup

If another Joy-Con driver is running, stop its listener before you start this one.

1. Turn on Bluetooth. Open Joy-Con 2 Driver, go to **Settings → Driver** and turn it on. Allow Nearby devices.
2. Keep setup open. Hold the small round **SYNC** button between SL and SR on each Joy-Con until its lights move. Release and keep both sticks centered until the driver sees both.
3. On the Thor, open **Thor settings → Whitelist application → ⋮ → Add whitelist**. Select **Joy-Con 2 Driver** and tap **Save**.
4. Open your game. Select a controller in the game if needed.

You can close setup and use **Clear all** in Recents. The driver keeps running. If you use **Force stop** in Android settings, reopen Joy-Con 2 Driver and turn it on in **Settings**.

The driver remembers one left and one right controller. To replace them, clear the driver's storage and repeat setup. This also clears your layout.

When Bluetooth is off, the driver waits for you to turn it on. To stop listening, select **Settings → Driver → Turn off**. After a restart or update, the driver resumes if it’s on, Nearby devices is allowed and you’ve saved at least one controller.

## Test buttons and sticks

The picture highlights the buttons you press. The button name can differ from the label on your Joy-Con when you hold it sideways.

You can test HOME, Capture and button combinations without leaving the tester, taking a screenshot or changing players. Hold **B** for three seconds or tap **Back** to exit. Your shortcuts work again when you leave.

## One or two players

With both halves connected and out of the grip, hold **C** for three seconds and release it. Choose a layout within ten seconds.

| What you want | What to press | Player lights |
| --- | --- | --- |
| One gamepad | L on the left and R on the right together | Both show 1 |
| Two gamepads | SL and SR together on one Joy-Con, then on the other | First gets 1, second gets 2 |
| Keep the current layout | Tap C again or let the timer expire | Unchanged |

Attach both connected halves to the charging grip to join them. If you select **Settings → C button → Use in games**, hold **− and +** together instead of C to choose one or two players.

HOME opens the Android home screen. Capture goes back. When playing as one gamepad, hold Capture and tap + for a screenshot. GL and GR send Button 1 and Button 2 on a separate input device. Some games may ignore them.

Select the layout before you open your game. Some emulators require you to assign **Joy-Con 2 Pair** or **Joy-Con 2 P1** and **Joy-Con 2 P2** in controller settings. This version does not provide motion controls or rumble.

## Build

Use a JDK with Java 11 compilation support and an Android SDK with platform 33 and build tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME` for your installation.

```sh
bash check.sh
bash build.sh
```

The first command runs offline tests. The second also runs them and creates `build/joycon2-driver-debug.apk`. Debug builds use a separate package and a new temporary signing key each time. Installing a new debug build requires removing the previous debug package and loses its settings.

See [developer notes](docs/README.md) for compatibility and distribution.
