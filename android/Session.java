// This file contains Joy-Con discovery, input routing and player assignment.
package dev.joycon2.driver;

import android.bluetooth.BluetoothManager;
import android.bluetooth.le.*;
import android.content.Context;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReferenceArray;
import static dev.joycon2.driver.JoyRadio.*;
import static dev.joycon2.driver.Protocol.*;

final class Session implements AutoCloseable {
    final Context context;
    final BluetoothLeScanner scanner;
    final BlockingQueue<Object> events=new LinkedBlockingQueue<>(512);
    volatile int failure;
    final ScanCallback callback=new ScanCallback(){
        @Override public void onScanResult(int type,ScanResult result){events.offer(result);}
        @Override public void onScanFailed(int code){failure=code;}
    };
    boolean scanning;
    final long[] retryAt=new long[2];
    final Wake[] wake={new Wake(),new Wake()};
    final Reconnect[] reconnect = {new Reconnect(), new Reconnect()};
    final AtomicReferenceArray<JoyRadio> connected = new AtomicReferenceArray<>(2);
    final Buttons.Half[] halves={new Buttons.Half(),new Buttons.Half()};
    final Pad[] pads=new Pad[5];
    final Reader[] readers=new Reader[2];
    final android.content.SharedPreferences prefs;
    int selected,active,outputs;
    Grip grip;
    Session(Context ctx){
        context=ctx;
        scanner=ctx.getSystemService(BluetoothManager.class).getAdapter().getBluetoothLeScanner();
        prefs=ctx.getSharedPreferences("pad",0);
        grip = new Grip(prefs.getBoolean("gameC", false));
        grip.playerOne = prefs.getInt("playerOne", 0);
        selected=prefs.getInt("layout",4);
    }

