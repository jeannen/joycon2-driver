// This file contains synthetic Bluetooth commands and radio events for the Mac tests.
#include "JoyConWake.h"
#include <cassert>
#include <cstdio>
#include <random>
#include <vector>

using namespace joycon;
using Bytes = std::vector<uint8_t>;
constexpr Pair pair1{{9,8,7,6,5,4},{0,{1,2,3,4,5,6}},{1,{6,5,4,3,2,0xc1}}};
constexpr Peer other{0,{9,8,7,6,5,1}};

// =============================================================================
//                            TEST RADIO
// =============================================================================

struct Test {
    Wake wake{pair1};
    uint64_t ms = 100;
    bool request(const Bytes& b) { return wake.usePublicAddress(b.data(),b.size(),ms); }
    void event(const Bytes& b) { wake.observe(b.data(),b.size(),ms); }
    void update(uint8_t op, Peer p = {}, uint8_t status = 0) {
        Bytes cmd{op,0x20,0};
        if (op != 0x10) {
            cmd[2] = 7;
            cmd.push_back(p.type);
            cmd.insert(cmd.end(),p.address.begin(),p.address.end());
        }
        assert(!request(cmd));
        event({14,4,1,op,0x20,status});
    }
};

Bytes connect(const Peer* peer = nullptr) {
    Bytes cmd(29);
    cmd[0]=0x43; cmd[1]=0x20; cmd[2]=26; cmd[3]=peer ? 0 : 1; cmd[4]=1; cmd[12]=1;
    if (peer) {
        cmd[5] = peer->type;
        std::copy(peer->address.begin(),peer->address.end(),cmd.begin()+6);
    }
    cmd[13]=16; cmd[15]=16; cmd[17]=12; cmd[19]=24; cmd[23]=200;
    return cmd;
}

Bytes report(Peer peer, bool extended = true, Address target = pair1.host) {
    Bytes b{0x3e,0,uint8_t(extended ? 13 : 2),1};
    if (extended) b.insert(b.end(),{0x13,0});
    else b.push_back(0);
    b.push_back(peer.type);
    b.insert(b.end(),peer.address.begin(),peer.address.end());
    if (extended) b.insert(b.end(),14,0);
    b.insert(b.end(),{23,2,1,6,19,0xff,0x53,5,1,0,3,0x7e,5,
                      uint8_t(peer == pair1.left ? 0x67 : 0x66),0x20,0,0,0});
    b.insert(b.end(), target.begin(),target.end());
    if (!extended) b.push_back(0xcd);
    b[1] = b.size()-2;
    return b;
}

// =============================================================================
//                          ADDRESS SELECTION
// =============================================================================

