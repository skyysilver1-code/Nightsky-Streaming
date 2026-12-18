package com.limelight.preferences;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/**
 * Nightsky: a preset's home screen shortcut. Applies the preset, says so, and opens the app where
 * it was (a running stream keeps going; the preset is used from the next stream).
 */
public class PresetShortcutActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String message = PresetShortcuts.run(this, getIntent());
        Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show();
        Intent home = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (home != null) {
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(home);
            } catch (RuntimeException ignored) {
                // The preset is applied either way.
            }
        }
        finish();
    }
}
