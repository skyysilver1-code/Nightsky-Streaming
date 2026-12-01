package com.limelight.ui;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;
import java.util.function.Supplier;

/** Reads the existing stream statistics without intercepting trackpad gestures. */
final class ThorTrackpadStatistics extends TextView {
    private final Supplier<CharSequence> sample;
    private final java.util.function.Consumer<Boolean> collection;
    private boolean active;
    private final Runnable tick = this::refresh;

    ThorTrackpadStatistics(Context context, Supplier<CharSequence> sample, java.util.function.Consumer<Boolean> collection) {
        super(context);
        this.sample = sample;
        this.collection = collection;
        setTextColor(ThorTheme.text(context));
        setGravity(Gravity.TOP | Gravity.LEFT);
        setTextSize(11);
        setClickable(false);
        setLongClickable(false);
        setFocusable(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            setAutoSizeTextTypeUniformWithConfiguration(8, 11, 1, TypedValue.COMPLEX_UNIT_SP);
        }
        setText("Waiting for stream statistics");
    }

    private void refresh() {
        removeCallbacks(tick);
        boolean collecting = active && isAttachedToWindow() && isShown();
        collection.accept(collecting);
        if (!collecting) return;
        CharSequence value = sample.get();
        if (TextUtils.isEmpty(value)) value = "Waiting for stream statistics";
        if (!TextUtils.equals(getText(), value)) setText(value);
        postDelayed(tick, 1000);
    }

    void active(boolean value) {
        active = value;
        removeCallbacks(tick);
        refresh();
        if (!value) setText("Waiting for stream statistics");
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        collection.accept(false);
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (sample != null) refresh();
    }
}