int main() {
    const auto& l = pair1.left;
    const auto& r = pair1.right;
    for (const auto& p : {l,r}) for (bool extended : {false,true}) {
        const auto adv = report(p,extended);
        const auto direct = connect(&p);
        Test t;
        assert(!t.request(direct));
        t.event(adv);
        assert(!t.request(connect(&other)));
        assert(!t.request(connect()));
        assert(t.request(direct));
        assert(!t.request(direct));
        t.event(adv);
        t.event(report(p,extended,{}));
        assert(!t.request(direct));
        t.event(report(p,extended,other.address));
        assert(!t.request(direct));
        t.event(adv);
        t.ms+=3000;
        assert(!t.request(direct));
        t.event(adv);
        t.ms+=2999;
        assert(t.request(direct));
        t.event(adv);
        --t.ms;
        assert(!t.request(direct));
        for (size_t n=0;n<adv.size();++n) {
            Test cut;
            Bytes shortAdv(adv.begin(),adv.begin()+n);
            if(n>=2) shortAdv[1]=n-2;
            cut.event(shortAdv);
            assert(!cut.request(direct));
        }
        for (size_t n=0;n<direct.size();++n) {
            Test cut;
            cut.event(adv);
            Bytes shortCmd(direct.begin(),direct.begin()+n);
            if (n>=3) shortCmd[2]=n-3;
            assert(!cut.request(shortCmd));
        }
        for (int offset : {3,4,5,6,7,8,9,10,11,12}) {
            Test changed;
            changed.event(adv);
            auto alt = direct;
            alt[offset] ^= 1;
            assert(!changed.request(alt));
        }
        for (int offset : {4, 8, int(adv.size())-(extended ? 11 : 12)}) {
            Test changed;
            auto alt = adv;
            alt[offset] ^= 1;
            changed.event(alt);
            assert(!changed.request(direct));
        }
    }
    std::puts("Passed both sides, legacy and extended reports, SYNC, other host, expiry and truncation.");
    Test t;
    t.update(0x10);
    t.update(0x11,l);
    t.event(report(l));
    const auto original = connect();
    auto expected = original;
    expected[4] = 0;
    Bytes replacement;
    assert(t.wake.prepare(original, replacement, t.ms));
    assert(replacement == expected && original == connect());
    assert(!t.request(connect()));
    t.update(0x11,r);
    t.event(report(r));
    assert(!t.request(connect()));
    t.event(report(l));
    assert(t.request(connect()));
    t.update(0x12,l);
    t.event(report(r));
    assert(t.request(connect()));
    t.event(report(r));
    t.update(0x11,other);
    t.event(report(r));
    replacement.clear();
    assert(!t.wake.prepare(original,replacement,t.ms));
    assert(replacement.empty() && original == connect());
    t.update(0x10);
    t.update(0x11,r,1);
    t.event(report(r));
    assert(!t.request(connect()));
    assert(!t.request({3,12,0}));
    t.event({14,4,1,3,12,0});
    t.update(0x11,r);
    assert(!t.request(connect()));
    t.event(report(r));
    assert(t.request(connect()));
    t.event(report(r));
    assert(!t.request({0x10,0x20,0}));
    assert(!t.request(connect()));
    t.event({14,4,1,0x11,0x20,0});
    assert(!t.request(connect()));
    Test duplicate;
    duplicate.wake=Wake({pair1.host,l,l});
    duplicate.event(report(l));
    assert(!duplicate.request(connect(&l)));
    std::puts("Passed filter lists, simultaneous wakes, failure, reset, pending and duplicate identities.");
    // On Thor 377, a second wake cancels the first request. Android then asks
    // for both, connects one and immediately requests the remaining side.
    for (auto first : {l,r}) {
        const Peer second = first == l ? r : l;
        Test both;
        both.update(0x10);
        both.event(report(first));
        both.event(report(second));
        both.update(0x11,first);
        assert(both.request(connect()));
        assert(!both.request({0x0e,0x20,0}));
        both.event({14,4,1,14,32,0});
        Bytes result(33);
        result[0]=62; result[1]=31; result[2]=10; result[3]=2;
        both.event(result);
        both.update(0x11,second);
        both.ms+=3;
        assert(both.request(connect()));
        both.event(report(first)); // The radio can repeat the winner's advertisement in flight.
        result[3]=0;
        result[7]=first.type;
        std::copy(first.address.begin(),first.address.end(),result.begin()+8);
        both.event(result);
        both.update(0x12,first);
        both.ms+=15;
        assert(both.request(connect()));
        assert(!both.request(connect(&first)));
    }
    for (int mode=0;mode<3;++mode) {
        Test cancelled;
        cancelled.update(0x10);
        cancelled.update(0x11,r);
        cancelled.event(report(r));
        assert(cancelled.request(connect()));
        assert(!cancelled.request({0x0e,0x20,0}));
        if (mode==0) cancelled.ms+=3000;
        if (mode==1) cancelled.event(report(r,true,{}));
        cancelled.event({14,4,1,14,32,uint8_t(mode==2)});
        Bytes result(33);
        result[0]=62; result[1]=31; result[2]=10; result[3]=2;
        cancelled.event(result);
        assert(!cancelled.request(connect()));
    }
    std::puts("Passed cancelled and regrouped connections in both orders.");
    std::mt19937 rand(42);
    for (int i=0; i<100000; ++i) {
        auto b=report(i%2 ? l : r,i%3);
        b.resize(rand()%260);
        if(b.size()>1) b[1]=b.size()-2;
        if(b.size()>2) b[2+rand()%(b.size()-2)]=rand();
        t.event(b);
        assert(!t.request(b));
        // Exercise the connection parser with inconsistent PHYs, lengths and targets.
        auto cmd = connect(&l);
        cmd.resize(3 + rand()%74);
        cmd[2] = cmd.size()-3;
        if (cmd.size()>3) cmd[3+rand()%(cmd.size()-3)] ^= 1u << (rand()%8);
        Test variation;
        variation.event(report(l));
        Bytes proposed;
        if (variation.wake.prepare(cmd,proposed,variation.ms)) {
            assert(cmd.size()>=29 && cmd[3]==0 && cmd[4]==1);
            assert(cmd[5]==l.type && std::equal(l.address.begin(),l.address.end(),cmd.begin()+6));
            cmd[4]=0;
            assert(proposed==cmd);
        }
    }
    std::puts("Completed 100000 deterministic malformed-input trials.");
}
