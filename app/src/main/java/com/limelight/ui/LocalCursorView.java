package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import com.limelight.R;

/**
 * The pointer drawn on this device in Local cursor touch mode. It moves by translation only, so a
 * move costs no layout pass. {@link #setCursor} swaps the image, for example for a host cursor shape.
 */
public class LocalCursorView extends View {
    private Drawable cursor;
    private float hotspotX, hotspotY;
    private int cursorWidth = -1, cursorHeight = -1;
    private float pointerX = Float.NaN, pointerY = Float.NaN;

    public LocalCursorView(Context context) {
        this(context, null);
    }

    public LocalCursorView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setDefaultCursor();
    }

    // Nightsky: the size the arrow is drawn at. pcScale is this screen's pixels per stream pixel, 0 until the
    // stream's size is known; pcSize draws the arrow as large as a Windows arrow at 100% in the video.
    private volatile boolean pcSize;
    private volatile float pcScale;
    private boolean showingDefault;
    /** The arrow is 20 by 28 units; at 0.8 stream pixels a unit its tip-to-tail height matches Windows' 100% arrow. */
    static final float PC_ARROW_PIXELS_PER_UNIT = 0.8f;

    /** Nightsky: true draws the arrow at the PC cursor's size in the video, false at Nightjar's larger size. */
    public void setPcSize(boolean pcSize) {
        if (this.pcSize == pcSize) return;
        this.pcSize = pcSize;
        if (showingDefault) setDefaultCursor();
    }

    /** Nightsky: this screen's pixels per stream pixel (the video's width over the stream's). */
    public void setPcScale(float pcScale) {
        if (!(pcScale > 0) || Math.abs(pcScale - this.pcScale) < 0.001f) return;
        this.pcScale = pcScale;
        if (showingDefault && pcSize) setDefaultCursor();
    }

    /** Screen pixels per stream pixel while the arrow follows the PC's size, or 0 for Nightjar's size. */
    public float pcCursorScale() {
        return pcSize ? pcScale : 0;
    }

    /** Back to Nightjar's own arrow. */
    public void setDefaultCursor() {
        Drawable arrow = getContext().getDrawable(R.drawable.ic_local_cursor);
        if (pcSize && pcScale > 0 && arrow != null) {
            float unit = PC_ARROW_PIXELS_PER_UNIT * pcScale;
            setCursor(arrow, unit, unit, Math.max(1, Math.round(20 * unit)), Math.max(1, Math.round(28 * unit)));
        } else {
            // The arrow's tip sits 1dp inside the image so its outline is not clipped.
            float tip = getResources().getDisplayMetrics().density;
            setCursor(arrow, tip, tip);
        }
        showingDefault = true;
    }

    /**
     * Draws cursor with its hotspot, in pixels from its top-left corner, at the pointer position.
     * The hotspot stays where the pointer was, so a new shape does not jump.
     */
    public void setCursor(Drawable cursor, float hotspotX, float hotspotY) {
        setCursor(cursor, hotspotX, hotspotY,
                cursor != null ? cursor.getIntrinsicWidth() : 0, cursor != null ? cursor.getIntrinsicHeight() : 0);
    }

    private void setCursor(Drawable cursor, float hotspotX, float hotspotY, int width, int height) {
        showingDefault = false;
        this.cursor = cursor;
        this.hotspotX = hotspotX;
        this.hotspotY = hotspotY;
        if (cursor != null) cursor.setBounds(0, 0, width, height);
        // A shape of the same size only needs a redraw; most cursor changes keep the size.
        if (width != cursorWidth || height != cursorHeight) {
            cursorWidth = width;
            cursorHeight = height;
            requestLayout();
        }
        invalidate();
        if (!Float.isNaN(pointerX)) moveTo(pointerX, pointerY);
    }

    /** Puts the hotspot at (x, y) in the parent's coordinates. */
    public void moveTo(float x, float y) {
        pointerX = x;
        pointerY = y;
        setTranslationX(x - getLeft() - hotspotX);
        setTranslationY(y - getTop() - hotspotY);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        // The translation is relative to left/top. The stream view's layout listener can move the
        // pointer before this view is laid out, with the position it had before a padding change.
        if (changed && !Float.isNaN(pointerX)) moveTo(pointerX, pointerY);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(Math.max(0, cursorWidth), Math.max(0, cursorHeight));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (cursor != null) cursor.draw(canvas);
    }
}
