package dev.joycon2.driver;

import android.app.AlertDialog;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

// Pairing is optional and applies to exactly one currently connected controller.
final class ReconnectSetup {
    private static String side(int index) { return index == 0 ? "Left" : "Right"; }

    private static String detail(Session session, int index) {
        switch (session.reconnect[index].result()) {
            case VERIFIED: return "Button reconnect worked";
            case SYNC: return "Connected using SYNC";
            case WAITING: return "Press a button";
            case CONNECTING: return "Waiting for input";
            case FAILED: return "No input received";
            case OTHER_HOST: return "Looking for a different console";
            default: return "No test yet";
        }
    }

    static void show(Setup activity) {
        Session session = Bridge.current.get();
        if (session == null) return;
        String[] items = new String[2];
        for (int i=0; i<2; i++) items[i] = side(i)+"   ·   "+detail(session,i);
        new AlertDialog.Builder(activity).setTitle("Check button reconnect")
            .setItems(items, (dialog, index) -> select(activity, session, index))
            .setNegativeButton("Close",null).show();
    }

    private static void select(Setup activity, Session session, int index) {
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
                button+". If it stays off, hold SYNC to connect again. Your pairing stays the same.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Test",(dialog,which) -> link.testWake(session));
        if (link.syncing) options.setNeutralButton("Change console", (d,w) -> address(activity,session,link));
        options.show();
    }

    private static void address(Setup activity, Session session, JoyRadio link) {
        EditText field = new EditText(activity);
        field.setHint("Bluetooth address");
        field.setSingleLine();
        field.setSaveEnabled(false);
        field.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS |
            InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        String adapter = null;
        try {
            adapter = activity.getSystemService(BluetoothManager.class).getAdapter().getAddress();
        } catch (SecurityException unavailable) {
            // Standard Android installations hide the local Bluetooth address.
        }
        if (Protocol.address(adapter) != null) {
            field.setText(adapter);
            field.setEnabled(false);
        } else {
            field.setText(session.prefs.getString("host"+(1-link.index),""));
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(side(link.index)+" Joy-Con · Save this Thor?")
            .setMessage("This replaces the console the Joy-Con remembers. Check the Bluetooth address in Settings → About handheld console. Even after saving, some firmware still requires SYNC.")
            .setView(field)
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Replace pairing",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = field.getText().toString().trim();
            if (Protocol.address(value) == null) {
                field.setError("Enter six pairs of digits or letters A–F separated by colons.");
                return;
            }
            dialog.dismiss();
            save(activity,session,link,value);
        });
    }

    private static void save(Setup activity, Session session, JoyRadio link, String value) {
        Context app = activity.getApplicationContext();
        Toast.makeText(app,"Keep setup open while the Joy-Con saves.",Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String result;
            try {
                link.remember(session,value);
                result = "Pairing acknowledged. Use Reconnect to test a button.";
            } catch (Exception error) {
                result = "Pairing could not be confirmed. Connect with SYNC and check the address.";
            }
            String message = result;
            activity.runOnUiThread(() -> Toast.makeText(app,message,Toast.LENGTH_LONG).show());
        },"Controller setup").start();
    }
}
