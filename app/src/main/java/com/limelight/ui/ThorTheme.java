package com.limelight.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.preference.PreferenceManager;

/** One palette for controls, settings and every inline editor. */
final class ThorTheme {
    static final int CLOCK_COLOR = 0xff838d99, TEXT = CLOCK_COLOR, DIM = CLOCK_COLOR, BLUE = 0xff6bafff;
    static final String PREF = "thor_controls_dark_theme";
    static final String MODE_PREF = "thor_controls_theme_v2";
    static final int GLASS = 6, STEALTH_DARKER = 7, STUDIO_GLASS = 8;
    /** Nightsky: the Nightjar 7.3.1 palette (obsidian, thin light edges, ruby accent) on flat panels. */
    static final int CLASSIC = 9;
    static final int RUBY = 0xffce1e49, RUBY_HI = 0xffdf2956, RUBY_LO = 0xffab153b;
    static final int RETIRED_AION = 3;
    private static final int STEALTH = 4, RETRO = 5;

    static int mode(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (!prefs.contains(MODE_PREF)) return prefs.getBoolean(PREF, false) ? 1 : 0;
        int stored = prefs.getInt(MODE_PREF, 0);
        return stored < 0 || stored > CLASSIC || stored == RETIRED_AION ? 0 : stored;
    }

    static void saveMode(Context context, int mode) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putInt(MODE_PREF, mode).putBoolean(PREF, mode == 1).apply();
    }

    static boolean raisedMode(int mode) { return mode == STEALTH || mode == RETRO || mode == STEALTH_DARKER; }
    static boolean raised(Context context) { return raisedMode(mode(context)); }
    static boolean retro(Context context) { return mode(context) == RETRO; }
    static boolean dark(Context context) { return mode(context) == 1; }
    static boolean glass(Context context) { return mode(context) == GLASS; }

    static boolean studioGlass(Context context) { return mode(context) == STUDIO_GLASS; }
    static boolean classic(Context context) { return mode(context) == CLASSIC; }
    static boolean flatGlass(Context context) { return glass(context) || studioGlass(context) || classic(context); }

    static int text(Context context) {
        return switch (mode(context)) {
            case RETRO -> 0xffd9cdb3;
            case STEALTH, STEALTH_DARKER -> 0xffb4b7ba;
            case GLASS, STUDIO_GLASS -> 0xffededed;
            case CLASSIC -> 0xfff5f7fa;
            default -> CLOCK_COLOR;
        };
    }

    static int accent(Context context) {
        return switch (mode(context)) {
            case RETRO -> 0xffd78b4c;
            case STEALTH, STEALTH_DARKER -> 0xff7fc7ef;
            case STUDIO_GLASS -> 0xffafafaf;
            case GLASS -> 0xff818a93;
            case CLASSIC -> RUBY;
            default -> BLUE;
        };
    }

    static int background(Context context) {
        return classic(context) ? 0xff090a0d : dark(context) ? 0xff02050b : Color.BLACK;
    }

    static int surface(Context context) {
        return classic(context) ? 0xff111319 : studioGlass(context) ? 0xff151515 : glass(context) ? 0xff272727 : mode(context) == 2 ? Color.BLACK : dark(context) ? 0xff0b1422 : 0xff0a0a0a;
    }

    static int line(Context context) {
        return classic(context) ? 0xff2a2e3a : studioGlass(context) ? 0xff434343 : glass(context) ? 0xff393939 : raised(context) ? (retro(context) ? 0xff756f64 : 0xff464a4e)
                : dark(context) ? 0xff22334b : 0xff282828;
    }

    static int pressed(Context context) {
        return classic(context) ? 0xff222632 : studioGlass(context) ? 0xff222222 : glass(context) ? 0xff323232 : raised(context) ? 0xff16191c
                : mode(context) == 2 ? Color.BLACK : dark(context) ? 0xff172a41 : 0xff20252c;
    }

    static Drawable backdrop(Context context) {
        return new ColorDrawable(background(context));
    }

    static Drawable header(Context context, int fallbackColor) {
        if (classic(context)) return new ColorDrawable(0xff090a0d);
        if (mode(context) == STEALTH_DARKER || studioGlass(context)) return new ColorDrawable(Color.BLACK);
        if (!glass(context)) return new ColorDrawable(fallbackColor);
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xff141414, Color.BLACK});
    }
}
