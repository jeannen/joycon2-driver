package dev.joycon2.driver;

import android.app.*;
import android.content.*;
import android.bluetooth.BluetoothAdapter;
import android.os.*;
import java.util.concurrent.atomic.AtomicReference;


public final class Bridge extends Service {
    static volatile String heading="Driver off";
    static volatile String hint="Open Settings and turn on the driver.";
    static volatile boolean running;
    static final AtomicReference<Session> current = new AtomicReference<>();
    final Handler handler=new Handler(Looper.getMainLooper());
    Thread worker;
    private boolean destroyed;
    static volatile boolean stopping;
    static volatile String battery="";
    static volatile String shortcut;
    static void lowBattery(int index){
        battery=index==0?"Left battery low":"Right battery low";
        JoyRadio.log(battery);
    }
    final BroadcastReceiver observer=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(!BluetoothAdapter.ACTION_STATE_CHANGED.equals(intent.getAction()) || !running) return;
            if(bluetoothOn()) listen();
            else pause();
        }
    };
    boolean bluetoothOn(){
        BluetoothAdapter adapter=getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
        return adapter != null && adapter.isEnabled();
    }
    static boolean shouldStart(Context context, boolean fromSetup) {
        SharedPreferences prefs = context.getSharedPreferences("pad", 0);
        boolean saved = prefs.contains("device0") || prefs.contains("device1");
        return Listening.shouldStart(fromSetup, prefs.getBoolean("listen", false), saved,
            Setup.allowed(context));
    }
    static void status(String title,String detail){
        heading=title;
        hint=detail;
        JoyRadio.log(title+" / "+detail);
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onCreate(){
        super.onCreate();
        registerReceiver(observer,new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),RECEIVER_EXPORTED);
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent!=null && "stop".equals(intent.getAction())){
            getSharedPreferences("pad",0).edit().putBoolean("listen",false).apply();
            halt();
            if(worker==null)stopSelf();
            return START_NOT_STICKY;
        }
        boolean fromSetup = intent != null && "start".equals(intent.getAction());
        if (!shouldStart(this, fromSetup)) {
            if (!running) stopSelf();
            return START_NOT_STICKY;
        }
        if(running) return START_STICKY;
        if (fromSetup) getSharedPreferences("pad",0).edit().putBoolean("listen",true).apply();
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("joy","Controller mode",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,Setup.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,Bridge.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        Notification note=new Notification.Builder(this,"joy").setContentTitle("Joy-Con 2 Driver")
            .setContentText("Listens only while Bluetooth is on. Tap to check controllers.").setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();
        startForeground(7,note);
        running=true;
        EdenService.driverChanged();
        stopping=false;
        battery="";
        listen();
        return START_STICKY;
    }
    void listen(){
        if(destroyed || worker!=null || !running) return;
        if(!bluetoothOn()){
            status("Bluetooth is off","Turn on Bluetooth in Android settings.");
            return;
        }
        stopping=false;
        status("Starting","Looking for Joy-Cons.");
        worker=new Thread(()->{
            String failure=null;
            try(Session session=new Session(this)){
                if (Thread.currentThread().isInterrupted() || stopping) return;
                current.set(session);
                try {
                    session.run();
                } finally {
                    current.compareAndSet(session, null);
                }
            }
            catch(Throwable e){
                if(!stopping) {
                    android.util.Log.e("JoyConDriver","Session error",e);
                    failure=e.getMessage()==null?"Bluetooth interrupted":e.getMessage();
                }
            }finally{
                String message=failure;
                handler.post(()->finishSession(message));
            }
        });
        worker.start();
    }
    void finishSession(String failure){
        if(destroyed) return;
        worker=null;
        battery="";
        if(!running) return;
        if(!bluetoothOn() || stopping) {
            listen();
            return;
        }
        status("Waiting",failure==null?"Restarting scan.":failure);
        handler.postDelayed(this::listen,30000);
    }
    void pause(){
        stopping=true;
        if(worker!=null) worker.interrupt();
        status("Bluetooth is off","Turn on Bluetooth in Android settings.");
    }
    void halt(){
        running=false;
        EdenService.driverChanged();
        stopping=true;
        if(worker!=null) worker.interrupt();
        handler.removeCallbacksAndMessages(null);
        status("Driver off","Open Settings and turn on the driver.");
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    @Override public void onDestroy(){
        destroyed=true;
        unregisterReceiver(observer);
        stopping=true;
        running=false;
        EdenService.driverChanged();
        if(worker!=null)worker.interrupt();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
