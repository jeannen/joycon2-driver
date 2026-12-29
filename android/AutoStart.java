package dev.joycon2.driver;

import android.content.*;

public final class AutoStart extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        String action=intent.getAction();
        if(!Intent.ACTION_BOOT_COMPLETED.equals(action) &&
           !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        resumeListening(context, action);
    }

    static void resumeListening(Context context, String reason) {
        if (Bridge.running || !Bridge.shouldStart(context, false)) return;
        Intent listen = new Intent(context, Bridge.class).setAction("listen");
        try {
            context.startForegroundService(listen);
            JoyRadio.log("Requested listener for saved controllers after " + reason);
        } catch (IllegalStateException | SecurityException denied) {
            android.util.Log.w("JoyConDriver", "Android blocked listener startup after " + reason, denied);
        }
    }
}
