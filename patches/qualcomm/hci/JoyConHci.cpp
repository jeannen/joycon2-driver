// This file contains the Android Bluetooth HCI 1.1 adapter for Joy-Con button wake.
#include "JoyConWake.h"
#include <android/hardware/bluetooth/1.1/IBluetoothHci.h>
#include <memory>
#include <mutex>
#include <time.h>

namespace joycon {
namespace v10 = android::hardware::bluetooth::V1_0;
namespace v11 = android::hardware::bluetooth::V1_1;
using android::sp;
using android::hardware::Return;
using android::hardware::hidl_death_recipient;
using Packet = android::hardware::hidl_vec<uint8_t>;
using Death = sp<hidl_death_recipient>;

// =============================================================================
//                             RADIO SESSION
// =============================================================================

struct Session {
    explicit Session(Pair pair) : wake(pair) {}
    std::mutex lock;
    Wake wake;

    static uint64_t now() {
        timespec ts{};
        if (clock_gettime(CLOCK_BOOTTIME, &ts)) return 0;
        return uint64_t(ts.tv_sec) * 1000 + ts.tv_nsec / 1000000;
    }
    bool process(const Packet& packet, Packet* replacement) {
        std::lock_guard<std::mutex> guard(lock);
        const auto ms = now();
        if (!ms) {
            wake = Wake({});
            return false;
        }
        if (replacement) return wake.prepare(packet,*replacement,ms);
        wake.observe(packet.data(),packet.size(),ms);
        return false;
    }
};

// Keep the original death notification and forward every event unchanged.
class Events final : public v11::IBluetoothHciCallbacks {
    sp<v11::IBluetoothHciCallbacks> client;
    std::shared_ptr<Session> session;
  public:
    Events(const sp<v11::IBluetoothHciCallbacks>& cb, std::shared_ptr<Session> state)
        : client(cb), session(std::move(state)) {}
    Return<void> hciEventReceived(const Packet& packet) override {
        session->process(packet,nullptr);
        return client->hciEventReceived(packet);
    }
    Return<void> initializationComplete(v10::Status status) override {
        return client->initializationComplete(status);
    }
    Return<void> aclDataReceived(const Packet& p) override { return client->aclDataReceived(p); }
    Return<void> scoDataReceived(const Packet& p) override { return client->scoDataReceived(p); }
    Return<void> isoDataReceived(const Packet& p) override { return client->isoDataReceived(p); }
    Return<bool> linkToDeath(const Death& d, uint64_t c) override { return client->linkToDeath(d,c); }
    Return<bool> unlinkToDeath(const Death& d) override { return client->unlinkToDeath(d); }
};

// =============================================================================
//                           ANDROID INTERFACE
// =============================================================================

class Radio final : public v11::IBluetoothHci {
    sp<v11::IBluetoothHci> backend;
    const Pair pair;
    std::shared_ptr<Session> session;
  public:
    Radio(const sp<v11::IBluetoothHci>& hardware, Pair saved) : backend(hardware), pair(saved) {}
    Return<void> initialize_1_1(const sp<v11::IBluetoothHciCallbacks>& cb) override {
        auto state = std::make_shared<Session>(pair);
        std::atomic_store(&session,state);
        if (!cb) return backend->initialize_1_1(cb);
        auto events = sp<Events>::make(cb,state);
        return backend->initialize_1_1(events);
    }
    Return<void> initialize(const sp<v10::IBluetoothHciCallbacks>& cb) override {
        std::atomic_store(&session,std::shared_ptr<Session>{});
        return backend->initialize(cb);
    }
    Return<void> sendHciCommand(const Packet& packet) override {
        auto state = std::atomic_load(&session);
        Packet request;
        if (!state || !state->process(packet,&request)) return backend->sendHciCommand(packet);
        return backend->sendHciCommand(request);
    }
    Return<void> sendAclData(const Packet& p) override { return backend->sendAclData(p); }
    Return<void> sendScoData(const Packet& p) override { return backend->sendScoData(p); }
    Return<void> sendIsoData(const Packet& p) override { return backend->sendIsoData(p); }
    Return<void> debug(const android::hardware::hidl_handle& fd,
                       const android::hardware::hidl_vec<android::hardware::hidl_string>& args) override {
        return backend->debug(fd,args);
    }
    Return<void> close() override {
        std::atomic_store(&session,std::shared_ptr<Session>{});
        return backend->close();
    }
};

// The device build supplies its own backend and locally approved controller addresses.
sp<v11::IBluetoothHci> makeJoyConHci(const sp<v11::IBluetoothHci>& hardware, Pair saved) {
    if (!hardware) return nullptr;
    return sp<Radio>::make(hardware,saved);
}
} // namespace joycon
