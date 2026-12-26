package com.limelight.peanuts.touch;

import java.util.ArrayList;
import java.util.List;

/**
 * The built-in layouts for a screen shape nobody placed controls on: P1 when the view is at least as wide as it is high, P2 when it is taller. Centres as
 * fractions of the view, every control at size 1; Home and Capture are there but hidden. TouchControls keeps each control inside the view and pushes apart
 * what still overlaps (a large size on a small screen), for these defaults only. Pure Java: checked on the JVM (ControlsDocJvmTest).
 */
public final class Defaults {
    private Defaults() {}

    // id, P1 (landscape) x y, P2 (portrait) x y, in ControlsDoc.IDS order
    private static final Object[][] PLACES = {
            {"zl", 0.033f, 0.169f, 0.207f, 0.838f},
            {"l", 0.033f, 0.287f, 0.069f, 0.786f},
            {"zr", 0.967f, 0.169f, 0.793f, 0.838f},
            {"r", 0.967f, 0.287f, 0.931f, 0.786f},
            {"minus", 0.033f, 0.818f, 0.401f, 0.782f},
            {"plus", 0.967f, 0.818f, 0.599f, 0.782f},
            {"stick_l", 0.095f, 0.556f, 0.216f, 0.634f},
            {"dpad", 0.245f, 0.800f, 0.216f, 0.431f},
            {"l3", 0.033f, 0.052f, 0.344f, 0.889f},
            {"a", 0.962f, 0.556f, 0.885f, 0.634f},
            {"b", 0.905f, 0.658f, 0.784f, 0.691f},
            {"x", 0.905f, 0.455f, 0.784f, 0.577f},
            {"y", 0.848f, 0.556f, 0.683f, 0.634f},
            {"stick_r", 0.755f, 0.800f, 0.784f, 0.431f},
            {"r3", 0.967f, 0.052f, 0.656f, 0.889f},
            {"home", 0.890f, 0.818f, 0.599f, 0.870f},
            {"capture", 0.110f, 0.818f, 0.401f, 0.870f},
    };

    /** P1 for a landscape view (w >= h), P2 for a portrait one, over the whole view */
    public static List<ControlsDoc.Control> controls(boolean landscape) { return controls(landscape, 1f); }

    /**
     * The band of a landscape view the default P1 takes, as a fraction of the view's height, anchored to the bottom: the whole view where it is at most
     * 380 units high (a phone), else 380 units (the old default's band), so on a tall landscape screen (a tablet, a foldable's inner screen) the shoulders
     * and sticks stay in thumb reach instead of spreading over the picture. d = pixels per unit x overall size x fit, as in LegacyLayout
     */
    public static float band(int h, float d) { return h <= 0 ? 1f : Math.max(0.1f, Math.min(1f, 380 * d / h)); }

    /** As {@link #controls(boolean)}, a landscape view's P1 squeezed into the bottom {@code band} (0..1) of its height */
    public static List<ControlsDoc.Control> controls(boolean landscape, float band) {
        List<ControlsDoc.Control> out = new ArrayList<>();
        for (Object[] p : PLACES) out.add(make(p, landscape, band));
        return out;
    }

    /** One control as the default has it, null for an id it does not have (an added button) */
    public static ControlsDoc.Control control(String id, boolean landscape) { return control(id, landscape, 1f); }

    public static ControlsDoc.Control control(String id, boolean landscape, float band) {
        for (Object[] p : PLACES) if (p[0].equals(id)) return make(p, landscape, band);
        return null;
    }

    /**
     * Nightsky's wheel page: where its controls start, in the whole view (the controls panel): the wheel (the left stick, made
     * larger) at the left, the brake (LT) and gas (RT) pedals at the bottom right, the face buttons above them, the right stick
     * for the camera between; the shoulders and small buttons along the top. {id, landscape x, y, size, portrait x, y, size}
     */
    private static final Object[][] WHEEL = {
            {"l", 0.070f, 0.090f, 0.9f, 0.080f, 0.060f, 1f},
            {"l3", 0.220f, 0.090f, 0.9f, 0.260f, 0.060f, 1f},
            {"minus", 0.380f, 0.090f, 0.9f, 0.420f, 0.060f, 1f},
            {"plus", 0.500f, 0.090f, 0.9f, 0.580f, 0.060f, 1f},
            {"r3", 0.620f, 0.090f, 0.9f, 0.740f, 0.060f, 1f},
            {"r", 0.930f, 0.090f, 0.9f, 0.920f, 0.060f, 1f},
            {"stick_l", 0.215f, 0.560f, 1.4f, 0.275f, 0.520f, 2.15f},
            {"zl", 0.735f, 0.535f, 1.35f, 0.660f, 0.680f, 1.45f},
            {"zr", 0.905f, 0.535f, 1.35f, 0.880f, 0.680f, 1.45f},
            {"a", 0.595f, 0.345f, 0.72f, 0.945f, 0.270f, 0.85f},
            {"b", 0.532f, 0.427f, 0.72f, 0.860f, 0.353f, 0.85f},
            {"x", 0.532f, 0.263f, 0.72f, 0.860f, 0.187f, 0.85f},
            {"y", 0.469f, 0.345f, 0.72f, 0.775f, 0.270f, 0.85f},
            {"stick_r", 0.532f, 0.635f, 0.68f, 0.600f, 0.270f, 0.75f},
            {"dpad", 0.532f, 0.870f, 0.68f, 0.140f, 0.900f, 0.75f},
            {"home", 0.340f, 0.930f, 0.9f, 0.330f, 0.940f, 1f},
            {"capture", 0.070f, 0.930f, 0.9f, 0.450f, 0.940f, 1f},
            {"cruise", 0.780f, 0.090f, 0.9f, 0.515f, 0.915f, 0.85f},
    };

