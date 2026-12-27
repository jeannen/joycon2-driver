# Release checks

## 0.1.10 on Thor firmware 377

In Mario Kart 8 Deluxe on Eden 1f6734c, two physical Joy-Cons kept the same Android controller IDs when switching between one and two players. Both shoulder buttons reached Player 1 when paired. After splitting, each stick selected a different character. During the race, Android reported vibration on each controller separately and on both together. The player felt vibration on both sides.

Eden had crashed while processing input from a missing controller in an earlier test. With the current motion setup, switching back to one player leaves Player 2 connected and idle in Eden. Eight simulated switches passed in one game session. A second test with simulated Joy-Cons also checked that the Thor could navigate the menu after both disconnected. A physical disconnect can still remove a controller while Eden processes an input.

Peanuts Native 0.2.3 and Banana Native 0.4.0-preview detected motion sensors and vibration on both simulated controllers. Peanuts accepted L + R for Player 1 in Zelda. These single-player tests did not verify two-player gameplay in either app.

## 0.1.10 local player controls on Thor firmware 377

The shortcut tests cover a three-second hold, release, repeated reports, the charging grip, the input tester and both player orders. On the Thor, holding C combined both controllers. Both confirmed light 1. Another hold split them again. Changing Player 1 in Settings swapped the lights and the picture. We restored right as Player 1 and left as Player 2.

In Peanuts Native 0.2.3, we used **Rumble to find** once on the right Joy-Con and twice on the left. The player felt that pattern and Android reported matching start and stop events on separate controllers. The Peanuts settings screen counted the built-in Thor controller first. The game can assign a different order when players join.

## 0.1.10 local motion checks on Thor firmware 377

The paired-only helper from 0.1.7 and the driver APK are separate installations. After updating both locally, the helper started as the app user and the listener started at boot. No change to Peanuts was needed.

Peanuts Native 0.2.3 detected two controller gyroscopes and accelerometers when Breath of the Wild started with two sideways Joy-Cons already connected. The Thor occupied the first input slot before player selection. Zelda requests only one player. This test cannot establish simultaneous gameplay in a two-player game.

With a real pair switching to two controllers during play, the first build kept the old device for four seconds. The updated client explicitly shuts down the connection. A separate on-device socket check measured up to 1 ms to EOF across 20 closes. On the next in-game test, the driver switched to two controllers in 419 ms. Peanuts missed the second gyro. Reopening Zelda detected both gyros on the same Android devices. In a separate test, the [patched Peanuts motion reader](../../patches/peanuts/) received samples on all eight simulated connections across four pairs. Six needed a second lookup. We did not install a modified emulator.

## Earlier 0.1.10 two-player test without the motion helper

When the driver assigned Player 1 the Thor's ID directly, firmware 377 remapped Player 2 to the same ID. Eden still expected the original Player 2 ID. The local slots build restores 0.1.9 registration for sideways play. Android reported 2020:0111 and fffe:5b9c after both Joy-Cons connected. The first lacked vibration. The second retained it.

In Mario Kart 8 Deluxe, Player 2 moved from Toad to Baby Daisy while Player 1 stayed on Petey Piranha. Then Player 1 moved to Baby Peach while Player 2 stayed on Baby Daisy. This check used Eden 1f6734c and the existing controls.

## 0.1.10 vibration checks on Thor firmware 377

In a temporary test, Android sent 25 ms effects at 26, 128 and 255 out of 255 to test controllers with the Player 1 and Player 2 IDs. The driver encoded 18, 90 and 180 out of 180 for both bands. The first request followed 2.2 seconds of inactivity. Cancelling a 900 ms effect stopped it at 115 ms.

Both physical Joy-Cons produced progressively stronger pulses. Software tests covered all 65,536 motion feedback combinations, earlier helpers, and the four on/off levels. These checks measure command values, not physical force or the original Switch waveform.

## 0.1.9 on Thor firmware 377

The sideways mapping checks cover both halves, SL and SR, the optional shoulder buttons, release of held buttons when the setting changes, and paired play. On the Thor, both controllers reconnected in two-player mode after the local test update. Android reported one press and release each for SL and SR during the left Joy-Con check, with no trigger events. The right half and the setting's On state were checked in software.

## 0.1.8 on Thor firmware 377

The driver now uses only the local controller helper. The signed APK contains no Shizuku permission, provider, library or fallback socket. All 24 checks passed. The installer, removal script and controller profile match 0.1.7 byte for byte. Existing installations with the local helper can keep it.

