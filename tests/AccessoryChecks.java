package dev.joycon2.driver;

import java.util.Arrays;

public class AccessoryChecks {
    static void put(byte[] report, int index, int value) {
        report[index] = (byte)value;
        report[index+1] = (byte)(value >> 8);
    }

    public static void main(String[] args) {
        mouseTest();
        batteryLevels();
        for (boolean left : new boolean[]{true,false}) idle(left);
        byte[] report = new byte[63];
        Buttons.Half l = new Buttons.Half(), r = new Buttons.Half();
        Buttons map = new Buttons();
        int right = Buttons.KEYS.length+2;
        Motion sensor = new Motion();
        assert sensor.next(true,0) == null;
        byte[] off = sensor.next(false,10);
        assert off[3] == 5 && off[8] == 4;
        assert sensor.next(false,99) == null;
        assert sensor.next(false,270) != null;
        assert !sensor.confirm(new byte[]{12,1,1,4,16,120,0,0,0,0,0,0});
        assert sensor.confirm(new byte[]{12,1,1,5,16,120,0,0,0,0,0,0});
        assert sensor.next(false,700) == null;
        byte[] on = sensor.next(true,800);
        assert on[3] == 4 && on[8] == 0x37;
        put(report,52,4096);
        put(report,54,-819);
        String motion = Motion.events(report,120000);
        assert motion.startsWith("3,0,0,3,1,0,3,2,4096,3,3,-572");
        assert motion.endsWith("4,5,120000,");
        l.face = 128;
        for (int buttons : new int[]{64,128,192}) {
            r.face = buttons;
            map.combined(l,r);
            assert map.current[right] == 0 && map.current[right+1] == 0;
        }
        l.face = r.face = 0;
        System.out.println("OK: motion reporting, retry, units and no trigger-to-stick mapping");

        Rumble rumble = new Rumble();
        assert rumble.request(0,100,0) == null;
        byte[] start = rumble.request(Rumble.FULL,100,5);
        assert start.length == 17 && start[0] == 0 && start[1] == 0x50;
        for (int i=2; i<=12; i+=5)
            assert Arrays.equals(Arrays.copyOfRange(start,i,i+5),new byte[]{-121,-47,34,17,45});
        assert Arrays.equals(start,rumble.request(Rumble.FULL,100,6));
        rumble.sent(6);
        assert rumble.request(Rumble.FULL,100,29) == null;
        assert rumble.request(Rumble.FULL,100,30)[1] == 0x51;
        assert Arrays.equals(Arrays.copyOfRange(rumble.request(0,100,30),2,7),new byte[]{-121,1,32,17,0});
        rumble.sent(30);
        assert rumble.request(0,100,31) == null;
        System.out.println("OK: rumble packets, retry, rate limit and stop");

        Pointer p = new Pointer();
        put(report,16,65534);
        put(report,18,2);
        r.face = 64;
        for (int i=0; i<4; i++) assert p.sample(report,r,false,i).isEmpty();
        assert !p.active;
        r.face = 0;
        put(report,16,65514);
        for (int t=0; t<3; t++) {
            put(report,16,65514+10*t);
            p.sample(report,r,false,4);
        }
        assert p.active;
        put(report,16,2);
        put(report,18,65534);
        r.face = 0;
        assert p.sample(report,r,false,5).equals("2,0,4,2,1,-4,");
        r.face = 128;
        assert p.sample(report,r,false,6).equals("1,273,1,");
        r.mouse = true;
        r.y = -1200;
        assert p.sample(report,r,false,7).equals("2,8,1,");
        map.combined(l,r);
        assert map.current[7] == 0 && map.current[right+1] == 0;
        report[20] = (byte)255;
        assert p.sample(report,r,false,8).equals("1,273,0,");
        assert !p.active;
        report[20] = 10;
        put(report,22,500);
        for (int i=9; i<20; i++) assert p.sample(report,r,false,i).isEmpty();
        assert !p.active;
        System.out.println("OK: surface, wrap, button suppression, lift, scroll and skin rejection");
    }

