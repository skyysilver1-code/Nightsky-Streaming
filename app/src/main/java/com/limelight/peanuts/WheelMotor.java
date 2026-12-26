package com.limelight.peanuts;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;

/**
 * Nightsky: plays WheelFeel's effects on this device's vibration motor as single pulses. A stronger one is both longer and
 * harder: many motors play the same pulse at any amplitude, or their maker's own ticks at one strength, and there the
 * length alone is felt. Sent as the panel's other touch feedback is (ThorHaptics).
 */
final class WheelMotor implements WheelFeel.Motor {
    private final Context context;
    private final Vibrator vibrator;
    private final boolean amplitude;
    /** Each effect's length at no and at full strength, ms */
    private static final int[] SHORT_MS = {0, 8, 11, 15, 24}, LONG_MS = {0, 26, 32, 36, 55};

    WheelMotor(Context context) {
        this.context = context;
        Vibrator v = null;
        boolean amp = false;
        try {
            v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && !v.hasVibrator()) v = null;
            if (v != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) amp = v.hasAmplitudeControl();
        } catch (RuntimeException unavailable) {
            v = null;
        }
        vibrator = v;
        amplitude = amp;
    }

    /** Whether there is a motor at all */
    boolean there() { return vibrator != null; }

    static int length(int effect, float s) { return Math.round(SHORT_MS[effect] + (LONG_MS[effect] - SHORT_MS[effect]) * s); }
    /** 1..255; the hand feels the lower half of a motor's range as nearly nothing, so it starts above that */
    static int level(float s) { return Math.round(45 + 210 * (float) Math.pow(s, 1.2)); }

    @SuppressLint("MissingPermission")   // the manifest has VIBRATE
    @Override public int play(int effect, float strength) {
        float s = Math.max(0, Math.min(1, strength));
        int ms = length(effect, s);
        if (vibrator == null) return ms;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amplitude ? level(s) : VibrationEffect.DEFAULT_AMPLITUDE), attributes());
            else vibrator.vibrate(ms, attributes());
        } catch (RuntimeException unavailable) {
            // A motor that is missing or refused never holds the input up.
        }
        return ms;
    }

    /** Touch feedback; where Android's own is switched off, which would drop it, a game's: the wheel page has its own switch */
    @SuppressWarnings("deprecation")   // still what the system reads and writes
    private AudioAttributes attributes() {
        boolean touch = true;
        try { touch = Settings.System.getInt(context.getContentResolver(), Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0; }
        catch (RuntimeException unreadable) { /* taken as on */ }
        return touch ? TOUCH : GAME;
    }
    private static final AudioAttributes TOUCH = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(), GAME = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build();
}
