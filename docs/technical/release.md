# Release checks

## Why ordinary buttons still fail

The earlier prototype ran on an AYN Thor with Android 13 and firmware 377. Both test controllers already remembered the Thor's factory Bluetooth address. After a restart the listener started automatically. Pressing A woke the right controller. Android saw it and reported connection failure 62. Holding SYNC allowed a connection.

In a temporary administrator test the Thor used its factory address for new Bluetooth LE connections during short intervals. The right controller delivered input after 4.028 seconds with one retry. The left took 1.933 seconds. The change could affect other connections during each interval. The test ended and the original settings were restored. The preview excludes that workaround.

[JoyRadio.java:90](../../android/JoyRadio.java#L90) uses `device.connectGatt(ctx,false,this,BluetoothDevice.TRANSPORT_LE)`. The [Android 13 API](https://developer.android.com/reference/android/bluetooth/BluetoothDevice#connectGatt(android.content.Context,%20boolean,%20android.bluetooth.BluetoothGattCallback,%20int)) has no argument to choose the Thor's own Bluetooth address for that connection. A supported way to make this choice for each saved controller could resolve the mismatch.

## What the follow-up tests showed

After a restart on firmware 377, a temporary administrator helper allowed the right and left Joy-Cons to send input 1.965 and 1.960 seconds after their wake signals. Both confirmed player 1. The helper restored the original setting after each connection. It missed the signal to stop waiting after both connected. We stopped it and verified cleanup. The helper is absent from this repository.

We also tested Android's [automatic connection](https://developer.android.com/develop/connectivity/bluetooth/ble/background) without the helper. Android registered the connection request before the right controller woke. We saw its wake signal twice but received no input. Holding SYNC produced input on the same request. Starting the request earlier did not solve the problem.

## Android setup test

The debug build on firmware 377 connected to the right Joy-Con with SYNC after one retry. We chose **Change console** and confirmed the same Thor address the controller already knew. The Joy-Con acknowledged the [pairing exchange](https://github.com/JoeGeC/joycon2android/blob/main/docs/protocol.md#console-pairing-handshake). After **Test** disconnected it, pressing A sent a wake signal for the correct Thor. Android reported status 62 about 207 ms later. The driver showed **No input received**. The test used normal Bluetooth with no administrator access.

This checks the right controller with an existing pairing. First setup on an unused controller and the left controller still need hardware tests. The [simulated controller](../../tests/PairingChecks.java) checks the common exchange and failure cases. Automatic discovery must never replace a saved console.

## Simultaneous button test on firmware 377

Both Joy-Cons already knew the Thor. After registering both with SYNC in the debug build, we disconnected them, restarted listening and left setup. Pressing A and ↑ together triggered the temporary administrator helper. With immediate connection attempts, Android reported status 62 for both sides twice. The helper reported that the public address was ready 94 ms and 86 ms after the first wake of each attempt.

We restored the prototype's delay in [Session.java:58](../../android/Session.java#L58), `if (!link.syncing) Thread.sleep(350);`, and repeated the test with the temporary helper. Times below are from the Thor log.

| Side | Wake | Input | Elapsed | Light |
| --- | --- | --- | --- | --- |
| Left | 01:40:27.090 | 01:40:28.976 | 1.886 s | P1 |
| Right | 01:40:27.161 | 01:40:29.227 | 2.066 s | P1 |

The helper opened one address window at 01:40:27.177 and verified restoration at 01:40:28.869. Android registered one gamepad at 01:40:29.430. The helper exited at 01:40:29.438. Both sides showed **Button reconnect worked**. Bluetooth reported zero crashes. We removed the test build and restored the previous listener and Bluetooth state.

This was one successful simultaneous wake with the helper. The delay alone does not select the Thor's address. The APK still needs a separate method to do that. This test did not cover a restart or an unrelated accessory connecting during the address change.

## Before publication

Run these checks with the release package. The previous prototype results do not certify this package.

- Set up previously unused controllers without a second device. Check that each remembers the host after a power cycle.
- Close setup. Wake each controller separately and then both together with ordinary buttons. Confirm game input, player order and lights. Reject unrelated controllers.
- Repeat after controller sleep, Thor sleep and unlock, a cold restart and unlock, a Bluetooth off/on cycle and an in-place update. Keep setup closed. A SYNC press or administrator action after setup fails this check.
- Leave Bluetooth off during startup. Verify that it stays off. Turn it on and verify that listening resumes. Tap Stop and check that listening stays off across restart and update.
- Connect an unrelated Bluetooth LE accessory at the same time. Verify that it retains its normal address privacy.
- Test idle power use, a pause longer than 15 minutes, charging grip attachment and removal, and both player orders in a game.

## Distribution plan

Use a tag that matches the APK version. Attach the APK and its SHA-256 file to the same release. Verify the downloaded file with `shasum -a 256 -c joycon2-driver.apk.sha256`. Give testers exactly the APK used for device checks.

For a published repository, the [Obtainium link format](https://wiki.obtainium.imranr.dev/deep_links/) is `obtainium://add/https://github.com/OWNER/REPO`. Verify the link on the target device and compare the installed APK to the release.

Use one APK per [GitHub release](https://docs.github.com/en/repositories/releasing-projects-on-github/managing-releases-in-a-repository). Test adding the repository URL to [Obtainium](https://github.com/ImranR98/Obtainium) and updating without losing controller settings.

Increase [versionCode](https://developer.android.com/studio/publish/versioning) and set versionName to the release version. Keep the same [signing key](https://developer.android.com/studio/publish/app-signing) for updates. Supply the absolute path in `J2_KEYSTORE`, the alias in `J2_KEY_ALIAS` and the shared key and store password in `J2_STORE_PASSWORD` through a secure environment. Keep signing files outside the repository. Run `bash build.sh release` and check `build/joycon2-driver.apk`. The build does not publish anything.
