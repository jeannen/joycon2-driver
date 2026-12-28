// This file contains tests for gamepad input and motion during game and controller changes.
package dev.joycon2.driver;

import java.util.Arrays;

final class CombinedChecks {
    private static void checkGyroTester() {
        GyroSample left = new GyroSample(), right = new GyroSample();
        int[] sample = new int[3];
        byte[] frame = new byte[64];
        left.record(frame,0);
        assert !left.read(0,sample);
        frame[42] = 1;
        left.record(frame,5);
        assert left.read(10,sample) && left.speed(10).equals("0°/s");
        frame[42] = 0;
        frame[44] = 2;
        frame[55] = -2;
        frame[57] = 6;
        frame[59] = -128;
        right.record(frame,10);
        assert right.read(20,sample) && Arrays.equals(sample,new int[]{-36,107,-2292});
        assert right.speed(20).equals("2292°/s");
        assert left.read(20,sample) && Arrays.equals(sample,new int[3]);
        right.clear();
        assert !right.read(30,sample);
        frame[44] = 0;
        left.record(frame,450);
        assert !left.read(506,sample) && left.speed(506).equals("—");
    }

    public static void main(String[] args) {
        checkGyroTester();
        checkStartup();
        checkTwoPlayers();
        String app="dev.nxnative.android.peanuts", home="com.iisulauncher";
        MotionWindow ready=MotionWindow.OTHER.changed(0,home,"Main","another.launcher");
        assert ready==MotionWindow.READY;
        assert MotionWindow.OTHER.onPairConnected(home, "another.launcher")==ready;
        assert MotionWindow.OTHER.onPairConnected("custom.home", "custom.home")==ready;
        String eden = "dev.eden.eden_emulator";
        String banana = "dev.bananative.app";
        assert MotionWindow.OTHER.onPairConnected(eden, home)==MotionWindow.EDEN;
        assert MotionWindow.OTHER.onPairConnected(eden+".relWithDebInfo", home)==MotionWindow.EDEN;
        assert MotionWindow.OTHER.onPairConnected(eden+".other", home)==MotionWindow.OTHER;
        assert MotionWindow.OTHER.onPairConnected(app, home)==ready;
        assert MotionWindow.OTHER.onPairConnected(banana, home)==ready;
        assert MotionWindow.GAME.onPairConnected(home, home)==MotionWindow.GAME;
        assert ready.changed(0,app,"dev.nxnative.android.MainActivity",home)==ready;
        MotionWindow game=ready.changed(0,app,"dev.peanuts.app.GameActivity",home);
        assert game==MotionWindow.GAME;
        assert ready.changed(0,"dev.nxnative.android","dev.peanuts.app.GameActivity",home)==game;
        assert ready.changed(0,"dev.nxnative.android.worldtest","dev.nxnative.android.GameActivity",home)==game;
        assert !MotionWindow.isPeanuts("dev.nxnative.android.worldtest");
        assert !MotionWindow.isPeanuts("dev.nxnative.android.other");
        assert MotionWindow.isBanana(banana) && MotionWindow.isBanana("dev.nxnative.android.worldtest");
        assert !MotionWindow.isBanana(app) && !MotionWindow.isBanana("dev.nxnative.android");
        assert !MotionWindow.isBanana("dev.nxnative.android.other") && !MotionWindow.isBanana(banana+".other");
        assert game.changed(1,home,"SecondaryHomeActivity",home)==game;
        assert game.changed(0,"com.android.systemui","Volume",home)==game;
        assert game.changed(0,"com.android.launcher3","com.android.quickstep.RecentsActivity",home)==game;
        assert game.changed(0,"com.odin.dualscreen.assistant","android.widget.FrameLayout",home)==game;
        assert game.changed(4,"com.odin.dualscreen.assistant","Panel",home)==game;
        assert game.changed(0,"com.retroarch.aarch64","RetroActivityFuture",home)==MotionWindow.OTHER;
        assert game.changed(0,"com.android.launcher3","Launcher",home)==MotionWindow.OTHER;
        assert game.changed(0,home,"Home",home)==ready;
        assert game.changed(0,app,"dev.nxnative.android.MainActivity",home)==ready;
        for (String name : new String[]{eden,eden+".relWithDebInfo"}) {
            assert MotionWindow.EDEN.changed(0,name,"org.yuzu.yuzu_emu.ui.main.MainActivity",home)==ready;
            assert MotionWindow.EDEN.changed(1,name,"org.yuzu.yuzu_emu.ui.main.MainActivity",home)==MotionWindow.EDEN;
        }
        assert ready.changed(0,eden,"Eden",home)==MotionWindow.EDEN;
        assert ready.changed(0,banana,"dev.nxnative.android.GameActivity",home)==game;
        assert game.changed(0,banana,"dev.nxnative.android.MainActivity",home)==ready;
        assert ready.changed(0,"other.app","dev.nxnative.android.GameActivity",home)==MotionWindow.OTHER;
        checkSwitching();
        checkDisconnects();
        System.out.println("OK: direct game launch, library, second display, Home, Peanuts, Banana and Eden");
        int[] v=new int[Buttons.KEYS.length+Buttons.AXES.length];
        int base=Buttons.KEYS.length;
        CombinedReport pad=new CombinedReport();
        byte[] state=pad.update(v,null);
        assert state.length==21 && (state[0]&255)==128 && (state[3]&255)==128;
        assert state[6]==8 && state[7]==0;
        v[base]=-2047; v[base+1]=2047;
        v[base+2]=2047; v[base+3]=-2047;
        v[base+4]=1; v[base+5]=-1;
        v[4]=1; v[5]=1;
        byte[] frame=new byte[63];
        AccessoryChecks.put(frame,52,4096);
        AccessoryChecks.put(frame,54,-819);
        state=pad.update(v,frame);
        assert state[0]==0 && state[1]==-1 && state[2]==-1 && state[3]==0;
        assert state[6]==1 && state[7]==3;
        assert Protocol.word(state,19)==8192;
        assert (short)Protocol.word(state,9)==-939;
        byte[] sensors=Arrays.copyOfRange(state,9,21);
        Arrays.fill(v,0);
        v[7]=1;
        state=pad.update(v,null);
        assert state[5]==-1 && state[7]==8 && state[2]==-128 && state[3]==-128;
        assert Arrays.equals(sensors,Arrays.copyOfRange(state,9,21));
        for(int i=0;i<4;i++){
            Arrays.fill(v,0);
            v[i]=1;
            assert (pad.update(v,null)[6]&255)==new int[]{40,72,24,136}[i];
        }
        System.out.println("OK: combined sticks, hat, ABXY, L+R, trigger and independent motion");
    }

