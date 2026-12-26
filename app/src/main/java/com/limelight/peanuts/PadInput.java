/*
 * From Peanuts Native (https://github.com/igawa6/peanuts-native), GPL-3.0, as Nightsky is: the on-screen
 * controls of dm/host/android/input_map.c (nxin_touch_*), ported from C to Java line for line, so a touch
 * presses what it presses in Peanuts. Nightsky has no native host for it: TouchControls calls this where
 * Peanuts calls its host (Native.touch2, touchControlsSet, ...), and the state goes to the PC as an Xbox pad.
 */
package com.limelight.peanuts;

import com.limelight.nvstream.input.ControllerPacket;

/** The on-screen controls' touch state (nxin_touch): which control each finger drives, and what each control holds. */
final class PadInput {
    // MotionEvent actions (masked), as input_map.h repeats them
    static final int AM_DOWN = 0, AM_UP = 1, AM_MOVE = 2, AM_CANCEL = 3, AM_POINTER_DOWN = 5, AM_POINTER_UP = 6;
    static final int NXT_BUTTON = 0, NXT_STICK = 1, NXT_DPAD = 2, NXT_MAX = 24;
    /**
     * Nightsky's wheel mode: a steering wheel in the left stick's place, turned by a finger on it as a real wheel is (the
     * finger's turn around its centre, up to the steering lock), back to the middle when the finger lifts; and two pedals,
     * LT (brake) and RT (gas), each at the height the finger is on it (bottom 0, top full), off when it lifts.
     */
    static final int NXT_PEDAL = 3, NXT_WHEEL = 4;
    /** A pedal's half height in radii (its half width is the radius): the picture's shape, 218 x 738 */
    static final float PEDAL_H = 738f / 218;
    /** How far the cap's centre goes from the pedal's middle, in radii: resting in the picture (its bottom) to as far from the top */
    static final float PEDAL_TRAVEL = (1 - 2 * 97f / 738) * PEDAL_H;
    static final int NXT_FINGER_POINT = 0, NXT_CONTACT_AREA = 1, NXT_BOTH = 2;
    // DM_BTN_* (ControlsDoc.PRESS order)
    static final long BTN_A = 1L, BTN_B = 1L << 1, BTN_X = 1L << 2, BTN_Y = 1L << 3, BTN_LS = 1L << 4, BTN_RS = 1L << 5,
            BTN_L = 1L << 6, BTN_R = 1L << 7, BTN_ZL = 1L << 8, BTN_ZR = 1L << 9, BTN_PLUS = 1L << 10, BTN_MINUS = 1L << 11,
            BTN_LEFT = 1L << 12, BTN_UP = 1L << 13, BTN_RIGHT = 1L << 14, BTN_DOWN = 1L << 15;

    // Reach (GRAB) and hold, as input_map.c
    static final float STICK_FULL = 0.8f;
    private static final float STICK_GRAB = 1.4f, STICK_DEAD = 0.1f, DPAD_GRAB = 1.3f, DPAD_HOLD = 1.4f,
            BUTTON_GRAB = 1.5f, BUTTON_HOLD = 1.5f;

    static final class Control { int kind; long buttons; int stick; float x, y, r, tall; }   // tall: a shoulder's half height in radii (0: round)
    private static final class Pointer { int id, ctl, slot; float x, y, size, x0, y0; int on; long dir; float angle = Float.NaN; }

