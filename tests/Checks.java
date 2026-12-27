// This file contains offline checks for lights, reconnects and button mappings.
package dev.joycon2.driver;
public class Checks {
    public static void main(String[] a){
        checkSidewaysShoulders();
        TesterHold hold = new TesterHold();
        hold.update(1,true,500);
        hold.update(1,true,850);
        hold.update(2,false,900);
        assert hold.elapsed(3499) == 2999;
        hold.update(1,false,3499);
        assert hold.elapsed(3500) == 0;
        hold.update(2,true,3600);
        assert hold.elapsed(6600) == TesterHold.DURATION;
        hold.reset();
        assert hold.elapsed(6900) == 0;
        Buttons.Half preview = new Buttons.Half();
        preview.face = 4;
        preview.aux = 64;
        preview.rear = true;
        assert preview.pressed() == 0x14004;
        System.out.println("OK: physical buttons, short B, repeats, second device, hold threshold and cancellation");
        assert Listening.shouldStart(true, false, false, true);
        assert Listening.shouldStart(false, true, true, true);
        assert !Listening.shouldStart(false, false, true, true);
        assert !Listening.shouldStart(false, true, false, true);
        assert !Listening.shouldStart(false, true, true, false);
        assert !Listening.shouldStart(true, false, false, false);
        System.out.println("OK: setup, restart, Stop, no saved controller and denied permission");
        assert Protocol.side(null) == -1 && !Protocol.sync(new byte[7]);
        for (int side = 0; side < 2; side++) {
            byte[] advert = java.util.Arrays.copyOf(Protocol.prefix(side), 16);
            assert Protocol.side(advert) == side && Protocol.sync(advert);
            advert[15] = 7;
            assert !Protocol.sync(advert);
            advert[5] = 0;
            assert Protocol.side(advert) == -1;
        }
        assert !Wake.allowed("", "nearby", true, false);
        assert !Wake.allowed("", "nearby", false, true);
        assert Wake.allowed("", "nearby", true, true);
        assert !Wake.allowed("saved", "nearby", true, true);
        assert Wake.allowed("saved", "saved", false, false);
        System.out.println("OK: both advertisements, initial SYNC and saved-only background connections");
        PlayerLight light = new PlayerLight();
        byte[] ack = {9, 1, 1, 7};
        assert light.confirm(ack) == 0;
        byte[] firstSlot = {9, -111, 1, 7, 0, 8, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0};
        assert java.util.Arrays.equals(light.next(1, 0), firstSlot);
        assert light.confirm(new byte[]{9, 1, 1}) == 0;
        assert light.confirm(new byte[]{12, 1, 1, 7}) == 0;
        assert light.next(1, 299) == null;
        for (int i = 1; i < 5; i++) assert light.next(1, i * 300) != null;
        assert light.next(1, 1500) == null;
        for (int slot : new int[]{2, 1}) {
            assert light.next(slot, 2000)[8] == (1 << (slot - 1));
            assert light.confirm(ack) == slot;
            assert light.next(slot, 2400) == null;
        }
        Grip order = new Grip(false);
        for (int layout : new int[]{0, 1, 2, 3, 4}) {
            assert order.slot(layout, 0) == 1;
            assert order.slot(layout, 1) == (layout == 3 ? 2 : 1);
        }
        PlayerLight leftLight = new PlayerLight();
        PlayerLight rightLight = new PlayerLight();
        assert leftLight.next(order.slot(4, 0), 0)[8] == 1;
        assert rightLight.next(order.slot(4, 1), 0)[8] == 1;
        assert leftLight.confirm(ack) == 1 && rightLight.confirm(ack) == 1;
        assert leftLight.next(order.slot(3, 0), 500) == null;
        assert rightLight.next(order.slot(3, 1), 500)[8] == 2;
        assert rightLight.confirm(ack) == 2;
        assert rightLight.next(order.slot(4, 1), 1000)[8] == 1;
        System.out.println("OK: pair 1/1, split 1/2, solo 1, rejoin, acknowledgement and retry limit");
        Wake watch=new Wake();
        assert !watch.accept(false,false,5);
        assert watch.accept(false,true,100);
        assert !watch.accept(false,true,120);
        assert watch.accept(true,true,130);
        assert watch.accept(false,true,2300);
        for(int i=1;i<50;i++)assert !watch.accept(false,true,2300+i*100);
        assert watch.accept(false,true,7300);
        System.out.println("OK: ignore unknown wake, debounce, SYNC, later wake and bounded retries");
        Buttons.Half l=new Buttons.Half(), r=new Buttons.Half();
        byte[] left=new byte[63],right=left.clone();
        left[12]=(byte)128;right[15]=(byte)128;
        left[6]=64;right[4]=64;
        left[11]=8;right[14]=8;
        l.read(left,true);
        r.read(right,false);
        Grip grip = new Grip(true);
        assert grip.update(l,r,3,0)==3;
        assert grip.update(l,r,3,5000)==3;
        Buttons together = new Buttons();
        assert together.update(4,l,r,grip).contains("1,310,1,");
        l.face=r.face=0;
        assert together.update(4,l,r,grip).contains("1,310,0,");
        l.face=2;r.face=8;
        String events=together.update(4,l,r,grip);
        assert events.contains("1,304,1,") && events.contains("3,17,-1,");
        assert together.update(4,l,r,grip).isEmpty();
        l.face=r.face=48;
        assert grip.update(l,r,4,5010)==4;
        l.face=r.face=0;
        l.aux=1;
        grip.update(l,r,4,5100);
        assert grip.menu==0;
        l.aux=0;
        grip.update(l,r,4,5150);
        assert grip.menu==1;
        l.aux=1;r.aux=2;
        grip.update(l,r,4,5300);
        grip.update(l,r,4,8299);
        assert !grip.choosing() && grip.menu==0;
        grip.update(l,r,4,8300);
        assert grip.choosing() && grip.muted();
        PlayerLight moving = new PlayerLight();
        int[] sweep = {1,2,4,8,4,2,1};
        for (int i=0; i<sweep.length; i++) {
            assert moving.next(0,i*220)[8] == sweep[i];
            assert moving.confirm(ack)>0;
        }
        assert moving.next(2,1400)[8]==2;
        l.aux=r.aux=0;
        grip.update(l,r,4,8500);
        l.face=48;
        assert grip.update(l,r,4,8600)==4;
        l.face=0;r.face=48;
        assert grip.update(l,r,4,8800)==3;
        Buttons single = new Buttons();
        assert single.update(2,l,r,grip).isEmpty();
        r.face=0;
        grip.update(l,r,3,8900);
        l.x=2047;l.face=1;
        events=single.update(1,l,r,grip);
        assert events.contains("1,304,1,") && events.contains("3,1,-2047,");
        l.x=l.face=0;
        for (long time : new long[]{10000,30000}) {
            l.aux=1;r.aux=2;
            grip.update(l,r,3,time);
            grip.update(l,r,3,time+3000);
            l.aux=r.aux=0;
            grip.update(l,r,3,time+3100);
            if (time==10000) {
                l.face=48;
                grip.update(l,r,3,time+3200);
                l.face=0;
                assert grip.update(l,r,3,time+13000)==3;
                assert !grip.choosing();
                grip.update(l,r,3,time+13100);
            } else {
                l.face=r.face=64;
                assert grip.update(l,r,3,time+3200)==4;
                assert grip.muted();
            }
        }
        System.out.println("OK: racing, timed setup, split, rejoin, timeout, input suppression and taps");
        l.face=r.face=0;
        right[4]=0;
        right[5]=64;
        r.read(right,false);
        assert r.chat();
        Grip chat = new Grip(false);
        Buttons pad = new Buttons();
        chat.update(l,r,3,0);
        assert pad.update(2,l,r,chat).isEmpty();
        chat.update(l,r,3,2999);
        assert !chat.choosing();
        chat.update(l,r,3,3000);
        assert chat.choosing();
        r.aux=0;
        chat.update(l,r,3,3100);
        r.aux=64;
        assert chat.update(l,r,3,3200)==3;
        assert !chat.choosing();
        r.aux=0;
        chat.update(l,r,3,3300);
        l.aux=1;r.aux=2;
        chat.update(l,r,3,3400);
        chat.update(l,r,3,6500);
        assert !chat.choosing() && chat.menu==3;
        l.aux=0;r.aux=64;
        Grip pass = new Grip(true);
        pass.update(l,r,4,0);
        assert pad.update(4,l,r,pass).contains("1,306,1,");
        pass.update(l,r,4,4000);
        assert !pass.choosing();
        r.aux=0;
        assert pad.update(4,l,r,pass).contains("1,306,0,");
        System.out.println("OK: C hold, cancel, normal +/- and game C press and release");
        for (int first : new int[]{1,0,1}) {
            Buttons.Half one = first == 1 ? r : l, two = first == 1 ? l : r;
            r.aux = 64;
            order.update(l,r,3,0);
            order.update(l,r,3,3000);
            r.aux = 0;
            order.update(l,r,3,3100);
            one.face = 48;
            order.update(l,r,3,3200);
            assert order.slot(3,first)==1 && order.slot(3,1-first)==0;
            one.face = 0;
            two.face = 48;
            assert order.update(l,r,3,3300)==3;
            assert order.slot(3,first)==1 && order.slot(3,1-first)==2;
            assert order.registeredPads(3,0)==0;
            assert order.registeredPads(3,1 << first)==1;
            assert order.registeredPads(3,1 << (1-first))==3;
            assert order.registeredPads(3,3)==3;
            assert order.registeredPads(2,2)==1;
            assert order.registeredPads(1,1)==1;
            assert order.registeredPads(4,4)==4;
            assert order.registeredPads(4,0)==0;
            two.face = 0;
            order.update(l,r,3,3400);
            one.face = first == 1 ? 2 : 1;
            assert new Buttons().update(order.source(3,1),l,r,order).contains("1,304,1,");
            assert new Buttons().update(order.source(3,2),l,r,order).isEmpty();
            one.face = 0;
            assert order.source(4,4)==4 && order.source(2,1)==2;
        }
        System.out.println("OK: right first, left first, swap in split mode, lights and game input");
        r.aux = 64;
        order.update(l,r,3,5000);
        order.update(l,r,3,8000);
        r.aux = 0;
        order.update(l,r,3,8100);
        l.face = 48;
        order.update(l,r,3,8200);
        l.face = 0;
        assert order.update(l,r,3,18000)==3 && order.playerOne==1;
        order.update(l,r,3,18010);
        byte[] dock = new byte[63], loose = new byte[63];
        dock[7]=32; dock[8]=46; dock[9]=2;
        loose[7]=(byte)224; loose[8]=(byte)255; loose[9]=15;
        loose[33]=52;
        for (int t=20000;t<=21000;t+=100) {
            l.observeGrip(dock,t);
            r.observeGrip(loose,t);
            assert order.update(l,r,3,t)==3;
        }
        for (int t=21100;t<=21600;t+=100) {
            r.observeGrip(dock,t);
            assert order.update(l,r,3,t)==3;
        }
        for (int t=21700;t<=22000;t+=100) {
            l.observeGrip(dock,t);
            r.observeGrip(dock,t);
            assert order.update(l,r,3,t)==3;
        }
        l.observeGrip(dock,22050);
        assert order.update(l,r,3,22050)==4 && !order.choosing();
        l.observeGrip(loose,22100);
        r.observeGrip(loose,22100);
        assert order.update(l,r,4,22100)==4;
        assert order.slot(4,0)==1 && order.slot(4,1)==1;
        System.out.println("OK: order after timeout, one attached, stale signal, stable grip, removal");
        checkGripButtons();
        for (boolean gameC : new boolean[]{false,true}) checkShortcuts(gameC);
        for (boolean gameC : new boolean[]{false,true}) {
            checkTester(gameC,Grip.PAIR);
            checkTester(gameC,Grip.BOTH);
        }
        System.out.println("OK: tester shows inputs without navigation, screenshots or player changes, then restores shortcuts");
    }

