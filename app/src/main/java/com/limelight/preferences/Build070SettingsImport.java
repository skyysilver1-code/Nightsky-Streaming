package com.limelight.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.XmlResourceParser;
import android.preference.PreferenceManager;
import android.util.Xml;

import com.limelight.R;

import org.json.JSONException;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Imports settings copied by the Build070 ADB exporter. Never extracts arbitrary archive paths. */
final class Build070SettingsImport {
    static final String MAIN_FILE = "com.butterpollo.client.sharp_preferences.xml";
    static final String MARKER = "nightsky-settings-v1.txt";
    static final String FORMAT = "Nightsky Stream Build070 settings v1";
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    private static final String THOR_BINDINGS = "thor_controls_bindings_v1";
    private static final String[] HOTKEY_FIELDS = {"hotkeys", "profiles", "profile"};
    private static final Set<String> STORES = new LinkedHashSet<>(Arrays.asList(
            "NightskyCustomPresets", "StreamProfiles", "HostStreamProfiles", "AppStreamSettings",
            "HostDisplayChoices", "AppQuitOnLeave", "AdaptiveQuality", "GlPreferences", "OSC",
            "osc_modern", "ControllerAxisMaps", "ControllerButtonMaps", "GameTouchLayouts",
            "menu_button", "mic_button", "glass_tier", "HostNames", "PinnedAddresses",
            "AdaptiveBitrate", "PyroWaveBitrate", "pyrowave_pace"));
    private static final int MAX_STORE_BYTES = 4 * 1024 * 1024;
    private static final int MAX_TOTAL_BYTES = 12 * 1024 * 1024;

    private Build070SettingsImport() {}

    static synchronized int apply(Context context, InputStream input)
            throws IOException, XmlPullParserException, JSONException {
        Map<String, Map<String, Object>> backup = readArchive(input);
        SharedPreferences main = PreferenceManager.getDefaultSharedPreferences(context);
        Map<String, Object> mainValues = backup.remove(MAIN_FILE);
        Set<String> keys = CustomStreamPresets.settingKeys(context);
        Map<String, Class<?>> types = defaultTypes(context);
        Map<String, ?> current = main.getAll();

        SharedPreferences.Editor defaults = main.edit();
        int count = 0;
        for (Map.Entry<String, Object> entry : mainValues.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (!keys.contains(key) && !types.containsKey(key)) continue;
            Object old = current.get(key);
            Class<?> type = types.get(key);
            if ((type != null && !type.isInstance(value)) || (type == null && old != null && !old.getClass().isInstance(value))) {
                throw new IOException("Invalid setting value type");
            }
            if (THOR_BINDINGS.equals(key)) {
                JSONObject source = new JSONObject((String) value);
                JSONObject destination = new JSONObject(main.getString(THOR_BINDINGS, "{}"));
                for (String field : HOTKEY_FIELDS) {
                    source.remove(field);
                    if (destination.has(field)) source.put(field, destination.get(field));
                }
                value = source.toString();
            }
            put(defaults, key, value);
            count++;
        }

        Map<String, SharedPreferences.Editor> editors = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, Object>> store : backup.entrySet()) {
            String name = store.getKey().substring(0, store.getKey().length() - 4);
            SharedPreferences.Editor editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit();
            for (Map.Entry<String, Object> entry : store.getValue().entrySet()) {
                if (name.equals("NightskyCustomPresets") && (!entry.getKey().startsWith("preset.") ||
                        !(entry.getValue() instanceof String))) {
                    throw new IOException("Invalid saved preset");
                }
                put(editor, entry.getKey(), entry.getValue());
                count++;
            }
            editors.put(name, editor);
        }
        if (count == 0) throw new IOException("No settings found");

