package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Region;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import com.limelight.R;

/**
 * The pointer drawn on this device in Local cursor mode. The view covers its whole parent and draws
 * the cursor at the pointer's position, so a move costs a redraw and no layout pass. Nightsky: a
 * cursor-sized view moved by translation showed only inside a small patch over the video.
 * {@link #setCursor} swaps the image, for example for a host cursor shape;
 * {@link #setStreamCursor} draws one at its size in the video (automatic mouse mode).
 */
public class LocalCursorView extends View {
    private Drawable cursor;
    private final int[] parentLocation = new int[2];
    private float hotspotX, hotspotY;
    private float pointerX = Float.NaN, pointerY = Float.NaN;
    // A setStreamCursor image: its size and hotspot in stream pixels, and how many view pixels one stream pixel takes.
    private boolean streamSized;
    private float streamWidth, streamHeight, streamHotspotX, streamHotspotY;
    private float viewPixelsPerStreamPixel = 1;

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
            streamSized = false;
            show(arrow, Math.max(1, Math.round(20 * unit)), Math.max(1, Math.round(28 * unit)), unit, unit);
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
        streamSized = false;
        showingDefault = false;
        show(cursor, cursor != null ? cursor.getIntrinsicWidth() : 0, cursor != null ? cursor.getIntrinsicHeight() : 0,
                hotspotX, hotspotY);
    }

    /** {@link #setCursor(Drawable, float, float)}, drawn {@code width} by {@code height} view pixels large. */
    public void setCursor(Drawable cursor, int width, int height, float hotspotX, float hotspotY) {
        streamSized = false;
        showingDefault = false;
        show(cursor, width, height, hotspotX, hotspotY);
    }

    /**
     * Draws cursor as large as the PC's cursor in the video: {@code width}, {@code height} and the hotspot are in
     * stream pixels, and {@link #setStreamScale} says how large one is here.
     */
    public void setStreamCursor(Drawable cursor, float width, float height, float hotspotX, float hotspotY) {
        streamSized = true;
        showingDefault = false;
        streamWidth = width;
        streamHeight = height;
        streamHotspotX = hotspotX;
        streamHotspotY = hotspotY;
        showStreamSized(cursor);
    }

    /** View pixels per stream pixel, desktop zoom included, for a {@link #setStreamCursor} image. */
    public void setStreamScale(float viewPixelsPerStreamPixel) {
        if (!(viewPixelsPerStreamPixel > 0) || viewPixelsPerStreamPixel == this.viewPixelsPerStreamPixel) return;
        this.viewPixelsPerStreamPixel = viewPixelsPerStreamPixel;
        if (streamSized) showStreamSized(cursor);
    }

    private void showStreamSized(Drawable cursor) {
        float scale = viewPixelsPerStreamPixel;
        show(cursor, Math.max(1, Math.round(streamWidth * scale)), Math.max(1, Math.round(streamHeight * scale)),
                streamHotspotX * scale, streamHotspotY * scale);
    }

    private void show(Drawable cursor, int width, int height, float hotspotX, float hotspotY) {
        this.cursor = cursor;
        this.hotspotX = hotspotX;
        this.hotspotY = hotspotY;
        if (cursor != null) cursor.setBounds(0, 0, width, height);
        invalidate();
    }

    /** Puts the hotspot at (x, y) in the parent's coordinates. */
    public void moveTo(float x, float y) {
        pointerX = x;
        pointerY = y;
        invalidate();
    }

    /** Where the image's left edge is drawn, in this view's coordinates. */
    public float drawX() {
        return Float.isNaN(pointerX) ? 0 : pointerX - getLeft() - hotspotX;
    }

    /** Where the image's top edge is drawn, in this view's coordinates. */
    public float drawY() {
        return Float.isNaN(pointerY) ? 0 : pointerY - getTop() - hotspotY;
    }

    @Override
    public boolean gatherTransparentRegion(Region region) {
        // SurfaceView's transparent region is computed at layout. A translation alone leaves
        // the old hint in place, so Android can clip the pointer as soon as it moves (#222).
        // While visible, reserve the area the pointer can reach without another layout.
        if (region != null && cursor != null && getVisibility() == VISIBLE && getParent() instanceof View parent) {
            parent.getLocationInWindow(parentLocation);
            int x = parentLocation[0], y = parentLocation[1];
            region.op(x, y, x + parent.getWidth(), y + parent.getHeight(), Region.Op.DIFFERENCE);
        }
        return super.gatherTransparentRegion(region);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        // The drawing is relative to left/top, which a padding change moves.
        if (changed) invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (cursor == null) return;
        int save = canvas.save();
        canvas.translate(drawX(), drawY());
        cursor.draw(canvas);
        canvas.restoreToCount(save);
    }
}
