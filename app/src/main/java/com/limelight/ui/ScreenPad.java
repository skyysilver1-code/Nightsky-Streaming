package com.limelight.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.preference.PreferenceManager;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import com.limelight.binding.input.DesktopControlsConfig;

/**
 * Nightsky: an invisible trackpad with a scroll pad on each side, laid over the bottom of the portrait split screen's
 * video. It works like the panel's own trackpad and scroll strip, and buzzes like them.
 */
public final class ScreenPad extends LinearLayout {
    /** The pad's share of the video area's height. */
    public static final float VIDEO_SHARE = 1f;
    static final int SCROLL_WIDTH_DP = 168;
    /** Each scroll pad takes at most this share of the width, so the trackpad between them stays usable. */
    private static final float SCROLL_MAX_SHARE = 0.28f;
    private final View[] strips = new View[2];
    private static final float TICK_DP = 18f;

    /** The Trackpad settings page's switch. */
    public static boolean enabled(Context context) {
        return ThorBindings.load(context).screenPad;
    }

    public ScreenPad(Context context, DesktopTrackpad.Sink sink) {
        super(context);
        setOrientation(HORIZONTAL);
        ThorBindings bindings = ThorBindings.load(context);
        DesktopControlsConfig config = DesktopControlsConfig.loadDocked(context);
        int stripSpeed = PreferenceManager.getDefaultSharedPreferences(context).getInt("thor_controls_scroll_speed", 100);
        float density = getResources().getDisplayMetrics().density;
        DesktopTrackpad pad = new DesktopTrackpad(context, config, sink, true);
        pad.setInvisible(true);
        pad.setHaptics(true);
        pad.setScrollOptions(bindings.twoFingerSpeed, bindings.scrollMomentum);
        int width = Math.round(SCROLL_WIDTH_DP * density);
        strips[0] = new ScrollPad(context, sink, stripSpeed, config.naturalScroll, bindings.scrollMomentum);
        strips[1] = new ScrollPad(context, sink, stripSpeed, config.naturalScroll, bindings.scrollMomentum);
        addView(strips[0], new LayoutParams(width, -1));
        addView(pad, new LayoutParams(0, -1, 1));
        addView(strips[1], new LayoutParams(width, -1));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int total = MeasureSpec.getSize(widthSpec);
        int width = Math.min(Math.round(SCROLL_WIDTH_DP * getResources().getDisplayMetrics().density),
                Math.round(total * SCROLL_MAX_SHARE));
        for (View strip : strips) {
            LayoutParams params = (LayoutParams) strip.getLayoutParams();
            if (total > 0 && params.width != width) params.width = width;
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    /** A strip that scrolls with a finger dragging along it, ticking as it goes. */
    private static final class ScrollPad extends View {
        private final DesktopTrackpad.Sink sink;
        private final int speed;
        private final boolean natural, momentum;
        private final ThorScrollMomentum inertia;
        private final float tick;
        private float lastY, travelled;
        private int pointer = -1;

        ScrollPad(Context context, DesktopTrackpad.Sink sink, int speed, boolean natural, boolean momentum) {
            super(context);
            this.sink = sink;
            this.speed = speed;
            this.natural = natural;
            this.momentum = momentum;
            this.inertia = new ThorScrollMomentum(sink::scroll);
            this.tick = TICK_DP * getResources().getDisplayMetrics().density;
            setClickable(true);
            setFocusable(false);
            setContentDescription(context.getString(com.limelight.R.string.thor_scroll_strip));
        }

        private void cancel() {
            inertia.stop();
            pointer = -1;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!isEnabled()) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    inertia.begin(e.getEventTime());
                    pointer = e.getPointerId(0);
                    lastY = e.getY();
                    travelled = 0;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    int index = e.findPointerIndex(pointer);
                    if (index < 0) {
                        cancel();
                        return true;
                    }
                    float y = e.getY(index), delta = y - lastY;
                    lastY = y;
                    if (delta != 0) {
                        float amount = delta / getResources().getDisplayMetrics().density * 3f * speed / 100f * (natural ? 1 : -1);
                        sink.scroll(amount, 0);
                        inertia.record(amount, 0, e.getEventTime());
                        travelled += Math.abs(delta);
                        if (travelled >= tick) {
                            travelled %= tick;
                            Haptics.perform(this, Haptics.Kind.STEP);
                        }
                    }
                    return true;
                }
                case MotionEvent.ACTION_POINTER_UP:
                    if (e.getPointerId(e.getActionIndex()) == pointer) cancel();
                    return true;
                case MotionEvent.ACTION_UP:
                    if (momentum) inertia.fling(e.getEventTime()); else inertia.stop();
                    pointer = -1;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    cancel();
                    return true;
                default:
                    return true;
            }
        }
    }
}
