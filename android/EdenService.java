package dev.joycon2.driver;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Intent;
import android.hardware.input.InputManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;
import android.util.Log;
import android.view.InputDevice;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileReader;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Optional service. Reserve Eden's first external slot only while the Thor is playing alone. */
public final class EdenService extends AccessibilityService implements InputManager.InputDeviceListener {
    private static final String EDEN = "dev.eden.eden_emulator";
    private static final String ODIN = "Odin Controller";
    private static volatile EdenService active;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable check = this::refresh;
    private final Runnable loading = this::refresh;
    private final Runnable start = this::startPad;
    private int loadingWindow = -1;
    private int attempts;
    private InputManager input;
    private StylePanel panel;
    private Thread worker;
    private boolean tried;

    static boolean supported() {
        return "AYN Thor".equals(Build.MODEL) && "Thor_V1.0.0.377_20260206_165408_user".equals(Build.DISPLAY);
    }

    static boolean connected() {
        return active != null;
    }

    static void driverChanged() {
        if (active != null) active.changed();
    }

    @Override protected void onServiceConnected() {
        if (!supported()) {
            disableSelf();
            return;
        }
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        android.content.ComponentName component = home.resolveActivity(getPackageManager());
        if (component != null) launcher = component.getPackageName();
        motionWindow = MotionWindow.READY;
        panel = new StylePanel(this, main);
        input = getSystemService(InputManager.class);
        input.registerInputDeviceListener(this, main);
        active = this;
        changed();
    }

    private void changed() {
        if (active == this && !main.hasCallbacks(check)) main.postDelayed(check, 80);
    }

