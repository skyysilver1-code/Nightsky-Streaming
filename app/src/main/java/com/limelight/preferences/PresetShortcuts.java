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

import com.limelight.AppView;
import com.limelight.Game;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.ShortcutTrampoline;
import com.limelight.binding.video.DisplayFrameRatePolicy;
import com.limelight.computers.ComputerDatabaseManager;
import com.limelight.computers.HostCapabilityCache;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvApp;
import com.limelight.nvstream.http.NvHTTP;
import com.limelight.utils.CacheHelper;

import java.io.InputStream;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Nightsky: home screen shortcuts that apply a preset, a saved custom one or a built-in one, and
 * start the Desktop app of a PC straight away (or open Nightsky when no PC is saved). The shortcut
 * starts {@link PresetShortcutActivity}, which is not exported: only the launcher, on this app's
 * behalf, can switch presets this way. It hands the stream to {@link ShortcutTrampoline}, as a
 * game's own shortcut does.
 */
public final class PresetShortcuts {
    static final String EXTRA_CUSTOM = "com.limelight.preset.CUSTOM";
    static final String EXTRA_BUILT_IN = "com.limelight.preset.BUILT_IN";
    static final String CUSTOM_ID = "preset:custom:";
    static final String BUILT_IN_ID = "preset:builtin:";
    /** The PC app these shortcuts start: Sunshine's and Apollo's whole-screen stream. */
    static final String DESKTOP = "Desktop";

    private PresetShortcuts() {}

    /** Whether the launcher takes pinned shortcuts (Android 8 and later, and a launcher that allows them). */
    public static boolean supported(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        return manager != null && manager.isRequestPinShortcutSupported();
    }

    /** The saved PCs a shortcut can start the Desktop of, in the order the database lists them. */
    public static List<ComputerDetails> computers(Context context) {
        List<ComputerDetails> out = new ArrayList<>();
        ComputerDatabaseManager db = new ComputerDatabaseManager(context);
        try {
            for (ComputerDetails computer : db.getAllComputers()) {
                if (computer.uuid != null && !computer.uuid.isEmpty()) out.add(computer);
            }
        } finally {
            db.close();
        }
        return out;
    }

    /** Asks the launcher to pin a shortcut that loads the saved preset name and starts computer's Desktop. */
    public static boolean pinCustom(Context context, String name, ComputerDetails computer) {
        return pinCustom(context, name, computer, name);
    }

    /** As {@link #pinCustom(Context, String, ComputerDetails)}, named label on the home screen. */
    public static boolean pinCustom(Context context, String name, ComputerDetails computer, String label) {
        return pin(context, CUSTOM_ID + name + idSuffix(computer), label(label, name), computer,
                intent(context, computer).putExtra(EXTRA_CUSTOM, name));
    }

    /** Asks the launcher to pin a shortcut that applies a built-in preset and starts computer's Desktop. */
    public static boolean pinBuiltIn(Context context, StreamPreset preset, ComputerDetails computer) {
        return pinBuiltIn(context, preset, computer, builtInLabel(context, preset));
    }

    /** As {@link #pinBuiltIn(Context, StreamPreset, ComputerDetails)}, named label on the home screen. */
    public static boolean pinBuiltIn(Context context, StreamPreset preset, ComputerDetails computer, String label) {
        return pin(context, BUILT_IN_ID + preset.name() + idSuffix(computer), label(label, builtInLabel(context, preset)), computer,
                intent(context, computer).putExtra(EXTRA_BUILT_IN, preset.name()));
    }

    /** The longest name a shortcut takes: launchers show about a dozen characters under an icon. */
    public static final int NAME_MAX = 25;

    static String label(String label, String fallback) {
        String t = label == null ? "" : label.trim();
        if (t.isEmpty()) t = fallback;
        return t.length() > NAME_MAX ? t.substring(0, NAME_MAX) : t;
    }

    /** One of this app's pinned preset shortcuts, as the rename list shows it. */
    public static final class Pinned {
        public final String id, label;
        Pinned(String id, String label) { this.id = id; this.label = label; }
    }

    /** The preset shortcuts on the home screen now (live ones: a deleted preset's are left out), optionally only a saved preset's. */
    public static List<Pinned> pinned(Context context, String customName) {
        List<Pinned> out = new ArrayList<>();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return out;
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        if (manager == null) return out;
        try {
            for (ShortcutInfo info : manager.getPinnedShortcuts()) {
                String id = info.getId();
                boolean mine = customName == null ? id.startsWith(CUSTOM_ID) || id.startsWith(BUILT_IN_ID)
                        : id.equals(CUSTOM_ID + customName) || id.startsWith(CUSTOM_ID + customName + "@");
                if (!mine || !info.isEnabled()) continue;
                CharSequence label = info.getShortLabel();
                out.add(new Pinned(id, label == null ? "" : label.toString()));
            }
        } catch (RuntimeException e) {
            LimeLog.warning("Could not list preset shortcuts: " + e.getClass().getSimpleName());
        }
        return out;
    }