        // Parse and validate every entry before publishing any settings. Importing the same
        // backup again writes the same values, including when a previous write was interrupted.
        for (SharedPreferences.Editor editor : editors.values()) {
            if (!editor.commit()) throw new IOException("Could not save imported settings");
        }
        if (!defaults.commit()) throw new IOException("Could not save imported settings");
        return count;
    }

    private static Map<String, Class<?>> defaultTypes(Context context) throws XmlPullParserException, IOException {
        Map<String, Class<?>> types = new LinkedHashMap<>();
        try (XmlResourceParser parser = context.getResources().getXml(R.xml.preferences)) {
            for (int event = parser.getEventType(); event != XmlPullParser.END_DOCUMENT; event = parser.next()) {
                if (event != XmlPullParser.START_TAG) continue;
                String key = parser.getAttributeValue(ANDROID, "key");
                if (key == null || parser.getAttributeValue(ANDROID, "defaultValue") == null ||
                        PreferenceConfiguration.LANGUAGE_PREF_STRING.equals(key)) continue;
                String tag = parser.getName();
                Class<?> type = tag.endsWith("SwitchPreference") ? Boolean.class :
                        tag.endsWith("SeekBarPreference") ? Integer.class : String.class;
                types.put(key, type);
            }
        }
        for (String key : new String[] {"checkbox_small_icon_mode", "checkbox_native_touch",
                "checkbox_stretch_video", "checkbox_touchscreen_trackpad", "checkbox_enable_perf_overlay",
                "checkbox_unlock_fps", "thor_controls_enabled", "thor_controls_dark_theme",
                com.limelight.ui.AppTheme.RETIRED_ALWAYS_DARK, com.limelight.ui.AppTheme.RETIRED_OLED_BLACK,
                "thor_controls_square_crop", "floating_keyboard_oled",
                PreferenceConfiguration.BITRATE_USER_SET_PREF_STRING,
                PreferenceConfiguration.OVERLAY_COMPACT_DEFAULT_PREF_STRING}) types.put(key, Boolean.class);
        for (String key : new String[] {PreferenceConfiguration.BITRATE_PREF_STRING,
                PreferenceConfiguration.BITRATE_PREF_OLD_STRING, "sharp_picture_noise", "sharp_picture_deband",
                "thor_controls_display", "thor_controls_theme_v2", "thor_surface_texture"}) types.put(key, Integer.class);
        for (String key : new String[] {THOR_BINDINGS, "thor_controls_config_v1", "desktop_controls_config_v1",
                PreferenceConfiguration.OVERLAY_MODE_PREF_STRING,
                PreferenceConfiguration.OVERLAY_POSITION_PREF_STRING}) types.put(key, String.class);
        for (String key : new String[] {"floating_keyboard_width", "floating_keyboard_x", "floating_keyboard_y"}) {
            types.put(key, Float.class);
        }
        return types;
    }

    static Map<String, Map<String, Object>> readArchive(InputStream input) throws IOException, XmlPullParserException {
        if (input == null) throw new IOException("Backup is unavailable");
        Map<String, Map<String, Object>> stores = new LinkedHashMap<>();
        boolean marker = false;
        int total = 0;
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory() || !(MARKER.equals(name) || MAIN_FILE.equals(name) ||
                        (name.endsWith(".xml") && STORES.contains(name.substring(0, name.length() - 4))))) {
                    throw new IOException("Unexpected backup entry");
                }
                byte[] bytes = readEntry(zip, Math.min(MAX_STORE_BYTES, MAX_TOTAL_BYTES - total));
                total += bytes.length;
                if (MARKER.equals(name)) {
                    if (marker || !FORMAT.equals(new String(bytes, StandardCharsets.UTF_8).trim())) {
                        throw new IOException("Unsupported backup format");
                    }
                    marker = true;
                } else {
                    if (stores.containsKey(name)) throw new IOException("Duplicate preference file");
                    stores.put(name, readPreferences(bytes));
                }
            }
        }
        if (!marker || !stores.containsKey(MAIN_FILE)) throw new IOException("Incomplete Build070 backup");
        return stores;
    }

    private static byte[] readEntry(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (output.size() + count > limit) throw new IOException("Settings backup is too large");
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }

    private static Map<String, Object> readPreferences(byte[] bytes) throws IOException, XmlPullParserException {
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(new ByteArrayInputStream(bytes), "UTF-8");
        int token;
        do {
            token = parser.nextToken();
        } while (token == XmlPullParser.IGNORABLE_WHITESPACE || token == XmlPullParser.COMMENT ||
                token == XmlPullParser.PROCESSING_INSTRUCTION);
        parser.require(XmlPullParser.START_TAG, null, "map");
        Map<String, Object> values = new LinkedHashMap<>();
        while (parser.nextTag() == XmlPullParser.START_TAG) {
            String name = parser.getAttributeValue(null, "name");
            if (name == null || values.containsKey(name)) throw new IOException("Invalid setting name");
            values.put(name, readValue(parser));
        }
        parser.require(XmlPullParser.END_TAG, null, "map");
        if (parser.next() != XmlPullParser.END_DOCUMENT) throw new IOException("Invalid preference file");
        return values;
    }

    private static Object readValue(XmlPullParser parser) throws IOException, XmlPullParserException {
        String tag = parser.getName();
        if ("string".equals(tag)) return parser.nextText();
        if ("set".equals(tag)) {
            Set<String> values = new LinkedHashSet<>();
            while (parser.nextTag() == XmlPullParser.START_TAG) {
                parser.require(XmlPullParser.START_TAG, null, "string");
                values.add(parser.nextText());
            }
            parser.require(XmlPullParser.END_TAG, null, "set");
            return values;
        }
        String value = parser.getAttributeValue(null, "value");
        if (value == null) throw new IOException("Missing setting value");
        parser.nextTag();
        parser.require(XmlPullParser.END_TAG, null, tag);
        try {
            switch (tag) {
                case "boolean":
                    if ("true".equals(value) || "false".equals(value)) return Boolean.valueOf(value);
                    break;
                case "int": return Integer.valueOf(value);
                case "long": return Long.valueOf(value);
                case "float":
                    float number = Float.parseFloat(value);
                    if (Float.isFinite(number)) return number;
                    break;
                default: break;
            }
        } catch (NumberFormatException e) {
            throw new IOException("Invalid setting value", e);
        }
        throw new IOException("Unknown setting value");
    }

    @SuppressWarnings("unchecked")
    private static void put(SharedPreferences.Editor editor, String key, Object value) {
        if (value instanceof String) editor.putString(key, (String) value);
        else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else if (value instanceof Long) editor.putLong(key, (Long) value);
        else if (value instanceof Float) editor.putFloat(key, (Float) value);
        else editor.putStringSet(key, (Set<String>) value);
    }
}
