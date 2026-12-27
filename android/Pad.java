// This file contains Android gamepad registration and input delivery.
package dev.joycon2.driver;

import java.io.*;
import java.util.concurrent.TimeUnit;
import android.view.InputDevice;

final class Pad implements AutoCloseable {
    static final String PREFIX="Joy-Con 2 ";
    static final String PAIR=PREFIX+"Pair";
    static final String EXTRAS=PREFIX+"Extras";
    static final String MOUSE=PREFIX+"Mouse";
    static final String MOTION=PREFIX+"Motion";
    private InputDevice sensorDevice;
    private long pollAt;
    private boolean listening;
    static final String BUILT_IN="Thor built-in controls";
    static final String SLIDER_PAD="Thor Player 1";
    final String name;
    final Buttons map=new Buttons();
    final Process process;
    private volatile long vibratingUntil;
    private final EffectPad effectPad;
    int levels(long now) {
        if (effectPad != null) return effectPad.effects.levels(now);
        return now < vibratingUntil ? Rumble.ON_WITHOUT_LEVEL : 0;
    }

    long nextChange(long now) {
        if (effectPad != null) return effectPad.effects.nextChange(now);
        return vibratingUntil > now ? vibratingUntil : Long.MAX_VALUE;
    }

    static Pad mouse() throws IOException { return new Pad(-1, MOUSE); }
    static Pad motion() throws IOException { return new Pad(-2, MOTION); }

    boolean motionRequested(long now) {
        if (now >= pollAt) {
            pollAt = now+200;
            listening = sensorDevice != null && sensorDevice.isEnabled();
        }
        return listening;
    }

    static String registration(String name,int mode,int vendor,int product){
        if (mode == -2) {
            StringBuilder info = new StringBuilder();
            for (int axis=0; axis<6; axis++) {
                int max = axis < 3 ? 32768 : 2292000;
                if (axis != 0) info.append(',');
                info.append("{\"code\":"+axis+",\"info\":{\"minimum\":-"+max+",\"maximum\":"+max+
                    ",\"value\":0,\"resolution\":"+(axis < 3 ? 4096 : 1000)+",\"fuzz\":0,\"flat\":0}}");
            }
            return "{\"id\":1,\"command\":\"register\",\"name\":\""+MOTION+"\",\"vid\":65534,\"pid\":23457,"+
                "\"bus\":\"bluetooth\",\"configuration\":[{\"type\":100,\"data\":[3,4]},"+
                "{\"type\":103,\"data\":[0,1,2,3,4,5]},{\"type\":104,\"data\":[5]},"+
                "{\"type\":110,\"data\":[6]}],\"abs_info\":["+info+"]}";
        }
        if (mode == -1) {
            return "{\"id\":1,\"command\":\"register\",\"name\":\""+MOUSE+"\",\"vid\":65534,\"pid\":23456,"+
                "\"bus\":\"bluetooth\",\"configuration\":[{\"type\":100,\"data\":[1,2]},"+
                "{\"type\":101,\"data\":[272,273,274]},{\"type\":102,\"data\":[0,1,8]}]}";
        }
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
        String config = BUILT_IN.equals(name) ? "\"configuration\":[{\"type\":100,\"data\":[1,3]}," :
            "\"ff_effects_max\":8,\"configuration\":[{\"type\":100,\"data\":[1,3,21]},{\"type\":107,\"data\":[80]},";
        return "{\"id\":1,\"command\":\"register\",\"name\":\""+name+"\",\"vid\":"+vendor+",\"pid\":"+product+
           ",\"bus\":\"bluetooth\","+config+"{\"type\":101,\"data\":"+
           java.util.Arrays.toString(Buttons.KEYS)+"},{\"type\":103,\"data\":"+java.util.Arrays.toString(Buttons.AXES)+
           "}],\"abs_info\":["+info+"]}";
    }
    final PrintWriter output;

    Pad(int mode) throws IOException {
        this(mode, mode==0?EXTRAS:mode==4?PAIR:PREFIX+"P"+mode);
    }

    static Pad builtIn() throws IOException {
        return new Pad(1, BUILT_IN);
    }

