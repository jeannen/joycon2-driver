// This file contains the virtual controller that sends buttons and motion to Android.
package dev.joycon2.driver;

import java.io.*;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.view.InputDevice;

// Only send reports to the local controller helper.
final class CombinedPad implements AutoCloseable {
    static final String NAME="Joy-Con 2 Pair Wireless Controller Touchpad";
    static String name(int mode) {
        return mode == Grip.PAIR ? NAME : "Joy-Con 2 P"+mode+" Wireless Controller Touchpad";
    }

    static boolean matches(InputDevice d, int mode) {
        String name = name(mode);
        return name.equals(d.getName()) || (name+" Touchpad").equals(d.getName());
    }

    private final LocalSocket socket=new LocalSocket();
    private final CombinedReport report=new CombinedReport();
    private final Buttons buttons=new Buttons();
    volatile boolean live=true, ready, motion;
    final MotionRumble rumble = new MotionRumble();
    private boolean initial=true;
    private long nextSend;
    // Verify the same two sensors Peanuts requests on this controller.
    static boolean hasSensors(int mode) {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            if (device == null || !matches(device,mode)) continue;
            if (!device.supportsSource(InputDevice.SOURCE_GAMEPAD)
                    || !device.supportsSource(InputDevice.SOURCE_SENSOR)) continue;
            SensorManager sensors = device.getSensorManager();
            if (sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
                    && sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null) return true;
        }
        return false;
    }

    private static void openOffline(LocalSocket socket) throws IOException {
        socket.connect(new LocalSocketAddress(OfflineMotion.ADDRESS));
        android.net.Credentials peer = socket.getPeerCredentials();
        if (peer.getUid() != android.os.Process.myUid() || peer.getGid() != OfflineMotion.HID_GROUP)
            throw new IOException("Unexpected motion helper");
    }

    static boolean offlineAvailable() {
        try (LocalSocket probe = new LocalSocket()) {
            openOffline(probe);
            return true;
        } catch (IOException unavailable) {
            return false;
        }
    }

    static CombinedPad startOffline(int mode) {
        CombinedPad pad = new CombinedPad();
        try {
            openOffline(pad.socket);
            pad.socket.getOutputStream().write(mode == Grip.PAIR ? 1 : mode+1);
            new Thread(pad::waitForOffline,"Offline motion").start();
            return pad;
        } catch (IOException unavailable) {
            pad.close();
            return null;
        }
    }

    private void waitForOffline() {
        try {
            socket.setSoTimeout(4000);
            if (socket.getInputStream().read() != 42) throw new IOException("No offline gamepad");
            socket.setSoTimeout(0);
            ready = true;
            feedback();
        } catch (IOException unavailable) {
            close();
        }
    }

    private void feedback(){
        try {
            InputStream in=socket.getInputStream();
            for(int c; (c=in.read())!=-1; ){
                if(c==1 || c==0) motion=c==1;
                else {
                    rumble.accept(c);
                    if (c == 2 || c == 3) Session.feedbackChanged();
                }
            }
        } catch(IOException ignored){} finally {close();}
    }

    void sendBuiltIn(ThorButtons thor, int side) throws IOException {
        byte[] state = thor.report(report, side);
        socket.getOutputStream().write(state);
    }
    void send(int source,Buttons.Half l,Buttons.Half r,Grip grip,byte[] sample,boolean enabled,long time){
        boolean changed=!buttons.update(source,l,r,grip).isEmpty();
        if(!enabled) changed |= report.clearMotion();
        if(!initial && !changed && sample==null && time<nextSend) return;
        initial=false;
        nextSend=time+1000;
        try { socket.getOutputStream().write(report.update(buttons.current,sample,source)); }
        catch(IOException e){close();}
    }
    public void close(){
        live=false;
        rumble.levels = 0;
        Session.feedbackChanged();
        // A blocking feedback read can keep the old gamepad alive after close().
        // Send EOF to the helper before another player tries to claim its slot.
        try {socket.shutdownOutput();}catch(IOException ignored){}
        try {socket.shutdownInput();}catch(IOException ignored){}
        try {socket.close();}catch(IOException ignored){}
    }
}
