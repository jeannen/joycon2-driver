// Enable rear buttons on each attached half. A missing reply must not stop game input.
package dev.joycon2.driver;

final class GripButtons {
    private int attempts;
    private long retryAt;
    private boolean enabled;

    synchronized byte[] next(boolean attached, long now) {
        if (!attached) {
            attempts = 0;
            retryAt = 0;
            enabled = false;
            return null;
        }
        if (enabled || attempts >= 4 || now < retryAt) return null;
        attempts++;
        retryAt = now + 500;
        return new byte[]{8, (byte) 0x91, 0, 2, 0, 4, 0, 0, 1, 0, 0, 0};
    }

    synchronized boolean confirm(byte[] reply) {
        if (enabled || attempts == 0 || reply.length < 4) return false;
        if (reply[0] != 8 || reply[1] != 1 || reply[2] != 0 || reply[3] != 2) return false;
        enabled = true;
        return true;
    }
}
