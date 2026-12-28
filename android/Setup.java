// This file contains the controller menus, setup guide and live input test.
package dev.joycon2.driver;

import android.app.Activity;
import android.content.*;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
    static volatile Pointer.Test mouseTest;
    private MouseArea mouseArea;
    private int mouseSide = -1;
    private static final int BG=0xff2d2d2d, WHITE=0xfffafafa, GREY=0xffc7c7c7;
    private static final int AQUA=0xff55f5dd, LINE=0xff707070;
    private static final int MATCH=-1, WRAP=-2;
    private static final String[] NEARBY={"android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_CONNECT"};
    private enum Page { WELCOME, BACKGROUND, GYRO, FILE, SIDEWAYS, MENU, TEST, GYRO_TEST, SETTINGS, HELP, CONNECT, PLAYERS, SHORTCUTS, C_BUTTON, EDEN, STOP, RECONNECT, MOTION, STRENGTH, MOUSE }
    private final GyroView[] meters = new GyroView[2];
    private boolean disconnected;
    private static final int[] STRENGTHS = {25, 50, 75, 100};
    private TextView gyro;
    private final TextView[] reconnectStatus = new TextView[2];
    private Page motionParent = Page.SETTINGS;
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
    private Batteries batteries;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView title, status, caption, hint, backLabel, power, cValue, key, stick, move;
    private View select;
    private String focusHelp;
    private int guideSides;
    private Page guideParent = Page.HELP;
    private Page testParent = Page.MENU;
    private final ArrayList<String> tips = new ArrayList<>();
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
        icon.setImageResource(getResources().getIdentifier("pads","drawable","dev.joycon2.driver"));
        icon.setColorFilter(WHITE);
        top.addView(icon,px(55),px(55));
        title = text("",23,WHITE);
        top.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        batteries = new Batteries();
        top.addView(batteries,px(242),px(34));
        status = text("",15,GREY);
        top.addView(status);
        top.setPadding(0,0,px(15),0);
        root.addView(top,MATCH,px(64));
        divider(root,0xffafafaf);

        LinearLayout body = box(LinearLayout.HORIZONTAL);
        LinearLayout left = box(LinearLayout.VERTICAL);
        left.setPadding(px(10),px(27),px(16),px(12));
        picture = new ControllerView(this);
        left.addView(picture,new LinearLayout.LayoutParams(MATCH,0,1));
        caption = text("",19,WHITE);
        caption.setGravity(Gravity.CENTER);
        caption.setPadding(0,px(14),0,0);
        left.addView(caption,MATCH,WRAP);
        hint = text("",15,GREY);
        hint.setMinLines(3);
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        hint.setPadding(0,px(6),0,0);
        left.addView(hint,MATCH,WRAP);
        body.addView(left,new LinearLayout.LayoutParams(0,MATCH,43));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = box(LinearLayout.VERTICAL);
        list.setPadding(px(12),px(9),px(24),px(9));
        scroll.addView(list,MATCH,WRAP);
        body.addView(scroll,new LinearLayout.LayoutParams(0,MATCH,57));
        root.addView(body,new LinearLayout.LayoutParams(MATCH,0,1));
        divider(root,0xffafafaf);
        LinearLayout bottom = box(LinearLayout.HORIZONTAL);
        bottom.setPadding(px(14),0,px(4),0);
        move = text("",15,GREY);
        bottom.addView(move,new LinearLayout.LayoutParams(0,WRAP,1));
        LinearLayout back = footerButton("B","Back",v -> goBack());
        backLabel = (TextView)back.getChildAt(1);
        select = footerButton("A","Select",v -> activate());
        bottom.addView(back);
        bottom.addView(select);
        root.addView(bottom,MATCH,px(49));
        setContentView(root);
        WindowInsetsController bars = window.getInsetsController();
        bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        bars.hide(WindowInsets.Type.systemBars());
        boolean welcome = prefs.getBoolean("welcome",!prefs.contains("listen"));
        if (welcome) prefs.edit().putBoolean("welcome",true).apply();
        open(welcome ? Page.WELCOME : Page.MENU);
    }

    int px(float dp) { return Math.round(dp*unit); }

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

    private LinearLayout footerButton(String label, String action, View.OnClickListener click) {
        LinearLayout button = box(LinearLayout.HORIZONTAL);
        TextView symbol = text(label,14,BG);
        symbol.setGravity(Gravity.CENTER);
        symbol.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(WHITE);
        symbol.setBackground(circle);
        button.addView(symbol,px(19),px(19));
        TextView name = text(action,16,WHITE);
        name.setPadding(px(6),0,0,0);
        button.addView(name);
        button.setPadding(px(13),0,px(13),0);
        button.setMinimumHeight(px(48));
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
        if ((next == Page.CONNECT || next == Page.BACKGROUND) && page != next) guideParent = page;
        if (next == Page.TEST && page != next) testParent = page;
        if (!options.isEmpty()) cursor[page.ordinal()] = selected;
        exitHold.reset();
        backDown = -1;
        lastHat = 0;
        page = next;
        updateTesting();
        mouseSide = -1;
        options.clear();
        tips.clear();
        focusHelp = null;
        list.removeAllViews();
        scroll.scrollTo(0,0);
        select.setVisibility(View.GONE);
        backLabel.setText("Back");
        move.setText("Joy-Con 2 Driver");
        picture.showSync(0);
        switch (page) {
            case WELCOME:
                title.setText("Set up your Joy-Cons");
                connectValue = row("Connect Joy-Cons","",this::connect);
                if (EdenService.supported()) {
                    row("Keep Joy-Cons connected",null,() -> open(Page.BACKGROUND),
                        "Let the driver run when you close this screen or clear recent apps.");
                }
                if (supportsMotion()) setupRow();
                row("Done","",this::finishWelcome,"You can change these options later in Settings.");
                backLabel.setText("Skip");
                break;
            case BACKGROUND:
                title.setText("Keep Joy-Cons connected");
                step(1,"Open Thor settings","Select Whitelist application.");
                step(2,"Add the driver","Select ⋮, then Add whitelist. Choose Joy-Con 2 Driver and select Save.");
                row("Open Thor settings",null,this::openThorSettings,
                    "The Thor can close background apps. Add this driver to the list so it stays on.");
                break;
            case GYRO:
                motionSetup();
                break;
            case FILE:
                fileGuide();
                break;
            case MENU:
                title.setText("Controllers");
                disconnected = connectedSides(Bridge.current.get()) == 0;
                if (disconnected) {
                    connectValue = row("Connect Joy-Cons","",this::connect);
                    if (supportsMotion()) setupRow();
                } else {
                    row("Test buttons and sticks",null,() -> open(Page.TEST));
                    row("Test gyro",null,() -> open(Page.GYRO_TEST));
                }
                row("Settings",null,() -> open(Page.SETTINGS));
                row("Help",null,() -> open(Page.HELP));
                break;
            case SETTINGS:
                title.setText("Settings");
                power = row("Enable Joy-Cons","",() -> {
                    if (Bridge.running) open(Page.STOP);
                    else start();
                });
                if (supportsMotion()) setupRow();
                else row("Reconnect with a button",null,() -> open(Page.RECONNECT),
                    "Test whether a button can wake each Joy-Con and connect it to this device.");
                cValue = row("C button","",() -> open(Page.C_BUTTON),
                    "Choose whether C changes the number of players or works as a button in games.");
                row("One Joy-Con per player",null,() -> open(Page.SIDEWAYS),
                    "Choose who gets Player 1 and which buttons work when you hold a Joy-Con sideways.");
                row(supportsMotion() ? "Vibration" : "Motion and vibration",null,() -> open(Page.MOTION),
                    "Change how the Joy-Cons vibrate or try a short pulse.");
                row("Mouse",null,() -> open(Page.MOUSE),
                    "Slide a Joy-Con on a table to move the pointer.");
                if (EdenService.supported()) row("Player 1 in Eden",null,() -> open(Page.EDEN),
                    "Use the Thor’s controls in Eden when both Joy-Cons disconnect.");
                break;
            case SIDEWAYS:
                title.setText("One Joy-Con per player");
                boolean rightFirst = Session.sidewaysPlayerOne(prefs) == 1;
                row("Default Player 1", rightFirst ? "Right Joy-Con" : "Left Joy-Con", () -> {
                    prefs.edit().putInt("sidewaysPlayerOne", rightFirst ? 0 : 1).apply();
                    open(Page.SIDEWAYS);
                },"Press A to swap players. Some games let you choose the order when you join.");
                boolean shoulders = prefs.getBoolean("sidewaysShoulders", false);
                row("Allow L, ZL, R and ZR", shoulders ? "On" : "Off", () -> {
                    prefs.edit().putBoolean("sidewaysShoulders", !shoulders).apply();
                    open(Page.SIDEWAYS);
                },"Turn this on if a game needs the extra buttons. SL and SR always work.");
                detail("Hold each Joy-Con sideways","Use SL and SR on top. Leave the other shoulder buttons off to avoid pressing them by mistake.");
                detail("Playing with both as one?","These settings don’t apply. All four shoulder buttons work.");
                break;
            case RECONNECT:
                title.setText("Automatic reconnect");
                boolean enabled = prefs.getBoolean("buttonReconnect", true);
                reconnectSwitch(enabled);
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
                title.setText(supportsMotion() ? "Vibration" : "Motion and vibration");
                if (!supportsMotion()) detail("Motion controls","When you use both Joy-Cons as one, tilt the right one to aim in supported games.");
                boolean vibration = prefs.getBoolean("rumble",true);
                row("Game vibration",vibration ? "On" : "Off",() -> {
                    prefs.edit().putBoolean("rumble",!vibration).apply();
                    Session.feedbackChanged();
                    open(Page.MOTION);
                },"Let games make the Joy-Cons vibrate.");
                boolean enhanced = prefs.getBoolean("enhancedRumble", true);
                row("Vibration style", enhanced ? "Enhanced" : "Original", () -> {
                    prefs.edit().putBoolean("enhancedRumble", !enhanced).apply();
                    Session.feedbackChanged();
                    open(Page.MOTION);
                }, enhanced ? "Enhanced makes light vibrations easier to feel." : "Original uses the strength the game sends.");
                row("Default strength", fallbackStrength() + "%", () -> open(Page.STRENGTH),
                    "Some games only switch vibration on or off. Choose how strong it feels in those games.");
                row("Test vibration","",this::testVibration,"Feel a short pulse on each connected Joy-Con.");
                break;
            case STRENGTH:
                title.setText("Default strength");
                detail("", "Select a strength to save it and feel a short vibration.");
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
                row("Use as a mouse",automatic ? "On" : "Off",() -> {
                    prefs.edit().putBoolean("autoMouse",!automatic).apply();
                    open(Page.MOUSE);
                });
                detail("","Place either Joy-Con on a table with SL and SR facing down. Slide it to move the pointer. Lift it to play again.");
                detail("Click","Press L or R to click. Press ZL or ZR to right-click.");
                detail("Scroll","Move the stick up or down to scroll. Press it to middle-click.");
                break;
            case EDEN:
                title.setText("Player 1 in Eden");
                boolean nativeGrip = prefs.getBoolean("edenNative", false);
                row("Nintendo controller screen", nativeGrip ? "On" : "Off", () -> {
                    prefs.edit().putBoolean("edenNative", !nativeGrip).apply();
                    open(Page.EDEN);
                });
                detail("Choose players in Eden","Eden must tell the driver which player you chose. Some versions can’t do this.");
                detail("Switch back to the Thor","Set Player 1 to Joy-Con 2 P1 in Eden. Then enable Joy-Con 2 Driver · Peanuts and Eden in Accessibility.");
                detail("Before you enable Accessibility","If the driver switches controller modes, other apps could read or send button presses until you restart.");
                accessibilityRow();
                break;
            case HELP:
                title.setText("Help");
                row("Connect your Joy-Cons",null,() -> open(Page.CONNECT));
                if (EdenService.supported()) row("Keep Joy-Cons connected",null,() -> open(Page.BACKGROUND));
                row("One or two players",null,() -> open(Page.PLAYERS));
                row("Button shortcuts",null,() -> open(Page.SHORTCUTS));
                break;
            case CONNECT:
                title.setText("Connect your Joy-Cons");
                step(1,"Turn on Bluetooth","In this app, go to Settings → Enable Joy-Cons. Allow Nearby devices when Android asks.");
                step(2,"Hold SYNC on each Joy-Con","Release it when the lights flash. Keep the sticks centered until both Joy-Cons connect.");
                detail("Next time","If you set up button reconnect, press a button on each Joy-Con. Otherwise, hold SYNC again.");
                break;
            case PLAYERS:
                title.setText("One or two players");
                detail("Play separately","Take both Joy-Cons out of the grip. Hold "+playerShortcut()+" for 3 seconds. Use SL and SR as shoulder buttons.");
                detail("Use both as one controller","Hold "+playerShortcut()+" again for 3 seconds or attach both Joy-Cons to the grip.");
                detail("Next time you play","After both Joy-Cons disconnect, they start together as Player 1. To choose who goes first, go to Settings → One Joy-Con per player.");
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
                detail("","Choose what the C button does.");
                row("Switch between 1 and 2 players",gameC()?"":"✓",() -> chooseC(false));
                row("Use in games",gameC()?"✓":"",() -> chooseC(true));
                detail("","If you use C in games, hold − and + together for 3 seconds to switch between one and two players.");
                break;
            case STOP:
                title.setText("Disconnect your Joy-Cons?");
                detail("","Your Joy-Cons will disconnect now. To reconnect, go to Settings and select Enable Joy-Cons.");
                row("Cancel","",this::goBack);
                row("Disconnect","",() -> {
                    startService(new Intent(this,Bridge.class).setAction("stop"));
                    goBack();
                });
                break;
            case GYRO_TEST:
                title.setText("Test gyro");
                divider(list,LINE);
                for (int side = 0; side < meters.length; side++) {
                    meters[side] = new GyroView(this,side);
                    list.addView(meters[side],MATCH,px(148));
                    divider(list,LINE);
                }
                break;
            case TEST:
                title.setText("Test buttons and sticks");
                backLabel.setText("Hold to go back");
                Bridge.shortcut = null;
                key = detail("Buttons","Press a button");
                stick = detail("Sticks","Move a stick");
                gyro = detail("Gyro","Tilt either Joy-Con.");
                key.setTextColor(AQUA);
                stick.setTextColor(AQUA);
                detail("","You can test HOME and Capture here. Hold B for 3 seconds to go back.");
                mouseArea = new MouseArea();
                mouseArea.setVisibility(View.GONE);
                list.addView(mouseArea,MATCH,px(297));
                progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
                progress.setMax(TesterHold.DURATION);
                progress.setProgressTintList(android.content.res.ColorStateList.valueOf(AQUA));
                progress.setVisibility(View.INVISIBLE);
                list.addView(progress,MATCH,px(8));
                break;
        }
        if (options.isEmpty() && page != Page.TEST) {
            scroll.post(() -> {
                if (page == next && scroll.canScrollVertically(1)) move.setText("↑ ↓   Scroll");
            });
        }
        if (!options.isEmpty()) {
            move.setText("↑ ↓   Move");
            select.setVisibility(View.VISIBLE);
            int initial = cursor[page.ordinal()];
            if (page == Page.C_BUTTON) initial = gameC() ? 1 : 0;
            if (page == Page.STRENGTH) {
                for (int i = 0; i < STRENGTHS.length; i++) if (STRENGTHS[i] == fallbackStrength()) initial = i;
            }
            if (page == Page.STOP) initial = 0;
            initial = Math.min(initial,options.size()-1);
            focus(initial);
        }
        render();
    }

    private String playerShortcut() {
        return gameC() ? "− and + together" : "C";
    }

    private void connect() {
        if (!Bridge.running) start();
        else if ("Bluetooth is off".equals(Bridge.heading))
            openSettings(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
        else if (guideSides == 3) open(Page.TEST);
        else showConnectionGuide();
    }

    void showConnectionGuide() {
        open(Page.CONNECT);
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
        row("Reconnect and motion controls",null,() -> {
            motionParent = page;
            open(Page.GYRO);
        },"Reconnect by pressing a button or tilt a Joy-Con to aim in games that support motion.");
    }

    private void reconnectSwitch(boolean enabled) {
        row("Reconnect with a button",enabled ? "On" : "Off",() -> {
            Session session = Bridge.current.get();
            if (session != null) session.setButtonReconnect(!enabled);
            else prefs.edit().putBoolean("buttonReconnect",!enabled).apply();
            open(page);
        },enabled ? "Press a button on each paired Joy-Con to reconnect. If that fails, hold SYNC." :
            "Hold SYNC to reconnect. Turning this off keeps your saved pairings.");
    }

    private void accessibilityRow() {
        row("Open Accessibility",null,() -> openSettings(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)),
            "Choose Joy-Con 2 Driver · Peanuts and Eden. Turn it on, then return here.");
    }

    private void pairNow() {
        String[] ids = OfflineSetup.controllers(this);
        if (pairingPrompt) return;
        if (ids == null || !OfflineSetup.ready(this)) {
            Toast.makeText(this,"Reconnect both saved Joy-Cons with SYNC and try again.",Toast.LENGTH_LONG).show();
            return;
        }
        pairingPrompt = true;
        ReconnectSetup.offerPair(this,ids[0],ids[1],ids[2],() -> {
            pairingPrompt = false;
            prefs.edit().putBoolean("offerPairAfterSetup",false).apply();
            if (!isFinishing() && !isDestroyed()) open(page);
        });
    }

    private void motionSetup() {
        title.setText("Reconnect and motion controls");
        boolean installed = OfflineSetup.installed();
        boolean motion = CombinedPad.offlineAvailable();
        boolean ready = installed && OfflineSetup.ready(this) && OfflineSetup.controllers(this)!=null;
        if (OfflineSetup.pending(this)) {
            row(prefs.getBoolean("installFile",true) ? "Continue setup" : "Continue removal",null,() -> open(Page.FILE),
                "Your file is in Downloads. Follow the instructions to run it in Thor settings.");
        }
        if (!installed) {
            detail("Optional setup","Press any button to reconnect. Tilt a Joy-Con to aim in supported games. To use these features, run a setup file once and restart your Thor.");
            row("Set up reconnect and motion",null,() -> OfflineSetup.confirm(this,true),
                "Connect both Joy-Cons with SYNC first. You can turn each feature on or off later.");
            if (!motion) row("Set up motion only",null,() -> OfflineSetup.confirm(this,false),
                "Aim by tilting a Joy-Con in supported games. Keep using SYNC to connect.");
            else detail("Motion is ready","You can add button reconnect without losing your current motion setup.");
        } else if (!ready && OfflineSetup.hasPeers()) {
            detail("Button reconnect isn’t ready","Turn off airplane mode and restart the Thor. If you still see this message, hold SYNC to play.");
        } else if (!OfflineSetup.hasPeers()) {
            detail("Motion only","To add button reconnect, remove this setup, restart, then set up both features.");
        }
        if (ready) {
            reconnectSwitch(prefs.getBoolean("buttonReconnect",true));
            row("Pair both Joy-Cons",null,this::pairNow,
                "Connect both with SYNC first. Pairing lets each Joy-Con remember this Thor.");
        }
        if (motion && EdenService.connected()) {
            boolean enabled = prefs.getBoolean("peanutsMotion",false);
            row("Motion controls",enabled ? "On" : "Off",() -> {
                prefs.edit().putBoolean("peanutsMotion",!enabled).apply();
                open(Page.GYRO);
            },"When you play with both Joy-Cons as one, tilt the right one to aim. When you play separately, each player can tilt their own.");
        } else if (motion) {
            detail("Allow motion controls","In Accessibility, turn on Joy-Con 2 Driver · Peanuts and Eden. This lets the driver tell when a game is open.");
            accessibilityRow();
        } else if (installed) detail("Motion isn’t ready","Restart your Thor to finish setup.");
        if (installed || motion) {
            gap();
            row(OfflineSetup.previous() ? "Restore previous setup" : "Remove setup",null,() -> OfflineSetup.confirmRemoval(this),
                "Do this before uninstalling the driver. To pause a feature, turn it off above.");
        }
    }

    void showFileGuide() {
        open(Page.FILE);
    }

    private void fileGuide() {
        title.setText("Finish in Thor settings");
        String file = prefs.getString("setupFile","");
        boolean install = prefs.getBoolean("installFile",true);
        step(1,"Open Thor settings","Choose Run script as Root → Select a script.");
        step(2,"Open Downloads","Choose "+file+" and select Run.");
        String after = install ? "Open Joy-Con 2 Driver again. " : "Check that your previous controls work. ";
        if (install && prefs.getBoolean("offerPairAfterSetup",false))
            after += "Hold SYNC on each Joy-Con, then choose Pair both or Skip.";
        else after += "Delete the file from Downloads.";
        step(3,"Restart the Thor",after);
        row("Open Thor settings",null,this::openThorSettings);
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
        return row(label,value,action,null);
    }

    private void gap() {
        list.addView(new Space(this),MATCH,px(15));
    }

    private TextView row(String label,String value,Runnable action,String tip) {
        tips.add(tip);
        if (list.getChildCount()==0) divider(list,LINE);
        LinearLayout line = box(LinearLayout.HORIZONTAL);
        line.setTag(label);
        line.setPadding(px(15),0,px(15),0);
        TextView name = text(label,18,WHITE);
        line.addView(name,new LinearLayout.LayoutParams(0,WRAP,1));
        TextView state = text(value == null ? "›" : value,value == null ? 24 : 16,value == null ? GREY : AQUA);
        line.addView(state);
        line.setMinimumHeight(px(47));
        name.setPadding(0,px(7),px(6),px(7));
        list.addView(line,MATCH,WRAP);
        divider(list,LINE);
        int index = options.size();
        options.add(line);
        line.setOnClickListener(v -> {
            focus(index);
            action.run();
        });
        return state;
    }

    private void step(int number,String label,String description) {
        LinearLayout line = box(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.TOP);
        line.setPadding(0,px(8),0,px(15));
        TextView index = text(Integer.toString(number),14,BG);
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColor(AQUA);
        index.setBackground(disc);
        index.setGravity(Gravity.CENTER);
        line.addView(index,px(21),px(21));
        LinearLayout words = box(LinearLayout.VERTICAL);
        words.setPadding(px(10),0,0,0);
        words.addView(text(label,17,WHITE));
        TextView message = text(description,15,GREY);
        message.setPadding(0,px(5),0,0);
        words.addView(message);
        line.addView(words,new LinearLayout.LayoutParams(0,WRAP,1));
        list.addView(line,MATCH,WRAP);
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
        focusHelp = tips.get(selected);
        outline.setColor(0xff364747);
        outline.setCornerRadius(px(3));
        outline.setStroke(px(2.5f),AQUA);
        view.setBackground(outline);
        if (visible) render();
        view.post(() -> {
            if (view.getParent() != list) return;
            if (selected == 0) scroll.scrollTo(0,0);
            else view.requestRectangleOnScreen(new android.graphics.Rect(0,0,view.getWidth(),view.getHeight()+px(6)),true);
        });
    }

    private void activate() {
        if (!options.isEmpty()) options.get(selected).performClick();
    }

    private void goBack() {
        switch (page) {
            case WELCOME:
                finishWelcome();
                break;
            case FILE:
                open(Page.GYRO);
                break;
            case TEST:
                open(testParent);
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
            case SIDEWAYS:
            case C_BUTTON:
            case MOTION:
            case MOUSE:
            case RECONNECT:
            case EDEN:
            case STOP:
                open(Page.SETTINGS);
                break;
            case BACKGROUND:
            case CONNECT:
                open(guideParent);
                break;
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

    private int connectedSides(Session session) {
        int sides = 0;
        if (session != null) {
            if (session.connected.get(0) != null) sides |= 1;
            if (session.connected.get(1) != null) sides |= 2;
        }
        return sides;
    }

    private void render() {
        Session session = Bridge.current.get();
        int sides = connectedSides(session);
        if (page == Page.MENU && disconnected != (sides == 0)) {
            // Keep Settings or Help selected when the list of tests changes.
            if (selected < options.size() - 2) selected = 0;
            else if (!supportsMotion()) selected += disconnected ? 1 : -1;
            open(Page.MENU);
            return;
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
        boolean rightFirst = session == null || session.firstSide == 1;
        int attached = session == null ? 0 : session.gripSides & sides;
        boolean showGrip = page == Page.MENU || page == Page.TEST || page == Page.GYRO_TEST;
        picture.showGrip(showGrip && attached == 3);
        if (page == Page.SIDEWAYS) picture.update(3,Grip.BOTH,Session.sidewaysPlayerOne(prefs) == 1);
        else picture.update(sides,layout,rightFirst);
        String heading = Bridge.heading;
        String help = Bridge.hint;
        String state = sides == 3 ? "Both connected" : sides == 1 ? "Left connected" :
            sides == 2 ? "Right connected" : Bridge.running ? "No Joy-Cons connected" : "Joy-Cons disabled";
        boolean showBatteries = page == Page.MENU && sides != 0;
        batteries.setVisibility(showBatteries ? View.VISIBLE : View.GONE);
        if (showBatteries) batteries.update(session);
        status.setText(showBatteries || sides == 0 || Bridge.battery.isEmpty() ? state : Bridge.battery);
        status.setTextColor(sides == 0 ? GREY : AQUA);
        boolean welcome = page == Page.WELCOME && selected == 0;
        boolean showGuide = welcome && Bridge.running && session != null && sides != 3;
        boolean waiting = page == Page.MENU && disconnected && selected == 0;
        picture.showSync(page == Page.CONNECT || (waiting && help.contains("SYNC")) ? 3 : showGuide ? 3 ^ sides : 0);
        guideSides = sides;
        if (page == Page.MENU && disconnected)
            connectValue.setText(!Bridge.running ? "Enable" : "Bluetooth is off".equals(heading) ? "Bluetooth" : "Help");
        if (waiting && !Bridge.running) {
            heading = "Joy-Cons disabled";
            help = "Select Connect Joy-Cons. Allow Nearby devices if Android asks.";
        } else if (welcome && !Bridge.running && heading.equals("Joy-Cons disabled")) {
            heading = "Before you start";
            help = "Turn on Bluetooth. Select Connect Joy-Cons, then allow Nearby devices.";
        } else if (showGuide) {
            heading = sides == 0 ? "Hold SYNC on each Joy-Con" : "Hold SYNC on the "+(sides == 1 ? "right" : "left")+" Joy-Con";
            help = "Release when the lights flash. Keep the sticks centered until both Joy-Cons connect.";
        } else if (welcome && sides == 3) {
            heading = "Ready to play";
            help = "Choose Done to start playing. You can set up the other features later.";
        } else if (page == Page.CONNECT) {
            heading = "Find SYNC";
            help = "Look between SL and SR on the inside edge of each Joy-Con.";
        } else if (page == Page.GYRO_TEST) {
            heading = sides == 0 ? "No Joy-Cons connected" : "Tilt one Joy-Con at a time";
            help = sides == 0 ? Bridge.hint : "Watch its bars move as you turn it. Hold it still and the bars should return to the center.";
        } else if (page == Page.SIDEWAYS) {
            heading = "Player order preview";
            help = focusHelp;
        } else if (page == Page.TEST && mouseSide >= 0) {
            heading = (mouseSide == 0 ? "Left" : "Right") + " Joy-Con";
            String shoulder = mouseSide == 0 ? "L" : "R";
            help = shoulder + " clicks. Z" + shoulder + " right-clicks. Use the stick to scroll or middle-click. Lift the Joy-Con to go back.";
        } else if (page == Page.TEST && attached == 3) {
            heading = "Charging grip attached";
            help = "Press GL or GR on the back of the grip. To test the mouse, remove one Joy-Con.";
        } else if (page == Page.TEST) {
            heading = sides == 0 ? "No Joy-Cons connected" : "Test your controls";
            help = sides == 0 ? Bridge.hint : mouseTest == null ? "To test the mouse, turn it on in Settings → Mouse." :
                "To test the mouse, slide one Joy-Con on a table with SL and SR facing down.";
        } else if (page == Page.SETTINGS && selected == 0) {
            heading = "Enable Joy-Cons";
            help = Bridge.running ? "Turn this off to disconnect your Joy-Cons and stop looking for them."
                : "Turn this on to use your Joy-Cons. You can close the app and keep playing.";
        } else if (page == Page.FILE) {
            heading = "File saved to Downloads";
            help = "Run only the file you just saved. Delete it when you finish.";
        } else if (focusHelp != null) {
            heading = (String)options.get(selected).getTag();
            help = focusHelp;
        } else if (!welcome && page != Page.MENU && page != Page.RECONNECT) {
            heading = sides == 0 ? "" : layout == Grip.PAIR ? "Player 1" : layout == Grip.BOTH ? "Two players" : state;
            help = "";
        } else if (page == Page.MENU && attached == 3 && help.isEmpty()) {
            help = "Charging grip attached";
        } else if (page == Page.MENU && sides == 3 && help.isEmpty() && (layout == Grip.PAIR || layout == Grip.BOTH)) {
            help = "Hold "+playerShortcut()+" for 3 seconds to "+(layout == Grip.PAIR ? "play separately." : "use both as one controller.");
        }
        caption.setText(heading);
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
            connectValue.setText(sides == 3 ? "Test" : "Bluetooth is off".equals(Bridge.heading) ? "Bluetooth" : Bridge.running ? "Help" : "Start");
        if (page == Page.TEST) {
            long now = JoyRadio.now();
            String left = (sides & 1) == 0 ? "—" : session.gyro[0].speed(now);
            String right = (sides & 2) == 0 ? "—" : session.gyro[1].speed(now);
            gyro.setText("Left  "+left+"     Right  "+right);
        }
        if (page == Page.TEST && Bridge.shortcut != null) {
            key.setText(Bridge.shortcut);
            Bridge.shortcut = null;
        }
        if (page == Page.TEST && !Bridge.heading.equals(lastHeading)) {
            key.setText("Press a button");
            stick.setText("Move a stick");
        }
        lastHeading = Bridge.heading;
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
            if (page == Page.GYRO_TEST) {
                long now = JoyRadio.now();
                for (int side=0; side<meters.length; side++)
                    meters[side].update(session != null && session.connected.get(side) != null,
                            session == null ? null : session.gyro[side],now);
            }
            if (page == Page.TEST) {
                long now = JoyRadio.now();
                updateMouseTest(now);
                exitHold.update(RIGHT_B,(r & 4) != 0,now);
                int elapsed = exitHold.elapsed(now);
                progress.setProgress(elapsed);
                progress.setVisibility(elapsed > 0 ? View.VISIBLE : View.INVISIBLE);
                if (elapsed == TesterHold.DURATION) goBack();
            }
            picture.postOnAnimation(this);
        }
    };

    private void updateTesting() {
        testing = visible && (page == Page.TEST || page == Page.GYRO_TEST);
        boolean mouse = visible && page == Page.TEST && prefs.getBoolean("autoMouse",true);
        mouseTest = mouse ? new Pointer.Test() : null;
    }

    private final class Batteries extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path bolt = new Path();
        private int left, right;
        private boolean leftCharging, rightCharging;

        Batteries() {
            super(Setup.this);
            bolt.moveTo(0,-9);
            bolt.lineTo(-5,1);
            bolt.lineTo(-1,1);
            bolt.lineTo(-3,10);
            bolt.lineTo(6,-2);
            bolt.lineTo(1,-2);
            bolt.lineTo(5,-9);
            bolt.close();
        }

        private int bars(JoyRadio radio) {
            return radio == null ? 0 : radio.idle.batteryBars;
        }

        private String label(int level, boolean charging) {
            if (level == 0) return "unavailable";
            return (level < 0 ? "low" : level + " of 4 bars") + (charging ? ", charging" : "");
        }

        void update(Session session) {
            JoyRadio leftRadio = session.connected.get(0);
            JoyRadio rightRadio = session.connected.get(1);
            int l = bars(leftRadio);
            int r = bars(rightRadio);
            boolean chargeLeft = leftRadio != null && leftRadio.idle.charging;
            boolean chargeRight = rightRadio != null && rightRadio.idle.charging;
            if (l == left && r == right && chargeLeft == leftCharging && chargeRight == rightCharging) return;
            left = l;
            right = r;
            leftCharging = chargeLeft;
            rightCharging = chargeRight;
            setContentDescription("Left battery " + label(l,chargeLeft) + ", right battery " + label(r,chargeRight));
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.scale(getWidth()/242f,getHeight()/34f);
            drawBattery(canvas,"Left",41,left,leftCharging);
            drawBattery(canvas,"Right",155,right,rightCharging);
            paint.setColor(LINE);
            canvas.drawRect(221,7,222,27,paint);
        }

        private void drawBattery(Canvas canvas,String name,int start,int level,boolean charging) {
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setTextSize(15);
            paint.setColor(level == 0 ? GREY : WHITE);
            canvas.drawText(name,start-9,22,paint);
            if (level == 0) {
                canvas.drawText("—",start+23,22,paint);
                return;
            }
            int color = charging ? AQUA : level < 0 ? 0xffff745e : WHITE;
            paint.setColor(color);
            if (charging) {
                canvas.save();
                canvas.translate(start+46,17);
                canvas.drawPath(bolt,paint);
                canvas.restore();
            }
            canvas.drawRoundRect(start,9,start+34,25,3,3,paint);
            canvas.drawRoundRect(start+35,14,start+38,20,1,1,paint);
            paint.setColor(BG);
            canvas.drawRoundRect(start+1.5f,10.5f,start+32.5f,23.5f,2,2,paint);
            for (int i=0; i<4; i++) {
                paint.setColor(i < Math.abs(level) ? color : 0xff505050);
                canvas.drawRect(start+4+7*i,13,start+9+7*i,21,paint);
            }
        }
    }

    private final class MouseArea extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path cursor = new Path();
        private int x, y, buttons, wheel;

        MouseArea() {
            super(Setup.this);
            cursor.moveTo(0,0);
            cursor.lineTo(0,21);
            cursor.lineTo(6,16);
            cursor.lineTo(11,26);
            cursor.lineTo(15,24);
            cursor.lineTo(10,14);
            cursor.lineTo(18,14);
            cursor.close();
        }

        void update(Pointer.Test test,long now) {
            int lit = test.buttons;
            for (int i=0; i<3; i++) if (now < test.clickUntil[i]) lit |= 1<<i;
            int scrolling = now < test.scrollUntil ? test.scroll : 0;
            if (x == test.x && y == test.y && buttons == lit && wheel == scrolling) return;
            x = test.x;
            y = test.y;
            buttons = lit;
            wheel = scrolling;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.scale(getWidth()/408f,getHeight()/297f);
            paint.setColor(0xff222222);
            canvas.drawRoundRect(0,3,408,220,5,5,paint);
            paint.setColor(0xff555555);
            for (int i=24;i<408;i+=24)
                for (int j=16;j<220;j+=24) canvas.drawCircle(i,j,1.1f,paint);
            canvas.save();
            canvas.translate(204+x,98+y);
            paint.setColor(0xff171717);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            canvas.drawPath(cursor,paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(buttons == 0 ? WHITE : AQUA);
            canvas.drawPath(cursor,paint);
            canvas.restore();
            paint.setTextSize(15);
            paint.setTextAlign(Paint.Align.CENTER);
            indicator(canvas,0,"Click",(buttons & 1) != 0);
            indicator(canvas,1,"Middle click",(buttons & 4) != 0);
            indicator(canvas,2,"Right click",(buttons & 2) != 0);
            indicator(canvas,3,wheel == 0 ? "Scroll" : wheel > 0 ? "Scroll ↑" : "Scroll ↓",wheel != 0);
        }

        private void indicator(Canvas canvas,int column,String label,boolean active) {
            int start = column*104;
            paint.setColor(active ? AQUA : 0xff444444);
            canvas.drawRoundRect(start,237,start+96,278,5,5,paint);
            paint.setColor(active ? BG : WHITE);
            canvas.drawText(label,start+48,263,paint);
        }
    }

    private void updateMouseTest(long now) {
        Pointer.Test test = mouseTest;
        int side = -1;
        if (test != null) {
            synchronized (test) {
                side = test.side(now);
                if (side >= 0) mouseArea.update(test,now);
            }
        }
        if (side == mouseSide) return;
        mouseSide = side;
        boolean active = side >= 0;
        title.setText(active ? "Test mouse" : "Test buttons and sticks");
        int rows = list.indexOfChild(mouseArea);
        for (int i=0; i<rows; i++) list.getChildAt(i).setVisibility(active ? View.GONE : View.VISIBLE);
        mouseArea.setVisibility(active ? View.VISIBLE : View.GONE);
        scroll.scrollTo(0,0);
        render();
    }

    @Override protected void onResume(){
        super.onResume();
        if (inSettings) {
            inSettings = false;
            open(page == Page.FILE && !OfflineSetup.pending(this) ? Page.GYRO : page);
        }
        visible = true;
        updateTesting();
        refresh.run();
        preview.run();
    }
    @Override protected void onPause(){
        visible = false;
        updateTesting();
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
        else {
            Bridge.status("Allow Nearby devices","Open Android Settings → Apps → Joy-Con 2 Driver → Permissions.");
            Toast.makeText(this,"Allow Nearby devices in Android Settings → Apps → Joy-Con 2 Driver → Permissions.",Toast.LENGTH_LONG).show();
        }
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
                String button = buttonLabel(code);
                String source = name.startsWith(Pad.PREFIX+"P1") ? "P1   " :
                    name.startsWith(Pad.PREFIX+"P2") ? "P2   " : "";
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

    private static String buttonLabel(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_BUTTON_1: return "GL";
            case KeyEvent.KEYCODE_BUTTON_2: return "GR";
            case KeyEvent.KEYCODE_BUTTON_THUMBL: return "Left stick";
            case KeyEvent.KEYCODE_BUTTON_THUMBR: return "Right stick";
            case KeyEvent.KEYCODE_BUTTON_START: return "+";
            case KeyEvent.KEYCODE_BUTTON_SELECT: return "−";
            default: return KeyEvent.keyCodeToString(code).replace("KEYCODE_","").replace("BUTTON_","").replace('_',' ');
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
            float rightY = event.getAxisValue(MotionEvent.AXIS_RZ);
            float vertical = Math.abs(y) >= Math.abs(rightY) ? y : rightY;
            int next = hatY != 0 ? hatY : vertical < -.6f ? -1 : vertical > .6f ? 1 : 0;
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
            Session session = Bridge.current.get();
            if (session == null) return true;
            boolean left = session.active == 1 || (session.active == Grip.BOTH && source.equals("P1") == (session.firstSide == 0));
            picture.moveStick(left ? 0 : 1,left ? -y : y,left ? x : -x);
            stick.setText(axes(source,x,y));
        }
        return true;
    }

    private static String axes(String label,float x,float y) {
        return String.format(Locale.US,"%s     X  %+.2f     Y  %+.2f",label,x,y);
    }
}
