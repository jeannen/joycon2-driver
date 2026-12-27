package dev.joycon2.driver;

import android.os.HandlerThread;
import android.os.MessageQueue;
import android.os.ParcelFileDescriptor;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import static android.os.MessageQueue.OnFileDescriptorEventListener.*;

// Only gamepads use this connection. The system handles all other devices.
final class EffectPad implements AutoCloseable {
    private static native int create(String name, int vendor, int product, int[] keys, int[] axes, int count);
    private static native int receive(int fd, int[] event);

    private final ParcelFileDescriptor device;
    private final OutputStream output;
    private final HandlerThread reader = new HandlerThread("Joy-Con effects");
    private final int[] event = new int[6];
    private final int[] previous = new int[Buttons.KEYS.length + Buttons.AXES.length];
    private final ByteBuffer buffer = ByteBuffer.allocate(24 * (previous.length + 1)).order(ByteOrder.LITTLE_ENDIAN);
    final Effects effects = new Effects();
    private boolean closed;

    static EffectPad open(String name, int vendor, int product) {
        try {
            System.loadLibrary("joycon_effects");
            int fd = create(name, vendor, product, Buttons.KEYS, Buttons.AXES, Effects.COUNT);
            if (fd >= 0) return new EffectPad(fd);
        } catch (UnsatisfiedLinkError unavailable) {
            // Android builds without the native adapter still get on/off feedback.
        }
        JoyRadio.log("Using on/off gamepad vibration");
        return null;
    }

    private EffectPad(int fd) {
        device = ParcelFileDescriptor.adoptFd(fd);
        output = new ParcelFileDescriptor.AutoCloseOutputStream(device);
        reader.start();
        MessageQueue queue = reader.getLooper().getQueue();
        queue.addOnFileDescriptorEventListener(device.getFileDescriptor(), EVENT_INPUT,
            (ignored, flags) -> readEffect(flags));
    }

    private synchronized int readEffect(int flags) {
        if (closed) return 0;
        int status = receive(device.getFd(), event);
        if (status < 0 || (flags & EVENT_ERROR) != 0) {
            close();
            return 0;
        }
        if (status > 0) {
            effects.accept(event, JoyRadio.now());
            Session.feedbackChanged();
        }
        return EVENT_INPUT;
    }

    private void append(int type, int code, int value) {
        // Linux input_event starts with two native-width time fields.
        buffer.putLong(0);
        if (android.os.Process.is64Bit()) buffer.putLong(0);
        buffer.putShort((short)type).putShort((short)code).putInt(value);
    }

    synchronized void send(int[] state) throws IOException {
        if (closed) throw new IOException("Gamepad closed");
        buffer.clear();
        int keys = Buttons.KEYS.length;
        for (int i = 0; i < state.length; i++) {
            if (previous[i] == state[i]) continue;
            if (i < keys) append(1, Buttons.KEYS[i], state[i]);
            else append(3, Buttons.AXES[i - keys], state[i]);
            previous[i] = state[i];
        }
        append(0, 0, 0);
        output.write(buffer.array(), 0, buffer.position());
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        reader.getLooper().getQueue().removeOnFileDescriptorEventListener(device.getFileDescriptor());
        reader.quit();
        try { output.close(); } catch (IOException ignored) {}
    }
}
