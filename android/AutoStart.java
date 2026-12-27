package dev.joycon2.driver;

import android.content.*;

public final class AutoStart extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        String action=intent.getAction();
        if(!Intent.ACTION_BOOT_COMPLETED.equals(action) &&
           !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        if (!Bridge.shouldStart(context, false)) return;
        JoyRadio.log("Starting for saved controllers after "+action);
        context.startForegroundService(new Intent(context,Bridge.class).setAction("listen"));
    }
}
