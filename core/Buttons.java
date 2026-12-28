// This file contains button and stick mappings for paired and sideways play.
// This file contains Joy-Con input mappings for Android gamepads.
package dev.joycon2.driver;

import java.util.Arrays;

final class Buttons {
    static final int[] KEYS={304,305,307,308,310,311,312,313,314,315,317,318,306};
    static final int[] AXES={0,1,2,5,16,17};
    static final class Half {
        int face,aux,x,y,cx,cy;
        boolean ready, rear;
        boolean mouse;
        private long attachedSince = -1, lastReport = -1;
        void observeGrip(byte[] report, long time) {
            // Charging grip on this pair: 20 xx 02. Loose: e0 ff 0f.
            boolean attached = (report[7] & 0xe0) == 0x20 && report[9] == 2;
            if (!attached) attachedSince = -1;
            else if (attachedSince < 0 || time - lastReport > 250) attachedSince = time;
            lastReport = time;
        }
        boolean attached() { return attachedSince >= 0; }
        boolean inGrip(long time) {
            return attachedSince >= 0 && lastReport - attachedSince >= 350 && time - lastReport <= 250;
        }
        static int scale(int delta) {
            if(Math.abs(delta)<150) return 0;
            return Math.max(-2047,Math.min(2047,delta*3/2));
        }
        void read(byte[] r,boolean left) {
            face=r[left?6:4]&255;
            aux=r[5]&(left?0x29:0x56);
            rear = attachedSince >= 0 && (r[7] & (left ? 2 : 1)) != 0;
            int p=left?10:13;
            int rx=(r[p]&255)|((r[p+1]&15)<<8);
            int ry=((r[p+1]&255)>>4)|((r[p+2]&255)<<4);
            if(!ready){
                if(Math.abs(rx-2048)>550 || Math.abs(ry-2048)>550) return;
                cx=rx;cy=ry;ready=true;
            }
            x=scale(rx-cx); y=scale(cy-ry);
        }
        boolean rail(){return (face&48)==48;}
        // Keep the physical buttons before the gamepad mapping rotates a single Joy-Con.
        int pressed() {
            return face | (aux << 8) | (rear ? 1 << 16 : 0);
        }
        boolean chat(){return (aux & 0x40) != 0;}
    }

    final int[] current=new int[KEYS.length+AXES.length];
    final int[] last=current.clone();
    static int bit(int v,int i){return (v>>i)&1;}
    void face(int bits,int a,int b,int x,int y){
        current[0]=bit(bits,a);current[1]=bit(bits,b);
        current[2]=bit(bits,x);current[3]=bit(bits,y);
    }
    void combined(Half l,Half r) {
        face(r.face,3,2,1,0);
        current[4]=bit(l.face,6); current[5]=bit(r.face,6);
        current[6]=bit(l.face,7); current[7]=bit(r.face,7);
        current[10]=bit(l.aux,3); current[11]=bit(r.aux,2);
        int axis = KEYS.length;
        current[axis]=l.x; current[axis+1]=l.y; current[axis+2]=r.x; current[axis+3]=r.y;
        current[axis+4]=bit(l.face,2)-bit(l.face,3);
        current[axis+5]=bit(l.face,0)-bit(l.face,1);
        if (l.mouse) maskMouse(0);
        if (r.mouse) maskMouse(1);
    }
    private void maskMouse(int side) {
        current[4+side] = current[6+side] = current[10+side] = 0;
        int axis = KEYS.length + side*2;
        current[axis] = current[axis+1] = 0;
    }
    void single(Half h,boolean left,boolean sidewaysShoulders){
        if(left) face(h.face,0,3,2,1); else face(h.face,1,3,0,2);
        current[4]=bit(h.face,5); current[5]=bit(h.face,4);
        if (sidewaysShoulders) {
            current[6]=bit(h.face,6);
            current[7]=bit(h.face,7);
        }
        current[10]=bit(h.aux,left?3:2);
        current[KEYS.length]=left?h.y:-h.y;
        current[KEYS.length+1]=left?-h.x:h.x;
        if (h.mouse) {
            current[6] = current[7] = current[10] = 0;
            current[KEYS.length] = current[KEYS.length+1] = 0;
        }
    }
    String update(int mode,Half l,Half r,Grip grip){
        Arrays.fill(current,0);
        if(mode != 0 && !grip.muted()){
            if (mode != 1 && grip.gameC && r.chat()) current[12] = 1;
            if(mode==4) {
                combined(l,r);
                current[8]=bit(grip.menu,0);
                current[9]=bit(grip.menu,1);
            } else {
                single(mode==1?l:r,mode==1,grip.sidewaysShoulders || grip.edenNative);
                current[9]=bit(grip.menu,mode==1?0:1);
            }
        }
        return changes();
    }
    String changes(){
        if(Arrays.equals(current,last)) return "";
        StringBuilder changes=new StringBuilder();
        for(int i=0;i<current.length;i++){
            if(last[i]==current[i]) continue;
            if(i<KEYS.length) changes.append("1,").append(KEYS[i]);
            else changes.append("3,").append(AXES[i-KEYS.length]);
            changes.append(',').append(current[i]).append(',');
            last[i]=current[i];
        }
        return changes.toString();
    }
}
