# Joy-Con 2 Driver for Android

Use two Joy-Con 2 controllers as one gamepad or two separate gamepads on an AYN Thor. This unofficial Android 13 preview uses normal Bluetooth. Buttons and sticks work without root. The optional offline gyro setup uses the Thor’s administrator mode.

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

Select the layout before you open your game. Some emulators require you to assign **Joy-Con 2 Pair** or **Joy-Con 2 P1** and **Joy-Con 2 P2** in controller settings.

## Motion and vibration

Use the Joy-Cons as one controller. Apps that support a separate motion source can read **Joy-Con 2 Motion** for the right Joy-Con’s gyroscope and accelerometer. The app decides when to use motion. Moving the controller never pushes the right stick.

Check the gyro under **Test buttons and sticks**. Motion reporting stops when you leave the test and no app requests it.

**Test vibration** sends a short pulse to each connected Joy-Con. Game vibration also requires Android to show the gamepad as a device with vibration support. On the Thor, use both halves as one controller. In two-player mode, the Thor can remove vibration support from Player 1.

### Aim with the Joy-Cons in Peanuts

On Thor firmware 377, use the right Joy-Con to aim in Zelda. Peanuts Native 0.2.3 shows a PlayStation icon because the driver uses that controller format for motion and sticks.

Enable **Joy-Con 2 Driver · Peanuts and Eden** in Android **Accessibility**. This lets the driver detect Home and Peanuts. It also enables the Eden behavior below. Choose one setup.

#### Offline motion

This option works without Wi-Fi or Shizuku. It uses the Thor’s **Run script as Root** feature. Administrator commands can affect the whole device. A bad startup script can prevent the Thor from starting. Only run the file you just saved from a build you trust. If you already use a startup script, use Shizuku instead.

1. In Joy-Con 2 Driver, open **Settings → Motion and vibration → Offline motion → Save setup file**.
2. In **Thor settings → Run script as Root**, select **InstallJoyMotion.sh** from Downloads. Tap **Run**, then restart the Thor.
3. Check that **Offline motion** says **Ready**. The Thor can say “Run script completed” even when setup fails. Delete the downloaded script after setup.

The Thor starts a verified copy of the motion helper at boot. It gives up administrator access before it handles controller input. The helper keeps permission to create virtual controllers. Ordinary app updates leave this copy in place.

**Before uninstalling or clearing storage**, use **Offline motion → Save removal file**. Run **RemoveJoyMotion.sh** the same way and restart. This removes the startup task and its saved copy. Uninstalling the app alone leaves those files behind. To update the helper itself, remove it first, then repeat setup.

#### Shizuku

Install [Shizuku](https://github.com/RikkaApps/Shizuku/releases) and follow its [wireless debugging guide](https://shizuku.rikka.app/guide/setup/). In the driver, turn on **Settings → Motion and vibration → Motion in Peanuts**. Grant access only if you trust the driver. This lets it run Android debugging tools, including tools that simulate input. To revoke access, use **Authorized applications** in Shizuku.

[Shizuku 13.6](https://github.com/RikkaApps/Shizuku/releases/tag/v13.6.0) can start on trusted Wi-Fi after a restart. If it does not, open Shizuku and tap **Start** under wireless debugging.

#### Start the game

1. At Home, hold **SYNC** on each Joy-Con. Use the two halves as one controller. Wait for both lights to settle on Player 1, then open the game.
2. On the Players screen, press **L + R** together. Check that Player 1 says **Joy-Con 2**. Move the right Joy-Con when the game lets you aim.

If the driver says **Motion unavailable**, buttons and sticks still work. Check that offline motion says **Ready** or that Shizuku is running. If you connected during play, save and restart the game with the Joy-Cons connected. Peanuts 0.2.3 can miss the gyro when a controller connects late. The [optional Peanuts patch](patches/peanuts/) is for emulator developers.

### Switch back to the Thor in Eden

On firmware 377, set Player 1 in Eden to **Joy-Con 2 P1**. In the driver, open **Settings → Player 1 in Eden → Open Accessibility** and enable **Joy-Con 2 Driver · Peanuts and Eden**. With both Joy-Cons disconnected, the driver can route the Thor controls to Player 1.

Accessibility lets the driver read on-screen controls and use Quick Settings. After a restart it may cycle Controller style back to Standard. Other apps could then read or simulate gamepad input until the next restart. Turn the Accessibility service off to disable both this feature and Peanuts motion.

## Mouse

Rest either Joy-Con on a table with SL and SR facing down. Slide it to move the Android pointer. L or R clicks, ZL or ZR right-clicks, and the stick scrolls. Press the stick for a middle click. Lift the controller to use the same buttons in a game again. Android uses one pointer at a time. You can turn off automatic mouse control in **Settings → Mouse**.

## Build

Use a JDK with Java 11 compilation support and an Android SDK with platform 33 and build tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME` for your installation. Install `curl`, `zip`, `unzip` and `shasum`. The first build downloads the Shizuku libraries from Maven Central and checks their SHA-256 hashes against [shizuku.sha256](shizuku.sha256). See the [third-party notices](assets/NOTICE.txt).

```sh
bash check.sh
bash build.sh
```

The first command runs offline tests. The second also runs them and creates `build/joycon2-driver-debug.apk`. Debug builds use a separate package and a new temporary signing key each time. Installing a new debug build requires removing the previous debug package and loses its settings.

See [developer notes](docs/README.md) for compatibility and distribution.
