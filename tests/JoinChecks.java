// This file contains tests for player order and the lights on each Joy-Con.
package dev.joycon2.driver;

public final class JoinChecks {
    private static void checkSessionLayout() {
        for (int side : new int[]{1,2}) {
            JoinOrder join = new JoinOrder();
            assert join.layout(Grip.PAIR,side,MotionWindow.READY) == Grip.PAIR;
            assert join.layout(side,3,MotionWindow.READY) == Grip.PAIR;
            assert join.layout(Grip.BOTH,3,MotionWindow.READY) == Grip.BOTH;
            assert join.layout(Grip.BOTH,side,MotionWindow.GAME) == Grip.BOTH;
            assert join.layout(Grip.BOTH,3,MotionWindow.GAME) == Grip.BOTH;
            assert join.layout(Grip.BOTH,0,MotionWindow.GAME) == Grip.PAIR;
            assert join.layout(Grip.BOTH,0,MotionWindow.OTHER) == Grip.PAIR;
            assert join.layout(side,0,MotionWindow.READY) == Grip.PAIR;
            for (MotionWindow game : new MotionWindow[]{MotionWindow.EDEN,MotionWindow.GAME}) {
                assert join.layout(Grip.BOTH,3,game) == Grip.BOTH;
                assert join.layout(Grip.BOTH,3,MotionWindow.OTHER) == Grip.BOTH;
                assert join.layout(Grip.BOTH,3,MotionWindow.READY) == Grip.PAIR;
                assert join.layout(Grip.BOTH,3,MotionWindow.READY) == Grip.BOTH;
            }
        }
    }

