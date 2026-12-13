package com.limelight.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.limelight.R;
import com.limelight.binding.input.keyboard.PcKeyboardController;
import com.limelight.binding.input.keyboard.PcKeyboardEngine;
import com.limelight.binding.input.keyboard.PcKeyboardLayout;

/** A touch-only keyboard that occupies just its panel, leaving the rest of the stream interactive. */
public final class FloatingKeyboardOverlay extends FrameLayout {
    private static final String PREF = "floating_keyboard_";
    private static final float KEY_ASPECT = PcKeyboardLayout.COMPACT_ANSI.rowCount() * 1.1f
            / PcKeyboardLayout.COMPACT_ANSI.widthUnits();

    private final SharedPreferences prefs;
    private final FrameLayout panel;
    private final PcKeyboardController controller;
    private final PcKeyboardView keys;
    private final ImageButton theme;
    private final Chrome moveHandle, closeButton, resizeHandle;
    private final int margin, side, header, footer;
    private Insets safe = Insets.NONE;
    private boolean oled;
    private float preferredWidth, positionX, positionY;
    private float left, top, right, bottom;
    private int panelX, panelY, panelWidth, viewportWidth, viewportHeight;
    private boolean needsPlacement = true;
    private float downX, downY, startX, startY;
    private int startWidth, handlePointer = -1;
    public FloatingKeyboardOverlay(Context context, PcKeyboardEngine.Output output, Runnable close) {
        super(context);
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        margin = dp(8);
        side = dp(6);
        header = dp(34);
        footer = dp(22);
        preferredWidth = prefs.getFloat(PREF + "width", 0.76f);
        positionX = prefs.getFloat(PREF + "x", 0.5f);
        positionY = prefs.getFloat(PREF + "y", 0.9f);
        oled = prefs.getBoolean(PREF + "oled", false);

        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setMotionEventSplittingEnabled(true);
        panel = new FrameLayout(context);
        panel.setClickable(true);
        panel.setMotionEventSplittingEnabled(true);
        addView(panel);
        controller = new PcKeyboardController(PcKeyboardLayout.COMPACT_ANSI, output, new PcKeyboardController.Host() {
            @Override public void close() { close.run(); }
            @Override public void changed() { keys.changed(); }
        }, true);
        controller.engine().setTouchModifiers(true);
        keys = new PcKeyboardView(context, controller);
        LayoutParams keysParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP);
        keysParams.setMargins(side, header, side, 0);
        panel.addView(keys, keysParams);

