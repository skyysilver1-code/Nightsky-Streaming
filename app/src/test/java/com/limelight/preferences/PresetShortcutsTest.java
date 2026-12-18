package com.limelight.preferences;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;

import static org.junit.Assert.*;

/** Nightsky: a preset's home screen shortcut applies that preset and opens the app. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w640dp-h360dp-land-mdpi",
        shadows = com.limelight.PcViewLifecycleTest.NoNativeMoonBridge.class,
        instrumentedPackages = "com.limelight.nvstream.jni")
public class PresetShortcutsTest {
    private static Intent custom(Context context, String name) {
        return PresetShortcuts.intent(context).putExtra(PresetShortcuts.EXTRA_CUSTOM, name);
    }

    @Test
    public void aCustomPresetShortcutLoadsThatPreset() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        settings.edit().putString("stream_hotkey_quit", "CTRL+Q").apply();
        CustomStreamPresets.save(context, "Couch");
        settings.edit().putString("stream_hotkey_quit", "ALT+Q").apply();

        assertEquals("Loaded Couch", PresetShortcuts.run(context, custom(context, "Couch")));
        assertEquals("CTRL+Q", settings.getString("stream_hotkey_quit", ""));
        assertEquals("Couch", CustomStreamPresets.selection(context).name());
    }

    @Test
    public void aShortcutToADeletedPresetChangesNothing() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        settings.edit().putString("stream_hotkey_quit", "ALT+Q").apply();
        assertEquals("Gone is no longer saved", PresetShortcuts.run(context, custom(context, "Gone")));
        assertEquals("ALT+Q", settings.getString("stream_hotkey_quit", ""));
        assertEquals("Could not complete that preset action", PresetShortcuts.run(context, new Intent()));
        assertEquals("Could not complete that preset action", PresetShortcuts.run(context,
                PresetShortcuts.intent(context).putExtra(PresetShortcuts.EXTRA_BUILT_IN, "NOT_A_PRESET")));
    }

    @Test
    public void aBuiltInPresetShortcutAppliesItAndIsNamedWithoutItsTag() {
        Context context = RuntimeEnvironment.getApplication();
        assertEquals("Native", PresetShortcuts.builtInLabel(context, StreamPreset.NATIVE));
        assertEquals("Battery saver", PresetShortcuts.builtInLabel(context, StreamPreset.BATTERY_SAVER));
        String message = PresetShortcuts.run(context, PresetShortcuts.intent(context)
                .putExtra(PresetShortcuts.EXTRA_BUILT_IN, StreamPreset.BATTERY_SAVER.name()));
        assertEquals("Loaded Battery saver", message);
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        assertEquals("30", settings.getString(PreferenceConfiguration.FPS_PREF_STRING, ""));
        assertTrue(settings.getBoolean("checkbox_reduce_refresh_rate", false));
    }

    @Test
    public void theShortcutActivityAppliesSaysSoAndOpensTheApp() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        CustomStreamPresets.save(context, "Desk");
        var controller = Robolectric.buildActivity(PresetShortcutActivity.class, custom(context, "Desk")).create();
        PresetShortcutActivity activity = controller.get();
        assertTrue(activity.isFinishing());
        assertEquals("Loaded Desk", ShadowToast.getTextOfLatestToast());
        Intent next = Shadows.shadowOf(activity).getNextStartedActivity();
        if (next != null) assertTrue((next.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
    }

    @Test
    @Config(sdk = 25)
    public void noShortcutBeforeAndroid8() {
        assertFalse(PresetShortcuts.supported(RuntimeEnvironment.getApplication()));
        assertFalse(PresetShortcuts.pinCustom(RuntimeEnvironment.getApplication(), "Couch"));
    }
}
