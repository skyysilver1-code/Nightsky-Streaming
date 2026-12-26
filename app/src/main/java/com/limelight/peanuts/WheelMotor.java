package com.limelight.peanuts;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * Nightsky: plays WheelFeel's effects on this device's vibration motor: the motor maker's own short effects where it has
 * them, else a short pulse as strong as the motor can be told, else one as long as it is to be strong.
 */
final class WheelMotor implements WheelFeel.Motor {
    private final Vibrator vibrator;
    private final boolean amplitude;
    private final int[] primitive = new int[5];   // VibrationEffect.Composition's for each effect, 0: a pulse
    private static final int[] PULSE_MS = {0, 10, 14, 16, 30};

    @SuppressLint("InlinedApi")   // each used from its API level on
    WheelMotor(Context context) {
        Vibrator v = null;
        boolean amp = false;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager m = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                v = m == null ? null : m.getDefaultVibrator();
            } else v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && !v.hasVibrator()) v = null;
            if (v != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) amp = v.hasAmplitudeControl();
            if (v != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                boolean s = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
                int tick = has(v, VibrationEffect.Composition.PRIMITIVE_TICK), click = has(v, VibrationEffect.Composition.PRIMITIVE_CLICK);
                int low = s ? has(v, VibrationEffect.Composition.PRIMITIVE_LOW_TICK) : 0, thud = s ? has(v, VibrationEffect.Composition.PRIMITIVE_THUD) : 0;
                primitive[WheelFeel.TICK] = tick;
                primitive[WheelFeel.LOW_TICK] = low != 0 ? low : tick;
                primitive[WheelFeel.CLICK] = click;
                primitive[WheelFeel.THUD] = thud != 0 ? thud : click;
            }
        } catch (RuntimeException unavailable) {
            v = null;
        }
        vibrator = v;
        amplitude = amp;
    }

    @SuppressLint("NewApi")
    private static int has(Vibrator v, int id) { return v.areAllPrimitivesSupported(id) ? id : 0; }

    @SuppressLint("MissingPermission")   // the manifest has VIBRATE
    @Override public void play(int effect, float strength) {
        if (vibrator == null) return;
        float s = Math.max(0, Math.min(1, strength));
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) { vibrator.vibrate(pulse(effect, s), audio()); return; }
            VibrationEffect e;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && primitive[effect] != 0)
                e = VibrationEffect.startComposition().addPrimitive(primitive[effect], 0.15f + 0.85f * s).compose();
            else if (amplitude) e = VibrationEffect.createOneShot(PULSE_MS[effect], Math.round(40 + 215 * s));
            else e = VibrationEffect.createOneShot(pulse(effect, s), VibrationEffect.DEFAULT_AMPLITUDE);
            // As the game's rumble: the wheel's own switch decides, not the system's touch feedback.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) vibrator.vibrate(e, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA));
            else vibrator.vibrate(e, audio());
        } catch (RuntimeException unavailable) {
            // A motor that is missing or refused never holds the input up.
        }
    }

    /** Without amplitude control a stronger effect is a longer one */
    private static long pulse(int effect, float s) { return Math.round(PULSE_MS[effect] * (0.6f + 0.8f * s)); }

    private static AudioAttributes audio() { return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build(); }
}
