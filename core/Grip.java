// This file contains the timed Joy-Con layout picker and game input rules.
package dev.joycon2.driver;

final class Grip {
    static final int BOTH = 3, PAIR = 4;
    private long heldSince = -1, deadline;
    private long pendingSince;
    private int pending;
    private boolean waitRelease, swallowMenu, armed;
    private boolean leavingTest;
    final boolean gameC;
    boolean sidewaysShoulders;
    final Shortcuts shortcuts = new Shortcuts();
    int rails, menu, playerOne;

    Grip(boolean gameC) {
        this.gameC = gameC;
    }

    boolean choosing() { return deadline != 0; }
    boolean muted() { return choosing() || waitRelease; }

    int slot(int layout, int side) {
        if (choosing()) return (rails & (1 << side)) == 0 ? 0 : 1;
        return player(layout, side);
    }

    int player(int layout, int side) {
        return layout == BOTH && side != playerOne ? 2 : 1;
    }

    // The pair uses the right sensor. In split play the player follows the join order.
    int motionSide(int layout, int pad) {
        return pad == PAIR ? 1 : source(layout, pad)-1;
    }

    int registeredPads(int layout, int physical) {
        if (physical == 0 || physical == PAIR) return physical;
        if (layout != BOTH) return 1;
        // Eden numbers controllers in registration order. Keep a neutral P1 if P2 arrives first.
        return physical == (1 << playerOne) ? 1 : BOTH;
    }

    int source(int layout, int pad) {
        if (pad == PAIR) return PAIR;
        if (layout != BOTH) return layout;
        return player(layout, 0) == pad ? 1 : 2;
    }

    int update(Buttons.Half l, Buttons.Half r, int layout, long time) {
        return update(l,r,layout,time,false);
    }

    int update(Buttons.Half l, Buttons.Half r, int layout, long time, boolean testing) {
        boolean both = l.ready && r.ready;
        int pressed = shortcuts.update(l, r, layout, testing || muted(), gameC, time);
        if (shortcuts.screenshot) pending = 0;
        int sides = (l.rail() ? 1 : 0) | (r.rail() ? 2 : 0);
        boolean chat = !gameC && r.chat();
        boolean released = !chat && (l.aux & 1) == 0 && (r.aux & 2) == 0 && ((l.face | r.face) & 112) == 0;
        menu = 0;
        // Keep sending game inputs in the tester, but do not start or finish a player selection.
        if (testing) {
            deadline = rails = pending = 0;
            heldSince = -1;
            waitRelease = swallowMenu = armed = false;
            leavingTest = !released;
            menu = pressed;
            return layout;
        }
        if (leavingTest) {
            leavingTest = !released;
            return layout;
        }
        if (layout != PAIR && both && l.inGrip(time) && r.inGrip(time)) return finish(PAIR);
        if (choosing()) {
            if (!both || time >= deadline) return finish(layout);
            if (!armed) {
                armed = released;
                return layout;
            }
            if (chat) return finish(layout);
            if (l.shoulder() && r.shoulder()) return finish(PAIR);
            if (rails == 0 && sides != 0) rails = l.rail() ? 1 : 2;
            if ((rails | sides) == BOTH) {
                playerOne = rails - 1;
                return finish(BOTH);
            }
            return layout;
        }
        if (waitRelease) {
            waitRelease = !released;
            return layout;
        }
        // A lone half waiting for its partner can still start sideways play.
        if (!both && layout == PAIR && sides != 0) return finish(sides);
        if (both && (gameC ? pressed == BOTH : chat)) {
            swallowMenu = gameC;
            pending = 0;
            if (heldSince < 0) heldSince = time;
            if (time - heldSince >= 3000) {
                deadline = time + 10000;
                armed = false;
                heldSince = -1;
            }
            return layout;
        }
        heldSince = -1;
        if (!gameC) {
            menu = pressed;
            return layout;
        }
        if (swallowMenu) {
            swallowMenu = pressed != 0;
            return layout;
        }
        // Delay a single +/- briefly so a near-simultaneous chord won't pause the game.
        if (pressed != pending) {
            if (time - pendingSince < 200) menu = pending;
            pending = pressed;
            pendingSince = time;
        }
        if (time - pendingSince >= 200) menu = pressed;
        return layout;
    }

    private int finish(int layout) {
        deadline = 0;
        rails = pending = 0;
        heldSince = -1;
        swallowMenu = false;
        waitRelease = true;
        return layout;
    }
}
