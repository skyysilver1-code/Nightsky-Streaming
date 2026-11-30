package com.limelight.binding.video;

import android.app.Activity;
import android.app.Application;
import com.limelight.preferences.PreferenceConfiguration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.util.ReflectionHelpers;
import java.lang.reflect.Field;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,shadows=CasIntensityRendererTest.Pyro.class)
public class CasIntensityRendererTest {
    @Implements(value=PyroWaveDecoderRenderer.class,isInAndroidSdk=false)
    public static class Pyro {
        static float strength;
        @Implementation protected void setCasStrength(float value){strength=value;}
    }
    @Test public void liveIntensityReachesBothRenderersAndHonorsComparisonZeroAndOtherFilters() throws Exception {
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).create()){
            ReflectionHelpers.setStaticField(MediaCodecHelper.class,"initialized",true);
            PreferenceConfiguration prefs=new PreferenceConfiguration();prefs.upscalingMode=UpscalingPolicy.Mode.SHARPEN;prefs.upscalingSharpness=35;
            MediaCodecDecoderRenderer renderer=new MediaCodecDecoderRenderer(c.get(),prefs,null,0,false,false,"",null);
            // Exercise the GLES strength mailbox without starting a GPU thread.
            Field field=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");field.setAccessible(true);Object unsafe=field.get(null);
            GlesUpscaler gles=(GlesUpscaler)unsafe.getClass().getMethod("allocateInstance",Class.class).invoke(unsafe,GlesUpscaler.class);ReflectionHelpers.setField(renderer,"upscaler",gles);
            assertEquals(35,renderer.getCasIntensity());renderer.setCasIntensity(75);assertStrength(gles,.75f);assertEquals(35,prefs.upscalingSharpness);
            renderer.setCasPreviewEnabled(false);renderer.setCasIntensity(40);assertStrength(gles,0);assertEquals(40,renderer.getCasIntensity());
            renderer.setCasPreviewEnabled(true);assertStrength(gles,.4f);renderer.setCasIntensity(0);assertStrength(gles,0);assertEquals("AMD CAS: off (0%)",renderer.getCasStatus());
            renderer.setCasIntensity(130);assertStrength(gles,1);assertEquals(100,renderer.getCasIntensity());
            prefs.upscalingMode=UpscalingPolicy.Mode.FSR1;renderer.setCasIntensity(20);assertStrength(gles,1);assertEquals(100,renderer.getCasIntensity());
            ReflectionHelpers.setField(renderer,"upscaler",null);renderer.prepareForStop();renderer.stop();
        }
    }
    @Test public void pictureSlidersSaveClampAndComparisonRestoresPriorCasState() throws Exception {
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).create()){
            ReflectionHelpers.setStaticField(MediaCodecHelper.class,"initialized",true);
            PreferenceConfiguration prefs=new PreferenceConfiguration();prefs.upscalingMode=UpscalingPolicy.Mode.SHARPEN;
            MediaCodecDecoderRenderer renderer=new MediaCodecDecoderRenderer(c.get(),prefs,null,0,false,false,"",null);
            assertEquals(0,renderer.pictureFilter("noise"));
            renderer.setCasPreviewEnabled(false);
            renderer.setPictureFilter("noise",150);renderer.setPictureFilter("deband",-5);
            assertEquals(100,renderer.pictureFilter("noise"));assertEquals(0,renderer.pictureFilter("deband"));
            assertFalse("sliders must not switch CAS on",renderer.isCasPreviewEnabled());
            renderer.setPictureComparison(true);renderer.setPictureComparison(true);renderer.setPictureComparison(false);
            assertFalse(renderer.isCasPreviewEnabled());
            renderer.setCasPreviewEnabled(true);renderer.setPictureComparison(true);
            assertFalse(renderer.isCasPreviewEnabled());renderer.setPictureComparison(false);
            assertTrue(renderer.isCasPreviewEnabled());
            assertEquals("comparison must not overwrite saved strengths",100,renderer.pictureFilter("noise"));
            renderer.prepareForStop();renderer.stop();
        }
    }
    private void assertStrength(GlesUpscaler gles,float value){assertEquals(value,ReflectionHelpers.<Float>getField(gles,"casStrength"),0);assertEquals(value,Pyro.strength,0);}
}
