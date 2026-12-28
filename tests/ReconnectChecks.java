// This file contains tests for button reconnect and one-time pairing.
package dev.joycon2.driver;

import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ReconnectChecks {
    // =============================================================================
    //                            PAIRING CONFIRMATION
    // =============================================================================

    private static void pairBoth() throws Exception {
        String host = "20:01:02:03:04:AB";
        String left = "10:11:12:13:14:15";
        String right = "30:31:32:33:34:35";
        String[] active = {left, right};
        int[] writes = {0, 0};
        Reconnect.PairRequest pair = new Reconnect.PairRequest(host, left, right);
        assert pair.matches(left, right);
        assert !pair.matches(right, left);
        assert !pair.matches(left, null);
        assert !new Reconnect.PairRequest(host, left, left).matches(left, left);
        assert !new Reconnect.PairRequest(host, left, host).matches(left, host);
        assert !new Reconnect.PairRequest("02:00:00:00:00:00", left, right).matches(left, right);
        Reconnect.Save save = index -> {
            writes[index]++;
            if (index == 1 && writes[index] == 1) throw new java.io.IOException();
        };
        assert !pair.apply(i -> active[i], save);
        pair.skip();
        pair.confirm();
        assert !pair.apply(i -> active[i], save);
        assert writes[0] == 0 && writes[1] == 0;

        pair = new Reconnect.PairRequest(host, left, right);
        pair.confirm();
        active[1] = null;
        assert !pair.apply(i -> active[i], save);
        assert writes[0] == 0 && writes[1] == 0;
        active[1] = right;
        assert !pair.apply(i -> active[i], index -> {
            writes[index]++;
            active[1] = left; // Controller changed after the first write.
        });
        assert writes[0] == 1 && writes[1] == 0 && pair.leftSaved();
        active[1] = right;
        try {
            pair.apply(i -> active[i], save);
            throw new AssertionError();
        } catch (java.io.IOException expected) {
            assert writes[0] == 1 && writes[1] == 1;
        }
        assert pair.apply(i -> active[i], save);
        assert pair.apply(i -> active[i], save);
        assert writes[0] == 1 && writes[1] == 2;
        System.out.println("OK: skip, changed controller, partial pairing and retry only the unconfirmed side");
    }

    // =============================================================================
    //                             BUTTON RECONNECT
    // =============================================================================

    private static void retries() {
        Wake left = new Wake(), right = new Wake();
        assert left.accept(false, true, 1000);
        assert right.accept(false, true, 1000);
        left.failed(62, 1200);
        assert !left.accept(false, true, 1100);
        assert !left.accept(false, false, 1550);
        assert !left.accept(false, true, 1549);
        assert left.accept(false, true, 1550);
        assert !right.accept(false, true, 1550);
        left.failed(62, 2300);
        for (int t = 2300; t < 6550; t += 50) assert !left.accept(false, true, t);
        assert left.accept(false, true, 6550);
        left.failed(133, 6700);
        assert !left.accept(false, true, 7100);
        assert left.accept(true, true, 7101);
        assert left.accept(false, true, 9000);
        // A slow failure does not count as silence between two button presses.
        left.failed(62, 11000);
        assert left.accept(false, true, 11350);
        left.failed(62, 13400);
        assert !left.accept(false, true, 13750);
        System.out.println("OK: one fast retry per side after status 62, fresh scans only, SYNC fallback");
    }

    private static void simultaneous(boolean stop) throws Exception {
        Wake.Dial gate = new Wake.Dial();
        ExecutorService threads = Executors.newFixedThreadPool(2);
        CountDownLatch firstStarted = new CountDownLatch(1), secondReady = new CountDownLatch(1);
        AtomicBoolean enabled = new AtomicBoolean(true), released = new AtomicBoolean();
        try {
            Future<?> first = threads.submit(() -> {
                try {
                    gate.connect(enabled::get, () -> {
                        firstStarted.countDown();
                        assert secondReady.await(2, TimeUnit.SECONDS);
                        if (stop) enabled.set(false);
                        throw new TimeoutException();
                    }, () -> released.set(true));
                    throw new AssertionError();
                } catch (TimeoutException expected) { return null; }
            });
            assert firstStarted.await(2, TimeUnit.SECONDS);
            Future<Boolean> second = threads.submit(() -> {
                secondReady.countDown();
                try {
                    gate.connect(enabled::get, () -> { assert released.get() && !stop; }, () -> {});
                    return true;
                } catch (InterruptedException cancelled) { return false; }
            });
            first.get(4, TimeUnit.SECONDS);
            assert second.get(4, TimeUnit.SECONDS) == !stop;
            threads.submit(() -> {
                gate.connect(() -> true, () -> {}, () -> {});
                return null;
            }).get(2, TimeUnit.SECONDS);
        } finally {
            threads.shutdownNow();
        }
    }

    public static void main(String[] args) throws Exception {
        pairBoth();
        retries();
        simultaneous(false);
        simultaneous(true);
        System.out.println("OK: serial connection attempts, timeout cleanup, Stop and restart");
        byte[] host = Protocol.address(" 20:01:02:03:04:ab ");
        assert Arrays.equals(host, new byte[]{32,1,2,3,4,(byte)171});
        for (String invalid : new String[]{null, "", "020000000000", "0:01:02:03:04:05",
                "00:00:00:00:00:00", "ff:FF:ff:ff:FF:ff", "02:00:00:00:00:00", "01:AA:00:xy:ff:02"}) {
            assert Protocol.address(invalid) == null;
        }
        byte[] wake = Arrays.copyOf(Protocol.prefix(1),16);
        assert !Protocol.targets(wake,host);
        for (int i=0;i<6;i++) wake[10+i]=host[5-i];
        assert Protocol.targets(wake,host);
        assert !Protocol.targets(wake,null);
        assert !Protocol.targets(Arrays.copyOf(wake,15),host);
        wake[11]++;
        assert !Protocol.targets(wake,host);
        System.out.println("OK: address format, Android placeholder, host identity and byte order");

        Reconnect state = new Reconnect();
        assert state.result() == Reconnect.Result.UNKNOWN;
        state.begin(100);
        state.observed(false);
        assert state.result() == Reconnect.Result.CONNECTING;
        state.lost();
        assert state.result() == Reconnect.Result.FAILED;
        state.observed(true);
        state.input();
        assert state.result() == Reconnect.Result.SYNC;
        state.begin(100);
        state.observed(false);
        state.input();
        state.lost();
        assert state.result() == Reconnect.Result.VERIFIED;
        state.begin(100);
        state.lost();
        assert state.result() == Reconnect.Result.WAITING;
        state.input();
        assert state.result() == Reconnect.Result.WAITING;
        state.otherHost();
        state.input();
        assert state.result() == Reconnect.Result.OTHER_HOST;
        state.observed(true);
        state.lost();
        assert state.result() == Reconnect.Result.FAILED;
        state.begin(100);
        assert !state.expire(15099);
        assert state.expire(15100);
        assert state.result() == Reconnect.Result.FAILED;
        state.begin(20000);
        state.cancelTest();
        assert !state.expire(40000);
        assert state.result() == Reconnect.Result.UNKNOWN;
        state.begin(50000);
        state.observed(false);
        assert !state.expire(70000);
        assert !state.verified();
        state.input();
        assert state.verified();
        System.out.println("OK: remembered wake needs input, SYNC is distinct, disconnect and retry");
    }
}
