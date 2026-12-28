// Live readings from one Joy-Con. A centered bar means the sensor is still.
package dev.joycon2.driver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

final class GyroView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String label;
    private final int color;
    private final int[] rates = new int[3];
    private final String[] values = {"0", "0", "0"};
    private final int[] previous = new int[3];
    private boolean connected, live;

    GyroView(Context context, int side) {
        super(context);
        label = side == 0 ? "Left Joy-Con" : "Right Joy-Con";
        color = side == 0 ? ControllerView.BLUE : ControllerView.ORANGE;
        setContentDescription(label + ", " + status());
    }

    void update(boolean present, GyroSample sample, long now) {
        boolean fresh = present && sample != null && sample.read(now,rates);
        boolean changed = connected != present || live != fresh;
        connected = present;
        live = fresh;
        for (int i = 0; live && i < rates.length; i++) {
            if (rates[i] == previous[i]) continue;
            previous[i] = rates[i];
            values[i] = Integer.toString(rates[i]);
            changed = true;
        }
        if (changed) {
            String reading = live ? "X " + values[0] + ", Y " + values[1] + ", Z " + values[2] + " degrees per second" : status();
            setContentDescription(label + ", " + reading);
            invalidate();
        }
    }

    private String status() {
        if (!connected) return "Not connected";
        return live ? "°/s" : "Waiting for data";
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.scale(getWidth()/408f,getHeight()/148f);
        paint.setColor(connected ? color : 0xffaaaaaa);
        canvas.drawRoundRect(10,11,16,31,3,3,paint);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(18);
        paint.setColor(0xfffafafa);
        canvas.drawText(label,26,28,paint);
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(15);
        paint.setColor(0xffcccccc);
        canvas.drawText(status(),395,28,paint);
        for (int i=0; i<3; i++) {
            int y = 54 + i*33;
            paint.setColor(live ? 0xfffafafa : 0xff999999);
            canvas.drawText("XYZ",i,i+1,24,y+5,paint);
            canvas.drawText(live ? values[i] : "—",395,y+5,paint);
            paint.setColor(0xff505050);
            canvas.drawRoundRect(42,y-4,330,y+4,4,4,paint);
            if (live) {
                float end = 186 + Math.max(-144,Math.min(144,rates[i]*.8f));
                paint.setColor(color);
                canvas.drawRoundRect(Math.min(186,end),y-4,Math.max(186,end),y+4,3,3,paint);
            }
            paint.setColor(0xffbbbbbb);
            canvas.drawRect(185,y-8,187,y+8,paint);
        }
    }
}
