package dev.joycon2.driver;

// =============================================================================
//                          TEST SCREEN BACK BUTTON
// =============================================================================

final class TesterHold {
    static final int DURATION = 3000;
    private long since = -1;
    private int device = -1;

    void reset() {
        since = -1;
        device = -1;
    }

    void update(int source, boolean down, long now) {
        if (!down) {
            if (device == source) reset();
        } else if (since < 0) {
            device = source;
            since = now;
        }
    }

    int elapsed(long now) {
        return since < 0 ? 0 : (int)Math.min(DURATION, now - since);
    }
}
