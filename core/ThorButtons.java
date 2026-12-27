package dev.joycon2.driver;

import java.util.Arrays;

/** Convert the Thor's built-in controls to the same reports as Joy-Con P1. */
final class ThorButtons {
    private final Buttons pad = new Buttons();
    private boolean home;

    String report() {
        return pad.changes();
    }

    byte[] report(CombinedReport controller) {
        return controller.update(pad.current, null);
    }

    void clear() {
        Arrays.fill(pad.current, 0);
    }

    void accept(int type, int code, int value) {
        if (type == 1 && code == 102) {
            home = value != 0;
            if (home) clear();
            return;
        }
        if (home) return;
        if (type == 3 && (code == 9 || code == 10)) {
            type = 1;
            code = code == 10 ? 312 : 313;
            value = value >= 128 ? 1 : 0;
        }
        if (type == 1 && (value == 0 || value == 1)) {
            for (int i = 0; i < Buttons.KEYS.length; i++) {
                if (Buttons.KEYS[i] == code) pad.current[i] = value;
            }
        } else if (type == 3) {
            for (int i = 0; i < Buttons.AXES.length; i++) {
                if (Buttons.AXES[i] != code) continue;
                int limit = code >= 16 ? 1 : 2047;
                int scaled = code >= 16 ? value : Math.round(value * (2047f / 32767f));
                pad.current[Buttons.KEYS.length + i] = Math.max(-limit, Math.min(limit, scaled));
            }
        }
    }
}