    private static ControlsDoc.Control makeWheel(Object[] p, boolean landscape) {
        int at = landscape ? 1 : 4;
        ControlsDoc.Control c = ControlsDoc.control((String) p[0], (Float) p[at], (Float) p[at + 1]);
        c.size = (Float) p[at + 2];
        c.shown = !ControlsDoc.HOME.equals(c.kind) && !ControlsDoc.CAPTURE.equals(c.kind);
        return c;
    }

    /** Nightsky: one control of the wheel page as its default has it, or null for a button of the player's own */
    public static ControlsDoc.Control wheelControl(String id, boolean landscape) {
        for (Object[] p : WHEEL) if (p[0].equals(id)) return makeWheel(p, landscape);
        return null;
    }

    /**
     * Nightsky: a wheel layout kept before the page had cruise, with it: where the default has it, or as near to that as it
     * is clear of the controls the player placed (w x h: the view, d: pixels per unit). cs itself when it has one
     */
    public static List<ControlsDoc.Control> withCruise(List<ControlsDoc.Control> cs, int w, int h, float d, float pedal) {
        for (ControlsDoc.Control c : cs) if (ControlsDoc.CRUISE.equals(c.kind)) return cs;
        ControlsDoc.Control add = wheelControl(ControlsDoc.CRUISE, w >= h);
        List<ControlsDoc.Control> out = ControlsDoc.copy(cs);
        out.add(add);
        if (w <= 0 || h <= 0) return out;
        float[][] at = ControlsDoc.place(cs, w, h, d, false);
        float r = ControlsDoc.baseRadius(add.id) * add.size * d, homeX = add.x * w, homeY = add.y * h, most = clear(cs, at, homeX, homeY, r, pedal);
        if (most >= 0) return out;
        float bestX = homeX, bestY = homeY, near = Float.MAX_VALUE;
        for (int i = 0; i <= 24; i++) for (int j = 0; j <= 24; j++) {
            float x = r + (w - 2 * r) * i / 24, y = r + (h - 2 * r) * j / 24, room = clear(cs, at, x, y, r, pedal), far = (float) Math.hypot(x - homeX, y - homeY);
            if (room >= 0 ? far < near : near == Float.MAX_VALUE && room > most) {
                if (room >= 0) near = far; else most = room;
                bestX = x; bestY = y;
            }
        }
        add.x = Math.max(0, Math.min(1, bestX / w)); add.y = Math.max(0, Math.min(1, bestY / h));
        return out;
    }

    /** How far a circle of radius r at (x, y) is from the nearest shown control; the pedals (zl, zr) are pedal times as high as wide */
    private static float clear(List<ControlsDoc.Control> cs, float[][] at, float x, float y, float r, float pedal) {
        float least = Float.MAX_VALUE;
        for (int i = 0; i < cs.size(); i++) {
            if (at[2][i] <= 0) continue;
            float dx = Math.abs(x - at[0][i]), dy = Math.abs(y - at[1][i]), of = at[2][i];
            String id = cs.get(i).id;
            float gap = id.equals("zl") || id.equals("zr") ? (float) Math.hypot(Math.max(0, dx - of), Math.max(0, dy - of * pedal)) - r : (float) Math.hypot(dx, dy) - of - r;
            least = Math.min(least, gap);
        }
        return least;
    }

    /** Nightsky: the wheel page's layout before the player moves anything */
    public static List<ControlsDoc.Control> wheel(boolean landscape) {
        List<ControlsDoc.Control> out = new ArrayList<>();
        for (Object[] p : WHEEL) out.add(makeWheel(p, landscape));
        return out;
    }

    /**
     * Nightsky: the band of a view with no game picture (the controls panel): a portrait view's P2, which Peanuts keeps
     * under the picture (0.43 to 0.89 of the height), spread over the whole height instead
     */
    public static final float FILL = -1f;

    private static ControlsDoc.Control make(Object[] p, boolean landscape, float band) {
        float y = (Float) p[landscape ? 2 : 4];
        if (band == FILL) { if (!landscape) y = 0.08f + (y - 0.40f) / 0.52f * 0.84f; }
        else if (landscape && band < 1f) y = 1f - band + y * band;
        ControlsDoc.Control c = ControlsDoc.control((String) p[0], (Float) p[landscape ? 1 : 3], y);
        c.shown = !ControlsDoc.HOME.equals(c.kind) && !ControlsDoc.CAPTURE.equals(c.kind);   // Home and Capture: off until the player turns them on
        return c;
    }
}
