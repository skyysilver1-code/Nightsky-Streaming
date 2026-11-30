package com.limelight.preferences;

import android.app.Application;
import android.content.Context;
import com.limelight.nvstream.http.HostCapabilities;
import com.limelight.binding.video.UpscalingPolicy.Mode;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,shadows=com.limelight.PcViewLifecycleTest.NoNativeMoonBridge.class,
        instrumentedPackages="com.limelight.nvstream.jni")
public class ThorCasSettingsTest {
    @Test public void gameChoicePersistsAbovePcValuesWithoutChangingOtherSettings(){
        Context c=RuntimeEnvironment.getApplication();HostStreamProfile pc=new HostStreamProfile();pc.upscalingSharpness=30;pc.save(c,"pc");
        HostStreamProfile game=new HostStreamProfile();game.bitrate=12345;AppStreamSettings.save(c,"pc","game",42,game);
        ThorCasSettings.save(c,"pc","game",42,85);
        HostStreamProfile saved=AppStreamSettings.load(c,"pc","game",42);assertEquals(Integer.valueOf(85),saved.upscalingSharpness);assertEquals(Integer.valueOf(12345),saved.bitrate);assertEquals(Integer.valueOf(30),HostStreamProfile.load(c,"pc").upscalingSharpness);
        assertEquals(85,PreferenceConfiguration.readPreferences(c,"pc",HostCapabilities.UNKNOWN,"game",42,StreamLayers.Network.OTHER).upscalingSharpness);
        assertEquals(85,AppStreamSettings.load(c,"pc",null,42).upscalingSharpness.intValue());
    }
    @Test public void fallbackScopesPreservePcValuesAndClampIntensity(){
        Context c=RuntimeEnvironment.getApplication();HostStreamProfile pc=new HostStreamProfile();pc.bitrate=15000;pc.save(c,"pc");
        ThorCasSettings.save(c,"pc",null,0,200);assertEquals(Integer.valueOf(100),HostStreamProfile.load(c,"pc").upscalingSharpness);assertEquals(Integer.valueOf(15000),HostStreamProfile.load(c,"pc").bitrate);
        ThorCasSettings.save(c,null,null,0,-20);assertEquals(0,PreferenceConfiguration.readPreferences(c).upscalingSharpness);
    }
    @Test public void sharpeningModeSyncsHomeAndTheCurrentStream() {
        Context context = RuntimeEnvironment.getApplication();
        PreferenceConfiguration.migratePcProfilesToOverrides(context);
        HostStreamProfile pc = new HostStreamProfile();
        pc.upscalingMode = Mode.SHARPEN;
        pc.save(context, "pc");
        HostStreamProfile game = new HostStreamProfile();
        game.bitrate = 12345;
        AppStreamSettings.save(context, "pc", "game", 42, game);

        ThorCasSettings.saveMode(context, "pc", "game", 42, Mode.LUMA_SHARPEN);
        assertEquals(Mode.LUMA_SHARPEN, PreferenceConfiguration.readPreferences(context).upscalingMode);
        assertEquals(Mode.LUMA_SHARPEN, ThorCasSettings.mode(context, "pc", "game", 42));
        assertEquals(Mode.SHARPEN, HostStreamProfile.load(context, "pc").upscalingMode);
        assertEquals(Integer.valueOf(12345), AppStreamSettings.load(context, "pc", "game", 42).bitrate);

        ThorCasSettings.saveMode(context, "other-pc", null, 0, Mode.LUMA_SHARPEN);
        assertEquals(Mode.LUMA_SHARPEN, PreferenceConfiguration.readPreferences(context).upscalingMode);
        assertNull(HostStreamProfile.load(context, "other-pc"));
    }

    @Test public void sharpeningStrengthsAreIndependentAndKeepTheOldPercentageAsFallback() {
        Context context = RuntimeEnvironment.getApplication();
        var prefs = android.preference.PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().putInt(PreferenceConfiguration.UPSCALING_SHARPNESS_PREF_STRING, 61).apply();
        ThorCasSettings.save(context, "pc", "game", 42, Mode.LUMA_SHARPEN, 30);
        assertEquals(61, ThorCasSettings.strength(context, "pc", "game", 42, Mode.SHARPEN));
        ThorCasSettings.save(context, "pc", "game", 42, Mode.SHARPEN, 75);
        assertEquals(30, ThorCasSettings.strength(context, "pc", "game", 42, Mode.LUMA_SHARPEN));
        assertEquals(75, ThorCasSettings.strength(context, "pc", "game", 42, Mode.SHARPEN));
        assertEquals(30, ThorCasSettings.strength(context, null, null, 0, Mode.LUMA_SHARPEN));
        assertEquals(75, ThorCasSettings.strength(context, null, null, 0, Mode.SHARPEN));

        ThorCasSettings.saveMode(context, "pc", "game", 42, Mode.LUMA_SHARPEN);
        assertEquals(30, PreferenceConfiguration.readPreferences(context, "pc", HostCapabilities.UNKNOWN,
                "game", 42, StreamLayers.Network.OTHER).upscalingSharpness);
        ThorCasSettings.saveMode(context, "pc", "game", 42, Mode.SHARPEN);
        assertEquals(75, PreferenceConfiguration.readPreferences(context, "pc", HostCapabilities.UNKNOWN,
                "game", 42, StreamLayers.Network.OTHER).upscalingSharpness);
    }

}
