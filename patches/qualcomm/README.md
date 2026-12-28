# Button reconnect on a Qualcomm Bluetooth stack

This is a proposed firmware change. The Android APK cannot install it. Stock Thor firmware 377 still needs SYNC.

In the [earlier Thor test](../../docs/technical/release.md#simultaneous-button-test-on-firmware-377) both controllers sent input when an external helper temporarily changed the Thor's Bluetooth address policy. That test used different code. It did not test this patch.

## What the patch changes

[Android 13 connectGatt](https://developer.android.com/reference/android/bluetooth/BluetoothDevice#connectGatt(android.content.Context,%20boolean,%20android.bluetooth.BluetoothGattCallback,%20int)) has no local address argument. In the [reference stack](https://github.com/AOSPA/android_vendor_qcom_opensource_commonsys_system_bt/blob/abb5a8a315630bedbe4d3b1605d7e0170b62f235/stack/btm/btm_ble_bgconn.cc#L404-L465), one Bluetooth connection request normally covers a list of devices and uses one local address type.

When all pending devices are approved, the patch targets one controller directly and selects the public address for that request. The next request starts with the default policy again. There is no global timer or address setting to restore. A mixed queue keeps the standard policy. This can cause a Joy-Con attempt to fail when another accessory connects at the same time.

## Firmware integration required

1. Verify which code sends LE connection requests on the target firmware. Port the change to that code if it differs from the reference.
2. Add a trusted system setting to approve up to two saved controllers. The patch reads the binary adapter setting `JoyConPublicPeers`. Each entry is one address type byte (0 public, 1 random) followed by six bytes in `RawAddress::address` order. Remove the entry on revocation or when the controller is forgotten. No setting means no change. The APK's saved devices are private to the app and do not populate this setting.
3. Confirm both Joy-Cons remember this host before testing ordinary buttons. A matching Bluetooth address alone does not authenticate a device. A nearby observer could see the public address during connection.

## Check on a development computer

Run `bash patches/qualcomm/check.sh` from the repo root. Pass the path to the original `btm_ble_bgconn.cc` as an optional argument to check the exact reference revision and apply the patch to a temporary copy. The test compiles the selection code from the patch with simulated connections. It does not build Android or send Bluetooth commands.

## Before release

Test each side alone and both together with setup closed, then repeat after sleep, a Bluetooth off/on cycle and a restart. Check for actual input and correct player slots. Check simultaneous accessory connections and confirm that only approved controllers use the public address. Revoke approval, repeat the test and verify SYNC still works. No test on the target firmware has passed yet for this patch.
