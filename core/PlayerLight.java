// This file contains the Joy-Con 2 player light command and retry rules.
package dev.joycon2.driver;

final class PlayerLight {
    private int slot;
    private int attempts;
    private long nextAttempt;
    private boolean confirmed;

    synchronized byte[] next(int wanted, long now) {
        // These controllers go dark with the flash mask. Sweep the steady lights instead.
        if (wanted == 0) {
            int step = (int) ((now / 220) % 6);
            wanted = 4 - Math.abs(3 - step);
        }
        if (slot != wanted) {
            slot = wanted;
            confirmed = false;
            attempts = 0;
            nextAttempt = 0;
        }
        if (confirmed || now < nextAttempt || attempts >= 5) return null;
        attempts++;
        nextAttempt = now + 300;
        byte mask = (byte) (1 << (slot - 1));
        return new byte[]{9, (byte) 0x91, 1, 7, 0, 8, 0, 0, mask, 0, 0, 0, 0, 0, 0, 0};
    }

    synchronized int confirm(byte[] reply) {
        if (attempts == 0 || confirmed || reply.length < 4) return 0;
        if (reply[0] != 9 || reply[1] != 1 || reply[2] != 1 || reply[3] != 7) return 0;
        confirmed = true;
        return slot;
    }
}