        moveHandle = new Chrome(R.string.floating_keyboard_move);
        panel.addView(moveHandle, new LayoutParams(dp(100), header, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        moveHandle.setOnTouchListener((view, event) -> handleDrag(event, false));

        theme = new ImageButton(context);
        theme.setBackground(null);
        theme.setScaleType(ImageView.ScaleType.CENTER);
        theme.setImageResource(R.drawable.ic_floating_keyboard_theme);
        theme.setColorFilter(0xFF838D99);
        panel.addView(theme, new LayoutParams(dp(42), header, Gravity.TOP | Gravity.LEFT));
        theme.setOnClickListener(view -> {
            oled = !oled;
            prefs.edit().putBoolean(PREF + "oled", oled).apply();
            applyTheme();
        });

        closeButton = new Chrome(R.string.floating_keyboard_close);
        panel.addView(closeButton, new LayoutParams(dp(42), header, Gravity.TOP | Gravity.RIGHT));
        closeButton.setOnClickListener(view -> close.run());

        resizeHandle = new Chrome(R.string.floating_keyboard_resize);
        panel.addView(resizeHandle, new LayoutParams(dp(44), footer, Gravity.BOTTOM | Gravity.RIGHT));
        resizeHandle.setOnTouchListener((view, event) -> handleDrag(event, true));

        applyTheme();
        ViewCompat.setOnApplyWindowInsetsListener(this, (view, insets) -> {
            Insets next = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            if (!safe.equals(next)) {
                safe = next;
                needsPlacement = true;
                requestLayout();
            }
            return insets;
        });
    }

    public void show() {
        setVisibility(VISIBLE);
        bringToFront();
        ViewCompat.requestApplyInsets(this);
        needsPlacement = true;
        requestLayout();
    }

    public View panelView() {
        return panel;
    }

    public void releaseInputs() {
        handlePointer = -1;
        controller.release();
    }

    @Override protected void onDetachedFromWindow() {
        releaseInputs();
        super.onDetachedFromWindow();
    }

    private void applyTheme() {
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(oled ? 0xFF000000 : 0xFF0E0E0E);
        panel.setCornerRadius(dp(12));
        panel.setStroke(dp(1), oled ? 0xFF303030 : 0xFF424242);
        this.panel.setBackground(panel);
        String themeName = getContext().getString(oled ? R.string.floating_keyboard_oled : R.string.floating_keyboard_stealth);
        theme.setContentDescription(getContext().getString(R.string.floating_keyboard_theme_toggle, themeName));
        keys.setFloatingTheme(oled);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int heightFor(int width) {
        return header + footer + Math.round((width - 2 * side) * KEY_ASPECT);
    }

    private int clampWidth(float width, float availableWidth, float availableHeight) {
        int max = Math.max(1, (int) Math.min(availableWidth,
                (availableHeight - header - footer) / KEY_ASPECT + 2 * side));
        return Math.max(Math.min(dp(330), max), Math.min(max, Math.round(width)));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(width, height);
        if (needsPlacement || width != viewportWidth || height != viewportHeight) {
            needsPlacement = false;
            viewportWidth = width;
            viewportHeight = height;
            left = safe.left + margin;
            top = safe.top + margin;
            right = Math.max(left, width - safe.right - margin);
            bottom = Math.max(top, height - safe.bottom - margin);
            panelWidth = clampWidth(preferredWidth * (right - left), right - left, bottom - top);
            clampPanelPosition(left + positionX * (right - left - panelWidth),
                    top + positionY * (bottom - top - heightFor(panelWidth)));
        }
        panel.measure(MeasureSpec.makeMeasureSpec(panelWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(heightFor(panelWidth), MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        panel.layout(panelX, panelY, panelX + panel.getMeasuredWidth(), panelY + panel.getMeasuredHeight());
    }

    private void clampPanelPosition(float x, float y) {
        panelX = Math.round(Math.max(left, Math.min(right - panelWidth, x)));
        panelY = Math.round(Math.max(top, Math.min(bottom - heightFor(panelWidth), y)));
    }

    private void updatePanelBounds(float x, float y, int width) {
        int previousX = panelX;
        int previousY = panelY;
        int previousWidth = panelWidth;
        panelWidth = width;
        clampPanelPosition(x, y);
        if (panelX != previousX || panelY != previousY || panelWidth != previousWidth) {
            // With a SurfaceView behind the panel, ViewRoot refreshes the window's transparent
            // region during layout. Offsetting or invalidating a view alone leaves that region stale.
            requestLayout();
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private boolean handleDrag(MotionEvent event, boolean resize) {
        int index = event.getActionIndex();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (handlePointer != -1) return false;
                handlePointer = event.getPointerId(index);
                downX = event.getRawX();
                downY = event.getRawY();
                startX = panelX;
                startY = panelY;
                startWidth = panelWidth;
                return true;
            case MotionEvent.ACTION_MOVE:
                // Split dispatch gives each handle its own first pointer. Ignore any extra fingers.
                if (event.getPointerId(0) != handlePointer) return true;
                float dx = event.getRawX() - downX;
                float dy = event.getRawY() - downY;
                if (resize) {
                    float delta = (dx + dy * KEY_ASPECT) / (1 + KEY_ASPECT * KEY_ASPECT);
                    int width = clampWidth(startWidth + delta, right - left, bottom - top);
                    updatePanelBounds(startX, startY, width);
                } else {
                    updatePanelBounds(startX + dx, startY + dy, panelWidth);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(index) != handlePointer) return true;
                // Fall through to save the last visible position if the gesture was interrupted.
            case MotionEvent.ACTION_CANCEL:
                if (handlePointer == -1) return true;
                handlePointer = -1;
                if (resize) preferredWidth = panelWidth / Math.max(1, right - left);
                positionX = relative(panelX - left, right - left - panelWidth, positionX);
                positionY = relative(panelY - top, bottom - top - heightFor(panelWidth), positionY);
                prefs.edit().putFloat(PREF + "width", preferredWidth)
                        .putFloat(PREF + "x", positionX).putFloat(PREF + "y", positionY).apply();
                return true;
            default:
                return true;
        }
    }

    private static float relative(float offset, float range, float fallback) {
        return range > 0 ? Math.max(0, Math.min(1, offset / range)) : fallback;
    }

    private final class Chrome extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Chrome(int label) {
            super(FloatingKeyboardOverlay.this.getContext());
            setContentDescription(getContext().getString(label));
            paint.setColor(0xFF838D99);
            paint.setStrokeWidth(dp(1));
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override protected void onDraw(Canvas canvas) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            if (this == moveHandle) {
                canvas.drawRoundRect(x - dp(19), y - dp(2), x + dp(19), y + dp(2), dp(2), dp(2), paint);
            } else if (this == closeButton) {
                float radius = dp(5);
                canvas.drawLine(x - radius, y - radius, x + radius, y + radius, paint);
                canvas.drawLine(x - radius, y + radius, x + radius, y - radius, paint);
            } else {
                float endX = getWidth() - dp(8), endY = getHeight() - dp(6);
                for (int size = 5; size <= 13; size += 4) {
                    canvas.drawLine(endX - dp(size), endY, endX, endY - dp(size), paint);
                }
            }
        }
    }
}
