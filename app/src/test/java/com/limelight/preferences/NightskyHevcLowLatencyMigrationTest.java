package com.limelight.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Build 301 and earlier kept the HEVC low-latency choice under nightsky_hevc_low_latency; it moves to Nightjar's setting. */
@RunWith(RobolectricTestRunner.class)
public class NightskyHevcLowLatencyMigrationTest {
    private static SharedPreferences prefs() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().commit();
        return prefs;
    }

    @Test
    public void offMovesOverAndTheOldKeyIsCleared() {
        SharedPreferences prefs = prefs();
        prefs.edit().putString("nightsky_hevc_low_latency", "off").commit();
        PreferenceMigrations.retireUnusedPrefs(prefs);
        assertFalse(prefs.contains("nightsky_hevc_low_latency"));
        assertEquals(PreferenceConfiguration.HEVC_LOW_LATENCY_OFF, PreferenceConfiguration.readHevcLowLatencyMode(prefs));
    }

    @Test
    public void onMovesOver() {
        SharedPreferences prefs = prefs();
        prefs.edit().putString("nightsky_hevc_low_latency", "on").commit();
        PreferenceMigrations.retireUnusedPrefs(prefs);
        assertEquals(PreferenceConfiguration.HEVC_LOW_LATENCY_ON, PreferenceConfiguration.readHevcLowLatencyMode(prefs));
    }

    @Test
    public void autoLeavesTheDefault() {
        SharedPreferences prefs = prefs();
        prefs.edit().putString("nightsky_hevc_low_latency", "auto").commit();
        PreferenceMigrations.retireUnusedPrefs(prefs);
        assertFalse(prefs.contains("nightsky_hevc_low_latency"));
        assertEquals(PreferenceConfiguration.HEVC_LOW_LATENCY_AUTO, PreferenceConfiguration.readHevcLowLatencyMode(prefs));
    }

    @Test
    public void aValueSetInNightjarsSettingWins() {
        SharedPreferences prefs = prefs();
        prefs.edit().putString("nightsky_hevc_low_latency", "off").putString("list_hevc_low_latency_mode", "on").commit();
        PreferenceMigrations.retireUnusedPrefs(prefs);
        assertFalse(prefs.contains("nightsky_hevc_low_latency"));
        assertEquals(PreferenceConfiguration.HEVC_LOW_LATENCY_ON, PreferenceConfiguration.readHevcLowLatencyMode(prefs));
    }
}
