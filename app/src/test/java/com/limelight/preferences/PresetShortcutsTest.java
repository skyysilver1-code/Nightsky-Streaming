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

/** Nightsky: a preset's home screen shortcut applies that preset and starts the PC's Desktop. */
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

    private static final String HOST = "11111111-2222-3333-4444-555555555555";

    private static com.limelight.nvstream.http.ComputerDetails pc() {
        com.limelight.nvstream.http.ComputerDetails pc = new com.limelight.nvstream.http.ComputerDetails();
        pc.uuid = HOST;
        pc.name = "Rubylight";
        return pc;
    }

    @Test
    public void aShortcutWithAPcStartsItsDesktopThroughTheTrampoline() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        try (java.io.OutputStream out = com.limelight.utils.CacheHelper.openCacheFileForOutput(
                context.getCacheDir(), "applist", HOST)) {
            out.write(("<root status_code=\"200\"><App><AppTitle>Steam</AppTitle><ID>7</ID></App>" +
                    "<App><AppTitle>Desktop</AppTitle><ID>42</ID><UUID>00000000-0000-0000-0000-000000000042</UUID></App>" +
                    "</root>").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        CustomStreamPresets.save(context, "Couch");
        Intent shortcut = PresetShortcuts.intent(context, pc()).putExtra(PresetShortcuts.EXTRA_CUSTOM, "Couch");
        assertEquals(HOST, shortcut.getStringExtra(com.limelight.AppView.UUID_EXTRA));
        assertEquals("Desktop", shortcut.getStringExtra(com.limelight.Game.EXTRA_APP_NAME));
        assertEquals("42", shortcut.getStringExtra(com.limelight.Game.EXTRA_APP_ID));
        assertEquals("00000000-0000-0000-0000-000000000042", shortcut.getStringExtra(com.limelight.Game.EXTRA_APP_UUID));

        Intent stream = PresetShortcuts.streamIntent(context, shortcut);
        assertEquals(com.limelight.ShortcutTrampoline.class.getName(), stream.getComponent().getClassName());
        assertEquals(HOST, stream.getStringExtra(com.limelight.AppView.UUID_EXTRA));
        assertEquals("42", stream.getStringExtra(com.limelight.Game.EXTRA_APP_ID));
        assertFalse("the trampoline gets no preset", stream.hasExtra(PresetShortcuts.EXTRA_CUSTOM));

        var controller = Robolectric.buildActivity(PresetShortcutActivity.class, shortcut).create();
        assertEquals("Loaded Couch", ShadowToast.getTextOfLatestToast());
        Intent next = Shadows.shadowOf(controller.get()).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(com.limelight.ShortcutTrampoline.class.getName(), next.getComponent().getClassName());
        assertEquals("Desktop", next.getStringExtra(com.limelight.Game.EXTRA_APP_NAME));
    }

    @Test
    public void withoutASavedGameListTheDesktopIsFoundByName() {
        Context context = RuntimeEnvironment.getApplication();
        Intent shortcut = PresetShortcuts.intent(context, pc());
        assertEquals("Desktop", shortcut.getStringExtra(com.limelight.Game.EXTRA_APP_NAME));
        assertNull(shortcut.getStringExtra(com.limelight.Game.EXTRA_APP_ID));
        assertNull("no PC: the shortcut only opens the app", PresetShortcuts.streamIntent(context, PresetShortcuts.intent(context, null)));
    }

    @Test
    @Config(sdk = 25)
    public void noShortcutBeforeAndroid8() {
        assertFalse(PresetShortcuts.supported(RuntimeEnvironment.getApplication()));
        assertFalse(PresetShortcuts.pinCustom(RuntimeEnvironment.getApplication(), "Couch", null));
    }

    @Test
    public void aShortcutsNameIsTrimmedFallsBackAndFitsTheHomeScreen() {
        assertEquals("Couch", PresetShortcuts.label("  Couch ", "Fallback"));
        assertEquals("Fallback", PresetShortcuts.label("   ", "Fallback"));
        assertEquals(PresetShortcuts.NAME_MAX, PresetShortcuts.label("A very long shortcut name for the couch", "x").length());
        assertTrue(PresetShortcuts.pinned(RuntimeEnvironment.getApplication(), null).isEmpty());
        assertFalse("nothing to rename", PresetShortcuts.rename(RuntimeEnvironment.getApplication(), "preset:custom:Gone", "  "));
    }
}
