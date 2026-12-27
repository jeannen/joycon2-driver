package dev.joycon2.driver;

// Keep the same Android controller from Home through game launch.
enum MotionWindow {
    OTHER, READY, GAME, EDEN;

    private static boolean supportsMotion(String owner) {
        return owner.equals("dev.nxnative.android.peanuts") || owner.equals("dev.bananative.app");
    }

    private static MotionWindow window(String owner, String launcher) {
        if (owner.equals("dev.eden.eden_emulator")) return EDEN;
        if (supportsMotion(owner)) return READY;
        if (owner.equals("com.iisulauncher") || (!launcher.isEmpty() && owner.equals(launcher))) return READY;
        return OTHER;
    }

    MotionWindow onPairConnected(String owner, String launcher) {
        return this == OTHER ? window(owner, launcher) : this;
    }

    MotionWindow changed(int display, String owner, String screen, String launcher) {
        if (display != 0 || owner.equals("android") || owner.equals("com.android.systemui")) return this;
        if (!supportsMotion(owner)) return window(owner, launcher);
        if (screen.equals("dev.peanuts.app.GameActivity") || screen.equals("dev.nxnative.android.GameActivity")) return GAME;
        if (screen.equals("dev.nxnative.android.MainActivity")) return READY;
        return this == GAME ? GAME : READY;
    }

    int slots(int desired, int previous) {
        if (desired == 0) return 0;
        // Eden can crash on a pending input from a removed device. Park P2 until exit.
        if (this == EDEN && previous == Grip.BOTH) return Grip.BOTH;
        return desired == Grip.PAIR ? 1 : desired;
    }
}