    /** Renames a pinned preset shortcut on the home screen; false when the launcher would not. */
    public static boolean rename(Context context, String id, String label) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false;
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        String name = label(label, "");
        if (manager == null || name.isEmpty()) return false;
        try {
            // Only what is set is changed: the shortcut keeps its intent and icon.
            return manager.updateShortcuts(Collections.singletonList(new ShortcutInfo.Builder(context, id)
                    .setShortLabel(name).setLongLabel(name).build()));
        } catch (RuntimeException e) {
            LimeLog.warning("Could not rename a preset shortcut: " + e.getClass().getSimpleName());
            return false;
        }
    }

    // One shortcut per preset and PC; a preset pinned for two PCs is two shortcuts.
    private static String idSuffix(ComputerDetails computer) {
        return computer == null ? "" : "@" + computer.uuid;
    }

    /** A saved preset that was deleted or renamed: its shortcuts say so instead of loading nothing. */
    public static void customGone(Context context, String name, CharSequence reason) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return;
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        if (manager == null) return;
        try {
            List<String> ids = new ArrayList<>();
            ids.add(CUSTOM_ID + name);
            for (ShortcutInfo info : manager.getPinnedShortcuts()) {
                if (info.getId().startsWith(CUSTOM_ID + name + "@")) ids.add(info.getId());
            }
            manager.disableShortcuts(ids, reason);
        } catch (RuntimeException e) {
            LimeLog.warning("Could not disable a preset shortcut: " + e.getClass().getSimpleName());
        }
    }

    public static String builtInLabel(Context context, StreamPreset preset) {
        // "Native (recommended)" is named "Native" on the home screen.
        return context.getResources().getStringArray(R.array.stream_preset_names)[preset.ordinal()]
                .replaceFirst(" \\(.*\\)$", "");
    }

    static Intent intent(Context context) {
        // A shortcut's intent needs an action.
        return new Intent(context, PresetShortcutActivity.class).setAction(Intent.ACTION_VIEW);
    }

    /**
     * The shortcut's intent: the preset to apply, then computer's Desktop to start, with the
     * extras a game shortcut gives {@link ShortcutTrampoline}. The Desktop is taken from the PC's
     * saved game list (its id and UUID survive a rename); without one, the trampoline looks it up
     * by name when the shortcut is used.
     */
    static Intent intent(Context context, ComputerDetails computer) {
        Intent intent = intent(context);
        if (computer == null) return intent;
        intent.putExtra(AppView.UUID_EXTRA, computer.uuid).putExtra(AppView.NAME_EXTRA, computer.displayName());
        NvApp desktop = desktopApp(context, computer.uuid);
        if (desktop == null) {
            intent.putExtra(Game.EXTRA_APP_NAME, DESKTOP);
        } else {
            intent.putExtra(Game.EXTRA_APP_NAME, desktop.getAppName())
                    .putExtra(Game.EXTRA_APP_ID, Integer.toString(desktop.getAppId()))
                    .putExtra(Game.EXTRA_APP_HDR, desktop.isHdrSupported())
                    .putExtra(Game.EXTRA_APP_UUID, desktop.getAppUuid());
        }
        return intent;
    }

    /** The PC's Desktop app from its saved game list, or null when the list or the app is missing. */
    static NvApp desktopApp(Context context, String uuid) {
        try (InputStream in = CacheHelper.openCacheFileForInput(context.getCacheDir(), "applist", uuid)) {
            String raw = CacheHelper.readInputStreamToString(in);
            if (raw.isEmpty()) return null;
            for (NvApp app : NvHTTP.getAppListByReader(new StringReader(raw), HostCapabilityCache.load(context, uuid))) {
                if (DESKTOP.equalsIgnoreCase(app.getAppName().trim()) && app.getAppId() >= 0
                        && app.getRole() == NvApp.Role.STREAM) {
                    return app;
                }
            }
        } catch (Exception e) {
            // No saved list yet: the name is enough.
        }
        return null;
    }

    /** The trampoline intent that starts the stream a shortcut names, or null for one that only opens the app. */
    static Intent streamIntent(Context context, Intent shortcut) {
        if (shortcut == null || shortcut.getStringExtra(AppView.UUID_EXTRA) == null) return null;
        Intent stream = new Intent(shortcut).setClass(context, ShortcutTrampoline.class).setAction(Intent.ACTION_DEFAULT);
        stream.removeExtra(EXTRA_CUSTOM);
        stream.removeExtra(EXTRA_BUILT_IN);
        return stream;
    }

    @TargetApi(Build.VERSION_CODES.O)
    private static boolean pin(Context context, String id, String label, ComputerDetails computer, Intent intent) {
        if (!supported(context)) return false;
        ShortcutInfo info = new ShortcutInfo.Builder(context, id)
                .setIntent(intent)
                .setShortLabel(label)
                .setLongLabel(computer == null ? context.getString(R.string.preset_shortcut_long_label, label)
                        : context.getString(R.string.preset_shortcut_desktop_label, label, computer.displayName()))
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
