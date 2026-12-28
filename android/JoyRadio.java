// This file contains the Bluetooth connection and commands for one Joy-Con 2.
package dev.joycon2.driver;

import android.bluetooth.*;
import static dev.joycon2.driver.Protocol.*;
import android.content.Context;
import android.os.SystemClock;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

final class JoyRadio extends BluetoothGattCallback implements AutoCloseable {
    final PlayerLight light = new PlayerLight();
    final GripButtons gripButtons = new GripButtons();
    private final Rumble rumble = new Rumble();
    private final Motion motion = new Motion();
    final IdleReports idle = new IdleReports();
    private BluetoothGattCharacteristic motor;
    static final UUID CCCD=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static long now(){return SystemClock.elapsedRealtime();}
    static void log(String msg){android.util.Log.i("JoyConDriver",msg);}

    final BluetoothDevice device;
    final int index;
    final boolean syncing;
    final BlockingQueue<String> replies=new LinkedBlockingQueue<>(16);
    final BlockingQueue<byte[]> input=new LinkedBlockingQueue<>(128);
    BluetoothGatt gatt;
    BluetoothGattCharacteristic output;
    volatile boolean closed;
    volatile int disconnectStatus = -1;
    volatile int pressed;
    volatile boolean pairing;
    private volatile boolean repliesEnabled;
    private final BlockingQueue<byte[]> pairingReplies = new ArrayBlockingQueue<>(2);
    private final BlockingQueue<Integer> controlReplies = new ArrayBlockingQueue<>(1);
    private volatile long lastButtonChange, lastReport;
    private int previousButtons;
    private int shortReports;