A separate preview on the Thor showed the first-run layout and both links opened the correct settings. We returned to the driver without granting new permissions. This check did not include a factory reset or a new administrator task.

## 0.1.7 on Thor firmware 377

The signed download has SHA-256 `d6081cd4a0813edea7c7e493a3467f1944cfed1272e826cb4e8904ae388840e3`. All 24 driver checks passed. The removal file removed the previous test task and its saved copy. The driver then generated a fresh setup file. The copy it installed matched the signed download.

After one restart with Wi-Fi off, the helper logged `Offline motion ready` before the driver received `BOOT_COMPLETED`. Shizuku was stopped. The helper ran as the driver user with the controller group, no supplementary groups and no effective capabilities. We stopped a separate legacy Thor Pad prototype on the test device before connecting the controllers.

We pressed SYNC on both Joy-Cons. The test launched Zelda from Home 43 ms after `Combined gamepad active`. Peanuts Native 0.2.3 detected both sensors, then assigned the pair to Player 1. Android reported the gyro enabled. A five-second capture recorded 977 gyro axis changes. We verified input delivery. The visual aiming check below used the earlier trial.

## Earlier motion startup tests on Thor firmware 377

All 24 offline checks passed. On the local timing build, the driver created one paired gamepad. Android reported both sensors before the lights settled on Player 1, about 0.57 seconds after the second Joy-Con connected. This is one measurement. Launch when both player lights settle.

With Peanuts Native 0.2.3 already running, Android reported a gamepad before it reported the sensors. The game logged `has no gyroscope through Android`. The [separate Peanuts patch](../../patches/peanuts/) passed six tests of the motion reader with simulated input. We did not install a modified emulator.

### Temporary offline test

We turned off Wi-Fi and used a test build with the Shizuku connection removed. The Thor's administrator option launched a temporary controller helper. It dropped administrator privileges before accepting controller data. We verified the running process's user ID and effective capabilities. With simulated reports, Peanuts detected both sensors when we launched Zelda immediately after the driver signaled readiness. With the physical Joy-Cons, Peanuts assigned the pair to Player 1 and the player confirmed that aiming worked.

The helper stopped automatically. We removed the trial and restored the regular Shizuku connection. This test did not cover offline startup after a reboot. That trial left no startup task.

## Signed 0.1.6 on Thor firmware 377

Obtainium installed the same APK as the GitHub download. Shizuku and the driver started automatically on trusted Wi-Fi. The driver detected the home screen after reboot. Peanuts found the paired gyro on a fresh launch. The player lights could settle before the controller was ready.

## Signed 0.1.4 on AYN Thor firmware 377

The installed APK matched `dec04458e5a39173097ffb076ade9ea39cd122650a92f9af6fb42fb4e9df0444`. All 16 offline checks passed, including shortcut suppression and recovery in both player modes.

With both Joy-Cons assigned to Player 1, the tester showed Capture and HOME pressed together. The screen stayed open after release. We also saw Capture and + together. The driver's extra input device sent no navigation or screenshot events during the check. We did not repeat the physical test with two players.

## Signed 0.1.3 on AYN Thor firmware 377

The installed APK matched `a785758b534b7dcec998620f7e8b531c11dd4bf45970d774d6c1e4c534e922a6`. All 15 offline checks passed.

- We opened Settings, the C button options, Help and One or two players. Back returned to the previous menu.
- With both Joy-Cons connected as Player 1, the tester showed B in turquoise and the hold progress bar. Holding B returned to the main menu. Releasing it left the menu open.
- We tested the hold with the pair. We did not repeat it with separate players or test every button on the drawing.

## Signed 0.1.2 on AYN Thor firmware 377

The installed APK matched the local build, `6bff2965790c852956473f3b31f1477d7c91d7316e48d5cd13568f60e21a619e`. All 14 offline checks passed.

- We opened the tester with the D-pad and A. Back returned to the selected row. We changed the C button setting and restored **Change grip**.
- We turned the driver off and on. Both Joy-Cons connected with SYNC and confirmed Player 1. The tester showed D-pad input and stick coordinates.
- Closing setup removed its task from Recents. The driver process and paired gamepad stayed active through closing and reopening setup.

We did not repeat Clear all, reboot the Thor or check the two-player screen on this build.

## Signed 0.1.1 on AYN Thor firmware 377