    final Control[] c = new Control[NXT_MAX];
    int n;
    boolean enabled = true;
    float sw = 16, sh = 9;
    float gx, gy, gw = 1, gh = 1;
    private final Pointer[] p = new Pointer[16];
    private int np;
    final long[] pressed = new long[NXT_MAX];
    final float[] sx = new float[2], sy = new float[2];
    int pair = 50, diagonal = 80, method = NXT_FINGER_POINT, contact = 100;
    boolean dpadSlide = true;
    /** The wheel's turn now (radians, right positive), the steering lock (lock to lock, radians) and each pedal (LT, RT: 0..1) */
    float wheelTurn;
    float wheelLock = (float) Math.toRadians(180);
    /** Nightsky: each stick's (left, right) input radius: how far a finger goes for full tilt, as a multiple of Peanuts' STICK_FULL radii */
    final float[] stickRange = {1, 1};
    /** Nightsky: each stick's deadzone, as a part of full tilt */
    final float[] stickDead = {STICK_DEAD, STICK_DEAD};
    /** Nightsky: the wheel's deadzone, as a part of its turn to full steering, and how strong the steering is as it starts (over a game's own deadzone) */
    float wheelDead = 0, wheelStart = 0;
    final float[] pedal = new float[2];
    /** Nightsky: the steering without wheelStart (-1..1), for a real wheel: only a gamepad's stick has a game's deadzone to make up for */
    float steering;
    /** Nightsky: a finger is on the wheel, and on the gas */
    boolean wheelHeld, gasHeld;
    /** Nightsky's cruise: while on, the gas stays where the finger left it, until the brake is touched or it is switched off */
    boolean cruise;
    private float cruiseGas;
    /** The gas as a finger pressed it last */
    float lastGas;

    /** Cruise on at a gas of level (0..1; a finger on the gas sets it anew), or off */
    void setCruise(boolean on, float level) { cruise = on; cruiseGas = on ? Math.max(0, Math.min(1, level)) : 0; update(); }

    PadInput() {
        for (int i = 0; i < NXT_MAX; i++) c[i] = new Control();
        for (int i = 0; i < p.length; i++) p[i] = new Pointer();
    }

    // ---- What TouchControls calls (Peanuts' Native.*) ----

    /** Native.touchControlsSet: the controls as {kind, buttons, stick, x, y, r} each; the number kept */
    int setLayout(float[] f) {
        int count = Math.min(f.length / 6, NXT_MAX);
        np = 0;
        n = count;
        for (int i = 0; i < count; i++) {
            Control k = c[i];
            k.kind = (int) f[6 * i]; k.buttons = (long) f[6 * i + 1]; k.stick = f[6 * i + 2] == 1 ? 1 : 0;
            k.tall = k.kind == NXT_BUTTON ? f[6 * i + 2] : 0;   // Nightsky: a button has no stick, so its place carries this
            k.x = f[6 * i + 3]; k.y = f[6 * i + 4]; k.r = f[6 * i + 5];
        }
        java.util.Arrays.fill(pressed, 0); sx[0] = sy[0] = sx[1] = sy[1] = 0;
        wheelTurn = steering = 0; pedal[0] = 0; pedal[1] = cruise ? cruiseGas : 0; wheelHeld = gasHeld = false;
        return n;
    }

    /** Native.touchControlsEnable: off lets go of every finger on the controls */
    void enable(boolean on) {
        if (enabled == on) return;
        enabled = on;
        if (!on) { np = 0; cruise = false; update(); }
    }

    /** Native.touchLayout: the view's size and the game's picture in it (normalized) */
    void layout(float w, float h, float px, float py, float pw, float ph) { sw = w; sh = h; gx = px; gy = py; gw = pw; gh = ph; }

    /** Native.touchTune (nxin_touch_tune) */
    void tune(int pair, int diagonal, boolean dpadSlide, int method, int contact) {
        this.pair = clampi(pair, 0, 100); this.diagonal = clampi(diagonal, 0, 100); this.dpadSlide = dpadSlide;
        this.method = clampi(method, NXT_FINGER_POINT, NXT_BOTH); this.contact = clampi(contact, 50, 300);
    }

