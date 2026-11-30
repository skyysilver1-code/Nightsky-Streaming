package com.limelight.preferences;

import android.content.Context;
import android.preference.PreferenceManager;

import com.limelight.binding.video.UpscalingPolicy;
import com.limelight.computers.HostCapabilityCache;

/** Stores sharpening choices in the existing stream-settings layers. */
public final class ThorCasSettings {
    private ThorCasSettings() { }
    public static UpscalingPolicy.Mode mode(Context context, String pc, String app, int appId) {
        if (pc == null || pc.isEmpty()) {
            return UpscalingPolicy.Mode.fromPreference(PreferenceManager.getDefaultSharedPreferences(context)
                    .getString(PreferenceConfiguration.UPSCALING_PREF_STRING, "off"));
        }
        return PreferenceConfiguration.readPreferences(context, pc, HostCapabilityCache.load(context, pc),
                app, appId, null).upscalingMode;
    }

    /** Syncs Home settings and keeps this stream's effective setting consistent with that choice. */
    public static void saveMode(Context context, String pc, String app, int appId, UpscalingPolicy.Mode choice) {
        if (choice != UpscalingPolicy.Mode.OFF && !choice.isSharpening()) return;
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(PreferenceConfiguration.UPSCALING_PREF_STRING, choice.value).apply();
        if (pc == null || pc.isEmpty() || mode(context, pc, app, appId) == choice) return;
        if ((app != null && !app.isEmpty()) || appId > 0) {
            HostStreamProfile profile = AppStreamSettings.load(context, pc, app, appId);
            profile.upscalingMode = choice;
            AppStreamSettings.save(context, pc, app, appId, profile);
        } else {
            HostStreamProfile profile = HostStreamProfile.load(context, pc);
            if (profile == null) profile = new HostStreamProfile();
            profile.upscalingMode = choice;
            profile.save(context, pc);
        }
    }

    public static int strength(Context context, String pc, String app, int appId, UpscalingPolicy.Mode mode) {
        if (pc == null || pc.isEmpty()) {
            return SharpeningStrengthPreference.read(PreferenceManager.getDefaultSharedPreferences(context), mode, 50);
        }
        PreferenceConfiguration config = PreferenceConfiguration.readPreferences(context, pc,
                HostCapabilityCache.load(context, pc), app, appId, null);
        return config.layers.sharpeningStrength(mode, config.defaultSharpness(mode));
    }

    public static void save(Context context, String pc, String app, int appId, int percent) {
        save(context, pc, app, appId, UpscalingPolicy.Mode.OFF, percent);
    }

    public static void save(Context context, String pc, String app, int appId, UpscalingPolicy.Mode mode, int percent) {
        int value = Math.max(0, Math.min(100, percent));
        boolean hasPc = pc != null && !pc.isEmpty();
        if (mode.isSharpening() || !hasPc) {
            PreferenceManager.getDefaultSharedPreferences(context).edit()
                    .putInt(SharpeningStrengthPreference.key(mode), value).apply();
        }
        if (hasPc) {
            if ((app != null && !app.isEmpty()) || appId > 0) {
                HostStreamProfile profile = AppStreamSettings.load(context, pc, app, appId);
                profile.setSharpeningStrength(mode, value);
                AppStreamSettings.save(context, pc, app, appId, profile);
            } else {
                HostStreamProfile profile = HostStreamProfile.load(context, pc);
                if (profile == null) profile = new HostStreamProfile();
                profile.setSharpeningStrength(mode, value);
                profile.save(context, pc);
            }
        }
    }
}
