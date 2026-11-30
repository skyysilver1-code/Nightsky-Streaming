package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.SeekBar;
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
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor009Test {
    static class CasSink extends Sink {
        int intensity=50,saved=-1;boolean enabled=true;
        public boolean casAvailable(){return true;}
        public boolean casEnabled(){return enabled;}
        public void setCasEnabled(boolean on){enabled=on;}
        public int casIntensity(){return intensity;}
        public void setCasIntensity(int value){intensity=value;}
        public void saveCasIntensity(int value){saved=value;}
        public String casStatus(){return enabled?"AMD CAS: active · "+intensity+"%":"AMD CAS: off for comparison";}
    }
    private Context theme(Context c){return new ContextThemeWrapper(c,R.style.Theme_Nightjar_ThorControls);}
    @Test public void intensityPreviewsLiveAndCancelRestoresBothComparisonAndStrength(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            CasSink sink=new CasSink();DesktopControlsPanel panel=new DesktopControlsPanel(theme(c.get()),sink,()->{},()->{},true);c.get().setContentView(panel);
            panel.showCustomization();((SeekBar)described(panel,"Sharpening strength")).setProgress(85);
            assertEquals(85,sink.intensity);assertEquals(-1,sink.saved);assertNotNull(labeled(panel,"AMD CAS: active · 85%"));
            ((android.widget.CheckBox)labeled(panel,"Preview AMD CAS sharpening")).setChecked(false);
            labeled(panel,"Cancel").performClick();assertEquals(50,sink.intensity);assertTrue(sink.enabled);assertEquals(-1,sink.saved);
        }
    }
    @Test public void draftSurvivesSubpagesAndApplySavesOnlyChangedIntensity() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            CasSink sink=new CasSink();DesktopControlsPanel panel=new DesktopControlsPanel(theme(c.get()),sink,()->{},()->{},true);c.get().setContentView(panel);
            panel.showCustomization();labeled(panel,"Apply").performClick();assertEquals(-1,sink.saved);
            panel.showCustomization();((SeekBar)described(panel,"Sharpening strength")).setProgress(70);
            labeled(panel,"Hotkey profiles & buttons").performClick();labeled(panel,"Done").performClick();
            assertEquals(70,((SeekBar)described(panel,"Sharpening strength")).getProgress());
            String output=System.getenv("NIGHTJAR_THOR_PREVIEW");if(output!=null){Bitmap b=draw(panel,640,480);try(FileOutputStream out=new FileOutputStream(new File(output,"640-cas-intensity.png"))){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));}}
            labeled(panel,"Apply").performClick();assertEquals(70,sink.saved);assertEquals(70,sink.intensity);
            panel.showCustomization();((SeekBar)described(panel,"Sharpening strength")).setProgress(0);labeled(panel,"Apply").performClick();assertEquals(0,sink.saved);
        }
    }
    @Test public void stealthDarkerUsesABlackToolbar() {
        try (var activity = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Context context = theme(activity.get());
            ThorTheme.saveMode(context, ThorTheme.STEALTH_DARKER);
            var background = (android.graphics.drawable.ColorDrawable) ThorTheme.header(context, Color.RED);
            assertEquals(Color.BLACK, background.getColor());
        }
    }

    @Test public void sharpeningChoiceSavesOnlyOnApply() {
        try (var activity = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            class ModeSink extends CasSink {
                com.limelight.binding.video.UpscalingPolicy.Mode saved = activeSharpeningMode();
                @Override public com.limelight.binding.video.UpscalingPolicy.Mode savedSharpeningMode() { return saved; }
                @Override public void saveSharpeningMode(com.limelight.binding.video.UpscalingPolicy.Mode mode) { saved = mode; }
            }
            ModeSink sink = new ModeSink();
            DesktopControlsPanel panel = new DesktopControlsPanel(theme(activity.get()), sink, () -> {}, () -> {}, true);
            activity.get().setContentView(panel);
            panel.showCustomization();
            described(panel, "Sharpening: LumaSharpen").performClick();
            labeled(panel, "Cancel").performClick();
            assertEquals(com.limelight.binding.video.UpscalingPolicy.Mode.SHARPEN, sink.saved);
            panel.showCustomization();
            described(panel, "Sharpening: LumaSharpen").performClick();
            labeled(panel, "Apply").performClick();
            assertEquals(com.limelight.binding.video.UpscalingPolicy.Mode.LUMA_SHARPEN, sink.saved);
            panel.showCustomization();
            assertTrue(described(panel, "Sharpening: LumaSharpen").isSelected());
        }
    }
    @Test public void allImageSourcesKeepCurvedCornersAndTheButtonBorderWhenFilled() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Context context=theme(c.get());Bitmap source=Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888);source.eraseColor(Color.WHITE);String id=ThorImageStore.saveCrop(context,source,new RectF(0,0,1,1));
            for(ThorHotkeyVisual.Mode mode:new ThorHotkeyVisual.Mode[]{ThorHotkeyVisual.Mode.LIVE,ThorHotkeyVisual.Mode.SNAPSHOT,ThorHotkeyVisual.Mode.FILE}){
                ThorHotkeyVisual visual=new ThorHotkeyVisual(mode,id,new RectF(0,0,1,1),1,true).fit(ThorHotkeyVisual.Fit.FILL);
                ThorIconButton icon=new ThorIconButton(context,visual);icon.setBackground(ThorButtonShape.drawable(context,Color.BLACK,Color.RED));icon.setText("");
                if(mode==ThorHotkeyVisual.Mode.LIVE)icon.frame(new ThorFrame(source,new RectF(0,0,1,1),100,100));
                for(boolean pressed:new boolean[]{false,true}){icon.setPressed(pressed);Bitmap result=draw(icon,90,40);
                    assertEquals("outer rounded corner",0,Color.alpha(result.getPixel(0,0)));
                    assertEquals("image must not square off corner",0,Color.alpha(result.getPixel(2,2)));
                    assertEquals("border stays visible",Color.RED,result.getPixel(45,0));
                    assertTrue("image reaches inside top edge",Color.red(result.getPixel(45,2))>0);
                    assertTrue("curved image reaches middle",Color.alpha(result.getPixel(45,15))>0);
                }
            }
        }
    }
    private Bitmap draw(View view,int width,int height){org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));view.layout(0,0,width,height);Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);view.draw(new Canvas(b));return b;}
}
