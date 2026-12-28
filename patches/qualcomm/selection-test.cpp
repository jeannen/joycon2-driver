// This file contains isolated checks of the proposed Bluetooth address selection.
#include <algorithm>
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <map>
#include <cstring>
#include <ostream>
#include <string>
#include <vector>

#if __has_include("scan.inc")
#include "advertise_data_parser.h"
#include "types/raw_address.h"
RawAddress::RawAddress(const uint8_t (&a)[6]) { std::copy_n(a, 6, address); }
#else
struct RawAddress {
  uint8_t address[6]{};
  RawAddress() = default;
  RawAddress(const uint8_t (&a)[6]) { std::copy_n(a, 6, address); }
  bool operator==(const RawAddress& b) const {
    return std::equal(address, address+6, b.address);
  }
  bool operator!=(const RawAddress& b) const { return !(*this == b); }
  bool IsEmpty() const { return *this == kEmpty; }
  static const RawAddress kEmpty, kAny;
  std::string ToString() const;
};
#endif

std::string RawAddress::ToString() const {
    char out[18];
    std::snprintf(out, sizeof(out), "%02x:%02x:%02x:%02x:%02x:%02x",
                  address[0], address[1], address[2], address[3], address[4], address[5]);
    return out;
}
const RawAddress RawAddress::kEmpty{};
const RawAddress RawAddress::kAny({255,255,255,255,255,255});
constexpr uint8_t BLE_ADDR_PUBLIC=0, BLE_ADDR_RANDOM=1, BT_TRANSPORT_LE=2;
constexpr uint8_t l[6]={2,0,0,0,0,1}, r[6]={194,0,0,0,0,2}, other[6]={2,0,0,0,0,3};
#include "joycon_wake.h"

const RawAddress host({8,7,6,5,4,3});
const std::string left = "public,02:00:00:00:00:01";
const std::string right = "static,C2:00:00:00:00:02";
uint64_t now_us = 100;
uint64_t time_get_os_boottime_us() { return now_us; }

std::vector<uint8_t> field(bool isRight) {
  return {0x53,5, 1,0,3,0x7e,5,static_cast<uint8_t>(isRight ? 0x66 : 0x67),
          0x20,0,0,0, 3,4,5,6,7,8};
}

#if __has_include("scan.inc")
struct Controller {
  const RawAddress* get_address() const { return &host; }
};
const Controller* controller_get_interface() {
  static Controller controller;
  return &controller;
}
bool ble_evt_type_is_connectable(uint16_t evt_type) { return evt_type & 1; }
void scan(uint16_t evt_type, uint8_t addr_type, const RawAddress& bda,
          const RawAddress& original_bda, const std::vector<uint8_t>& adv_data) {
  assert(AdvertiseDataParser::IsValid(adv_data));
#include "scan.inc"
}
void scanChecks() {
  joycon_wake().Configure(&left,&right);
  std::vector<uint8_t> ad = {2,1,6,19,0xff};
  auto data = field(true);
  ad.insert(ad.end(),data.begin(),data.end());
  scan(0x12,1,r,r,ad);
  scan(0x13,1,r,l,ad);
  assert(!joycon_wake().Take(r,1,now_us));
  scan(0x13,1,r,r,ad);
  assert(joycon_wake().Take(r,1,now_us));
  std::puts("Passed scan hook with reference parser and address type");
}
#endif

void signal(bool isRight, const std::vector<uint8_t>& data) {
  joycon_wake().Observe(isRight ? r : l, isRight, &host, data.data(), data.size(), now_us);
}

struct BackgroundConnection {
  RawAddress address;
  uint8_t addr_type = 0;
  bool in_controller_wl = true;
  uint8_t addr_type_in_wl = addr_type;
  bool pending_removal = false;
  bool connected = false;  // Fake ACL state for the host test only.
};
std::map<int,BackgroundConnection> background_connections;
bool BTM_IsAclConnectionUp(const RawAddress& peer, int) {
  for (auto& e : background_connections)
    if (e.second.address == peer) return e.second.connected;
  return false;
}

