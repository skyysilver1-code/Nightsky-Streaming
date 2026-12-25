package com.limelight.binding.video;

import android.app.Application;
import android.graphics.SurfaceTexture;
import android.opengl.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,shadows={GlesFinalHandoffTest.Egl.class,GlesFinalHandoffTest.Ext.class,GlesFinalHandoffTest.Gl20.class,GlesFinalHandoffTest.Gl30.class,GlesFinalHandoffTest.Texture.class})
public class GlesFinalHandoffTest {
    static boolean swapSucceeds;static long timestamp;
    static GlesUpscaler drawing;static long simulatedPresentationNs,observedWorkStartNs;
    static int waitStatus=GLES30.GL_ALREADY_SIGNALED;
    @Implements(EGL14.class) public static class Egl {
        @Implementation protected static boolean eglQuerySurface(EGLDisplay d,EGLSurface s,int attr,int[] a,int offset){a[offset]=attr==EGL14.EGL_WIDTH?640:480;return true;}
        @Implementation protected static boolean eglSwapBuffers(EGLDisplay d,EGLSurface s){
            if(drawing!=null){
                observedWorkStartNs=ReflectionHelpers.getField(drawing,"workStartNs");
                if(simulatedPresentationNs>0)ReflectionHelpers.setField(drawing,"gpuStartNs",System.nanoTime()-simulatedPresentationNs);
            }
            return swapSucceeds;
        }
    }
    @Implements(EGLExt.class) public static class Ext {
        @Implementation protected static boolean eglPresentationTimeANDROID(EGLDisplay d,EGLSurface s,long t){return true;}
    }
    @Implements(GLES20.class) public static class Gl20 {
        @Implementation protected static void glActiveTexture(int v){}
        @Implementation protected static void glBindTexture(int a,int b){}
        @Implementation protected static void glUseProgram(int p){}
        @Implementation protected static void glUniformMatrix4fv(int l,int c,boolean t,float[] m,int o){}
        @Implementation protected static void glBindFramebuffer(int t,int f){}
        @Implementation protected static void glClear(int m){}
        @Implementation protected static void glViewport(int a,int b,int c,int d){}
        @Implementation protected static void glDrawArrays(int a,int b,int c){}
        @Implementation protected static int glGetError(){return GLES20.GL_NO_ERROR;}
        @Implementation protected static void glFlush(){}
    }
    @Implements(GLES30.class) public static class Gl30 {
        @Implementation protected static long glFenceSync(int a,int b){return 1;}
        @Implementation protected static int glClientWaitSync(long a,int b,long c){return waitStatus;}
        @Implementation protected static void glDeleteSync(long v){}
    }
    @Implements(SurfaceTexture.class) public static class Texture {
        @Implementation protected void updateTexImage(){}
        @Implementation protected long getTimestamp(){return timestamp;}
        @Implementation protected void getTransformMatrix(float[] m){for(int i=0;i<16;i++)m[i]=i%5==0?1:0;}
    }
    @Test public void actualDrawReportsOnlyASuccessfullySwappedFinalOutput() throws Exception {
        for(boolean success:new boolean[]{true,false}){
            swapSucceeds=success;drawing=null;simulatedPresentationNs=0;waitStatus=GLES30.GL_ALREADY_SIGNALED;long base=System.nanoTime()-20_000_000;
            FrameLatencyStats stats=new FrameLatencyStats();stats.onFrameReceived(base);
            stats.onDecoderInput(1,77,base,base,base+1_000_000,(char)0);
            stats.onDecoderQueued(77,base+1_000_000);stats.onDecoderOutput(0,77,base+4_000_000);
            long pts=stats.onOutputToPresenter(0,base+5_000_000);
            UpscalingFrameQueue queue=new UpscalingFrameQueue(stats::onFrameReplaced);
            java.lang.reflect.Field singleton=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");singleton.setAccessible(true);Object unsafe=singleton.get(null);
            GlesUpscaler g=(GlesUpscaler)unsafe.getClass().getMethod("allocateInstance",Class.class).invoke(unsafe,GlesUpscaler.class);
            ReflectionHelpers.setField(g,"frames",queue);
            g.setPictureCrop(new float[] {1, 1, 0, 0});
            ReflectionHelpers.setField(g,"frame",new long[]{0,0,0,Long.MIN_VALUE});
            ReflectionHelpers.setField(g,"texture",new SurfaceTexture(1));ReflectionHelpers.setField(g,"lens",com.limelight.binding.video.MagnifierLens.CLOSED);
            ReflectionHelpers.setField(g,"size",new int[2]);ReflectionHelpers.setField(g,"transform",new float[16]);
            ReflectionHelpers.setField(g,"surfaceWidth",640);ReflectionHelpers.setField(g,"surfaceHeight",480);
            ReflectionHelpers.setField(g,"viewport",new int[]{0,0,640,480});
            ReflectionHelpers.setField(g,"mode",UpscalingPolicy.Mode.SHARPEN);
            ReflectionHelpers.setField(g,"policy",new UpscalingPolicy(60));ReflectionHelpers.setField(g,"casUniform",-1);ReflectionHelpers.setField(g,"handler",new android.os.Handler(android.os.Looper.getMainLooper()));
            timestamp=g.releaseSharpenedFrame(0,pts,stats);
            ReflectionHelpers.callInstanceMethod(g,"drawFrame");
            assertEquals(success?1:0,stats.summarize()[2][0],0);
            assertEquals(success?1:0,stats.summarize()[3][0],0);
            assertEquals(0,stats.summarize()[FrameLatencyStats.SCREEN_STAGE][0],0);
            assertEquals(success?UpscalingPolicy.Reason.NONE:UpscalingPolicy.Reason.GPU_ERROR,ReflectionHelpers.<UpscalingPolicy>getField(g,"policy").getReason());
        }
    }
    private GlesUpscaler loadPresenter(UpscalingPolicy.Mode mode) throws Exception {
        java.lang.reflect.Field singleton=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");singleton.setAccessible(true);Object unsafe=singleton.get(null);
        GlesUpscaler g=(GlesUpscaler)unsafe.getClass().getMethod("allocateInstance",Class.class).invoke(unsafe,GlesUpscaler.class);
        ReflectionHelpers.setField(g,"frames",new UpscalingFrameQueue());
        g.setPictureCrop(new float[] {1, 1, 0, 0});
        ReflectionHelpers.setField(g,"frame",new long[]{0,0,0,Long.MIN_VALUE});
        ReflectionHelpers.setField(g,"texture",new SurfaceTexture(1));ReflectionHelpers.setField(g,"lens",com.limelight.binding.video.MagnifierLens.CLOSED);
        ReflectionHelpers.setField(g,"size",new int[2]);ReflectionHelpers.setField(g,"transform",new float[16]);
        ReflectionHelpers.setField(g,"surfaceWidth",640);ReflectionHelpers.setField(g,"surfaceHeight",480);
        ReflectionHelpers.setField(g,"viewport",new int[]{0,0,640,480});ReflectionHelpers.setField(g,"mode",mode);
        ReflectionHelpers.setField(g,"policy",new UpscalingPolicy(120));ReflectionHelpers.setField(g,"casUniform",-1);ReflectionHelpers.setField(g,"handler",new android.os.Handler(android.os.Looper.getMainLooper()));
        drawing=g;swapSucceeds=true;simulatedPresentationNs=0;waitStatus=GLES30.GL_ALREADY_SIGNALED;return g;
    }
    @Test public void casKeepsRunningThroughRepeatedSlowFinalSwaps() throws Exception {
        GlesUpscaler g=loadPresenter(UpscalingPolicy.Mode.SHARPEN);simulatedPresentationNs=40_000_000;
        for(int i=0;i<600;i++){
            timestamp=g.releaseFrame(0,i);ReflectionHelpers.callInstanceMethod(g,"drawFrame");ReflectionHelpers.callInstanceMethod(g,"awaitFence");g.checkHealth();
        }
        UpscalingPolicy p=ReflectionHelpers.getField(g,"policy");assertEquals(UpscalingPolicy.Reason.NONE,p.getReason());assertTrue(p.getAddedMs()>=40);
    }
    @Test public void reconstructionFiltersRetainTheirExistingOverBudgetFallback() throws Exception {
        GlesUpscaler g=loadPresenter(UpscalingPolicy.Mode.SGSR1);simulatedPresentationNs=40_000_000;
        UpscalingPolicy p=ReflectionHelpers.getField(g,"policy");
        for(int i=0;i<600&&p.getReason()==UpscalingPolicy.Reason.NONE;i++){
            timestamp=g.releaseFrame(0,i);ReflectionHelpers.callInstanceMethod(g,"drawFrame");ReflectionHelpers.callInstanceMethod(g,"awaitFence");
        }
        assertEquals(UpscalingPolicy.Reason.SLOW,p.getReason());
    }
    @Test public void oldDecoderQueueAgeDoesNotStartTheCasWorkWatchdog() throws Exception {
        GlesUpscaler g=loadPresenter(UpscalingPolicy.Mode.SHARPEN);UpscalingFrameQueue q=ReflectionHelpers.getField(g,"frames");
        timestamp=q.release(System.nanoTime()-2_000_000_000L,0,7);
        g.checkHealth();assertEquals(UpscalingPolicy.Reason.NONE,ReflectionHelpers.<UpscalingPolicy>getField(g,"policy").getReason());
        long before=System.nanoTime();ReflectionHelpers.callInstanceMethod(g,"drawFrame");
        assertTrue("CAS stall clock must begin after input is latched",observedWorkStartNs>=before);
        assertEquals(UpscalingPolicy.Reason.NONE,ReflectionHelpers.<UpscalingPolicy>getField(g,"policy").getReason());
        ReflectionHelpers.setField(g,"workStartNs",System.nanoTime()-2_000_000_000L);g.checkHealth();
        assertEquals("in-flight presenter stall remains protected",UpscalingPolicy.Reason.SLOW,ReflectionHelpers.<UpscalingPolicy>getField(g,"policy").getReason());
    }
    @Test public void casFenceErrorsStillFallBack() throws Exception {
        GlesUpscaler g=loadPresenter(UpscalingPolicy.Mode.SHARPEN);waitStatus=GLES30.GL_WAIT_FAILED;
        timestamp=g.releaseFrame(0,1);ReflectionHelpers.callInstanceMethod(g,"drawFrame");ReflectionHelpers.callInstanceMethod(g,"awaitFence");
        assertEquals(UpscalingPolicy.Reason.GPU_ERROR,ReflectionHelpers.<UpscalingPolicy>getField(g,"policy").getReason());
    }

}
