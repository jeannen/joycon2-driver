package dev.joycon2.driver;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class ControllerView extends View {
    static final int BLUE = 0xff59ceff, ORANGE = 0xffff754e;
    private static final int INK = 0xff141416, LABEL = 0xfff4f4f4;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shell = new Path();
    private final Path home = new Path();
    private final Path handle = new Path();
    private final LinearGradient gripFinish = new LinearGradient(0,-89,0,89,
        0xff424247,0xff27272b,Shader.TileMode.CLAMP);
    private final LinearGradient finish = new LinearGradient(0,0,64,180,
        0xff56565a, 0xff39393d, Shader.TileMode.CLAMP);
    private static final int PRESSED = 0xff55f5dd;
    private int leftButtons, rightButtons, sync;
    private int connected = -1, layout;
    private boolean rightFirst;
    private boolean grip;
    private final float[] axes = new float[4];

    ControllerView(Context context) {
        super(context);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        shell.moveTo(63, 3);
        shell.lineTo(40, 3);
        shell.cubicTo(17, 3, 2, 20, 2, 43);
        shell.lineTo(2, 142);
        shell.cubicTo(2, 164, 18, 181, 40, 181);
        shell.lineTo(63, 181);
        shell.close();
        home.moveTo(-5, 0);
        home.lineTo(0, -4.5f);
        home.lineTo(5, 0);
        home.lineTo(3.5f, 0);
        home.lineTo(3.5f, 4);
        home.lineTo(-3.5f, 4);
        home.lineTo(-3.5f, 0);
        home.close();
        // The smoked handles flare out behind the lower half of each Joy-Con.
        handle.moveTo(-83,-33);
        handle.cubicTo(-95,-34,-100,-12,-105,11);
        handle.cubicTo(-110,35,-116,67,-106,79);
        handle.cubicTo(-99,88,-84,87,-75,75);
    }

    // =============================================================================
    //                              PLAYER ORDER
    // =============================================================================

    void update(int sides, int mode, boolean firstRight) {
        if (connected == sides && layout == mode && firstRight == rightFirst) return;
        connected = sides;
        layout = mode;
        rightFirst = firstRight;
        java.util.Arrays.fill(axes, 0);
        invalidate();
    }

    void showGrip(boolean attached) {
        if (grip == attached) return;
        grip = attached;
        invalidate();
    }

    void showSync(int sides) {
        if (sync == sides) return;
        sync = sides;
        invalidate();
    }

    void showButtons(int left, int right) {
        if (left == leftButtons && right == rightButtons) return;
        leftButtons = left;
        rightButtons = right;
        invalidate();
    }

    void moveStick(int side, float x, float y) {
        axes[side * 2] = x;
        axes[side * 2 + 1] = y;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float scale = Math.min(getWidth()/292f, getHeight()/195f);
        canvas.translate(getWidth()/2f, getHeight()/2f);
        canvas.scale(scale, scale);
        if (sync != 0) {
            canvas.translate(-114,-92);
            half(canvas,false);
            canvas.translate(160,0);
            half(canvas,true);
            paint.setColor(PRESSED);
            paint.setTextSize(12);
            canvas.drawText("SYNC",-46,78,paint);
            if ((sync & 1) != 0) marker(canvas,-95,-67);
            if ((sync & 2) != 0) marker(canvas,3,-25);
        } else if (grip) {
            chargingGrip(canvas);
        } else if (layout == Grip.BOTH) {
            sideways(canvas, rightFirst, -47, 1);
            sideways(canvas, !rightFirst, 47, 2);
        } else if (layout == 1 || layout == 2) {
            sideways(canvas, layout == 2, 0, 1);
        } else {
            canvas.translate(-87, -92);
            half(canvas, false);
            canvas.translate(106, 0);
            half(canvas, true);
        }
    }

    private void chargingGrip(Canvas c) {
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i=0;i<2;i++) {
            c.save();
            if (i==1) c.scale(-1,1);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff515156);
            c.drawPath(handle,paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(13);
            paint.setColor(INK);
            c.drawPath(handle,paint);
            paint.setStrokeWidth(11);
            paint.setColor(0xff97979d);
            c.drawPath(handle,paint);
            paint.setStrokeWidth(9);
            paint.setColor(0xff505056);
            c.drawPath(handle,paint);
            paint.setStrokeWidth(5);
            paint.setColor(0xff39393e);
            c.drawPath(handle,paint);
            c.restore();
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INK);
        c.drawRoundRect(-38,-90,38,90,2,2,paint);
        paint.setShader(gripFinish);
        c.drawRoundRect(-35,-89,35,88,1,1,paint);
        paint.setShader(null);
        paint.setColor(0xff78787d);
        c.drawRect(-34,-89,34,-87,paint);
        gripLights(c,false,-33);
        gripLights(c,true,30);
        c.scale(.89f,1);
        c.translate(-104,-92);
        half(c,false);
        c.translate(140,0);
        half(c,true);
    }

    private int light(boolean right) {
        if (layout == 0 || (connected & (right ? 2 : 1)) == 0) return -1;
        return layout == Grip.BOTH && right != rightFirst ? 1 : 0;
    }

    private void gripLights(Canvas c, boolean right, int x) {
        int lit = light(right);
        for (int i=0; i<4; i++) {
            int y = -10 + i*6;
            paint.setColor(i == lit ? 0xffa8ff73 : 0xff606066);
            c.drawRoundRect(x,y,x+3,y+3,.6f,.6f,paint);
        }
    }

    private void marker(Canvas c, float x, float end) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        c.drawCircle(x,74,6,paint);
        c.drawLine(x + (end > x ? 6 : -6),74,end,74,paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void sideways(Canvas c, boolean right, int y, int player) {
        paint.setColor(LABEL);
        paint.setTextSize(17);
        c.drawText("P" + player, -113, y + 6, paint);
        c.save();
        c.translate(18, y);
        c.rotate(right ? 90 : -90);
        c.translate(-34, -92);
        half(c, right);
        c.restore();
    }

    // =============================================================================
    //                             CONTROLLER DETAILS
    // =============================================================================

    private void rail(Canvas c, boolean right, int buttons, int accent) {
        paint.setColor(INK);
        c.drawRoundRect(60, 10, 68, 174, 2, 2, paint);
        paint.setColor(accent);
        c.drawRoundRect(61, 12, 67, 172, 2, 2, paint);
        paint.setColor((buttons & (right ? 16 : 32)) != 0 ? PRESSED : INK);
        c.drawRoundRect(63, 36, 67, 56, 1, 1, paint);
        paint.setColor((buttons & (right ? 32 : 16)) != 0 ? PRESSED : INK);
        c.drawRoundRect(63, 128, 67, 148, 1, 1, paint);
        paint.setColor(INK);
        c.drawCircle(64.5f, 74, 2.4f, paint);
        int lit = light(right);
        for (int i = 0; i < 4; i++) {
            paint.setColor(i == lit ? 0xffa8ff73 : INK);
            c.drawCircle(65, 84 + i * 5, 1.45f, paint);
        }
    }

    private void half(Canvas c, boolean right) {
        boolean live = (connected & (right ? 2 : 1)) != 0;
        int buttons = right ? rightButtons : leftButtons;
        int aux = buttons >> 8;
        int accent = right ? ORANGE : BLUE;
        c.save();
        if (right) {
            c.translate(68, 0);
            c.scale(-1, 1);
        }
        if (!grip) rail(c,right,buttons,accent);
        paint.setColor((buttons & 64) != 0 ? PRESSED : INK);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5);
        c.drawArc(4, 2, 84, 82, 188, 88, false, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(finish);
        c.drawPath(shell, paint);
        paint.setShader(null);
        paint.setColor(live ? 0xffbcbcbf : 0xff8d8d92);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1);
        c.drawPath(shell, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((aux & (right ? 2 : 1)) != 0 ? PRESSED : INK);
        c.drawRoundRect(44, 15, 57, 19, .8f, .8f, paint);
        if (right) c.drawRoundRect(48.5f, 10.5f, 52.5f, 23.5f, .8f, .8f, paint);
        c.restore();

        if ((buttons & 64) != 0) tag(c, right, 32, right ? "R" : "L");
        if ((buttons & 128) != 0) tag(c, right, 57, right ? "ZR" : "ZL");
        if ((buttons & 0x10000) != 0) tag(c, right, 135, right ? "GR" : "GL");

        int x = right ? 35 : 33;
        int y = right ? 103 : 48;
        int axis = right ? 2 : 0;
        paint.setColor(INK);
        c.drawCircle(x, y, 19, paint);
        paint.setColor(accent);
        c.drawCircle(x, y, 17.6f, paint);
        button(c, x + axes[axis]*5, y + axes[axis+1]*5, 15, "",(aux & (right ? 4 : 8)) != 0);
        y = right ? 48 : 103;
        button(c, x, y - 15, 8.4f, right ? "X" : "▲", (buttons & 2) != 0);
        button(c, x + 15, y, 8.4f, right ? "A" : "▶", (buttons & (right ? 8 : 4)) != 0);
        button(c, x, y + 15, 8.4f, right ? "B" : "▼", (buttons & (right ? 4 : 1)) != 0);
        button(c, x - 15, y, 8.4f, right ? "Y" : "◀", (buttons & (right ? 1 : 8)) != 0);
        if (right) {
            paint.setColor(0xff99999c);
            c.drawCircle(21, 134, 9, paint);
            button(c, 21, 134, 7.6f, "", (aux & 16) != 0);
            c.save();
            c.translate(21, 134);
            paint.setColor((aux & 16) != 0 ? INK : LABEL);
            c.drawPath(home, paint);
            c.restore();
            button(c, 21, 158, 8, "C", (aux & 64) != 0);
        } else {
            paint.setColor((aux & 32) != 0 ? PRESSED : INK);
            c.drawRoundRect(39, 126, 55, 142, 2, 2, paint);
            paint.setColor(0xff656569);
            c.drawCircle(47, 134, 5.3f, paint);
            paint.setColor(INK);
            c.drawCircle(47, 134, 4.2f, paint);
        }
    }

    private void tag(Canvas c, boolean right, int y, String label) {
        int x = right ? 83 : -15;
        c.save();
        c.translate(x,y);
        if (!grip && layout >= 1 && layout <= Grip.BOTH) {
            c.rotate(right ? -90 : 90);
            c.translate(0,10);
        }
        paint.setColor(PRESSED);
        c.drawRoundRect(-11,-7,11,7,3,3,paint);
        paint.setTextSize(10);
        paint.setColor(INK);
        c.drawText(label,0,3.5f,paint);
        c.restore();
    }

    private void button(Canvas c, float x, float y, float radius, String label, boolean pressed) {
        paint.setColor(INK);
        c.drawCircle(x, y+.45f, radius, paint);
        paint.setColor(0xff5c5c60);
        c.drawCircle(x, y-.55f, radius-1, paint);
        paint.setColor(pressed ? PRESSED : 0xff27272a);
        c.drawCircle(x, y, radius-1.25f, paint);
        if (label.isEmpty()) return;
        paint.setColor(pressed ? INK : LABEL);
        paint.setTextSize(label.length() == 1 && label.charAt(0) > 127 ? 8 : 9.8f);
        c.drawText(label, x, y+3.3f, paint);
    }
}
