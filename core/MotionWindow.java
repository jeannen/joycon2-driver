package dev.joycon2.driver;

// Peanuts checks the sensors when a controller first appears. Keep its ID across launch.
enum MotionWindow {
    OTHER, READY, GAME;

    private static boolean isHome(String owner, String launcher) {
        return owner.equals("com.iisulauncher") || (!launcher.isEmpty() && owner.equals(launcher));
    }

    MotionWindow onPairConnected(String owner, String launcher) {
        return this == OTHER && isHome(owner, launcher) ? READY : this;
    }

    MotionWindow changed(int display, String owner, String screen, String launcher) {
        if (display != 0 || owner.equals("android") || owner.equals("com.android.systemui")) return this;
        if (isHome(owner, launcher)) return READY;
        if (!owner.equals("dev.nxnative.android.peanuts")) return OTHER;
        if (screen.equals("dev.peanuts.app.GameActivity")) return GAME;
        if (screen.equals("dev.nxnative.android.MainActivity")) return READY;
        return this == GAME ? GAME : READY;
    }
}
