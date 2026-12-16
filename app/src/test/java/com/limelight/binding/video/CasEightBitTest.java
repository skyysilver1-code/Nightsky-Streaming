package com.limelight.binding.video;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.view.Surface;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,shadows={CasEightBitTest.Gles.class,com.limelight.PcViewLifecycleTest.NoNativeMoonBridge.class},instrumentedPackages="com.limelight.nvstream.jni")
public class CasEightBitTest {
    @Implements(value=GlesUpscaler.class,isInAndroidSdk=false)
    public static class Gles {
        static int created;static boolean tenBit;static String detail;
        @Implementation protected void __constructor__(Context context, Surface output, UpscalingPolicy.Mode mode,
                                                       int width, int height, boolean stretch, int sharpness,
                                                       UpscalingPolicy policy, Packed444 packing, boolean ten,
                                                       byte[] metadata, boolean frameWarp, boolean colorLutOnly) {
            created++;
            tenBit = ten;
        }
        @Implementation protected void setCasStrength(float strength){}
        @Implementation protected void setPictureCrop(float[] crop){}
        @Implementation protected void close(){}
        @Implementation protected String failureDetail(){return detail;}
    }
    private MediaCodecDecoderRenderer renderer(Activity c,boolean ten,boolean sdr,Boolean hdr){
        Gles.created=0;Gles.detail=null;
        ReflectionHelpers.setStaticField(MediaCodecHelper.class,"initialized",true);
        PreferenceConfiguration p=new PreferenceConfiguration();p.upscalingMode=UpscalingPolicy.Mode.SHARPEN;
        MediaCodecDecoderRenderer r=new MediaCodecDecoderRenderer(c,p,null,0,false,false,"",null);
        ReflectionHelpers.setField(r,"initialWidth",1920);ReflectionHelpers.setField(r,"initialHeight",1080);
        ReflectionHelpers.setField(r,"renderWidth",1920);ReflectionHelpers.setField(r,"renderHeight",1080);
        ReflectionHelpers.setField(r,"refreshRate",120);
        ReflectionHelpers.setField(r,"videoFormat",ten?MoonBridge.VIDEO_FORMAT_H265_MAIN10:MoonBridge.VIDEO_FORMAT_H265);
        r.setSdr10Requested(sdr);ReflectionHelpers.setField(r,"currentHdrMode",hdr);return r;
    }
    private void format(MediaCodecDecoderRenderer r,int color,int transfer){
        MediaFormat f=MediaFormat.createVideoFormat("video/hevc",1920,1080);
        f.setInteger(MediaFormat.KEY_COLOR_FORMAT,color);f.setInteger(MediaFormat.KEY_COLOR_TRANSFER,transfer);
        ReflectionHelpers.setField(r,"outputFormat",f);ReflectionHelpers.callInstanceMethod(r.vulkanHelper,"checkUpscalingOutputFormat");
    }
    @Test public void hevcEightBitSdrUsesTheOriginalEightBitCasConstructor(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).create()){
            MediaCodecDecoderRenderer r=renderer(c.get(),false,false,false);
            ReflectionHelpers.callInstanceMethod(r,"setupUpscaling");assertEquals(1,Gles.created);assertFalse(Gles.tenBit);
            format(r,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,MediaFormat.COLOR_TRANSFER_SDR_VIDEO);
            assertTrue(r.getCasStatus().contains("active"));assertFalse(r.getCasStatus().contains("10-bit"));r.prepareForStop();r.stop();
        }
    }
    @Test public void allTenBitAndHdrCasRequestsStayOnDirectOutput(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).create()){
            for(Boolean hdr:new Boolean[]{false,true,null}){
                MediaCodecDecoderRenderer r=renderer(c.get(),true,true,hdr);
                ReflectionHelpers.callInstanceMethod(r,"setupUpscaling");assertEquals(0,Gles.created);
                assertTrue(r.getCasStatus().contains("bypassed"));r.prepareForStop();r.stop();
            }
        }
    }
    @Test public void unexpectedP010OrHdrTransferStillBypassesEightBitCas(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).create()){
            for(boolean p010:new boolean[]{true,false}){
                MediaCodecDecoderRenderer r=renderer(c.get(),false,false,false);ReflectionHelpers.callInstanceMethod(r,"setupUpscaling");
                format(r,p010?MediaCodecInfo.CodecCapabilities.COLOR_FormatYUVP010:MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,p010?MediaFormat.COLOR_TRANSFER_SDR_VIDEO:MediaFormat.COLOR_TRANSFER_ST2084);
                assertTrue(r.getCasStatus().contains("bypassed"));r.prepareForStop();r.stop();
            }
        }
    }
    @Test public void vulkanBypassStillExplainsTheRequiredSetting(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).create()){
            MediaCodecDecoderRenderer r=renderer(c.get(),false,false,false);ReflectionHelpers.callInstanceMethod(r,"setupUpscaling");
            ReflectionHelpers.setField(r,"wantVulkan",true);assertTrue(r.getCasStatus().contains("turn off Render through Vulkan"));r.prepareForStop();r.stop();
        }
    }
    @Test public void failedPresenterDetailSurvivesFallback(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).create()){
            MediaCodecDecoderRenderer r=renderer(c.get(),false,false,false);ReflectionHelpers.callInstanceMethod(r,"setupUpscaling");
            ReflectionHelpers.<UpscalingPolicy>getField(r,"upscalingPolicy").fail(UpscalingPolicy.Reason.GPU_ERROR);
            Gles.detail="EGL swap failed";ReflectionHelpers.callInstanceMethod(r.vulkanHelper,"closeUpscaler");assertTrue(r.getCasStatus().contains(Gles.detail));r.prepareForStop();r.stop();
        }
    }
    @Test public void aRealPresenterStallIsNamedSeparatelyFromTheRemovedFrameBudgetCutoff(){
        try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).create()){
            MediaCodecDecoderRenderer r=renderer(c.get(),false,false,false);ReflectionHelpers.callInstanceMethod(r,"setupUpscaling");
            ReflectionHelpers.<UpscalingPolicy>getField(r,"upscalingPolicy").checkStall(UpscalingPolicy.STALL_LIMIT_NS+1);
            assertTrue(r.getCasStatus().contains("stalled for over one second"));r.prepareForStop();r.stop();
        }
    }
}