    /** Native.touchControlsState: what each control holds now and the sticks (-1..1, y up) */
    void state(long[] outPressed, float[] sticks) {
        System.arraycopy(pressed, 0, outPressed, 0, Math.min(outPressed.length, NXT_MAX));
        for (int i = NXT_MAX; i < outPressed.length; i++) outPressed[i] = 0;
        sticks[0] = sx[0]; sticks[1] = sy[0]; sticks[2] = sx[1]; sticks[3] = sy[1];
    }

    /** All the buttons held now (nxin_touch_pad) */
    long buttons() { long b = 0; for (int i = 0; i < n; i++) b |= pressed[i]; return b; }

    // ---- input_map.c ----

    private static int clampi(int v, int lo, int hi) { return v < lo ? lo : v > hi ? hi : v; }
    private float aspect() { return sh > 0 && sw > 0 ? sw / sh : 1; }
    private float dist(Control k, float x, float y, float[] d) {
        d[0] = (x - k.x) * aspect(); d[1] = y - k.y;
        return (float) Math.sqrt(d[0] * d[0] + d[1] * d[1]);
    }
    private static float grab(Control k) { return k.kind == NXT_STICK ? STICK_GRAB : k.kind == NXT_DPAD ? DPAD_GRAB : BUTTON_GRAB; }

    private static boolean chordable(Control a, Control b) {
        final long face = BTN_A | BTN_B | BTN_X | BTN_Y, pad = BTN_UP | BTN_DOWN | BTN_LEFT | BTN_RIGHT;
        long u = a.buttons | b.buttons;
        if (a.kind != NXT_BUTTON || b.kind != NXT_BUTTON || a.buttons == 0 || b.buttons == 0) return false;
        if ((u & ~face) == 0) return true;
        return (u & ~pad) == 0 && !((u & BTN_UP) != 0 && (u & BTN_DOWN) != 0) && !((u & BTN_LEFT) != 0 && (u & BTN_RIGHT) != 0);
    }

    private void reach(Pointer q, float x, float y, float[] s) {
        float[] d = new float[2];
        for (int i = 0; i < n; i++) {
            Control k = c[i]; s[i] = 1e9f;
            if (k.kind == NXT_STICK || k.kind == NXT_WHEEL || k.kind == NXT_PEDAL) continue;
            float at = dist(k, x, y, d);
            if (k.tall > 0) at = Math.max(Math.abs(d[0]), Math.abs(d[1]) / k.tall);   // Nightsky: a tall shoulder is touched all over its shape
            float v = at / k.r / (q != null && (q.on >> i & 1) != 0 ? k.kind == NXT_DPAD ? DPAD_HOLD : BUTTON_HOLD : 1);
            if (v <= grab(k)) s[i] = v;
        }
        float[] keep = new float[NXT_MAX];
        for (int i = 0; i < n; i++) {
            keep[i] = s[i];
            if (c[i].kind != NXT_BUTTON || !(s[i] > 1 && s[i] < 1e9f) || (q != null && (q.on >> i & 1) != 0)) continue;
            boolean pr = false;
            for (int j = 0; j < n && !pr; j++) pr = j != i && s[j] < 1e9f && chordable(c[i], c[j]);
            if (!pr) keep[i] = 1e9f;
        }
        System.arraycopy(keep, 0, s, 0, n);
    }

    private int hit(float x, float y) {
        int best = -1; float bd = 0; float[] s = new float[NXT_MAX], d = new float[2];
        reach(null, x, y, s);
        for (int i = 0; i < n; i++) {
            Control k = c[i]; float v = s[i];
            if (k.kind == NXT_STICK || k.kind == NXT_WHEEL) { v = dist(k, x, y, d) / k.r; if (!(v <= (k.kind == NXT_WHEEL ? 1.1f : STICK_GRAB))) continue; }
            else if (k.kind == NXT_PEDAL) {   // its rectangle, a little wider and taller for the finger's edge
                dist(k, x, y, d);
                if (Math.abs(d[0]) > k.r * 1.2f || Math.abs(d[1]) > k.r * (PEDAL_H + 0.25f)) continue;
                v = 0;   // on it: no button nearby takes it
            }
            else if (v >= 1e9f) continue;
            if (best < 0 || v < bd) { best = i; bd = v; }
        }
        return best;
    }

