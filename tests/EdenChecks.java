// This file contains tests for Eden controls and the built-in Thor gamepad.
package dev.joycon2.driver;

import static dev.joycon2.driver.ControllerStyle.Action.*;

public final class EdenChecks {
    public static void main(String[] args) {
        ControllerStyle cycle = new ControllerStyle();
        assert cycle.next(null, true) == WAIT;
        assert cycle.next("Standard", true) == CLICK;
        assert cycle.next("Standard", true) == WAIT;
        assert cycle.next("Disconnect", false) == CLICK;
        assert cycle.next("Disconnect", false) == WAIT;
        assert cycle.next("XBox", false) == CLICK;
        assert cycle.next("Standard", false) == COMPLETE;
        assert new ControllerStyle().next("Standard", false) == CANCEL;
        assert new ControllerStyle().next("Disconnect", true) == CANCEL;
        assert new ControllerStyle().next("Xbox", true) == CANCEL;
        assert new ControllerStyle().next("Unknown", true) == CANCEL;
        cycle = new ControllerStyle();
        assert cycle.next("Standard", true) == CLICK;
        assert cycle.next("Xbox", true) == CANCEL;
        System.out.println("OK: check every mode, reject stale taps, finish on Standard if Joy-Cons return");

        ThorButtons pad = new ThorButtons();
        pad.accept(1, 304, 1);
        assert pad.report().equals("1,304,1,");
        CombinedReport p1 = new CombinedReport();
        assert pad.report(p1)[6] == 40;
        pad.accept(1, 304, 1);
        pad.accept(1, 304, 2);
        pad.accept(1, 158, 1);
        pad.accept(1, 115, 1);
        assert pad.report().isEmpty();
        pad.accept(3, 0, -32768);
        pad.accept(3, 5, 32767);
        pad.accept(3, 17, 1);
        assert pad.report().equals("3,0,-2047,3,5,2047,3,17,1,");
        pad.accept(1, 102, 1);
        assert pad.report(p1)[6] == 8;
        pad.accept(3, 5, -32768);
        assert pad.report().equals("1,304,0,3,0,0,3,5,0,3,17,0,");
        pad.accept(1, 102, 0);
        pad.accept(3, 10, 128);
        pad.accept(1, 312, 1);
        pad.accept(3, 9, 127);
        assert pad.report().equals("1,312,1,");
        pad.clear();
        assert pad.report().equals("1,312,0,");
        pad.accept(1, 545, 1);
        pad.accept(1, 304, 1);
        assert pad.report(p1, 1)[6] == 40;
        assert pad.report(p1, 2)[6] == 72;
        pad.accept(1, 545, 0);
        assert pad.report(p1, 1)[6] == 8;
        pad.accept(1, 310, 1);
        assert pad.report(p1, 1)[4] == -1;
        assert pad.report(p1, 2)[4] == 0;
        pad.accept(1, 311, 1);
        assert pad.report(p1, 2)[4] == -1;
        pad.clear();
        assert pad.report(p1, 2)[6] == 8;
        System.out.println("OK: Thor buttons, sticks, D-pad, triggers, HOME, release, repeated input");
    }
}
