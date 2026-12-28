package dev.joycon2.driver;

import android.app.Activity;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.Locale;

public final class Setup extends Activity {
    static volatile boolean visible;
    static volatile boolean testing;
    private static final int BG=0xff2d2d2d, WHITE=0xfffafafa, GREY=0xffc7c7c7;
    private static final int AQUA=0xff55f5dd, LINE=0xff707070;
    private static final int MATCH=-1, WRAP=-2;
    private static final String[] NEARBY={"android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_CONNECT"};
    private enum Page { WELCOME, GYRO, MENU, TEST, SETTINGS, HELP, CONNECT, PLAYERS, SHORTCUTS, C_BUTTON, EDEN, STOP, RECONNECT, MOTION, STRENGTH, MOUSE }
    private static final int[] STRENGTHS = {25, 50, 75, 100};
    private TextView gyro;
    private final TextView[] reconnectStatus = new TextView[2];
    private Page motionParent = Page.MOTION;
    private boolean inSettings, pairingPrompt;
    private long nextSetupCheck;
    private TextView connectValue;
    private Page page = Page.MENU;
    private final ArrayList<View> options = new ArrayList<>();
    private int selected;
    private final int[] cursor = new int[Page.values().length];
    private final TesterHold exitHold = new TesterHold();
    private ProgressBar progress;
    private long backDown = -1;
    private SharedPreferences prefs;
    private boolean requestingPermission;
    private float unit;
    private ControllerView picture;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView title, status, caption, hint, select, back, power, cValue, key, stick;
    private String lastHeading;
    private boolean gameC() { return prefs.getBoolean("gameC", false); }

