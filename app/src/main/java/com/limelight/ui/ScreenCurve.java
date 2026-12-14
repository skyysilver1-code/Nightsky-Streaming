package com.limelight.ui;

import android.graphics.Outline;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

/**
 * Nightsky: gives the buttons that sit in the bottom corners of a panel an outer corner that follows the
 * phone's own screen curve, whatever theme draws them. The button is clipped to a rounded corner concentric with the
 * screen's, so every theme's buttons curve the same way without each drawable knowing about it.
 */
public final class ScreenCurve {
    private static final int TAG = com.limelight.R.id.screen_curve_state;
    private static final float MIN_RADIUS_DP = 6;

    private ScreenCurve() { }

    /** What a view had before its corner was curved, so it can be given back. */
    private static final class Saved {
        final ViewOutlineProvider provider;
        final boolean clip;
        float left, right;
        Saved(ViewOutlineProvider provider, boolean clip) {
            this.provider = provider;
            this.clip = clip;
        }
    }

    /**
     * Radius of the corner a button's outer corner needs, concentric with a screen corner of {@code screenRadius}.
     * {@code fromSide} and {@code fromBottom} are how far the button's corner is from the screen's side and bottom
     * edges. Zero when the corner is clear of the curve.
     */
    static float cornerRadius(float screenRadius, float fromSide, float fromBottom, float minimum) {
        if (screenRadius <= 0 || fromSide >= screenRadius || fromBottom >= screenRadius) return 0;
        float side = Math.max(0, fromSide);
        float bottom = Math.max(0, fromBottom);
        return Math.max(minimum, screenRadius - (side + bottom) / 2f);
    }

    /**
     * Curves the corners of the clickable views under {@code root} that sit in the bottom corners of the screen,
     * and gives every other one back its own outline. {@code screenRadius} 0 gives them all back.
     */
    public static void apply(View root, float screenRadius) {
        if (root == null || root.getWidth() <= 0) return;
        View decor = root.getRootView();
        float density = root.getResources().getDisplayMetrics().density;
        visit(root, decor.getWidth(), decor.getHeight(), screenRadius, MIN_RADIUS_DP * density);
    }

    private static void visit(View view, int screenWidth, int screenHeight, float screenRadius, float minimum) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (view.isClickable() || !(view instanceof ViewGroup)) {
            curve(view, screenWidth, screenHeight, screenRadius, minimum);
            return;
        }
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            visit(group.getChildAt(i), screenWidth, screenHeight, screenRadius, minimum);
        }
    }

    private static void curve(View view, int screenWidth, int screenHeight, float screenRadius, float minimum) {
        int[] at = new int[2];
        view.getLocationInWindow(at);
        float left = cornerRadius(screenRadius, at[0], screenHeight - (at[1] + view.getHeight()), minimum);
        float right = cornerRadius(screenRadius, screenWidth - (at[0] + view.getWidth()),
                screenHeight - (at[1] + view.getHeight()), minimum);
        Object state = view.getTag(TAG);
        if (left <= 0 && right <= 0) {
            if (state instanceof Saved) {
                Saved previous = (Saved) state;
                view.setOutlineProvider(previous.provider);
                view.setClipToOutline(previous.clip);
                view.setTag(TAG, null);
            }
            return;
        }
        Saved saved = state instanceof Saved ? (Saved) state : new Saved(view.getOutlineProvider(), view.getClipToOutline());
        if (state instanceof Saved && Math.abs(saved.left - left) < .5f && Math.abs(saved.right - right) < .5f) return;
        saved.left = left;
        saved.right = right;
        view.setTag(TAG, saved);
        final float bl = left;
        final float br = right;
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline outline) {
                if (v.getWidth() <= 0 || v.getHeight() <= 0) return;
                Path path = new Path();
                // Top left, top right, bottom right, bottom left; x and y radius each.
                path.addRoundRect(new RectF(0, 0, v.getWidth(), v.getHeight()),
                        new float[] {0, 0, 0, 0, br, br, bl, bl}, Path.Direction.CW);
                outline.setConvexPath(path);
            }
        });
        view.setClipToOutline(true);
    }
}
