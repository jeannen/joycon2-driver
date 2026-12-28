// One physical Joy-Con, independent of its player number.
package dev.joycon2.driver;

final class GyroSample {
    private long received = -1;
    private final int[] rate = new int[3];

    synchronized void record(byte[] frame, long now) {
        if (Protocol.word(frame,42) + Protocol.word(frame,44) == 0) return;
        for (int axis = 0; axis < 3; axis++) {
            int raw = (short)Protocol.word(frame,54 + axis * 2);
            rate[axis] = (int)Math.round(Motion.degrees(raw));
        }
        received = now;
    }

    synchronized void clear() { received = -1; }

    private boolean fresh(long now) {
        return received >= 0 && now - received <= 500;
    }

    synchronized boolean read(long now, int[] target) {
        if (!fresh(now)) return false;
        System.arraycopy(rate,0,target,0,3);
        return true;
    }

    synchronized String speed(long now) {
        if (!fresh(now)) return "—";
        int peak = 0;
        for (int value : rate) peak = Math.max(peak,Math.abs(value));
        return peak + "°/s";
    }
}