    private Pad(int mode, String label) throws IOException {
        name=label;
        // Extras signals that a Joy-Con is back. Let the built-in pad release Player 1.
        if (!BUILT_IN.equals(name) && (mode == 1 || mode == 4)) {
            for (int i = 0; i < 20 && hasFallback(); i++) android.os.SystemClock.sleep(25);
        }
        boolean gamepad = mode > 0 && !BUILT_IN.equals(name);
        // Thor 377 remaps the first ordinary gamepad to 2020:0111. In split play
        // let it remap P1. Claiming that ID directly makes it remap P2 instead.
        boolean thorPair = mode == Grip.PAIR && EdenService.supported();
        int vendor = thorPair ? 0x2020 : 0xfffe;
        int product = thorPair ? 0x0111 : 23450+mode;
        effectPad = gamepad ? EffectPad.open(name, vendor, product) : null;
        if (effectPad != null) {
            process = null;
            output = null;
            return;
        }
        process=new ProcessBuilder("/system/bin/uinput","-").redirectErrorStream(true).start();
        output=new PrintWriter(process.getOutputStream(),true);
        output.println(registration(name,mode,vendor,product));
    }

    private static boolean hasFallback() {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            if (device == null) continue;
            String name = device.getName();
            if (BUILT_IN.equals(name) || SLIDER_PAD.equals(name)) return true;
        }
        return false;
    }

    void awaitDevice() throws Exception {
        for(int i=0;i<40;i++) {
            Thread.sleep(100);
            if(process != null && !process.isAlive()) {
                BufferedReader lines=new BufferedReader(new InputStreamReader(process.getInputStream()));
                String message=lines.readLine();
                throw new IOException("Controller process exited "+process.exitValue()+" "+message);
            }
            if (isRegistered()) {
                if (effectPad != null) {
                    JoyRadio.log(name + " using game vibration strengths");
                    return;
                }
                if (!BUILT_IN.equals(name) && !EXTRAS.equals(name) && !MOUSE.equals(name) && !MOTION.equals(name))
                    new Thread(this::readFeedback,"Joy-Con vibration").start();
                return;
            }
        }
        throw new IOException("Gamepad unavailable");
    }
    // Android writes consecutive JSON objects without newline separators.
    private void readFeedback() {
        try (Reader in = new InputStreamReader(process.getInputStream())) {
            StringBuilder event = new StringBuilder();
            for (int ch; (ch = in.read()) != -1;) {
                if (ch == '{' || event.length() >= 256) event.setLength(0);
                if (ch != '{' && event.length() == 0) continue;
                event.append((char)ch);
                if (ch != '}') continue;
                try {
                    org.json.JSONObject json = new org.json.JSONObject(event.toString());
                    if (json.optInt("id") == 1 && "vibrating".equals(json.optString("reason"))) {
                        vibratingUntil = json.optInt("status") > 0 ? JoyRadio.now()+750 : 0;
                        Session.feedbackChanged();
                    }
                } catch (org.json.JSONException ignored) {}
                event.setLength(0);
            }
        } catch (IOException ignored) {
            // Closing the input device also closes its feedback stream.
        } finally {
            vibratingUntil = 0;
            Session.feedbackChanged();
        }
    }
    boolean isRegistered() {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            if (device == null || !name.equals(device.getName())) continue;
            if (EXTRAS.equals(name)) return device.supportsSource(InputDevice.SOURCE_KEYBOARD);
            if (MOUSE.equals(name)) return device.supportsSource(InputDevice.SOURCE_MOUSE);
            if (MOTION.equals(name) && device.supportsSource(InputDevice.SOURCE_SENSOR)) {
                sensorDevice = device;
                return true;
            }
            if (!device.supportsSource(InputDevice.SOURCE_GAMEPAD)) continue;
            if (!device.supportsSource(InputDevice.SOURCE_JOYSTICK)) continue;
            JoyRadio.log(name + " registered as device " + id);
            return true;
        }
        return false;
    }
    void send(String events) throws IOException {
        if(events.isEmpty()) return;
        if (effectPad != null) {
            effectPad.send(map.current);
            return;
        }
        output.println("{\"command\":\"inject\",\"id\":1,\"events\":["+events+"0,0,0]}");
        if(output.checkError()) throw new IOException("Gamepad closed");
    }
    public void close(){
        if (effectPad != null) {
            effectPad.close();
            return;
        }
        output.close();
        try { if(!process.waitFor(1500,TimeUnit.MILLISECONDS)) process.destroy(); }
        catch(InterruptedException ex){process.destroy();}
    }
}
