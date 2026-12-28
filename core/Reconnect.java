package dev.joycon2.driver;

// One side, one connection attempt. Receiving a wake advertisement is not proof of input.
final class Reconnect {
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