    JoyRadio(BluetoothDevice device,int index,boolean syncing){
        this.device=device;
        this.index=index;
        this.syncing=syncing;
    }
    @Override public void onConnectionStateChange(BluetoothGatt g,int status,int state){
        if(state==BluetoothProfile.STATE_CONNECTED && status==0) replies.offer("connected");
        if(state==BluetoothProfile.STATE_DISCONNECTED || status!=0) {
            if (!closed) disconnectStatus=status;
            closed=true;
            pairingReplies.offer(new byte[0]);
            controlReplies.offer(-1);
            replies.offer("disconnected "+status);
            input.offer(new byte[0]);
        }
    }
    @Override public void onMtuChanged(BluetoothGatt g,int size,int status){
        replies.offer(status==0 && size>=66?"mtu":"mtu rejected");
    }
    @Override public void onServicesDiscovered(BluetoothGatt g,int status){
        replies.offer(status==0?"services":"discovery failed");
    }
    @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int status){
        replies.offer(status==0?"subscribed":"subscription failed");
    }
    @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
        if (pairing && CONTROL.equals(c.getUuid())) controlReplies.offer(status);
    }
    @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){
        if (!closed && INPUT.equals(c.getUuid())) {
            if (value.length < 63) shortReports++;
            if (value.length >= 8) {
                int buttons = word(value, 4) | (word(value, 6) << 16);
                long time = now();
                if (lastReport == 0 || buttons != previousButtons) lastButtonChange = time;
                lastReport = time;
                previousButtons = buttons;
            }
            if (value.length >= 63 && idle.deliver(value,index == 0,lastReport)) input.offer(value);
        }
        if (!closed && RESPONSE.equals(c.getUuid())) {
            if (pairing && value.length > 0 && value[0] == 21) {
                pairingReplies.offer(value.clone());
                return;
            }
            if (gripButtons.confirm(value)) log("Grip buttons enabled on side " + index);
            if (motion.confirm(value)) log("Motion reports " + (value[3]==4 ? "on" : "off") + " on side " + index);
            int slot = light.confirm(value);
            if (slot > 0) log("Light confirmed on side " + index + " for slot " + slot);
        }
    }
    void await(boolean started,String expected,int seconds) throws Exception {
        if(!started) throw new IOException("Rejected "+expected);
        String reply=replies.poll(seconds,TimeUnit.SECONDS);
        if(!expected.equals(reply)) throw new IOException(expected+" / "+(reply==null?"timeout":reply));
    }
    void connect(Context ctx) throws Exception {
        gatt=device.connectGatt(ctx,false,this,BluetoothDevice.TRANSPORT_LE);
        await(gatt!=null,"connected",syncing ? 7 : 3);
    }
    void configure() throws Exception {
        await(gatt.requestMtu(247),"mtu",5);
        await(gatt.discoverServices(),"services",6);
        BluetoothGattService service=gatt.getService(SERVICE);
        if(service==null) throw new IOException("No Joy-Con service");
        BluetoothGattCharacteristic in=service.getCharacteristic(INPUT);
        output=service.getCharacteristic(OUTPUT);
        try {
            motor = find(UUID.fromString(index == 0 ? "289326cb-a471-485d-a8f4-240c14f18241"
                                                    : "fa19b0fb-cd1f-46a7-84a1-bbb09e00c149"));
        } catch (IOException e) { log("No vibration channel on side " + index); }
        if (output == null || !subscribe(in)) throw new IOException("Missing gamepad service");
        BluetoothGattCharacteristic response = service.getCharacteristic(RESPONSE);
        try {
            repliesEnabled = subscribe(response);
            if (!repliesEnabled) log("No command replies on side " + index);
        } catch (IOException e) {
            log("Light confirmation unavailable on side " + index + " " + e.getMessage());
        }
        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);
        write(Motion.select(2,Motion.FEATURES));
        Thread.sleep(500);
        write(Motion.select(4,Motion.FEATURES));
        if (motor != null) {
            Thread.sleep(45);
            try { write(new byte[]{1,-111,1,1,0,0,0,0}); }
            catch (IOException ignored) { log("Vibration setup busy on side " + index); }
        }
    }
    synchronized void write(byte[] command) throws IOException {
        if(closed || pairing || gatt.writeCharacteristic(output,command,BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)!=0)
            throw new IOException("Controller busy");
    }
    private BluetoothGattCharacteristic find(UUID uuid) throws IOException {
        for (BluetoothGattService service : gatt.getServices()) {
            BluetoothGattCharacteristic c = service.getCharacteristic(uuid);
            if (c != null) return c;
        }
        throw new IOException("The controller has no pairing channel.");
    }

    private void checkSelection(Session session) throws IOException {
        if (!Setup.visible || !Bridge.running || Bridge.stopping || closed || !syncing ||
            !repliesEnabled || Bridge.current.get() != session || session.connected.get(index) != this) {
            throw new IOException("Open setup and connect the selected Joy-Con with SYNC.");
        }
    }

    // Send console commands only to the live link that the user approved.
    void remember(Session session, String address) throws Exception {
        byte[] host = Protocol.address(address);
        byte[] peer = Protocol.address(device.getAddress());
        if (host == null || peer == null || Arrays.equals(host,peer)) throw new IOException("Check the Bluetooth address.");
        synchronized (this) {
            checkSelection(session);
            if (pairing) throw new IOException("Pairing already started.");
            pairing=true;
        }
        try {
            BluetoothGattCharacteristic control = find(CONTROL);
            BluetoothGattCharacteristic commands = find(index == 0 ? PAIR_LEFT : PAIR_RIGHT);
            controlReplies.clear();
            pairingReplies.clear();
            int result = gatt.writeCharacteristic(control,new byte[]{1,0},BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            if (result != 0 || !Integer.valueOf(0).equals(controlReplies.poll(3,TimeUnit.SECONDS))) {
                throw new IOException("The Joy-Con did not start pairing.");
            }
            Pairing.remember(frame -> {
                checkSelection(session);
                int status = gatt.writeCharacteristic(commands,frame,BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
                if (status != 0) throw new IOException("Controller busy.");
                return pairingReplies.poll(3300,TimeUnit.MILLISECONDS);
            }, host, peer);
            session.prefs.edit().putString("host"+index,address).apply();
        } finally {
            pairing=false;
            controlReplies.clear();
            pairingReplies.clear();
        }
    }

    synchronized void testWake(Session session) {
        if (session != Bridge.current.get() || !Setup.visible || closed || pairing || Bridge.stopping ||
            session.connected.get(index) != this) return;
        if (!session.connected.compareAndSet(index,this,null)) return;
        session.reconnect[index].begin(now());
        gatt.disconnect();
    }
    boolean subscribe(BluetoothGattCharacteristic channel) throws Exception {
        if (channel == null || !gatt.setCharacteristicNotification(channel, true)) return false;
        BluetoothGattDescriptor descriptor = channel.getDescriptor(CCCD);
        if (descriptor == null) return false;
        int status = gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
        await(status == 0, "subscribed", 5);
        return true;
    }
    void updateGrip(boolean attached, long time) {
        if (pairing || closed) return;
        byte[] command = gripButtons.next(attached, time);
        if (command == null) return;
        try {
            write(command);
        } catch (IOException e) {
            log("Grip command busy on side " + index);
        }
    }
    void updateLight(int slot, long time) {
        if (pairing || closed) return;
        byte[] command = light.next(slot, time);
        if (command == null) return;
        try {
            write(command);
            log("Light requested on side " + index + " mask " + command[8]);
        } catch (IOException e) {
            log("Light write busy on side " + index);
        }
    }
    void updateMotion(boolean needed, long time) {
        if (pairing || closed) return;
        byte[] command = motion.next(needed,time);
        if (command == null) return;
        try { write(command); }
        catch (IOException ignored) { /* Retry after the pending light or grip write. */ }
    }
    private boolean confirmedWrite;
    synchronized long vibrate(int levels, int fallbackPercent, long time) {
        if (motor == null || closed || pairing) return Long.MAX_VALUE;
        byte[] packet = rumble.request(levels, fallbackPercent, time);
        if (packet == null) return rumble.refreshAt();
        try {
            if (gatt.writeCharacteristic(motor,packet,BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) == 0) {
                rumble.sent(time);
                if (!confirmedWrite && levels != 0) {
                    confirmedWrite = true;
                    log("First vibration write accepted on side " + index);
                }
                return rumble.refreshAt();
            }
            return time + 8;
        } catch (RuntimeException e) {
            motor = null;
            log("Vibration unavailable on side " + index);
            return Long.MAX_VALUE;
        }
    }
    byte[] report() throws Exception {
        byte[] r=input.poll(5,TimeUnit.SECONDS);
        if (r == null || r.length == 0) {
            if (lastReport != 0) {
                long unchanged = lastReport - lastButtonChange;
                log("Final button state on side " + index + " unchanged for " + unchanged +
                    " ms, short reports " + shortReports);
            }
            throw new IOException("Input ended");
        }
        return r;
    }
    private boolean released;
    @Override public synchronized void close(){
        if (released) return;
        released=true;
        closed=true;
        if(gatt!=null){
            try{gatt.disconnect();}catch(RuntimeException ignored){}
            try{gatt.close();}catch(RuntimeException ignored){}
        }
    }
}
