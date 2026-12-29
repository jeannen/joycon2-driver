# Button wake on Thor 377

The [optional Thor setup](../../../docs/player-guide.md#thor-setup) loads this component when the Bluetooth service starts on the supported firmware. Normal Android Bluetooth remains available. The component calls the original vendor driver. The APK contains the adapter, not the vendor libraries.

## How it works

A device build must pass its Bluetooth HCI 1.1 backend and a locally approved set of three addresses to `makeJoyConHci`. The set consists of the radio plus one left and one right Joy-Con. Each controller has a Bluetooth address type. Use the radio's byte order. Keep real values out of source control. There is no automatic enrollment.

An ordinary wake must name the saved host. A matching extended connection request within three seconds can use the public address. Android can cancel this request to add the second Joy-Con. A confirmed cancellation lets the radio retry within the original window. When one Joy-Con connects, the other keeps its remaining time. The original packet stays intact. Android's global address setting stays in place. A nearby observer can see the public address during a successful match. A Bluetooth address can be imitated, so the filter does not authenticate a controller.

For connections through the controller's filter accept list, every queued device must have a fresh matching wake. An unknown entry or a failed update stops this path until a successful list clear or radio reset. This can require SYNC even after another accessory disconnects. Direct connections name their target separately. HCI 1.0 and legacy connection commands pass through unchanged.

## Mac tests

From this folder run the following commands with Clang.

```sh
work=$(mktemp -d)
clang++ -Wall -Wextra -Werror -std=c++17 -O1 -g -fsanitize=address,undefined test.cpp -o "$work/test"
"$work/test"
```

## Build the Android component

The tested Mac toolchain uses Homebrew LLVM 21.1.8 and Android build tools 35.0.0. Set `LLVM_HOME` to the LLVM prefix if different from the default in [build.sh](build.sh). Set `ANDROID_HOME` to the Android SDK.

- Set `THOR_HIDL_DIR` to the directory containing the generated `android/hardware/bluetooth` headers. Put the corresponding Thor arm64 link libraries in its `libs/` directory. See the final linker invocation in [build.sh](build.sh) for filenames.
- Set `THOR_VNDK_INCLUDE` to the VNDK 33 `arm64/include` directory.
- From the repository root run `bash build.sh`. The build stops if the component differs from the tested binary.

Generate the Bluetooth 1.0 and 1.1 C++ headers with the [Android 13 generator](https://android.googlesource.com/platform/prebuilts/build-tools/+/7f3afbad863222c9e3a5a04ef7efb3d6ab7235ca/) using [hardware interfaces](https://android.googlesource.com/platform/hardware/interfaces/+/fa455d80b5bf143ad2715dcc4cae284af72fe779/bluetooth/) and [libhidl](https://android.googlesource.com/platform/system/libhidl/+/101ff74a9b44b34a270ab9f9d4171aa2504cb8f9/transport/). Compile JoyConHci.cpp for aarch64-linux-android33 with the [VNDK 33 headers](https://android.googlesource.com/platform/prebuilts/vndk/v33/+/d79ad875113d34c9665a65b8a33dcf7a4fb7dcf1/arm64/include/). Check the shared library with undefined symbols disallowed against the device's android.hardware.bluetooth@1.1, libhidlbase, libutils, libc++ and libc. Do not distribute the device libraries.

## Thor 377 results, December 28, 2026

With Android Bluetooth on, we recorded the sequence from radio reset through A, ↑ and both together. Both Joy-Cons targeted the address the radio reported. The stock stack requested a random address on all ten attempts, including two cancelled attempts. The first replay selected the public address on eight. After the cancellation and regrouping fix, the Mac replay selected it on all ten. These are address decisions, not ten successful connections. See [Bluetooth Core, HCI §7.8.13](https://www.bluetooth.com/wp-content/uploads/Files/Specification/HTML/Core-54/out/en/host-controller-interface/host-controller-interface-functional-specification.html) for the cancellation sequence.

In a separate hardware trial Android Bluetooth was off. A temporary client called the adapter with the real HCI 1.1 backend and the two identities from the earlier check. It requested a random address through the filter accept list. A on the right, then ↑ on the left, each yielded 32 input reports before the test ended that link. We tested one side at a time. Android Bluetooth came back on, the original driver registered, and the test process and file were gone. No Bluetooth crashes were reported.

## Shared installer test

On a Thor running build 377, the installer retained the previous startup task. Both restarts loaded the adapter, restored the original file view and returned Bluetooth to On. On the first boot, both controllers sent input through SYNC. Skip kept both connected. Motion and automatic reconnect could be switched independently. Pair both enabled reconnect. The input tester showed both gyros.

On the second boot, before opening the driver, A on the right and ↑ on the left delivered input from both sides within 2.3 seconds of the first wake. Both joined Player 1. Android reported zero Bluetooth crashes after each restart. We did not test a second Bluetooth accessory during this run.

## Removal

Use [Remove setup or Restore previous setup](../../../docs/player-guide.md#remove-setup). The host tests exercise removal and restoration in a temporary directory. We verified the backup on the Thor and left the upgrade installed. The installer keeps the addresses on the device. Remove setup before uninstalling the driver. Uninstall alone leaves the previous group permissions in place until the next boot, so a new app assigned the same Android ID may be able to read those addresses.
