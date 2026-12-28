// This file contains rules for keeping motion controls available across Android screens.
package dev.joycon2.driver;

// Keep the same Android controller from Home through game launch.
enum MotionWindow {
    OTHER, READY, GAME, EDEN;

    static boolean isPeanuts(String owner) {
        return owner.equals("dev.nxnative.android.peanuts") || owner.equals("dev.nxnative.android");
    }

    static boolean isBanana(String owner) {
        return owner.equals("dev.bananative.app") || owner.equals("dev.nxnative.android.worldtest");
    }

    private static boolean supportsMotion(String owner) {
        return isPeanuts(owner) || isBanana(owner);
    }

    private static MotionWindow window(String owner, String launcher) {
        if (EdenPlayers.supportsPackage(owner)) return EDEN;
        if (supportsMotion(owner) || owner.equals("com.android.documentsui")) return READY;
        if (owner.equals("com.iisulauncher") || (!launcher.isEmpty() && owner.equals(launcher))) return READY;
        return OTHER;
    }

    MotionWindow onPairConnected(String owner, String launcher) {
        return this == OTHER ? window(owner, launcher) : this;
    }

    int gamepads(int connected) {
        // Only Eden needs a first port to keep the second player's bindings.
        return this == EDEN && connected == 2 ? Grip.BOTH : connected;
    }

    MotionWindow changed(int display, String owner, String screen, String launcher) {
        if (display != 0 || owner.equals("android") || owner.equals("com.android.systemui")) return this;
        // These panels cover a running game. Removing the pads here loses the player assignments.
        if (owner.equals("com.odin.dualscreen.assistant") ||
                (owner.equals("com.android.launcher3") && screen.equals("com.android.quickstep.RecentsActivity")))
            return this;
        if (EdenPlayers.supportsPackage(owner) && screen.equals("org.yuzu.yuzu_emu.ui.main.MainActivity"))
            return READY;
        if (!supportsMotion(owner)) return window(owner, launcher);
        if (screen.equals("dev.peanuts.app.GameActivity") || screen.equals("dev.nxnative.android.GameActivity")) return GAME;
        if (screen.equals("dev.nxnative.android.MainActivity")) return READY;
        return this == GAME ? GAME : READY;
    }

    static final class Ports {
        private boolean splitInGame;

        int slots(MotionWindow window, int desired, int previous) {
            if (window != GAME || desired == 0) splitInGame = false;
            if (desired == 0) return 0;
            if (window == GAME && desired == Grip.BOTH) splitInGame = true;
            // Prepare both sensors even if the game started before the Joy-Cons.
            // Once two players join, merging must still disconnect P2.
            if (desired == Grip.PAIR && (window == READY || (window == GAME && !splitInGame)))
                return Grip.BOTH;
            // Eden has its own assignment protocol. Keep both input devices stable.
            if (window == EDEN && previous == Grip.BOTH) return Grip.BOTH;
            return desired == Grip.PAIR ? 1 : desired;
        }
    }
}
