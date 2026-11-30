package com.limelight.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import com.limelight.binding.video.UpscalingPolicy;

/** The Home slider reads and writes the percentage for the selected filter. */
public final class SharpeningStrengthPreference extends SeekBarPreference {
    public SharpeningStrengthPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    static String key(UpscalingPolicy.Mode mode) {
        String legacy = PreferenceConfiguration.UPSCALING_SHARPNESS_PREF_STRING;
        return mode.isSharpening() ? legacy + "_" + mode.value : legacy;
    }

    static int read(SharedPreferences prefs, UpscalingPolicy.Mode mode, int defaultValue) {
        int legacy = prefs.getInt(PreferenceConfiguration.UPSCALING_SHARPNESS_PREF_STRING, defaultValue);
        return Math.max(0, Math.min(100, prefs.getInt(key(mode), legacy)));
    }

    private UpscalingPolicy.Mode mode() {
        return UpscalingPolicy.Mode.fromPreference(getSharedPreferences()
                .getString(PreferenceConfiguration.UPSCALING_PREF_STRING, "off"));
    }

    @Override protected int getPersistedInt(int defaultValue) {
        return shouldPersist() ? read(getSharedPreferences(), mode(), defaultValue) : defaultValue;
    }

    @Override protected boolean persistInt(int value) {
        if (!shouldPersist()) return false;
        getSharedPreferences().edit().putInt(key(mode()), value).apply();
        return true;
    }
}
