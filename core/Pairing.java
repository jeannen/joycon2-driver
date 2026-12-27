package dev.joycon2.driver;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

// Console pairing, using the standard Java provider for the controller's confirmation.
// Call only after the owner selects a connected controller and approves replacing its host.
final class Pairing {
    interface Transport {
        byte[] exchange(byte[] command) throws Exception;
    }

    static void remember(Transport controller, byte[] host, byte[] peer) throws Exception {
        if (host == null || peer == null || host.length != 6 || peer.length != 6 ||
            Arrays.equals(host, peer) || Arrays.equals(host, new byte[6]) ||
            Arrays.equals(host, new byte[]{2,0,0,0,0,0}) ||
            Arrays.equals(host, new byte[]{-1,-1,-1,-1,-1,-1})) {
            throw new IllegalArgumentException("A valid Bluetooth address is required.");
        }
        byte[] addresses = new byte[13];
        addresses[0] = 2;
        byte[] littleEndian = reverse(host);
        System.arraycopy(littleEndian, 0, addresses, 1, 6);
        System.arraycopy(littleEndian, 0, addresses, 7, 6);
        addresses[7]--;
        byte[] identity = request(controller, 1, addresses, 8);
        if (!Arrays.equals(reverse(peer), Arrays.copyOfRange(identity, 2, 8))) {
            throw new IOException("Unexpected controller.");
        }

        SecureRandom random = new SecureRandom();
        byte[] contribution = new byte[16];
        byte[] challenge = new byte[16];
        random.nextBytes(contribution);
        random.nextBytes(challenge);
        byte[] response = request(controller, 4, contribution, 16);
        byte[] key = new byte[16];
        try {
            for (int i = 0; i < 16; i++) key[15-i] = (byte)(contribution[i] ^ response[i]);
            Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"));
            byte[] expected = cipher.doFinal(reverse(challenge));
            byte[] actual = request(controller, 2, challenge, 16);
            if (!MessageDigest.isEqual(expected, actual)) throw new IOException("Confirmation failed.");
        } finally {
            Arrays.fill(key, (byte)0);
            Arrays.fill(contribution, (byte)0);
            Arrays.fill(response, (byte)0);
        }
        request(controller, 3, new byte[0], 0);
    }

    private static byte[] request(Transport controller, int op, byte[] data, int size) throws Exception {
        // The console channel carries a 17-byte prefix and an 8-byte command header.
        byte[] frame = new byte[26 + data.length];
        frame[17] = 21;
        frame[18] = (byte)0x91;
        frame[19] = 1;
        frame[20] = (byte)op;
        frame[22] = (byte)(data.length + 1);
        System.arraycopy(data, 0, frame, 26, data.length);
        byte[] reply = controller.exchange(frame);
        if (reply == null || reply.length < 9 + size || reply[0] != 21 || reply[1] != 1 ||
            reply[3] != op || reply[4] != 16 || reply[8] != 1) {
            throw new IOException("Unexpected pairing reply at step " + op);
        }
        return Arrays.copyOfRange(reply, 9, 9 + size);
    }

    private static byte[] reverse(byte[] value) {
        byte[] result = new byte[value.length];
        for (int i = 0; i < value.length; i++) result[i] = value[value.length-1-i];
        return result;
    }
}
