package com.limelight.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/**
 * Nightsky: a scroll pad that scrolls both ways. A drag locks to the axis it starts along (up and down, or left and
 * right) until the finger lifts, so a slightly crooked drag never scrolls the other way. It scrolls at the same speed
 * and direction as the scroll strip, ticks the same way, and keeps its momentum when that is on.
 */
final class AxisScrollPad extends View {
    private static final float LOCK_DP = 6f, TICK_DP = 18f;
    private static final int NONE = 0, VERTICAL = 1, HORIZONTAL = 2;
    private final ThorScrollMomentum.Output output;
    private final ThorScrollMomentum inertia;
    private final Runnable tick;
    private final int speed;
    private final boolean natural, momentum;
    private final float density, lock, tickDistance;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float lastX, lastY, sumX, sumY, travelled;
    private int pointer = -1, axis = NONE;

    AxisScrollPad(Context context, ThorScrollMomentum.Output output, int speed, boolean natural, boolean momentum,
                  Runnable tick) {
        super(context);
        this.output = output;
        this.speed = speed;
        this.natural = natural;
        this.momentum = momentum;
        this.tick = tick;
        this.inertia = new ThorScrollMomentum(output);
        this.density = getResources().getDisplayMetrics().density;
        this.lock = LOCK_DP * density;
        this.tickDistance = TICK_DP * density;
        setClickable(true);
        setFocusable(false);
        setContentDescription(context.getString(com.limelight.R.string.thor_scroll_pad));
    }

    /** The axis this drag settled on, for tests: 0 undecided, 1 up and down, 2 left and right. */
    int axis() {
        return axis;
    }

    void cancel() {
        inertia.stop();
        pointer = -1;
        axis = NONE;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        paint.setColor(ThorTheme.text(getContext()));
        paint.setStrokeWidth(2f * density);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        float span = 5f * density, cx = getWidth() / 2f, cy = getHeight() / 2f;
        for (int i = 0; i < 2; i++) {
            float direction = i == 0 ? 1 : -1;
            float y = getHeight() * (i == 0 ? .14f : .86f);
            c.drawLine(cx - span, y + span * direction, cx, y, paint);
            c.drawLine(cx, y, cx + span, y + span * direction, paint);
            float x = getWidth() * (i == 0 ? .14f : .86f);
            c.drawLine(x + span * direction, cy - span, x, cy, paint);
            c.drawLine(x, cy, x + span * direction, cy + span, paint);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled()) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                inertia.begin(e.getEventTime());
                pointer = e.getPointerId(0);
                lastX = e.getX();
                lastY = e.getY();
                sumX = sumY = travelled = 0;
                axis = NONE;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                int index = e.findPointerIndex(pointer);
                if (index < 0) {
                    cancel();
                    return true;
                }
                float x = e.getX(index), y = e.getY(index), dx = x - lastX, dy = y - lastY;
                lastX = x;
                lastY = y;
                if (axis == NONE) {
                    sumX += dx;
                    sumY += dy;
                    if (Math.hypot(sumX, sumY) < lock) return true;
                    axis = Math.abs(sumY) >= Math.abs(sumX) ? VERTICAL : HORIZONTAL;
                    dx = sumX;
                    dy = sumY;
                }
                float direction = natural ? 1 : -1, scale = 3f * speed / 100f / density;
                float vertical = axis == VERTICAL ? direction * dy * scale : 0;
                // Wheel-right and wheel-up have opposite content-motion signs, as on the trackpad's two-finger scroll.
                float horizontal = axis == HORIZONTAL ? -direction * dx * scale : 0;
                float moved = axis == VERTICAL ? Math.abs(dy) : Math.abs(dx);
                if (vertical != 0 || horizontal != 0) {
                    output.scroll(vertical, horizontal);
                    inertia.record(vertical, horizontal, e.getEventTime());
                    travelled += moved;
                    if (travelled >= tickDistance) {
                        travelled %= tickDistance;
                        if (tick != null) tick.run();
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
                axis = NONE;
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
