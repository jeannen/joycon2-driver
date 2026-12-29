# Reconnect a Joy-Con 2 with a button

This is Bluetooth firmware source for a private build. It cannot be installed through Obtainium. The APK uses a [separate Bluetooth component](hci/) for [Thor setup](../../docs/player-guide.md#thor-setup).

The [previous Thor test](../../docs/technical/release.md#simultaneous-button-test-on-firmware-377) used a temporary administrator helper. It verified input with the public address. It did not exercise this patch.

## Behavior

1. At Bluetooth startup the stack reads the approved left and right controller addresses from its existing configuration. Without approval it uses the original address policy.
2. A connectable Joy-Con 2 advertisement must match the approved controller, side and address type. Its target must match this adapter's public address. A SYNC advertisement has an empty target and cancels a pending wake for that side.
3. Each matching advertisement gives that side three seconds to start one direct connection with the public address. Once the request starts, the stack consumes the wake. A second attempt needs another matching advertisement. The three seconds limit when the request can start. They do not limit how long the radio can take to connect.
4. Both sides can wake together. If a different Bluetooth LE accessory also has a pending connection, the stack keeps its usual policy for the whole queue. The Joy-Con may need another press in that case.

The stack never changes the global address setting. Nearby observers could see the public address during an approved connection. An address match is a filter, not proof of identity.

## Private firmware configuration

This patch targets [Qualcomm reference revision abb5a8a](https://github.com/AOSPA/android_vendor_qcom_opensource_commonsys_system_bt/tree/abb5a8a315630bedbe4d3b1605d7e0170b62f235). The [stack loader](https://github.com/AOSPA/android_vendor_qcom_opensource_commonsys_system_bt/blob/abb5a8a315630bedbe4d3b1605d7e0170b62f235/main/stack_config.cc#L67-L83) reads `bt_stack.conf`. The following **synthetic** example shows the optional section in a patched build.

```ini
[JoyCon2]
Left=public,02:00:00:00:00:01
Right=static,C2:00:00:00:00:02
```

Use the controller's Bluetooth address and its actual address type. Keep real values out of version control. Omit either entry to disable that side. Remove the section to disable both after Bluetooth restarts. Firmware updates must preserve this private configuration and the source change. The stock service does not implement this section.

The driver still initiates the connection. Both controllers must already remember the handheld. On a patched build the app's **Automatic reconnect** option lets the user stop button attempts without losing their pairings.

## Verification

Run `bash patches/qualcomm/check.sh` from the repo root for isolated checks. Supply the path to `stack/btm/btm_ble_bgconn.cc` in a checkout at the revision above to apply the patch to temporary copies of both source files. With the reference headers present the test also compiles the scan hook with the vendor advertisement parser and RawAddress declaration.

These checks do not compile the complete Bluetooth service or test the radio. The installed Thor's exact Bluetooth sources and a compatible system build remain unverified. Do not flash this patch. Test a matching build on hardware before deployment. Verify input after two restarts, Bluetooth off/on, sleep, simultaneous wakes, a failed attempt, a concurrent accessory connection and removal of the approval list.
