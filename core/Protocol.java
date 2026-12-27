package dev.joycon2.driver;

import java.util.UUID;

// Bluetooth identifiers and the common 63-byte input report, independent of Android.
final class Protocol {
    static final int COMPANY = 0x0553;
    static final UUID SERVICE = UUID.fromString("ab7de9be-89fe-49ad-828f-118f09df7fd0");
    static final UUID INPUT = UUID.fromString("ab7de9be-89fe-49ad-828f-118f09df7fd2");
    static final UUID OUTPUT = UUID.fromString("649d4ac9-8eb7-4e6c-af44-1ea54fe5f005");
    static final UUID RESPONSE = UUID.fromString("c765a961-d9d8-4d36-a20a-5315b111836a");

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
