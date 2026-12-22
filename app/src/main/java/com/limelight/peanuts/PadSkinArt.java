// SPDX-License-Identifier: GPL-3.0-only
/* From the user's BananaNative Enhanced (GPL-3.0): the button styles' pictures. */
package com.limelight.peanuts;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;

/**
 * The button style's pictures (PadSkin), read from the APK's assets when first drawn and kept. Each is decoded at a power-of-two reduction that still covers the
 * size it is drawn at, so the large pictures do not take more memory than the screen needs; a larger size later (the Size slider) reads it again.
 * A picture that cannot be read is remembered as missing and the control falls back to the default look.
 */
final class PadSkinArt {
    private final AssetManager assets;
    private final HashMap<String, Bitmap> cache = new HashMap<>();
    private final HashSet<String> missing = new HashSet<>();

    PadSkinArt(AssetManager assets) { this.assets = assets; }

    /** The picture at path for a box wantPx wide (its longer side), or null */
    Bitmap get(String path, int wantPx) {
        if (path == null || missing.contains(path)) return null;
        Bitmap b = cache.get(path);
        if (b != null && Math.max(b.getWidth(), b.getHeight()) * 1.25f >= wantPx) return b;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = assets.open(path)) { BitmapFactory.decodeStream(in, null, o); }
            int side = Math.max(o.outWidth, o.outHeight), sample = 1;
            while (side / (sample * 2) >= Math.max(1, wantPx)) sample *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = sample;
            Bitmap nb;
            try (InputStream in = assets.open(path)) { nb = BitmapFactory.decodeStream(in, null, d); }
            if (nb == null) throw new java.io.IOException("not a picture");
            cache.put(path, nb);
            return nb;
        } catch (java.io.IOException | RuntimeException e) {
            missing.add(path);
            com.limelight.LimeLog.warning("Gamepad theme picture " + path + " not read: default look");
            return b;
        }
    }

    /** Lets go of the pictures (another style chosen) */
    void clear() { cache.clear(); missing.clear(); }
}
