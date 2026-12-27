package dev.joycon2.driver;

// One side, one connection attempt. Receiving a wake advertisement is not proof of input.
final class Reconnect {
    enum Result { UNKNOWN, WAITING, CONNECTING, VERIFIED, SYNC, FAILED, OTHER_HOST }
    private volatile Result result = Result.UNKNOWN;
    private boolean sync;

    Result result() { return result; }
    void begin() { result = Result.WAITING; }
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
