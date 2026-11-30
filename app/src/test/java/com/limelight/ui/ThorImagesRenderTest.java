package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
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
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorImagesRenderTest {
    @Test public void renderRealImageButtonsAndCropEditor() throws Exception {
        String output=System.getenv("NIGHTJAR_THOR_PREVIEW");org.junit.Assume.assumeTrue(output!=null);
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Context context=new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls);ThorBindings b=new ThorBindings();b.visible=true;
            for(int i=0;i<15;i++){
                Bitmap icon=Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(icon);canvas.drawColor(Color.HSVToColor(new float[]{i*24,.7f,.6f}));Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.WHITE);p.setTextSize(50);p.setTextAlign(Paint.Align.CENTER);canvas.drawText(String.valueOf(i+1),50,68,p);String id=ThorImageStore.saveCrop(context,icon,new RectF(0,0,1,1));ThorHotkeyVisual v=new ThorHotkeyVisual(i==0?ThorHotkeyVisual.Mode.LIVE:ThorHotkeyVisual.Mode.SNAPSHOT,id,new RectF(.4f,.4f,.6f,.6f),2,false).fit(ThorHotkeyVisual.Fit.FILL);b.hotkeys[i]=new ThorInputAction(ThorInputAction.Kind.KEY,"Skill "+(i+1),new int[]{KeyEvent.KEYCODE_1+i%9},0,true,v);
            }b.save(context);
            DesktopControlsPanel panel=new DesktopControlsPanel(context,new ThorImagesTest.ImageSink(),()->{},()->{},true);c.get().setContentView(panel);panel.setMode(DesktopControlsPanel.Mode.COMBINED);render(panel,new File(output,"640-image-hotkeys.png"));
            panel.showCustomization();labeled(panel,"Hotkey profiles & buttons").performClick();render(panel,new File(output,"640-profile-images.png"));labeled(panel,"Edit 15 hotkeys").performClick();described(panel,"Edit hotkey 1").performClick();render(panel,new File(output,"640-image-editor.png"));labeled(panel,"Screen tap").performClick();labeled(panel,"Choose target in preview").performClick();render(panel,new File(output,"640-target-picker.png"));labeled(panel,"Use target").performClick();labeled(panel,"Image").performClick();labeled(panel,"Snapshot").performClick();((android.widget.CheckBox)labeled(panel,"Square crop (1:1)")).setChecked(true);labeled(panel,"Square crop (1:1)").jumpDrawablesToCurrentState();render(panel,new File(output,"640-crop-editor.png"));
        }
    }
    private void render(View view,File destination) throws Exception {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();view.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(480,View.MeasureSpec.EXACTLY));view.layout(0,0,640,480);Bitmap bitmap=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);view.draw(new Canvas(bitmap));try(FileOutputStream out=new FileOutputStream(destination)){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}}
}
