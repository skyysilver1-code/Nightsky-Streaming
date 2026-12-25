package com.limelight.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.XmlResourceParser;
import android.preference.PreferenceManager;

import com.limelight.R;
import com.limelight.binding.usb.UsbForwarding;
import com.limelight.ui.AppTheme;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/** User-named snapshots of settings and the override layers that affect a stream launch. */
public final class CustomStreamPresets {
    private static final String STORAGE = "NightskyCustomPresets";
    private static final String ITEM = "preset.";
    private static final String SELECTED = "selected";
    private static final String HOST = HostStreamProfile.PREFERENCES;
    private static final String GAME = AppStreamSettings.PREFERENCES;
    private static final String DEFAULTS = "settings";
    private static final String SETTINGS_KEYS = "settingsKeys";
    private static final String GPU_DRIVERS = "gpu-drivers";
    /** The overlay opacity of presets saved up to Build 405. */
    private static final String RETIRED_OVERLAY_OPACITY = "performance_overlay_opacity";
    /** Input and overlay choices the editors keep in the settings file without a row that has a default. */
    private static final String INPUT_EXTRAS = "inputExtras";
    private static final Set<String> INPUT_EXTRA_KEYS = Set.of(
            com.limelight.binding.input.touch.FingerShortcuts.PREF, com.limelight.binding.input.KeyboardShortcuts.PREF,
            com.limelight.binding.video.PerformanceHudConfig.PREF_STYLE,
            com.limelight.binding.video.PerformanceHudConfig.PREF_STYLE_CUSTOMIZED,
            com.limelight.binding.video.PerformanceHudConfig.PREF_METRICS_MASK,
            com.limelight.binding.video.PerformanceHudConfig.PREF_HDR_CONTRAST,
            com.limelight.binding.video.PerformanceHudConfig.PREF_CUSTOM_POS_ENABLED,
            com.limelight.binding.video.PerformanceHudConfig.PREF_CUSTOM_POS_X,
            com.limelight.binding.video.PerformanceHudConfig.PREF_CUSTOM_POS_Y);
    private static final Set<String> USB_SETTINGS = Set.of(UsbForwarding.AUTO_KEY);
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    /**
     * Bottom-screen layout and appearance stay global: a preset neither saves nor restores them. Keys starting with
     * {@code thor_} are excluded too; these two belong to the bottom screen without that prefix.
     */
    private static final Set<String> BOTTOM_SCREEN = Set.of("desktop_controls_config_v1", "floating_keyboard_oled");
    /**
     * The stream menu's own settings and the app's settings stay global as well: a preset describes a stream, not how
     * the app or its menu looks and behaves. They are found by their category in the settings schema, so a setting
     * added to one of these categories later is left out without a change here.
     */
    private static final Set<String> GLOBAL_CATEGORIES = Set.of("category_stream_menu", "category_app_main",
            "category_more_app", "category_ui_settings", "category_game_info");
    private static final Set<String> GLOBAL_KEYS = Set.of(AppTheme.THEME, "checkbox_small_icon_mode",
            // What this device's decoder can take, not what a stream looks like: a preset never turns it back on.
            "nightsky_vendor_low_latency",
            // The menu's buttons: on the Controller page since Nightjar 8.1, still the menu's own.
            "back_button", "list_gamepad_menu_combo", "list_guide_menu_hold", "list_stream_menu_button_x",
            "list_stream_menu_button_y", "list_stream_menu_button_lb", "list_stream_menu_button_rb");

    private CustomStreamPresets() {}

    private static SharedPreferences prefs(Context context, String file) {
        return context.getSharedPreferences(file, Context.MODE_PRIVATE);
    }