    public static void main(String[] args) {
        checkSessionLayout();
        for (int snapshot = -1; snapshot <= 256; snapshot++) {
            int left = EdenPlayers.slot(snapshot, 0);
            int right = EdenPlayers.slot(snapshot, 1);
            switch (snapshot) {
                case 0x11: assert left == 1 && right == 1; break;
                case 0x22: assert left == 2 && right == 2; break;
                case 0x12: assert left == 2 && right == 1; break;
                case 0x21: assert left == 1 && right == 2; break;
                default: assert left == 0 && right == 0;
            }
            if (left != 0) {
                assert new PlayerLight().next(left, 0)[8] == left;
                assert new PlayerLight().next(right, 0)[8] == right;
            }
        }
        System.out.println("OK: Eden player assignments accept pairs and both orders, reject incomplete snapshots");
        for (int first = 0; first < 2; first++) {
            Buttons.Half[] h = {new Buttons.Half(), new Buttons.Half()};
            h[0].ready = h[1].ready = true;
            JoinOrder order = new JoinOrder();
            h[first].face = 48;
            int gesture = order.press(h[0], h[1], true);
            assert gesture == 1 << first;
            assert order.choose(gesture, 17) == Grip.BOTH && order.first == first;
            assert order.press(h[0], h[1], true) == 0;
            h[1-first].face = 48;
            gesture = order.press(h[0], h[1], true);
            assert gesture == 1 << (1-first);
            assert order.choose(gesture, 17) == Grip.BOTH && order.first == first;
            h[0].face = h[1].face = 64;
            assert order.press(h[0], h[1], true) == Grip.PAIR;
            assert order.choose(Grip.PAIR, 17) == Grip.PAIR && order.first == -1;
            assert order.active();
            assert order.choose(gesture, 17) == Grip.BOTH && order.first == 1-first;
            assert order.choose(1 << first, 21) == Grip.BOTH && order.first == first;
            h[0].face = h[1].face = 0;
            order.press(h[0], h[1], false);
            assert !order.active();
            h[first].face = 48;
            assert order.press(h[0], h[1], false) == 0;
            assert order.press(h[0], h[1], true) == 0;
        }
        System.out.println("OK: first rail chord, overlapping joins, held buttons and pairing");
        for (int first = 0; first < 2; first++) {
            for (int lost = 0; lost < 2; lost++) {
                JoinOrder order = new JoinOrder();
                Buttons.Half[] h = {new Buttons.Half(), new Buttons.Half()};
                h[0].ready = h[1].ready = true;
                order.choose(1 << first, 17);
                h[lost].ready = false;
                assert order.press(h[0], h[1], true) == 0;
                assert order.active() && order.first == first : "keep the surviving player's slot";
                h[lost].ready = true;
                assert order.press(h[0], h[1], true) == 0 && order.first == first;
                assert order.choose(1 << (1-first), 17) == Grip.BOTH;
                assert order.first == 1-first : "a reopened screen may reuse its view ID";
                h[0].ready = h[1].ready = false;
                assert order.press(h[0], h[1], true) == 0 && !order.active() && order.first == -1;
            }
        }

        Grip grip = new Grip(false);
        grip.edenNative = true;
        Buttons.Half l = new Buttons.Half(), r = new Buttons.Half();
        l.ready = r.ready = true;
        r.aux = 64;
        int layout = grip.update(l,r,Grip.PAIR,10);
        assert grip.update(l,r,layout,4000) == Grip.BOTH && !grip.muted();
        assert grip.source(layout,1) == 2 && grip.source(layout,2) == 1;
        Buttons b = new Buttons();
        l.face = 48;
        r.face = 64;
        b.update(grip.source(layout,2),l,r,grip);
        assert b.current[4] == 1 && b.current[5] == 1 && b.current[6] == 0;
        b.update(grip.source(layout,1),l,r,grip);
        assert b.current[4] == 0 && b.current[5] == 0 && b.current[6] == 1;
        l.face = r.face = 64;
        assert grip.update(l,r,layout,4050) == Grip.BOTH;
        assert grip.player(layout,0) == 2 && grip.player(layout,1) == 1;
        assert grip.source(layout,1) == 2 && grip.source(layout,2) == 1;
        l.face = r.face = 0;
        grip.update(l,r,layout,4100);
        assert grip.player(layout,0) == 2;
        l.face = 48;
        grip.update(l,r,layout,4150);
        assert grip.player(layout,0) == 2 && grip.player(layout,1) == 1;
        JoinOrder game = new JoinOrder();
        game.choose(1, 17);
        assert game.choose(Grip.PAIR, 0) == 0 && game.first == 0;
        assert game.choose(2, 0) == 0 && game.first == 0;
        System.out.println("OK: no change to player assignment or lights from gameplay shoulders or rails");
        assert grip.edenRequest == 0;
        l.face = r.aux = 0;
        grip.update(l,r,layout,4200);
        for (int slots : new int[]{0x11, 0x12, 0x21, 0}) {
            grip.edenPlayers = slots;
            r.aux = 64;
            grip.update(l,r,layout,5000);
            grip.update(l,r,layout,7999);
            assert grip.edenRequest == 0;
            grip.update(l,r,layout,8000);
            assert grip.edenRequest == (slots == 0 ? 0 : slots == 0x11 ? Grip.BOTH : Grip.PAIR);
            grip.update(l,r,layout,12000);
            assert grip.edenRequest == 0;
            r.aux = 0;
            grip.update(l,r,layout,12001);
        }
        grip.edenPlayers = 0x21;
        byte[] report = new byte[10];
        report[7] = 32;
        report[9] = 2;
        for (int t = 13000; t <= 13600; t += 200) {
            l.observeGrip(report,t);
            r.observeGrip(report,t);
            assert grip.update(l,r,layout,t) == Grip.BOTH;
            assert grip.edenRequest == (t == 13400 ? Grip.PAIR : 0);
        }
        System.out.println("OK: C and the charging grip request one Eden change and keep physical ports fixed");
        l.face = 48;
        grip.edenNative = false;
        b.update(2,l,r,grip);
        assert b.current[6] == 0;
        System.out.println("OK: Eden keeps physical halves on fixed ports, distinct rail and shoulder events, normal filtering on exit");
    }
}
