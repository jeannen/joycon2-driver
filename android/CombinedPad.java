package dev.joycon2.driver;

import java.io.*;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.view.InputDevice;

// Each local transport verifies its expected peer before sending reports.
final class CombinedPad implements AutoCloseable {
    static final String NAME="Joy-Con 2 Pair Wireless Controller Touchpad";
    private final LocalSocket socket=new LocalSocket();
    private final CombinedReport report=new CombinedReport();
    private final Buttons buttons=new Buttons();
    volatile boolean live=true, ready, motion, vibrating;
    private boolean initial=true;
    private long nextSend;
    // Verify the same two sensors Peanuts requests on this controller.
    static boolean hasSensors() {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            if (device == null || !NAME.equals(device.getName())) continue;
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
        if (peer.getUid() != android.os.Process.myUid() || peer.getGid() != 3011)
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

    static CombinedPad startOffline() {
        CombinedPad pad = new CombinedPad();
        try {
            openOffline(pad.socket);
            pad.socket.getOutputStream().write(1);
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

    static CombinedPad connect() {
        CombinedPad pad=new CombinedPad();
        try {
            pad.socket.connect(new LocalSocketAddress("joycon2.motion.peanuts.v1"));
            if(pad.socket.getPeerCredentials().getUid()!=2000) throw new IOException("Expected Shizuku shell");
            pad.socket.setSoTimeout(500);
            if(pad.socket.getInputStream().read()!=42) throw new IOException("No gamepad");
            pad.socket.setSoTimeout(0);
            new Thread(pad::feedback,"Joy-Con feedback").start();
            return pad;
        } catch(IOException e) {
            pad.close();
            return null;
        }
    }
    private void feedback(){
        try {
            InputStream in=socket.getInputStream();
            for(int c; (c=in.read())!=-1; ){
                if(c==1 || c==0) motion=c==1;
                if(c==2 || c==3) vibrating=c==3;
            }
        } catch(IOException ignored){} finally {close();}
    }
    void send(Buttons.Half l,Buttons.Half r,Grip grip,byte[] sample,long time){
        boolean changed=!buttons.update(Grip.PAIR,l,r,grip).isEmpty();
        if(!initial && !changed && sample==null && time<nextSend) return;
        initial=false;
        nextSend=time+1000;
        try { socket.getOutputStream().write(report.update(buttons.current,sample)); }
        catch(IOException e){close();}
    }
    public void close(){
        live=false;
        try {socket.close();}catch(IOException ignored){}
    }
}
