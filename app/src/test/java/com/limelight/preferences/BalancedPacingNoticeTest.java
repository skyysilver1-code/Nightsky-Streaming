package com.limelight.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import android.preference.PreferenceManager;

import androidx.appcompat.app.AlertDialog;

import com.limelight.PcViewLifecycleTest;
import com.limelight.R;
import com.limelight.binding.video.CrashAccounting;
import com.limelight.binding.video.DisplayFrameRatePolicy;
import com.limelight.ui.NightjarActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import java.lang.ref.WeakReference;

/** Nightsky keeps Low latency as its default pacing, so nobody is asked about Balanced. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class, shadows = PcViewLifecycleTest.NoNativeMoonBridge.class,
        instrumentedPackages = "com.limelight.nvstream.jni")
public class BalancedPacingNoticeTest {
    private Context context;
    private SharedPreferences prefs;
    private ActivityController<Screen> controller;

    /** Any screen of the app's own. */
    public static class Screen extends NightjarActivity {
        @Override
        protected void onCreate(android.os.Bundle state) {
            setTheme(R.style.AppTheme);
            super.onCreate(state);
        }
    }

    private static WeakReference<AlertDialog> shown() {
        return ReflectionHelpers.getStaticField(BalancedPacingNotice.class, "shown");
    }

    @Before
    public void setUp() {
        // ShadowDialog.reset() leaves app statics from other screens in the same sandbox intact.
        shown().clear();
        DisplayFrameRatePolicy.vrrOfferedOverride = null;
        context = RuntimeEnvironment.getApplication();
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        clear();
        controller = Robolectric.buildActivity(Screen.class).setup();
    }

    @After
    public void tearDown() {
        DisplayFrameRatePolicy.vrrOfferedOverride = null;
        controller.pause().stop().destroy();
        ShadowLooper.idleMainLooper();
        assertNull("destroy releases the notice", shown().get());
        clear();
    }

    private void clear() {
        ShadowDialog.reset();
        prefs.edit().clear().commit();
        context.getSharedPreferences("balanced_pacing_notice", Context.MODE_PRIVATE).edit().clear().commit();
        tombstone().edit().clear().commit();
    }

    private SharedPreferences tombstone() {
        return context.getSharedPreferences("DecoderTombstone", Context.MODE_PRIVATE);
    }

    /** The question the screen shows now, or null. */
    private AlertDialog ask() {
        ShadowDialog.reset();
        BalancedPacingNotice.show(controller.get());
        ShadowLooper.idleMainLooper();
        return (AlertDialog) ShadowDialog.getLatestDialog();
    }

    private String pacing() {
        return prefs.getString("frame_pacing", null);
    }

    @Test
    public void aNewInstallStartsWithLowLatencyAndIsNeverAsked() {
        PreferenceConfiguration.keepEarlierPacing(context);
        PreferenceManager.setDefaultValues(context, R.xml.preferences, true);
        assertEquals("latency", pacing());
        assertEquals(PreferenceConfiguration.FRAME_PACING_MIN_LATENCY, PreferenceConfiguration.readPreferences(context).framePacing);
        assertNull(ask());
    }

    @Test
    public void anOlderInstallKeepsItsPacingAndIsNeverAsked() {
        for (String chosen : new String[] {"latency", "balanced", "smoothness"}) {
            clear();
            prefs.edit().putString("frame_pacing", chosen).putInt("seekbar_bitrate_kbps", 50_000).putInt("prefs_version", 99).commit();
            assertNull(ask());
            assertEquals(chosen, pacing());
        }
    }
}
