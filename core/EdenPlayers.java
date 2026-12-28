// This file contains checks for player assignments reported by Eden.
package dev.joycon2.driver;

// Eden reports both halves in one snapshot. The low nibble is left.
final class EdenPlayers {
    static final String KEY = "dev.eden.joycon.players.v1";
    static final int UNAVAILABLE = -1;

    static boolean supportsPackage(String owner) {
        return "dev.eden.eden_emulator".equals(owner)
            || "dev.eden.eden_emulator.relWithDebInfo".equals(owner);
    }

    static int slot(int snapshot, int side) {
        switch (snapshot) {
            case 0x11:
            case 0x12:
            case 0x21:
            case 0x22:
                return side == 0 ? snapshot & 15 : snapshot >> 4;
            default:
                return 0;
        }
    }
}
