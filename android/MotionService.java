// This file contains the connection to the motion helper for games that use tilt controls.
package dev.joycon2.driver;

import android.net.LocalSocket;
import android.os.SystemClock;
import android.view.InputDevice;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.json.*;


final class MotionService {
    static final class Connection {
        private final CombinedPad[] pads = new CombinedPad[5];
        final MotionStartup startup = new MotionStartup();
        private long next;
        private int wanted, ready;
        private int refused;
        private boolean pairedOnly;
        private final MotionWindow.Ports ports = new MotionWindow.Ports();

        CombinedPad get(int mode) {
            return (ready & mode) != 0 ? pads[mode] : null;
        }

        private void drop(int mode) {
            if (pads[mode] != null) pads[mode].close();
            pads[mode] = null;
            ready &= ~mode;
        }

        void update(MotionWindow window, int desired, long time) {
            int modes = ports.slots(window, desired, wanted);
            if (pairedOnly && desired == Grip.PAIR) modes = Grip.PAIR;
            if (modes != wanted) {
                for (int i=1; i<=Grip.PAIR; i*=2) if ((modes & i)==0) drop(i);
                refused = 0;
                wanted = modes;
                next = 0;
                startup.update(false,false,time);
            }
            if (wanted == 0 || startup.failed()) return;
            for (int i=1; i<=Grip.PAIR; i*=2) {
                if (pads[i] != null && !pads[i].live) {
                    // A paired-only helper closes an unsupported split request.
                    if (i != Grip.PAIR && !pads[i].ready && ++refused >= 3) {
                        if (i == 1) pairedOnly = true;
                        if (desired == Grip.PAIR && pairedOnly) {
                            drop(i);
                            return; // Use the old pair request on the next report.
                        }
                        startup.fallback();
                    }
                    drop(i);
                }
            }
            if (!startup.failed()) startup.update(true,ready == wanted,time);
            if (startup.failed()) {
                for (int i=1; i<=Grip.PAIR; i*=2) drop(i);
                return;
            }
            if (!startup.preparing() || time < next || !EdenService.supported()) return;
            next = time + 100;
            // Register in player order, even when the right half joined first.
            for (int i=1; i<=Grip.PAIR; i*=2) {
                if ((wanted & i)==0 || (ready & i)!=0) continue;
                if (pads[i]==null) pads[i] = CombinedPad.startOffline(i);
                if (pads[i]==null || !pads[i].ready || !CombinedPad.hasSensors(i)) return;
                ready |= i;
            }
            startup.update(true,true,time);
        }

        void close() { update(MotionWindow.OTHER, 0, 0); }
    }

    private final int mode;
    private OutputStream reply;

    MotionService(int mode) { this.mode = mode; }

    void watchRumble(InputStream feedback){
        try {
            StringBuilder event = new StringBuilder();
            for(int c; (c=feedback.read())!=-1;) {
                if(c=='{' || event.length()>2048)event.setLength(0);
                event.append((char)c);
                if(c!='}')continue;
                try{
                    JSONArray a=new JSONObject(event.toString()).getJSONArray("reportData");
                    if (a.length() < 5 || a.optInt(0) != 2 || (a.optInt(1) & 1) == 0) continue;
                    synchronized (this) {
                        if (reply != null) MotionRumble.write(reply, a.getInt(4), a.getInt(3));
                    }
                }catch(JSONException ignored){}
            }
        }catch(IOException ignored){}
    }
    private boolean complete(){
        for(int id:InputDevice.getDeviceIds()){
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null && CombinedPad.matches(d,mode) && d.supportsSource(InputDevice.SOURCE_GAMEPAD)
                && d.supportsSource(InputDevice.SOURCE_SENSOR) && d.getVibrator().hasVibrator()){
                for(int axis:new int[]{0,1,11,14})if(d.getMotionRange(axis,InputDevice.SOURCE_JOYSTICK)==null)return false;
                return true;
            }
        }
        return false;
    }
    void stream(LocalSocket socket,PrintStream pipe)throws Exception{
        socket.setSoTimeout(4000);
        DataInputStream input=new DataInputStream(socket.getInputStream());
        synchronized(this){
            reply=socket.getOutputStream();
            reply.write(42);
            reply.write(1);
        }
        byte[] state=new byte[21], packet=new byte[64];
        packet[33]=packet[37]=(byte)128;
        packet[53]=9;
        ByteBuffer fields=ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN);
        int n=0;
        for(;;){
            input.readFully(state);
            System.arraycopy(state,0,packet,1,6);
            packet[7]=(byte)n++;
            packet[8]=state[6];packet[9]=state[7];
            System.arraycopy(state,9,packet,16,12);
            fields.putInt(28,(int)(SystemClock.elapsedRealtimeNanos()/1000*3));
            StringBuilder out=new StringBuilder("{\"command\":\"report\",\"id\":1,\"report\":[1");
            for(int i=1;i<packet.length;i++)out.append(',').append(packet[i]&255);
            pipe.println(out.append("]}"));
            if(pipe.checkError())throw new IOException("HID ended");
        }
    }
    void register(PrintStream pipe, InputStream profile) throws Exception {
        StringBuilder text = new StringBuilder();
        try (BufferedReader setup = new BufferedReader(new InputStreamReader(profile))) {
            for (String line; (line = setup.readLine()) != null;) text.append(line);
        }
        JSONObject device = new JSONObject(text.toString());
        device.put("name", CombinedPad.name(mode));
        if (mode != Grip.PAIR) {
            // Use distinct local HID addresses so the two controllers can coexist.
            JSONArray features = device.getJSONArray("feature_reports");
            boolean assigned = false;
            for (int i=0; i<features.length(); i++) {
                JSONObject feature = features.getJSONObject(i);
                if (feature.getInt("id") != 9) continue;
                JSONArray data = feature.getJSONArray("data");
                data.put(1,mode);
                data.put(6,2);
                assigned = true;
            }
            if (!assigned) throw new IOException("Missing controller identity");
        }
        pipe.println(device);
        for (int i=0; i<40 && !complete(); i++) Thread.sleep(50);
        if (!complete()) throw new IOException("Cannot combine sensors and sticks");
    }

}