    private static float slope(int pct) { float f = 2 * pct / (100f + pct); return (float) Math.tan((45 - 22.5f * f) * 0.017453292f); }

    private static long dpadDir(float dx, float dy, float r, float k) {
        if (Math.sqrt(dx * dx + dy * dy) < r * 0.2f) return 0;
        long b = 0;
        if (dx > Math.abs(dy) * k) b |= BTN_RIGHT; if (-dx > Math.abs(dy) * k) b |= BTN_LEFT;
        if (dy > Math.abs(dx) * k) b |= BTN_DOWN; if (-dy > Math.abs(dx) * k) b |= BTN_UP;
        return b;
    }

    private int atPoint(Pointer q, float x, float y, float k, float kd, long[] dir) {
        int best = -1, next = -1; float bs = 0, ns = 0; float[] s = new float[NXT_MAX];
        reach(q, x, y, s);
        for (int i = 0; i < n; i++) if (s[i] < 1e9f && (best < 0 || s[i] < bs)) { best = i; bs = s[i]; }
        if (best < 0) return 0;
        Control b = c[best];
        if (b.kind == NXT_DPAD) { float[] d = new float[2]; dist(b, x, y, d); dir[0] |= dpadDir(d[0], d[1], b.r, kd); return 1 << best; }
        for (int i = 0; i < n; i++) if (i != best && s[i] < 1e9f && chordable(b, c[i]) && (next < 0 || s[i] < ns)) { next = i; ns = s[i]; }
        return 1 << best | (next >= 0 && k > 0 && bs >= ns * k ? 1 << next : 0);
    }

    private static final float[][] TIPS = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private void feel(Pointer q) {
        if (!dpadSlide && q.dir != 0) return;
        int on = 0; long[] dir = {0};
        if (method != NXT_CONTACT_AREA) on = atPoint(q, q.x, q.y, pair > 0 ? slope(pair) : 0, slope(diagonal), dir);
        if (method != NXT_FINGER_POINT) {
            float r = q.size * (float) contact / 200, a = aspect();
            for (float[] o : TIPS) on |= atPoint(q, q.x + o[0] * r / a, q.y + o[1] * r, 0, 1, dir);
        }
        q.on = on; q.dir = dir[0];
    }

    /**
     * Nightsky: a stick tilts by how far its finger has moved from where it came down, wherever on the stick that was, so a
     * touch alone does not move it (Peanuts tilts a fixed stick towards the finger at once; a floating one, whose finger
     * TouchControls sends down on its centre, is the same either way)
     */
    private void tilt(Pointer q) {
        Control k = c[q.ctl];
        float full = k.r * STICK_FULL * stickRange[k.stick];
        float x = (q.x - q.x0) * aspect() / full, y = (q.y0 - q.y) / full, m = (float) Math.sqrt(x * x + y * y);
        if (m > 1) { x /= m; y /= m; }
        if (m > 1) m = 1;
        float dead = stickDead[k.stick], start = Math.min(dead, STICK_DEAD);   // at Peanuts' own deadzone as Peanuts: cut off, not stretched; past a larger one it starts no stronger
        float to = m == 0 || m < dead ? 0 : (start + (1 - start) * (m - dead) / (1 - dead)) / m;
        x *= to; y *= to;
        sx[k.stick] = x; sy[k.stick] = y;
    }

