package dev.joycon2.driver;

/** Require the expected label after every press. Never repeat a press on a stale tile. */
final class ControllerStyle {
    enum Action { WAIT, CLICK, COMPLETE, CANCEL }
    private static final String[] MODES = {"Standard", "Disconnect", "Xbox", "Standard"};
    private int step;

    Action next(String mode, boolean wanted) {
        if (!wanted && !started()) return Action.CANCEL;
        if (mode == null) return Action.WAIT;
        if (step > 0 && MODES[step - 1].equalsIgnoreCase(mode)) return Action.WAIT;
        if (!MODES[step].equalsIgnoreCase(mode)) return Action.CANCEL;
        if (step == MODES.length - 1) return Action.COMPLETE;
        step++;
        return Action.CLICK;
    }

    boolean started() {
        return step != 0;
    }
}
