package com.limelight.ui;

import android.content.Context;
import android.content.res.Resources;

import androidx.core.content.res.ResourcesCompat;

import java.util.HashMap;
import java.util.Map;

/** One glass recipe from the design tokens: {@code glass.<material>.<tier>.*}, or {@code day.glass.*} by day. */
final class GlassSpec {
    /** True for {@link GlassTier#SOLID}: High Contrast surfaces stay opaque to preserve their contrast floor. */
    final boolean solid;
    /** Nightsky classic look (Nightjar 7.3.1 values); GlassSurface skips the 7.8.0 inner highlight with it. */
    final boolean classic;
    final float blur;
    final float saturate;
    final float brightness;
    final int fill;
    final int sheenTop;
    final float sheenEnd;
    final int rimTop;
    final int rimMid;
    final int rimBottom;
    final float rimWidth;
    /** A dark outline day glass needs on a white canvas; 0 at night. */
    final int hairline;
    final int shadowColor;
    final float shadowY;
    final float shadowBlur;

    private static final Map<String, GlassSpec> CACHE = new HashMap<>();

    /** Main thread. Each recipe is read once per density. */
    static GlassSpec of(Context context, String material, GlassTier tier, boolean day) {
        Resources res = context.getResources();
        String tierName = tier.name().toLowerCase(java.util.Locale.ROOT);
        boolean solid = tier == GlassTier.SOLID;
        // Solid exists at night only: high contrast is always black.
        boolean dayTokens = day && !solid;
        return of(context, (dayTokens ? "nj_day_glass_" : "nj_glass_") + material + "_" + tierName + "_", dayTokens, solid);
    }

    /** For a test: overrides the stream-menu cross-window blur radius in pixels when non-null. */
    static Float menuWindowBlurForTest;

    /** The stream menu over a system blur of its own: that blur has no colour filter, so this recipe has its own fill. */
    static GlassSpec menuWindow(Context context) {
        return of(context, "nj_glass_menu_window_", false, false);
    }

    /** Cross-window blur radius in pixels for stream menus and dialogs; 0 skips opening a blur window. */
    static int menuWindowBlurPx(Context context) {
        return Math.round(menuWindowBlurForTest != null ? menuWindowBlurForTest : menuWindow(context).blur);
    }

    /** What stays up over a stream while it plays (statistics, keyboards): see-through, never over a blur. */
    static GlassSpec hud(Context context) {
        return of(context, "nj_glass_menu_hud_", false, false);
    }

    private static GlassSpec of(Context context, String prefix, boolean dayTokens, boolean solid) {
        Resources res = context.getResources();
        boolean classic = AppTheme.isClassicLook(context);
        String key = (classic ? "classic:" : "") + prefix + res.getDisplayMetrics().density;
        GlassSpec spec = CACHE.get(key);
        if (spec == null) {
            spec = new GlassSpec(res, context.getPackageName(), prefix, dayTokens, solid, classic);
            CACHE.put(key, spec);
        }
        return spec;
    }

    private GlassSpec(Resources res, String pkg, String prefix, boolean day, boolean solid, boolean classic) {
        this.solid = solid;
        this.classic = classic;
        blur = dimen(res, pkg, classic, prefix + "blur");
        saturate = number(res, pkg, classic, prefix + "saturate");
        brightness = number(res, pkg, classic, prefix + "brightness");
        fill = color(res, pkg, classic, prefix + "fill");
        sheenTop = color(res, pkg, classic, prefix + "sheen_top");
        sheenEnd = number(res, pkg, classic, prefix + "sheen_end");
        rimTop = color(res, pkg, classic, prefix + "rim_top");
        rimMid = color(res, pkg, classic, prefix + "rim_mid");
        rimBottom = color(res, pkg, classic, prefix + "rim_bottom");
        rimWidth = dimen(res, pkg, classic, prefix + "rim_width");
        hairline = day ? color(res, pkg, classic, prefix + "hairline") : 0;
        shadowColor = color(res, pkg, classic, prefix + "shadow_color");
        shadowY = dimen(res, pkg, classic, prefix + "shadow_y");
        shadowBlur = dimen(res, pkg, classic, prefix + "shadow_blur");
    }

    private static float dimen(Resources res, String pkg, boolean classic, String name) {
        return res.getDimension(id(res, pkg, classic, name, "dimen"));
    }

    private static int color(Resources res, String pkg, boolean classic, String name) {
        return ResourcesCompat.getColor(res, id(res, pkg, classic, name, "color"), null);
    }

    private static float number(Resources res, String pkg, boolean classic, String name) {
        return ResourcesCompat.getFloat(res, id(res, pkg, classic, name, "dimen"));
    }

    /** The classic look reads {@code nj_classic_glass_...} (colors_classic_look.xml) where 7.3.1 had another value than 7.8.0. */
    private static int id(Resources res, String pkg, boolean classic, String name, String type) {
        int id = classic && name.startsWith("nj_") ? res.getIdentifier("nj_classic_" + name.substring(3), type, pkg) : 0;
        if (id == 0) id = res.getIdentifier(name, type, pkg);
        if (id == 0) throw new Resources.NotFoundException(name);
        return id;
    }
}