    private static void batteryLevels() {
        byte[] frame = new byte[63];
        int[] mv = {0,2000,3000,3135,3212,3345,3592,65535};
        int[] expected = {0,0,-1,1,2,3,4,0};
        for (int i=0; i<mv.length; i++) {
            IdleReports reports = new IdleReports();
            put(frame,31,mv[i]);
            reports.deliver(frame,true,1);
            assert reports.batteryBars == expected[i];
        }
        IdleReports right = new IdleReports();
        put(frame,31,3592);
        right.deliver(frame,false,1);
        put(frame,31,3000);
        right.deliver(frame,false,2);
        assert right.batteryBars == 4;
        for (int i=3; i<200; i++) right.deliver(frame,false,i);
        assert right.batteryBars == -1;
        IdleReports left = new IdleReports();
        put(frame,31,3345);
        frame[33] = 0x34;
        left.deliver(frame,true,1);
        assert left.charging && !right.charging;
        for (int status : new int[]{0x20,0x34,0,0x34,0xff}) {
            frame[33] = (byte)status;
            left.deliver(frame,true,2);
            assert left.charging == (status == 0x34);
            assert left.batteryBars == 3;
        }
        System.out.println("OK: independent charging, full, unplugged and unknown reports");
        System.out.println("OK: per-controller battery estimates, unknown voltage and transient dips");
    }

    private static void mouseTest() {
        Pointer.Test test = new Pointer.Test();
        byte[] frame = new byte[63];
        Buttons.Half half = new Buttons.Half();
        half.ready = true;
        for (int side : new int[]{0,1}) {
            int other = 1-side;
            for (int i=0; i<3; i++) {
                put(frame,16,10*i);
                put(frame,18,50-5*i);
                test.sample(side,frame,half,1000+i);
            }
            assert test.side(1003) == side;
            assert test.x > 0 && test.y < 0;
            test.sample(other,null,half,1004);
            assert test.side(1004) == side;
            half.face = 64;
            test.sample(side,frame,half,1005);
            assert test.buttons == 1;
            half.face = 128;
            test.sample(side,frame,half,1006);
            assert test.buttons == 2;
            half.face = 0;
            half.aux = side==0 ? 8 : 4;
            half.y = -1200;
            test.sample(side,frame,half,1007);
            assert test.buttons == 4 && test.scroll == 1;
            half.aux = 0;
            half.y = 1200;
            test.sample(side,frame,half,1080);
            test.sample(side,frame,half,1150);
            assert test.buttons == 0 && test.scroll == -1;
            assert test.side(1500) == -1;
            half.y = 0;
            frame[20] = (byte)255;
            test.sample(side,frame,half,1151);
            assert test.side(1151) == -1;
            frame[20] = 0;
        }
        for (int i=0; i<3; i++) {
            put(frame,16,40*i);
            test.sample(1,frame,half,2000+i);
        }
        assert test.side(2003) == 1;
        test.sample(1,null,half,2004);
        assert test.side(2004) == -1;
        System.out.println("OK: mouse test on either side, ownership, clicks, scroll, lift and disconnect");
    }

    private static void idle(boolean left) {
        IdleReports filter = new IdleReports();
        byte[] f = new byte[63];
        f[20] = (byte)255;
        int stick = left ? 10 : 13, face = left ? 6 : 4;
        f[stick+1] = 8;
        f[stick+2] = (byte)128;
        assert filter.deliver(f,left,1);
        filter.calibrated(2048,2048);
        int count = 0;
        for (int n=0; n<65; n++) {
            f[stick]=(byte)n;
            if (filter.deliver(f,left,100+n*15)) count++;
        }
        assert count == 13;
        f[face]=1;
        assert filter.deliver(f,left,1065);
        f[face]=0;
        assert filter.deliver(f,left,1080);
        assert filter.deliver(f,left,4000);
        assert !filter.deliver(f,left,4015);
        f[stick]=(byte)150;
        assert filter.deliver(f,left,4020);
        f[stick]=0;
        assert filter.deliver(f,left,4035);
        assert filter.deliver(f,left,7000);
        filter.streaming=true;
        assert filter.deliver(f,left,7015);
        filter.streaming=false;
        assert filter.deliver(f,left,10000);
        f[20]=0;
        assert filter.deliver(f,left,10015);
        f[20]=(byte)255;
        assert filter.deliver(f,left,13000);
        f[7]=32; f[9]=2;
        assert filter.deliver(f,left,13015);
        assert filter.deliver(f,left,16000);
        f[7]=0;
        assert filter.deliver(f,left,16015);
    }
}
