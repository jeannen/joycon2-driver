package dev.joycon2.driver;

import java.io.IOException;
import java.io.OutputStream;

// Installed motion helpers can be older than the app. Preserve the original 2/3
// stop/start codes. Older readers ignore the four strength nibbles before start.
final class MotionRumble {
    static void write(OutputStream out, int strong, int weak) throws IOException {
        int levels = Rumble.levels(strong, weak);
        if (levels == 0) {
            out.write(2);
            return;
        }
        out.write(new byte[]{(byte)(16 | levels >> 12), (byte)(16 | (levels >> 8 & 15)),
                             (byte)(16 | (levels >> 4 & 15)), (byte)(16 | (levels & 15)), 3});
    }

    private int pending;
    private int count;
    volatile int levels;

    void accept(int value) {
        if (value >= 16 && value < 32) {
            pending = (pending << 4) | (value & 15);
            count++;
        } else if (value == 2 || value == 3) {
            levels = value == 2 ? 0 : count == 4 ? pending : Rumble.ON_WITHOUT_LEVEL;
            pending = count = 0;
        }
    }
}
