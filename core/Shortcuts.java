// Keep navigation and rear buttons on a separate input so the Thor preserves their key codes.
package dev.joycon2.driver;

final class Shortcuts {
    static final int[] KEYS = {256,257,158,172,29,125,31};
    private static final String SCREENSHOT =
        "1,29,1,1,125,1,1,31,1,0,0,0,1,31,0,1,125,0,1,29,0,";
    private boolean capture, home, homeSent, consumed, plusSent;
    private long plusSince = -1;
    private int rear;
    boolean screenshot, back, goHome;

    int update(Buttons.Half l, Buttons.Half r, int layout, boolean muted, boolean gameC, long now) {
        boolean paired = layout == Grip.PAIR && l.ready && r.ready;
        boolean held = l.ready && (l.aux & 32) != 0;
        boolean house = r.ready && (r.aux & 16) != 0;
        boolean plus = r.ready && (r.aux & 2) != 0;
        int menu = (l.aux & 1) | (plus ? 2 : 0);
        goHome = !muted && house && (!home || goHome);
        home = house;
        screenshot = false;
        back = false;
        if (muted || !l.ready || (layout == Grip.PAIR && !paired)) {
            capture = false;
            consumed = held || plus;
            plusSince = -1;
            plusSent = false;
            return menu;
        }
        if (!consumed && paired && held && plus) {
            consumed = true;
            screenshot = !plusSent;
        }
        back = capture && !held && !consumed;
        capture = held;
        if (consumed) {
            consumed = held || plus;
            plusSince = -1;
            plusSent = false;
            return menu & 1;
        }
        if (!paired || gameC) return menu;
        // Allow the two Bluetooth reports to arrive in either order.
        if (plus) {
            if (plusSince < 0) plusSince = now;
            plusSent = now - plusSince >= 100;
            if (!plusSent) menu &= 1;
        } else {
            if (plusSince >= 0 && !plusSent) menu |= 2;
            plusSince = -1;
            plusSent = false;
        }
        return menu;
    }

    String events(Buttons.Half l, Buttons.Half r, boolean paired, boolean muted) {
        int down = paired && !muted ? (l.rear ? 1 : 0) | (r.rear ? 2 : 0) : 0;
        // Keep HOME down until the physical release, including across stick reports.
        boolean sendHome = goHome && !muted;
        if (down == rear && sendHome == homeSent && !screenshot && !back) return "";
        StringBuilder out = new StringBuilder();
        for (int i=0; i<2; i++) {
            if (((down ^ rear) & (1 << i)) != 0)
                out.append("1,").append(KEYS[i]).append(',').append((down >> i) & 1).append(',');
        }
        rear = down;
        if (sendHome != homeSent) {
            out.append(sendHome ? "1,172,1," : "1,172,0,");
            homeSent = sendHome;
        }
        if (screenshot) out.append(SCREENSHOT);
        else if (back) out.append("1,158,1,0,0,0,1,158,0,");
        return out.toString();
    }
}