    private static void checkDisconnects() {
        for (MotionWindow window : MotionWindow.values()) {
            for (int first = 0; first < 2; first++) {
                Grip grip = new Grip(false);
                grip.playerOne = first;
                for (int survivor = 0; survivor < 2; survivor++) {
                    MotionWindow.Ports ports = new MotionWindow.Ports();
                    int before = window.gamepads(grip.registeredPads(Grip.BOTH, Grip.BOTH));
                    int slot = grip.player(Grip.BOTH, survivor);
                    int remaining = window.gamepads(grip.registeredPads(Grip.BOTH, 1 << survivor));
                    int expected = window == MotionWindow.EDEN ? Grip.BOTH : slot;
                    assert before == Grip.BOTH;
                    assert remaining == (window == MotionWindow.EDEN && slot == 2 ? Grip.BOTH : slot);
                    assert ports.slots(window, remaining, before) == expected;
                    assert grip.source(Grip.BOTH, slot) == 1 << survivor;
                    assert grip.motionSide(Grip.BOTH, slot) == survivor;
                    assert ports.slots(window, before, remaining) == Grip.BOTH;
                    assert ports.slots(window, window.gamepads(0), before) == 0;
                }
            }
        }
    }

    private static void checkSwitching() {
        MotionWindow eden = MotionWindow.EDEN;
        MotionWindow.Ports ports = new MotionWindow.Ports();
        int slots = ports.slots(MotionWindow.READY, Grip.PAIR, 0);
        assert slots == Grip.BOTH;
        assert ports.slots(eden, Grip.PAIR, slots) == Grip.BOTH;
        assert ports.slots(eden, Grip.PAIR, 0) == 1;
        assert MotionWindow.OTHER.changed(0,"com.android.documentsui","Files","") == MotionWindow.READY;
        Grip grip = new Grip(false);
        Buttons.Half l = new Buttons.Half(), r = new Buttons.Half();
        Buttons buttons = new Buttons();
        r.face = 8;
        l.face = 1;
        for (int i = 0; i < 20; i++) {
            slots = ports.slots(eden, Grip.BOTH, slots);
            assert slots == Grip.BOTH;
            assert grip.source(Grip.BOTH, 1) == 2;
            assert grip.source(Grip.BOTH, 2) == 1;
            buttons.update(grip.source(Grip.BOTH, 2), l, r, grip);
            assert buttons.current[0] == 1;
            slots = ports.slots(eden, Grip.PAIR, slots);
            assert slots == Grip.BOTH;
            assert grip.source(Grip.PAIR, 1) == Grip.PAIR;
            assert grip.source(Grip.PAIR, 2) == 0;
            buttons.update(grip.source(Grip.PAIR, 2), l, r, grip);
            for (int v : buttons.current) assert v == 0;
            assert grip.motionSide(Grip.PAIR, 1) == 1;
        }
        assert ports.slots(eden, 0, slots) == 0;
        slots = ports.slots(MotionWindow.READY, Grip.PAIR, 0);
        assert ports.slots(MotionWindow.GAME, Grip.PAIR, slots) == Grip.BOTH;
        for (int i = 0; i < 20; i++) {
            slots = ports.slots(MotionWindow.GAME, Grip.BOTH, slots);
            assert slots == Grip.BOTH;
            slots = ports.slots(MotionWindow.GAME, Grip.PAIR, slots);
            assert slots == 1;
            assert ports.slots(MotionWindow.GAME, Grip.PAIR, slots) == 1;
        }
        assert ports.slots(MotionWindow.GAME, 0, slots) == 0;
        assert ports.slots(MotionWindow.GAME, Grip.PAIR, 0) == Grip.BOTH;
        assert ports.slots(MotionWindow.GAME, Grip.PAIR, Grip.BOTH) == Grip.BOTH;
        assert ports.slots(MotionWindow.GAME, 0, Grip.BOTH) == 0;
        System.out.println("OK: preserve gamepads through Recents and prepare both sensors on a late connection");
        assert ports.slots(MotionWindow.GAME, 1, 0) == 1;
        assert ports.slots(MotionWindow.READY, Grip.PAIR, 1) == Grip.BOTH;
        System.out.println("OK: prepare both sensors at launch and disconnect P2 after each in-game merge");
        System.out.println("OK: P1 stays connected, P2 releases every input, both leave on disconnect");
    }

