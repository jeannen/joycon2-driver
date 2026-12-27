// This file contains Android gamepad registration and input delivery.
package dev.joycon2.driver;

import java.io.*;
import java.util.concurrent.TimeUnit;
import android.view.InputDevice;

final class Pad implements AutoCloseable {
    static final String PREFIX="Joy-Con 2 ";
    static final String EXTRAS=PREFIX+"Extras";
    final String name;
    final Buttons map=new Buttons();
    final Process process;
    static String registration(String name,int mode){
        if (mode == 0) {
            return "{\"id\":1,\"command\":\"register\",\"name\":\""+EXTRAS+"\",\"vid\":65534,\"pid\":23455,"+
                "\"bus\":\"bluetooth\",\"configuration\":[{\"type\":100,\"data\":[1]},{\"type\":101,\"data\":"+
                java.util.Arrays.toString(Shortcuts.KEYS)+"}]}";
        }
        StringBuilder info=new StringBuilder();
        for(int axis:Buttons.AXES){
            int max=axis>=16?1:2047;
            if(info.length()>0) info.append(',');
            info.append("{\"code\":"+axis+",\"info\":{\"minimum\":-"+max+",\"maximum\":"+max+
                ",\"value\":0,\"resolution\":0,\"fuzz\":0,\"flat\":0}}");
        }
        return "{\"id\":1,\"command\":\"register\",\"name\":\""+name+"\",\"vid\":65534,\"pid\":"+(23450+mode)+
           ",\"bus\":\"bluetooth\",\"configuration\":[{\"type\":100,\"data\":[1,3]},{\"type\":101,\"data\":"+
           java.util.Arrays.toString(Buttons.KEYS)+"},{\"type\":103,\"data\":"+java.util.Arrays.toString(Buttons.AXES)+
           "}],\"abs_info\":["+info+"]}";
    }
    final PrintWriter output;

    Pad(int mode) throws IOException {
        name=mode==0?EXTRAS:PREFIX+(mode==4?"Pair":"P"+mode);
        process=new ProcessBuilder("/system/bin/uinput","-").redirectErrorStream(true).start();
        output=new PrintWriter(process.getOutputStream(),true);
        output.println(registration(name,mode));
    }

    void awaitDevice() throws Exception {
        for(int i=0;i<40;i++) {
            Thread.sleep(100);
            if(!process.isAlive()) {
                BufferedReader lines=new BufferedReader(new InputStreamReader(process.getInputStream()));
                String message=lines.readLine();
                throw new IOException("Controller process exited "+process.exitValue()+" "+message);
            }
            if (isRegistered()) return;
        }
        throw new IOException("Gamepad unavailable");
    }
    boolean isRegistered() {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            if (device == null || !name.equals(device.getName())) continue;
            if (EXTRAS.equals(name)) return device.supportsSource(InputDevice.SOURCE_KEYBOARD);
            if (!device.supportsSource(InputDevice.SOURCE_GAMEPAD)) continue;
            if (!device.supportsSource(InputDevice.SOURCE_JOYSTICK)) continue;
            JoyRadio.log(name + " registered as device " + id);
            return true;
        }
        return false;
    }
    void send(String events) throws IOException {
        if(events.isEmpty()) return;
        output.println("{\"command\":\"inject\",\"id\":1,\"events\":["+events+"0,0,0]}");
        if(output.checkError()) throw new IOException("Gamepad closed");
    }
    public void close(){
        output.close();
        try { if(!process.waitFor(1500,TimeUnit.MILLISECONDS)) process.destroy(); }
        catch(InterruptedException ex){process.destroy();}
    }
}
