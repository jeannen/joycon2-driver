package dev.joycon2.driver;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;
import java.util.List;

/** Operate only the Thor's English Controller style tile, once per boot on a failed open. */
final class StylePanel {
    private static final String UI = "com.android.systemui";
    private static final int EXTRA_VIEWS = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
    private final EdenService service;
    private final Handler main;
    private final Runnable poll = this::advance;
    private ControllerStyle cycle;
    private long deadline;
    private int previousFlags;
    private boolean opened;

    StylePanel(EdenService service, Handler main) {
        this.service = service;
        this.main = main;
    }

    boolean busy() { return cycle != null; }

    void start() {
        if (busy() || !service.needed()) return;
        int boot = Settings.Global.getInt(service.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        SharedPreferences prefs = service.getSharedPreferences("pad", 0);
        if (boot < 0 || prefs.getInt("edenStyleBoot", -1) == boot) return;
        if (!prefs.edit().putInt("edenStyleBoot", boot).commit()) return;
        AccessibilityServiceInfo info = service.getServiceInfo();
        previousFlags = info.flags;
        // The tile's two labels are hidden from the normal accessibility tree on firmware 377.
        info.flags |= EXTRA_VIEWS;
        service.setServiceInfo(info);
        cycle = new ControllerStyle();
        opened = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS);
        if (!opened) {
            finish(false);
            return;
        }
        deadline = SystemClock.uptimeMillis() + 5000;
        main.postDelayed(poll, 500);
    }

    private AccessibilityNodeInfo tile() {
        for (AccessibilityWindowInfo window : service.getWindows()) {
            if (!window.isFocused() || window.getType() != AccessibilityWindowInfo.TYPE_SYSTEM) continue;
            AccessibilityNodeInfo root = window.getRoot();
            if (root == null || !UI.equals(root.getPackageName())) continue;
            for (AccessibilityNodeInfo label : root.findAccessibilityNodeInfosByViewId(UI + ":id/tile_label")) {
                if (!label.isVisibleToUser() || !"Controller style".equals(String.valueOf(label.getText()))) continue;
                AccessibilityNodeInfo parent = label.getParent();
                if (parent == null) return null;
                AccessibilityNodeInfo tile = parent.getParent();
                if (tile == null || !tile.isClickable() || !tile.isEnabled() || !tile.isVisibleToUser()) return null;
                if (UI.equals(tile.getPackageName()) && "android.widget.LinearLayout".equals(tile.getClassName())) return tile;
            }
        }
        return null;
    }

    private void advance() {
        if (!busy()) return;
        if (SystemClock.uptimeMillis() >= deadline || service.getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            finish(false);
            return;
        }
        AccessibilityNodeInfo tile = tile();
        if (tile == null) {
            main.postDelayed(poll, 120);
            return;
        }
        List<AccessibilityNodeInfo> labels = tile.findAccessibilityNodeInfosByViewId(UI + ":id/app_label");
        if (labels.size() != 1 || !labels.get(0).isVisibleToUser()) {
            finish(false);
            return;
        }
        // Once the first click has landed, finish returning to Standard even if a Joy-Con arrives.
        String label = String.valueOf(labels.get(0).getText());
        ControllerStyle.Action action = cycle.next(label, service.wantsBuiltIn());
        switch (action) {
            case CLICK:
                if (!tile.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    finish(false);
                    return;
                }
                main.postDelayed(poll, 450);
                break;
            case WAIT:
                main.postDelayed(poll, 120);
                break;
            case COMPLETE:
                finish(true);
                break;
            case CANCEL:
                finish(false);
                break;
        }
    }

    void close() {
        if (!busy()) return;
        main.removeCallbacks(poll);
        if (opened && tile() != null) {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);
        }
        AccessibilityServiceInfo info = service.getServiceInfo();
        if (info != null) {
            info.flags = previousFlags;
            service.setServiceInfo(info);
        }
        cycle = null;
    }

    private void finish(boolean success) {
        boolean changed = cycle.started();
        close();
        JoyRadio.log(success ? "Eden controller returned to Standard" : "Eden controller switch stopped");
        if (!success && changed) {
            Toast.makeText(service, "Check Controller style in Quick Settings. Choose Standard.", Toast.LENGTH_LONG).show();
        }
        main.postDelayed(service::retry, 400);
    }
}
