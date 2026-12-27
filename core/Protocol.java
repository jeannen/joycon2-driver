package dev.joycon2.driver;

import java.util.UUID;

// Bluetooth identifiers and the common 63-byte input report, independent of Android.
final class Protocol {
    static final int COMPANY = 0x0553;
    static final UUID SERVICE = UUID.fromString("ab7de9be-89fe-49ad-828f-118f09df7fd0");
    static final UUID INPUT = UUID.fromString("ab7de9be-89fe-49ad-828f-118f09df7fd2");
    static final UUID OUTPUT = UUID.fromString("649d4ac9-8eb7-4e6c-af44-1ea54fe5f005");
    static final UUID RESPONSE = UUID.fromString("c765a961-d9d8-4d36-a20a-5315b111836a");
    static final UUID CONTROL = UUID.fromString("00c5af5d-1964-4e30-8f51-1956f96bd282");
    static final UUID PAIR_LEFT = UUID.fromString("ce49a830-dced-48ae-931e-c8cf88aadbea");
    static final UUID PAIR_RIGHT = UUID.fromString("65a724b3-f1e7-4a61-8078-a342376b27ff");

    static byte[] address(String text) {
        if (text == null) return null;
        String clean = text.trim();
        if (!clean.matches("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}")) return null;
        byte[] result = new byte[6];
        for (int i = 0; i < 6; i++) {
            result[i] = (byte)Integer.parseInt(clean.substring(i*3, i*3+2), 16);
        }
        return validAddress(result) ? result : null;
    }

    static boolean validAddress(byte[] address) {
        return address != null && address.length == 6 &&
            !java.util.Arrays.equals(address, new byte[6]) &&
            !java.util.Arrays.equals(address, new byte[]{2,0,0,0,0,0}) &&
            !java.util.Arrays.equals(address, new byte[]{-1,-1,-1,-1,-1,-1});
    }

    static boolean targets(byte[] advert, byte[] host) {
        if (side(advert) < 0 || !validAddress(host)) return false;
        for (int i = 0; i < 6; i++) if (advert[10+i] != host[5-i]) return false;
        return true;
    }

    static int word(byte[] data, int offset) {
        return (data[offset] & 255) | ((data[offset + 1] & 255) << 8);
    }

    static byte[] prefix(int side) {
        return new byte[]{1, 0, 3, 0x7e, 5, (byte)(side == 0 ? 0x67 : 0x66), 0x20};
    }

    static int side(byte[] data) {
        if (data == null || data.length < 16) return -1;
        if (data[0] != 1 || data[1] != 0 || data[2] != 3 || word(data, 3) != 0x057e) return -1;
        int product = word(data, 5);
        return product == 0x2067 ? 0 : product == 0x2066 ? 1 : -1;
    }

    static boolean sync(byte[] data) {
        if (side(data) < 0) return false;
        for (int i = 10; i < 16; i++) if (data[i] != 0) return false;
        return true;
    }
}