    private static void checkTwoPlayers() {
        Grip grip = new Grip(false);
        for (int first=0; first<2; first++) {
            grip.playerOne = first;
            assert grip.motionSide(Grip.BOTH,1) == first;
            assert grip.motionSide(Grip.BOTH,2) == 1-first;
            assert grip.motionSide(Grip.PAIR,Grip.PAIR) == 1;
            assert grip.motionSide(1,1)==0 && grip.motionSide(2,1)==1;
        }
        byte[] frame=new byte[63];
        AccessoryChecks.put(frame,48,100);
        AccessoryChecks.put(frame,50,300);
        AccessoryChecks.put(frame,52,4096);
        AccessoryChecks.put(frame,54,819);
        AccessoryChecks.put(frame,56,-819);
        int[] buttons=new Buttons().current;
        CombinedReport first=new CombinedReport(), second=new CombinedReport();
        byte[] l=first.update(buttons,frame,1);
        byte[] r=second.update(buttons,frame,2);
        assert (short)Protocol.word(l,15)==-600 && Protocol.word(l,17)==200;
        assert Protocol.word(r,15)==600 && (short)Protocol.word(r,17)==-200;
        assert Protocol.word(l,19)==8192 && Protocol.word(r,19)==8192;
        assert (short)Protocol.word(l,9)==939 && (short)Protocol.word(r,9)==-939;
        first.update(buttons,null,2);
        for (int i=9;i<21;i++) assert l[i]==0;
        assert (short)Protocol.word(r,9)==-939;
        assert second.clearMotion();
        assert !second.clearMotion();
        for (int i=9;i<21;i++) assert r[i]==0;
        MotionStartup start=new MotionStartup();
        start.update(true,false,0);
        assert start.registration(Grip.BOTH)==0;
        start.fallback();
        assert start.registration(Grip.BOTH)==Grip.BOTH;
        System.out.println("OK: independent sideways sensors, reversed joins, source changes and fallback");
    }

    private static void checkStartup() {
        MotionStartup setup = new MotionStartup();
        assert setup.registration(Grip.PAIR) == Grip.PAIR;
        for (long t : new long[]{0, 20, 400, 3000, 7900}) {
            assert setup.update(true, false, t) == MotionStartup.State.PREPARING;
            assert setup.registration(Grip.PAIR) == 0;
        }
        assert setup.update(true, true, 7901) == MotionStartup.State.READY;
        assert setup.registration(Grip.PAIR) == Grip.PAIR;
        assert setup.update(true, true, 11000) == MotionStartup.State.READY;
        assert setup.update(true, false, 12000) == MotionStartup.State.PREPARING;
        assert setup.update(true, false, 20000) == MotionStartup.State.FALLBACK;
        assert setup.registration(Grip.PAIR) == Grip.PAIR;
        assert setup.update(true, false, 60000) == MotionStartup.State.FALLBACK;
        assert setup.update(false, false, 60001) == MotionStartup.State.NORMAL;
        assert setup.update(true, false, 60002) == MotionStartup.State.PREPARING;
        assert setup.update(false, false, 60003) == MotionStartup.State.NORMAL;
        assert setup.registration(Grip.BOTH) == Grip.BOTH;
        System.out.println("OK: no placeholder, slow startup, loss, stable fallback and split during setup");
    }
}
