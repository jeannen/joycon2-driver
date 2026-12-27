package dev.joycon2.driver;

import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.system.Os;
import android.util.Log;
import java.io.*;
import java.util.zip.ZipFile;

// The Thor starts a pinned copy. Never run an updated APK as administrator.
public final class OfflineMotion {
    static final String ADDRESS = "dev.joycon2.driver.motion.v1";
    private static final String VM = "/system/bin/app_process";
    private static final int HID_GROUP = 3011;
    private static final String TAG = "OfflineMotion";
    private static final String DIRECTORY = "/data/user_de/0/dev.joycon2.driver/files";

    public static void main(String[] args) throws Exception {
        if (args.length != 2) return;
        int uid = Integer.parseInt(args[0]);
        long inode = Long.parseLong(args[1]);
        if (uid < 10000 || uid > 19999 || inode <= 0) return;
        if (Os.getuid() == 0) {
            Os.setgid(HID_GROUP);
            Os.setuid(uid);
            if (Os.getuid() != uid || Os.getgid() != HID_GROUP) return;
            Os.execv(VM, new String[]{VM, "/system/bin", "--nice-name=joycon2-motion",
                OfflineMotion.class.getName(), args[0], args[1]});
            return;
        }
        if (Os.getuid() != uid || Os.getgid() != HID_GROUP) return;
        if (Os.stat(DIRECTORY).st_ino != inode) return;
        try (LocalServerSocket server = new LocalServerSocket(ADDRESS)) {
            Log.i(TAG,"Offline motion ready");
            while (true) {
                try (LocalSocket socket = server.accept()) {
                    if (socket.getPeerCredentials().getUid() != uid) continue;
                    if (Os.stat(DIRECTORY).st_ino != inode) return;
                    socket.setSoTimeout(1000);
                    if (socket.getInputStream().read() == 1) serve(socket);
                } catch (EOFException done) {
                    Log.i(TAG,"Controller disconnected");
                } catch (IOException error) {
                    Log.w(TAG,"Controller unavailable",error);
                }
            }
        }
    }

    private static void serve(LocalSocket socket) throws IOException {
        Process hid = new ProcessBuilder("/system/bin/hid","-").redirectErrorStream(true).start();
        try (PrintStream pipe = new PrintStream(hid.getOutputStream(),true);
             ZipFile apk = new ZipFile(System.getenv("CLASSPATH"));
             InputStream profile = apk.getInputStream(apk.getEntry("assets/sony_dualsense_usb_register.json"))) {
            Thread feedback = new Thread(() -> MotionService.watchRumble(hid.getInputStream()));
            feedback.start();
            MotionService.register(pipe, profile);
            MotionService.signal(1);
            Log.i(TAG,"Offline controller ready");
            MotionService.stream(socket,pipe);
        } catch (Exception error) {
            if (!(error instanceof EOFException)) Log.w(TAG,"Motion ended",error);
        } finally {
            MotionService.reply = null;
            hid.destroy();
        }
    }
}
