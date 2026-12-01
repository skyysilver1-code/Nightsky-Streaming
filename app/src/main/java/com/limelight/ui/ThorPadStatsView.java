package com.limelight.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.widget.TextView;

import java.util.function.Supplier;

/**
 * Nightsky: the stream statistics from the main screen's overlay, drawn inside the bottom screen's trackpad.
 * It never takes touches, so the trackpad under it works as usual, and it refreshes once a second while shown.
 */
final class ThorPadStatsView extends TextView {
    private final Supplier<CharSequence> sample;
    private boolean active;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!active || !isAttachedToWindow() || !isShown()) return;
            CharSequence text = sample.get();
            setText(text == null || text.length() == 0 ? getContext().getString(com.limelight.R.string.stats_waiting) : text);
            postDelayed(this, 1000);
        }
    };

    ThorPadStatsView(Context context, Supplier<CharSequence> sample) {
        super(context);
        this.sample = sample;
        setTextColor(ThorTheme.text(context));
        setShadowLayer(3f, 0f, 1f, ThorTheme.dark(context) ? Color.BLACK : 0x66000000);
        // The clock's light face and size, so the stats read as part of the status bar.
        setTypeface(Typeface.DEFAULT);
        setTextSize(11);
        setLineSpacing(0f, 1.05f);
        setIncludeFontPadding(false);
        setClickable(false);
        setLongClickable(false);
        setFocusable(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setText(com.limelight.R.string.stats_waiting);
        setVisibility(GONE);
    }

    void active(boolean value) {
        active = value;
        removeCallbacks(tick);
        setVisibility(value ? VISIBLE : GONE);
        if (value && isAttachedToWindow()) post(tick);
    }

    // The trackpad under the stats gets every touch.
    @Override public boolean onTouchEvent(android.view.MotionEvent event) { return false; }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); active(active); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }
}
