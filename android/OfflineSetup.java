package dev.joycon2.driver;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.system.Os;
import android.util.Log;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

final class OfflineSetup {
    // A file only applies to the APK that created it. Stop offering it after restart or update.
    static boolean pending(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("pad",0);
        return context.getPackageCodePath().equals(prefs.getString("fileSource",null)) &&
            prefs.getInt("fileBoot",-1) == android.provider.Settings.Global.getInt(
                context.getContentResolver(),android.provider.Settings.Global.BOOT_COUNT,-2);
    }

    private static final File DIR = new File("/data/joycon2-setup");

    static boolean installed() { return new File(DIR,"start").isFile(); }
    static boolean hasPeers() { return new File(DIR,"peers").isFile(); }
    static boolean previous() { return new File(DIR,"previous").isFile(); }

    // The installer writes these records as root. Only this app's group may read them.
    static String[] controllers(Context context) {
        try {
            String[] ids = read("peers").split("\n");
            if (ids.length != 3 || !new Reconnect.PairRequest(ids[0],ids[1],ids[2]).matches(ids[1],ids[2])) return null;
            SharedPreferences prefs = context.getSharedPreferences("pad",0);
            if (!ids[1].equalsIgnoreCase(prefs.getString("device0","")) ||
                !ids[2].equalsIgnoreCase(prefs.getString("device1",""))) return null;
            return ids;
        } catch (Exception unavailable) {
            return null;
        }
    }

    static boolean ready(Context context) {
        try {
            int boot = android.provider.Settings.Global.getInt(context.getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT);
            return Integer.toString(boot).equals(read("ready").trim());
        } catch (Exception unavailable) {
            return false;
        }
    }

    private static String read(String name) throws Exception {
        File file = new File(DIR,name);
        android.system.StructStat info = Os.lstat(file.getPath());
        if (info.st_uid != 0 || info.st_gid != Os.getuid() || info.st_size > 80 ||
            !android.system.OsConstants.S_ISREG(info.st_mode)) throw new IOException("Unexpected setup file");
        return new String(java.nio.file.Files.readAllBytes(file.toPath()),StandardCharsets.US_ASCII);
    }

    static void confirmRemoval(Setup activity) {
        boolean restore = previous();
        String title = restore ? "Restore the previous setup?" : "Remove setup?";
        String action = restore ? "The Thor will use your previous setup after you restart." :
            "After you restart, hold SYNC to connect. Motion in Peanuts and Banana will stop.";
        prompt(activity,title,action+" Your saved pairings will stay the same.","Save removal file",false,false);
    }

    private static void prompt(Setup activity,String title,String body,String save,boolean install,boolean both) {
        MenuPrompt dialog = new MenuPrompt(activity,title,body,"Cancel",save,() -> save(activity,install,both));
        dialog.dismissAfterConfirm();
        dialog.show();
    }

    static void confirm(Setup activity, boolean both) {
        SharedPreferences prefs = activity.getSharedPreferences("pad",0);
        if (both && (Protocol.address(prefs.getString("device0",null)) == null ||
                     Protocol.address(prefs.getString("device1",null)) == null)) {
            MenuPrompt guide = new MenuPrompt(activity,"Connect both Joy-Cons first",
                "Hold SYNC on each Joy-Con. Release it when the lights flash. Try again once both connect.",
                "Back","Show me where",activity::showConnectionGuide);
            guide.dismissAfterConfirm();
            guide.show();
            return;
        }
        String radio = both ? "\n\nBluetooth briefly disconnects at startup. The driver handles Bluetooth traffic locally. Nearby devices may see your Thor’s permanent address when a Joy-Con wakes." : "";
        String title = both ? "Set up reconnect and motion?" : "Set up motion only?";
        String message = "Run the file once to set up the driver. After each restart, the Thor uses administrator access to start these features."+
            radio+"\n\nSave your game first. If setup fails, Bluetooth or the controls may stop working.";
        prompt(activity,title,message,"Save setup file",true,both);
    }

    private static void save(Setup activity, boolean install, boolean both) {
        String action = install ? "Install" : "Remove";
        try {
            // The Thor executes one line at a time. Refuse a stale file after an app update.
            String hash = digest(activity.getPackageCodePath());
            String script = "p=$(pm path dev.joycon2.driver|cut -c9-);h="+hash+
                ";[ \"$(sha256sum \"$p\"|cut -c1-64)\" = \"$h\" ]&&unzip -p \"$p\" assets/offline-"+
                (install ? "install" : "remove")+".sh|sh -s";
            if (install) {
                int uid = Os.getuid();
                if (uid < 10000 || uid > 19999) throw new IOException("Use the primary Android user");
                File dir = activity.createDeviceProtectedStorageContext().getFilesDir();
                long inode = Os.stat(dir.getPath()).st_ino;
                script += " $h "+uid+" "+inode+(both ? " both" : " motion");
            } else script += installed() ? " shared" : " legacy";
            script += "\n";
            if (script.length() > 255) throw new IOException("Setup line too long");
            String file = write(activity,action+"JoyCon.sh",script);
            SharedPreferences prefs = activity.getSharedPreferences("pad",0);
            SharedPreferences.Editor edit = prefs.edit();
            edit.putString("setupFile",file);
            edit.putBoolean("installFile",install);
            edit.putString("fileSource",activity.getPackageCodePath());
            int boot = android.provider.Settings.Global.getInt(activity.getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT,-1);
            edit.putInt("fileBoot",boot);
            if (install) {
                edit.putBoolean("motionSetupSaved",true);
                edit.putBoolean("offerPairAfterSetup",both);
                if (!prefs.contains("peanutsMotion")) edit.putBoolean("peanutsMotion",true);
            }
            edit.apply();
            activity.showFileGuide();
        } catch (Exception error) {
            Log.w("OfflineSetup","Could not save file",error);
            new AlertDialog.Builder(activity).setMessage("Couldn’t save the file to Downloads. Check that you have space on the Thor, then try again.")
                .setPositiveButton("OK",null).show();
        }
    }

    private static String write(Context context, String name, String script) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME,name);
        values.put(MediaStore.Downloads.MIME_TYPE,"application/x-sh");
        values.put(MediaStore.Downloads.IS_PENDING,1);
        Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
        if (uri == null) throw new IOException("Downloads unavailable");
        try {
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) throw new IOException("No file");
                out.write(script.getBytes(StandardCharsets.UTF_8));
            }
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING,0);
            resolver.update(uri,values,null,null);
            try (android.database.Cursor cursor = resolver.query(uri,new String[]{MediaStore.Downloads.DISPLAY_NAME},null,null,null)) {
                if (cursor != null && cursor.moveToFirst()) return cursor.getString(0);
            }
            return name;
        } catch (IOException | RuntimeException error) {
            resolver.delete(uri,null,null);
            throw error;
        }
    }

    private static String digest(String path) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        try (InputStream file = new FileInputStream(path)) {
            byte[] bytes = new byte[16384];
            for (int count; (count = file.read(bytes)) > 0;) sha.update(bytes,0,count);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : sha.digest()) hex.append(String.format("%02x",b & 255));
        return hex.toString();
    }
}
