package dev.joycon2.driver;

// Check each radio packet. Only wake the gamepad worker for changes or a timer tick.
final class IdleReports {
    private final Buttons.Half sample = new Buttons.Half();
    private long nextTick, busyUntil;
    private boolean attached;
    private volatile int center;
    volatile boolean streaming;
    private float voltage;
    volatile int batteryBars;
    volatile boolean charging;

    // Approximate quarters from the Thor discharge measurements in
    // https://github.com/JoeGeC/joycon2android/blob/main/docs/protocol.md#battery
    // A negative level means low. Zero means there is no valid reading yet.
    private void battery(int mv, int status) {
        boolean valid = mv > 2000 && mv <= 4400;
        // Report 0x05, offset 0x21. Only show the steady charging value.
        // https://github.com/ndeadly/switch2_controller_research/blob/master/hid_reports.md
        boolean active = valid && status == 0x34;
        if (charging != active) charging = active;
        if (!valid) return;
        if (voltage == 0) voltage = mv;
        voltage += (mv-voltage)/64;
        int bars;
        if (voltage < 3135) bars = -1;
        else if (voltage < 3195) bars = 1;
        else if (voltage < 3279) bars = 2;
        else if (voltage < 3463) bars = 3;
        else bars = 4;
        if (bars != batteryBars) batteryBars = bars;
    }

    void calibrated(int x, int y) { center = x | (y << 16); }

    boolean deliver(byte[] frame, boolean left, long now) {
        int mv = Protocol.word(frame,31);
        battery(mv,frame[33]);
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
        if (streaming || changed || sample.pressed() != 0 || sample.x != 0 || sample.y != 0
                || (!grip && Pointer.onSurface(frame,true)) || (mv > 2000 && mv < 3135)) {
            busyUntil = now + 2000;
        }
        if (now >= busyUntil && now < nextTick) return false;
        nextTick = now + 75;
        return true;
    }
}