    final class Reader extends Thread {
        final JoyRadio link;
        final int index;
        final BlockingQueue<byte[]> reports=new LinkedBlockingQueue<>(256);
        volatile boolean ended;
        int lowCount;
        boolean warned,receivedInput;
        Reader(JoyRadio link){
            this.link=link;index=link.index;
        }
        void signal(){
            events.offer(this);
        }
        @Override public void run(){
            try {
                // Give the Thor time to select its local address after a saved wake.
                if (!link.syncing) Thread.sleep(350);
                link.open(context);
                while(!isInterrupted()){
                    byte[] report=link.report();
                    if(!reports.offer(report)) throw new java.io.IOException("Input queue full");
                    signal();
                }
            }catch(Exception ex){
                if(!Bridge.stopping) log("Link "+index+" ended: "+ex);
            }finally{link.close();ended=true;signal();}
        }
    }
    void show(){
        for (int i=0; i<2; i++) {
            if (reconnect[i].result() == Reconnect.Result.WAITING) {
                Bridge.status("Check reconnect", i == 0 ? "Tap ↑ on the left Joy-Con." : "Tap A on the right Joy-Con.");
                return;
            }
        }
        if (grip.choosing()) {
            Bridge.status("Choose layout", "Release the buttons. L + R joins both. For two players press SL + SR on each. First gets P1. You have 10 seconds.");
            return;
        }
        int ready=(halves[0].ready?1:0)|(halves[1].ready?2:0);
        String heading=ready==3?"Both connected":ready==1?"Left connected":ready==2?"Right connected":"Listening";
        if(active==4) heading="One controller";
        if(active==3) heading=grip.playerOne==0?"P1 Left  •  P2 Right":"P1 Right  •  P2 Left";
        if(active==1) heading="Left • sideways";
        if(active==2) heading="Right • sideways";
        String hint=ready==0?"Hold SYNC on each Joy-Con until its lights move. Keep both sticks centered.":
            grip.gameC ? "Hold − and + together for 3 seconds to change layout." :
            "Hold C for 3 seconds to change layout. Tap C again to cancel.";
        if(ready==1 && active==0) hint="Hold SYNC on the right Joy-Con, or press SL + SR on the left to play sideways.";
        if(ready==2 && active==0) hint="Hold SYNC on the left Joy-Con, or press SL + SR on the right to play sideways.";
        if (ready != 3 && active != 0) hint="Connect the other Joy-Con to change layouts.";
        Bridge.status(heading,hint);
    }
    void route() throws Exception {
        Buttons.Half l=halves[0],r=halves[1];
        boolean gameC = prefs.getBoolean("gameC", false);
        if (gameC != grip.gameC && !l.rear && !r.rear && !grip.muted() && l.aux == 0 && r.aux == 0) {
            int playerOne = grip.playerOne;
            grip = new Grip(gameC);
            grip.playerOne = playerOne;
            show();
        }
        boolean wasChoosing = grip.choosing();
        int previousRails = grip.rails;
        int previousFirst = grip.playerOne;
        long time = now();
        int choice = grip.update(l, r, selected, time);
        if (choice == Grip.PAIR && selected != choice && l.inGrip(time) && r.inGrip(time))
            log("Charging grip detected on both sides");
        if (!wasChoosing && grip.choosing()) show();
        if (grip.choosing() && grip.rails != previousRails) log("Sideways selected " + grip.rails);
        if(choice!=selected || grip.playerOne!=previousFirst){
            selected=choice;
            prefs.edit().putInt("layout",choice).putInt("playerOne",grip.playerOne).apply();
        }
        int ready=(l.ready?1:0)|(r.ready?2:0);
        if (ready != 0 && pads[0] == null) {
            pads[0] = new Pad(0);
            pads[0].awaitDevice();
        } else if (ready == 0 && pads[0] != null) {
            pads[0].close();
            pads[0] = null;
        }
        int physical=selected==4?(ready==3?4:0):selected&ready;
        int desired=physical;
        if (physical == 1 || physical == 2) desired = grip.player(selected, physical - 1);
        if(desired!=outputs){
            for(int mode:new int[]{1,2,4}) {
                if((desired&mode)==0 && pads[mode]!=null) {
                    pads[mode].close();
                    pads[mode]=null;
                }
            }
            for(int mode:new int[]{1,2,4}){
                if((desired&mode)==0 || pads[mode]!=null) continue;
                pads[mode]=new Pad(mode);
                pads[mode].awaitDevice();
            }
            outputs=desired;
        }
        if (active != physical || (wasChoosing && !grip.choosing())) {
            active=physical;
            show();
        }
        for (Reader reader : readers) {
            if (reader == null || reader.ended || !halves[reader.index].ready) continue;
            int slot = grip.slot(selected, reader.index);
            reader.link.updateLight(slot, time);
            reader.link.updateGrip(halves[reader.index].inGrip(time), time);
        }
        if (pads[0] != null) {
            Shortcuts keys = grip.shortcuts;
            pads[0].send(keys.events(l, r, active == Grip.PAIR, grip.muted()));
        }
        for(int i=1;i<pads.length;i++){
            if (pads[i] == null) continue;
            int source = grip.source(selected, i);
            String events = pads[i].map.update(source, l, r, grip);
            pads[i].send(events);
        }
    }
    void consume(Reader reader) throws Exception {
        int index=reader.index;
        if(reader!=readers[index]) return;
        byte[] frame=reader.reports.poll();
        if(frame!=null){
            Buttons.Half half=halves[index];
            boolean wasReady=half.ready;
            int previousAux = half.aux;
            half.observeGrip(frame, now());
            half.read(frame,index==0);
            if (index == 1 && !grip.gameC && ((previousAux ^ half.aux) & 64) != 0)
                Bridge.shortcut = half.chat() ? "C   ·   Hold to choose layout" : "C   ·   Layout button";
            if (index == 0 && ((previousAux ^ half.aux) & 32) != 0 && (half.aux & 32) != 0)
                Bridge.shortcut = "Capture   ·   Back on release";
            if(!wasReady && half.ready) {
                reader.receivedInput=true;
                reconnect[index].input();
                connected.set(index, reader.link);
                prefs.edit().putString("device"+index,reader.link.device.getAddress()).apply();
                wake[index]=new Wake();
                log("Input active on side "+index);
                show();
            }
            int mv=word(frame,31);
            reader.lowCount=mv>2000 && mv<3135?reader.lowCount+1:0;
            if(reader.lowCount>=120 && !reader.warned) {
                reader.warned=true;
                Bridge.lowBattery(index);
            }
            route();
            if (grip.shortcuts.screenshot) Bridge.shortcut = "Capture + Plus   ·   Screenshot";
            if (grip.shortcuts.goHome) Bridge.shortcut = "HOME   ·   Home screen";
            if (grip.shortcuts.back) Bridge.shortcut = "Capture   ·   Back";
        }else if(reader.ended){
            connected.compareAndSet(index, reader.link, null);
            reconnect[index].lost();
            readers[index]=null;
            retryAt[index]=now()+(reader.link.syncing?1500:100);
            halves[index]=new Buttons.Half();
            route();
            show();
            if(!reader.link.syncing && !reader.receivedInput) {
                String side=index==0?"left":"right";
                Bridge.status("Hold SYNC","Android saw the "+side+" Joy-Con wake up. Hold its round SYNC button until the lights move.");
            }
        }
    }
    void scan(boolean enabled){
        if(enabled==scanning) return;
        if(enabled) {
            List<ScanFilter> filters=new ArrayList<>();
            for(int i=0;i<2;i++){
                ScanFilter.Builder filter=new ScanFilter.Builder().setManufacturerData(COMPANY, prefix(i));
                String saved=prefs.getString("device"+i,"");
                if(!saved.isEmpty())filter.setDeviceAddress(saved);
                filters.add(filter.build());
            }
            scanner.startScan(filters,new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_POWER).build(),callback);
        } else {
            try {scanner.stopScan(callback);} catch(RuntimeException ignored){}
            events.removeIf(e->e instanceof ScanResult);
        }
        scanning=enabled;
    }
    void candidate(ScanResult result){
        if(result.getScanRecord()==null || !result.isConnectable() || result.getRssi()<-80) return;
        byte[] data=result.getScanRecord().getManufacturerSpecificData(COMPANY);
        int i=side(data);
        if(i<0 || readers[i]!=null || now()<retryAt[i]) return;
        String saved=prefs.getString("device"+i,"");
        boolean matching=saved.equals(result.getDevice().getAddress());
        boolean setup=sync(data);
        if (!Wake.allowed(saved, result.getDevice().getAddress(), setup, Setup.visible)) return;
        if(!wake[i].accept(setup,matching,result.getTimestampNanos()/1000000L)) return;
        byte[] host = Protocol.address(prefs.getString("host"+i,null));
        if (!setup && host != null && !Protocol.targets(data,host)) {
            reconnect[i].otherHost();
            Bridge.status("Different console", "Hold SYNC on the "+(i==0?"left":"right")+" Joy-Con to connect it here.");
            return;
        }
        reconnect[i].observed(setup);
        if (!setup) Bridge.status("Connecting", "Waiting for input from the "+(i==0?"left":"right")+" Joy-Con.");
        log((i==0?"Left":"Right")+(setup?" SYNC":" remembered wake"));
        Reader reader=new Reader(new JoyRadio(result.getDevice(),i,setup));
        readers[i]=reader;
        reader.start();
    }
    void run() throws Exception {
        if(scanner==null) throw new java.io.IOException("Bluetooth unavailable");
        show();
        while(!Bridge.stopping && !Thread.currentThread().isInterrupted()){
            if(failure!=0) throw new java.io.IOException("Scan error "+failure);
            if(readers[0]==null || readers[1]==null) scan(true);
            else if(scanning && halves[0].ready && halves[1].ready) scan(false);
            Object event=events.poll(2,TimeUnit.SECONDS);
            if(event instanceof ScanResult) candidate((ScanResult)event);
            if(event instanceof Reader) consume((Reader)event);
        }
    }
    @Override public void close(){
        scan(false);
        for (int i = 0; i < 2; i++) connected.set(i,null);
        for(Reader r:readers) if(r!=null) r.interrupt();
        for(Reader r:readers) if(r!=null) {
            try {r.join(1200);} catch(InterruptedException ignored){}
        }
        for(Pad pad:pads) if(pad!=null)pad.close();
    }
}
