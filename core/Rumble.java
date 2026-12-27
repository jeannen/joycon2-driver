package dev.joycon2.driver;

final class Rumble {
    static final int DEFAULT_FALLBACK_PERCENT = 50;
    static final int ON_WITHOUT_LEVEL = -1;
    static final int FULL = 0xffff;
    private static final int LIMIT = 180; // The previous fixed level is now the maximum.
    private int sequence;
    private boolean playing;
    private boolean pending;
    private long next;

    // Low byte = strong motor (low band), high byte = weak motor (high band).
    static int levels(int strong, int weak) {
        return (strong & 255) | ((weak & 255) << 8);
    }

    // Each Joy-Con has its own fade. Keep the top of the range unchanged.
    static final class Envelope {
        private static final int FADE_MS = 96;
        private static final int[] INPUT =  {0, 13, 26,  64, 128, 255};
        private static final int[] OUTPUT = {0, 38, 64, 102, 153, 255};
        private int last;
        private long fadeEnd;

        private static int boost(int value) {
            int i = 1;
            while (value > INPUT[i]) i++;
            int width = INPUT[i] - INPUT[i-1];
            int rise = (value - INPUT[i-1]) * (OUTPUT[i] - OUTPUT[i-1]);
            return OUTPUT[i-1] + (rise + width / 2) / width;
        }

        int apply(int input, boolean enhanced, long now) {
            if (!enhanced || input == ON_WITHOUT_LEVEL) {
                last = 0;
                return input;
            }
            if (input != 0) {
                fadeEnd = 0;
                last = levels(boost(input & 255), boost(input >> 8));
                return last;
            }
            if (last == 0) return 0;
            if (fadeEnd == 0) fadeEnd = now + FADE_MS;
            if (now >= fadeEnd) {
                last = 0;
                return 0;
            }
            // Avoid stretching hard hits at full strength.
            int remaining = (int)(fadeEnd - now);
            return levels(Math.min(102, last & 255) * remaining / FADE_MS,
                          Math.min(102, last >> 8) * remaining / FADE_MS);
        }
    }

    private static int amplitude(int level) {
        return (level * LIMIT + 127) / 255;
    }

    byte[] request(int levels, int fallbackPercent, long now) {
        int low, high;
        if (levels == ON_WITHOUT_LEVEL) {
            low = high = LIMIT * Math.min(100, Math.max(0, fallbackPercent)) / 100;
        } else {
            low = amplitude(levels & 255);
            high = amplitude((levels >> 8) & 255);
        }
        boolean on = low + high != 0;
        if (on == playing && (!on || now < next)) return null;
        pending = on;
        byte[] packet = new byte[17];
        packet[1] = (byte)(0x50 | sequence);
        // Each BLE write carries three identical 40-bit samples, four 10-bit fields each.
        long sample = 0x187L | (long)high << 10 | 0x112L << 20 | (long)low << 30;
        for (int i = 2; i < 17; i += 5)
            for (int j = 0; j < 5; j++) packet[i+j] = (byte)(sample >> (8*j));
        return packet;
    }

    long refreshAt() {
        return playing ? next : Long.MAX_VALUE;
    }

    void sent(long now) {
        playing = pending;
        sequence = (sequence + 1) & 15;
        next = now + 24;
    }
}
