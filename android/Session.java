// This file contains Joy-Con discovery, input routing and player assignment.
// This file contains the Bluetooth session that routes each Joy-Con to its player.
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
    private final Wake.Dial buttonDial = new Wake.Dial();
    final Wake[] wake={new Wake(),new Wake()};
    final Reconnect[] reconnect = {new Reconnect(), new Reconnect()};
    final AtomicReferenceArray<JoyRadio> connected = new AtomicReferenceArray<>(2);
    final Buttons.Half[] halves={new Buttons.Half(),new Buttons.Half()};
    final Pad[] pads=new Pad[5];
    private final Pointer[] pointers = {new Pointer(),new Pointer()};
    private Pad mouse, sensor;
    private final MotionService.Connection motionLink=new MotionService.Connection();
    private long checkMotion;
    private final MotionStartup startup = motionLink.startup;
    private boolean motionEnabled, interactive;
    private int mouseOwner = -1;
    private long mouseRetryAt;
    volatile long testUntil;
    private static final int SWITCH_PULSE_MS = 120;
    private long switchPulseUntil;
    private static final Object VIBRATION = new Object();
    private long nextVibration = Long.MAX_VALUE;

    static void feedbackChanged() {
        Session session = Bridge.current.get();
        if (session != null) session.events.offer(VIBRATION);
    }

    final GyroSample[] gyro = {new GyroSample(), new GyroSample()};
    final Reader[] readers=new Reader[2];
    final android.content.SharedPreferences prefs;
    int selected = Grip.PAIR, outputs;
    volatile int firstSide;
    volatile int gripSides;
    volatile int active;
    volatile boolean physicalInput;
    Grip grip;
    private final JoinOrder join = new JoinOrder();
    static int sidewaysPlayerOne(android.content.SharedPreferences prefs) {
        return prefs.getInt("sidewaysPlayerOne", Grip.DEFAULT_PLAYER_ONE);
    }

    Session(Context ctx){
        context=ctx;
        scanner=ctx.getSystemService(BluetoothManager.class).getAdapter().getBluetoothLeScanner();
        prefs=ctx.getSharedPreferences("pad",0);
        grip = new Grip(prefs.getBoolean("gameC", false));
        firstSide = grip.playerOne = sidewaysPlayerOne(prefs);
    }

    boolean buttonReconnect() {
        return prefs.getBoolean("buttonReconnect", true);
    }

    void setButtonReconnect(boolean enable) {
        prefs.edit().putBoolean("buttonReconnect", enable).apply();
        events.offer(BUTTON_SETTING);
    }

    private static final Object BUTTON_SETTING = new Object();

    final class Reader extends Thread {
        final JoyRadio link;
        final Rumble.Envelope vibration = new Rumble.Envelope();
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
                if (link.syncing) link.connect(context);
                else {
                    Thread.sleep(Wake.SETTLE_MS);
                    buttonDial.connect(() -> !Bridge.stopping && Bridge.current.get() == Session.this && buttonReconnect(),
                        () -> link.connect(context), link::close);
                }
                link.configure();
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
    private boolean suggestButtons(int side) {
        return buttonReconnect() && (reconnect[side].verified() ||
            (OfflineSetup.hasPeers() && !prefs.getBoolean("offerPairAfterSetup",false)));
    }

    void show(){
        for (int i=0; i<2; i++) {
            if (reconnect[i].result() == Reconnect.Result.WAITING) {
                Bridge.status("Check reconnect", i == 0 ? "Tap ↑ on the left Joy-Con." : "Tap A on the right Joy-Con.");
                return;
            }
        }
        int ready=(halves[0].ready?1:0)|(halves[1].ready?2:0);
        if (ready == 0) {
            if (suggestButtons(0) && suggestButtons(1))
                Bridge.status("Connect your Joy-Cons","Press a button on each Joy-Con. If one stays off, hold SYNC on that Joy-Con.");
            else Bridge.status("Connect your Joy-Cons","Hold SYNC on each Joy-Con until the lights flash. SYNC is between SL and SR.");
        } else if (ready != 3) {
            String other = ready == 1 ? "right" : "left";
            boolean buttons = suggestButtons(ready == 1 ? 1 : 0);
            String hint = (buttons ? "Press a button on the " : "Hold SYNC on the ") + other + " Joy-Con";
            hint += active == 0 ? " or press SL and SR together to play sideways." : " to use both Joy-Cons.";
            Bridge.status(ready == 1 ? "Left Joy-Con connected" : "Right Joy-Con connected",hint);
        } else if (startup.preparing()) {
            Bridge.status("Starting motion controls","Wait until the player lights stop flashing.");
        } else if (grip.edenNative) {
            Bridge.status("Eden", "Choose your controllers on the Nintendo screen.");
        } else if (active == Grip.BOTH) {
            Bridge.status("Two players","");
        } else if (active == Grip.PAIR) {
            Bridge.status("Player 1",startup.failed() ? "Motion unavailable. Buttons and sticks are ready." : "");
        } else {
            String button = grip.gameC ? "− and + together" : "C";
            Bridge.status(active == 1 ? "Left Joy-Con" : active == 2 ? "Right Joy-Con" : "Both connected",
                "Hold " + button + " for 3 seconds to switch between one and two players.");
        }
    }
    private void updateMouse(int index, byte[] frame, long time) {
        Pointer.Test test = Setup.mouseTest;
        if (test != null) {
            if (mouse != null || mouseOwner >= 0) closeMouse();
            test.sample(index,frame,halves[index],time);
            return;
        }
        if (grip.edenNative || (EdenService.motionWindow == MotionWindow.EDEN && grip.muted())) {
            // Eden can still receive an event for a mouse that Android has just removed.
            // Release any held clicks and leave the device registered until we exit.
            for (int i = 0; i < 2; i++) {
                String release = pointers[i].release();
                halves[i].mouse = false;
                if (mouse != null && !release.isEmpty()) {
                    try { mouse.send(release); } catch (java.io.IOException e) { closeMouse(); }
                }
            }
            mouseOwner = -1;
            return;
        }
        if (Setup.testing || grip.muted() || time < mouseRetryAt || !prefs.getBoolean("autoMouse",true)) {
            closeMouse();
            return;
        }
        Buttons.Half half = halves[index];
        Pointer pointer = pointers[index];
        try {
            if (mouseOwner != -1 && mouseOwner != index) {
                pointer.release();
                return;
            }
            String events = frame == null || !half.ready || half.inGrip(time)
                ? pointer.release() : pointer.sample(frame,half,index == 0,time);
            if (pointer.active && mouse == null) {
                mouse = Pad.mouse();
                mouse.awaitDevice();
                if (Setup.testing) {
                    closeMouse();
                    return;
                }
            }
            if (mouse != null) mouse.send(events);
            mouseOwner = pointer.active ? index : -1;
            half.mouse = pointer.active;
            if (!halves[0].ready && !halves[1].ready) closeMouse();
        } catch (Exception e) {
            log("Mouse unavailable: " + e);
            // Android can take time to register the mouse. Leave the user's setting intact.
            mouseRetryAt = now() + 5000;
            closeMouse();
        }
    }
    private void closeMouse() {
        for (Pointer pointer : pointers) pointer.release();
        halves[0].mouse = halves[1].mouse = false;
        mouseOwner = -1;
        if (mouse != null) mouse.close();
        mouse = null;
    }
    private void registerMotion(boolean pair) {
        if (sensor != null) sensor.close();
        sensor = null;
        if (!pair) return;
        try {
            sensor = Pad.motion();
            sensor.awaitDevice();
        } catch (Exception e) {
            log("Motion unavailable: " + e);
            if (sensor != null) sensor.close();
            sensor = null;
        }
    }

    private boolean streamMotion(int index, byte[] frame, long time) {
        if (sensor == null) return false;
        try {
            if (!sensor.motionRequested(time)) return false;
            if (index == 1 && frame != null && word(frame,42) + word(frame,44) != 0)
                sensor.send(Motion.events(frame,(int)(android.os.SystemClock.elapsedRealtimeNanos()/1000)));
            return true;
        } catch (Exception e) {
            log("Motion stopped: " + e);
            registerMotion(false);
            return false;
        }
    }
    void route(int index, byte[] frame) throws Exception {
        Buttons.Half l=halves[0],r=halves[1];
        boolean gameC = prefs.getBoolean("gameC", false);
        if (gameC != grip.gameC && !l.rear && !r.rear && !grip.muted() && l.aux == 0 && r.aux == 0) {
            grip = new Grip(gameC);
            show();
        }
        grip.sidewaysShoulders = prefs.getBoolean("sidewaysShoulders", false);
        MotionWindow window = EdenService.motionWindow;
        int players = EdenService.players;
        boolean nativeMode = window == MotionWindow.EDEN && prefs.getBoolean("edenNative", false)
            && (grip.edenNative || players != EdenPlayers.UNAVAILABLE) && !Setup.testing;
        boolean inGame = window == MotionWindow.GAME && !Setup.testing;
        int ready=(l.ready?1:0)|(r.ready?2:0);
        selected = join.layout(selected, ready, window);
        if ((grip.edenNative && !nativeMode) || (join.active() && !inGame))
            selected = Grip.PAIR;
        grip.edenNative = nativeMode;
        grip.edenPlayers = players;
        grip.playerOne = sidewaysPlayerOne(prefs);
        long time = now();
        int choice = grip.update(l, r, selected, time, Setup.testing);
        if (grip.edenRequest != 0) EdenService.requestGrip(grip.edenRequest, players);
        int gesture = join.press(l, r, inGame && !grip.muted());
        if (gesture != 0) {
            int assignment = join.choose(gesture, EdenService.picker());
            if (assignment != 0) {
                choice = assignment;
                log("Controller screen: layout " + choice + " first side " + join.first);
            }
        }
        if (choice == Grip.BOTH && join.first >= 0) grip.playerOne = join.first;
        if (choice == Grip.PAIR && selected != choice && l.inGrip(time) && r.inGrip(time))
            log("Charging grip detected on both sides");
        selected = choice;
        firstSide = grip.playerOne;
        if (physicalInput != (ready != 0)) {
            physicalInput = ready != 0;
            EdenService.driverChanged();
        }
        updateMouse(index,frame,time);
        if (frame != null && Setup.testing) gyro[index].record(frame,time);
        if (ready != 0 && pads[0] == null) {
            pads[0] = new Pad(0);
            pads[0].awaitDevice();
        } else if (ready == 0 && pads[0] != null) {
            pads[0].close();
            pads[0] = null;
        }
        int physical=selected==4?(ready==3?4:0):selected&ready;
        int desired = window.gamepads(grip.registeredPads(selected, physical));
        boolean wantsMotion = desired != 0 && prefs.getBoolean("peanutsMotion",false);
        if (wantsMotion && !motionEnabled) window = EdenService.beforePair();
        if(time>=checkMotion || wantsMotion!=motionEnabled){
            checkMotion=time+400;
            interactive=context.getSystemService(android.os.PowerManager.class).isInteractive();
        }
        motionEnabled=wantsMotion;
        boolean motionWanted=wantsMotion && window!=MotionWindow.OTHER && interactive;
        boolean wasPreparing=startup.preparing();
        int motionModes = motionWanted ? desired : 0;
        motionLink.update(window, motionModes, time);
        desired = motionWanted && !startup.failed() ? 0 : desired;
        if(desired!=outputs){
            for(int mode:new int[]{1,2,4}) {
                if((desired&mode)==0 && pads[mode]!=null) {
                    pads[mode].close();
                    pads[mode]=null;
                }
            }
            // Apps look up the sensor as soon as the paired gamepad appears.
            registerMotion(desired == Grip.PAIR);
            for(int mode:new int[]{1,2,4}){
                if((desired&mode)==0 || pads[mode]!=null) continue;
                pads[mode]=new Pad(mode);
                pads[mode].awaitDevice();
            }
            outputs=desired;
        }
        int playing=startup.registration(physical);
        if (active != playing || wasPreparing!=startup.preparing()) {
            active=playing;
            if (window == MotionWindow.EDEN) EdenService.driverChanged();
            show();
        }
        int requested = streamMotion(index,frame,time) ? 2 : 0;
        for (int mode=1; mode<=Grip.PAIR; mode*=2) {
            CombinedPad pad = motionLink.get(mode);
            if (pad == null) continue;
            int source = grip.source(selected, mode);
            int side = grip.motionSide(selected,mode);
            boolean enabled = source != 0 && (window == MotionWindow.GAME || nativeMode) && pad.motion && halves[side].ready;
            if (enabled) requested |= 1 << side;
            byte[] sample = enabled && index==side && frame!=null && word(frame,42)+word(frame,44)!=0 ? frame : null;
            pad.send(source,l,r,grip,sample,enabled,time);
        }
        int attachedSides = 0;
        for (Reader reader : readers) {
            if (reader == null || reader.ended || !halves[reader.index].ready) continue;
            boolean waiting = selected == Grip.PAIR && active == 0;
            int slot = nativeMode ? EdenPlayers.slot(players, reader.index) : grip.player(selected, reader.index);
            if (waiting || (nativeMode && (!l.ready || !r.ready))) slot = 0;
            reader.link.updateLight(slot, time);
            boolean attached = halves[reader.index].inGrip(time);
            if (attached) attachedSides |= 1 << reader.index;
            reader.link.updateGrip(attached,time);
            boolean streaming = (requested & (1 << reader.index)) != 0;
            reader.link.updateMotion(streaming || Setup.testing,time);
            reader.link.idle.streaming = streaming || Setup.visible || grip.muted();
        }
        if (gripSides != attachedSides) gripSides = attachedSides;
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
        if (grip.switchedByShortcut) {
            nextVibration = now();
            switchPulseUntil = nextVibration + SWITCH_PULSE_MS;
        }
    }
    private void updateVibration(long time) {
        boolean feedback = prefs.getBoolean("rumble", true);
        boolean enhanced = prefs.getBoolean("enhancedRumble", true);
        int fallback = prefs.getInt("fallbackStrength", Rumble.DEFAULT_FALLBACK_PERCENT);
        boolean test = Setup.visible && time < testUntil;
        boolean pulse = feedback && time < switchPulseUntil;
        nextVibration = test ? testUntil : Long.MAX_VALUE;
        if (pulse) nextVibration = Math.min(nextVibration, switchPulseUntil);
        for (Reader reader : readers) {
            if (reader == null || reader.ended || !halves[reader.index].ready) continue;
            int player = selected == Grip.PAIR ? Grip.PAIR : grip.player(selected, reader.index);
            boolean assigned = active == Grip.PAIR || (active & (1 << reader.index)) != 0;
            int levels = 0;
            // Both halves acknowledge the switch even while Android registers the new pads.
            if (test || pulse) levels = Rumble.ON_WITHOUT_LEVEL;
            else if (feedback && assigned) {
                CombinedPad motionPad = motionLink.get(player);
                if (player == Grip.PAIR && motionPad == null) motionPad = motionLink.get(1);
                if (motionPad != null) levels = motionPad.rumble.levels;
                else if (pads[player] != null) {
                    levels = pads[player].levels(time);
                    nextVibration = Math.min(nextVibration, pads[player].nextChange(time));
                }
            }
            levels = reader.vibration.apply(levels, enhanced && feedback && assigned && !test, time);
            nextVibration = Math.min(nextVibration, reader.link.vibrate(levels, fallback, time));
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
            if (Setup.visible) reader.link.pressed = half.pressed();
            if (Setup.testing) {
                int changed = previousAux ^ half.aux;
                if (index == 1 && !grip.gameC && (changed & 64) != 0)
                    Bridge.shortcut = half.chat() ? "C pressed" : "C released";
                if (index == 0 && (changed & 32) != 0)
                    Bridge.shortcut = (half.aux & 32) != 0 ? "Capture pressed" : "Capture released";
                if (index == 1 && (changed & 16) != 0)
                    Bridge.shortcut = (half.aux & 16) != 0 ? "HOME pressed" : "HOME released";
            }
            if(!wasReady && half.ready) {
                reader.link.idle.calibrated(half.cx,half.cy);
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
            route(index,frame);
        }else if(reader.ended){
            connected.compareAndSet(index, reader.link, null);
            reconnect[index].lost();
            readers[index]=null;
            retryAt[index]=now()+(reader.link.syncing?1500:100);
            halves[index]=new Buttons.Half();
            gyro[index].clear();
            route(index,null);
            show();
            if(!reader.link.syncing && !reader.receivedInput && buttonReconnect()) {
                wake[index].failed(reader.link.disconnectStatus, now());
                String side=index==0?"left":"right";
                Bridge.status("Connect the "+side+" Joy-Con","Hold SYNC between SL and SR until the lights flash.");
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
        long seen = result.getTimestampNanos()/1000000L;
        if (!setup && (!buttonReconnect() || seen < retryAt[i] || now() - seen > 3000)) return;
        byte[] host = Protocol.address(prefs.getString("host"+i,null));
        if (!setup && host != null && !Protocol.targets(data,host)) {
            if (reconnect[i].result() == Reconnect.Result.OTHER_HOST) return;
            reconnect[i].otherHost();
            Bridge.status("Different console", "Hold SYNC on the "+(i==0?"left":"right")+" Joy-Con to connect it here.");
            return;
        }
        if (!wake[i].accept(setup, matching, seen)) return;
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
            long wait = Math.max(0, Math.min(2000, nextVibration - now()));
            Object event=events.poll(wait,TimeUnit.MILLISECONDS);
            if (event == BUTTON_SETTING) {
                for (int i=0; i<2; i++) {
                    wake[i] = new Wake();
                    Reader reader = readers[i];
                    if (!buttonReconnect()) {
                        reconnect[i].cancelTest();
                        if (reader != null && !reader.link.syncing && !reader.receivedInput) reader.interrupt();
                    }
                }
                show();
            }
            if(event instanceof ScanResult) candidate((ScanResult)event);
            if(event instanceof Reader) consume((Reader)event);
            long time = now();
            for (Reconnect state : reconnect) if (state.expire(time)) show();
            if (event == VIBRATION || time >= nextVibration) updateVibration(time);
        }
    }
    @Override public void close(){
        scan(false);
        for (int i = 0; i < 2; i++) connected.set(i,null);
        for(Reader r:readers) if(r!=null) r.interrupt();
        for(Reader r:readers) if(r!=null) {
            try {r.join(1200);} catch(InterruptedException ignored){}
        }
        closeMouse();
        for(Pad pad:pads) if(pad!=null)pad.close();
        motionLink.close();
        registerMotion(false);
    }
}