    static void checkGripButtons() {
        GripButtons enable = new GripButtons();
        byte[] ack = {8,1,0,2};
        assert enable.next(false,0)==null && !enable.confirm(ack);
        assert java.util.Arrays.equals(enable.next(true,0),new byte[]{8,-111,0,2,0,4,0,0,1,0,0,0});
        assert !enable.confirm(new byte[]{9,1,1,7}) && !enable.confirm(new byte[]{8,1,0});
        assert enable.next(true,499)==null && enable.next(true,500)!=null;
        assert enable.confirm(ack) && enable.next(true,1300)==null;
        assert enable.next(false,1400)==null;
        for(int n=0;n<4;n++) assert enable.next(true,1500+n*500)!=null;
        assert enable.next(true,4000)==null;

        Buttons.Half l = new Buttons.Half(), r = new Buttons.Half();
        l.ready = r.ready = true;
        Buttons input = new Buttons();
        Grip normal = new Grip(false), game = new Grip(true);
        byte[] frame = new byte[63];
        frame[7]=34; frame[9]=2;
        l.observeGrip(frame,0); l.read(frame,true);
        r.observeGrip(frame,0); r.read(frame,false);
        assert l.rear && !r.rear;
        assert normal.shortcuts.events(l,r,true,false).equals("1,256,1,");
        frame[7]=33;
        r.read(frame,false);
        assert normal.shortcuts.events(l,r,true,false).equals("1,257,1,");
        assert input.update(4,l,r,normal).isEmpty();
        normal.update(l,r,4,0);
        normal.update(l,r,4,3100);
        assert !normal.choosing();
        assert input.update(4,l,r,game).isEmpty();
        r.aux=4;
        assert input.update(4,l,r,game).equals("1,318,1,");
        r.rear=false;
        assert normal.shortcuts.events(l,r,true,false).equals("1,257,0,");
        assert input.update(4,l,r,game).isEmpty();
        r.aux=0;
        frame[7]=(byte)227; frame[9]=15;
        l.observeGrip(frame,4000); l.read(frame,true);
        assert !l.rear && input.update(4,l,r,game).equals("1,318,0,");
        assert normal.shortcuts.events(l,r,true,false).equals("1,256,0,");
        System.out.println("OK: grip command, retries, reattach, GL, GR, C, right stick overlap and detach");
    }
    static void checkSidewaysShoulders() {
        for (int side : new int[]{1, 2}) {
            Buttons pad = new Buttons();
            Grip grip = new Grip(false);
            Buttons.Half left = new Buttons.Half(), right = new Buttons.Half();
            Buttons.Half half = side == 1 ? left : right;
            half.face = 0xc0;
            assert pad.update(side, left, right, grip).isEmpty();
            half.face |= 0x20;
            assert pad.update(side, left, right, grip).equals("1,310,1,");
            half.face |= 0x10;
            assert pad.update(side, left, right, grip).equals("1,311,1,");
            grip.sidewaysShoulders = true;
            assert pad.update(side, left, right, grip).equals("1,312,1,1,313,1,");
            grip.sidewaysShoulders = false;
            assert pad.update(side, left, right, grip).equals("1,312,0,1,313,0,");
            half.face = 0;
            assert pad.update(side, left, right, grip).equals("1,310,0,1,311,0,");
            left.face = right.face = 0xc0;
            assert pad.update(Grip.PAIR, left, right, grip).equals("1,310,1,1,311,1,1,312,1,1,313,1,");
        }
        System.out.println("OK: sideways SL/SR, optional shoulders, held releases and paired controls");
    }

