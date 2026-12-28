// This file contains rules for joining players on the controller selection screen.
package dev.joycon2.driver;

// Peanuts and Banana ask each Android gamepad to press both shoulders.
// Only query the picker on a new chord, never on stick movement or held buttons.
final class JoinOrder {
    private boolean played;
    private int previous;
    private int screen;
    int first = -1;

    boolean active() { return screen != 0 || first >= 0; }

    // A layout belongs to this play session. Keep the surviving player in place
    // if one Joy-Con drops, even if it takes a while to reconnect.
    int layout(int selected, int ready, MotionWindow window) {
        if (window == MotionWindow.GAME || window == MotionWindow.EDEN) played = true;
        if (ready == 0 || (played && window == MotionWindow.READY)) {
            played = false;
            return Grip.PAIR;
        }
        if (ready == 3 && (selected == 1 || selected == 2)) return Grip.PAIR;
        return selected;
    }

    int press(Buttons.Half left, Buttons.Half right, boolean eligible) {
        int rails = (left.rail() ? 1 : 0) | (right.rail() ? 2 : 0);
        boolean pair = (left.face & right.face & 64) != 0;
        int held = rails | (pair ? Grip.PAIR : 0);
        int fresh = held & ~previous;
        previous = held;
        if (!eligible || (!left.ready && !right.ready)) {
            first = -1;
            screen = 0;
            return 0;
        }
        if (!left.ready || !right.ready) {
            // Keep the remaining player's buttons, gyro and light on the same slot.
            // A new join after reconnect can start a fresh order on the same screen.
            screen = 0;
            return 0;
        }
        if (held == Grip.PAIR) return fresh;
        if ((held & Grip.PAIR) != 0 || Integer.bitCount(fresh) != 1) return 0;
        return fresh;
    }

    int choose(int gesture, int picker) {
        if (picker == 0 || gesture == 0) return 0;
        if (gesture == Grip.PAIR) {
            first = -1;
            screen = picker;
            return Grip.PAIR;
        }
        if (screen != picker || first == -1) {
            screen = picker;
            first = gesture - 1;
        }
        return Grip.BOTH;
    }
}