    // =============================================================================
    //                              SCREEN LAYOUT
    // =============================================================================

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("pad",0);
        Window window = getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);
        android.graphics.Rect bounds = getWindowManager().getCurrentWindowMetrics().getBounds();
        unit = Math.min(bounds.width()/840f, bounds.height()/470f);
        LinearLayout root = box(LinearLayout.VERTICAL);
        // Keep Android's touch-mode focus on the container. The outline follows the D-pad.
        root.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        root.setDefaultFocusHighlightEnabled(false);
        root.setFocusableInTouchMode(true);
        root.requestFocus();
        root.setBackgroundColor(BG);
        root.setPadding(px(30),0,px(30),0);
        LinearLayout top = box(LinearLayout.HORIZONTAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(getResources().getIdentifier("pads","drawable",getPackageName()));
        icon.setColorFilter(WHITE);
        top.addView(icon,px(55),px(55));
        title = text("",23,WHITE);
        top.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        status = text("",15,AQUA);
        top.addView(status);
        top.setPadding(0,0,px(15),0);
        root.addView(top,MATCH,px(64));
        divider(root,0xffafafaf);

        LinearLayout body = box(LinearLayout.HORIZONTAL);
        LinearLayout left = box(LinearLayout.VERTICAL);
        left.setPadding(px(16),px(22),px(16),px(16));
        picture = new ControllerView(this);
        left.addView(picture,new LinearLayout.LayoutParams(MATCH,0,1));
        caption = text("",19,WHITE);
        caption.setGravity(Gravity.CENTER);
        caption.setPadding(0,px(9),0,0);
        left.addView(caption,MATCH,WRAP);
        hint = text("",14,GREY);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0,px(6),0,0);
        left.addView(hint,MATCH,WRAP);
        body.addView(left,new LinearLayout.LayoutParams(0,MATCH,43));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        list = box(LinearLayout.VERTICAL);
        list.setPadding(px(12),px(10),px(24),px(10));
        scroll.addView(list,MATCH,WRAP);
        body.addView(scroll,new LinearLayout.LayoutParams(0,MATCH,57));
        root.addView(body,new LinearLayout.LayoutParams(MATCH,0,1));
        divider(root,0xffafafaf);
        LinearLayout bottom = box(LinearLayout.HORIZONTAL);
        bottom.setPadding(px(14),0,px(4),0);
        TextView name = text("Joy-Con 2 Driver",14,GREY);
        bottom.addView(name,new LinearLayout.LayoutParams(0,WRAP,1));
        back = footerButton("Ⓑ  Back",v -> goBack());
        select = footerButton("Ⓐ  Select",v -> activate());
        bottom.addView(back);
        bottom.addView(select);
        root.addView(bottom,MATCH,px(49));
        setContentView(root);
        if (!Bridge.running) cursor[Page.MENU.ordinal()] = 1;
        boolean welcome = prefs.getBoolean("welcome",!prefs.contains("listen"));
        if (welcome) prefs.edit().putBoolean("welcome",true).apply();
        open(welcome ? Page.WELCOME : Page.MENU);
    }

    private int px(float dp) { return Math.round(dp*unit); }

    private LinearLayout box(int orientation) {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(orientation);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private TextView text(String label, int size, int color) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        return view;
    }

    private TextView footerButton(String label, View.OnClickListener click) {
        TextView button = text(label,16,WHITE);
        button.setGravity(Gravity.CENTER);
        button.setPadding(px(13),0,px(13),0);
        button.setMinHeight(px(48));
        button.setOnClickListener(click);
        return button;
    }

    private void divider(LinearLayout parent, int color) {
        View line = new View(this);
        line.setBackgroundColor(color);
        parent.addView(line,MATCH,Math.max(1,px(.55f)));
    }

    // =============================================================================
    //                                SETTINGS
    // =============================================================================

    private void open(Page next) {
        if (!options.isEmpty()) cursor[page.ordinal()] = selected;
        exitHold.reset();
        backDown = -1;
        lastHat = 0;
        page = next;
        testing = visible && page == Page.TEST;
        options.clear();
        list.removeAllViews();
        scroll.scrollTo(0,0);
        select.setVisibility(View.GONE);
        back.setText("Ⓑ  Back");
        switch (page) {
            case WELCOME:
                title.setText("Set up your Joy-Cons");
                connectValue = row("Connect Joy-Cons","",() -> {
                    if (!Bridge.running) start();
                    else Toast.makeText(this,"Hold SYNC on each Joy-Con.",Toast.LENGTH_SHORT).show();
                });
                if (EdenService.supported()) {
                    row("Keep the driver running",null,this::openThorSettings);
                    detail("","In Whitelist application, choose ⋮ → Add whitelist. Select Joy-Con 2 Driver and save.");
                }
                if (supportsMotion()) setupRow();
                row("Done",null,this::finishWelcome);
                break;
            case GYRO:
                motionSetup();
                break;
            case MENU:
                title.setText("Controllers");
                row("Test buttons and sticks",null,() -> open(Page.TEST));
                row("Settings",null,() -> open(Page.SETTINGS));
                row("Help",null,() -> open(Page.HELP));
                break;
            case SETTINGS:
                title.setText("Settings");
                power = row("Driver","",() -> {
                    if (Bridge.running) open(Page.STOP);
                    else start();
                });
                if (supportsMotion()) setupRow();
                else row("Automatic reconnect",null,() -> open(Page.RECONNECT));
                cValue = row("C button","",() -> open(Page.C_BUTTON));
                boolean rightFirst = Session.sidewaysPlayerOne(prefs) == 1;
                row("Player 1 when sideways", rightFirst ? "Right" : "Left", () -> {
                    prefs.edit().putInt("sidewaysPlayerOne", rightFirst ? 0 : 1).apply();
                    open(Page.SETTINGS);
                });
                boolean shoulders = prefs.getBoolean("sidewaysShoulders", false);
                row("L, ZL, R and ZR when sideways", shoulders ? "On" : "Off", () -> {
                    prefs.edit().putBoolean("sidewaysShoulders", !shoulders).apply();
                    open(Page.SETTINGS);
                });
                row("Motion and vibration",null,() -> open(Page.MOTION));
                row("Mouse",null,() -> open(Page.MOUSE));
                if (EdenService.supported()) row("Player 1 in Eden",null,() -> open(Page.EDEN));
                break;
            case RECONNECT:
                title.setText("Automatic reconnect");
                boolean enabled = prefs.getBoolean("buttonReconnect", true);
                row("Automatic reconnect", enabled ? "On" : "Off", () -> {
                    Session session = Bridge.current.get();
                    if (session != null) session.setButtonReconnect(!enabled);
                    else prefs.edit().putBoolean("buttonReconnect", !enabled).apply();
                    open(Page.RECONNECT);
                });
                if (enabled) {
                    reconnectStatus[0] = row("Left Joy-Con", "", () -> ReconnectSetup.select(this, 0));
                    reconnectStatus[1] = row("Right Joy-Con", "", () -> ReconnectSetup.select(this, 1));
                    detail("","Connect with SYNC, then select a Joy-Con to test a button. The test disconnects only that Joy-Con.");
                    detail("","If a button does not work, hold SYNC to connect again.");
                } else {
                    detail("","Hold SYNC on each Joy-Con to reconnect. Your saved pairings stay the same.");
                }
                break;
            case MOTION:
                title.setText("Motion and vibration");
                if (supportsMotion()) setupRow();
                else detail("Motion","Compatible games can use the right Joy-Con when you play with both as one controller.");
                boolean vibration = prefs.getBoolean("rumble",true);
                row("Game vibration",vibration ? "On" : "Off",() -> {
                    prefs.edit().putBoolean("rumble",!vibration).apply();
                    Session.feedbackChanged();
                    open(Page.MOTION);
                });
                boolean enhanced = prefs.getBoolean("enhancedRumble", true);
                row("Vibration style", enhanced ? "Enhanced" : "Original", () -> {
                    prefs.edit().putBoolean("enhancedRumble", !enhanced).apply();
                    Session.feedbackChanged();
                    open(Page.MOTION);
                });
                row("Default strength", fallbackStrength() + "%", () -> open(Page.STRENGTH));
                row("Test vibration","",this::testVibration);
                break;
            case STRENGTH:
                title.setText("Default strength");
                detail("", "Only for games that send on or off. Select a level to try it.");
                for (int level : STRENGTHS) {
                    row(level + "%", fallbackStrength() == level ? "✓" : "", () -> {
                        prefs.edit().putInt("fallbackStrength", level).apply();
                        open(Page.STRENGTH);
                        testVibration();
                    });
                }
                break;
            case MOUSE:
                title.setText("Mouse");
                boolean automatic = prefs.getBoolean("autoMouse",true);
                row("Automatic mouse",automatic ? "On" : "Off",() -> {
                    prefs.edit().putBoolean("autoMouse",!automatic).apply();
                    open(Page.MOUSE);
                });
                detail("","Slide either Joy-Con on a table with SL and SR facing down. Lift it to use the game controls again.");
                detail("Click","L or R for left click. ZL or ZR for right click.");
                detail("Scroll","Move the stick up or down. Press it for middle click.");
                break;
            case EDEN:
                title.setText("Player 1 in Eden");
                boolean nativeGrip = prefs.getBoolean("edenNative", false);
                row("Nintendo controller screen", nativeGrip ? "On" : "Off", () -> {
                    prefs.edit().putBoolean("edenNative", !nativeGrip).apply();
                    open(Page.EDEN);
                });
                detail("Test mode", "Requires an Eden build that reports player assignments and a matching controller profile. Other builds keep the normal controls.");
                detail("","Use the Thor when both Joy-Cons disconnect. In Eden, set Player 1 to Joy-Con 2 P1 first.");
                detail("After a restart","The driver may briefly switch controller modes. Other apps could then read or simulate gamepad presses until you restart.");
                detail("","In Accessibility, turn Joy-Con 2 Driver · Peanuts and Eden on or off.");
                row("Open Accessibility", null, () -> startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
                break;
            case HELP:
                title.setText("Help");
                row("Connect your Joy-Cons",null,() -> open(Page.CONNECT));
                row("One or two players",null,() -> open(Page.PLAYERS));
                row("Button shortcuts",null,() -> open(Page.SHORTCUTS));
                break;
            case CONNECT:
                title.setText("Connect your Joy-Cons");
                detail("First time","Turn on Bluetooth. In Settings, turn on the driver and allow Nearby devices.");
                detail("Connect","Hold the round SYNC button between SL and SR on each Joy-Con. Release when the lights flash.");
                detail("Next time","After setting up automatic reconnect, press a button on each Joy-Con. Otherwise hold SYNC. You can leave this screen closed.");
                break;
            case PLAYERS:
                title.setText("One or two players");
                detail("Switch between one and two players","Hold "+(gameC()?"− and + together":"C")+" for 3 seconds. Release when the player lights change.");
                detail("Player lights","Both lights show 1 when you play as a pair. In two-player mode, one shows 1 and the other shows 2. Swap them in Settings under Player 1 when sideways.");
                detail("Charging grip","Attach both Joy-Cons to play as one controller.");
                detail("Sideways controls","Use SL and SR. To use L, ZL, R and ZR too, turn them on in Settings.");
                break;
            case SHORTCUTS:
                title.setText("Button shortcuts");
                detail("HOME","Go to the home screen.");
                detail("Capture","Go back.");
                detail("Screenshot","In one-player mode, hold Capture and tap +.");
                detail("Charging grip","Games see GL as Button 1 and GR as Button 2.");
                break;
            case C_BUTTON:
                title.setText("C button");
                detail("","What should C do?");
                row("Switch between one and two players",gameC()?"":"✓",() -> chooseC(false));
                row("Use in games",gameC()?"✓":"",() -> chooseC(true));
                detail("","If you use C in games, hold − and + together for 3 seconds to switch between one and two players.");
                break;
            case STOP:
                title.setText("Turn off the driver?");
                detail("","The driver will disconnect your Joy-Cons and stay off until you turn it on here.");
                row("Cancel","",this::goBack);
                row("Turn off","",() -> {
                    startService(new Intent(this,Bridge.class).setAction("stop"));
                    goBack();
                });
                break;
            case TEST:
                title.setText("Test buttons and sticks");
                back.setText("Back");
                Bridge.shortcut = null;
                key = detail("Buttons","Press a button");
                stick = detail("Sticks","Move a stick");
                gyro = detail("Gyro","Move either Joy-Con.");
                key.setTextColor(AQUA);
                stick.setTextColor(AQUA);
                detail("","Joy-Con shortcuts are off here. Hold B for 3 seconds to go back.");
                progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
                progress.setMax(TesterHold.DURATION);
                progress.setProgressTintList(android.content.res.ColorStateList.valueOf(AQUA));
                progress.setVisibility(View.INVISIBLE);
                list.addView(progress,MATCH,px(8));
                break;
        }
        if (!options.isEmpty()) {
            select.setVisibility(View.VISIBLE);
            int initial = cursor[page.ordinal()];
            if (page == Page.C_BUTTON) initial = gameC() ? 1 : 0;
            if (page == Page.STRENGTH) {
                for (int i = 0; i < STRENGTHS.length; i++) if (STRENGTHS[i] == fallbackStrength()) initial = i;
            }
            if (page == Page.STOP) initial = 0;
            focus(initial);
        }
        render();
    }

    private int fallbackStrength() {
        return prefs.getInt("fallbackStrength", Rumble.DEFAULT_FALLBACK_PERCENT);
    }

    private void testVibration() {
        Session session = Bridge.current.get();
        if (session == null || (session.connected.get(0) == null && session.connected.get(1) == null))
            Toast.makeText(this,"Connect a Joy-Con first.",Toast.LENGTH_SHORT).show();
        else {
            session.testUntil = JoyRadio.now()+250;
            Session.feedbackChanged();
        }
    }

    private void finishWelcome() {
        prefs.edit().putBoolean("welcome",false).apply();
        open(Page.MENU);
    }

    private boolean supportsMotion() {
        return EdenService.supported() && "dev.joycon2.driver".equals(getPackageName());
    }

    private void setupRow() {
        row("Thor setup",OfflineSetup.installed() ? null : "Set up",() -> {
            motionParent = page;
            open(Page.GYRO);
        });
    }

    private void pairNow() {
        String[] ids = OfflineSetup.controllers(this);
        if (ids == null || !OfflineSetup.ready(this) || pairingPrompt) return;
        pairingPrompt = true;
        ReconnectSetup.offerPair(this,ids[0],ids[1],ids[2],() -> {
            pairingPrompt = false;
            prefs.edit().putBoolean("offerPairAfterSetup",false).apply();
            if (!isFinishing() && !isDestroyed()) open(page);
        });
    }

    private void motionSetup() {
        title.setText("Thor setup");
        boolean installed = OfflineSetup.installed();
        boolean motion = CombinedPad.offlineAvailable();
        boolean ready = installed && OfflineSetup.ready(this) && OfflineSetup.controllers(this)!=null;
        if (!installed) {
            row("Set up reconnect and motion",null,() -> OfflineSetup.confirm(this,true));
            detail("One-time setup","Connect both Joy-Cons with SYNC. Save the setup file, run it in Thor settings, then restart.");
            if (!motion) row("Set up motion only",null,() -> OfflineSetup.confirm(this,false));
            else detail("Motion is already set up","You can keep using it or add automatic reconnect.");
        } else if (!ready && OfflineSetup.hasPeers()) {
            detail("Reconnect is not ready","Restart with airplane mode off. If this message stays, restore or remove the setup below and use SYNC.");
        }
        if (installed && !OfflineSetup.hasPeers())
            detail("Motion only","To add automatic reconnect, remove this setup, restart, then set up both features.");
        if (ready) {
            boolean reconnect = prefs.getBoolean("buttonReconnect",true);
            row("Automatic reconnect",reconnect ? "On" : "Off",() -> {
                Session session = Bridge.current.get();
                if (session != null) session.setButtonReconnect(!reconnect);
                else prefs.edit().putBoolean("buttonReconnect",!reconnect).apply();
                open(Page.GYRO);
            });
            detail("",reconnect ? "Press a button on each Joy-Con. If needed, connect both with SYNC and pair them here." :
                "Hold SYNC to connect. Turning this off keeps your pairings.");
            row("Pair both Joy-Cons",null,this::pairNow);
        }
        if (!EdenService.connected()) {
            detail("Motion controls","Allow the driver to detect games in Accessibility. Automatic reconnect works without this permission.");
            row("Open Accessibility",null,() -> openSettings(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        } else if (motion) {
            boolean enabled = prefs.getBoolean("peanutsMotion",false);
            row("Motion controls",enabled ? "On" : "Off",() -> {
                prefs.edit().putBoolean("peanutsMotion",!enabled).apply();
                open(Page.GYRO);
            });
            detail("","Use the right Joy-Con to aim as a pair. Each Joy-Con has its own motion controls when playing sideways.");
        } else if (installed) detail("Motion is not ready","Restart the Thor after setup.");
        if (installed || motion || prefs.getBoolean("motionSetupSaved",false))
            row(OfflineSetup.previous() ? "Restore previous setup" : "Remove setup",null,() -> OfflineSetup.confirmRemoval(this));
        row("Back",null,this::goBack);
    }

    void openThorSettings() {
        Intent intent = new Intent();
        intent.setClassName("com.odin.settings","com.ro.settings.activity.MainSettingsActivity");
        openSettings(intent);
    }

    private void openSettings(Intent intent) {
        inSettings = true;
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            inSettings = false;
            Toast.makeText(this,"Open Settings on the Thor to continue.",Toast.LENGTH_LONG).show();
        }
    }

    private void chooseC(boolean value) {
        prefs.edit().putBoolean("gameC",value).apply();
        goBack();
    }

    private TextView row(String label,String value,Runnable action) {
        if (list.getChildCount()==0) divider(list,LINE);
        LinearLayout line = box(LinearLayout.HORIZONTAL);
        line.setPadding(px(15),0,px(15),0);
        TextView name = text(label,18,WHITE);
        line.addView(name,new LinearLayout.LayoutParams(0,WRAP,1));
        TextView state = text(value == null ? "›" : value,value == null ? 24 : 16,value == null ? GREY : AQUA);
        line.addView(state);
        list.addView(line,MATCH,px(53));
        divider(list,LINE);
        int index = options.size();
        options.add(line);
        line.setOnClickListener(v -> {
            focus(index);
            action.run();
        });
        return state;
    }

    private TextView detail(String label,String description) {
        if (!label.isEmpty()) {
            TextView heading = text(label,17,WHITE);
            heading.setPadding(0,px(10),0,px(4));
            list.addView(heading);
        }
        TextView message = text(description,15,GREY);
        message.setPadding(0,px(label.isEmpty() ? 13 : 2),0,px(12));
        list.addView(message);
        return message;
    }

    private void focus(int index) {
        if (options.isEmpty()) return;
        if (selected < options.size()) options.get(selected).setBackground(null);
        selected = Math.floorMod(index,options.size());
        View view = options.get(selected);
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(0xff353f3e);
        outline.setCornerRadius(px(3));
        outline.setStroke(px(2.5f),AQUA);
        view.setBackground(outline);
        view.post(() -> view.requestRectangleOnScreen(new android.graphics.Rect(0,0,view.getWidth(),view.getHeight())));
    }

    private void activate() {
        if (!options.isEmpty()) options.get(selected).performClick();
    }

    private void goBack() {
        switch (page) {
            case WELCOME:
                finishWelcome();
                break;
            case GYRO:
                open(motionParent);
                break;
            case MENU:
                if (isTaskRoot()) finishAndRemoveTask();
                else finish();
                break;
            case STRENGTH:
                open(Page.MOTION);
                break;
            case C_BUTTON:
            case MOTION:
            case MOUSE:
            case RECONNECT:
            case EDEN:
            case STOP:
                open(Page.SETTINGS);
                break;
            case CONNECT:
            case PLAYERS:
            case SHORTCUTS:
                open(Page.HELP);
                break;
            default:
                open(Page.MENU);
        }
    }

    // Thor firmware 377 sends hardware Back through the legacy callback.
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { goBack(); }

    // =============================================================================
    //                              DRIVER STATUS
    // =============================================================================

    private void render() {
        Session session = Bridge.current.get();
        int sides = 0;
        if (session != null) {
            if (session.connected.get(0) != null) sides |= 1;
            if (session.connected.get(1) != null) sides |= 2;
        }
        if (sides == 3 && visible && !pairingPrompt && hasWindowFocus() &&
                prefs.getBoolean("offerPairAfterSetup",false) && android.os.SystemClock.elapsedRealtime() >= nextSetupCheck) {
            nextSetupCheck = android.os.SystemClock.elapsedRealtime()+5000;
            if (OfflineSetup.ready(this)) offerPair(session);
        }
        renderStatus(session,sides);
    }

    private void offerPair(Session session) {
        if (session.reconnect[0].verified() && session.reconnect[1].verified())
            prefs.edit().putBoolean("offerPairAfterSetup",false).apply();
        else pairNow();
    }

    private void renderStatus(Session session,int sides) {
        int layout = session == null ? 0 : session.active;
        boolean rightFirst = Session.sidewaysPlayerOne(prefs) == 1;
        picture.update(sides,layout,rightFirst);
        String heading = Bridge.heading;
        String help = Bridge.hint;
        status.setText(sides == 3 ? "2 connected" : sides != 0 ? "1 connected" :
            Bridge.running && session != null ? "Looking for controllers" : "");
        if (page == Page.WELCOME && !Bridge.running && heading.equals("Driver off")) {
            heading = "Connect your Joy-Cons";
            help = "Turn on Bluetooth. Select Connect Joy-Cons and allow Nearby devices.";
        }
        if (page == Page.GYRO) {
            heading = "Thor setup";
            help = "You can use SYNC, buttons and sticks without the extra setup.";
        }
        caption.setText(heading);
        if (!Bridge.battery.isEmpty()) help = Bridge.battery + (help.isEmpty() ? "" : ". " + help);
        hint.setText(help);
        hint.setVisibility(help.isEmpty() ? View.GONE : View.VISIBLE);
        if (page == Page.RECONNECT && prefs.getBoolean("buttonReconnect", true)) {
            for (int i=0; i<2; i++) {
                reconnectStatus[i].setText(ReconnectSetup.detail(session,i));
            }
        }
        if (page == Page.SETTINGS) {
            power.setText(Bridge.running ? "On" : "Off");
            cValue.setText(gameC() ? "In games" : "One or two players");
        }
        if (page == Page.WELCOME)
            connectValue.setText(sides == 3 ? "Connected" : Bridge.running ? "Listening" : "Start");
        if (page == Page.TEST) {
            String left = (sides & 1) == 0 ? "—" : session.leftSpeed+"°/s";
            String right = (sides & 2) == 0 ? "—" : session.rightSpeed+"°/s";
            gyro.setText("Left  "+left+"     Right  "+right);
        }
        if (page == Page.TEST && Bridge.shortcut != null) {
            key.setText(Bridge.shortcut);
            Bridge.shortcut = null;
        }
        if (page == Page.TEST && !heading.equals(lastHeading)) {
            key.setText("Press a button");
            stick.setText("Move a stick");
        }
        lastHeading = heading;
    }

    private final Runnable refresh = new Runnable(){
        public void run() {
            render();
            title.postDelayed(this,250);
        }
    };
    // The printed B button changes its Android key code when the right controller turns sideways.
    private static final int RIGHT_B = -2;
    private final Runnable preview = new Runnable() {
        @Override public void run() {
            Session session = Bridge.current.get();
            JoyRadio left = session == null ? null : session.connected.get(0);
            JoyRadio right = session == null ? null : session.connected.get(1);
            int l = left == null ? 0 : left.pressed;
            int r = right == null ? 0 : right.pressed;
            picture.showButtons(l,r);
            if (page == Page.TEST) {
                long now = JoyRadio.now();
                exitHold.update(RIGHT_B,(r & 4) != 0,now);
                int elapsed = exitHold.elapsed(now);
                progress.setProgress(elapsed);
                progress.setVisibility(elapsed > 0 ? View.VISIBLE : View.INVISIBLE);
                if (elapsed == TesterHold.DURATION) goBack();
            }
            picture.postOnAnimation(this);
        }
    };

    @Override protected void onResume(){
        super.onResume();
        if (inSettings) {
            inSettings = false;
            open(page);
        }
        visible = true;
        testing = page == Page.TEST;
        refresh.run();
        preview.run();
    }
    @Override protected void onPause(){
        testing = false;
        visible = false;
        title.removeCallbacks(refresh);
        picture.removeCallbacks(preview);
        exitHold.reset();
        backDown = -1;
        super.onPause();
    }
    @Override protected void onStop(){
        super.onStop();
        // Remove the setup task, including a card left by a previous version.
        if (!requestingPermission && !inSettings && !isChangingConfigurations() && !isFinishing()) {
            if (isTaskRoot()) finishAndRemoveTask();
            else finish();
        }
    }
    static boolean allowed(android.content.Context context) {
        for (String permission : NEARBY) if (context.checkSelfPermission(permission) != 0) return false;
        return true;
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        requestingPermission = false;
        if(code==21 && allowed(this)) start();
        else Bridge.status("Permission needed","Allow Nearby devices to connect your Joy-Cons.");
    }
    void start(){
        if(!allowed(this)){
            requestingPermission = true;
            requestPermissions(NEARBY,21);
            return;
        }
        android.bluetooth.BluetoothAdapter adapter=getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
        if(adapter == null){
            Bridge.status("Bluetooth unavailable","This device has no Bluetooth adapter.");
            return;
        }
        startForegroundService(new android.content.Intent(this,Bridge.class).setAction("start"));
    }

    // =============================================================================
    //                             CONTROLLER INPUT
    // =============================================================================

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        InputDevice device = event.getDevice();
        String name = device == null ? "" : device.getName();
        int code = event.getKeyCode();
        boolean joy = name.startsWith(Pad.PREFIX);
        boolean extras = Pad.EXTRAS.equals(name);
        if (extras && code != KeyEvent.KEYCODE_BUTTON_1 && code != KeyEvent.KEYCODE_BUTTON_2)
            return super.dispatchKeyEvent(event);
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (page == Page.TEST && code == KeyEvent.KEYCODE_BUTTON_B && !joy) {
            if (event.getRepeatCount() == 0)
                exitHold.update(event.getDeviceId(),down,JoyRadio.now());
            return true;
        }
        if (page == Page.TEST && joy) {
            if (event.getRepeatCount() == 0) {
                String button = KeyEvent.keyCodeToString(code).replace("KEYCODE_","").replace("BUTTON_","");
                if (extras) button = code == KeyEvent.KEYCODE_BUTTON_1 ? "GL  (Button 1)" : "GR  (Button 2)";
                String source = extras ? "" : name.substring(Pad.PREFIX.length())+"   ";
                Bridge.shortcut = null;
                key.setText(source + button + (event.getAction()==KeyEvent.ACTION_DOWN ? " pressed" : " released"));
            }
            return true;
        }
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (down) {
                    int step = code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
                    if (options.isEmpty()) scroll.smoothScrollBy(0,step * px(60));
                    else focus(selected+step);
                }
                return true;
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
                if (!down && !event.isCanceled()) activate();
                return true;
            case KeyEvent.KEYCODE_BUTTON_B:
                // A release after a three-second hold must not also close the menu.
                if (down && event.getRepeatCount() == 0) backDown = event.getDownTime();
                if (!down && !event.isCanceled() && event.getDownTime() == backDown) goBack();
                return true;
            case KeyEvent.KEYCODE_ESCAPE:
                if (!down && !event.isCanceled()) goBack();
                return true;
            default: return super.dispatchKeyEvent(event);
        }
    }

    private int direction, lastHat;
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK)) return super.dispatchGenericMotionEvent(event);
        InputDevice device = event.getDevice();
        String name = device == null ? "" : device.getName();
        float x=event.getAxisValue(MotionEvent.AXIS_X), y=event.getAxisValue(MotionEvent.AXIS_Y);
        int hatX = (int)event.getAxisValue(MotionEvent.AXIS_HAT_X);
        int hatY = (int)event.getAxisValue(MotionEvent.AXIS_HAT_Y);
        if (page != Page.TEST || !name.startsWith(Pad.PREFIX)) {
            int next = hatY != 0 ? hatY : y < -.6f ? -1 : y > .6f ? 1 : 0;
            if (next != 0 && next != direction) {
                if (options.isEmpty()) scroll.smoothScrollBy(0,next * px(60));
                else focus(selected+next);
            }
            direction = next;
            return true;
        }
        String source = name.substring(Pad.PREFIX.length());
        if (source.startsWith("P1 ")) source = "P1";
        if (source.startsWith("P2 ")) source = "P2";
        if (source.equals("Pair") || name.startsWith(CombinedPad.NAME)) {
            int hat = hatX + 3*hatY;
            if (hat != lastHat) {
                String arrow = hatY < 0 ? "↑" : hatY > 0 ? "↓" : hatX < 0 ? "←" : "→";
                key.setText(hat == 0 ? "D-pad released" : "D-pad  " + arrow);
                lastHat = hat;
            }
            float rx = event.getAxisValue(MotionEvent.AXIS_Z), ry = event.getAxisValue(MotionEvent.AXIS_RZ);
            picture.moveStick(0,x,y);
            picture.moveStick(1,rx,ry);
            stick.setText(axes("Left",x,y)+"\n"+axes("Right",rx,ry));
        } else {
            int side = prefs.getInt("layout",4);
            boolean left = side == 1 || (side == Grip.BOTH && source.equals("P1") == (Session.sidewaysPlayerOne(prefs) == 0));
            picture.moveStick(left ? 0 : 1,left ? -y : y,left ? x : -x);
            stick.setText(axes(source,x,y));
        }
        return true;
    }

    private static String axes(String label,float x,float y) {
        return String.format(Locale.US,"%s     X  %+.2f     Y  %+.2f",label,x,y);
    }
}