    static void checkTester(boolean gameC, int layout) {
        Grip grip = new Grip(gameC);
        Shortcuts keys = grip.shortcuts;
        Buttons.Half l = new Buttons.Half(), r = new Buttons.Half();
        l.ready = r.ready = true;
        boolean paired = layout == Grip.PAIR;
        l.aux = 32;
        r.aux = 16;
        grip.update(l,r,layout,10,true);
        assert keys.events(l,r,paired,grip.muted()).isEmpty();
        assert l.pressed() == 32 << 8 && r.pressed() == 16 << 8;
        r.aux = 2;
        grip.update(l,r,layout,20,true);
        assert !keys.screenshot && grip.menu == 2;
        l.aux = r.aux = 0;
        grip.update(l,r,layout,30,true);
        assert !keys.back && !grip.muted();
        l.aux = gameC ? 1 : 0;
        r.aux = gameC ? 2 : 64;
        grip.update(l,r,layout,40,true);
        assert grip.update(l,r,layout,4040,true) == layout;
        assert !grip.muted();
        grip.update(l,r,layout,4050);
        grip.update(l,r,layout,8050);
        assert !grip.choosing();
        l.aux = r.aux = 0;
        grip.update(l,r,layout,8060);
        // Releasing a button after leaving the tester must not navigate.
        l.aux = 32;
        r.aux = 16;
        grip.update(l,r,layout,8100,true);
        grip.update(l,r,layout,8200);
        assert !keys.goHome;
        l.aux = r.aux = 0;
        grip.update(l,r,layout,8300);
        assert !keys.back;
        l.aux = 32;
        r.aux = 16;
        grip.update(l,r,layout,8400);
        assert keys.goHome;
        l.aux = r.aux = 0;
        grip.update(l,r,layout,8500);
        assert keys.back;
    }

