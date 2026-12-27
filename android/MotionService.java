package dev.joycon2.driver;
import android.os.*;
import android.content.*;
import android.util.Log;
import java.lang.Process;
import rikka.shizuku.Shizuku;
import android.net.*;
import android.os.FileObserver;
import android.os.SystemClock;
import android.view.InputDevice;
import java.io.*;
import java.nio.*;
import java.util.*;
import org.json.*;


public final class MotionService extends Binder {
    private static final String TAG="JoyConMotion";
    private final Context context;
    private volatile Process hid;

    public MotionService(Context context) {
        this.context=context;
        new Thread(this::run,"Peanuts motion").start();
    }

    static boolean allowed(){
        try {
            return Shizuku.pingBinder() && Shizuku.getUid()==2000 &&
                Shizuku.checkSelfPermission()==android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch(RuntimeException e){return false;}
    }

    static final class Connection implements ServiceConnection {
        private Shizuku.UserServiceArgs service;
        private volatile boolean ready, lost;
        private long next;
        private CombinedPad offline;
        @Override public void onServiceConnected(ComponentName component, IBinder binder){
            ready=binder!=null && binder.pingBinder();
        }
        @Override public void onServiceDisconnected(ComponentName component){
            ready=false;
            lost=true;
        }
        CombinedPad connect(Context context,long time){
            if(time<next)return null;
            next=time+250;
            if(service!=null && lost){
                close();
                return null;
            }
            if(service==null){
                if (offline != null && !offline.live) offline = null;
                if (offline == null && EdenService.supported()) offline = CombinedPad.startOffline();
                if (offline != null) {
                    if (!offline.ready || !CombinedPad.hasSensors()) return null;
                    CombinedPad result = offline;
                    offline = null;
                    return result;
                }
                if (!allowed()) return null;
                service=new Shizuku.UserServiceArgs(new ComponentName(context,MotionService.class))
                    .daemon(false).processNameSuffix("motion").version(2);
                ready=lost=false;
                try{Shizuku.bindUserService(service,this);}
                catch(RuntimeException error){Log.w(TAG,"Motion service unavailable",error);close();next=time+5000;}
            }
            return ready && CombinedPad.hasSensors() ? CombinedPad.connect() : null;
        }
        void close(){
            if (offline != null) {
                offline.close();
                offline = null;
            }
            if(service==null)return;
            try { Shizuku.unbindUserService(service,this,true); }
            catch(RuntimeException ignored){}
            service=null;
            ready=false;
        }
    }

    @Override protected boolean onTransact(int code,Parcel in,Parcel out,int flags) throws RemoteException{
        if(code==16777115) {
            if(hid!=null)hid.destroy();
            System.exit(0);
            return true;
        }
        return super.onTransact(code,in,out,flags);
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
    static String findSensor() throws Exception {
        File[] devices=new File("/sys/class/input").listFiles();
        if(devices!=null)for(File d:devices) {
            if(!d.getName().startsWith("event"))continue;
            try(BufferedReader f=new BufferedReader(new FileReader(new File(d,"device/name")))){
                if((NAME+" Motion Sensors").equals(f.readLine()))return "/dev/input/"+d.getName();
            }catch(IOException ignored){}
        }
        throw new IOException("No motion input");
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

    private void run(){
        try {
            if(android.os.Process.myUid()!=2000)throw new IOException("Expected Shizuku in ADB mode");
            int uid=context.getPackageManager().getPackageUid(context.getPackageName(),0);
            if(uid<10000)throw new IOException("Driver unavailable");
            hid=new ProcessBuilder("/system/bin/hid","-").redirectErrorStream(true).start();
            new Thread(()->watchRumble(hid.getInputStream())).start();
            try(PrintStream pipe=new PrintStream(hid.getOutputStream(),true);
                InputStream profile=context.getAssets().open("sony_dualsense_usb_register.json")){
                register(pipe,profile);
                // The Thor opens the sensor during device discovery. Peanuts may already
                // be in a game on reconnect, so keep watching the sensor across launch.
                String path=findSensor();
                FileObserver observer=new FileObserver(path,FileObserver.OPEN|FileObserver.CLOSE_NOWRITE|FileObserver.CLOSE_WRITE){
                    public void onEvent(int event,String name){
                        boolean active=(event&FileObserver.OPEN)!=0;
                        Log.i(TAG,"Motion reader "+active);
                        signal(active?1:0);
                    }
                };
                observer.startWatching();
                try(LocalServerSocket server=new LocalServerSocket("joycon2.motion.peanuts.v1")){
                    Log.i(TAG,"Controller ready");
                    while(true)try(LocalSocket s=server.accept()){
                        if(s.getPeerCredentials().getUid()!=uid)continue;
                        stream(s,pipe);
                        break;
                    }catch(EOFException finished){break;}
                }finally{observer.stopWatching();}
            }
        }catch(Exception e){Log.w(TAG,"Motion stopped",e);}
        finally{
            if(hid!=null)hid.destroy();
            System.exit(0);
        }
    }
}
