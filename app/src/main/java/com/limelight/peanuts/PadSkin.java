// SPDX-License-Identifier: GPL-3.0-only
package com.limelight.peanuts;

/*
 * From the user's BananaNative Enhanced (github.com/skyysilver1-code/BananaNative-Enhanced, GPL-3.0), its button styles for
 * the same on-screen controls. Nightsky: the styles are the gamepad's Theme (Gamepad settings), and Switch 2 also has its
 * Home and Capture pictures.
 */
/**
 * The on-screen controls' picture styles (Settings › On-screen controls look › Button style): the default vector look, or the pictures in assets/padskin/.
 * Pure Java (which picture a control shows), so PadSkinJvmTest checks the mapping and that every picture it names is in the APK's assets.
 *
 * The face buttons follow their position, as a physical Xbox or PlayStation pad does on a Switch game: the right button (the game's A) shows Xbox B / Circle,
 * the bottom one (B) Xbox A / Cross, the top one (X) Xbox Y / Triangle, the left one (Y) Xbox X / Square. − and + show Back and Start (Select and Start).
 * Switch 2 (graphite) shows each button's own letter. Every style shares the D-pad and stick pictures (dpad/, dpad_full/, stick/).
 */
public final class PadSkin {
    private PadSkin() {}

    public static final int DEFAULT = 0, XBOX = 1, XBOX_CLASSIC = 2, PLAYSTATION = 3, SWITCH2 = 4, COUNT = 5;
    /** Nightsky: the names the Theme choice shows, in the order above */
    public static final String[] NAMES = {"Default", "Xbox", "Xbox Classic", "PlayStation", "Switch 2 Graphite"};
    static final String DIR = "padskin/";

    /** A stored value, or the default for one this build does not know */
    /** Nightsky: the wheel page's pictures: the steering wheel, and each pedal's track and the cap that slides on it */
    static final String WHEEL = "padskin/race/wheel.png";
    static String pedalTrack(boolean gas) { return "padskin/race/track_" + (gas ? "gas" : "brake") + ".png"; }
    static String pedalCap(boolean gas) { return "padskin/race/cap_" + (gas ? "gas" : "brake") + ".png"; }

    public static int style(int v) { return v >= 0 && v < COUNT ? v : DEFAULT; }

    private static String pick(String folder, String name, boolean pressed) { return DIR + folder + "/" + name + (pressed ? "_pressed" : "") + ".png"; }

    /** The picture of a button (TouchControls.controlKey: a, b, x, y, l, r, zl, zr, l3, r3, minus, plus), or null: drawn as the default look */
    static String button(int style, String key, boolean pressed) {
        switch (style(style)) {
            case XBOX:
            case XBOX_CLASSIC: {
                if (style == XBOX_CLASSIC && (key.equals("minus") || key.equals("plus")))
                    return pick("xbox_classic", key.equals("minus") ? "back" : "start", pressed);
                String n = xbox(key);
                return n == null ? null : pick("xbox", n, pressed);
            }
            case PLAYSTATION: {
                String n = playstation(key);
                return n == null ? null : pick("playstation", n, pressed);
            }
            case SWITCH2:
                return SWITCH2_KEYS.contains(key) ? pick("switch2", key, pressed) : null;
            default:
                return null;
        }
    }

    private static final java.util.List<String> SWITCH2_KEYS = java.util.Arrays.asList("a", "b", "x", "y", "l", "r", "zl", "zr", "l3", "r3", "minus", "plus");

    /** Nightsky: Home's or Capture's picture (Switch 2 has them), or null: Peanuts' drawn icon */
    static String icon(int style, boolean home, boolean pressed) {
        return style(style) == SWITCH2 ? pick("switch2", home ? "home" : "capture", pressed) : null;
    }

    private static String xbox(String key) {
        switch (key) {
            case "a": return "b";
            case "b": return "a";
            case "x": return "y";
            case "y": return "x";
            case "l": return "lb";
            case "r": return "rb";
            case "zl": return "lt";
            case "zr": return "rt";
            case "l3": return "l3";
            case "r3": return "r3";
            case "minus": return "back";
            case "plus": return "start";
            default: return null;
        }
    }

    private static String playstation(String key) {
        switch (key) {
            case "a": return "circle";
            case "b": return "cross";
            case "x": return "triangle";
            case "y": return "square";
            case "l": return "l1";
            case "r": return "r1";
            case "zl": return "l2";
            case "zr": return "r2";
            case "l3": return "l3";
            case "r3": return "r3";
            case "minus": return "select";
            case "plus": return "start";
            default: return null;
        }
    }

    /** Width over height of a button's picture: shoulders 2, PlayStation's Select / Start 2.5, the rest round (1) */
    static float aspect(int style, String key) {
        if (style(style) == DEFAULT) return 1f;
        if (key.equals("l") || key.equals("r") || key.equals("zl") || key.equals("zr")) return 2f;
        if (style == PLAYSTATION && (key.equals("minus") || key.equals("plus"))) return 2.5f;
        return 1f;
    }

    private static final String[] DIRS = {"up", "right", "down", "left"};

    /** One arm of the split D-pad (the round D-pad setting): direction 0 up, 1 right, 2 down, 3 left */
    static String dpadArm(int direction, boolean pressed) { return pick("dpad", DIRS[direction & 3], pressed); }

    /** The whole cross D-pad (the Cross D-pad setting) as pressed now: neutral, a direction or a diagonal; opposite directions cancel */
    static String dpadFull(boolean up, boolean right, boolean down, boolean left) {
        int v = (up ? 1 : 0) - (down ? 1 : 0), h = (right ? 1 : 0) - (left ? 1 : 0);
        String n = v > 0 ? (h > 0 ? "up_right" : h < 0 ? "up_left" : "up")
                 : v < 0 ? (h > 0 ? "down_right" : h < 0 ? "down_left" : "down")
                 : h > 0 ? "right" : h < 0 ? "left" : "neutral";
        return DIR + "dpad_full/" + n + ".png";
    }

    static String stickBase() { return DIR + "stick/base.png"; }
    static String stickCap(boolean held) { return pick("stick", "cap", held); }

    /** The cap's size over the base's (as the art's resting picture has it) and how far it travels, in the base's radius */
    static final float CAP = 0.875f, TRAVEL = 0.3f;
    /** The split D-pad: each arm's square side and its centre's distance from the middle, in the D-pad's radius */
    static final float ARM = 0.9f, ARM_AT = 0.56f;

    /** Every picture this class can name (the test checks each is in the assets) */
    static java.util.List<String> all() {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        out.add(WHEEL);
        for (boolean gas : new boolean[] {false, true}) { out.add(pedalTrack(gas)); out.add(pedalCap(gas)); }
        String[] keys = {"a", "b", "x", "y", "l", "r", "zl", "zr", "l3", "r3", "minus", "plus"};
        for (int s = 0; s < COUNT; s++)
            for (String k : keys)
                for (boolean p : new boolean[] {false, true}) { String a = button(s, k, p); if (a != null) out.add(a); }
        for (int d = 0; d < 4; d++) { out.add(dpadArm(d, false)); out.add(dpadArm(d, true)); }
        for (int m = 0; m < 16; m++) out.add(dpadFull((m & 1) != 0, (m & 2) != 0, (m & 4) != 0, (m & 8) != 0));
        out.add(stickBase()); out.add(stickCap(false)); out.add(stickCap(true));
        for (boolean home : new boolean[] {false, true}) for (boolean p : new boolean[] {false, true}) out.add(icon(SWITCH2, home, p));
        return new java.util.ArrayList<>(out);
    }
}
