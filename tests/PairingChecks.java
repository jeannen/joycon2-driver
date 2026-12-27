package dev.joycon2.driver;

import java.io.IOException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

// Simulate a controller. Use a synthetic address and fresh test data only.
public final class PairingChecks {
    static final byte[] HOST = {32, 1, 2, 3, 4, 5};
    static final byte[] PAD = {48, 6, 7, 8, 9, 10};

    static final class Controller implements Pairing.Transport {
        final String fault;
        int step;
        byte[] key;
        boolean committed;

        Controller(String fault) { this.fault = fault; }

        public byte[] exchange(byte[] command) throws Exception {
            int op = command[20];
            assert op == new int[]{1,4,2,3}[step++];
            assert command[17] == 21 && command[18] == (byte)145 && command[19] == 1;
            assert command.length == 25 + command[22] && command[25] == 0;
            byte[] reply = new byte[25];
            reply[0] = 21;
            reply[1] = 1;
            reply[3] = (byte)op;
            reply[4] = 16;
            reply[8] = 1;
            if (op == 1) {
                assert Arrays.equals(Arrays.copyOfRange(command,26,39),
                    new byte[]{2,5,4,3,2,1,32,4,4,3,2,1,32});
                for (int i=0; i<6; i++) reply[11+i] = PAD[5-i];
                if (fault.equals("peer")) reply[11] ^= 1;
                if (fault.equals("status")) reply[8] = 0;
                if (fault.equals("step")) reply[3] = 4;
                if (fault.equals("short")) return Arrays.copyOf(reply, 10);
            } else if (op == 4) {
                key = new byte[16];
                for (int i=0; i<16; i++) {
                    reply[9+i] = (byte)(i+3);
                    key[15-i] = (byte)(command[26+i] ^ reply[9+i]);
                }
            } else if (op == 2) {
                byte[] block = new byte[16];
                for (int i=0; i<16; i++) block[i] = command[41-i];
                Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key,"AES"));
                System.arraycopy(cipher.doFinal(block), 0, reply, 9, 16);
                if (fault.equals("confirmation")) reply[16] ^= 1;
            } else {
                committed = true;
            }
            return reply;
        }
    }

    public static void main(String[] args) throws Exception {
        Controller success = new Controller("");
        Pairing.remember(success, HOST, PAD);
        assert success.committed && success.step == 4;
        for (String fault : new String[]{"peer","status","step","short","confirmation"}) {
            Controller bad = new Controller(fault);
            try {
                Pairing.remember(bad, HOST, PAD);
                throw new AssertionError("Accepted " + fault);
            } catch (IOException expected) {
                assert !bad.committed;
            }
        }
        for (byte[] invalid : new byte[][]{null, new byte[6], {2,0,0,0,0,0}, PAD, {1,2,3}}) {
            Controller untouched = new Controller("");
            try {
                Pairing.remember(untouched, invalid, PAD);
                throw new AssertionError("Accepted invalid host");
            } catch (IllegalArgumentException expected) {
                assert untouched.step == 0;
            }
        }
        System.out.println("OK: first pairing, identity and confirmation failures, invalid host, no premature save");
    }
}
