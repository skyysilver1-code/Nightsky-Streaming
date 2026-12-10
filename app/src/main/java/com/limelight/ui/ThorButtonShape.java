package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;

/** Shared button geometry, including the interior image mask. */
final class ThorButtonShape {
    private static final int[] GLASS_RESTING_SHADES = {0xff242424, 0xff131313, 0xff131313, 0xff202020};
    private static final int[] GLASS_PAD_FILL = {0xff0e0e0e};
    private static final int GLASS_RESTING_RIM = 0xff424242;

    private ThorButtonShape() { }

    static final class GlassRim extends GradientDrawable {
        private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF outline = new RectF();
        private final RectF inner = new RectF();
        private final Paint reflection = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glare;
        private final Shader[] edgeGlints;
        private Shader reflectedLight;
        private float glintLeft;
        private float glintRight;
        private final float density;
        private final float radius;
        private final int[] shades;
        private final int borderColor;

        GlassRim(Context context, float radius, int[] shades, int borderColor, boolean selected) {
            this.radius = radius;
            this.shades = shades;
            this.borderColor = borderColor;
            glare = selected ? new Paint(Paint.ANTI_ALIAS_FLAG) : null;
            edgeGlints = selected ? new Shader[3] : null;
            density = context.getResources().getDisplayMetrics().density;
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(1.35f * density);
            reflection.setStyle(Paint.Style.STROKE);
            reflection.setStrokeWidth(2.2f * density);
            glint.setStrokeWidth(density);
            setCornerRadius(radius);
            if (shades.length == 1) {
                setColor(shades[0]);
            } else {
                setOrientation(Orientation.TOP_BOTTOM);
                setColors(shades);
            }
        }