struct Request {
  uint8_t policy, local, remote;
  RawAddress address;
};
Request choose(RawAddress rem_bd_addr, uint8_t own_addr_type, uint8_t peer_addr_type) {
#include "selection.inc"
  return {filter_policy, own_addr_type, peer_addr_type, target};
}
void wakeChecks() {
  auto& policy = joycon_wake();
  policy.Configure(&left, &right);
  assert(!policy.Take(l,0,now_us));
  for (size_t i=0; i<18; ++i) {
    auto part = field(false);
    part.resize(i);
    signal(false, part);
    assert(!policy.Take(l,0,now_us));
  }
  for (int i : {0,1,2,3,4,5,6,7,8,12,13,14,15,16,17}) {
    auto malformed = field(false);
    malformed[i] ^= 1;
    signal(false, malformed);
    assert(!policy.Take(l,0,now_us));
  }
  auto sync = field(false);
  std::fill(sync.begin()+12,sync.end(),0);
  signal(false,field(false));
  signal(false,sync);
  assert(!policy.Take(l,0,now_us));
  signal(false,field(false));
  signal(false,field(true));
  assert(!policy.Take(l,0,now_us));
  signal(false,field(false));
  signal(true,field(true));
  assert(!policy.Take(l,1,now_us));
  assert(!policy.Take(other,0,now_us));
  assert(policy.Take(r,1,now_us+2999999));
  assert(!policy.Take(r,1,now_us+2999999));
  assert(!policy.Take(l,0,now_us+3000000));
  signal(false,field(false));
  assert(!policy.Take(l,0,now_us-1));
  signal(false,field(false));
  policy.Configure(&left,&right);
  assert(!policy.Take(l,0,now_us));
  const std::string bad = "public,00:00:00:00:00:00";
  policy.Configure(&bad, &right);
  assert(!policy.Approved(RawAddress::kEmpty,0));
  const std::string any = "public,FF:FF:FF:FF:FF:FF";
  policy.Configure(&any, nullptr);
  assert(!policy.Approved(RawAddress::kAny,0));
  const std::string rotating = "static,02:00:00:00:00:01";
  policy.Configure(&rotating,nullptr);
  assert(!policy.Approved(l,1));
  policy.Configure(&left,&left);
  assert(!policy.Approved(l,0));
  std::puts("Passed host, product, SYNC, expiry, fresh retry, one use and restart checks");
}

int main() {
#if __has_include("scan.inc")
  scanChecks();
#endif
  wakeChecks();
  int cases=0;
  for (uint8_t local : {1,3}) for (int mode=0; mode<7; mode++)
  for (int ls=0; ls<6; ls++) for (int rs=0; rs<6; rs++)
  for (int accessory=0; accessory<3; accessory++) for (int first=0; first<2; first++) {
    const std::string bad = "invalid";
    joycon_wake().Configure(mode==1 || mode==3 || mode==5 ? &left : mode==4 ? &bad : nullptr,
                             mode==2 || mode==3 || mode==5 ? &right : mode==4 ? &bad : nullptr);
    if (mode != 5) {
      signal(false,field(false));
      signal(true,field(true));
    }
    if (mode == 6) {
      joycon_wake().Configure(&left,&right);
      signal(false,field(false));
      signal(true,field(true));
      joycon_wake().Configure(nullptr,nullptr);
    }
    background_connections.clear();
    if (ls) background_connections[1]={l,0,ls!=2,0,ls==3,ls==4};
    if (rs) background_connections[2]={r,1,rs!=2,1,rs==3,rs==4};
    if (ls==5) background_connections[1].addr_type_in_wl=1;
    if (rs==5) background_connections[2].addr_type_in_wl=0;
    if (accessory) background_connections[3]={other,0,true,0,false,accessory==2};
    auto out=choose(first ? r : l,local,2);
    bool leftOK=ls==0 || ls==3 || ls==4 || (ls==1 && (mode==1 || mode==3));
    bool rightOK=rs==0 || rs==3 || rs==4 || (rs==1 && (mode==2 || mode==3));
    if (accessory!=1 && leftOK && rightOK && (first ? rs : ls)==1) {
      assert(out.policy==0 && out.local==0 && out.remote==first);
      assert(out.address==RawAddress(first ? r : l));
      // The same wake can never be used a second time.
      out=choose(first ? r : l,local,2);
    }
    assert(out.policy==1 && out.local==local && out.remote==2 && out.address.IsEmpty());
    cases++;
  }
  std::printf("Passed %d selection cases including mixed queues\n",cases);
}