    private String launcher = "";
    static volatile MotionWindow motionWindow = MotionWindow.OTHER;
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if(event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && event.getPackageName()!=null){
            MotionWindow next=motionWindow.changed(event.getDisplayId(), event.getPackageName().toString(),
                String.valueOf(event.getClassName()), launcher);
            if (next!=motionWindow) Log.i("JoyConDriver","Motion window "+next);
            motionWindow=next;
        }
        changed();
    }
    @Override public void onInputDeviceRemoved(int id) { changed(); }
    @Override public void onInputDeviceChanged(int id) { changed(); }
    @Override public void onInputDeviceAdded(int id) {
        if (!alone()) stop();
        changed();
    }

    // Check before creating any gamepad. Home may already have focus at service startup.
    static MotionWindow beforePair() throws InterruptedException {
        EdenService service = active;
        if (service == null || motionWindow != MotionWindow.OTHER) return motionWindow;
        java.util.concurrent.CountDownLatch checked = new java.util.concurrent.CountDownLatch(1);
        service.main.post(() -> {
            try {
                if (service == active && motionWindow == MotionWindow.OTHER) service.checkHomeOnConnection();
            } finally {
                checked.countDown();
            }
        });
        checked.await(500, java.util.concurrent.TimeUnit.MILLISECONDS);
        return motionWindow;
    }

    private void checkHomeOnConnection() {
        for (AccessibilityWindowInfo window : getWindows()) {
            if (!window.isFocused() || window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = window.getRoot();
            if (root != null && root.getPackageName() != null) {
                motionWindow = motionWindow.onPairConnected(root.getPackageName().toString(), launcher);
                if (motionWindow != MotionWindow.OTHER) Log.i("JoyConDriver", "Controller window " + motionWindow);
            }
            return;
        }
    }

    private boolean playing() {
        if (!getSystemService(PowerManager.class).isInteractive()) return false;
        if (getSystemService(KeyguardManager.class).isKeyguardLocked()) return false;
        for (AccessibilityWindowInfo window : getWindows()) {
            if (!window.isFocused() || !"Eden".equals(String.valueOf(window.getTitle()))) continue;
            AccessibilityNodeInfo root = window.getRoot();
            if (root != null && EDEN.equals(root.getPackageName()) &&
                    !root.findAccessibilityNodeInfosByViewId(EDEN + ":id/surface_input_overlay").isEmpty()) {
                return true;
            }
            // Eden can finish loading the game inside the same window without another focus event.
            if (loadingWindow != window.getId()) {
                loadingWindow = window.getId();
                attempts = 0;
            }
            if (attempts < 30 && !main.hasCallbacks(loading)) {
                attempts++;
                main.postDelayed(loading, 500);
            }
            return false;
        }
        return false;
    }

    private boolean motionProfile() {
        return getSharedPreferences("pad", 0).getBoolean("peanutsMotion", false);
    }

    private boolean alone() {
        boolean thor = false;
        for (int id : input.getInputDeviceIds()) {
            InputDevice device = input.getInputDevice(id);
            if (device == null) continue;
            String name = device.getName();
            if (ODIN.equals(name)) thor = true;
            else if (worker != null && CombinedPad.matches(device, 1)) continue;
            else if (Pad.SLIDER_PAD.equals(name) && motionProfile()) continue;
            else if (Pad.BUILT_IN.equals(name)) {
                if (worker == null) return false;
            } else if (name.startsWith(Pad.PREFIX) || device.supportsSource(InputDevice.SOURCE_JOYSTICK)) {
                return false;
            }
        }
        return thor;
    }

    boolean wantsBuiltIn() {
        return active == this && Bridge.running && alone();
    }

    boolean needed() {
        return wantsBuiltIn() && playing();
    }

    private void refresh() {
        if (panel.busy()) return;
        if (!needed()) {
            stop();
            return;
        }
        motionWindow = MotionWindow.EDEN;
        // Give an existing Thor Slider pad time to register before taking the slot.
        if (worker == null && !tried && !main.hasCallbacks(start)) main.postDelayed(start, 180);
    }

    private void startPad() {
        if (worker != null || tried || panel.busy() || !needed()) return;
        tried = true;
        worker = new Thread(this::runPad, "Eden Player 1");
        worker.start();
    }

    private void stop() {
        main.removeCallbacks(start);
        tried = false;
        if (worker != null) worker.interrupt();
    }

    @Override public void onInterrupt() { stop(); }

    @Override public boolean onUnbind(Intent intent) {
        motionWindow=MotionWindow.OTHER;
        if (active == this) active = null;
        if (input != null) input.unregisterInputDeviceListener(this);
        if (panel != null) panel.close();
        main.removeCallbacksAndMessages(null);
        stop();
        return super.onUnbind(intent);
    }

    void retry() {
        tried = false;
        changed();
    }

    private static boolean odin() throws IOException {
        try (BufferedReader in = new BufferedReader(new FileReader("/sys/class/input/event9/device/name"))) {
            return ODIN.equals(in.readLine());
        }
    }

    private void runPad() {
        Thread current = Thread.currentThread();
        FileDescriptor device = null;
        try {
            if (!odin() || current.isInterrupted()) return;
            device = Os.open("/dev/input/event9", OsConstants.O_RDONLY | OsConstants.O_CLOEXEC, 0);
            if (!odin() || current.isInterrupted()) return;
            if (motionProfile()) {
                if (usePlayerOne(device)) return;
                if (Pad.hasFallback()) return;
            }
            try (Pad pad = Pad.builtIn()) {
                read(device, pad, null);
            }
        } catch (InterruptedException stopped) {
            current.interrupt();
        } catch (ErrnoException e) {
            if (device == null && e.errno == OsConstants.EACCES && !current.isInterrupted()) {
                main.post(() -> {
                    if (worker == current && needed()) panel.start();
                });
            } else Log.w("JoyConDriver", "Eden controller unavailable", e);
        } catch (IOException e) {
            Log.w("JoyConDriver", "Eden controller unavailable", e);
        } finally {
            if (device != null) try { Os.close(device); } catch (ErrnoException ignored) {}
            main.post(() -> {
                if (worker == current) worker = null;
                if (!tried) changed();
            });
        }
    }

    private static boolean usePlayerOne(FileDescriptor device) throws InterruptedException, IOException, ErrnoException {
        // The Thor may remove the previous controller while the new one is registering.
        for (int attempt = 0; attempt < 3; attempt++) {
            try (CombinedPad motion = CombinedPad.startOffline(1)) {
                if (motion == null) return false;
                for (int i = 0; i < 100 && motion.live && !motion.ready; i++) Thread.sleep(25);
                if (motion.ready && motion.live) {
                    read(device, null, motion);
                    return true;
                }
            }
            Thread.sleep(100);
        }
        return false;
    }

    private static void read(FileDescriptor fd, Pad pad, CombinedPad motion) throws IOException, ErrnoException {
        ByteBuffer data = ByteBuffer.allocate(24 * 64).order(ByteOrder.LITTLE_ENDIAN);
        StructPollfd poll = new StructPollfd();
        poll.fd = fd;
        poll.events = (short) OsConstants.POLLIN;
        StructPollfd[] fds = {poll};
        ThorButtons buttons = new ThorButtons();
        long sent = 0;
        reading: while (!Thread.currentThread().isInterrupted() && (motion != null ? motion.live : pad.process.isAlive())) {
            // The motion helper closes the controller after four seconds of silence.
            if (motion != null && android.os.SystemClock.elapsedRealtime() - sent >= 1000) {
                motion.sendBuiltIn(buttons);
                sent = android.os.SystemClock.elapsedRealtime();
            }
            if (Os.poll(fds, 35) == 0) continue;
            if ((poll.revents & OsConstants.POLLIN) == 0) break;
            data.clear();
            int bytes = Os.read(fd, data);
            if (bytes <= 0) break;
            for (int pos = 0; pos + 24 <= bytes; pos += 24) {
                int type = data.getShort(pos + 16);
                int code = data.getShort(pos + 18);
                if (Thread.currentThread().isInterrupted()) break reading;
                if (type == 0 && code == 0) {
                    if (motion == null) pad.send(buttons.report());
                    else motion.sendBuiltIn(buttons);
                }
                else buttons.accept(type, code, data.getInt(pos + 20));
            }
        }
        buttons.clear();
        if (motion == null) pad.send(buttons.report());
        else if (motion.live) motion.sendBuiltIn(buttons);
    }
}
