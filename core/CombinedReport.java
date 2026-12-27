package dev.joycon2.driver;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

// Pack only the controls and the two sensors. The host owns the HID framing.
final class CombinedReport {
    private final ByteBuffer data = ByteBuffer.allocate(21).order(ByteOrder.LITTLE_ENDIAN);
    private static int stick(int v) { return Math.round((v+2047)*255f/4094); }
    private static final int[] HAT = {7,0,1,6,8,2,5,4,3};

    byte[] update(int[] v, byte[] motion) {
        int axis=Buttons.KEYS.length;
        for(int i=0; i<4; i++) data.put(i,(byte)stick(v[axis+i]));
        data.put(4,(byte)(v[6]*255));
        data.put(5,(byte)(v[7]*255));
        int hat=HAT[4+v[axis+4]+3*v[axis+5]];
        data.put(6,(byte)(hat | v[2]<<4 | v[0]<<5 | v[1]<<6 | v[3]<<7));
        int buttons=0;
        for(int i=0;i<8;i++) buttons|=v[i+4]<<i;
        data.put(7,(byte)buttons);
        data.put(8,(byte)0);
        if(motion!=null) for(int i=0;i<3;i++){
            int gyro=(short)Protocol.word(motion,54+i*2);
            int acc=(short)Protocol.word(motion,48+i*2);
            data.putShort(9+i*2,limit((int)Math.round(Math.toDegrees(gyro*40.0/32767)*16.4)));
            data.putShort(15+i*2,limit(2*acc));
        }
        return data.array();
    }

    private static short limit(int v){ return (short)Math.max(-32768,Math.min(32767,v)); }
}
