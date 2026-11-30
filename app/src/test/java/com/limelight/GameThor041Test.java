package com.limelight;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import com.limelight.ui.ThorImageImportActivity;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,shadows=PcViewLifecycleTest.NoNativeMoonBridge.class,instrumentedPackages="com.limelight.nvstream.jni")
public class GameThor041Test {
 void open(Game g,Runnable done){ReflectionHelpers.callInstanceMethod(g.thorControls,"openImage",ReflectionHelpers.ClassParameter.from(String.class,"Default"),ReflectionHelpers.ClassParameter.from(int.class,0),ReflectionHelpers.ClassParameter.from(String.class,"{\"kind\":\"KEY\",\"label\":\"Heal\",\"keys\":[29],\"hold\":true}"),ReflectionHelpers.ClassParameter.from(Runnable.class,done));}
 @Test public void browserStaysInOwnerWindowWithoutActivityLaunch(){
  Game g=Robolectric.buildActivity(Game.class).get();int[] finished={0};open(g,()->finished[0]++);assertEquals(1,g.suppressPipRefCount);assertNull(shadowOf(g).getNextStartedActivity());com.limelight.ui.ThorImageBrowserDialog browser=ReflectionHelpers.getField(g.thorControls,"imageBrowser");assertTrue(browser.isShowing());assertSame(g,browser.getOwnerActivity());assertEquals(g.getWindowManager().getDefaultDisplay().getDisplayId(),browser.getWindow().getWindowManager().getDefaultDisplay().getDisplayId());browser.dismiss();shadowOf(Looper.getMainLooper()).idle();assertFalse(g.thorControls.isPickingImage());assertEquals(0,g.suppressPipRefCount);assertEquals(0,finished[0]);assertNull(shadowOf(g).getNextStartedActivity());g.thorControls.destroy();
 }
 @Test public void destructionDismissesBrowserAndRestoresPip(){Game g=Robolectric.buildActivity(Game.class).get();open(g,()->{});com.limelight.ui.ThorImageBrowserDialog browser=ReflectionHelpers.getField(g.thorControls,"imageBrowser");assertTrue(browser.isShowing());g.thorControls.destroy();shadowOf(Looper.getMainLooper()).idle();assertFalse(browser.isShowing());assertFalse(g.thorControls.isPickingImage());assertEquals(0,g.suppressPipRefCount);}
}
