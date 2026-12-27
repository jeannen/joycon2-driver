package dev.joycon2.driver;

// Check each radio packet. Only wake the gamepad worker for changes or a timer tick.
final class IdleReports {
    private final Buttons.Half sample = new Buttons.Half();
    private long nextTick, busyUntil;
    private boolean attached;
    private volatile int center;
    volatile boolean streaming;

    void calibrated(int x, int y) { center = x | (y << 16); }

    boolean deliver(byte[] frame, boolean left, long now) {
        int origin = center;
        if (origin == 0) return true;
        sample.cx = origin & 65535;
        sample.cy = origin >>> 16;
        sample.ready = true;
        sample.observeGrip(frame, now);
        sample.read(frame, left);
        boolean grip = sample.attached();
        boolean changed = grip != attached;
        attached = grip;
        int mv = Protocol.word(frame,31);
        if (streaming || changed || sample.pressed() != 0 || sample.x != 0 || sample.y != 0
                || (!grip && Pointer.onSurface(frame,true)) || (mv > 2000 && mv < 3135)) {
            busyUntil = now + 2000;
        }
        if (now >= busyUntil && now < nextTick) return false;
        nextTick = now + 75;
        return true;
    }
}