    static void checkShortcuts(boolean gameC) {
        Grip grip = new Grip(gameC);
        Shortcuts keys = grip.shortcuts;
        Buttons.Half l=new Buttons.Half(), r=new Buttons.Half();
        l.ready=r.ready=true;
        byte[] frame=new byte[63];
        frame[5]=48;
        r.read(frame,false);
        l.read(frame,true);
        assert l.aux==32 && r.aux==16;
        grip.update(l,r,4,0);
        assert keys.events(l,r,true,false).equals("1,172,1,");
        grip.update(l,r,4,30);
        assert keys.events(l,r,true,false).isEmpty();
        r.aux=l.aux=0;
        grip.update(l,r,4,60);
        assert keys.events(l,r,true,false).equals("1,172,0,1,158,1,0,0,0,1,158,0,");
        r.aux = 16;
        grip.update(l,r,4,80);
        assert keys.events(l,r,true,false).equals("1,172,1,");
        grip.update(l,r,4,580);
        assert keys.events(l,r,true,false).isEmpty();
        grip.update(l,r,4,600,true);
        assert keys.events(l,r,true,false).equals("1,172,0,");
        grip.update(l,r,4,620);
        assert keys.events(l,r,true,false).isEmpty();
        r.aux = 0;
        grip.update(l,r,4,640);
        assert keys.events(l,r,true,false).isEmpty();
        for (int first=0;first<2;first++) {
            long t=1000+first*2000;
            l.aux=first==0?32:0;
            r.aux=first==1?2:0;
            grip.update(l,r,4,t);
            assert grip.menu==0 && !keys.screenshot;
            l.aux=32;r.aux=2;
            grip.update(l,r,4,t+50);
            assert keys.events(l,r,true,false).equals("1,29,1,1,125,1,1,31,1,0,0,0,1,31,0,1,125,0,1,29,0,");
            assert grip.menu==0 && !keys.back;
            grip.update(l,r,4,t+500);
            assert keys.events(l,r,true,false).isEmpty() && grip.menu==0;
            if(first==0) l.aux=0; else r.aux=0;
            grip.update(l,r,4,t+600);
            assert keys.events(l,r,true,false).isEmpty() && grip.menu==0;
            l.aux=r.aux=0;
            grip.update(l,r,4,t+700);
            assert keys.events(l,r,true,false).isEmpty() && grip.menu==0;
        }
        r.aux=2;
        grip.update(l,r,4,6000);
        r.aux=0;
        grip.update(l,r,4,6040);
        assert grip.menu==2;
        grip.update(l,r,4,6050);
        assert grip.menu==0;
        l.aux=32;
        grip.update(l,r,4,7000);
        l.aux=0;l.ready=false;
        grip.update(l,r,4,7100);
        assert !keys.back;
        System.out.println("OK: Home, Back, screenshot both orders, release, quick Plus, disconnect, gameC="+gameC);
    }
}
