package dev.joycon2.driver;

import java.util.concurrent.Semaphore;
import java.util.function.BooleanSupplier;

// A wake burst contains many advertisements. Retry after a quiet gap or a bounded interval.
final class Wake {
    static final int SETTLE_MS = 350;
    // Serialize only the initial link. Service discovery can overlap. Cancel
    // the old request before releasing the next side on timeout or Stop.
    static final class Dial {
        interface Start { void run() throws Exception; }
        private final Semaphore gate = new Semaphore(1, true);

        void connect(BooleanSupplier enabled, Start start, Runnable cancel) throws Exception {
            gate.acquire();
            try {
                if (!enabled.getAsBoolean() || Thread.currentThread().isInterrupted())
                    throw new InterruptedException();
                start.run();
            } catch (Exception failure) {
                cancel.run();
                throw failure;
            } finally {
                gate.release();
            }
        }
    }

    static boolean allowed(String saved, String peer, boolean sync, boolean setupVisible) {
        if (!saved.isEmpty()) return saved.equals(peer);
        return setupVisible && sync;
    }

    private long lastSeen=-1,lastAttempt=-1;
    private long retryAfter=-1;
    private boolean retried;

    // Android reports 62 when the LE connection did not establish. Never
    // redial from a timer. Wait for another advertisement from this side.
    void failed(int status, long now) {
        if (lastAttempt < 0) return;
        lastSeen = Math.max(lastSeen, now);
        retryAfter = status == 62 && !retried ? now + SETTLE_MS : -1;
    }

    boolean accept(boolean sync,boolean known,long now){
        if(sync) return true;
        if(!known || now < lastSeen) return false;
        boolean fresh=lastSeen<0 || now-lastSeen>=1800;
        lastSeen=now;
        if (retryAfter >= 0 && now < retryAfter) return false;
        if (fresh || now-lastAttempt >= 5000) {
            retried = false;
        } else if (retryAfter >= 0) {
            retried = true;
        } else {
            return false;
        }
        retryAfter = -1;
        lastAttempt=now;
        return true;
    }
}
