package dev.joycon2.driver;

// Only use the optical sensor after several consecutive reports on a surface.
final class Pointer {
    private int previousX, previousY, samples, down, travel;
    private int moveX, moveY, wheel;
    private long last, scrollAt;
    private boolean armed;
    boolean active;

    String release() {
        active = armed = false;
        samples = travel = 0;
        return buttons(0);
    }

    private String buttons(int pressed) {
        if (down == pressed) return "";
        StringBuilder events = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            if (((pressed ^ down) & (1 << i)) != 0)
                events.append("1,").append(272+i).append(',').append((pressed >> i) & 1).append(',');
        }
        down = pressed;
        return events.toString();
    }

    static boolean onSurface(byte[] frame, boolean active) {
        int cover = frame[20] & 255, quality = Protocol.word(frame,22);
        return active ? cover < 250 && quality < 320 : cover <= 240 && quality <= 255;
    }

    String sample(byte[] frame, Buttons.Half half, boolean left, long now) {
        if (!onSurface(frame,active) || (now-last > 100 && active)) return release();
        if (now-last > 100) samples = travel = 0;
        last = now;
        int x = Protocol.word(frame,16), y = Protocol.word(frame,18);
        int dx = (short)(x - previousX), dy = (short)(y - previousY);
        previousX = x;
        previousY = y;
        int pressed = (half.face >> 6) | ((half.aux & (left ? 8 : 4)) != 0 ? 4 : 0);
        if (!active) {
            // A covered lens alone must never take the shoulder buttons away.
            if (pressed != 0 || half.x != 0 || half.y != 0) return release();
            if (++samples == 1) return "";
            if (Math.abs(dx) < 512 && Math.abs(dy) < 512) travel += Math.abs(dx)+Math.abs(dy);
            if (samples < 3 || travel < 8) return "";
            active = true;
        }
        if (pressed == 0) armed = true;
        String events = buttons(armed ? pressed : 0);
        moveX = Math.abs(dx) < 512 ? dx : 0;
        moveY = Math.abs(dy) < 512 ? dy : 0;
        if (moveX != 0) events += "2,0," + moveX + ",";
        if (moveY != 0) events += "2,1," + moveY + ",";
        wheel = 0;
        if (Math.abs(half.y) > 750 && now >= scrollAt) {
            wheel = half.y < 0 ? 1 : -1;
            events += "2,8," + wheel + ",";
            scrollAt = now + 130;
        }
        return events;
    }

    // Keep test clicks local. The driver and the display read the same sample under this lock.
    static final class Test {
        private final Pointer[] pointers = {new Pointer(), new Pointer()};
        private int owner = -1;
        int x, y, buttons, scroll;
        long scrollUntil;
        final long[] clickUntil = new long[3];

        int side(long now) {
            return owner >= 0 && now - pointers[owner].last <= 200 ? owner : -1;
        }

        synchronized void sample(int index, byte[] frame, Buttons.Half half, long now) {
            if (owner >= 0 && side(now) < 0) {
                pointers[owner].release();
                owner = -1;
            }
            Pointer pointer = pointers[index];
            if (owner >= 0 && owner != index) {
                pointer.release();
                return;
            }
            if (frame == null || !half.ready || half.inGrip(now)) pointer.release();
            else pointer.sample(frame,half,index == 0,now);
            if (!pointer.active) {
                owner = -1;
                return;
            }
            if (owner != index) {
                x = y = scroll = 0;
                java.util.Arrays.fill(clickUntil,0);
                owner = index;
            }
            x = Math.max(-180,Math.min(180,x + pointer.moveX));
            y = Math.max(-84,Math.min(84,y + pointer.moveY));
            buttons = pointer.down;
            for (int i=0; i<3; i++)
                if ((buttons & (1<<i)) != 0) clickUntil[i] = now + 160;
            if (pointer.wheel != 0) {
                scroll = pointer.wheel;
                scrollUntil = now + 260;
            }
        }
    }
}
