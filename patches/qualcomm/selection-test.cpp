// This file contains isolated checks of the proposed Bluetooth address selection.
#include <algorithm>
#include <cassert>
#include <cstdint>
#include <cstdio>
#include <map>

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
};
const RawAddress RawAddress::kEmpty{};
const RawAddress RawAddress::kAny({255,255,255,255,255,255});
#include <cstring>
#include <vector>
#include <string>
constexpr uint8_t BLE_ADDR_PUBLIC=0, BLE_ADDR_RANDOM=1, BT_TRANSPORT_LE=2;
constexpr uint8_t l[6]={2,0,0,0,0,1}, r[6]={194,0,0,0,0,2}, other[6]={2,0,0,0,0,3};
std::vector<uint8_t> config;
bool btif_config_get_bin(std::string section, std::string key, uint8_t* out, size_t* len) {
  assert(section=="Adapter" && key=="JoyConPublicPeers");
  if (config.empty() || config.size()>*len) return false;
  std::copy(config.begin(),config.end(),out);
  *len=config.size();
  return true;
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
int main() {
  // Even a matching configuration must not target a sentinel or identity type.
  for (RawAddress addr : {RawAddress::kEmpty, RawAddress::kAny, RawAddress(l)}) {
    uint8_t type = addr == RawAddress(l) ? 2 : 0;
    config = {type};
    config.insert(config.end(), addr.address, addr.address + 6);
    background_connections[1] = {addr, type, true, type, false, false};
    auto out = choose(addr, 3, 2);
    assert(out.policy == 1 && out.local == 3 && out.remote == 2 && out.address.IsEmpty());
  }
  int cases=0;
  for (uint8_t local : {1,3}) for (int mode=0; mode<7; mode++)
  for (int ls=0; ls<6; ls++) for (int rs=0; rs<6; rs++)
  for (int accessory=0; accessory<3; accessory++) for (int first=0; first<2; first++) {
    config={0,2,0,0,0,0,1,1,194,0,0,0,0,2};
    if (mode==0) config.clear();
    if (mode==1) config.resize(7);
    if (mode==2) config.erase(config.begin(),config.begin()+7);
    if (mode==4) config.resize(13);
    if (mode==5) config.resize(15);
    if (mode==6) { config[0]=1; config[7]=0; }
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
      config.clear();
      out=choose(first ? r : l,local,2);
    }
    assert(out.policy==1 && out.local==local && out.remote==2 && out.address.IsEmpty());
    cases++;
  }
  std::printf("Passed %d selection cases including policy removal\n",cases);
}
