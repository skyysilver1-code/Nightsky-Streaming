package com.limelight.preferences;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

import org.json.JSONObject;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class,
        shadows = com.limelight.PcViewLifecycleTest.NoNativeMoonBridge.class,
        instrumentedPackages = "com.limelight.nvstream.jni")
public class CustomStreamPresetsTest {
    @Test public void presetRestoresFramePacingAndVrr() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = settings.edit();
        edit.putString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, FramePacingChoice.BALANCED);
        edit.putBoolean("checkbox_vrr", true).apply();
        CustomStreamPresets.save(context, "Timing");
        settings.edit().putString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, FramePacingChoice.CAP_FPS).apply();
        settings.edit().putBoolean("checkbox_vrr", false).apply();
        CustomStreamPresets.load(context, "Timing");
        assertEquals(FramePacingChoice.BALANCED, FramePacingChoice.read(settings));
        assertTrue(settings.getBoolean("checkbox_vrr", false));
    }

    @Test public void oldPresetFoldsRumbleAndMomentumAndKeepsBottomTheme() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences presets = context.getSharedPreferences("NightskyCustomPresets", Context.MODE_PRIVATE);
        CustomStreamPresets.save(context, "Old controls");
        JSONObject old = new JSONObject(presets.getString("preset.Old controls", ""));
        old.getJSONArray("settingsKeys").put("checkbox_disable_rumble").put("checkbox_trackpad_momentum")
                .put("thor_controls_theme_v2");
        old.getJSONObject("settings").put("checkbox_disable_rumble", true).put("checkbox_trackpad_momentum", true)
                .put("list_trackpad_momentum_glide", "long").put("thor_controls_theme_v2", 0);
        presets.edit().putString("preset.Old controls", old.toString()).apply();
        settings.edit().putInt("thor_controls_theme_v2", 7).apply();
        CustomStreamPresets.load(context, "Old controls");
        assertEquals("off", settings.getString("list_rumble_feel", ""));
        assertEquals("long", settings.getString("list_trackpad_momentum_glide", ""));
        assertEquals(7, settings.getInt("thor_controls_theme_v2", 0));
        assertFalse(CustomStreamPresets.selection(context).modified());
    }

    @Test public void loadingRestoresTheBitrateAndEachOverrideLayer() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences host = context.getSharedPreferences("HostStreamProfiles", Context.MODE_PRIVATE);
        SharedPreferences game = context.getSharedPreferences("AppStreamSettings", Context.MODE_PRIVATE);
        settings.edit().putString("video_format", "forcehevc").putInt("seekbar_bitrate_kbps", 80_000)
                .putBoolean("bitrate_user_set", true).putInt("sharp_picture_noise", 15).apply();
        host.edit().putString("pc", "saved-pc-values").apply();
        game.edit().putString("pc/id:1", "saved-game-values").apply();
        CustomStreamPresets.save(context, "HEVC");

        settings.edit().putString("video_format", "pyrowave").putInt("seekbar_bitrate_kbps", 650_000)
                .putInt("sharp_picture_noise", 70).putString("unrelated_metadata", "keep this").apply();
        host.edit().clear().apply();
        game.edit().clear().apply();
        CustomStreamPresets.load(context, "HEVC");

        assertEquals("forcehevc", settings.getString("video_format", ""));
        assertEquals(80_000, settings.getInt("seekbar_bitrate_kbps", 0));
        assertEquals(15, settings.getInt("sharp_picture_noise", 0));
        assertEquals("keep this", settings.getString("unrelated_metadata", ""));
        assertEquals("saved-pc-values", host.getString("pc", ""));
        assertEquals("saved-game-values", game.getString("pc/id:1", ""));
    }

    @Test public void presetsRoundTripNightjarStreamSettingsAndUsbForwarding() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences usb = context.getSharedPreferences("usb_forwarding", Context.MODE_PRIVATE);
        settings.edit().putBoolean("checkbox_frame_warp", true).apply();
        usb.edit().putStringSet("auto", java.util.Set.of("controller")).apply();
        CustomStreamPresets.save(context, "warp");
        settings.edit().putBoolean("checkbox_frame_warp", false).apply();
        usb.edit().remove("auto").apply();
        CustomStreamPresets.load(context, "warp");
        assertTrue(settings.getBoolean("checkbox_frame_warp", false));
        assertEquals(java.util.Set.of("controller"), usb.getStringSet("auto", java.util.Set.of()));
        assertFalse(CustomStreamPresets.selection(context).modified());
    }

    @Test public void oldPresetMapsRetiredModes() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences presets = context.getSharedPreferences("NightskyCustomPresets", Context.MODE_PRIVATE);
        SharedPreferences usb = context.getSharedPreferences("usb_forwarding", Context.MODE_PRIVATE);
        CustomStreamPresets.save(context, "Old");
        JSONObject saved = new JSONObject(presets.getString("preset.Old", ""));
        saved.remove("usb_forwarding");
        saved.getJSONObject("settings").put("frame_pacing", "precise-sync")
                .put("upscaling_mode", "nvsharpen");
        saved.getJSONArray("settingsKeys").put("frame_pacing").put("upscaling_mode");
        presets.edit().putString("preset.Old", saved.toString()).apply();
        usb.edit().putStringSet("auto", java.util.Set.of("current")).apply();

        CustomStreamPresets.load(context, "Old");
        assertEquals("balanced", settings.getString("frame_pacing", ""));
        assertEquals("off", settings.getString("upscaling_mode", ""));
        assertEquals(java.util.Set.of("current"), usb.getStringSet("auto", java.util.Set.of()));
        assertFalse(CustomStreamPresets.selection(context).modified());
    }

    @Test public void presetsKeepTheBottomScreenSettingsButNotItsAppearance() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences presets = context.getSharedPreferences("NightskyCustomPresets", Context.MODE_PRIVATE);
        String bindings = "thor_controls_bindings_v1";
        String theme = "thor_controls_theme_v2";
        String docked = "thor_controls_config_v1";
        String panel = "desktop_controls_config_v1";
        String oled = "floating_keyboard_oled";
        settings.edit().putString(bindings, "{\"screenPad\":true}").putString(docked, "docked A")
                .putString(panel, "{\"pointerSpeedPercent\":50}").putInt(theme, 3).putBoolean(oled, false)
                .putInt("thor_controls_display", 4).putInt("seekbar_bitrate_kbps", 80_000).apply();
        CustomStreamPresets.save(context, "Fast");

        JSONObject saved = new JSONObject(presets.getString("preset.Fast", ""));
        JSONObject values = saved.getJSONObject("settings");
        assertEquals("{\"screenPad\":true}", values.getString(bindings));
        assertEquals("docked A", values.getString(docked));
        assertEquals("{\"pointerSpeedPercent\":50}", values.getString(panel));
        assertFalse(values.has(theme));
        assertFalse(values.has(oled));
        assertFalse(values.has("thor_controls_display"));
        assertEquals(80_000, values.getInt("seekbar_bitrate_kbps"));
        assertTrue(CustomStreamPresets.settingKeys(context).contains(theme));

        // A preset from an older build that captured the appearance too still leaves it as it is.
        values.put(theme, 3).put(oled, false).put("thor_controls_display", 4);
        saved.getJSONArray("settingsKeys").put(theme).put(oled).put("thor_controls_display");
        presets.edit().putString("preset.Legacy", saved.toString()).apply();
        settings.edit().putString(bindings, "{\"screenPad\":false}").putString(docked, "docked B")
                .putString(panel, "{\"pointerSpeedPercent\":140}").putInt(theme, 6).putBoolean(oled, true)
                .putInt("thor_controls_display", 5).putInt("seekbar_bitrate_kbps", 650_000).apply();

        for (String name : new String[] {"Fast", "Legacy"}) {
            settings.edit().putString(bindings, "{\"screenPad\":false}").putString(docked, "docked B")
                    .putString(panel, "{\"pointerSpeedPercent\":140}").apply();
            CustomStreamPresets.load(context, name);
            assertEquals("{\"screenPad\":true}", settings.getString(bindings, ""));
            assertEquals("docked A", settings.getString(docked, ""));
            assertEquals("{\"pointerSpeedPercent\":50}", settings.getString(panel, ""));
            assertEquals(6, settings.getInt(theme, 0));
            assertTrue(settings.getBoolean(oled, false));
            assertEquals(5, settings.getInt("thor_controls_display", 0));
            assertEquals(80_000, settings.getInt("seekbar_bitrate_kbps", 0));
            assertFalse(CustomStreamPresets.selection(context).modified());
            settings.edit().putString(bindings, "{\"screenPad\":false}").apply();
            assertTrue("a changed bottom-screen setting marks the preset Custom",
                    CustomStreamPresets.selection(context).modified());
            settings.edit().putInt("seekbar_bitrate_kbps", 650_000).apply();
        }
    }

    @Test public void presetsKeepThePortraitSplitScreenSettings() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        settings.edit().putBoolean("checkbox_phone_split_controls", true).putInt("seekbar_phone_split_size", 45)
                .putBoolean("checkbox_phone_split_clear_cutout", false).putString("list_phone_split_desktop_size", "50").apply();
        CustomStreamPresets.save(context, "Portrait");
        settings.edit().putBoolean("checkbox_phone_split_controls", false).putInt("seekbar_phone_split_size", 30)
                .putBoolean("checkbox_phone_split_clear_cutout", true).putString("list_phone_split_desktop_size", "100").apply();
        CustomStreamPresets.load(context, "Portrait");
        assertTrue(settings.getBoolean("checkbox_phone_split_controls", false));
        assertEquals(45, settings.getInt("seekbar_phone_split_size", 0));
        assertFalse(settings.getBoolean("checkbox_phone_split_clear_cutout", true));
        assertEquals("50", settings.getString("list_phone_split_desktop_size", ""));
    }

    @Test public void aPresetFromAnOlderBuildWithoutLaterSectionsStillLoadsAndIsSelected() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences presets = context.getSharedPreferences("NightskyCustomPresets", Context.MODE_PRIVATE);
        settings.edit().putInt("seekbar_bitrate_kbps", 80_000).apply();
        CustomStreamPresets.save(context, "Old");
        JSONObject saved = new JSONObject(presets.getString("preset.Old", ""));
        saved.remove("gpu-drivers");
        saved.remove("StreamProfiles");
        presets.edit().putString("preset.Old", saved.toString()).apply();
        settings.edit().putInt("seekbar_bitrate_kbps", 650_000).apply();

        CustomStreamPresets.load(context, "Old");
        assertEquals(80_000, settings.getInt("seekbar_bitrate_kbps", 0));
        assertEquals(new CustomStreamPresets.Selection("Old", false), CustomStreamPresets.selection(context));
    }

    @Test public void renameMovesTheOriginalSnapshotAndRejectsExistingNamesIgnoringCase() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        settings.edit().putInt("seekbar_bitrate_kbps", 80_000).apply();
        CustomStreamPresets.save(context, "Fast");
        settings.edit().putInt("seekbar_bitrate_kbps", 650_000).apply();
        CustomStreamPresets.save(context, "High");

        assertFalse(CustomStreamPresets.rename(context, "Fast", "HIGH"));
        assertTrue(CustomStreamPresets.names(context).contains("Fast"));
        assertTrue(CustomStreamPresets.rename(context, "Fast", "FAST"));
        assertTrue(CustomStreamPresets.rename(context, "FAST", "Travel"));
        assertFalse(CustomStreamPresets.names(context).contains("Fast"));
        CustomStreamPresets.load(context, "Travel");
        assertEquals(80_000, settings.getInt("seekbar_bitrate_kbps", 0));
        CustomStreamPresets.load(context, "High");
        assertEquals(650_000, settings.getInt("seekbar_bitrate_kbps", 0));
    }
    @Test public void selectedPresetTracksChangesAndFollowsRenameAndDelete() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences host = context.getSharedPreferences("HostStreamProfiles", Context.MODE_PRIVATE);
        settings.edit().putInt("seekbar_bitrate_kbps", 80_000).apply();
        CustomStreamPresets.save(context, "Travel");
        assertNull(CustomStreamPresets.selection(context));

        CustomStreamPresets.load(context, "Travel");
        assertEquals(new CustomStreamPresets.Selection("Travel", false), CustomStreamPresets.selection(context));
        settings.edit().putString("thor_controls_bindings_v1", "{\"batteryColors\":true}").apply();
        settings.edit().putString("frame_pacing", "latency").apply();
        assertFalse(CustomStreamPresets.selection(context).modified());

        settings.edit().putString("frame_pacing", "balanced").apply();
        assertTrue(CustomStreamPresets.selection(context).modified());
        settings.edit().putString("frame_pacing", "latency").apply();
        assertFalse(CustomStreamPresets.selection(context).modified());
        host.edit().putString("pc", "changed").apply();
        assertTrue(CustomStreamPresets.selection(context).modified());

        CustomStreamPresets.rename(context, "Travel", "Away");
        assertEquals(new CustomStreamPresets.Selection("Away", true), CustomStreamPresets.selection(context));
        CustomStreamPresets.save(context, "Away");
        assertFalse(CustomStreamPresets.selection(context).modified());
        CustomStreamPresets.delete(context, "Away");
        assertNull(CustomStreamPresets.selection(context));
    }


    @Test public void presetsKeepTheRowsThatOpenAPickerOrDialog() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        settings.edit().putString("touch_mode", "trackpad").putString("picture_position", "top_left")
                .putString("video_scaling", "fill").putBoolean("checkbox_absolute_mouse_mode", true)
                .putBoolean("checkbox_capture_system_keys", true).putBoolean("checkbox_client_roaming", true)
                .putBoolean("checkbox_yuv444", true).apply();
        CustomStreamPresets.save(context, "Rows");
        settings.edit().putString("touch_mode", "direct").putString("picture_position", "center")
                .putString("video_scaling", "fit").putBoolean("checkbox_absolute_mouse_mode", false)
                .putBoolean("checkbox_capture_system_keys", false).putBoolean("checkbox_client_roaming", false)
                .putBoolean("checkbox_yuv444", false).apply();
        CustomStreamPresets.load(context, "Rows");
        assertEquals("trackpad", settings.getString("touch_mode", ""));
        assertEquals("top_left", settings.getString("picture_position", ""));
        assertEquals("fill", settings.getString("video_scaling", ""));
        assertTrue(settings.getBoolean("checkbox_absolute_mouse_mode", false));
        assertTrue(settings.getBoolean("checkbox_capture_system_keys", false));
        assertTrue(settings.getBoolean("checkbox_client_roaming", false));
        assertTrue(settings.getBoolean("checkbox_yuv444", false));
        assertFalse(CustomStreamPresets.selection(context).modified());
    }

    @Test public void presetsLeaveTheStreamMenuAndAppSettingsAlone() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences presets = context.getSharedPreferences("NightskyCustomPresets", Context.MODE_PRIVATE);
        String[] menu = {"list_control_center_scale", "list_guide_menu_hold", "checkbox_floating_menu_button",
                "list_stream_menu_button_y"};
        String[] app = {"theme", "checkbox_small_icon_mode", "checkbox_quick_resume", "checkbox_check_updates",
                "checkbox_show_debug_settings"};
        settings.edit().putString("list_control_center_scale", "130").putString("list_guide_menu_hold", "500")
                .putBoolean("checkbox_floating_menu_button", true).putString("list_stream_menu_button_y", "quit")
                .putString("theme", "dark").putBoolean("checkbox_small_icon_mode", true)
                .putBoolean("checkbox_quick_resume", true).putBoolean("checkbox_check_updates", false)
                .putBoolean("checkbox_show_debug_settings", true).putInt("seekbar_bitrate_kbps", 80_000).apply();
        CustomStreamPresets.save(context, "Stream");
        JSONObject saved = new JSONObject(presets.getString("preset.Stream", ""));
        JSONObject values = saved.getJSONObject("settings");
        for (String key : menu) assertFalse(key, values.has(key));
        for (String key : app) assertFalse(key, values.has(key));
        assertEquals(80_000, values.getInt("seekbar_bitrate_kbps"));

        // A preset from an older build that still captured them.
        values.put("list_control_center_scale", "100").put("theme", "light").put("checkbox_quick_resume", false);
        saved.getJSONArray("settingsKeys").put("list_control_center_scale").put("theme").put("checkbox_quick_resume");
        presets.edit().putString("preset.Legacy", saved.toString()).apply();

        for (String name : new String[] {"Stream", "Legacy"}) {
            CustomStreamPresets.load(context, name);
            assertEquals("130", settings.getString("list_control_center_scale", ""));
            assertEquals("quit", settings.getString("list_stream_menu_button_y", ""));
            assertEquals("dark", settings.getString("theme", ""));
            assertTrue(settings.getBoolean("checkbox_small_icon_mode", false));
            assertTrue(settings.getBoolean("checkbox_quick_resume", false));
            assertFalse(CustomStreamPresets.selection(context).modified());
        }
        assertTrue("the full settings import still carries them", CustomStreamPresets.settingKeys(context).contains("theme"));
    }
}
