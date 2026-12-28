// This file contains the Bluetooth address decision for saved Joy-Con 2 controllers.
#pragma once

#include <algorithm>
#include <array>
#include <cstdint>
#include <cstring>

namespace joycon {

// =============================================================================
//                           CONNECTION REQUESTS
// =============================================================================

// All addresses use the byte order of the HCI packet, least significant byte first.
using Address = std::array<uint8_t, 6>;
struct Peer {
    uint8_t type;
    Address address;
    bool operator==(const Peer& other) const {
        return type == other.type && address == other.address;
    }
};
struct Pair {
    Address host;
    Peer left;
    Peer right;
};

class Wake {
  public:
    explicit Wake(Pair pair) : pair_(pair) {
        enabled_ = valid(pair.host) && validPeer(pair.left) && validPeer(pair.right)
            && pair.left.address != pair.right.address
            && pair.left.address != pair.host && pair.right.address != pair.host;
    }

    // The caller serializes both directions. Never change the stack's packet.
    template <class Packet>
    bool prepare(const Packet& cmd, Packet& replacement, uint64_t ms) {
        if (!usePublicAddress(cmd.data(), cmd.size(), ms)) return false;
        replacement = cmd;
        replacement[4] = 0; // Own_Address_Type = public for this one extended request.
        return true;
    }

    bool usePublicAddress(const uint8_t* cmd, size_t size, uint64_t ms) {
        if (!enabled_) return false;
        if (size < 3 || cmd[2] != size - 3) {
            reset();
            return false;
        }
        const auto opcode = word(cmd);
        if (opcode == create) {
            inFlight_ = 0;
            cancelConfirmed_ = false;
        }
        if (changesList(opcode)) {
            beginUpdate(opcode, cmd + 3, size - 3);
            return false;
        }
        if (opcode != create || pending_ || size < 13 || cmd[4] != 1) return false;
        // LE Extended Create Connection v1 has 16 bytes per selected PHY.
        const unsigned phys = cmd[12];
        if (!phys || phys > 7 || size != 13u + 16u * __builtin_popcount(phys)) return false;
        if (cmd[3] == 0) {
            const int index = side(readPeer(cmd + 5));
            return index >= 0 && consume(1u << index, ms);
        }
        if (cmd[3] != 1 || !known_ || !members_) return false;
        return consume(members_, ms);
    }

    void observe(const uint8_t* event, size_t size, uint64_t ms) {
        if (!enabled_) return;
        if (size < 2 || event[1] != size - 2) {
            reset();
            return;
        }
        if (event[0] == 0x10) reset(); // Hardware error
        if (event[0] == 0x0e && size >= 5) {
            const auto opcode = word(event + 3);
            if (changesList(opcode)) finishUpdate(opcode, size == 6 && event[5] == 0);
            if (opcode == 0x200e) cancelConfirmed_ = size == 6 && event[5] == 0;
        }
        if (event[0] == 0x0f && size == 6 && changesList(word(event + 4))) reset();
        if (event[0] != 0x3e || size < 4) return;
        if ((event[2] == 10 && size == 33) || (event[2] == 1 && size == 21)) {
            finishConnection(event);
        }
        if (event[2] == 2 || event[2] == 13) {
            if (!reports(event + 4, size - 4, event[3], event[2] == 13, ms)) armed_ = inFlight_ = 0;
        }
    }

  private:
    static constexpr uint16_t resetRadio = 0x0c03, clear = 0x2010, add = 0x2011,
                              remove = 0x2012, create = 0x2043;
    Pair pair_;
    bool enabled_ = false;
    bool known_ = false;
    unsigned members_ = 0;
    uint16_t pending_ = 0;
    int changing_ = -1;
    unsigned armed_ = 0;
    unsigned inFlight_ = 0;
    bool cancelConfirmed_ = false;
    uint64_t seen_[2]{};

