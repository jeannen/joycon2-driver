# Joy-Con 2 Driver on the AYN Thor

[Install the driver](../README.md#install) · [Two players](#one-or-two-players) · [Reconnect with a button](#thor-setup) · [Motion](#motion-controls) · [Remove setup](#remove-setup)

## Connect your Joy-Cons

You can play with buttons and sticks without administrator access. If you use another Joy-Con driver, stop it first so both drivers don’t try to connect to the same controllers.

1. Turn on Bluetooth. Open **Joy-Con 2 Driver**, select **Connect Joy-Cons** and allow **Nearby devices**. If you’ve already finished setup, select **Settings → Enable Joy-Cons**.
2. On each Joy-Con, hold the small round <kbd>SYNC</kbd> button between <kbd>SL</kbd> and <kbd>SR</kbd>. Release it when the lights start moving. Leave the sticks centered until you see **Both connected**.
3. Select **Keep Joy-Cons connected → Open Thor settings**. Go to **Whitelist application → ⋮ → Add whitelist**. Choose **Joy-Con 2 Driver** and tap **Save**. This keeps the driver running when you close the menu or clear recent apps.
4. Return to the driver and select **Done**. Open your game.

![Setup screen with circles around the two SYNC buttons on the inside edges of the Joy-Cons](screenshots/sync.png)

Next time, hold <kbd>SYNC</kbd> on each Joy-Con to reconnect. For a faster way to reconnect on Thor firmware 377, see [Thor setup](#thor-setup).

### If the driver stops listening

- **Bluetooth is off.** Turn it back on.
- **You used Force stop.** Open the driver and select **Settings → Enable Joy-Cons**.
- **You restarted or updated the Thor.** The driver resumes if you left it on, allowed **Nearby devices** and saved at least one controller. You can find the whitelist instructions again in **Help**.

To stop listening, select **Settings → Enable Joy-Cons → Disconnect**.

The driver remembers one left and one right Joy-Con. Replacing either one clears your player settings. First [remove the optional setup](#remove-setup) if you installed it. Then clear the driver’s storage in Android and connect again.

## One or two players

Both Joy-Cons start as Player 1. To share them, take both out of the grip and hold <kbd>C</kbd> on the right Joy-Con for three seconds. Release it when the lights change. With **Game vibration** on, both Joy-Cons buzz once.

| How you play | Left Joy-Con | Right Joy-Con |
| --- | --- | --- |
| Together | Light 1 | Light 1 |
| Separately, by default | Light 2 | Light 1 |

To swap players, open **Settings → One Joy-Con per player → Default Player 1**. The driver saves your choice. Some games let you choose the order when you join.

Hold each Joy-Con sideways with <kbd>SL</kbd> and <kbd>SR</kbd> on top. The driver ignores the outer shoulder buttons so you can rest your fingers on them.

If a game needs those buttons, turn on **Settings → One Joy-Con per player → Allow L, ZL, R and ZR**. This applies only to sideways play and leaves mouse clicks unchanged.

To play alone again, hold <kbd>C</kbd> for another three seconds or clip both Joy-Cons into the charging grip. If you assigned <kbd>C</kbd> to games, hold <kbd>−</kbd> and <kbd>+</kbd> together for three seconds instead.

### When does Player 1 reset?

If one Joy-Con disconnects, the other keeps its player number. When both disconnect, they start together next time.

With the driver’s Accessibility service on, returning to Android Home from Peanuts, Banana or Eden also brings both back to Player 1. Leaving a race inside the game keeps the current players.

### Shortcuts

| Action | Press |
| --- | --- |
| Go back | <kbd>Capture</kbd> |
| Go to Android Home | <kbd>HOME</kbd> |
| Take a screenshot while playing as one controller | Hold <kbd>Capture</kbd> and tap <kbd>+</kbd> |

The two buttons on the back of the charging grip, <kbd>GL</kbd> and <kbd>GR</kbd>, appear as Button 1 and Button 2 on a separate input device. Some games ignore them.

## Check the batteries

The Controllers screen shows each battery separately. Four bars mean nearly full, a red bar means it’s time to charge, and a dash means there’s no reading yet.

![The grip appears between the two Joy-Cons. Neither battery shows a lightning bolt.](screenshots/grip.png)

The grip appears when both Joy-Cons are attached, even with the cable unplugged. A turquoise battery with a lightning bolt means the driver detected charging.

The [charging indicator](https://github.com/ndeadly/switch2_controller_research/blob/master/hid_reports.md#input-report-0x05) is experimental and can miss some charging states. Battery bars use [battery voltage](https://github.com/JoeGeC/joycon2android/blob/main/docs/protocol.md#battery) to estimate the charge, so the reading can be high just after charging.

## Test buttons and sticks

Open **Test buttons and sticks**. Press a button or move a stick. The picture follows your movements. When you play sideways, a game may use a different name for the same button.

You can try <kbd>HOME</kbd>, <kbd>Capture</kbd> and button combinations without leaving the test, taking a screenshot or changing players. Hold <kbd>B</kbd> for three seconds or tap **Back** to exit. Your shortcuts work again when you leave.

## Test the gyro

Select **Test gyro** and turn one Joy-Con while you hold the other still. Only the bars for the moving Joy-Con should move. Hold it still again and the bars should return to the center.

The numbers show how fast you turn each Joy-Con in degrees per second. Zero means the controller is still. **Waiting for data** means the driver hasn’t received a recent reading.

This test reads each sensor directly, even if a game doesn’t support motion.

## Mouse

Take one Joy-Con out of the grip. Place it on a table with <kbd>SL</kbd> and <kbd>SR</kbd> facing down. Slide it to move the Android pointer. Lift it to play again. Android uses one pointer at a time.

| Action | Left Joy-Con | Right Joy-Con |
| --- | --- | --- |
| Click | <kbd>L</kbd> | <kbd>R</kbd> |
| Right-click | <kbd>ZL</kbd> | <kbd>ZR</kbd> |
| Middle-click | Press the stick | Press the stick |
| Scroll | Move the stick | Move the stick |

Open **Test buttons and sticks** to try the mouse inside the test area. If the pointer doesn’t appear, check **Settings → Mouse → Use as a mouse**. You can turn it off there too.

![Mouse test showing the right Joy-Con’s R button and Click highlighted](screenshots/mouse.png)

## Thor setup

This optional setup lets you reconnect with a button and use motion controls in supported emulators. It works only on AYN Thor build `Thor_V1.0.0.377_20260206_165408_user`. The driver checks your build. If you don’t see **Settings → Reconnect and motion controls**, keep using <kbd>SYNC</kbd>.

> [!WARNING]
> This installs a task that runs with administrator access each time the Thor starts. An error could interrupt Bluetooth or prevent the Thor from starting. Save your game first. If another app already runs a script at startup, skip this step. The installer refuses to replace an unfamiliar script. Leave Android’s security settings unchanged.

If you choose button reconnect, the task loads a local Bluetooth component. Bluetooth disconnects briefly at startup if it was on. Otherwise it stays off.

When a saved Joy-Con wakes, a matching connection within three seconds can use the Thor’s permanent Bluetooth address. A nearby observer could see that address.

1. Connect both Joy-Cons with <kbd>SYNC</kbd>. Open **Settings → Reconnect and motion controls**. Choose **Set up reconnect and motion** or **Set up motion only**. Select **Save setup file**.
2. Select **Open Thor settings → Run script as Root → Select a script**. In **Downloads**, choose the file the driver just saved, usually **InstallJoyCon.sh**. Tap **Run** and restart the Thor.
3. Open the driver. If you chose motion only, keep using <kbd>SYNC</kbd> and go to step 4. Otherwise, reconnect both with <kbd>SYNC</kbd> if needed.
   - **Skip** keeps your current pairing. You can select **Pair both Joy-Cons** later.
   - **Pair both** lets you reconnect with a button. This can replace a saved Switch pairing.
4. Check **Settings → Reconnect and motion controls**. Enable [motion controls](#motion-controls) if you want them. Delete the downloaded script.

### Reconnect after setup

After pairing, leave Bluetooth on and press a button on each Joy-Con to reconnect. If one stays disconnected or **Reconnect with a button** is missing, hold <kbd>SYNC</kbd> and check the instructions in **Reconnect and motion controls**.

You can switch reconnect and motion on or off separately. Switching reconnect off leaves the Bluetooth component installed.

To add reconnect after a motion-only installation, [remove setup](#remove-setup), restart and set up both features.

Driver updates keep the startup task. If a firmware update changes the Thor build, the task stops loading its components. Use <kbd>SYNC</kbd> until the driver supports the new firmware.

## Motion controls

Some apps can read the right Joy-Con’s motion sensors directly. Use both Joy-Cons as one controller and select **Joy-Con 2 Motion** if the app offers a separate motion source. The game decides when to use motion. Tilting the controller never moves the right stick.

Motion reporting stops when you leave the test and no app requests it.

### Peanuts and Banana Native

Accessibility lets the driver detect games, read on-screen controls and use Quick Settings. It also enables [controller switching in Eden](#switch-back-to-the-thor-in-eden).

After a restart the driver may cycle the Thor’s controller mode back to Standard. Other apps could then read or simulate gamepad presses until the next restart.

After [Thor setup](#thor-setup), open **Settings → Reconnect and motion controls**. Select **Open Accessibility** if prompted. Enable **Joy-Con 2 Driver · Peanuts and Eden**, then return to the driver and turn on **Motion controls**.

Use the right Joy-Con to aim when you play as a pair. With one Joy-Con per player, each player has separate motion and vibration.

Android identifies them as PlayStation-style controllers, so Peanuts may show a PlayStation icon. Games that require an individual Nintendo Joy-Con can still refuse the controller.

### Start a game

1. Connect both Joy-Cons at Android Home. Choose [one or two players](#one-or-two-players) and check the lights before you open the game.
2. If the emulator asks for controllers, select **Joy-Con 2 Pair** or **Joy-Con 2 P1** and **Joy-Con 2 P2**. With motion enabled, the names can include **Wireless Controller**.
3. If a game shows a Players screen, press **L + R** for a pair or **SL + SR** on each single controller. Check the player order before continuing.

If you see **Motion unavailable**, the buttons and sticks still work. Check that **Motion controls** is on.

Peanuts 0.2.3 can miss a gyro when you connect or change controllers during play. Save and close the game, then reopen it with the Joy-Cons connected. The [optional Peanuts patch](../patches/peanuts/) is for emulator developers.

### Switch back to the Thor in Eden

Review the [Accessibility permissions](#peanuts-and-banana-native) first. On firmware 377, open **Settings → Player 1 in Eden → Open Accessibility**. Enable **Joy-Con 2 Driver · Peanuts and Eden**.

Connect both Joy-Cons and switch to two players. In Eden, assign **Joy-Con 2 P1** to Player 1 and **Joy-Con 2 P2** to Player 2. If you enabled motion, select the names with **Wireless Controller** again. This affects every game that uses Eden’s global settings.

Hold <kbd>C</kbd> for three seconds to combine the controllers. Eden may still list Player 2. That controller stays idle while Eden finishes processing earlier inputs.

When both Joy-Cons disconnect, the driver can send the Thor’s controls to Player 1. Turning off the Accessibility service disables this feature and motion in Peanuts.

## Vibration

Open **Settings → Vibration → Vibration style**. **Enhanced**, the default, boosts soft effects and fades out short pulses over 96 milliseconds. **Original** uses the strength Android sends. Both have the same maximum strength.

When you play as one controller, both Joy-Cons receive the same effect.

If Android sends only an on or off signal, the driver uses 50% strength for on. Change **Default strength** to feel a short pulse at another level. **Game vibration** turns all game effects on or off.

If the console vibrates instead, select the controller as the emulator’s vibration output.

For vibration on both sideways Joy-Cons in Eden on firmware 377, use the current [motion setup](#motion-controls) and [assign both controllers](#switch-back-to-the-thor-in-eden). Otherwise Player 1 can lose vibration.

If you set up motion before version 0.1.10, the old setup still supports one pair with on/off vibration. For separate motion and variable vibration, [remove the old setup](#remove-setup), restart and [set up motion again](#thor-setup). Updating the driver alone keeps the old setup.

## Remove setup

If you installed the optional startup task, remove it **before you uninstall the driver or clear its storage**. Uninstalling the app alone leaves startup files and saved Bluetooth addresses on the Thor.

1. Open **Settings → Reconnect and motion controls**. Choose **Remove setup**. If you see **Restore previous setup** instead, choose that. It brings back the earlier task, which may still provide motion.
2. Save the removal file. In **Thor settings → Run script as Root**, run the new **RemoveJoyCon.sh** from Downloads.
3. Restart the Thor, then delete the file. If you restored an earlier setup, check the same menu again. If **Remove setup** appears, repeat these steps to remove that task too.
