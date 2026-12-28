// This file contains the confirmation window for controller and setup actions.
package dev.joycon2.driver;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class MenuPrompt extends Dialog {
    private final Setup owner;
    private final TextView message, cancel, confirm;
    private boolean positive, busy, closeOnConfirm;
    private int pressed = -1;

    MenuPrompt(Setup owner, String title, String body, String back, String accept, Runnable action) {
        super(owner,android.R.style.Theme_Material_Dialog_NoActionBar);
        this.owner = owner;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = new LinearLayout(owner);
        panel.setOrientation(LinearLayout.VERTICAL);
        // Let the first D-pad press move the selection, even after a tap.
        panel.setDescendantFocusability(LinearLayout.FOCUS_BLOCK_DESCENDANTS);
        panel.setDefaultFocusHighlightEnabled(false);
        panel.setFocusableInTouchMode(true);
        panel.requestFocus();
        panel.setBackgroundColor(0xff383838);
        TextView heading = label(title,21);
        heading.setPadding(px(18),px(22),px(18),px(9));
        panel.addView(heading,-1,-2);
        ScrollView scroll = new ScrollView(owner);
        message = label(body,16);
        message.setLineSpacing(px(2),1);
        message.setPadding(px(25),px(5),px(25),px(22));
        scroll.addView(message,-1,-2);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        LinearLayout buttons = new LinearLayout(owner);
        buttons.setBackgroundColor(0xff767676);
        cancel = label(back,17);
        confirm = label(accept,17);
        buttons.setPadding(0,1,0,0);
        buttons.addView(cancel,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0,-1,1);
        right.leftMargin = 1;
        buttons.addView(confirm,right);
        panel.addView(buttons,-1,px(52));
        cancel.setOnClickListener(v -> cancel());
        confirm.setOnClickListener(v -> {
            if (closeOnConfirm) dismiss();
            action.run();
        });
        setContentView(panel);
        Window window = getWindow();
        window.getInsetsController().hide(android.view.WindowInsets.Type.systemBars());
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.64f);
        window.setLayout(px(540),-2);
        select(false);
    }

    private int px(int value) { return owner.px(value); }

    private TextView label(String text,int size) {
        TextView view = new TextView(owner);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        view.setGravity(Gravity.CENTER);
        view.setTextColor(Color.WHITE);
        return view;
    }

    private void highlight(TextView view,boolean selected) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(selected ? 0xff364747 : 0xff383838);
        if (selected) fill.setStroke(px(3),0xff55f5dd);
        view.setTextColor(view.isEnabled() ? 0xff55f5dd : 0xffaaaaaa);
        view.setBackground(fill);
    }

    private void select(boolean yes) {
        positive = yes && confirm.isEnabled();
        highlight(cancel,!busy && !positive);
        highlight(confirm,!busy && positive);
    }

    void dismissAfterConfirm() { closeOnConfirm = true; }

    void working(String text) {
        busy = true;
        setCancelable(false);
        cancel.setEnabled(false);
        confirm.setEnabled(false);
        message.setText(text);
        select(false);
    }

    void retry(String text,String action,boolean allowed) {
        busy = false;
        setCancelable(true);
        cancel.setEnabled(true);
        confirm.setEnabled(allowed);
        confirm.setText(action);
        message.setText(text);
        select(false);
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        float horizontal = event.getAxisValue(MotionEvent.AXIS_HAT_X);
        if (horizontal == 0) horizontal = event.getAxisValue(MotionEvent.AXIS_X);
        if (Math.abs(horizontal) < .6f) return super.dispatchGenericMotionEvent(event);
        if (!busy) select(horizontal > 0);
        return true;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (busy) return true;
        int code = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (down) select(code == KeyEvent.KEYCODE_DPAD_RIGHT);
                return true;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_ESCAPE:
                if (down) pressed = code;
                else if (pressed == code && !event.isCanceled()) {
                    pressed = -1;
                    if (code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_ESCAPE || !positive)
                        cancel();
                    else confirm.performClick();
                }
                return true;
            default: return super.dispatchKeyEvent(event);
        }
    }
}
