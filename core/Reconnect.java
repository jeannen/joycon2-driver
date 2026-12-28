// This file contains pairing progress and the button reconnect test for each Joy-Con.
package dev.joycon2.driver;

import java.util.function.IntFunction;

final class Reconnect {
    // =============================================================================
    //                             PAIRING BOTH SIDES
    // =============================================================================

    interface Save { void remember(int index) throws Exception; }

    static final class PairRequest {
        private final String left, right;
        private boolean valid;
        private boolean approved;
        private int next;

        PairRequest(String host, String left, String right) {
            this.left = left;
            this.right = right;
            valid = Protocol.address(host) != null && Protocol.address(left) != null &&
                Protocol.address(right) != null && host.length() == 17 && !left.equalsIgnoreCase(right) &&
                !host.equalsIgnoreCase(left) && !host.equalsIgnoreCase(right);
        }

        void confirm() { approved = valid; }
        void skip() { valid = false; }
        boolean leftSaved() { return next > 0; }

        boolean matches(String first, String second) {
            return valid && left.equalsIgnoreCase(first) && right.equalsIgnoreCase(second);
        }

        boolean apply(IntFunction<String> connected, Save save) throws Exception {
            if (!approved || !valid) return false;
            // A successful write to the first Joy-Con cannot be undone if the second fails.
            while (next < 2) {
                String currentLeft = connected.apply(0);
                String currentRight = connected.apply(1);
                if (!matches(currentLeft, currentRight)) return false;
                save.remember(next);
                next++;
            }
            return true;
        }
    }

    // =============================================================================
    //                             BUTTON RECONNECT
    // =============================================================================

    // A wake only counts as verified once the driver has received input from that side.
    enum Result { UNKNOWN, WAITING, CONNECTING, VERIFIED, SYNC, FAILED, OTHER_HOST }
    private volatile Result result = Result.UNKNOWN;
    private boolean sync;
    private long deadline;

    Result result() { return result; }
    boolean verified() { return result == Result.VERIFIED; }
    void cancelTest() {
        if (result == Result.WAITING || result == Result.CONNECTING) result = Result.UNKNOWN;
    }
    synchronized void begin(long now) {
        deadline = now + 15000;
        result = Result.WAITING;
    }
    synchronized boolean expire(long now) {
        if (result != Result.WAITING || now < deadline) return false;
        result = Result.FAILED;
        return true;
    }
    void otherHost() { result = Result.OTHER_HOST; }
    void observed(boolean sync) {
        this.sync = sync;
        result = Result.CONNECTING;
    }
    void input() {
        if (result == Result.CONNECTING) result = sync ? Result.SYNC : Result.VERIFIED;
    }
    void lost() {
        if (result == Result.CONNECTING) result = Result.FAILED;
    }
}
