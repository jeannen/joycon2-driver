// This file contains mappings from the Thor controls to the virtual gamepad.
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

    private final Buttons rotated = new Buttons();
    private final Buttons.Half half = new Buttons.Half();

    // Eden maps the right half to port 1 and the left half to port 2.
    byte[] report(CombinedReport controller, int side) {
        if (side == 0) return report(controller);
        boolean left = side == 1;
        int[] v = pad.current;
        int k = Buttons.KEYS.length;
        int dx = v[k+4], dy = v[k+5];
        half.face = left
            ? (dy>0?1:0) | (dy<0?2:0) | (dx>0?4:0) | (dx<0?8:0)
            : (v[0]<<3) | (v[1]<<2) | (v[2]<<1) | v[3];
        half.face |= (v[left?4:5]<<6) | (v[left?6:7]<<7);
        half.aux = left ? v[10]<<3 : v[11]<<2;
        half.x = v[left?k:k+2];
        half.y = v[left?k+1:k+3];
        Arrays.fill(rotated.current, 0);
        rotated.single(half, left, true);
        rotated.current[left?8:9] = v[left?8:9];
        return controller.update(rotated.current, null);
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
            if (code >= 544 && code <= 547) {
                int axis = Buttons.KEYS.length + (code < 546 ? 5 : 4);
                int direction = (code & 1) == 0 ? -1 : 1;
                if (value != 0 || pad.current[axis] == direction) pad.current[axis] = direction * value;
                return;
            }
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
