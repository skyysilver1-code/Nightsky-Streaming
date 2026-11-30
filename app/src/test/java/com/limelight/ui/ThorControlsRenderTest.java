package com.limelight.ui;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.ContextThemeWrapper;
import android.view.View;

import com.limelight.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.*;

/** Render the actual Android controls, not a mock-up. Output is for local layout review. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w540dp-h620dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorControlsRenderTest {
    @Test public void renderBottomScreenModes() throws Exception { renderModes(540); }

    @Test @Config(qualifiers="w360dp-h620dp-port-mdpi")
    public void renderCompactBottomScreenModes() throws Exception { renderModes(360); }

    @Test @Config(qualifiers="w640dp-h480dp-land-mdpi")
    public void renderThorLandscapeAndInlineSettings() throws Exception {
        String output=System.getenv("NIGHTJAR_THOR_PREVIEW");org.junit.Assume.assumeTrue(output!=null);
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            DesktopControlsPanel panel=new DesktopControlsPanel(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),new ThorControlsPanelTest.Sink(),()->{},()->{},true);
            c.get().setContentView(panel);panel.setMode(DesktopControlsPanel.Mode.COMBINED);panel.setConnectionActive(true);
            render(panel,640,480,new File(output,"640-keyboard.png"));
            ThorControlsPanelTest.described(panel,"Show or hide hotkeys").performClick();panel.setMode(DesktopControlsPanel.Mode.TRACKPAD);render(panel,640,480,new File(output,"640-hotkeys.png"));
            ThorControlsPanelTest.described(panel,"Hotkey profile: Default").performClick();render(panel,640,480,new File(output,"640-profiles.png"));
            ThorControlsPanelTest.labeled(panel,"Edit 15 hotkeys").performClick();ThorControlsPanelTest.described(panel,"Edit hotkey 1").performClick();render(panel,640,480,new File(output,"640-binding-editor.png"));
            ThorControlsPanelTest.labeled(panel,"Cancel").performClick();ThorControlsPanelTest.labeled(panel,"Done").performClick();ThorControlsPanelTest.labeled(panel,"Done").performClick();
            ThorControlsPanelTest.labeled(panel,"Fn").performClick();render(panel,640,480,new File(output,"640-extended.png"));
            panel.showCustomization();render(panel,640,480,new File(output,"640-settings.png"));
        }
    }

    @Test public void trackpadAppearanceDoesNotChangeWhileTouched() {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            DesktopTrackpad pad=new DesktopTrackpad(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),new com.limelight.binding.input.DesktopControlsConfig(),new ThorControlsPanelTest.Sink(),true);
            pad.measure(View.MeasureSpec.makeMeasureSpec(400,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(240,View.MeasureSpec.EXACTLY));pad.layout(0,0,400,240);
            Bitmap before=Bitmap.createBitmap(400,240,Bitmap.Config.ARGB_8888);pad.draw(new Canvas(before));
            ThorControlsPanelTest.touch(pad,0,android.view.MotionEvent.ACTION_DOWN,50,50);
            Bitmap pressed=Bitmap.createBitmap(400,240,Bitmap.Config.ARGB_8888);pad.draw(new Canvas(pressed));
            assertTrue("No touch highlight or hint on the clean pad",before.sameAs(pressed));
            pad.releaseInputs();before.recycle();pressed.recycle();
        }
    }

    private void render(View panel,int width,int height,File destination) throws Exception {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));panel.layout(0,0,width,height);
        Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);panel.draw(new Canvas(b));
        try(FileOutputStream out=new FileOutputStream(destination)){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));}b.recycle();
    }

    private void renderModes(int width) throws Exception {
        String output=System.getenv("NIGHTJAR_THOR_PREVIEW");
        org.junit.Assume.assumeTrue(output!=null);
        File folder=new File(output);assertTrue(folder.isDirectory()||folder.mkdirs());
        for(DesktopControlsPanel.Mode mode:DesktopControlsPanel.Mode.values()) {
            try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
                DesktopControlsPanel panel=new DesktopControlsPanel(
                        new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),
                        new ThorControlsPanelTest.Sink(),()->{},()->{},true);
                c.get().setContentView(panel);panel.setMode(mode);panel.setConnectionActive(true);
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
                panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(620,View.MeasureSpec.EXACTLY));
                panel.layout(0,0,width,620);
                Bitmap bitmap=Bitmap.createBitmap(width,620,Bitmap.Config.ARGB_8888);
                panel.draw(new Canvas(bitmap));
                try(FileOutputStream file=new FileOutputStream(new File(folder,width+"-"+mode.name().toLowerCase(java.util.Locale.ROOT)+".png"))) {
                    assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,file));
                }
                bitmap.recycle();
                if(mode==DesktopControlsPanel.Mode.COMBINED){
                    ThorControlsPanelTest.described(panel,"Show or hide hotkeys").performClick();
                    render(panel,width,620,new File(folder,width+"-hotkeys.png"));
                }
            }
        }
    }
}
