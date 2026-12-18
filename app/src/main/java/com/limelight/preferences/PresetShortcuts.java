package com.limelight.preferences;

import android.annotation.TargetApi;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.preference.PreferenceManager;
import android.view.Display;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.video.DisplayFrameRatePolicy;

import java.util.Collections;

/**
 * Nightsky: home screen shortcuts that apply a preset, a saved custom one or a built-in one, and
 * open the app. The shortcut starts {@link PresetShortcutActivity}, which is not exported: only the
 * launcher, on this app's behalf, can switch presets this way.
 */
public final class PresetShortcuts {
    static final String EXTRA_CUSTOM = "com.limelight.preset.CUSTOM";
    static final String EXTRA_BUILT_IN = "com.limelight.preset.BUILT_IN";
    static final String CUSTOM_ID = "preset:custom:";
    static final String BUILT_IN_ID = "preset:builtin:";

    private PresetShortcuts() {}

    /** Whether the launcher takes pinned shortcuts (Android 8 and later, and a launcher that allows them). */
    public static boolean supported(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        return manager != null && manager.isRequestPinShortcutSupported();
    }

    /** Asks the launcher to pin a shortcut that loads the saved preset name. */
    public static boolean pinCustom(Context context, String name) {
        return pin(context, CUSTOM_ID + name, name, intent(context).putExtra(EXTRA_CUSTOM, name));
    }

    /** Asks the launcher to pin a shortcut that applies a built-in preset. */
    public static boolean pinBuiltIn(Context context, StreamPreset preset) {
        return pin(context, BUILT_IN_ID + preset.name(), builtInLabel(context, preset),
                intent(context).putExtra(EXTRA_BUILT_IN, preset.name()));
    }

    /** A saved preset that was deleted or renamed: its shortcut says so instead of loading nothing. */
    public static void customGone(Context context, String name, CharSequence reason) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return;
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        if (manager == null) return;
        try {
            manager.disableShortcuts(Collections.singletonList(CUSTOM_ID + name), reason);
        } catch (RuntimeException e) {
            LimeLog.warning("Could not disable a preset shortcut: " + e.getClass().getSimpleName());
        }
    }

    static String builtInLabel(Context context, StreamPreset preset) {
        // "Native (recommended)" is named "Native" on the home screen.
        return context.getResources().getStringArray(R.array.stream_preset_names)[preset.ordinal()]
                .replaceFirst(" \\(.*\\)$", "");
    }

    static Intent intent(Context context) {
        // A shortcut's intent needs an action.
        return new Intent(context, PresetShortcutActivity.class).setAction(Intent.ACTION_VIEW);
    }

    @TargetApi(Build.VERSION_CODES.O)
    private static boolean pin(Context context, String id, String label, Intent intent) {
        if (!supported(context)) return false;
        ShortcutInfo info = new ShortcutInfo.Builder(context, id)
                .setIntent(intent)
                .setShortLabel(label)
                .setLongLabel(context.getString(R.string.preset_shortcut_long_label, label))
                .setIcon(Icon.createWithResource(context, R.drawable.ic_preset_scut))
                .build();
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        try {
            // A shortcut pinned before (and disabled when its preset went) is live again for the preset now saved.
            manager.enableShortcuts(Collections.singletonList(id));
            manager.updateShortcuts(Collections.singletonList(info));
        } catch (RuntimeException e) {
            LimeLog.warning("Could not refresh a preset shortcut: " + e.getClass().getSimpleName());
        }
        try {
            return manager.requestPinShortcut(info, null);
        } catch (RuntimeException e) {
            LimeLog.warning("Could not pin a preset shortcut: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * Applies the preset a shortcut's intent names and returns the message to show: the preset
     * loaded, gone, or that it could not be applied.
     */
    static String run(Context context, Intent intent) {
        String custom = intent == null ? null : intent.getStringExtra(EXTRA_CUSTOM);
        String builtIn = intent == null ? null : intent.getStringExtra(EXTRA_BUILT_IN);
        try {
            if (custom != null) {
                if (!CustomStreamPresets.names(context).contains(custom)) {
                    return context.getString(R.string.preset_shortcut_missing, custom);
                }
                CustomStreamPresets.load(context, custom);
                return context.getString(R.string.custom_preset_loaded, custom);
            }
            if (builtIn != null) {
                StreamPreset preset = StreamPreset.valueOf(builtIn);
                String nativeResolution = PreferenceConfiguration.nativeResolution(context);
                if (nativeResolution == null) return context.getString(R.string.custom_preset_failed);
                Display display = PreferenceConfiguration.activeDisplay(context);
                float refresh = display == null ? 60f : DisplayFrameRatePolicy.maxRefreshRate(display);
                preset.apply(PreferenceManager.getDefaultSharedPreferences(context), nativeResolution, refresh,
                        DisplayFrameRatePolicy.vrrOffered(context));
                return context.getString(R.string.custom_preset_loaded, builtInLabel(context, preset));
            }
        } catch (Exception e) {
            LimeLog.warning("Preset shortcut failed: " + e.getClass().getSimpleName());
        }
        return context.getString(R.string.custom_preset_failed);
    }
}
