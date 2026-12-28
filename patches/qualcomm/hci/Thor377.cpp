// Device-specific ODM implementation for the Thor 377 Bluetooth 1.1 service.
#include <android/log.h>
#include <dlfcn.h>
#include "Approved.h"
#include "JoyConHci.cpp"
using Hci = joycon::v11::IBluetoothHci;
extern "C" __attribute__((visibility("default"))) Hci* HIDL_FETCH_IBluetoothHci(const char* name) {
    if (!name || strcmp(name,"default")!=0) return nullptr;
    FILE* config=fopen("/data/local/JoyConWake377/peers","re");
    if (!config) return nullptr;
    joycon::Pair saved{};
    const bool ok=joycon::approved(config,saved);
    fclose(config);
    if (!ok) return nullptr;
    // Only use the unmodified vendor implementation on this device.
    void* module=dlopen("/vendor/lib64/hw/android.hardware.bluetooth@1.1-impl-qti.so",RTLD_NOW|RTLD_LOCAL);
    if (!module) return nullptr;
    auto create=reinterpret_cast<Hci* (*)(const char*)>(dlsym(module,"HIDL_FETCH_IBluetoothHci"));
    if (!create || create==HIDL_FETCH_IBluetoothHci) return nullptr;
    android::sp<Hci> original=create(name);
    if (!original) return nullptr;
    __android_log_write(4,"JoyConWake","Thor 377 driver ready");
    return new joycon::Radio(original,saved);
}
