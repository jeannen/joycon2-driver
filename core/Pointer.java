package dev.joycon2.driver;

// Only use the optical sensor after several consecutive reports on a surface.
final class Pointer {
    private int previousX, previousY, samples, down, travel;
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
        if (dx != 0 && Math.abs(dx) < 512) events += "2,0," + dx + ",";
        if (dy != 0 && Math.abs(dy) < 512) events += "2,1," + dy + ",";
        if (Math.abs(half.y) > 750 && now >= scrollAt) {
            events += "2,8," + (half.y < 0 ? 1 : -1) + ",";
            scrollAt = now + 130;
        }
        return events;
    }
}
