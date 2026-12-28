// This file contains a Mac-only call-through test with a fake controller and Android client.
#include "JoyConHci.cpp"
#include <cassert>
#include <cstdio>
using namespace joycon;

// =============================================================================
//                         IN-MEMORY ENDPOINTS
// =============================================================================
struct Backend : v11::IBluetoothHci {
    sp<v11::IBluetoothHciCallbacks> events;
    Packet command, acl, sco, iso;
    int closed=0, legacy=0;
    void initialize_1_1(const sp<v11::IBluetoothHciCallbacks>& cb) override {events=cb;}
    void initialize(const sp<v10::IBluetoothHciCallbacks>&) override {legacy++;}
    void sendHciCommand(const Packet& p) override {command=p;}
    void sendAclData(const Packet& p) override {acl=p;}
    void sendScoData(const Packet& p) override {sco=p;}
    void sendIsoData(const Packet& p) override {iso=p;}
    void debug(const android::hardware::hidl_handle&,const android::hardware::hidl_vec<std::string>&) override {}
    void close() override {closed++;events.reset();}
};
struct Client : v11::IBluetoothHciCallbacks {
    Packet event, acl, sco, iso;
    bool ready=false;
    void initializationComplete(v10::Status) override {ready=true;}
    void hciEventReceived(const Packet& p) override {event=p;}
    void aclDataReceived(const Packet& p) override {acl=p;}
    void scoDataReceived(const Packet& p) override {sco=p;}
    void isoDataReceived(const Packet& p) override {iso=p;}
    bool linkToDeath(const Death&,uint64_t n) override {return n==9;}
    bool unlinkToDeath(const Death&) override {return true;}
};

// =============================================================================
//                           FORWARDING TEST
// =============================================================================
int main() {
    constexpr Pair pair{{3,4,5,6,7,8},{0,{1,2,3,4,5,6}},{0,{9,8,7,4,5,3}}};
    assert(!makeJoyConHci(nullptr,pair));
    auto hw=sp<Backend>::make();
    auto radio=makeJoyConHci(hw,pair);
    auto client=sp<Client>::make();
    radio->initialize_1_1(client);
    auto first=hw->events;
    first->initializationComplete(v10::Status::SUCCESS);
    assert(client->ready && first->linkToDeath(nullptr,9) && first->unlinkToDeath(nullptr));
    Packet adv{62,35,2,1,0,0,9,8,7,4,5,3,23,2,1,6,19,255,83,5,1,0,3,126,5,102,32,0,0,0,3,4,5,6,7,8,201};
    const Packet request{67,32,26,1,1,0,0,0,0,0,0,0,1,16,0,16,0,12,0,24,0,0,0,200,0,0,0,0,0};
    Packet expected=request;
    expected[4]=0;
    auto setup=[&](){
        radio->sendHciCommand({16,32,0});
        hw->events->hciEventReceived({14,4,1,16,32,0});
        radio->sendHciCommand({17,32,7,0,9,8,7,4,5,3});
        hw->events->hciEventReceived({14,4,1,17,32,0});
    };
    setup();
    first->hciEventReceived(adv);
    assert(client->event==adv);
    radio->sendHciCommand(request);
    assert(hw->command==expected && request[4]==1);
    radio->sendHciCommand(request);
    assert(hw->command==request);
    radio->sendAclData({1}); radio->sendScoData({2}); radio->sendIsoData({3});
    first->aclDataReceived({4}); first->scoDataReceived({5}); first->isoDataReceived({6});
    assert(hw->acl==Packet{1} && hw->sco==Packet{2} && hw->iso==Packet{3});
    assert(client->acl==Packet{4} && client->sco==Packet{5} && client->iso==Packet{6});
    radio->close();
    assert(hw->closed==1);
    radio->initialize_1_1(client);
    setup();
    first->hciEventReceived(adv);
    radio->sendHciCommand(request);
    assert(hw->command==request);
    hw->events->hciEventReceived(adv);
    radio->sendHciCommand(request);
    assert(hw->command==expected);
    radio->initialize(client);
    radio->sendHciCommand(request);
    assert(hw->legacy==1 && hw->command==request);
    puts("Passed simulated Android calls, event delivery, one-byte change, retries, data channels, close, stale callbacks and legacy fallback.");
}
