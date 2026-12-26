package com.limelight.peanuts;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Map;

import com.limelight.peanuts.touch.Colors;
import com.limelight.peanuts.touch.SkinZip;

/**
 * The on-screen controls' look, flat and bold: full fills without a white ring, a soft shadow that lifts them off a bright picture, bold labels, − and +
 * drawn as bars. A pressed button turns white with a dark label and sinks a little; the D-pad's pressed direction gets a white dot under its arrow (a
 * cross D-pad's arm turns white instead); a
 * stick's knob has light from above and turns white while held. Each control's fill comes from Colors (NONE: the dark default, more see-through than a
 * colour), its label white or dark by contrast. Opacity makes the fills more see-through; labels, arrows and the faint edge stay clear down to 40 %.
 * A skin (Skins, SkinZip) gives a control a picture instead: its own (label included), else the shared button / shoulder picture with the label drawn on
 * it; pressed, its _pressed picture, else the same one sunk a little and lit. What has no picture is drawn as above, in its colour.
 */
final class ControlsPainter {
    private static final int DARK_INK = Color.rgb(20, 20, 24);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG),
            bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final float dp;
    float opacity = 0.7f;
    /** The skin in use: its pictures by slot (SkinZip.SLOTS), or null for none */
    Map<String, Bitmap> skin;
    private final Paint pic = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    /** Nightsky: the gamepad's Theme (PadSkin, from BananaNative Enhanced) and its pictures; DEFAULT or no art: Peanuts' look (and its skin) */
    int theme = PadSkin.DEFAULT;
    PadSkinArt art;
    private final Paint themePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    boolean themed() { return theme != PadSkin.DEFAULT && art != null; }
    /** The pictures follow Opacity as the default fills do (a little stronger: the art is dark); fully solid from 80 % */
    private int themeAlpha() { return Math.round(255 * Math.max(0, Math.min(1, 1.25f * opacity))); }

    /** Draws a theme picture in the box w x h centred on (x, y); false when there is none (the caller draws the usual look) */
    private boolean themePicture(Canvas c, String path, float x, float y, float w, float h) {
        if (path == null) return false;
        Bitmap b = art.get(path, Math.round(Math.max(w, h)));
        if (b == null) return false;
        themePaint.setAlpha(themeAlpha());
        rect.set(x - w / 2, y - h / 2, x + w / 2, y + h / 2);
        c.drawBitmap(b, null, rect, themePaint);
        return true;
    }

    /** A quarter turn clockwise k times (up, right, down, left) */
    private static float[] turn(float px, float py, int k) {
        for (int t = 0; t < k; t++) { float q = px; px = -py; py = q; }
        return new float[] {px, py};
    }
    private static final LightingColorFilter LIT = new LightingColorFilter(0xFFFFFF, 0x3C3C3C);   // a pressed control without a picture of its own for it

    ControlsPainter(float dp) {
        this.dp = dp;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(dp);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        bar.setStyle(Paint.Style.STROKE);
        bar.setStrokeCap(Paint.Cap.ROUND);
        bar.setStrokeJoin(Paint.Join.ROUND);
    }

    // The default dark fill is see-through (56 % at the default opacity of 70 %), a colour stronger (88 %); labels and arrows fade only below 40 %
    private float fillA(int rgb) { return Math.min(1, (rgb == Colors.NONE ? 0.8f : 1.25f) * opacity); }
    private float clear() { return Math.min(1, opacity / 0.4f); }
    private static int argb(float a, int rgb) { return Color.argb(Math.round(255 * Math.max(0, Math.min(1, a))), rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255); }

    /** A fill with its shadow and the faint edge */
    private void base(int rgb, boolean held) {
        fill.setShader(null);
        fill.setColor(held ? argb(0.93f * clear(), 0xFFFFFF) : argb(fillA(rgb), rgb == Colors.NONE ? Colors.DARK : rgb));
        fill.setShadowLayer(2.5f * dp, 0, 1.5f * dp, argb(0.42f * Math.min(1, opacity / 0.7f), 0));
        edge.setColor(argb(0.22f * clear(), 0xFFFFFF));
    }

    private Bitmap pic(String slot) { return skin == null ? null : skin.get(slot); }

    /** A skin's picture fitted into w x h around (x, y), its proportions kept; lit: brighter (pressed, with no picture of its own for that) */
    private void picture(Canvas c, Bitmap b, float x, float y, float w, float h, boolean lit) {
        float s = Math.min(w / b.getWidth(), h / b.getHeight()), hw = b.getWidth() * s / 2, hh = b.getHeight() * s / 2;
        rect.set(x - hw, y - hh, x + hw, y + hh);
        pic.setAlpha(Math.round(255 * Math.min(1, 1.25f * opacity)));   // as a colour's fill
        pic.setColorFilter(lit ? LIT : null);
        c.drawBitmap(b, null, rect, pic);
    }

    /** A button's picture from the skin when it has one: its own (true: nothing more to draw), else the shared one as its fill (false: the label goes on it); null: none */
    private Boolean skinned(Canvas c, String id, float x, float y, float r, float tall, boolean held) {
        boolean shoulder = tall > 0;
        Bitmap own = pic(id), shared = own == null ? pic(shoulder ? "shoulder" : "button") : null;
        if (own == null && shared == null) return null;
        Bitmap down = held ? pic(id + "_pressed") : null;
        if (down == null && held && own == null) down = pic((shoulder ? "shoulder" : "button") + "_pressed");
        if (held && down == null) r *= 0.94f;   // sinks a little, as without a skin
        picture(c, down != null ? down : own != null ? own : shared, x, y, 2 * r, shoulder ? 2 * tall * r : 2 * r, held && down == null);
        return own != null;
    }

    private int inkFor(int rgb, boolean held) { return held || Colors.darkInk(rgb) ? argb(0.95f * clear(), DARK_INK) : argb(0.95f * clear(), 0xFFFFFF); }

    /** A round button, or a shoulder's (2r wide, 2 tall r high: Nightsky's are twice as high as Peanuts', TouchControls.SHOULDER_TALL); id the control's (its skin picture), rgb its fill (Colors.fill) */
    void button(Canvas c, String id, float x, float y, float r, String label, float tall, boolean held, int rgb) {
        boolean shoulder = tall > 0;
        if (themed()) {   // a theme's picture: 2r wide, as high as its shape; its pressed picture glows instead of sinking
            float a = PadSkin.aspect(theme, id), w = (a > 2 ? 3f : 2f) * r;   // Select / Start: wider than their round touch area, so the words stay readable
            if (themePicture(c, PadSkin.button(theme, id, held), x, y, w, shoulder ? 2 * tall * r : w / a)) return;
        }
        Boolean own = skinned(c, id, x, y, r, tall, held);
        if (own != null) { if (!own) label(c, x, y, held ? r * 0.94f : r, label, shoulder, held, rgb); return; }
        if (held) r *= 0.94f;   // a pressed button sinks a little
        base(rgb, held);
        if (shoulder) {
            float hh = r * tall, round = Math.min(hh, r * 0.62f);
            rect.set(x - r, y - hh, x + r, y + hh);
            c.drawRoundRect(rect, round, round, fill);
            c.drawRoundRect(rect, round, round, edge);
        } else {
            c.drawCircle(x, y, r, fill);
            c.drawCircle(x, y, r, edge);
        }
        label(c, x, y, r, label, shoulder, held, rgb);
    }

    /** A button's label, or − and + drawn as bars */
    private void label(Canvas c, float x, float y, float r, String label, boolean shoulder, boolean held, int rgb) {
        float th = shoulder ? r * 0.62f : r * (label.length() > 1 ? 0.56f : 0.82f);
        int col = inkFor(rgb, held);
        if (label.equals("−") || label.equals("+")) {   // drawn, not a font glyph, so it stays sharp when small
            float l = (shoulder ? r * 0.62f : r) * 0.40f;
            bar.setColor(col);
            bar.setStrokeWidth(Math.max(2.6f, 0.16f * r));
            c.drawLine(x - l, y, x + l, y, bar);
            if (label.equals("+")) c.drawLine(x, y - l, x, y + l, bar);
            return;
        }
        if (glyph(c, x, y, r, label, col)) return;
        ink.setColor(col);
        ink.setTextSize(th);
        c.drawText(label, x, y - (ink.descent() + ink.ascent()) / 2, ink);
    }

    // ---- Nightsky's wheel page ----

    private final Paint wheelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wheelLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wheelPath = new Path();

    private int a(int alpha) { return Math.round(alpha * Math.max(0.1f, Math.min(1f, opacity * 1.25f))); }

    /**
     * A steering wheel of radius r at (x, y), turned turnDeg degrees (right positive): a dark leather rim with an orange
     * mark at the top and stitching inside it, three spokes and a hub; the rim takes rgb's tint when the layout has a colour.
     */
    void wheel(Canvas c, float x, float y, float r, float turnDeg, int rgb) {
        c.save();
        c.rotate(turnDeg, x, y);
        if (racePicture(c, PadSkin.WHEEL, x, y, 2 * r * 796 / 788, 2 * r * 796 / 788)) { c.restore(); return; }   // else drawn, below
        float rim = r * 0.17f, ring = r - rim / 2;
        wheelPaint.setStyle(Paint.Style.FILL);
        wheelPaint.setShader(null);
        // shadow
        wheelPaint.setColor(Color.argb(a(90), 0, 0, 0));
        c.drawCircle(x, y + r * 0.04f, r * 1.02f, wheelPaint);
        // spokes: left, right and down, with holes
        wheelLine.setStyle(Paint.Style.STROKE);
        wheelLine.setStrokeCap(Paint.Cap.ROUND);
        wheelLine.setStrokeWidth(r * 0.2f);
        wheelLine.setColor(Color.argb(a(255), 0x2A, 0x2C, 0x30));
        c.drawLine(x - ring, y + r * 0.04f, x, y, wheelLine);
        c.drawLine(x + ring, y + r * 0.04f, x, y, wheelLine);
        c.drawLine(x, y + ring, x, y, wheelLine);
        wheelPaint.setColor(Color.argb(a(255), 0x0E, 0x0F, 0x11));
        for (float k : new float[] {0.45f, 0.62f}) {
            c.drawCircle(x - ring * k, y + r * 0.02f, r * 0.045f, wheelPaint);
            c.drawCircle(x + ring * k, y + r * 0.02f, r * 0.045f, wheelPaint);
            c.drawCircle(x, y + ring * k, r * 0.045f, wheelPaint);
        }
        // rim: leather, lighter at its top edge
        wheelLine.setStrokeCap(Paint.Cap.BUTT);
        wheelLine.setStrokeWidth(rim);
        int leather = Color.rgb(0x1C, 0x1D, 0x20);
        if (Color.alpha(rgb) != 0 && rgb != 0 && (rgb & 0xFFFFFF) != 0) leather = blend(leather, rgb, 0.18f);
        wheelLine.setShader(new android.graphics.LinearGradient(x, y - r, x, y + r,
                Color.argb(a(255), Math.min(255, Color.red(leather) + 40), Math.min(255, Color.green(leather) + 40), Math.min(255, Color.blue(leather) + 40)),
                Color.argb(a(255), Color.red(leather), Color.green(leather), Color.blue(leather)), android.graphics.Shader.TileMode.CLAMP));
        c.drawCircle(x, y, ring, wheelLine);
        wheelLine.setShader(null);
        // stitching just inside the rim
        wheelLine.setStrokeWidth(Math.max(1f, r * 0.012f));
        wheelLine.setColor(Color.argb(a(170), 0xE0, 0x6A, 0x1E));
        wheelLine.setPathEffect(new android.graphics.DashPathEffect(new float[] {r * 0.035f, r * 0.025f}, 0));
        c.drawCircle(x, y, ring - rim * 0.42f, wheelLine);
        wheelLine.setPathEffect(null);
        // the top mark
        wheelLine.setStrokeWidth(rim * 1.02f);
        wheelLine.setColor(Color.argb(a(255), 0xF0, 0x6E, 0x1A));
        rect.set(x - ring, y - ring, x + ring, y + ring);
        c.drawArc(rect, -95, 10, false, wheelLine);
        // hub
        wheelPaint.setShader(new android.graphics.RadialGradient(x, y - r * 0.06f, r * 0.3f, Color.argb(a(255), 0x4A, 0x4C, 0x52),
                Color.argb(a(255), 0x16, 0x17, 0x1A), android.graphics.Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r * 0.27f, wheelPaint);
        wheelPaint.setShader(null);
        wheelLine.setStrokeWidth(Math.max(1f, r * 0.02f));
        wheelLine.setColor(Color.argb(a(140), 0x8A, 0x8C, 0x92));
        c.drawCircle(x, y, r * 0.27f, wheelLine);
        wheelPaint.setColor(Color.argb(a(200), 0x6A, 0x6C, 0x72));
        for (int k = 0; k < 5; k++) {
            double t = Math.toRadians(-90 + 72 * k);
            c.drawCircle(x + (float) Math.cos(t) * r * 0.2f, y + (float) Math.sin(t) * r * 0.2f, r * 0.022f, wheelPaint);
        }
        c.restore();
    }

    /**
     * A pedal of half width r and half height PEDAL_H r at (x, y), pressed value (0..1): a dark track with ticks, the fill up
     * to the value (orange for the gas, light grey for the brake), a ribbed cap at the value, the percent and its name below.
     */
    void pedal(Canvas c, float x, float y, float r, float value, boolean gas, int rgb) {
        if (racePicture(c, PadSkin.pedalTrack(gas), x, y, 2 * r, 2 * r * PadInput.PEDAL_H)) {
            float at = y + r * PadInput.PEDAL_TRAVEL * (1 - 2 * value), cw = 2 * r * 177 / 218;
            racePicture(c, PadSkin.pedalCap(gas), x, at, cw, cw * 144 / 177);
            pedalText(c, x, y, r, value, gas);
            return;
        }
        float hw = r, hh = r * PadInput.PEDAL_H, cr = r * 0.32f;
        RectF track = new RectF(x - hw, y - hh, x + hw, y + hh);
        wheelPaint.setShader(null);
        wheelPaint.setStyle(Paint.Style.FILL);
        wheelPaint.setColor(Color.argb(a(235), 0x15, 0x16, 0x19));
        c.drawRoundRect(track, cr, cr, wheelPaint);
        wheelLine.setStyle(Paint.Style.STROKE);
        wheelLine.setShader(null);
        wheelLine.setStrokeWidth(Math.max(1f, r * 0.05f));
        wheelLine.setColor(Color.argb(a(170), 0x4A, 0x4C, 0x52));
        c.drawRoundRect(track, cr, cr, wheelLine);
        // ticks
        wheelLine.setStrokeWidth(Math.max(1f, r * 0.04f));
        wheelLine.setColor(Color.argb(a(110), 0x8A, 0x8C, 0x92));
        for (int k = 1; k < 10; k++) {
            float ty = y + hh - 2 * hh * k / 10f, len = k == 5 ? r * 0.45f : r * 0.22f;
            c.drawLine(x - len / 2, ty, x + len / 2, ty, wheelLine);
        }
        int tint = gas ? Color.rgb(0xF0, 0x6E, 0x1A) : Color.rgb(0xC8, 0xCB, 0xD0);
        if ((rgb & 0xFFFFFF) != 0 && !gas) tint = blend(tint, rgb, 0.25f);
        // the fill up to the value
        float top = y + hh - 2 * hh * value;
        if (value > 0) {
            wheelPaint.setColor(Color.argb(a(gas ? 120 : 90), Color.red(tint), Color.green(tint), Color.blue(tint)));
            c.save();
            c.clipRect(x - hw, top, x + hw, y + hh);
            c.drawRoundRect(track, cr, cr, wheelPaint);
            c.restore();
        }
        // the cap: ribbed, at the value (resting at the bottom)
        float capH = r * 0.62f, capY = Math.max(y - hh + capH / 2 + r * 0.06f, Math.min(y + hh - capH / 2 - r * 0.06f, top));
        RectF cap = new RectF(x - hw + r * 0.1f, capY - capH / 2, x + hw - r * 0.1f, capY + capH / 2);
        wheelPaint.setColor(Color.argb(a(255), Color.red(tint), Color.green(tint), Color.blue(tint)));
        c.drawRoundRect(cap, r * 0.12f, r * 0.12f, wheelPaint);
        wheelLine.setStrokeWidth(Math.max(1f, r * 0.035f));
        wheelLine.setColor(Color.argb(a(120), 0, 0, 0));
        for (int k = 1; k < 5; k++) {
            float ly = cap.top + cap.height() * k / 5f;
            c.drawLine(cap.left + r * 0.08f, ly, cap.right - r * 0.08f, ly, wheelLine);
        }
        pedalText(c, x, y, r, value, gas);
    }

    /** Cruise: a speedometer on a round button, green while it holds the gas, with its name under it and how much gas it holds */
    void cruise(Canvas c, float x, float y, float r, boolean on, float gas, int rgb) {
        int tint = on ? 0x1FA65A : rgb;
        base(tint, false);
        if (on) fill.setColor(argb(clear(), tint));
        c.drawCircle(x, y, r, fill);
        c.drawCircle(x, y, r, edge);
        int col = inkFor(tint, false);
        bar.setColor(col);
        bar.setStrokeWidth(Math.max(2f, 0.1f * r));
        float k = r * 0.52f, cy = y + r * 0.12f;
        rect.set(x - k, cy - k, x + k, cy + k);
        c.drawArc(rect, 150, 240, false, bar);
        double at = Math.toRadians(150 + 240 * (on ? Math.max(0, Math.min(1, gas)) : 0.5f));
        c.drawLine(x, cy, x + (float) Math.cos(at) * k * 0.62f, cy + (float) Math.sin(at) * k * 0.62f, bar);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        ink.setTextSize(r * 0.44f);
        ink.setColor(Color.argb(a(230), 0xE6, 0xE8, 0xEC));
        c.drawText(on ? "CRUISE " + Math.round(gas * 100) + "%" : "CRUISE", x, y + r * 1.5f, ink);
    }

    /** How far the pedal is pressed and its name, under it */
    private void pedalText(Canvas c, float x, float y, float r, float value, boolean gas) {
        float hh = r * PadInput.PEDAL_H;
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        ink.setTextSize(r * 0.42f);
        ink.setColor(Color.argb(a(230), 0xE6, 0xE8, 0xEC));
        c.drawText(gas ? "GAS" : "BRAKE", x, y + hh + r * 0.52f, ink);
        ink.setTextSize(r * 0.36f);
        ink.setColor(Color.argb(a(170), 0xE6, 0xE8, 0xEC));
        c.drawText(Math.round(value * 100) + "%", x, y + hh + r * 0.98f, ink);
    }

    /** The wheel page's own pictures (the user's Racing-Controls), whatever the theme; they follow the opacity as a theme's do */
    private boolean racePicture(Canvas c, String path, float x, float y, float w, float h) { return art != null && themePicture(c, path, x, y, w, h); }

    private static int blend(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    /**
     * Nightsky: Menu (Options) as three bars, View (Create) as two overlapping squares, and PlayStation's Cross, Circle,
     * Triangle and Square, drawn as − and + are; false for a label that is text
     */
    private boolean glyph(Canvas c, float x, float y, float r, String label, int col) {
        float l = r * 0.40f, w = Math.max(2.4f, 0.14f * r);
        bar.setColor(col);
        bar.setStrokeWidth(w);
        android.graphics.Paint.Style was = bar.getStyle();
        switch (label) {
            case "☰":
                for (int k = -1; k <= 1; k++) c.drawLine(x - l, y + k * l * 0.62f, x + l, y + k * l * 0.62f, bar);
                return true;
            case "⧉": {
                float s = l * 1.15f, o = l * 0.32f;
                bar.setStyle(Paint.Style.STROKE);
                c.drawRect(x - s / 2 - o, y - s / 2 - o, x + s / 2 - o, y + s / 2 - o, bar);
                c.drawRect(x - s / 2 + o, y - s / 2 + o, x + s / 2 + o, y + s / 2 + o, bar);
                bar.setStyle(was);
                return true;
            }
            case "✕":
                l *= 1.05f;
                c.drawLine(x - l, y - l, x + l, y + l, bar);
                c.drawLine(x - l, y + l, x + l, y - l, bar);
                return true;
            case "○":
                bar.setStyle(Paint.Style.STROKE);
                c.drawCircle(x, y, l * 1.15f, bar);
                bar.setStyle(was);
                return true;
            case "□":
                bar.setStyle(Paint.Style.STROKE);
                c.drawRect(x - l, y - l, x + l, y + l, bar);
                bar.setStyle(was);
                return true;
            case "△": {
                Path t = new Path();
                float h = l * 1.25f;
                t.moveTo(x, y - h); t.lineTo(x + h * 0.98f, y + h * 0.62f); t.lineTo(x - h * 0.98f, y + h * 0.62f); t.close();
                bar.setStyle(Paint.Style.STROKE);
                bar.setStrokeJoin(Paint.Join.ROUND);
                c.drawPath(t, bar);
                bar.setStyle(was);
                return true;
            }
            default:
                return false;
        }
    }

    /** A skin's D-pad of four arrows (SkinZip.ARROWS), each in its arm and brighter while pressed; false when the skin has none */
    private boolean arrows(Canvas c, float x, float y, float r, boolean[] held) {
        boolean any = false;
        for (int k = 0; k < 4; k++) {
            Bitmap a = pic(SkinZip.ARROWS.get(k));
            if (a == null) continue;
            float[] o = rot(0, -r * 0.62f, k);
            picture(c, a, x + o[0], y + o[1], r * 0.76f, r * 0.76f, held[k]);
            any = true;
        }
        return any;
    }

    /** The D-pad: a disc with four bold arrows, or (cross) a "+" of four arms reaching r, an arrow in each; held: up, right, down, left as pressed now (a
     *  diagonal lights two). A skin's pictures go before either */
    void dpad(Canvas c, float x, float y, float r, boolean[] held, int rgb, boolean cross) {
        if (themed()) {
            if (cross) {   // the whole cross, one picture per state (diagonals included)
                if (themePicture(c, PadSkin.dpadFull(held[0], held[1], held[2], held[3]), x, y, 2 * r, 2 * r)) return;
            } else {       // four separate arms around the middle
                float s = PadSkin.ARM * r, m = PadSkin.ARM_AT * r;
                boolean all = true;
                for (int k = 0; k < 4 && all; k++) all = art.get(PadSkin.dpadArm(k, held[k]), Math.round(s)) != null;
                if (all) {
                    for (int k = 0; k < 4; k++) { float[] o = turn(0, -m, k); themePicture(c, PadSkin.dpadArm(k, held[k]), x + o[0], y + o[1], s, s); }
                    return;
                }
            }
        }
        Bitmap pad = pic("dpad");
        if (pad == null && arrows(c, x, y, r, held)) return;
        if (pad != null) {   // a skin's D-pad, and over it each pressed direction's picture (or the white dot)
            picture(c, pad, x, y, 2 * r, 2 * r, false);
            for (int k = 0; k < 4; k++) {
                if (!held[k]) continue;
                Bitmap d = pic(SkinZip.DPAD.get(k + 1));
                if (d != null) { picture(c, d, x, y, 2 * r, 2 * r, false); continue; }
                float[] o = rot(0, -r * 0.58f, k);
                fill.setShader(null); fill.clearShadowLayer();
                fill.setColor(argb(0.6f * clear(), 0xFFFFFF));
                c.drawCircle(x + o[0], y + o[1], r * 0.24f, fill);
            }
            return;
        }
        if (cross) { cross(c, x, y, r, held, rgb); return; }
        base(rgb, false);
        c.drawCircle(x, y, r, fill);
        c.drawCircle(x, y, r, edge);
        float s = r * 0.17f, m = r * 0.58f;
        bar.setStrokeWidth(Math.max(2.6f, r * 0.1f));
        fill.setShadowLayer(0, 0, 0, 0);
        for (int k = 0; k < 4; k++) {
            if (held[k]) {   // a white dot under the pressed direction's arrow
                float[] o = rot(0, -m, k);
                fill.setColor(argb(0.93f * clear(), 0xFFFFFF));
                c.drawCircle(x + o[0], y + o[1], r * 0.24f, fill);
            }
            float[] a = rot(-s, -m + s * 0.5f, k), b = rot(0, -m - s * 0.5f, k), d = rot(s, -m + s * 0.5f, k);
            path.reset();
            path.moveTo(x + a[0], y + a[1]); path.lineTo(x + b[0], y + b[1]); path.lineTo(x + d[0], y + d[1]);
            bar.setColor(held[k] ? argb(0.95f * clear(), DARK_INK) : inkFor(rgb, false));
            c.drawPath(path, bar);
        }
    }

    private final Path arm = new Path();

    /** The cross D-pad: two rounded bars 0.72r wide and 2r long as one shape, its fill and edge as a button's; a pressed arm white with a dark arrow */
    private void cross(Canvas c, float x, float y, float r, boolean[] held, int rgb) {
        float a = r * 0.36f, k = r * 0.14f;
        path.reset(); arm.reset();
        rect.set(x - a, y - r, x + a, y + r); path.addRoundRect(rect, k, k, Path.Direction.CW);
        rect.set(x - r, y - a, x + r, y + a); arm.addRoundRect(rect, k, k, Path.Direction.CW);
        path.op(arm, Path.Op.UNION);
        base(rgb, false);
        c.drawPath(path, fill);
        c.drawPath(path, edge);
        fill.setShadowLayer(0, 0, 0, 0);
        float s = r * 0.15f, m = r * 0.64f;
        bar.setStrokeWidth(Math.max(2.6f, r * 0.09f));
        for (int d = 0; d < 4; d++) {
            if (held[d]) {   // the arm from past the middle to its end, white
                float[] p = rot(-a, -r, d), q = rot(a, -a * 0.9f, d);
                rect.set(x + Math.min(p[0], q[0]), y + Math.min(p[1], q[1]), x + Math.max(p[0], q[0]), y + Math.max(p[1], q[1]));
                fill.setColor(argb(0.93f * clear(), 0xFFFFFF));
                c.drawRoundRect(rect, k, k, fill);
            }
            float[] p = rot(-s, -m + s * 0.5f, d), b = rot(0, -m - s * 0.5f, d), q = rot(s, -m + s * 0.5f, d);
            arm.reset();
            arm.moveTo(x + p[0], y + p[1]); arm.lineTo(x + b[0], y + b[1]); arm.lineTo(x + q[0], y + q[1]);
            bar.setColor(held[d] ? argb(0.95f * clear(), DARK_INK) : inkFor(rgb, false));
            c.drawPath(arm, bar);
        }
    }

    /** A quarter turn clockwise k times (up, right, down, left) */
    private static float[] rot(float px, float py, int k) {
        for (int t = 0; t < k; t++) { float q = px; px = -py; py = q; }
        return new float[] {px, py};
    }

    /** A stick: its base and a large knob with light from above, moved by (sx, sy) of -1..1 (up positive), white while held.
     *  Nightsky: range, its input radius (1: as Peanuts): the knob goes that much further (or less far). The knob stays in the view (w x h) */
    void stick(Canvas c, String id, float x, float y, float r, float sx, float sy, int rgb, float range, int w, int h) {
        boolean held = sx != 0 || sy != 0, pictures = themed() && art.get(PadSkin.stickBase(), Math.round(2 * r)) != null
                && art.get(PadSkin.stickCap(held), Math.round(2 * r * PadSkin.CAP)) != null;
        float half = r * (pictures ? PadSkin.CAP : 0.52f), far = knobTravel(pictures, r, range);
        float kx = inside(x + sx * far, half, w), ky = inside(y - sy * far, half, h);
        if (pictures) {
            themePicture(c, PadSkin.stickBase(), x, y, 2 * r, 2 * r);
            float k = 2 * r * PadSkin.CAP;
            themePicture(c, PadSkin.stickCap(held), kx, ky, k, k);
            return;
        }
        Bitmap ring = or(pic(id + "_base"), pic("stick_base")), knob = or(pic(id + "_knob"), pic("stick_knob"));
        float kr = half, a = 0.95f * clear();
        if (ring != null) picture(c, ring, x, y, 2 * r, 2 * r, false);
        else {
            base(rgb, false);
            fill.setColor(argb(fillA(rgb) * 0.7f, rgb == Colors.NONE ? Colors.DARK : rgb));
            c.drawCircle(x, y, r, fill);
            c.drawCircle(x, y, r, edge);
        }
        if (knob != null) {
            Bitmap down = held ? or(pic(id + "_knob_pressed"), pic("stick_knob_pressed")) : null;
            picture(c, down != null ? down : knob, kx, ky, 2 * kr, 2 * kr, held && down == null);
            return;
        }
        if (ring != null) base(rgb, false);   // the knob drawn as without a skin
        int top, bottom;
        if (held) { top = 0xFFFFFF; bottom = 0xCFCFD6; }
        else if (rgb == Colors.NONE) { top = 0x55555E; bottom = 0x232329; }
        else { top = mix(rgb, 0xFFFFFF, 0.25f); bottom = mix(rgb, 0, 0.15f); }
        fill.setShader(new RadialGradient(kx, ky - kr * 0.36f, kr * 1.4f, argb(a, top), argb(a, bottom), Shader.TileMode.CLAMP));
        c.drawCircle(kx, ky, kr, fill);
        fill.setShader(null);
        fill.setShadowLayer(0, 0, 0, 0);
        c.drawCircle(kx, ky, kr, edge);
    }

    /** How far the knob's centre goes at full tilt: its look's own travel, and what a larger input radius adds to the finger's way (all of it) */
    static float knobTravel(boolean pictures, float r, float range) {
        float own = pictures ? PadSkin.TRAVEL : 0.5f;
        return r * (range <= 1 ? own * range : own + PadInput.STICK_FULL * (range - 1));
    }

    /** v, moved so that half to each side of it is within 0..length (where that fits) */
    static float inside(float v, float half, int length) { return length < 2 * half ? v : Math.max(half, Math.min(length - half, v)); }

    private static Bitmap or(Bitmap a, Bitmap b) { return a != null ? a : b; }

    private static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t), g = Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t),
                bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    /** Home (a house) or Capture (a rounded square with a dot): a round button of the same look, the sign drawn in its label's colour */
    void icon(Canvas c, float x, float y, float r, boolean home, boolean held, int rgb) {
        if (themed() && themePicture(c, PadSkin.icon(theme, home, held), x, y, 2 * r, 2 * r)) return;
        Boolean own = skinned(c, home ? "home" : "capture", x, y, r, 0, held);
        if (held) r *= 0.94f;
        if (Boolean.TRUE.equals(own)) return;
        if (own == null) {
            base(rgb, held);
            c.drawCircle(x, y, r, fill);
            c.drawCircle(x, y, r, edge);
        }
        int col = inkFor(rgb, held);
        bar.setColor(col);
        bar.setStrokeWidth(Math.max(2f, 0.12f * r));
        float k = r * 0.46f;
        if (home) {
            path.reset();
            path.moveTo(x - k, y - k * 0.05f); path.lineTo(x, y - k); path.lineTo(x + k, y - k * 0.05f);   // the roof
            path.moveTo(x - k * 0.7f, y - k * 0.3f); path.lineTo(x - k * 0.7f, y + k * 0.8f); path.lineTo(x + k * 0.7f, y + k * 0.8f); path.lineTo(x + k * 0.7f, y - k * 0.3f);
            c.drawPath(path, bar);
        } else {
            rect.set(x - k, y - k, x + k, y + k);
            c.drawRoundRect(rect, k * 0.35f, k * 0.35f, bar);
            fill.setShader(null);
            fill.clearShadowLayer();
            fill.setColor(col);
            c.drawCircle(x, y, k * 0.42f, fill);
        }
    }

    /** The show / hide button: the same look, quieter; on: the controls are shown (a pad outline), off: hidden (struck through) */
    void toggle(Canvas c, float x, float y, float r, boolean on) {
        float t = on ? 1f : 0.7f;
        fill.setShader(null);
        fill.setShadowLayer(0, 0, 0, 0);
        fill.setColor(argb(0.38f * t, Colors.DARK));
        c.drawCircle(x, y, r, fill);
        edge.setColor(argb(0.22f * t, 0xFFFFFF));
        c.drawCircle(x, y, r, edge);
        bar.setColor(argb(0.75f * t, 0xFFFFFF));
        bar.setStrokeWidth(Math.max(1.5f, 1.4f * dp));
        rect.set(x - r * 0.55f, y - r * 0.28f, x + r * 0.55f, y + r * 0.32f);
        c.drawRoundRect(rect, r * 0.28f, r * 0.28f, bar);
        if (!on) c.drawLine(x - r * 0.6f, y + r * 0.6f, x + r * 0.6f, y - r * 0.6f, bar);
    }
}
