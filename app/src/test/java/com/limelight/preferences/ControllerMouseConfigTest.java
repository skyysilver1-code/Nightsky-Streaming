package com.limelight.preferences;

import android.app.Application;
import android.content.Context;
import android.preference.PreferenceManager;

import com.limelight.preferences.ControllerMouseConfig.Button;
import com.limelight.preferences.PreferenceConfiguration.AnalogStickForScrolling;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class ControllerMouseConfigTest {
    @Test
    public void loadsLegacyStickMappingAndSavesTheNewControlsTogether() {
        Context context = RuntimeEnvironment.getApplication();
        PreferenceManager.getDefaultSharedPreferences(context).edit().putString("analog_scrolling", "left").apply();
        assertEquals(new ControllerMouseConfig(AnalogStickForScrolling.LEFT, 100, 100, Button.A, Button.B, Button.NONE, false, 25),
                ControllerMouseConfig.load(context));

        ControllerMouseConfig changed = new ControllerMouseConfig(AnalogStickForScrolling.NONE, 135, 75,
                Button.RB, Button.LB, Button.RS, true, 12);
        changed.save(context);
        assertEquals(changed, ControllerMouseConfig.load(context));
        assertEquals("none", PreferenceManager.getDefaultSharedPreferences(context).getString("analog_scrolling", ""));
    }
}