    private void update() {
        java.util.Arrays.fill(pressed, 0); sx[0] = sy[0] = sx[1] = sy[1] = 0;
        wheelHeld = gasHeld = false; float[] pedals = new float[2]; boolean brake = false;
        for (int k = 0; k < np; k++) {
            Pointer q = p[k]; if (q.ctl < 0) continue;
            if (c[q.ctl].kind == NXT_STICK) { tilt(q); continue; }
            if (c[q.ctl].kind == NXT_WHEEL) {
                wheelHeld = true;
                float half = wheelLock / 2;
                float to = half > 0 ? Math.max(-1, Math.min(1, wheelTurn / half)) : 0;
                sx[c[q.ctl].stick] = steer(to, wheelDead, wheelStart); steering = steer(to, wheelDead, 0);
                continue;
            }
            if (c[q.ctl].kind == NXT_PEDAL) {
                Control e = c[q.ctl]; pedals[e.stick] = Math.max(pedals[e.stick], press(e, q.y));
                if (e.stick == 1) gasHeld = true; else brake = true;
                continue;
            }
            for (int i = 0; i < n; i++) if ((q.on >> i & 1) != 0) pressed[i] |= c[i].kind == NXT_DPAD ? q.dir : c[i].buttons;
        }
        if (!wheelHeld) wheelTurn = steering = 0;   // let go: back to the middle
        if (brake || (buttons() & BTN_ZL) != 0) cruise = false;
        if (gasHeld) { lastGas = pedals[1]; if (cruise) cruiseGas = lastGas; }
        else if (cruise) pedals[1] = cruiseGas;
        pedal[0] = pedals[0]; pedal[1] = pedals[1];
    }

    /** Nightsky: the steering for the wheel's turn (-1..1): none in the deadzone, from there evenly from start to full */
    static float steer(float turn, float dead, float start) {
        float t = Math.abs(turn);
        if (t <= dead || t == 0) return 0;
        return Math.copySign(start + (1 - start) * (t - dead) / (1 - dead), turn);
    }

    /** A pedal at the finger's height, the cap's centre under the finger: 0 at the cap's rest at the bottom and below, 1 at its top and above */
    private static float press(Control e, float y) {
        float h = e.r * PEDAL_TRAVEL, v = (e.y + h - y) / (2 * h);
        v = (v - 0.01f) / 0.98f;   // the very ends are off and full
        return v <= 0 ? 0 : v >= 1 ? 1 : v;
    }

    /** The wheel follows the finger's turn around its centre (not near the middle, where the angle jumps), up to the lock */
    private void turn(Pointer q) {
        Control k = c[q.ctl]; float[] d = new float[2];
        float m = dist(k, q.x, q.y, d);
        if (m < k.r * 0.18f) { q.angle = Float.NaN; return; }
        float a = (float) Math.atan2(d[1], d[0]);   // screen y is down: clockwise is a larger angle, a right turn
        if (!Float.isNaN(q.angle)) {
            float delta = a - q.angle;
            if (delta > Math.PI) delta -= (float) (2 * Math.PI);
            if (delta < -Math.PI) delta += (float) (2 * Math.PI);
            float half = wheelLock / 2;
            wheelTurn = Math.max(-half, Math.min(half, wheelTurn + delta));
        }
        q.angle = a;
    }

    private boolean inGame(float x, float y) { return x >= gx && y >= gy && x < gx + gw && y < gy + gh; }

