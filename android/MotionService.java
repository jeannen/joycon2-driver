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
        private long next;
        private CombinedPad pending;

        CombinedPad connect(long time) {
            if (time < next || !EdenService.supported()) return null;
            next = time + 250;
            if (pending == null || !pending.live) pending = CombinedPad.startOffline();
            if (pending == null || !pending.ready || !CombinedPad.hasSensors()) return null;
            CombinedPad result = pending;
            pending = null;
            return result;
        }

        void close() {
            if (pending != null) pending.close();
            pending = null;
            next = 0;
        }
    }

    static final String NAME=CombinedPad.NAME;
    static volatile OutputStream reply;
    static volatile boolean motion;
    static synchronized void signal(int state){
        if(state<2) motion=state==1;
        try{ if(reply!=null)reply.write(state); }catch(IOException ignored){}
    }
    static void watchRumble(InputStream feedback){
        try {
            StringBuilder event = new StringBuilder();
            for(int c; (c=feedback.read())!=-1;) {
                if(c=='{' || event.length()>2048)event.setLength(0);
                event.append((char)c);
                if(c!='}')continue;
                try{
                    JSONArray a=new JSONObject(event.toString()).getJSONArray("reportData");
                    if(a.optInt(0)==2 && (a.optInt(1)&1)!=0)signal((a.optInt(3)|a.optInt(4))==0?2:3);
                }catch(JSONException ignored){}
            }
        }catch(IOException ignored){}
    }
    static boolean complete(){
        for(int id:InputDevice.getDeviceIds()){
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null && NAME.equals(d.getName()) && d.supportsSource(InputDevice.SOURCE_GAMEPAD)
                && d.supportsSource(InputDevice.SOURCE_SENSOR) && d.getVibrator().hasVibrator()){
                for(int axis:new int[]{0,1,11,14})if(d.getMotionRange(axis,InputDevice.SOURCE_JOYSTICK)==null)return false;
                return true;
            }
        }
        return false;
    }
    static void stream(LocalSocket socket,PrintStream pipe)throws Exception{
        socket.setSoTimeout(4000);
        DataInputStream input=new DataInputStream(socket.getInputStream());
        synchronized(MotionService.class){
            reply=socket.getOutputStream();
            reply.write(42);
            signal(motion?1:0);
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
    static void register(PrintStream pipe, InputStream profile) throws Exception {
        try (BufferedReader setup = new BufferedReader(new InputStreamReader(profile))) {
            for (String line; (line = setup.readLine()) != null;)
                pipe.println(line.contains("\"name\"") ? "  \"name\": \""+NAME+"\"," : line);
        }
        for (int i=0; i<40 && !complete(); i++) Thread.sleep(50);
        if (!complete()) throw new IOException("Cannot combine sensors and sticks");
    }

}
