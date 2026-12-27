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
            if (value.length >= 63) input.offer(value);
        }
        if (!closed && RESPONSE.equals(c.getUuid())) {
            if (gripButtons.confirm(value)) log("Grip buttons enabled on side " + index);
            int slot = light.confirm(value);
            if (slot > 0) log("Light confirmed on side " + index + " for slot " + slot);
        }
    }
    void await(boolean started,String expected,int seconds) throws Exception {
        if(!started) throw new IOException("Rejected "+expected);
        String reply=replies.poll(seconds,TimeUnit.SECONDS);
        if(!expected.equals(reply)) throw new IOException(expected+" / "+(reply==null?"timeout":reply));
    }
    void open(Context ctx) throws Exception {
        gatt=device.connectGatt(ctx,false,this,BluetoothDevice.TRANSPORT_LE);
        await(gatt!=null,"connected",7);
        await(gatt.requestMtu(247),"mtu",5);
        await(gatt.discoverServices(),"services",6);
        BluetoothGattService service=gatt.getService(SERVICE);
        if(service==null) throw new IOException("No Joy-Con service");
        BluetoothGattCharacteristic in=service.getCharacteristic(INPUT);
        output=service.getCharacteristic(OUTPUT);
        if (output == null || !subscribe(in)) throw new IOException("Missing gamepad service");
        BluetoothGattCharacteristic response = service.getCharacteristic(RESPONSE);
        try {
            if (!subscribe(response)) log("No command replies on side " + index);
        } catch (IOException e) {
            log("Light confirmation unavailable on side " + index + " " + e.getMessage());
        }
        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);
        write(new byte[]{12,-111,1,2,0,4,0,0,-1,0,0,0});
        Thread.sleep(500);
        write(new byte[]{12,-111,1,4,0,4,0,0,-1,0,0,0});
    }
    void write(byte[] command) throws IOException {
        if(closed || gatt.writeCharacteristic(output,command,BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)!=0)
            throw new IOException("Controller busy");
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
        byte[] command = gripButtons.next(attached, time);
        if (command == null) return;
        try {
            write(command);
        } catch (IOException e) {
            log("Grip command busy on side " + index);
        }
    }
    void updateLight(int slot, long time) {
        byte[] command = light.next(slot, time);
        if (command == null) return;
        try {
            write(command);
            log("Light requested on side " + index + " mask " + command[8]);
        } catch (IOException e) {
            log("Light write busy on side " + index);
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
    @Override public void close(){
        closed=true;
        if(gatt!=null){
            try{gatt.disconnect();}catch(RuntimeException ignored){}
            try{gatt.close();}catch(RuntimeException ignored){}
        }
    }
}