    public static Set<String> names(Context context) {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String key : prefs(context, STORAGE).getAll().keySet()) {
            if (key.startsWith(ITEM)) names.add(key.substring(ITEM.length()));
        }
        return names;
    }

    public static synchronized void save(Context context, String name) throws IOException, JSONException {
        JSONObject preset = new JSONObject();
        Set<String> keys = presetSettingKeys(context, xmlDefaults(context).keySet());
        preset.put(SETTINGS_KEYS, new JSONArray(keys));
        SharedPreferences globals = PreferenceManager.getDefaultSharedPreferences(context);
        PreferenceConfiguration.migrateRemovedStreamModes(globals);
        preset.put(DEFAULTS, snapshot(globals, keys));
        preset.put(INPUT_EXTRAS, snapshot(globals, extraKeys(globals, null)));
        preset.put(UsbForwarding.AUTO_PREFS, snapshot(prefs(context, UsbForwarding.AUTO_PREFS), USB_SETTINGS));
        preset.put(HOST, snapshot(prefs(context, HOST), null));
        preset.put(GAME, snapshot(prefs(context, GAME), null));
        preset.put(GPU_DRIVERS, snapshot(prefs(context, GPU_DRIVERS), java.util.Collections.singleton("selected")));
        SharedPreferences profiles = prefs(context, StreamProfiles.PREFERENCES);
        preset.put(StreamProfiles.PREFERENCES, snapshot(profiles, profileSettingKeys(profiles)));
        if (!prefs(context, STORAGE).edit().putString(ITEM + name, preset.toString()).commit()) {
            throw new IOException("Could not write preset");
        }
    }

    public static synchronized void load(Context context, String name) throws IOException, JSONException {
        String raw = prefs(context, STORAGE).getString(ITEM + name, null);
        if (raw == null) throw new IOException("Preset is missing");
        JSONObject preset = new JSONObject(raw);
        SharedPreferences globals = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences profiles = prefs(context, StreamProfiles.PREFERENCES);
        // Parse every store before applying the first edit so malformed data leaves settings intact.
        JSONObject values = restoredSettings(preset);
        Set<String> availableKeys = capturedSettingKeys(presetSettingKeys(context, xmlDefaults(context).keySet()), preset);
        SharedPreferences.Editor global = restore(globals, availableKeys, values);
        // Presets saved before these were kept have no such section and leave them as they are.
        SharedPreferences.Editor extras = preset.has(INPUT_EXTRAS) ? restore(globals,
                extraKeys(globals, preset.getJSONObject(INPUT_EXTRAS)), preset.getJSONObject(INPUT_EXTRAS)) : null;
        SharedPreferences.Editor usb = preset.has(UsbForwarding.AUTO_PREFS)
                ? restore(prefs(context, UsbForwarding.AUTO_PREFS), USB_SETTINGS, preset.getJSONObject(UsbForwarding.AUTO_PREFS))
                : null;
        // Presets saved by older builds can lack a section; such a section is left as it is.
        SharedPreferences.Editor driver = preset.has(GPU_DRIVERS) ? restore(prefs(context, GPU_DRIVERS),
                java.util.Collections.singleton("selected"), preset.getJSONObject(GPU_DRIVERS)) : null;
        SharedPreferences.Editor host = preset.has(HOST)
                ? restore(prefs(context, HOST), null, preset.getJSONObject(HOST)) : null;
        SharedPreferences.Editor game = preset.has(GAME)
                ? restore(prefs(context, GAME), null, preset.getJSONObject(GAME)) : null;
        SharedPreferences.Editor profile = preset.has(StreamProfiles.PREFERENCES) ? restore(profiles,
                profileSettingKeys(profiles), preset.getJSONObject(StreamProfiles.PREFERENCES)) : null;
        if (host != null) host.apply();
        if (game != null) game.apply();
        if (profile != null) profile.apply();
        if (driver != null) driver.apply();
        global.apply();
        if (extras != null) extras.apply();
        if (usb != null) usb.apply();
        prefs(context, STORAGE).edit().putString(SELECTED, name).apply();
    }

    public record Selection(String name, boolean modified) {
        public String label(Context context, boolean sessionModified) {
            return modified || sessionModified ? context.getString(R.string.custom_preset_custom, name) : name;
        }
    }

    public static synchronized Selection selection(Context context) {
        SharedPreferences presets = prefs(context, STORAGE);
        String name = presets.getString(SELECTED, null);
        if (name == null) return null;
        String raw = presets.getString(ITEM + name, null);
        if (raw == null) return null;
        try {
            JSONObject saved = new JSONObject(raw);
            SharedPreferences globals = PreferenceManager.getDefaultSharedPreferences(context);
            SharedPreferences profiles = prefs(context, StreamProfiles.PREFERENCES);
            Map<String, String> defaults = xmlDefaults(context);
            JSONObject values = restoredSettings(saved);
            Set<String> captured = capturedSettingKeys(presetSettingKeys(context, defaults.keySet()), saved);
            boolean modified = differs(globals, captured, values, defaults)
                    || (saved.has(INPUT_EXTRAS) && differs(globals, extraKeys(globals, saved.getJSONObject(INPUT_EXTRAS)),
                            saved.getJSONObject(INPUT_EXTRAS), Map.of()))
                    || (saved.has(UsbForwarding.AUTO_PREFS) && differs(prefs(context, UsbForwarding.AUTO_PREFS),
                            USB_SETTINGS, saved.getJSONObject(UsbForwarding.AUTO_PREFS), Map.of()))
                    || (saved.has(HOST) && differs(prefs(context, HOST), null, saved.getJSONObject(HOST), Map.of()))
                    || (saved.has(GAME) && differs(prefs(context, GAME), null, saved.getJSONObject(GAME), Map.of()))
                    || (saved.has(GPU_DRIVERS) && differs(prefs(context, GPU_DRIVERS), Set.of("selected"),
                            saved.getJSONObject(GPU_DRIVERS), Map.of()))
                    || (saved.has(StreamProfiles.PREFERENCES) && differs(profiles, profileSettingKeys(profiles),
                            saved.getJSONObject(StreamProfiles.PREFERENCES), Map.of()));
            return new Selection(name, modified);
        } catch (IOException | JSONException e) {
            return null;
        }
    }

    /**
     * The finger and keyboard shortcuts, the overlay's customised metrics and every stream hotkey. Hotkeys are one
     * key each, so the keys held now and the keys the preset holds are both listed: loading removes a hotkey the
     * preset does not have.
     */
    private static Set<String> extraKeys(SharedPreferences globals, JSONObject saved) {
        Set<String> keys = new HashSet<>(INPUT_EXTRA_KEYS);
        String prefix = com.limelight.binding.input.StreamHotkeys.PREFIX;
        for (String key : globals.getAll().keySet()) if (key.startsWith(prefix)) keys.add(key);
        if (saved != null) {
            for (Iterator<String> it = saved.keys(); it.hasNext();) {
                String key = it.next();
                if (key.startsWith(prefix)) keys.add(key);
            }
        }
        return keys;
    }

    private static JSONObject restoredSettings(JSONObject preset) throws JSONException {
        JSONObject values = preset.getJSONObject(DEFAULTS);
        String pacingKey = PreferenceConfiguration.FRAME_PACING_PREF_STRING;
        if (values.has(pacingKey)) {
            values.put(pacingKey, PreferenceConfiguration.supportedFramePacing(values.getString(pacingKey)));
        }
        String upscalingKey = PreferenceConfiguration.UPSCALING_PREF_STRING;
        if (values.has(upscalingKey)) {
            values.put(upscalingKey, PreferenceConfiguration.supportedUpscaling(values.getString(upscalingKey)));
        }
        if (values.has(AppTheme.RETIRED_OLED_BLACK) || values.has(AppTheme.RETIRED_ALWAYS_DARK)) {
            values.put(AppTheme.THEME, values.optBoolean(AppTheme.RETIRED_OLED_BLACK) ? AppTheme.THEME_OLED_BLACK :
                    values.optBoolean(AppTheme.RETIRED_ALWAYS_DARK) ? AppTheme.THEME_DARK : AppTheme.THEME_SYSTEM);
        }
        // The overlay's opacity was a share of its usual one; now it is the panel's own (PreferenceMigrations).
        if (values.has(RETIRED_OVERLAY_OPACITY)) {
            Object share = values.remove(RETIRED_OVERLAY_OPACITY);
            if (share instanceof Integer percent && !values.has(SettingsCatalogGen.OVERLAY_OPACITY_PREF_STRING)) {
                values.put(SettingsCatalogGen.OVERLAY_OPACITY_PREF_STRING,
                        com.limelight.binding.video.PerformanceOverlay.opacityFromShare(percent));
            }
        }
        for (FoldedChoice choice : FoldedChoice.ALL) {
            if (values.has(choice.switchKey)) {
                boolean off = values.getBoolean(choice.switchKey) == choice.switchOnIsOff;
                values.put(choice.listKey, off ? FoldedChoice.OFF : values.optString(choice.listKey, choice.listDefault));
                values.remove(choice.switchKey);
            }
        }
        return values;
    }

    private static Set<String> capturedSettingKeys(Set<String> availableKeys, JSONObject preset)
            throws JSONException {
        Set<String> savedKeys = new HashSet<>();
        JSONArray captured = preset.getJSONArray(SETTINGS_KEYS);
        for (int i = 0; i < captured.length(); i++) savedKeys.add(captured.getString(i));
        if (savedKeys.contains(AppTheme.RETIRED_ALWAYS_DARK) || savedKeys.contains(AppTheme.RETIRED_OLED_BLACK)) savedKeys.add(AppTheme.THEME);
        if (savedKeys.contains(RETIRED_OVERLAY_OPACITY)) savedKeys.add(SettingsCatalogGen.OVERLAY_OPACITY_PREF_STRING);
        for (FoldedChoice choice : FoldedChoice.ALL) {
            if (savedKeys.contains(choice.switchKey)) savedKeys.add(choice.listKey);
        }
        availableKeys.retainAll(savedKeys);
        return availableKeys;
    }

    private static boolean differs(SharedPreferences prefs, Set<String> keys, JSONObject saved,
                                   Map<String, String> defaults) throws JSONException {
        Map<String, ?> current = prefs.getAll();
        Set<String> compared = keys;
        if (compared == null) {
            compared = new HashSet<>(current.keySet());
            for (Iterator<String> it = saved.keys(); it.hasNext();) compared.add(it.next());
        }
        for (String key : compared) {
            Object actual = current.get(key);
            Object expected = saved.has(key) ? readValue(saved.get(key)) : null;
            if (Objects.equals(actual, expected)) continue;
            // Opening Settings can write an XML default that was implicit when the preset was saved.
            String defaultValue = defaults.get(key);
            if ((actual == null || expected == null) && defaultValue != null &&
                    defaultValue.equals(String.valueOf(actual == null ? expected : actual))) continue;
            return true;
        }
        return false;
    }

    /** Moves the saved snapshot in one edit. Returns false if the destination name is taken. */
    public static synchronized boolean rename(Context context, String name, String newName) throws IOException {
        SharedPreferences presets = prefs(context, STORAGE);
        String oldKey = ITEM + name;
        String newKey = ITEM + newName;
        String raw = presets.getString(oldKey, null);
        if (raw == null) throw new IOException("Preset is missing");
        if (oldKey.equals(newKey)) return true;
        for (String key : presets.getAll().keySet()) {
            if (!key.equals(oldKey) && key.equalsIgnoreCase(newKey)) return false;
        }
        SharedPreferences.Editor edit = presets.edit().putString(newKey, raw).remove(oldKey);
        if (name.equals(presets.getString(SELECTED, null))) edit.putString(SELECTED, newName);
        if (!edit.commit()) {
            throw new IOException("Could not rename preset");
        }
        return true;
    }

    public static synchronized void delete(Context context, String name) {
        SharedPreferences presets = prefs(context, STORAGE);
        SharedPreferences.Editor edit = presets.edit().remove(ITEM + name);
        if (name.equals(presets.getString(SELECTED, null))) edit.remove(SELECTED);
        edit.apply();
    }

    private static Set<String> presetSettingKeys(Context context, Set<String> schemaKeys) throws IOException {
        Set<String> keys = settingKeys(schemaKeys);
        Set<String> global = globalKeys(context);
        keys.removeIf(key -> key.startsWith("thor_") || BOTTOM_SCREEN.contains(key) || GLOBAL_KEYS.contains(key)
                || global.contains(key));
        return keys;
    }

    /** Keys of the rows in the stream menu and app categories of the settings schema. */
    private static Set<String> globalKeys(Context context) throws IOException {
        Set<String> keys = new HashSet<>();
        java.util.ArrayDeque<String> ancestors = new java.util.ArrayDeque<>();
        try (XmlResourceParser parser = context.getResources().getXml(R.xml.preferences)) {
            for (int event = parser.getEventType(); event != XmlPullParser.END_DOCUMENT; event = parser.next()) {
                if (event == XmlPullParser.END_TAG) {
                    ancestors.pop();
                    continue;
                }
                if (event != XmlPullParser.START_TAG) continue;
                String key = parser.getAttributeValue(ANDROID, "key");
                boolean inside = key != null && !ancestors.isEmpty() && ancestors.stream().anyMatch(GLOBAL_CATEGORIES::contains);
                if (inside) keys.add(key);
                ancestors.push(key == null ? "" : key);
            }
        } catch (org.xmlpull.v1.XmlPullParserException e) {
            throw new IOException("Could not read the settings schema", e);
        }
        return keys;
    }

    // The full settings importer also uses this list.
    static Set<String> settingKeys(Context context) throws IOException {
        return settingKeys(xmlDefaults(context).keySet());
    }

    private static Set<String> settingKeys(Set<String> schemaKeys) {
        Set<String> keys = new HashSet<>(Arrays.asList(
                "checkbox_native_touch", "checkbox_stretch_video", "checkbox_touchscreen_trackpad",
                "checkbox_enable_perf_overlay", "checkbox_small_icon_mode", "low_latency_decoding",
                AppTheme.THEME, PreferenceConfiguration.FRAME_PACING_PREF_STRING,
                PreferenceConfiguration.VRR_PREF_STRING, PreferenceConfiguration.RESOLUTION_FOLLOWS_SCREEN_PREF_STRING, PreferenceConfiguration.UNLOCK_FPS_STRING, PreferenceConfiguration.BITRATE_PREF_STRING,
                PreferenceConfiguration.BITRATE_USER_SET_PREF_STRING, PreferenceConfiguration.BITRATE_PREF_OLD_STRING,
                PreferenceConfiguration.OVERLAY_MODE_PREF_STRING, PreferenceConfiguration.OVERLAY_POSITION_PREF_STRING,
                PreferenceConfiguration.OVERLAY_COMPACT_DEFAULT_PREF_STRING,
                "sharp_picture_noise", "sharp_picture_deband", "thor_controls_enabled", "thor_controls_display",
                "thor_controls_config_v1", "desktop_controls_config_v1", "thor_controls_dark_theme",
                "thor_controls_theme_v2", "thor_surface_texture", "thor_controls_square_crop", "floating_keyboard_oled",
                // Rows that open a picker or a dialog have no default in the schema, so they are named here.
                com.limelight.binding.input.touch.TouchMode.PREF, com.limelight.ui.PicturePosition.PREF,
                com.limelight.ui.VideoScaling.PREF, SettingsCatalogGen.ABSOLUTE_MOUSE_MODE_PREF_STRING,
                SettingsCatalogGen.CAPTURE_SYSTEM_KEYS_PREF_STRING, SettingsCatalogGen.CLIENT_ROAMING_PREF_STRING,
                SettingsCatalogGen.YUV444_PREF_STRING));
        for (com.limelight.binding.video.UpscalingPolicy.Mode mode : com.limelight.binding.video.UpscalingPolicy.Mode.values()) {
            if (mode.isSharpening()) keys.add(SharpeningStrengthPreference.key(mode));
        }
        keys.addAll(schemaKeys);
        // Android owns the selected language. The corresponding app setting isn't stream configuration.
        keys.remove(PreferenceConfiguration.LANGUAGE_PREF_STRING);
        return keys;
    }

    private static Map<String, String> xmlDefaults(Context context) throws IOException {
        Map<String, String> defaults = new HashMap<>();
        try (XmlResourceParser parser = context.getResources().getXml(R.xml.preferences)) {
            for (int event = parser.getEventType(); event != XmlPullParser.END_DOCUMENT; event = parser.next()) {
                if (event != XmlPullParser.START_TAG) continue;
                String key = parser.getAttributeValue(ANDROID, "key");
                String value = parser.getAttributeValue(ANDROID, "defaultValue");
                if (key == null || value == null) continue;
                int resource = parser.getAttributeResourceValue(ANDROID, "defaultValue", 0);
                if (resource != 0) {
                    android.util.TypedValue typed = new android.util.TypedValue();
                    context.getResources().getValue(resource, typed, true);
                    value = typed.coerceToString().toString();
                }
                defaults.put(key, value);
            }
        } catch (org.xmlpull.v1.XmlPullParserException e) {
            throw new IOException("Could not read the settings schema", e);
        }
        return defaults;
    }

    private static Set<String> profileSettingKeys(SharedPreferences profiles) {
        Set<String> keys = new HashSet<>(Arrays.asList(StreamProfiles.ACTIVE, StreamProfiles.AUTO,
                StreamProfiles.RULE_MOBILE, StreamProfiles.RULE_HOME_WIFI, StreamProfiles.RULE_WIFI,
                StreamProfiles.HOME_WIFI));
        for (String key : profiles.getAll().keySet()) {
            if (key.startsWith(StreamProfiles.NAME)) keys.add(StreamProfiles.VALUES + key.substring(StreamProfiles.NAME.length()));
        }
        return keys;
    }

    private static JSONObject snapshot(SharedPreferences prefs, Set<String> keys) throws JSONException {
        JSONObject result = new JSONObject();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (keys != null && !keys.contains(entry.getKey())) continue;
            Object value = entry.getValue();
            if (value instanceof Set) value = new JSONArray((Set<?>) value);
            // A tagged float distinguishes it from integer-valued JSON numbers after parsing.
            if (value instanceof Float) value = new JSONObject().put("float", ((Float) value).doubleValue());
            if (value instanceof Long) value = new JSONObject().put("long", value.toString());
            result.put(entry.getKey(), value);
        }
        return result;
    }

    private static Object readValue(Object value) throws JSONException {
        if (value instanceof JSONObject typed) {
            if (typed.has("float")) return (float) typed.getDouble("float");
            if (typed.has("long")) return typed.getLong("long");
            throw new JSONException("Unknown setting type");
        }
        if (value instanceof JSONArray items) {
            Set<String> set = new HashSet<>();
            for (int i = 0; i < items.length(); i++) set.add(items.getString(i));
            return set;
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    private static SharedPreferences.Editor restore(SharedPreferences prefs, Set<String> keys, JSONObject values)
            throws JSONException {
        SharedPreferences.Editor editor = prefs.edit();
        if (keys == null) editor.clear();
        else for (String key : keys) editor.remove(key);
        for (Iterator<String> iterator = values.keys(); iterator.hasNext();) {
            String key = iterator.next();
            if (keys != null && !keys.contains(key)) continue;
            Object value = readValue(values.get(key));
            if (value instanceof Boolean flag) editor.putBoolean(key, flag);
            else if (value instanceof Integer number) editor.putInt(key, number);
            else if (value instanceof String text) editor.putString(key, text);
            else if (value instanceof Float number) editor.putFloat(key, number);
            else if (value instanceof Long number) editor.putLong(key, number);
            else if (value instanceof Set) editor.putStringSet(key, (Set<String>) value);
            else throw new JSONException("Unknown setting type");
        }
        return editor;
    }
}
