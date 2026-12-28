// This file contains a host test substitute for the Bluetooth HAL call signatures.
#pragma once
#include <memory>
#include <string>
#include <vector>

// =============================================================================
//                           MAC TEST INTERFACES
// =============================================================================
namespace android {
template<class T> struct sp : std::shared_ptr<T> {
    using std::shared_ptr<T>::shared_ptr;
    template<class U> sp(const std::shared_ptr<U>& other) : std::shared_ptr<T>(other) {}
    template<class... Args> static sp<T> make(Args&&... args) {
        return std::make_shared<T>(std::forward<Args>(args)...);
    }
};
namespace hardware {
template<class T> using Return = T;
template<class T> using hidl_vec = std::vector<T>;
struct hidl_death_recipient {};
struct hidl_handle {};
using hidl_string = std::string;
namespace bluetooth {
using Buffer = std::vector<uint8_t>;
namespace V1_0 {
enum class Status { SUCCESS };
struct IBluetoothHciCallbacks {
    virtual ~IBluetoothHciCallbacks() = default;
    virtual void initializationComplete(Status) = 0;
    virtual void hciEventReceived(const Buffer&) = 0;
    virtual void aclDataReceived(const Buffer&) = 0;
    virtual void scoDataReceived(const Buffer&) = 0;
    virtual bool linkToDeath(const sp<hidl_death_recipient>&,uint64_t) = 0;
    virtual bool unlinkToDeath(const sp<hidl_death_recipient>&) = 0;
};
}
namespace V1_1 {
struct IBluetoothHciCallbacks : V1_0::IBluetoothHciCallbacks {
    virtual void isoDataReceived(const Buffer&) = 0;
};
struct IBluetoothHci {
    virtual ~IBluetoothHci() = default;
    virtual void initialize_1_1(const sp<IBluetoothHciCallbacks>&) = 0;
    virtual void initialize(const sp<V1_0::IBluetoothHciCallbacks>&) = 0;
    virtual void sendHciCommand(const Buffer&) = 0;
    virtual void sendAclData(const Buffer&) = 0;
    virtual void sendScoData(const Buffer&) = 0;
    virtual void sendIsoData(const Buffer&) = 0;
    virtual void debug(const hidl_handle&,const hidl_vec<hidl_string>&) = 0;
    virtual void close() = 0;
};
}
}
}
}
