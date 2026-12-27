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
    static void show(Setup activity) {
        new AlertDialog.Builder(activity).setTitle("Offline motion")
            .setMessage("The Thor can start motion without Shizuku or Wi-Fi. This uses administrator access at startup. It stops using that access before it reads your controls. Only run a file you save here.")
            .setPositiveButton("Save setup file", (d,i) -> save(activity, true))
            .setNeutralButton("Save removal file", (d,i) -> save(activity, false))
            .setNegativeButton("Cancel",null).show();
    }

    private static void save(Setup activity, boolean install) {
        String action = install ? "Install" : "Remove";
        try {
            // Thor settings runs each line in a new shell. Use one command and
            // load the setup logic only from the exact APK that wrote this file.
            String hash = digest(activity.getPackageCodePath());
            String script = "p=$(pm path dev.joycon2.driver|cut -c9-);h="+hash+
                ";[ \"$(sha256sum \"$p\"|cut -c1-64)\" = \"$h\" ]&&unzip -p \"$p\" assets/offline-"+
                (install ? "install" : "remove")+".sh";
            if (install) {
                int uid = Os.getuid();
                if (uid < 10000 || uid > 19999) throw new IOException("Use the primary Android user");
                File dir = activity.createDeviceProtectedStorageContext().getFilesDir();
                long inode = Os.stat(dir.getPath()).st_ino;
                script += "|sed \"s/@UID@/"+uid+"/g;s/@INODE@/"+inode+"/g;s/@HASH@/$h/g\"";
            }
            script += "|sh\n";
            if (script.length() > 255) throw new IOException("Setup line too long");
            String file = write(activity,action+"JoyMotion.sh",script);
            if (install) activity.getSharedPreferences("pad",0).edit().putBoolean("peanutsMotion",true).apply();
            new AlertDialog.Builder(activity).setTitle("Saved to Downloads")
                .setMessage("In the Thor settings, choose Run script as Root. Select "+file+
                    ", then restart the Thor. "+(install ? "If you already have a startup script, keep it. This file will leave it alone." : "This removes offline startup."))
                .setPositiveButton("OK",null).show();
        } catch (Exception error) {
            Log.w("OfflineSetup","Could not save file",error);
            new AlertDialog.Builder(activity).setMessage("Could not save the file to Downloads.")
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