    static uint16_t word(const uint8_t* p) { return p[0] | (p[1] << 8); }
    static Peer readPeer(const uint8_t* bytes) {
        Peer peer{bytes[0], {}};
        std::memcpy(peer.address.data(), bytes + 1, 6);
        return peer;
    }
    static bool valid(const Address& a) {
        return a != Address{} && a != Address{255,255,255,255,255,255}
            && a != Address{0,0,0,0,0,2}; // Android's placeholder, in radio order.
    }
    static bool validPeer(const Peer& p) {
        return valid(p.address) && (p.type == 0 ||
            (p.type == 1 && (p.address[5] & 0xc0) == 0xc0));
    }
    int side(const Peer& p) const {
        if (p == pair_.left) return 0;
        if (p == pair_.right) return 1;
        return -1;
    }
    bool consume(unsigned mask, uint64_t ms) {
        if ((armed_ & mask) != mask) return false;
        for (unsigned i = 0; i < 2; ++i) {
            if ((mask & (1u << i)) && (ms < seen_[i] || ms - seen_[i] >= 3000)) return false;
        }
        armed_ &= ~mask;
        inFlight_ = mask;
        return true;
    }
    void finishConnection(const uint8_t* event) {
        // A cancelled request consumed no wake. A successful one used only the
        // selected half. Neither event extends the original three-second window.
        if (event[3] == 0 && event[6] != 0) return; // Incoming peripheral connection.
        if (event[3] == 2 && cancelConfirmed_) {
            armed_ |= inFlight_;
        } else if (event[3] == 0) {
            const int winner = side(readPeer(event + 7));
            if (winner >= 0 && (inFlight_ & (1u << winner))) {
                armed_ = (armed_ | inFlight_) & ~(1u << winner);
            }
        }
        inFlight_ = 0;
        cancelConfirmed_ = false;
    }

    // =========================================================================
    //                          FILTER ACCEPT LIST
    // =========================================================================

    static bool changesList(uint16_t opcode) {
        return opcode == resetRadio || opcode == clear || opcode == add || opcode == remove;
    }
    void reset() {
        known_ = false;
        pending_ = members_ = armed_ = inFlight_ = 0;
        cancelConfirmed_ = false;
    }
    void beginUpdate(uint16_t opcode, const uint8_t* params, size_t n) {
        const bool empties = opcode == resetRadio || opcode == clear;
        if (pending_ || n != (empties ? 0u : 7u)) {
            reset();
            return;
        }
        if (opcode == resetRadio) reset();
        pending_ = opcode;
        changing_ = empties ? -1 : side(readPeer(params));
    }
    void finishUpdate(uint16_t opcode, bool ok) {
        if (!ok || pending_ != opcode) {
            reset();
            return;
        }
        pending_ = 0;
        if (opcode == clear || opcode == resetRadio) {
            known_ = true;
            members_ = 0;
        } else if (changing_ < 0) {
            // No tracking of other accessories. Wait for the next confirmed clear.
            reset();
        } else if (opcode == add) {
            members_ |= 1u << changing_;
        } else {
            members_ &= ~(1u << changing_);
        }
    }

    // =========================================================================
    //                            WAKE ADVERTISEMENTS
    // =========================================================================

    bool reports(const uint8_t* p, size_t n, unsigned count, bool extended, uint64_t ms) {
        if (!count) return false;
        for (unsigned k = 0; k < count; ++k) {
            const size_t header = extended ? 24 : 9;
            const size_t trailer = extended ? 0 : 1; // Legacy RSSI follows the data.
            if (n < header + trailer) return false;
            const size_t length = p[header - 1];
            const size_t total = header + length + trailer;
            if (n < total) return false;
            // Require a complete connectable advertisement. Exclude scan responses.
            const bool connectable = extended ? (word(p) & 0x69) == 1 : p[0] == 0;
            const int index = side(readPeer(p + (extended ? 2 : 1)));
            if (index >= 0 && connectable) {
                const unsigned bit = 1u << index;
                armed_ &= ~bit;
                if (matches(index, p + header, length)) {
                    armed_ |= bit;
                    seen_[index] = ms;
                } else {
                    inFlight_ &= ~bit;
                }
            }
            n -= total;
            p += total;
        }
        return n == 0;
    }
    bool matches(int index, const uint8_t* p, size_t n) const {
        bool found = false;
        while (n) {
            const size_t length = *p++;
            --n;
            if (!length) return found && std::all_of(p,p+n,[](uint8_t x){ return x == 0; });
            if (length > n) return false;
            if (p[0] == 0xff) {
                constexpr uint8_t prefix[] = {0x53,5,1,0,3,0x7e,5};
                if (found || length < 19 || std::memcmp(p+1,prefix,sizeof(prefix))) return false;
                if (p[8] != (index ? 0x66 : 0x67) || p[9] != 0x20) return false;
                // SYNC has six zeros. Only accept a wake naming this radio.
                if (std::memcmp(p+13,pair_.host.data(),6)) return false;
                found = true;
            }
            p += length;
            n -= length;
        }
        return found;
    }
};
} // namespace joycon
