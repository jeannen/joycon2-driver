# Joy-Con 2 Driver for Android

Use two Joy-Con 2 controllers as one gamepad or two separate gamepads on an AYN Thor. This unofficial Android 13 preview uses normal Bluetooth. Buttons and sticks work without root. The optional motion setup for Peanuts and Banana Native uses the Thor’s administrator mode.

**To reconnect, hold SYNC on each Joy-Con until the lights move.** You can do both at the same time. The driver listens in the background with setup closed. On Thor firmware 377, tapping a regular button such as A does not reliably reconnect a controller.

## Install

In [Obtainium](https://github.com/ImranR98/Obtainium), tap **Add App** and paste this URL. Choose **Add**, then **Install**.

```text
https://github.com/jeannen/joycon2-driver
```

You can also [download the APK directly](https://github.com/jeannen/joycon2-driver/releases/latest/download/joycon2-driver.apk).

## First setup

If another Joy-Con driver is running, stop its listener before you start this one.

1. Turn on Bluetooth. Open Joy-Con 2 Driver, select **Connect Joy-Cons** and allow **Nearby devices**. If you already finished setup, use **Settings → Driver**.
2. Hold the small round **SYNC** button between SL and SR on each Joy-Con until the lights move. Release and keep both sticks centered until the driver sees both.
3. Select **Keep the driver running**. In **Thor settings → Whitelist application → ⋮ → Add whitelist**, select **Joy-Con 2 Driver** and tap **Save**. Go back to the driver.
4. For motion in Peanuts or Banana Native, select [**Motion controls**](#motion-controls). Otherwise select **Done** and open your game.

You can close setup and use **Clear all** in Recents. The driver keeps running. If you use **Force stop** in Android settings, reopen Joy-Con 2 Driver and turn it on in **Settings**.

The driver remembers one left and one right controller. To replace them, [remove motion setup](#remove-motion-setup) if enabled, clear the driver's storage and repeat setup. This also clears your layout.

When Bluetooth is off, the driver waits for you to turn it on. To stop listening, select **Settings → Driver → Turn off**. After a restart or update, the driver resumes if it’s on, Nearby devices is allowed and you’ve saved at least one controller.

### Can I reconnect with A?

On Thor firmware 377, keep using **SYNC**. If your firmware supports button reconnect, open **Settings → Button reconnect** and select a connected Joy-Con. Choose **Test**. When the lights go out, tap **A** on the right Joy-Con or **↑** on the left. Repeat for the other side.

If you see **Button worked**, you can reconnect that Joy-Con with a button while setup is closed. If you see **No input received**, hold **SYNC**. You can turn off **Try saved Joy-Cons** without losing your pairings.

## Test buttons and sticks

The picture highlights the buttons you press. The button name can differ from the label on your Joy-Con when you hold it sideways.

You can test HOME, Capture and button combinations without leaving the tester, taking a screenshot or changing players. Hold **B** for three seconds or tap **Back** to exit. Your shortcuts work again when you leave.

## One or two players

With both Joy-Cons connected and out of the grip, **hold C for three seconds** to switch between one and two players. Both Joy-Cons buzz once when the mode changes if **Game vibration** is on. Release C when the lights change. Hold it again to switch back.

| Mode | Left Joy-Con | Right Joy-Con |
| --- | --- | --- |
| One controller | Light 1 | Light 1 |
| Two controllers by default | Light 2 | Light 1 |

Select **Settings → Player 1 when sideways** to swap players. The driver remembers your choice.

Attach both Joy-Cons to the charging grip to use them as one controller. If you set **Settings → C button → Use in games**, hold **− and +** together for three seconds instead of C.

When you hold a Joy-Con sideways, use **SL** and **SR**. By default, the driver ignores L, ZL, R and ZR in games. If a game needs those buttons, turn on **Settings → L, ZL, R and ZR when sideways**. This setting leaves paired controls and mouse clicks unchanged.

HOME opens the Android home screen. Capture goes back. When playing as one gamepad, hold Capture and tap + for a screenshot. GL and GR send Button 1 and Button 2 on a separate input device. Some games may ignore them.

Select the layout before you open your game. Some emulators require you to assign **Joy-Con 2 Pair** or **Joy-Con 2 P1** and **Joy-Con 2 P2** in controller settings.

## Motion and vibration

Use the Joy-Cons as one controller. Apps that support a separate motion source can read **Joy-Con 2 Motion** for the right Joy-Con’s gyroscope and accelerometer. The app decides when to use motion. Moving the controller never pushes the right stick.

Check the gyro under **Test buttons and sticks**. Motion reporting stops when you leave the test and no app requests it.

Under **Settings → Motion and vibration → Vibration style**, choose **Enhanced** (default) to boost soft effects and fade out short pulses over 96 milliseconds. Choose **Original** to use the strength Android sends. Both styles have the same maximum. When you play with both Joy-Cons as one controller, both receive the same effect.

For vibration on both sideways Joy-Cons in Eden on Thor firmware 377, use the current [motion setup](#motion-controls) and [select both controllers in Eden](#switch-back-to-the-thor-in-eden). Without that setup, the Thor can disable vibration on Player 1.

When Android sends only “on” or “off”, the driver uses **50%** for “on”. Change this under **Settings → Motion and vibration → Default strength**. Select a level to feel a short pulse. **Game vibration** turns all game effects on or off.

If you set up motion before 0.1.10, your existing helper still works for one pair with on/off rumble. For separate motion and variable vibration, [remove the old motion setup](#remove-motion-setup), restart, then [set up motion controls again](#motion-controls). Updating the APK alone leaves the old helper in place.

If the emulator vibrates the console instead, select the controller as its vibration output.

### Motion in Peanuts and Banana Native

On Thor firmware 377, a pair uses the right Joy-Con for aiming. In two-player mode each Joy-Con has its own motion sensors and vibration. Android sees a PlayStation-style controller for each player. Peanuts can show a PlayStation icon. Games that require an individual Nintendo Joy-Con may still refuse the controller.

#### Motion controls

Choose **Motion controls** during first setup or under **Settings → Motion and vibration**. If it already says **On**, [start the game](#start-the-game). If it says **Off**, open it and switch it on.

If it says **Set up**, follow the steps on screen. The Thor uses administrator access at startup. A bad startup script can prevent the device from starting. Run only the file you just saved from a build you trust. Skip motion if you already use another startup script.

1. If prompted, select **Open Accessibility**. Turn on **Joy-Con 2 Driver · Peanuts and Eden**, then go back. This lets the driver detect Peanuts and Banana Native and enables [controller switching in Eden](#switch-back-to-the-thor-in-eden).
2. Choose **Enable motion controls**. The driver saves a file to Downloads. Tap **Open Thor settings**.
3. Scroll down to **Run script as Root**. Select the file shown by the driver, usually **InstallJoyMotion.sh**. Tap **Run** and restart the Thor.
4. Check that **Motion controls** says **On**. The Thor can display “Run script completed” even if setup failed. Delete the downloaded file once you confirm it worked.

The Thor starts a verified copy of the motion helper at boot. The helper gives up administrator access before handling input. It keeps permission to create virtual controllers. App updates leave this copy in place.

#### Remove motion setup

Before uninstalling the driver or clearing storage, open **Settings → Motion and vibration → Motion controls → Remove motion setup**. Tap **Save removal file**, run **RemoveJoyMotion.sh** the same way and restart. Uninstalling the app alone leaves the startup task and its saved copy behind.

#### Start the game

1. At Home, hold **SYNC** on each Joy-Con. Check the lights before launching the game. If you need to change modes, hold **C** for three seconds.
2. When the lights show the players, open the game. On the Players screen, press **L + R** for a pair or **SL + SR** on each single controller. Check the player order before you continue.
3. If Peanuts misses a gyro after changing controllers during a game, save and close the game. Reopen it with the controllers already connected.

If the driver says **Motion unavailable**, buttons and sticks still work. Check that **Motion controls** says **On**. If you connected during play, save and restart the game with the Joy-Cons connected. Peanuts 0.2.3 can miss the gyro when a controller connects late. The [optional Peanuts patch](patches/peanuts/) is for emulator developers.

### Switch back to the Thor in Eden

On firmware 377, open **Settings → Player 1 in Eden → Open Accessibility** in the driver. Enable **Joy-Con 2 Driver · Peanuts and Eden**.

Connect both Joy-Cons and switch to two players. In Eden, select **Joy-Con 2 P1** for Player 1 and **Joy-Con 2 P2** for Player 2. With the current motion setup, the names include **Wireless Controller**. Select them again if you previously used the shorter names. This changes the controllers for all games that use Eden's global settings.

Hold **C** for three seconds to combine the controllers. Eden may still list Player 2. That controller stays idle so Eden can finish processing earlier inputs. When both Joy-Cons disconnect, the driver can send the Thor's controls to Player 1.

Accessibility lets the driver read on-screen controls and use Quick Settings. After a restart it may cycle Controller style back to Standard. Other apps could then read or simulate gamepad input until the next restart. Turn the Accessibility service off to disable both this feature and Peanuts motion.

## Mouse

Rest either Joy-Con on a table with SL and SR facing down. Slide it to move the Android pointer. L or R clicks, ZL or ZR right-clicks, and the stick scrolls. Press the stick for a middle click. Lift the controller to use the same buttons in a game again. Android uses one pointer at a time. You can turn off automatic mouse control in **Settings → Mouse**.

## Build

Use a JDK with Java 11 compilation support and an Android SDK with platform 33 and build tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME` for your installation. For APK builds on macOS or Linux, install Android NDK r28c (28.2.13676358) with SDK Manager or set `ANDROID_NDK_HOME` to your NDK directory. Install `zip` and `shasum`. See the [third-party notices](assets/NOTICE.txt).

```sh
bash check.sh
bash build.sh
```

The first command runs offline tests. The second also runs them and creates `build/joycon2-driver-debug.apk`. Debug builds use a separate package and a new temporary signing key each time. Installing a new debug build requires removing the previous debug package and loses its settings.

See [developer notes](docs/README.md) for compatibility and distribution.