    /** Native.touch2 (nxin_touch_event2): bit 1 when the pad changed, bit 2 when the touchscreen did */
    int event(int action, int id, float x, float y, float size) {
        size = !(size > 0) ? 0 : Math.min(size, 1);
        int k = -1; for (int i = 0; i < np; i++) if (p[i].id == id) k = i;
        if (action == AM_CANCEL) {
            int r = 0; for (int i = 0; i < np; i++) r |= p[i].ctl >= 0 ? 1 : p[i].ctl == -1 ? 2 : 0;
            np = 0; update(); return r;
        }
        if (action == AM_DOWN || action == AM_POINTER_DOWN) {
            if (k >= 0 || np >= 16) return 0;
            Pointer q = p[np++];
            q.id = id; q.ctl = enabled ? hit(x, y) : -1; q.slot = -1; q.x = x; q.y = y; q.size = size; q.on = 0; q.dir = 0;
            q.angle = Float.NaN; q.x0 = x; q.y0 = y;
            if (q.ctl >= 0 && (c[q.ctl].kind == NXT_STICK || c[q.ctl].kind == NXT_WHEEL || c[q.ctl].kind == NXT_PEDAL)) {
                for (int i = 0; i < np - 1; i++) if (p[i].ctl == q.ctl) { q.ctl = -2; return 0; }
            }
            if (q.ctl >= 0) {
                int kd = c[q.ctl].kind;
                if (kd == NXT_WHEEL) turn(q); else if (kd != NXT_STICK && kd != NXT_PEDAL) feel(q);
                update(); return 1;
            }
            if (!inGame(x, y)) { q.ctl = -2; return 0; }
            q.ctl = -1;
            int used = 0; for (int i = 0; i < np - 1; i++) if (p[i].ctl == -1) used |= 1 << p[i].slot;
            for (int s = 0; s < 16; s++) if ((used & 1 << s) == 0) { q.slot = s; break; }
            return 2;
        }
        if (k < 0) return 0;
        Pointer q = p[k]; q.x = x; q.y = y; q.size = size;
        int r = q.ctl >= 0 ? 1 : q.ctl == -1 ? 2 : 0;
        if (action == AM_MOVE) {
            if ((r & 1) != 0) {
                int kd = c[q.ctl].kind;
                if (kd == NXT_WHEEL) turn(q); else if (kd != NXT_STICK && kd != NXT_PEDAL) feel(q);
                update();
            }
            return r;
        }
        if (action == AM_UP || action == AM_POINTER_UP) {
            Pointer gone = p[k]; p[k] = p[--np]; p[np] = gone;
            if ((r & 1) != 0) update();
            return r;
        }
        return 0;
    }

    // ---- To the PC: an Xbox pad ----

    /**
     * Peanuts' Switch buttons by place to an Xbox pad's: Peanuts' A is the right face button (Xbox B), its B the bottom
     * one (Xbox A), X the top (Xbox Y) and Y the left (Xbox X); L / R are LB / RB, ZL / ZR the triggers, + Menu, − View.
     * The labels follow the button style (ControlsDoc.style), so the button at the bottom is A (or Cross) either way.
     */
    static int xboxFlags(long b) {
        int f = 0;
        if ((b & BTN_A) != 0) f |= ControllerPacket.B_FLAG;
        if ((b & BTN_B) != 0) f |= ControllerPacket.A_FLAG;
        if ((b & BTN_X) != 0) f |= ControllerPacket.Y_FLAG;
        if ((b & BTN_Y) != 0) f |= ControllerPacket.X_FLAG;
        if ((b & BTN_LS) != 0) f |= ControllerPacket.LS_CLK_FLAG;
        if ((b & BTN_RS) != 0) f |= ControllerPacket.RS_CLK_FLAG;
        if ((b & BTN_L) != 0) f |= ControllerPacket.LB_FLAG;
        if ((b & BTN_R) != 0) f |= ControllerPacket.RB_FLAG;
        if ((b & BTN_PLUS) != 0) f |= ControllerPacket.PLAY_FLAG;
        if ((b & BTN_MINUS) != 0) f |= ControllerPacket.BACK_FLAG;
        if ((b & BTN_LEFT) != 0) f |= ControllerPacket.LEFT_FLAG;
        if ((b & BTN_UP) != 0) f |= ControllerPacket.UP_FLAG;
        if ((b & BTN_RIGHT) != 0) f |= ControllerPacket.RIGHT_FLAG;
        if ((b & BTN_DOWN) != 0) f |= ControllerPacket.DOWN_FLAG;
        return f;
    }

    /** A stick's axis (-1..1, y up) as the PC takes it */
    static short axis(float v) { return (short) Math.round(Math.max(-1, Math.min(1, v)) * 32767); }
}
