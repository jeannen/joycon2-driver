// This file contains the Joy-Con layout shortcut and game input rules.
package dev.joycon2.driver;

final class Grip {
    static final int BOTH = 3, PAIR = 4;
    static final int DEFAULT_PLAYER_ONE = 1; // Right Joy-Con
    private long heldSince = -1;
    private long pendingSince;
    private int pending;
    private boolean waitRelease, swallowMenu;
    private boolean leavingTest;
    final boolean gameC;
    boolean sidewaysShoulders;
    boolean switchedByShortcut;
    final Shortcuts shortcuts = new Shortcuts();
    int menu;
    int playerOne = DEFAULT_PLAYER_ONE;

    Grip(boolean gameC) {
        this.gameC = gameC;
    }

    boolean muted() { return waitRelease; }

    int player(int layout, int side) {
        return layout == BOTH && side != playerOne ? 2 : 1;
    }

    // A pair uses the right sensor. Each sideways player uses their own sensor.
    int motionSide(int layout, int pad) {
        return layout == PAIR ? 1 : source(layout, pad)-1;
    }

    int registeredPads(int layout, int physical) {
        if (physical == 0 || physical == PAIR) return physical;
        if (layout != BOTH) return 1;
        // Eden numbers controllers in registration order. Keep a neutral P1 if P2 arrives first.
        return physical == (1 << playerOne) ? 1 : BOTH;
    }

    int source(int layout, int pad) {
        if (layout != BOTH && pad == 2) return 0;
        if (pad == PAIR) return PAIR;
        if (layout != BOTH) return layout;
        return player(layout, 0) == pad ? 1 : 2;
    }

    int update(Buttons.Half l, Buttons.Half r, int layout, long time) {
        return update(l,r,layout,time,false);
    }

    int update(Buttons.Half l, Buttons.Half r, int layout, long time, boolean testing) {
        switchedByShortcut = false;
        boolean both = l.ready && r.ready;
        int pressed = shortcuts.update(l, r, layout, testing || muted(), gameC, time);
        if (shortcuts.screenshot) pending = 0;
        int sides = (l.rail() ? 1 : 0) | (r.rail() ? 2 : 0);
        boolean chat = !gameC && r.chat();
        boolean released = !chat && (l.aux & 1) == 0 && (r.aux & 2) == 0 && ((l.face | r.face) & 112) == 0;
        menu = 0;
        // A hold in the tester must not change the layout.
        if (testing) {
            pending = 0;
            heldSince = -1;
            waitRelease = swallowMenu = false;
            leavingTest = !released;
            menu = pressed;
            return layout;
        }
        if (leavingTest) {
            leavingTest = !released;
            return layout;
        }
        boolean docked = both && l.inGrip(time) && r.inGrip(time);
        if (docked && layout != PAIR) return finish(PAIR);
        if (waitRelease) {
            waitRelease = layout == 1 || layout == 2 ? sides != 0 : (gameC ? pressed != 0 : chat);
            return layout;
        }
        // A lone half waiting for its partner can still start sideways play.
        if (!both && layout == PAIR && sides != 0) return finish(sides);
        if (both && (gameC ? pressed == BOTH : chat)) {
            swallowMenu = gameC;
            pending = 0;
            if (heldSince < 0) heldSince = time;
            if (time - heldSince >= 3000) {
                int nextLayout = layout == PAIR && !docked ? BOTH : PAIR;
                switchedByShortcut = layout != nextLayout;
                return finish(nextLayout);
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
        pending = 0;
        heldSince = -1;
        swallowMenu = false;
        waitRelease = true;
        return layout;
    }
}
