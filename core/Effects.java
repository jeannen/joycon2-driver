package dev.joycon2.driver;

// Android uploads each effect separately from the command to start or stop it.
final class Effects {
    static final int COUNT = 8;
    static final int UPLOAD = 1, PLAY = 2, ERASE = 3;
    private static final class Effect {
        int strong, weak, delay, length;
        long start, end;

        boolean active(long now) {
            if (now < start || now >= end) return false;
            long period = delay + length;
            return period != 0 && (now - start) % period >= delay;
        }
    }
    private final Effect[] slots = new Effect[COUNT];

    synchronized void accept(int[] event, long now) {
        int id = event[1];
        if (id < 0 || id >= COUNT) return;
        Effect slot = slots[id];
        if (event[0] == ERASE) {
            slots[id] = null;
        } else if (event[0] == UPLOAD) {
            if (slot == null) slots[id] = slot = new Effect();
            slot.strong = event[2] >>> 8;
            slot.weak = event[3] >>> 8;
            slot.delay = event[4];
            slot.length = event[5];
        } else if (event[0] == PLAY && slot != null) {
            slot.start = now;
            long count = Math.max(0, event[2]);
            slot.end = now + count * (slot.delay + slot.length);
        }
    }

    // Wake at the start or end of a pulse even if the controller is idle.
    synchronized long nextChange(long now) {
        long next = Long.MAX_VALUE;
        for (Effect effect : slots) {
            if (effect == null || now >= effect.end || effect.length == 0) continue;
            long period = effect.delay + effect.length;
            long position = (now - effect.start) % period;
            long boundary = position < effect.delay ? effect.delay : period;
            next = Math.min(next, Math.min(effect.end, now + boundary - position));
        }
        return next;
    }

    synchronized int levels(long now) {
        int strong = 0, weak = 0;
        for (Effect effect : slots) {
            if (effect == null || !effect.active(now)) continue;
            strong = Math.max(strong, effect.strong);
            weak = Math.max(weak, effect.weak);
        }
        return Rumble.levels(strong, weak);
    }
}
