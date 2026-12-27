package dev.joycon2.driver;

// A normal pad is a fallback, never a placeholder while the motion pad starts.
final class MotionStartup {
    enum State { NORMAL, PREPARING, READY, FALLBACK }

    private State state = State.NORMAL;
    private long deadline;

    State update(boolean requested, boolean connected, long now) {
        if (!requested) return state = State.NORMAL;
        if (connected) return state = State.READY;
        if (state == State.NORMAL || state == State.READY) {
            deadline = now + 8000;
            state = State.PREPARING;
        }
        if (now >= deadline) state = State.FALLBACK;
        return state;
    }

    void fallback() { state = State.FALLBACK; }

    boolean preparing() { return state == State.PREPARING; }
    boolean failed() { return state == State.FALLBACK; }

    int registration(int desired) {
        return preparing() ? 0 : desired;
    }
}