Swiping the 0.1.0 card away caused the Thor launcher to force-stop the package. Going Home alone did not test this. The new [setup activity](../../android/AndroidManifest.xml#L16) uses `android:excludeFromRecents="true"`. [Setup.java](../../android/Setup.java#L137) calls `finishAndRemoveTask()` when the setup window leaves the screen and owns its task.

All 14 offline checks passed. The installed APK matched `65edf427bf31e0742e65a8910dcb4038c30b6a19ce210584d5fd26f8fe8cad0e`. We enabled the Thor application whitelist for the driver and updated 0.1.0 in place. Android started the listener automatically with the saved controllers.

- Home and Back each left zero driver tasks in Recents and no setup activity. The same listener remained active.
- With setup closed, both halves connected with SYNC and confirmed P1. Android registered one gamepad.
- Opening setup again and swiping home left the same gamepad and listener active. This test did not include a reboot.
- The only card in Recents was Thor settings. Tapping **Clear all** removed it. The driver process and the paired gamepad stayed active. Android recorded `BTN_EAST DOWN` and `BTN_EAST UP` on that gamepad after Clear all.

## Signed 0.1.0 on AYN Thor firmware 377

The SHA-256 of the installed APK matched the local build, `db923188481869f7f24b781fc2a783c6e72e5d6193f9adcbb6d95baa8a7c0c7d`. All 14 offline checks passed. These device checks used Android Bluetooth without administrator access.

| Check | Observed result |
| --- | --- |
| First setup | Allowed Nearby devices, held SYNC on both halves, received input from both and confirmed P1 on both. |
| Two players | Held C and selected the right Joy-Con first. Android registered P1 right and P2 left. Each sent a press and release to its own gamepad. |
| Charging grip | Attaching both halves replaced P1 and P2 with one gamepad. GL and GR sent separate presses and releases on the extra input device. |
| Shortcuts | Android saved one screenshot from Capture and +. Capture alone sent Back. The launcher resumed after HOME. |
| Reinstall | Reinstalling the same signed APK over itself started the listener with setup closed. The old test listener was stopped before checking reconnect. |
| Background reconnect | On the home screen, ordinary wake attempts failed with status 62. Holding SYNC on both halves produced input 1.492 s and 1.642 s after detection. Both confirmed P1 and Android registered one gamepad. |

These checks do not cover a cold restart on this version, an upgrade from a different version, a full race in an emulator or game-specific support for the grip buttons. Motion controls and rumble are outside this release.

## Why ordinary buttons still fail

The earlier prototype ran on an AYN Thor with Android 13 and firmware 377. Both test controllers already remembered the Thor's factory Bluetooth address. After a restart the listener started automatically. Pressing A woke the right controller. Android saw it and reported connection failure 62. Holding SYNC allowed a connection.

In a temporary administrator test the Thor used its factory address for new Bluetooth LE connections during short intervals. The right controller delivered input after 4.028 seconds with one retry. The left took 1.933 seconds. The change could affect other connections during each interval. The test ended and the original settings were restored. The preview excludes that workaround.

[JoyRadio.java:91](../../android/JoyRadio.java#L91) uses `device.connectGatt(ctx,false,this,BluetoothDevice.TRANSPORT_LE)`. The [Android 13 API](https://developer.android.com/reference/android/bluetooth/BluetoothDevice#connectGatt(android.content.Context,%20boolean,%20android.bluetooth.BluetoothGattCallback,%20int)) has no argument to choose the Thor's own Bluetooth address for that connection. A supported way to make this choice for each saved controller could resolve the mismatch.

## What the follow-up tests showed

After a restart on firmware 377, a temporary administrator helper allowed the right and left Joy-Cons to send input 1.965 and 1.960 seconds after their wake signals. Both confirmed player 1. The helper restored the original setting after each connection. It missed the signal to stop waiting after both connected. We stopped it and verified cleanup. The helper is absent from this repository.

We also tested Android's [automatic connection](https://developer.android.com/develop/connectivity/bluetooth/ble/background) without the helper. Android registered the connection request before the right controller woke. We saw its wake signal twice but received no input. Holding SYNC produced input on the same request. Starting the request earlier did not solve the problem.

## Android setup test

The debug build on firmware 377 connected to the right Joy-Con with SYNC after one retry. We chose **Change console** and confirmed the same Thor address the controller already knew. The Joy-Con acknowledged the [pairing exchange](https://github.com/JoeGeC/joycon2android/blob/main/docs/protocol.md#console-pairing-handshake). After **Test** disconnected it, pressing A sent a wake signal for the correct Thor. Android reported status 62 about 207 ms later. The driver showed **No input received**. The test used normal Bluetooth with no administrator access.

This checks the right controller with an existing pairing. First setup on an unused controller and the left controller still need hardware tests. The [simulated controller](../../tests/PairingChecks.java) checks the common exchange and failure cases. Automatic discovery must never replace a saved console.

## Simultaneous button test on firmware 377

Both Joy-Cons already knew the Thor. After registering both with SYNC in the debug build, we disconnected them, restarted listening and left setup. Pressing A and ↑ together triggered the temporary administrator helper. With immediate connection attempts, Android reported status 62 for both sides twice. The helper reported that the public address was ready 94 ms and 86 ms after the first wake of each attempt.

We restored the prototype's delay in [Session.java:59](../../android/Session.java#L59), `if (!link.syncing) Thread.sleep(350);`, and repeated the test with the temporary helper. Times below are from the Thor log.

| Side | Wake | Input | Elapsed | Light |
| --- | --- | --- | --- | --- |
| Left | 01:40:27.090 | 01:40:28.976 | 1.886 s | P1 |
| Right | 01:40:27.161 | 01:40:29.227 | 2.066 s | P1 |

The helper opened one address window at 01:40:27.177 and verified restoration at 01:40:28.869. Android registered one gamepad at 01:40:29.430. The helper exited at 01:40:29.438. Both sides showed **Button reconnect worked**. Bluetooth reported zero crashes. We removed the test build and restored the previous listener and Bluetooth state.

This was one successful simultaneous wake with the helper. The delay alone does not select the Thor's address. The APK still needs a separate method to do that. This test did not cover a restart or an unrelated accessory connecting during the address change.

## Bluetooth off and Stop

On firmware 377 the previous build refused Start with Bluetooth off. With the updated [setup screen](../../android/Setup.java), Start showed **Paused**. Android reported a foreground service, Bluetooth off and no active driver scan. After Stop and an in-place reinstall of the same debug APK, the service stayed stopped and Bluetooth stayed off. We removed the debug build and verified the original listener was still present.

The debug app had no saved controllers in this check. Repeat with saved controllers and an updated version number to test Stop independently of the empty controller list. No restart was performed.

## Future ordinary-button reconnect checks

The first version uses SYNC. Before claiming ordinary-button reconnect, run these checks with the actual release package. The previous prototype results do not certify this package.

- Set up previously unused controllers without a second device. Check that each remembers the host after a power cycle.
- Close setup. Wake each controller separately and then both together with ordinary buttons. Confirm game input, player order and lights. Reject unrelated controllers.
- Repeat after controller sleep, Thor sleep and unlock, a cold restart and unlock, a Bluetooth off/on cycle and an in-place update. Keep setup closed. A SYNC press or administrator action after setup fails this check.
- Leave Bluetooth off during startup. Verify that it stays off. Turn it on and verify that listening resumes. Tap Stop and check that listening stays off across restart and update.
- Connect an unrelated Bluetooth LE accessory at the same time. Verify that it retains its normal address privacy.
- Test idle power use, a pause longer than 15 minutes, charging grip attachment and removal, and both player orders in a game.

## Distribution plan

Use a tag that matches the APK version. Attach the APK and its SHA-256 file to the same release. Verify the downloaded file with `shasum -a 256 -c joycon2-driver.apk.sha256`. Give testers exactly the APK used for device checks.

The [Obtainium link](https://wiki.obtainium.imranr.dev/deep_links/) is `obtainium://add/https://github.com/jeannen/joycon2-driver`. Verify the link on the target device and compare the installed APK to the release.

Use one APK per [GitHub release](https://docs.github.com/en/repositories/releasing-projects-on-github/managing-releases-in-a-repository). Test adding the repository URL to [Obtainium](https://github.com/ImranR98/Obtainium) and updating without losing controller settings.

Increase [versionCode](https://developer.android.com/studio/publish/versioning) and set versionName to the release version. Keep the same [signing key](https://developer.android.com/studio/publish/app-signing) for updates. Supply the absolute path in `J2_KEYSTORE`, the alias in `J2_KEY_ALIAS` and the shared key and store password in `J2_STORE_PASSWORD` through a secure environment. Keep signing files outside the repository. Run `bash build.sh release` and check `build/joycon2-driver.apk`. The build does not publish anything.
