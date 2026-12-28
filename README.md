# Joy-Con 2 Driver for Android

Use two Joy-Con 2 controllers as one gamepad or give one to a second player. The driver runs in the background on the AYN Thor.

- **Quick start** — Hold SYNC on each Joy-Con. Buttons and sticks work without administrator access.
- **Button reconnect** — On compatible Thor 377 devices, [set up both Joy-Cons once](#thor-setup). After that, tap a button on each to reconnect, even after a restart.
- **Motion, vibration and mouse** — Aim by tilting a Joy-Con, adjust rumble strength or slide a Joy-Con on a table to move the pointer.

This is an unofficial Android 13 preview. Support varies by game and emulator.

## Install

In [Obtainium](https://github.com/ImranR98/Obtainium), tap **Add App** and paste this URL. Choose **Add**, then **Install**.

```text
https://github.com/jeannen/joycon2-driver
```

You can also [download the APK directly](https://github.com/jeannen/joycon2-driver/releases/latest/download/joycon2-driver.apk).

## First setup

If another Joy-Con driver is running, stop its listener before you start this one.

1. Turn on Bluetooth. Open Joy-Con 2 Driver, select **Connect Joy-Cons** and allow **Nearby devices**. If you already finished setup, use **Settings → Enable Joy-Cons**.
2. Hold the small round **SYNC** button between SL and SR on each Joy-Con until the lights move. Release and keep both sticks centered until the driver sees both.
3. Select **Keep Joy-Cons connected → Open Thor settings**. In **Thor settings → Whitelist application → ⋮ → Add whitelist**, select **Joy-Con 2 Driver** and tap **Save**. Go back to the driver. You can find these steps again in **Help**.
4. Select **Done** to start playing, or select [**Reconnect and motion controls**](#thor-setup) for button reconnect and motion.

You can close setup and use **Clear all** in Recents. The driver keeps running. If you use **Force stop** in Android settings, reopen Joy-Con 2 Driver and turn it on in **Settings**.

The driver remembers one left and one right controller. To replace them, [remove the startup task](#remove-setup) if enabled, clear the driver's storage and repeat setup. This also clears your layout.

When Bluetooth is off, the driver waits for you to turn it on. To stop listening, select **Settings → Enable Joy-Cons → Disconnect**. After a restart or update, the driver resumes if it’s on, Nearby devices is allowed and you’ve saved at least one controller.

## Thor setup

**Optional, for AYN Thor build `Thor_V1.0.0.377_20260206_165408_user` only.** This adds an administrator task at startup. An error could interrupt Bluetooth or prevent startup. Skip this if another app manages startup. Leave the Thor’s security settings alone.

1. Connect both Joy-Cons with SYNC. Open **Settings → Reconnect and motion controls → Set up reconnect and motion**. Choose **Save setup file**.
2. Select **Open Thor settings → Run script as Root → Select a script**. In **Downloads**, choose the file shown in the driver, usually **InstallJoyCon.sh**. Tap **Run** and restart your Thor.
3. Open Joy-Con 2 Driver and connect both with SYNC if needed. Choose **Pair both** once. This can replace a saved Switch pairing. **Skip** keeps your pairings and lets you use SYNC. You can choose **Pair both Joy-Cons** later in **Reconnect and motion controls**.
4. Check **Settings → Reconnect and motion controls**. Turn on [motion controls](#motion-controls) if you want them. Delete the downloaded script. If **Reconnect with a button** is missing after the restart, hold SYNC to play and check the instructions on that screen.

**Next time**, leave Bluetooth on and press a button on each Joy-Con. If one stays disconnected, hold SYNC. You can turn off automatic reconnect and keep motion on, or the other way around.

**What changes on the Thor?** At startup the Bluetooth service loads a local component. Bluetooth briefly disconnects if it was on and stays off if it was off. The component handles Bluetooth traffic locally. When a saved Joy-Con wakes, a matching connection started within three seconds can use the Thor’s permanent address. A nearby observer could see it. Turning off automatic reconnect stops the driver from connecting on button presses. To remove the component, [remove setup](#remove-setup).

App updates keep the installed startup task. If a firmware update changes the build, the task stops loading the helpers. Use SYNC until your firmware is supported.

## Check the batteries

Open the driver to see a battery for each Joy-Con. Four bars mean the battery is nearly full. A red bar means it’s time to charge. A dash means there’s no reading for that side.

When you clip both Joy-Cons into the charging grip, the picture shows the grip. A turquoise battery with a lightning bolt means that Joy-Con reports charging. Check each battery separately. You can use the grip with the USB cable unplugged.

The bars estimate remaining charge from [measured Joy-Con 2 battery voltage](https://github.com/JoeGeC/joycon2android/blob/main/docs/protocol.md#battery). The reading can be high just after charging. The [charging indicator](https://github.com/ndeadly/switch2_controller_research/blob/master/hid_reports.md#input-report-0x05) is experimental and may miss some charging states.

## Test buttons and sticks

The picture highlights the buttons you press. The button name can differ from the label on your Joy-Con when you hold it sideways.

You can test HOME, Capture and button combinations without leaving the tester, taking a screenshot or changing players. Hold **B** for three seconds or tap **Back** to exit. Your shortcuts work again when you leave.

## Test the gyro

Select **Test gyro**. Turn one Joy-Con while you hold the other still. Only the bars for the one you turn should move. Hold it still again and the bars should return to the center.

The numbers show how fast you turn each Joy-Con in degrees per second. **Waiting for data** means the driver hasn’t received a recent reading. A steady zero means the sensor is reporting that the Joy-Con is still. This test checks each Joy-Con directly, even if a game doesn’t support motion.

## One or two players

Both Joy-Cons start together as **Player 1**. If only one disconnects during two-player play, the other keeps its player number. Once both disconnect, they start together the next time you connect them.

With the driver’s Accessibility service on, returning Home from Peanuts, Banana or Eden also brings both Joy-Cons back to Player 1. Leaving a race inside the game keeps your current players.

With both Joy-Cons connected and out of the grip, **hold C for three seconds** to switch between one and two players. Both Joy-Cons buzz once when the mode changes if **Game vibration** is on. Release C when the lights change. Hold it again to switch back.

| Mode | Left Joy-Con | Right Joy-Con |
| --- | --- | --- |
| One controller | Light 1 | Light 1 |
| Two controllers by default | Light 2 | Light 1 |

Select **Settings → One Joy-Con per player → Default Player 1** to swap players. The driver remembers your choice. Some games let you choose the order when you join.

Attach both Joy-Cons to the charging grip to use them as one controller. If you set **Settings → C button → Use in games**, hold **− and +** together for three seconds instead of C.

When you hold a Joy-Con sideways, use **SL** and **SR**. By default, the driver ignores L, ZL, R and ZR to prevent accidental presses. If a game needs those buttons, turn on **Settings → One Joy-Con per player → Allow L, ZL, R and ZR**. This setting leaves paired controls and mouse clicks unchanged.

HOME opens the Android home screen. Capture goes back. When playing as one gamepad, hold Capture and tap + for a screenshot. GL and GR send Button 1 and Button 2 on a separate input device. Some games may ignore them.

Select the layout before you open your game. Some emulators require you to assign **Joy-Con 2 Pair** or **Joy-Con 2 P1** and **Joy-Con 2 P2** in controller settings.

## Motion and vibration

Use the Joy-Cons as one controller. Apps that support a separate motion source can read **Joy-Con 2 Motion** for the right Joy-Con’s gyroscope and accelerometer. The app decides when to use motion. Moving the controller never pushes the right stick.

Select **Test gyro** to check each sensor. Motion reporting stops when you leave the test and no app requests it.

Under **Settings → Vibration → Vibration style**, choose **Enhanced** (default) to boost soft effects and fade out short pulses over 96 milliseconds. Choose **Original** to use the strength Android sends. Both styles have the same maximum. When you play with both Joy-Cons as one controller, both receive the same effect.

For vibration on both sideways Joy-Cons in Eden on Thor firmware 377, use the current [motion setup](#motion-controls) and [select both controllers in Eden](#switch-back-to-the-thor-in-eden). Without that setup, the Thor can disable vibration on Player 1.

When Android sends only “on” or “off”, the driver uses **50%** for “on”. Change this under **Settings → Vibration → Default strength**. Select a level to feel a short pulse. **Game vibration** turns all game effects on or off.

If you set up motion before 0.1.10, your existing helper still works for one pair with on/off rumble. For separate motion and variable vibration, [remove the old motion setup](#remove-setup), restart, then [set up motion controls again](#motion-controls). Updating the APK alone leaves the old helper in place.

If the emulator vibrates the console instead, select the controller as its vibration output.

### Motion in Peanuts and Banana Native

On Thor firmware 377, a pair uses the right Joy-Con for aiming. In two-player mode each Joy-Con has its own motion sensors and vibration. Android sees a PlayStation-style controller for each player. Peanuts can show a PlayStation icon. Games that require an individual Nintendo Joy-Con may still refuse the controller.

#### Motion controls

In **Settings → Reconnect and motion controls**, select **Open Accessibility** if prompted. Enable **Joy-Con 2 Driver · Peanuts and Eden**. This lets the driver detect games and enables [controller switching in Eden](#switch-back-to-the-thor-in-eden). Return to **Reconnect and motion controls** and turn on **Motion controls**.

If you only want motion, choose **Set up motion only** during [Thor setup](#thor-setup). To add button reconnect later, remove that setup, restart, then set up both features.

#### Remove setup

Before uninstalling or clearing app storage, open **Settings → Reconnect and motion controls**. Choose **Remove setup** or **Restore previous setup**. Save the removal file. Open **Thor settings → Run script as Root**, run the new **RemoveJoyCon.sh** from Downloads and restart. Delete the file afterward.

Restoring brings back the previous startup task, which may still provide motion. Uninstalling the app by itself leaves the startup files and saved Bluetooth addresses on the device.

#### Start the game

1. At Home, reconnect both Joy-Cons with a button or SYNC. Check the lights before launching the game. If you need to change modes, hold **C** for three seconds.
2. When the lights show the players, open the game. On the Players screen, press **L + R** for a pair or **SL + SR** on each single controller. Check the player order before you continue.
3. If Peanuts misses a gyro after changing controllers during a game, save and close the game. Reopen it with the controllers already connected.

If the driver says **Motion unavailable**, buttons and sticks still work. Check that **Motion controls** says **On**. If you connected during play, save and restart the game with the Joy-Cons connected. Peanuts 0.2.3 can miss the gyro when a controller connects late. The [optional Peanuts patch](patches/peanuts/) is for emulator developers.

### Switch back to the Thor in Eden

On firmware 377, open **Settings → Player 1 in Eden → Open Accessibility** in the driver. Enable **Joy-Con 2 Driver · Peanuts and Eden**.

Connect both Joy-Cons and switch to two players. In Eden, select **Joy-Con 2 P1** for Player 1 and **Joy-Con 2 P2** for Player 2. With the current motion setup, the names include **Wireless Controller**. Select them again if you previously used the shorter names. This changes the controllers for all games that use Eden's global settings.

Hold **C** for three seconds to combine the controllers. Eden may still list Player 2. That controller stays idle so Eden can finish processing earlier inputs. When both Joy-Cons disconnect, the driver can send the Thor's controls to Player 1.

Accessibility lets the driver read on-screen controls and use Quick Settings. After a restart it may cycle Controller style back to Standard. Other apps could then read or simulate gamepad input until the next restart. Turn the Accessibility service off to disable both this feature and Peanuts motion.

## Mouse

Open **Test buttons and sticks**. Take a Joy-Con out of the grip and slide it on a table with **SL** and **SR** facing down. A cursor appears inside the test area. Click and scroll to see the controls light up. Lift the Joy-Con to return to the button test. If the cursor doesn’t appear, check **Settings → Mouse → Use as a mouse**.

Rest either Joy-Con on a table with SL and SR facing down. Slide it to move the Android pointer. L or R clicks, ZL or ZR right-clicks, and the stick scrolls. Press the stick for a middle click. Lift the controller to use the same buttons in a game again. Android uses one pointer at a time. You can turn off automatic mouse control in **Settings → Mouse**.

## Build

Use a JDK with Java 11 compilation support and an Android SDK with platform 33 and build tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME` for your installation. For APK builds on macOS or Linux, install Android NDK r28c (28.2.13676358) with SDK Manager or set `ANDROID_NDK_HOME` to your NDK directory. Install `zip` and `shasum`. See the [third-party notices](assets/NOTICE.txt).

The APK also builds the [Thor Bluetooth component](patches/qualcomm/hci/). Set `THOR_HIDL_DIR` and `THOR_VNDK_INCLUDE` as described there. The build checks the compiled component against the tested binary hash.

```sh
bash check.sh
bash build.sh
python3 tests/setup.py build/joycon2-driver-debug.apk
```

The last command tests the installer and removal in a temporary directory without administrator access. The first command runs offline tests. The second also runs them and creates `build/joycon2-driver-debug.apk`. Debug builds use a separate package and a new temporary signing key each time. Installing a new debug build requires removing the previous debug package and loses its settings.

See [developer notes](docs/README.md) for compatibility and distribution.
