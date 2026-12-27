# Recheck motion when a controller connects during a game

This optional patch is for developers building [Peanuts Native v0.2.3-2](https://github.com/igawa6/peanuts-native/tree/60b62eacff3e85d50c25fde93512b0b8d2f3bba0). If you use the regular Peanuts app, [connect both Joy-Cons on the home screen](../../README.md#aim-with-the-joy-cons-in-peanuts) before launching the game. You can skip this patch.

Android sometimes reports the buttons first and adds the gyro a few milliseconds later. [PadMotion.java, lines 54–65](https://github.com/igawa6/peanuts-native/blob/60b62eacff3e85d50c25fde93512b0b8d2f3bba0/app/src/main/java/dev/peanuts/app/PadMotion.java#L54-L65) records the first failed lookup with `pads.put(deviceId, null)`. [GameActivity.java, line 2113](https://github.com/igawa6/peanuts-native/blob/60b62eacff3e85d50c25fde93512b0b8d2f3bba0/app/src/main/java/dev/peanuts/app/GameActivity.java#L2113) clears the axis cache on a device change but leaves the failed lookup in place.

The patch retries the lookup when Android adds sensor support to a controller that has a player and still lacks motion. It leaves working controllers alone. The driver still needs a way to provide both sensors on the same gamepad.

## Apply to a clean checkout

In the Peanuts source directory at the revision above, set `patch_file` to the full path to [late-sensors.patch](late-sensors.patch) in this repository.

```sh
git apply --check "$patch_file" && git apply "$patch_file"
```

Follow the [Peanuts build instructions](https://github.com/igawa6/peanuts-native/blob/60b62eacff3e85d50c25fde93512b0b8d2f3bba0/app/README.md). Use a separate test install and separate save storage. Keep your existing installation and saves.

## Test

1. Start a game first, then connect both halves as one controller. Press **L + R** to join. Check that the log reports the gamepad's own gyroscope and accelerometer.
2. Aim with the right Joy-Con. Check both sticks, then pause and resume the game.
3. Disconnect and reconnect the pair. Repeat with a controller already connected at launch.

We tested the patched motion reader on a Thor with simulated controller reports and a counter in place of the game engine. All six connections delivered motion. Five initially reported no sensors. The full patched emulator still needs an in-game test.

The patch is distributed under the [Peanuts GPL v3 license](LICENSE). It is separate from the Android driver APK.
