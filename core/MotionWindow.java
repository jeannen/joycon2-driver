package dev.joycon2.driver;

// Peanuts checks the sensors when a controller first appears. Keep its ID across launch.
enum MotionWindow {
    OTHER, READY, GAME;

    MotionWindow changed(int display, String owner, String screen, String launcher) {
        if (display != 0 || owner.equals("android") || owner.equals("com.android.systemui")) return this;
        if (owner.equals(launcher) || owner.equals("com.iisulauncher")) return READY;
        if (!owner.equals("dev.nxnative.android.peanuts")) return OTHER;
        if (screen.equals("dev.peanuts.app.GameActivity")) return GAME;
        if (screen.equals("dev.nxnative.android.MainActivity")) return READY;
        return this == GAME ? GAME : READY;
    }
}