        @Override protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            float inset = rim.getStrokeWidth() / 2f;
            outline.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset);
            if (outline.isEmpty()) return;
            float highlightEnd = Math.min(.40f, (radius + 8 * density) / outline.height());
            float bottomStart = 1f - Math.min(.16f, 6 * density / outline.height());
            if (shades.length > 1) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    float edge = Math.min(.16f, radius / outline.height());
                    setColors(shades, new float[]{0f, edge, 1f - edge, 1f});
                }
                inner.set(outline);
                inner.inset(density, density);
                reflection.setShader(new LinearGradient(0, inner.top, 0, inner.bottom,
                        new int[]{0x24797979, 0x10696969, 0x00707070, 0x00707070, 0x1d757575},
                        new float[]{0f, highlightEnd * .48f, highlightEnd, bottomStart, 1f}, Shader.TileMode.CLAMP));
            }

            glintLeft = bounds.left + radius;
            glintRight = bounds.right - radius;
            if (edgeGlints == null && glintRight > glintLeft) {
                glint.setShader(new LinearGradient(glintLeft, 0, glintRight, 0,
                        new int[]{0x00c0c0c0, 0xffc0c0c0, 0xffc0c0c0, 0x00c0c0c0},
                        new float[]{0f, .21f, .79f, 1f}, Shader.TileMode.CLAMP));
            }
            if (edgeGlints != null) {
                float w = outline.width(), h = outline.height();
                edgeGlints[0] = ellipticalLight(outline.left + 2.5f * density, outline.top + 2.5f * density,
                        w * .57f, h * .62f, 0xffffffff);
                edgeGlints[1] = ellipticalLight(outline.right, outline.top + h * .51f,
                        3.8f * density, h * .32f, 0xf5ffffff);
                reflectedLight = ellipticalLight(outline.right, outline.bottom - h * .23f,
                        w * .38f, h * .58f, 0x59e4e8ed);
                edgeGlints[2] = ellipticalLight(outline.centerX(), outline.bottom,
                        w * .29f, 3.4f * density, 0xeeffffff);
            }
            rim.setShader(new LinearGradient(0, outline.top, 0, outline.bottom,
                    new int[]{0xff646464, 0xff555555, borderColor, borderColor, 0xff616161},
                    new float[]{0f, highlightEnd * .48f, highlightEnd, bottomStart, 1f}, Shader.TileMode.CLAMP));
        }

        private static Shader ellipticalLight(float x, float y, float width, float height, int peak) {
            int rgb = peak & 0x00ffffff;
            int halfAlpha = (peak >>> 24) / 2;
            RadialGradient light = new RadialGradient(0, 0, 1,
                    new int[]{peak, rgb | (halfAlpha << 24), rgb},
                    new float[]{0f, .38f, 1f}, Shader.TileMode.CLAMP);
            Matrix placement = new Matrix();
            placement.setScale(width, height);
            placement.postTranslate(x, y);
            light.setLocalMatrix(placement);
            return light;
        }

        @Override public ConstantState getConstantState() { return null; }

        @Override public void draw(Canvas canvas) {
            super.draw(canvas);
            if (outline.isEmpty()) return;
            if (!inner.isEmpty()) {
                reflection.setAlpha(getAlpha());
                reflection.setColorFilter(getColorFilter());
                float innerRadius = Math.max(0, radius - density);
                canvas.drawRoundRect(inner, innerRadius, innerRadius, reflection);
            }
            if (reflectedLight != null) {
                glare.setStyle(Paint.Style.FILL);
                glare.setShader(reflectedLight);
                glare.setColorFilter(getColorFilter());
                glare.setAlpha(getAlpha());
                canvas.drawRoundRect(outline, radius, radius, glare);
            }
            rim.setAlpha(getAlpha());
            rim.setColorFilter(getColorFilter());
            canvas.drawRoundRect(outline, radius, radius, rim);
            if (edgeGlints != null) {
                glare.setColorFilter(getColorFilter());
                glare.setStyle(Paint.Style.STROKE);
                for (Shader light : edgeGlints) {
                    glare.setShader(light);
                    glare.setStrokeWidth(3.2f * density);
                    glare.setAlpha(Math.round(getAlpha() * .36f));
                    canvas.drawRoundRect(outline, radius, radius, glare);
                    glare.setStrokeWidth(1.15f * density);
                    glare.setAlpha(getAlpha());
                    canvas.drawRoundRect(outline, radius, radius, glare);
                }
            } else if (glintRight > glintLeft) {
                float y = getBounds().top + glint.getStrokeWidth() / 2f;
                glint.setAlpha(getAlpha());
                glint.setColorFilter(getColorFilter());
                canvas.drawLine(glintLeft, y, glintRight, y, glint);
            }
        }
    }
    /** Flat face and straight edge highlights from the fullscreen mockup. */
    private static final class StudioGlassRim extends GradientDrawable {
        private final Paint highlight = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private final float radius;
        private final boolean pad;
        private final boolean active;

        StudioGlassRim(Context context, int fill, int line, float radius, boolean pad, boolean active) {
            this.density = context.getResources().getDisplayMetrics().density;
            this.radius = radius;
            this.pad = pad;
            this.active = active;
            setColor(fill);
            setCornerRadius(radius);
            setStroke(border(context), active ? 0xff626262 : line);
            highlight.setStrokeWidth(border(context));
        }

        @Override public ConstantState getConstantState() { return null; }

        @Override public void draw(Canvas canvas) {
            super.draw(canvas);
            Rect bounds = getBounds();
            float left = bounds.left + radius, right = bounds.right - radius;
            if (right <= left || bounds.height() < 2 * density) return;
            float inset = highlight.getStrokeWidth() / 2f;
            float top = bounds.top + inset;
            float bottom = bounds.bottom - inset;
            edge(canvas, left, top, right, top, pad ? 0xff696969 : active ? 0xffafafaf : 0xff747474);
            if (pad) return;
            edge(canvas, left, bottom, right, bottom, active ? 0xff838383 : 0xff595959);

            float sideTop = bounds.top + 4 * density;
            float sideBottom = Math.min(bounds.top + 8 * density, bottom);
            if (sideBottom <= sideTop) return;
            float sideInset = 2 * density;
            edge(canvas, bounds.left + sideInset, sideTop, bounds.left + sideInset, sideBottom, 0xff626262);
            edge(canvas, bounds.right - sideInset, sideTop, bounds.right - sideInset, sideBottom, 0xff626262);
        }

        private void edge(Canvas canvas, float x1, float y1, float x2, float y2, int color) {
            highlight.setColor(color);
            highlight.setAlpha(getAlpha());
            highlight.setColorFilter(getColorFilter());
            canvas.drawLine(x1, y1, x2, y2, highlight);
        }
    }

    static float radius(Context context) { return Math.round((ThorTheme.studioGlass(context) ? 5 : 9) * context.getResources().getDisplayMetrics().density); }
    static int border(Context context) { return Math.round(context.getResources().getDisplayMetrics().density); }
    static GradientDrawable glassTrackpad(Context context) {
        if (ThorTheme.classic(context)) return classicPad(context, 14);
        if (ThorTheme.studioGlass(context)) return studioGlassPad(context);
        return new GlassRim(context, 14 * context.getResources().getDisplayMetrics().density,
                GLASS_PAD_FILL, GLASS_RESTING_RIM, false);
    }

    static GradientDrawable glassScrollPad(Context context) {
        if (ThorTheme.classic(context)) return classicPad(context, 9);
        if (ThorTheme.studioGlass(context)) return studioGlassPad(context);
        return new GlassRim(context, radius(context), GLASS_PAD_FILL, GLASS_RESTING_RIM, false);
    }

    /** Obsidian pad with a thin light edge, as the 7.3.1 trackpad and scroll strip looked. */
    static GradientDrawable classicPad(Context context, float radiusDp) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xff14171e, 0xff0c0e13});
        shape.setCornerRadius(radiusDp * density);
        shape.setStroke(border(context), 0x33ffffff);
        return shape;
    }

    /** Obsidian key face: lit from above, thin light edge, ruby edge when pressed or selected. */
    static GradientDrawable classicButton(Context context, int fill, int line) {
        boolean pressed = fill == ThorTheme.pressed(context);
        boolean selected = line == ThorTheme.accent(context);
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                pressed ? new int[] {0xff2a2f3d, 0xff1c202b} : new int[] {0xff1a1d26, 0xff0f1218});
        shape.setCornerRadius(radius(context));
        shape.setStroke(border(context), pressed || selected ? ThorTheme.accent(context) : 0x40ffffff);
        return shape;
    }

    private static GradientDrawable studioGlassPad(Context context) {
        float radius = 8 * context.getResources().getDisplayMetrics().density;
        return new StudioGlassRim(context, 0xff0e0e0e, 0xff505050, radius, true, false);
    }

    static GradientDrawable drawable(Context context, int fill, int line) {
        return drawable(context, fill, line, true);
    }

    static StateListDrawable buttonStates(Context context, int fill, int line, int pressedLine) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},
                drawable(context, ThorTheme.pressed(context), pressedLine));
        states.addState(new int[]{}, drawable(context, fill, line));
        return states;
    }

    static GradientDrawable drawable(Context context, int fill, int line, boolean button) {
        if(ThorTheme.raised(context))return new ThorKeycapDrawable(context,0,fill==ThorTheme.pressed(context),line==ThorTheme.accent(context));
        if (ThorTheme.classic(context) && button
                && fill != ThorTheme.RUBY && fill != ThorTheme.RUBY_LO) return classicButton(context, fill, line);
        if (ThorTheme.studioGlass(context) && button) {
            boolean active = fill == ThorTheme.pressed(context) || line == ThorTheme.accent(context);
            return new StudioGlassRim(context, active ? ThorTheme.pressed(context) : fill,
                    ThorTheme.line(context), radius(context), false, active);
        }
        GradientDrawable shape = new GradientDrawable();
        if (ThorTheme.glass(context) && button) {
            boolean pressed = fill == ThorTheme.pressed(context);
            int[] shades = pressed
                    ? new int[]{0xff2e2e2e, 0xff1d1d1d, 0xff1d1d1d, 0xff2e2e2e}
                    : GLASS_RESTING_SHADES;
            boolean selected = line == ThorTheme.accent(context);
            int rimColor = selected ? line : GLASS_RESTING_RIM;
            return new GlassRim(context, radius(context), shades, rimColor, pressed || selected);
        } else if (ThorTheme.glass(context)) {
            shape.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
            boolean active = fill == ThorTheme.pressed(context);
            // A short reflection at the top makes the gray face look lit from above.
            int[] colors = active
                    ? new int[] {0xff4b4b4b, 0xff363636, 0xff303030, 0xff262626}
                    : new int[] {0xff3e3e3e, 0xff2c2c2c, 0xff252525, 0xff1e1e1e};
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                shape.setColors(colors, new float[] {0f, .10f, .60f, 1f});
            } else {
                shape.setColors(colors);
            }
        } else {
            shape.setColor(fill);
        }
        shape.setCornerRadius(radius(context));
        shape.setStroke(border(context), line);
        return shape;
    }
}
