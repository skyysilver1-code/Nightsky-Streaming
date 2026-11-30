package com.limelight.ui;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.BatteryManager;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Battery and clock for the bottom-screen toolbar. */
final class ThorStatusView extends LinearLayout {
    private final TextView clock;
    private final Battery battery;
    private final boolean clock24, numberInside, batteryColors;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refreshClock();
            postDelayed(this, 15_000);
        }
    };
    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (isAttachedToWindow() && Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                updateBattery(intent);
            }
        }
    };
    ThorStatusView(Context context, boolean clock24, boolean numberInside) {
        this(context, clock24, numberInside, false);
    }

    ThorStatusView(Context c, boolean clock24, boolean numberInside, boolean batteryColors) {
        super(c);
        this.clock24 = clock24;
        this.numberInside = numberInside;
        this.batteryColors = batteryColors;
        setGravity(Gravity.CENTER_VERTICAL);
        setClipChildren(true);
        battery=new Battery(c);addView(battery,new LayoutParams(dp(24),dp(12)));
        clock=new TextView(c);clock.setTextSize(11);clock.setTextColor(ThorTheme.text(getContext()));clock.setSingleLine(true);clock.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LayoutParams cp=new LayoutParams(-2,-2);cp.setMargins(dp(10),0,dp(4),0);addView(clock,cp);refreshClock();updateBattery(null);
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void refreshClock() {
        clock.setText(new SimpleDateFormat(clock24 ? "HH:mm" : "h:mm a", Locale.getDefault()).format(new Date()));
    }

    private void updateBattery(Intent intent) {
        int level = intent == null ? -1 : intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent == null ? 0 : intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = intent == null ? 0 : intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        battery.pct = level >= 0 && scale > 0 ? Math.max(0, Math.min(100, Math.round(level * 100f / scale))) : -1;
        battery.charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || (status == BatteryManager.BATTERY_STATUS_FULL && intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0);
        battery.setContentDescription(battery.pct < 0 ? "Battery unavailable"
                : "Battery " + battery.pct + "%" + (battery.charging ? ", charging" : ""));
        battery.invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // This receiver listens only to Android's protected system battery broadcast.
        Intent batteryState = getContext().registerReceiver(batteryReceiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        updateBattery(batteryState);
        tick.run();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        getContext().unregisterReceiver(batteryReceiver);
        super.onDetachedFromWindow();
    }

    static int fillColor(boolean enabled, int percent, boolean charging, int fallback) {
        if (!enabled || percent < 0) return fallback;
        if (charging) return 0xff54d482;
        if (percent <= 10) return 0xffff605c;
        if (percent <= 20) return 0xffff9c42;
        return fallback;
    }

    private final class Battery extends View {
        private int pct = -1;
        private boolean charging;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path bolt = new Path();

        Battery(Context context) {
            super(context);
        }

        @Override protected void onDraw(Canvas canvas) {
            float density = getResources().getDisplayMetrics().density;
            float stroke = 1.4f * density;
            float width = getWidth() - 2 * density;
            float height = getHeight();
            int foreground = ThorTheme.text(getContext());
            int fill = fillColor(batteryColors, pct, charging, foreground);
            boolean colored = fill != foreground;

            paint.setColor(foreground);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            canvas.drawRoundRect(stroke / 2, stroke / 2, width - stroke / 2, height - stroke / 2,
                    3 * density, 3 * density, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(width - .5f * density, .28f * height, width + 2 * density, .72f * height,
                    1.5f * density, 1.5f * density, paint);

            if (pct >= 0 && numberInside) {
                int background = ThorTheme.dark(getContext()) ? Color.BLACK : ThorTheme.surface(getContext());
                float inset = 2 * density;
                paint.setColor(colored ? fill : background);
                canvas.drawRoundRect(inset, inset, width - inset, height - inset, density, density, paint);
                paint.setColor(colored ? Color.BLACK : foreground);
                paint.setTextSize(9 * density);
                paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(Integer.toString(pct), width / 2,
                        height / 2 - (paint.ascent() + paint.descent()) / 2, paint);
            } else if (pct >= 0) {
                float inset = 2.2f * density;
                float filledWidth = (width - 2 * inset) * pct / 100f;
                if (colored) filledWidth = Math.max(filledWidth, 1.5f * density);
                paint.setColor(fill);
                if (filledWidth > .5f) {
                    canvas.drawRoundRect(inset, inset, inset + filledWidth, height - inset,
                            1.5f * density, 1.5f * density, paint);
                }
                if (charging) drawChargingBolt(canvas, width / 2, height / 2, density, foreground);
            }
        }

        private void drawChargingBolt(Canvas canvas, float x, float y, float density, int color) {
            paint.setColor(color);
            bolt.rewind();
            bolt.moveTo(x + 1.5f * density, y - 5 * density);
            bolt.lineTo(x - 2.5f * density, y + .5f * density);
            bolt.lineTo(x + .3f * density, y + .5f * density);
            bolt.lineTo(x - 1.5f * density, y + 5 * density);
            bolt.lineTo(x + 2.8f * density, y - .8f * density);
            bolt.lineTo(x - .3f * density, y - .8f * density);
            bolt.close();
            canvas.drawPath(bolt, paint);
        }
    }
}
