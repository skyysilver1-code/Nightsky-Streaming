package com.limelight;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import com.limelight.ui.ThorFrame;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.util.ReflectionHelpers;
import java.util.function.Consumer;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,shadows=PcViewLifecycleTest.NoNativeMoonBridge.class,instrumentedPackages="com.limelight.nvstream.jni")
public class GameThorImageTest {
    static int attachControls(Game game){int id=org.robolectric.shadows.ShadowDisplayManager.addDisplay("w640dp-h480dp");android.view.Display display=((android.hardware.display.DisplayManager)game.getSystemService(android.content.Context.DISPLAY_SERVICE)).getDisplay(id);com.limelight.ui.DesktopControlsPanel.Sink sink=new com.limelight.ui.DesktopControlsPanel.Sink(){public void sendKeys(int[] k){}public void move(float x,float y){}public void scroll(float v,float h){}public void mouseButton(int b,boolean d){}};ReflectionHelpers.setField(game.thorControls,"presentation",new com.limelight.ui.ThorControlsPresentation(game,display,sink,()->{}));return id;}
    @Test public void surfaceCoordinatesAreRoundedOutwardAndClamped(){
        assertEquals(new Rect(192,108,384,216),GameThorCapture.pixels(new RectF(.1f,.1f,.2f,.2f),1920,1080));
        assertEquals(new Rect(0,0,1920,1080),GameThorCapture.pixels(new RectF(-1,-1,2,2),1920,1080));
        assertNull(GameThorCapture.pixels(new RectF(0,0,0,1),1920,1080));assertNull(GameThorCapture.pixels(new RectF(Float.NaN,0,1,1),1920,1080));
    }
    @Test public void unavailableStreamReturnsNoImageWithoutCreatingASurface(){
        Game game=Robolectric.buildActivity(Game.class).get();ThorFrame[] result={new ThorFrame(null,new RectF(),0,0)};GameThorCapture.request(game,new RectF(0,0,1,1),1920,frame->result[0]=frame);assertNull(result[0]);assertNull(game.renderView);
    }
    @Test public void imageBrowserCancellationKeepsGameTaskAndCompletes(){
        Game game=Robolectric.buildActivity(Game.class).get();int[] completed={0};Runnable callback=()->completed[0]++;
        ReflectionHelpers.callInstanceMethod(game.thorControls,"openImage",ReflectionHelpers.ClassParameter.from(String.class,"Default"),ReflectionHelpers.ClassParameter.from(int.class,0),ReflectionHelpers.ClassParameter.from(String.class,"{\"kind\":\"KEY\",\"label\":\"Heal\",\"keys\":[29],\"hold\":true}"),ReflectionHelpers.ClassParameter.from(Runnable.class,callback));assertTrue(game.thorControls.isPickingImage());
        assertNull(shadowOf(game).getNextStartedActivity());com.limelight.ui.ThorImageBrowserDialog browser=ReflectionHelpers.getField(game.thorControls,"imageBrowser");assertTrue(browser.isShowing());browser.dismiss();shadowOf(android.os.Looper.getMainLooper()).idle();assertFalse(game.thorControls.isPickingImage());assertEquals(0,completed[0]);assertEquals(0,game.suppressPipRefCount);game.thorControls.destroy();
    }
}
