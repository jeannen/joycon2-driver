// This file contains the pairing prompt for both Joy-Cons and the individual button tests.
package dev.joycon2.driver;

import android.app.AlertDialog;
import android.widget.Toast;

final class ReconnectSetup {
    private final Setup activity;
    private final Session session;
    private final String host;
    private final Reconnect.PairRequest request;
    private final JoyRadio[] links;
    private final Runnable done;
    private AlertDialog dialog;

    // =============================================================================
    //                              PAIRING BOTH SIDES
    // =============================================================================

    static void offerPair(Setup activity, String host, String left, String right, Runnable done) {
        Session session = Bridge.current.get();
        if (session == null || !Setup.visible || !Setup.allowed(activity)) {
            Toast.makeText(activity,"Turn on Bluetooth and the driver first.",Toast.LENGTH_SHORT).show();
            done.run();
            return;
        }
        ReconnectSetup setup = new ReconnectSetup(activity,session,host,left,right,done);
        setup.show();
    }

    private ReconnectSetup(Setup activity, Session session, String host, String left, String right, Runnable done) {
        this.activity = activity;
        this.session = session;
        this.host = host;
        this.done = done;
        request = new Reconnect.PairRequest(host,left,right);
        links = new JoyRadio[]{session.connected.get(0),session.connected.get(1)};
    }

    private void show() {
        String left = connectedAddress(0);
        String right = connectedAddress(1);
        if (!request.matches(left,right)) {
            Toast.makeText(activity,"Hold SYNC on each saved Joy-Con, then try again.",Toast.LENGTH_LONG).show();
            done.run();
            return;
        }
        dialog = new AlertDialog.Builder(activity)
            .setTitle("Pair both Joy-Cons with this Thor?")
            .setMessage("Press a button on each Joy-Con to reconnect it. Pairing here can replace your saved Switch pairing.\n\nIf you skip, hold SYNC to connect. You can pair later in Settings.")
            .setNegativeButton("Skip",(d,w) -> skip())
            .setPositiveButton("Pair both",null)
            .setOnCancelListener(d -> skip())
            .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> save());
    }

    private String connectedAddress(int index) {
        JoyRadio link = links[index];
        if (activity.isFinishing() || activity.isDestroyed() || !Setup.visible ||
            !Bridge.running || Bridge.stopping || Bridge.current.get() != session ||
            link == null || link.closed || link.pairing || link != session.connected.get(index) ||
            (!link.syncing && !session.reconnect[index].verified())) return null;
        return link.device.getAddress();
    }

    private void skip() {
        request.skip();
        session.setButtonReconnect(false);
        done.run();
    }

    private void save() {
        request.confirm();
        dialog.setCancelable(false);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        dialog.setMessage("Keep both Joy-Cons nearby and leave this screen open.");
        new Thread(() -> {
            boolean complete = savePair();
            if (complete) session.setButtonReconnect(true);
            activity.runOnUiThread(() -> finish(complete));
        },"Joy-Con pairing").start();
    }

    private boolean savePair() {
        try {
            return request.apply(this::connectedAddress, index -> {
                // An ordinary button has already proven this link. Leave its pairing alone.
                if (links[index].syncing) links[index].remember(session,host);
            });
        } catch (Exception error) {
            return false; // Only the user can retry an unconfirmed pairing.
        }
    }

    private void finish(boolean complete) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        if (complete) {
            dialog.dismiss();
            Toast.makeText(activity,"Both Joy-Cons are paired. Automatic reconnect is on.",Toast.LENGTH_LONG).show();
            done.run();
            return;
        }
        String left = connectedAddress(0);
        String right = connectedAddress(1);
        boolean canRetry = request.matches(left,right);
        String result = request.leftSaved()
            ? "The left Joy-Con is paired. The right Joy-Con did not confirm."
            : "The left Joy-Con did not confirm. The right Joy-Con was unchanged.";
        String next = canRetry ? "Keep both Joy-Cons close and try again."
            : "Hold SYNC on each Joy-Con, then start pairing again in Settings.";
        dialog.setMessage(result+" "+next);
        dialog.setCancelable(true);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(request.leftSaved() ? "Retry right" : "Try again");
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(canRetry);
    }

    // =============================================================================
    //                            INDIVIDUAL BUTTON TESTS
    // =============================================================================

    private static String side(int index) { return index == 0 ? "Left" : "Right"; }

    static String detail(Session session, int index) {
        if (session == null) return "Driver offline";
        switch (session.reconnect[index].result()) {
            case VERIFIED: return "Button worked";
            case SYNC: return session.connected.get(index) == null ? "Hold SYNC" : "Test a button";
            case WAITING: return "Press a button";
            case CONNECTING: return "Waiting for input";
            case FAILED: return "No input received";
            case OTHER_HOST: return "Different console";
            default: return "No test yet";
        }
    }

    static void select(Setup activity, int index) {
        Session session = Bridge.current.get();
        if (session == null || !session.buttonReconnect()) {
            Toast.makeText(activity,"Turn on Bluetooth and the driver first.",Toast.LENGTH_SHORT).show();
            return;
        }
        JoyRadio link = session.connected.get(index);
        if (session != Bridge.current.get() || link == null || link.closed || link.pairing) {
            Toast.makeText(activity,"Connect the "+side(index).toLowerCase(java.util.Locale.ROOT)+
                " Joy-Con with SYNC first.",Toast.LENGTH_LONG).show();
            return;
        }
        String button = index == 0 ? "the up arrow" : "A";
        AlertDialog.Builder options = new AlertDialog.Builder(activity)
            .setTitle(side(index)+" Joy-Con")
            .setMessage("Test disconnects this Joy-Con. Wait for its lights to go out, then tap "+
                button+". If you get no input, hold SYNC to connect again. Your pairing stays the same.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Test",(dialog,which) -> link.testWake(session));
        options.show();
    }
}
