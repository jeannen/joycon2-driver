package dev.joycon2.driver;

// The common Bluetooth report contains one sample. Android expects acceleration in
// counts per g and angular speed in counts per degree per second.
final class Motion {
    static final int FEATURES = 0x37;
    static final int IMU = 4;
    private boolean enabled = true, confirmed = true;
    private int attempts;
    private long retryAt;

    static byte[] select(int operation, int features) {
        return new byte[]{12,(byte)0x91,1,(byte)operation,0,4,0,0,(byte)features,0,0,0};
    }

    synchronized byte[] next(boolean wanted, long now) {
        if (wanted != enabled) {
            enabled = wanted;
            attempts = 0;
            confirmed = false;
            retryAt = 0;
        }
        if (confirmed || attempts >= 4 || now < retryAt) return null;
        attempts++;
        retryAt = now+250;
        return enabled ? select(4, FEATURES) : select(5, IMU);
    }

    synchronized boolean confirm(byte[] reply) {
        if (confirmed || attempts == 0 || reply.length < 12 || reply[0]!=12 || reply[1]!=1 ||
            reply[2]!=1 || reply[3]!=(enabled ? 4 : 5)) return false;
        for (int i=8; i<12; i++) if (reply[i] != 0) return false;
        confirmed = true;
        return true;
    }

    // Gyro full scale is 40 rad/s.
    static double degrees(int raw) {
        return Math.toDegrees(raw*40.0/32767);
    }

    static String events(byte[] frame, int micros) {
        StringBuilder out = new StringBuilder(90);
        for (int i=0; i<6; i++) {
            int raw = (short)Protocol.word(frame,48+2*i);
            int value = i < 3 ? raw : (int)Math.round(degrees(raw)*1000);
            out.append("3,").append(i).append(',').append(value).append(',');
        }
        return out.append("4,5,").append(micros).append(',').toString();
    }
}
