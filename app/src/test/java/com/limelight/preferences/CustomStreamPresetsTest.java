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
    @Test public void presetRestoresFrameTimingVrrAndDecodeQueue() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = settings.edit();
        FramePacingChoice.save(edit, FramePacingChoice.BALANCED_EVERY_FRAME);
        edit.putBoolean("checkbox_vrr", true).putBoolean("checkbox_real_vrr", false)
                .putString("list_decode_queue_frames", "4").apply();
        CustomStreamPresets.save(context, "Timing");
        settings.edit().putBoolean("checkbox_drop_late_frames", true).putBoolean("checkbox_host_frame_times", true)
                .putBoolean("checkbox_real_vrr", true).putString("list_decode_queue_frames", "15").apply();
        CustomStreamPresets.load(context, "Timing");
        assertEquals(FramePacingChoice.BALANCED_EVERY_FRAME, FramePacingChoice.read(settings));
        assertFalse(settings.getBoolean("checkbox_real_vrr", true));
        assertEquals("4", settings.getString("list_decode_queue_frames", ""));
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

    @Test public void presetsRoundTripNightjarStreamSettingsAndBothHevcKeys() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences usb = context.getSharedPreferences("usb_forwarding", Context.MODE_PRIVATE);
        settings.edit().putBoolean("checkbox_frame_warp", true)
                .putBoolean("checkbox_receive_coalescing", false).apply();
        usb.edit().putStringSet("auto", java.util.Set.of("controller")).apply();
        for (int mode : new int[] {PreferenceConfiguration.HEVC_LOW_LATENCY_AUTO,
                PreferenceConfiguration.HEVC_LOW_LATENCY_ON, PreferenceConfiguration.HEVC_LOW_LATENCY_OFF}) {
            SharedPreferences.Editor edit = settings.edit();
            PreferenceConfiguration.writeHevcLowLatencyMode(edit, mode);
            edit.apply();
            CustomStreamPresets.save(context, "mode" + mode);
        }
        for (int mode : new int[] {PreferenceConfiguration.HEVC_LOW_LATENCY_OFF,
                PreferenceConfiguration.HEVC_LOW_LATENCY_ON, PreferenceConfiguration.HEVC_LOW_LATENCY_AUTO}) {
            settings.edit().putBoolean("checkbox_frame_warp", false)
                    .putBoolean("checkbox_receive_coalescing", true).apply();
            usb.edit().remove("auto").apply();
            CustomStreamPresets.load(context, "mode" + mode);
            assertEquals(mode, PreferenceConfiguration.readHevcLowLatencyMode(settings));
            assertTrue(settings.getBoolean("checkbox_frame_warp", false));
            assertFalse(settings.getBoolean("checkbox_receive_coalescing", true));
            assertEquals(java.util.Set.of("controller"), usb.getStringSet("auto", java.util.Set.of()));
            assertFalse(CustomStreamPresets.selection(context).modified());
        }
    }

    @Test public void oldPresetMapsRetiredModesAndRecoversHevcOff() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences presets = context.getSharedPreferences("NightskyCustomPresets", Context.MODE_PRIVATE);
        SharedPreferences usb = context.getSharedPreferences("usb_forwarding", Context.MODE_PRIVATE);
        CustomStreamPresets.save(context, "Old");
        JSONObject saved = new JSONObject(presets.getString("preset.Old", ""));
        saved.remove("usb_forwarding");
        saved.getJSONObject("settings").put("frame_pacing", "precise-sync")
                .put("upscaling_mode", "nvsharpen").put("list_hevc_low_latency_mode", "off");
        saved.getJSONArray("settingsKeys").put("frame_pacing").put("upscaling_mode")
                .put("list_hevc_low_latency_mode");
        presets.edit().putString("preset.Old", saved.toString()).apply();
        usb.edit().putStringSet("auto", java.util.Set.of("current")).apply();

        CustomStreamPresets.load(context, "Old");
        assertEquals("balanced", settings.getString("frame_pacing", ""));
        assertEquals("off", settings.getString("upscaling_mode", ""));
        assertEquals(PreferenceConfiguration.HEVC_LOW_LATENCY_OFF,
                PreferenceConfiguration.readHevcLowLatencyMode(settings));
        assertEquals(java.util.Set.of("current"), usb.getStringSet("auto", java.util.Set.of()));
        assertFalse(CustomStreamPresets.selection(context).modified());
    }

    @Test public void savingAndLoadingPresetsLeavesBottomScreenPreferencesAlone() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences presets = context.getSharedPreferences("NightskyCustomPresets", Context.MODE_PRIVATE);
        String bindings = "thor_controls_bindings_v1";
        String theme = "thor_controls_theme_v2";
        String docked = "thor_controls_config_v1";
        settings.edit().putString(bindings, "{\"holdHideToQuit\":false}").putInt(theme, 3)
                .putString(docked, "old layout").putInt("seekbar_bitrate_kbps", 80_000).apply();
        CustomStreamPresets.save(context, "Fast");

        JSONObject saved = new JSONObject(presets.getString("preset.Fast", ""));
        assertFalse(saved.has(bindings));
        JSONObject values = saved.getJSONObject("settings");
        assertFalse(values.has(theme));
        assertFalse(values.has(docked));
        assertEquals(80_000, values.getInt("seekbar_bitrate_kbps"));
        assertTrue(CustomStreamPresets.settingKeys(context).contains(theme));

        // Older presets stored both a bindings snapshot and Thor keys among the global settings.
        saved.put(bindings, new JSONObject().put("holdHideToQuit", false));
        values.put(theme, 3).put(docked, "old layout");
        saved.getJSONArray("settingsKeys").put(theme).put(docked).put("thor_controls_display");
        presets.edit().putString("preset.Legacy", saved.toString()).apply();
        String currentBindings = "{\"holdHideToQuit\":true}";
        settings.edit().putString(bindings, currentBindings).putInt(theme, 6)
                .putString(docked, "new layout").putInt("thor_controls_display", 4)
                .putInt("seekbar_bitrate_kbps", 650_000).apply();

        for (String name : new String[] {"Fast", "Legacy"}) {
            CustomStreamPresets.load(context, name);
            assertEquals(currentBindings, settings.getString(bindings, ""));
            assertEquals(6, settings.getInt(theme, 0));
            assertEquals("new layout", settings.getString(docked, ""));
            assertEquals(4, settings.getInt("thor_controls_display", 0));
            assertEquals(80_000, settings.getInt("seekbar_bitrate_kbps", 0));
        }
    }

    @Test public void presetsLeaveTheBottomScreenPanelAndKeyboardAppearanceAlone() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences presets = context.getSharedPreferences("NightskyCustomPresets", Context.MODE_PRIVATE);
        String panel = "desktop_controls_config_v1";
        String oled = "floating_keyboard_oled";
        settings.edit().putString(panel, "{\"pointerSpeedPercent\":50}").putBoolean(oled, false)
                .putInt("seekbar_bitrate_kbps", 80_000).apply();
        CustomStreamPresets.save(context, "Fast");
        JSONObject saved = new JSONObject(presets.getString("preset.Fast", ""));
        assertFalse(saved.getJSONObject("settings").has(panel));
        assertFalse(saved.getJSONObject("settings").has(oled));
        assertTrue("the full settings import still carries them", CustomStreamPresets.settingKeys(context).contains(panel));

        // A preset from an older build that still captured them.
        saved.getJSONObject("settings").put(panel, "{\"pointerSpeedPercent\":50}").put(oled, false);
        saved.getJSONArray("settingsKeys").put(panel).put(oled);
        presets.edit().putString("preset.Legacy", saved.toString()).apply();
        settings.edit().putString(panel, "{\"pointerSpeedPercent\":140}").putBoolean(oled, true).apply();

        for (String name : new String[] {"Fast", "Legacy"}) {
            CustomStreamPresets.load(context, name);
            assertEquals("{\"pointerSpeedPercent\":140}", settings.getString(panel, ""));
            assertTrue(settings.getBoolean(oled, false));
            assertFalse("bottom-screen changes never mark a preset Custom", CustomStreamPresets.selection(context).modified());
        }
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
                .putBoolean("checkbox_yuv444", true).putBoolean("experimental_packed_444", true).apply();
        CustomStreamPresets.save(context, "Rows");
        settings.edit().putString("touch_mode", "direct").putString("picture_position", "center")
                .putString("video_scaling", "fit").putBoolean("checkbox_absolute_mouse_mode", false)
                .putBoolean("checkbox_capture_system_keys", false).putBoolean("checkbox_client_roaming", false)
                .putBoolean("checkbox_yuv444", false).putBoolean("experimental_packed_444", false).apply();
        assertTrue(CustomStreamPresets.selection(context).modified());
        CustomStreamPresets.load(context, "Rows");
        assertEquals("trackpad", settings.getString("touch_mode", ""));
        assertEquals("top_left", settings.getString("picture_position", ""));
        assertEquals("fill", settings.getString("video_scaling", ""));
        assertTrue(settings.getBoolean("checkbox_absolute_mouse_mode", false));
        assertTrue(settings.getBoolean("checkbox_capture_system_keys", false));
        assertTrue(settings.getBoolean("checkbox_client_roaming", false));
        assertTrue(settings.getBoolean("checkbox_yuv444", false));
        assertTrue(settings.getBoolean("experimental_packed_444", false));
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
