package com.limelight.ui;

import android.content.Context;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** A versioned, self-contained backup of one Thor hotkey profile. */
public final class ThorHotkeyBackup {
    private static final String FORMAT = "nightsky-thor-hotkeys";
    private static final int MAX_BACKUP_BYTES = 8 * 1024 * 1024;
    static final int MAX_IMAGE_BYTES = 384 * 1024;

    private ThorHotkeyBackup() {}

    public static String[] names(Context context) {
        return ThorBindings.load(context).profiles.keySet().toArray(new String[0]);
    }

    public static void write(Context context, String name, OutputStream output) throws IOException, JSONException {
        ThorBindings bindings = ThorBindings.load(context);
        if (!bindings.select(name)) throw new IOException("Profile is missing");
        JSONArray actions = new JSONArray();
        JSONObject images = new JSONObject();
        for (ThorInputAction action : bindings.hotkeys) {
            actions.put(action.toJson());
            String image = action.visual.image;
            if (!image.isEmpty() && !images.has(image)) {
                byte[] bytes = ThorImageStore.readThumbnail(context, image);
                ThorImageStore.validateThumbnail(image, bytes);
                images.put(image, Base64.encodeToString(bytes, Base64.NO_WRAP));
            }
        }
        JSONObject backup = new JSONObject().put("format", FORMAT).put("version", 1)
                .put("name", name).put("showImages", bindings.imagesVisible())
                .put("hotkeys", actions).put("images", images);
        byte[] bytes = backup.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BACKUP_BYTES) throw new IOException("Backup is too large");
        output.write(bytes);
    }

    public static synchronized String restore(Context context, InputStream input) throws IOException, JSONException {
        JSONObject backup = new JSONObject(new String(readBytes(input, MAX_BACKUP_BYTES), StandardCharsets.UTF_8));
        if (!FORMAT.equals(backup.getString("format")) || backup.getInt("version") != 1) {
            throw new IOException("Unsupported backup format");
        }
        ThorBindings bindings = ThorBindings.load(context);
        if (bindings.profiles.size() >= 20) throw new IOException("The 20-profile limit was reached");
        String name = copyName(bindings, backup.getString("name"));
        JSONArray actions = backup.getJSONArray("hotkeys");
        if (actions.length() != bindings.hotkeys.length) throw new IOException("Invalid hotkey count");
        JSONObject embedded = backup.getJSONObject("images");
        ThorInputAction[] restored = new ThorInputAction[actions.length()];
        Map<String, byte[]> images = new LinkedHashMap<>();
        for (int index = 0; index < restored.length; index++) {
            JSONObject entry = actions.getJSONObject(index);
            ThorInputAction action = ThorInputAction.fromJson(entry, null);
            if (action == null || !action.visual.mode.name().equals(entry.getJSONObject("visual").getString("mode"))) {
                throw new IOException("Invalid hotkey");
            }
            restored[index] = action;
            String image = action.visual.image;
            if (!image.isEmpty() && !images.containsKey(image)) {
                String encoded = embedded.getString(image);
                if (encoded.length() > (MAX_IMAGE_BYTES + 2) / 3 * 4) throw new IOException("Thumbnail is too large");
                byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
                if (bytes.length > MAX_IMAGE_BYTES) throw new IOException("Thumbnail is too large");
                ThorImageStore.validateThumbnail(image, bytes);
                images.put(image, bytes);
            }
        }
        boolean showImages = backup.getBoolean("showImages");
        for (Map.Entry<String, byte[]> image : images.entrySet()) {
            ThorImageStore.storeThumbnail(context, image.getKey(), image.getValue());
        }
        bindings.profiles.put(name, restored);
        bindings.profileImages.put(name, showImages);
        bindings.save(context);
        return name;
    }

    private static String copyName(ThorBindings bindings, String original) throws IOException {
        String base = ThorBindings.cleanName(original);
        if (base.isEmpty() || base.length() > 24) throw new IOException("Invalid profile name");
        if (bindings.validNewName(base)) return base;
        for (int index = 2; index <= 21; index++) {
            String suffix = " (" + index + ")";
            String copy = base.substring(0, Math.min(base.length(), 24 - suffix.length())) + suffix;
            if (bindings.validNewName(copy)) return copy;
        }
        throw new IOException("Could not choose a profile name");
    }

    static byte[] readBytes(InputStream input, int limit) throws IOException {
        if (input == null) throw new IOException("File unavailable");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (bytes.size() + count > limit) throw new IOException("File is too large");
            bytes.write(buffer, 0, count);
        }
        return bytes.toByteArray();
    }
}
