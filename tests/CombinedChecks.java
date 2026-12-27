package dev.joycon2.driver;

import java.util.Arrays;

final class CombinedChecks {
    public static void main(String[] args) {
        String app="dev.nxnative.android.peanuts", home="com.iisulauncher";
        MotionWindow ready=MotionWindow.OTHER.changed(0,home,"Main","another.launcher");
        assert ready==MotionWindow.READY;
        assert MotionWindow.OTHER.onPairConnected(home, "another.launcher")==ready;
        assert MotionWindow.OTHER.onPairConnected("custom.home", "custom.home")==ready;
        assert MotionWindow.OTHER.onPairConnected("dev.eden.eden_emulator", home)==MotionWindow.OTHER;
        assert MotionWindow.OTHER.onPairConnected(app, home)==MotionWindow.OTHER;
        assert MotionWindow.GAME.onPairConnected(home, home)==MotionWindow.GAME;
        assert ready.changed(0,app,"dev.nxnative.android.MainActivity",home)==ready;
        MotionWindow game=ready.changed(0,app,"dev.peanuts.app.GameActivity",home);
        assert game==MotionWindow.GAME;
        assert game.changed(1,home,"SecondaryHomeActivity",home)==game;
        assert game.changed(0,"com.android.systemui","Volume",home)==game;
        assert game.changed(0,home,"Home",home)==ready;
        assert game.changed(0,app,"dev.nxnative.android.MainActivity",home)==ready;
        assert ready.changed(0,"dev.eden.eden_emulator","Eden",home)==MotionWindow.OTHER;
        System.out.println("OK: direct game launch, library, second display, Home and Eden");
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
}
