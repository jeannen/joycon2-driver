package dev.joycon2.driver;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public final class RumbleChecks {
    public static void main(String[] args) throws IOException {
        timing();
        packets();
        enhanced();
        motion();
    }

    private static void timing() {
        Effects effects = new Effects();
        effects.accept(new int[]{Effects.UPLOAD, 0, 32768, 0, 5, 50}, 0);
        assert effects.levels(1) == 0;
        assert effects.nextChange(1) == Long.MAX_VALUE;
        effects.accept(new int[]{Effects.PLAY, 0, 2}, 10);
        assert effects.nextChange(10) == 15;
        assert effects.levels(14) == 0;
        assert effects.levels(15) == 128;
        effects.accept(new int[]{Effects.UPLOAD, 1, 4096, 65535, 0, 25}, 20);
        effects.accept(new int[]{Effects.PLAY, 1, 1}, 20);
        assert effects.nextChange(20) == 45;
        assert effects.levels(44) == 0xff80;
        assert effects.nextChange(45) == 65;
        assert effects.nextChange(65) == 70;
        assert effects.nextChange(70) == 120;
        assert effects.nextChange(120) == Long.MAX_VALUE;
        assert effects.levels(45) == 128;
        assert effects.levels(65) == 0;
        assert effects.levels(70) == 128;
        assert effects.levels(119) == 128;
        assert effects.levels(120) == 0;
        effects.accept(new int[]{Effects.PLAY, 0, 1}, 150);
        effects.accept(new int[]{Effects.UPLOAD, 0, 0, 16384, 0, 50}, 160);
        assert effects.levels(160) == 0x4000;
        effects.accept(new int[]{Effects.PLAY, 0, 0}, 165);
        assert effects.levels(165) == 0;
        assert effects.nextChange(165) == Long.MAX_VALUE;
        effects.accept(new int[]{Effects.PLAY, 0, 1}, 180);
        effects.accept(new int[]{Effects.ERASE, 0}, 181);
        effects.accept(new int[]{Effects.PLAY, 0, 1}, 182);
        effects.accept(new int[]{Effects.PLAY, 0x60, 65535}, 182);
        assert effects.levels(182) == 0;
        System.out.println("OK: independent motors, overlap, replay, delay, auto-stop, replacement and erase");
    }

    private static void packets() {
        assert Rumble.DEFAULT_FALLBACK_PERCENT == 50;
        for (int strength : new int[]{25, 50, 75, 100}) {
            byte[] binary = new Rumble().request(Rumble.ON_WITHOUT_LEVEL, strength, 0);
            long value = 0;
            for (int i = 6; i >= 2; i--) value = (value << 8) | (binary[i] & 255);
            assert (value >> 30) == 180 * strength / 100;
            assert ((value >> 10) & 1023) == 180 * strength / 100;
            for (int level = 1; level <= 255; level++) {
                int high = 256 - level;
                Rumble motor = new Rumble();
                byte[] packet = motor.request(Rumble.levels(level, high), strength, 0);
                for (int offset = 2; offset < 17; offset += 5) {
                    long sample = 0;
                    for (int i = 4; i >= 0; i--) sample = (sample << 8) | (packet[offset+i] & 255);
                    double scale = 180.0 / 255;
                    assert (sample & 1023) == 0x187;
                    assert ((sample >> 10) & 1023) == Math.round(high * scale);
                    assert ((sample >> 20) & 1023) == 0x112;
                    assert (sample >> 30) == Math.round(level * scale);
                }
            }
        }
        Rumble motor = new Rumble();
        assert motor.request(Rumble.ON_WITHOUT_LEVEL, 0, 0) == null;
        assert motor.request(Rumble.FULL, Rumble.DEFAULT_FALLBACK_PERCENT, 0) != null;
        motor.sent(0);
        assert motor.refreshAt() == 24;
        assert motor.request(Rumble.FULL, 25, 5) == null;
        assert motor.request(0, 25, 6) != null;
        motor.sent(6);
        assert motor.refreshAt() == Long.MAX_VALUE;
        assert motor.request(0, 25, 7) == null;
        System.out.println("OK: both Joy-Con bands, game strengths, on/off fallback, zero and immediate stop");
    }

    private static void enhanced() {
        Rumble.Envelope effect = new Rumble.Envelope();
        int last = 0;
        for (int i = 0; i <= 255; i++) {
            int out = effect.apply(i, true, i);
            assert out >= i && out >= last && out <= 255;
            last = out;
        }
        int[] in = {13, 26, 64, 128, 255};
        int[] expected = {38, 64, 102, 153, 255};
        for (int i = 0; i < in.length; i++) {
            int pair = Rumble.levels(in[i], in[i]);
            assert effect.apply(pair, false, 300) == pair;
            assert effect.apply(pair, true, 310) == Rumble.levels(expected[i], expected[i]);
        }
        assert effect.apply(Rumble.levels(26, 13), true, 330) == Rumble.levels(64, 38);
        int start = effect.apply(0, true, 380);
        assert start == Rumble.levels(64, 38);
        assert effect.apply(0, true, 428) == Rumble.levels(32, 19);
        assert effect.apply(0, true, 476) == 0;
        assert effect.apply(0, true, 490) == 0;
        effect.apply(26, true, 500);
        assert effect.apply(0, true, 550) != 0;
        assert effect.apply(13, true, 575) == 38;
        assert effect.apply(0, false, 576) == 0;
        assert effect.apply(0, true, 577) == 0;
        assert effect.apply(Rumble.ON_WITHOUT_LEVEL, true, 580) == Rumble.ON_WITHOUT_LEVEL;
        assert effect.apply(0, true, 590) == 0;
        System.out.println("OK: enhanced curve, band separation, fade, retrigger, mute and on/off fallback");
    }

    private static void motion() throws IOException {
        MotionRumble reader = new MotionRumble();
        reader.accept(3);
        assert reader.levels == Rumble.ON_WITHOUT_LEVEL;
        reader.accept(2);
        assert reader.levels == 0;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int strong = 0; strong <= 255; strong++) {
            for (int weak = 0; weak <= 255; weak++) {
                out.reset();
                MotionRumble.write(out, strong, weak);
                int oldState = -1;
                for (byte b : out.toByteArray()) {
                    assert b > 1;
                    if (b <= 3) oldState = b;
                    reader.accept(b);
                }
                assert oldState == (strong + weak == 0 ? 2 : 3);
                assert reader.levels == Rumble.levels(strong, weak);
            }
        }
        System.out.println("OK: motion feedback, all motor values and older helpers in both directions");
    }
}
