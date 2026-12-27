package dev.joycon2.driver;

// The controller plays three copies of one five-byte sample per BLE write.
final class Rumble {
    private int sequence;
    private boolean playing;
    private long next;

    byte[] request(boolean on, long now) {
        if (on == playing && (!on || now < next)) return null;
        int amplitude = on ? 180 : 0;
        byte[] packet = new byte[17];
        packet[1] = (byte)(0x50 | sequence);
        for (int i = 2; i < 17; i += 5) {
            packet[i] = (byte)0x187;
            packet[i+1] = (byte)(1 | amplitude << 2);
            packet[i+2] = (byte)(amplitude >> 6 | 0x112 << 4);
            packet[i+3] = (byte)(0x11 | amplitude << 6);
            packet[i+4] = (byte)(amplitude >> 2);
        }
        return packet;
    }

    void sent(boolean on, long now) {
        playing = on;
        sequence = (sequence + 1) & 15;
        next = now + 24;
    }
}
