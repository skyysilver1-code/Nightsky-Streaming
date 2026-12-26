package com.limelight.peanuts;

import java.util.function.BooleanSupplier;

/**
 * Nightsky: what a finger feels of the wheel page's steering wheel and pedals: a light tick at each notch passed, a click
 * as the wheel comes through its middle and a thud on its lock, and on the pedals notches that grow stronger and, near the
 * end, closer, then a click (gas) or a thud (brake) fully down. A notch is counted from the one felt last, so a finger that
 * trembles on one is not felt again and again. Pure Java: the motor is WheelMotor's.
 */
final class WheelFeel {
    /** What the motor plays: a light tick, a light but deeper one (the brake), a click and a thud */
    static final int NONE = 0, TICK = 1, LOW_TICK = 2, CLICK = 3, THUD = 4;
    /** Plays an effect; its length in ms */
    interface Motor { int play(int effect, float strength); }

    /** The motor's rest after a tick until the next light one, and after a click or a thud, which is felt whole */
    static final int TICK_REST_MS = 10, STRONG_REST_MS = 25;
    /** However fast the turn, ticks are at least this far apart for each degree (and each hundredth of a pedal) between notches: wide notches stay single ticks */
    static final float WHEEL_MS = 8, PEDAL_MS = 6;
    /** From here on a pedal's notches are half as far apart */
    private static final float STIFF = 0.8f;

    boolean on = true;
    /** 0..1; 0: nothing */
    float wheel, pedals;
    /** Degrees of the wheel, and part of a pedal's way, from notch to notch */
    float wheelNotch = 2, pedalNotch = 0.03f;

    private final Motor motor;
    private boolean turning, away, locked;
    private float turn;
    private int notch;
    private final float[] press = new float[2];
    private final int[] step = new int[2];
    private final boolean[] down = new boolean[2];
    private int best;
    private float bestStrength, bestGap;
    private long sampleAt = Long.MIN_VALUE;
    private long quietUntil;

    WheelFeel(Motor motor) { this.motor = motor; }

    /** Everything at rest, without a tick */
    void reset() {
        turning = away = locked = false; turn = 0; notch = 0;
        for (int i = 0; i < 2; i++) { press[i] = 0; step[i] = 0; down[i] = false; }
    }

    /** One tick to try a strength by */
    void sample(int effect, float strength, long now) {
        if (!on || strength <= 0 || sampleAt != Long.MIN_VALUE && now - sampleAt < 90) return;
        sampleAt = now;
        motor.play(effect, strength);
    }

    /** The wheel's turn in degrees (right positive), its lock each way, whether a finger is on it, and how far the brake and the gas are pressed; rumble: the device plays the game's rumble, which a tick would end */
    void update(float degrees, float lock, boolean held, float brake, float gas, long now, BooleanSupplier rumble) {
        best = NONE; bestStrength = 0;
        steer(degrees, lock, held);
        pedal(0, brake, LOW_TICK, THUD);
        pedal(1, gas, TICK, CLICK);
        if (best == NONE || !on) return;
        boolean strong = best >= CLICK;
        if (!strong && now < quietUntil) return;
        if (rumble.getAsBoolean()) return;
        int length = motor.play(best, Math.min(1, bestStrength));
        quietUntil = now + Math.max(length + (strong ? STRONG_REST_MS : TICK_REST_MS), strong ? 0 : Math.round(bestGap));
    }

    /** One of an update's effects is played: a click or a thud before a tick, then the stronger */
    private void offer(int effect, float strength) { offer(effect, strength, 0); }
    private void offer(int effect, float strength, float gap) {
        if (strength <= 0) return;
        boolean strong = effect >= CLICK, has = best >= CLICK;
        if (best != NONE && (has && !strong || has == strong && strength <= bestStrength)) return;
        best = effect; bestStrength = strength; bestGap = gap;
    }

    private void steer(float degrees, float lock, boolean held) {
        if (!held) {
            if (turning && Math.abs(turn) >= wheelNotch) offer(TICK, wheel);   // let go: back in the middle
            turning = away = locked = false; turn = 0; notch = 0;
            return;
        }
        turning = true;
        if (degrees == turn) return;
        if (away && (degrees == 0 || turn > 0 != degrees > 0)) {
            offer(CLICK, wheel);
            away = false; notch = 0;
        }
        float far = Math.abs(degrees);
        if (far >= Math.max(2, wheelNotch)) away = true;
        if (far >= lock - 0.01f) {
            if (!locked) offer(THUD, wheel);
            locked = true;
        } else if (far < lock - 2) locked = false;
        int passed = (int) (degrees / wheelNotch - notch + Math.copySign(1e-3f, degrees - turn));
        if (passed != 0) {
            notch += passed;
            offer(TICK, wheel * (0.7f + 0.3f * far / Math.max(1, lock)), WHEEL_MS * wheelNotch);
        }
        turn = degrees;
    }

    private void pedal(int i, float value, int tick, int full) {
        float was = press[i];
        if (value == was) return;
        press[i] = value;
        if (value <= 0) { step[i] = 0; down[i] = false; return; }
        if (value >= 1) {
            if (!down[i]) offer(full, pedals);
            down[i] = true;
        } else if (value < 0.97f) down[i] = false;
        float at = (Math.min(value, STIFF) + 2 * Math.max(0, value - STIFF)) / pedalNotch;
        int passed = (int) (at - step[i] + Math.copySign(1e-3f, value - was));
        if (passed == 0) return;
        step[i] += passed;
        boolean quarter = (int) (value * 4) != (int) (was * 4);   // 25, 50 and 75 %
        offer(tick, pedals * (0.6f + 0.4f * value) * (quarter ? 1.35f : 1), PEDAL_MS * 100 * pedalNotch);
    }
}
