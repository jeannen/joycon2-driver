// Setup and input testing. The driver runs in Bridge when this screen closes.
package dev.joycon2.driver;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;

import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class Setup extends Activity {
    static volatile boolean visible;
    static final int MINT=0xff68e9be, WHITE=0xfff1f6ff, GREY=0xffb3bfd0;
    TextView title,guide,keys,stick;
    Button action, reconnect;

    int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    TextView label(LinearLayout box,String value,int size,int color,int gap){
        TextView v=new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setPadding(0,dp(gap),0,0);
        box.addView(v);
        return v;
    }
    LinearLayout column(LinearLayout row,int weight){
        LinearLayout group=new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setGravity(Gravity.CENTER_VERTICAL);
        group.setPadding(dp(28),dp(8),dp(24),dp(8));
        row.addView(group,new LinearLayout.LayoutParams(0,-1,weight));
        return group;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff101724);
        getWindow().setNavigationBarColor(0xff101724);
        LinearLayout root=new LinearLayout(this);
        root.setBackgroundColor(0xff101724);
        LinearLayout left=column(root,6),right=column(root,5);
        right.setBackgroundColor(0xff192333);
        label(left,"JOY-CON 2    /    SETUP",13,MINT,0).setLetterSpacing(.09f);
        title=label(left,"Controller mode",29,WHITE,14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        guide=label(left,"Keep Bluetooth on. Tap Start to find your Joy-Cons.",16,GREY,12);
        guide.setMinLines(3);
        action=new Button(this);
        action.setAllCaps(false);
        action.setText("Start");
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(MINT);
        action.setBackground(bg);
        action.setTextColor(0xff102720);
        action.setOnClickListener(v->{if(Bridge.running) startService(new android.content.Intent(this,Bridge.class).setAction("stop")); else start();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(125),dp(48));
        lp.topMargin=dp(16);
        LinearLayout actions=new LinearLayout(this);
        actions.addView(action,lp);
        reconnect = new Button(this);
        reconnect.setText("Reconnect");
        reconnect.setAllCaps(false);
        reconnect.setOnClickListener(v -> ReconnectSetup.show(this));
        LinearLayout.LayoutParams extra = new LinearLayout.LayoutParams(dp(144), dp(48));
        extra.setMargins(dp(12),dp(16),0,0);
        actions.addView(reconnect, extra);
        left.addView(actions);
        label(right,"BUTTON TEST",13,GREY,0).setLetterSpacing(.09f);
        keys=label(right,"Press a button",20,WHITE,10);
        stick=label(right,"Stick at rest",16,MINT,8);
        android.content.SharedPreferences prefs = getSharedPreferences("pad", 0);
        Switch gameC = new Switch(this);
        gameC.setText("Give C to games");
        gameC.setTextColor(WHITE);
        gameC.setChecked(prefs.getBoolean("gameC", false));
        gameC.setOnCheckedChangeListener((button, enabled) ->
            prefs.edit().putBoolean("gameC", enabled).apply());
        gameC.setMinHeight(dp(48));
        right.addView(gameC, new LinearLayout.LayoutParams(-1, -2));
        label(right,"GL and GR are buttons 1 and 2. HOME opens the home screen. Tap Capture to go back.",14,GREY,4);
        label(right,"For a screenshot in paired mode, hold Capture and tap +.",14,MINT,8);
        setContentView(root);
    }
    final Runnable refresh=new Runnable(){
        public void run(){
            if(!title.getText().toString().equals(Bridge.heading)){
                if(Bridge.running || Bridge.heading.equals("Stopped")){
                    keys.setText("No buttons yet");
                    stick.setText("Stick at rest");
                }
                title.setText(Bridge.heading);
            }
            guide.setText(Bridge.battery.isEmpty()?Bridge.hint:Bridge.battery+". "+Bridge.hint);
            if (Bridge.shortcut != null) {
                keys.setText(Bridge.shortcut);
                Bridge.shortcut = null;
            }
            action.setText(Bridge.running?"Stop":"Start");
            reconnect.setEnabled(Bridge.running && !Bridge.stopping && Bridge.current.get() != null);
            title.postDelayed(this,300);
        }
    };
    @Override protected void onResume(){
        super.onResume();
        visible = true;
        refresh.run();
    }
    @Override protected void onPause(){
        visible = false;
        title.removeCallbacks(refresh);
        super.onPause();
    }
    static final String[] NEARBY={"android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_CONNECT"};
    static boolean allowed(android.content.Context context) {
        for (String permission : NEARBY) if (context.checkSelfPermission(permission) != 0) return false;
        return true;
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==21 && allowed(this)) start();
        else Bridge.status("Permission needed","Allow Nearby devices to connect your Joy-Cons.");
    }
    void start(){
        if(!allowed(this)){
            requestPermissions(NEARBY,21);
            return;
        }
        android.bluetooth.BluetoothAdapter adapter=getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
        if(adapter == null || !adapter.isEnabled()){
            Bridge.status("Bluetooth is off","Turn on Bluetooth before you start.");
            return;
        }
        keys.setText("No buttons yet");
        stick.setText("Stick at rest");
        startForegroundService(new android.content.Intent(this,Bridge.class).setAction("start"));
    }
    @Override public boolean dispatchKeyEvent(KeyEvent ev){
        InputDevice d=ev.getDevice();
        if(d==null || !d.getName().startsWith(Pad.PREFIX)) return super.dispatchKeyEvent(ev);
        boolean extras = Pad.EXTRAS.equals(d.getName());
        if (extras && ev.getKeyCode() != KeyEvent.KEYCODE_BUTTON_1 && ev.getKeyCode() != KeyEvent.KEYCODE_BUTTON_2)
            return super.dispatchKeyEvent(ev);
        if(ev.getRepeatCount()==0) {
            String key=KeyEvent.keyCodeToString(ev.getKeyCode()).replace("KEYCODE_BUTTON_","");
            String line=d.getName().substring(Pad.PREFIX.length())+"  "+key+(ev.getAction()==0?" pressed":" released");
            if (extras) line=(ev.getKeyCode()==KeyEvent.KEYCODE_BUTTON_1?"GL   ·   Button 1":"GR   ·   Button 2")+
                (ev.getAction()==0?" pressed":" released");
            Bridge.shortcut = null;
            keys.setText(line);
        }
        return true;
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent ev){
        InputDevice d=ev.getDevice();
        if(d==null || !d.getName().startsWith(Pad.PREFIX))return super.dispatchGenericMotionEvent(ev);
        float x=ev.getAxisValue(MotionEvent.AXIS_X),y=ev.getAxisValue(MotionEvent.AXIS_Y);
        String line=String.format(Locale.US,"%s    X %+.2f    Y %+.2f",d.getName().substring(Pad.PREFIX.length()),x,y);
        stick.setText(line);
        return true;
    }
}
