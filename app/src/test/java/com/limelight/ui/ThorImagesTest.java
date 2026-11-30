package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import com.limelight.R;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorImagesTest {
    static Bitmap picture(){Bitmap b=Bitmap.createBitmap(800,400,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(Color.BLUE);Paint p=new Paint();p.setColor(Color.RED);c.drawRect(400,0,800,400,p);p.setColor(Color.YELLOW);c.drawRect(80,280,160,360,p);return b;}
    static class ImageSink extends Sink {
        int captures,imports;boolean delayed;Consumer<ThorFrame> pending;
        final List<RectF> areas=new ArrayList<>();
        @Override public void captureRegion(RectF area,int side,Consumer<ThorFrame> result){captures++;areas.add(new RectF(area));if(delayed)pending=result;else result.accept(new ThorFrame(picture(),area,800,400));}
        @Override public void chooseImage(Consumer<Bitmap> result){imports++;result.accept(picture());}
    }
    private Context theme(Context c){return new ContextThemeWrapper(c,R.style.Theme_Nightjar_ThorControls);}
    private void layout(View v){v.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(480,View.MeasureSpec.EXACTLY));v.layout(0,0,640,480);}
    private ThorActionEditor editor(UiNavigationTest.Screen screen,ImageSink sink,ThorInputAction action,Consumer<ThorInputAction> save){ThorActionEditor e=new ThorActionEditor(theme(screen),"Hotkey 1",action,false,save,()->{},sink);screen.setContentView(e);layout(e);return e;}

    @Test public void visualRoundTripProfilesAndInvalidMetadataAreSafe() throws Exception {
        Context c=RuntimeEnvironment.getApplication();String id=ThorImageStore.saveCrop(c,picture(),new RectF(.5f,0,1,1));ThorHotkeyVisual v=new ThorHotkeyVisual(ThorHotkeyVisual.Mode.LIVE,id,new RectF(.1f,.2f,.3f,.4f),2,false);
        ThorBindings b=new ThorBindings();b.hotkeys[0]=new ThorInputAction(ThorInputAction.Kind.KEY,"Heal",new int[]{KeyEvent.KEYCODE_F1},0,true,v);b.create("Game copy",true);b.save(c);ThorBindings loaded=ThorBindings.load(c);
        assertEquals("Game copy",loaded.profile);assertEquals(id,loaded.hotkeys[0].visual.image);assertEquals(v.region(),loaded.hotkeys[0].visual.region());assertArrayEquals(new int[]{KeyEvent.KEYCODE_F1},loaded.hotkeys[0].keys);
        assertEquals(ThorHotkeyVisual.Mode.NONE,ThorHotkeyVisual.fromJson(new JSONObject("{\"mode\":\"FILE\",\"image\":\"../../other.png\"}")).mode);
        JSONObject invalid=v.toJson();invalid.put("left",2);assertEquals(ThorHotkeyVisual.Mode.NONE,ThorHotkeyVisual.fromJson(invalid).mode);
        assertEquals(ThorHotkeyVisual.Mode.NONE,ThorInputAction.fromJson(new JSONObject("{\"kind\":\"KEY\",\"keys\":[29]}"),null).visual.mode);
    }
    @Test public void storedImagesAreCroppedBoundedAndImportIsDownsampled() throws Exception {
        Context c=RuntimeEnvironment.getApplication();String id=ThorImageStore.saveCrop(c,picture(),new RectF(.5f,0,1,1));Bitmap saved=ThorImageStore.load(c,id);assertEquals(256,saved.getWidth());assertEquals(256,saved.getHeight());assertEquals(Color.RED,saved.getPixel(100,100));assertNull(ThorImageStore.load(c,"../no.png"));
        Bitmap big=Bitmap.createBitmap(2400,1200,Bitmap.Config.ARGB_8888);big.eraseColor(Color.GREEN);File f=new File(c.getCacheDir(),"import.png");try(FileOutputStream out=new FileOutputStream(f)){assertTrue(big.compress(Bitmap.CompressFormat.PNG,100,out));}Bitmap imported=ThorImageStore.importImage(c,Uri.fromFile(f));assertTrue(imported.getWidth()<=1024);assertEquals(2f,imported.getWidth()/(float)imported.getHeight(),.01f);
    }
    @Test public void invalidAndOversizedFilesFailWithoutChangingBindings() throws Exception {
        Context c=RuntimeEnvironment.getApplication();File f=new File(c.getCacheDir(),"invalid.png");try(FileOutputStream out=new FileOutputStream(f)){out.write(new byte[17*1024*1024]);}
        try{ThorImageStore.importImage(c,Uri.fromFile(f));fail("Oversized import accepted");}catch(java.io.IOException expected){}
        assertEquals(ThorHotkeyVisual.Mode.NONE,ThorBindings.load(c).hotkeys[0].visual.mode);
    }
    @Test public void snapshotAndFileEditorsPreserveTheOriginalKeyAndLabel() throws Exception {
        for(String choice:new String[]{"Snapshot","From files","Live crop"}){
            try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
                ImageSink sink=new ImageSink();ThorInputAction[] saved={null};ThorActionEditor e=editor(c.get(),sink,ThorInputAction.key("Heal",KeyEvent.KEYCODE_F5),a->saved[0]=a);
                labeled(e,choice).performClick();assertNotNull(described(e,"Select image crop"));labeled(e,"Use crop").performClick();labeled(e,"Save binding").performClick();
                assertNotNull(saved[0]);assertEquals("Heal",saved[0].label);assertArrayEquals(new int[]{KeyEvent.KEYCODE_F5},saved[0].keys);assertNotEquals(ThorHotkeyVisual.Mode.NONE,saved[0].visual.mode);assertNotNull(ThorImageStore.load(c.get(),saved[0].visual.image));assertFalse(saved[0].visual.showLabel);assertTrue(sink.keys.isEmpty());assertTrue(sink.held.isEmpty());assertTrue(sink.buttons.isEmpty());
            }
        }
    }
    @Test public void cropCancelTextOnlyAndLabelVisibilityAreIndependentOfBindings() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ImageSink sink=new ImageSink();ThorInputAction[] saved={null};ThorActionEditor e=editor(c.get(),sink,ThorInputAction.mouse("Attack",1),a->saved[0]=a);
            labeled(e,"Snapshot").performClick();labeled(e,"Cancel crop").performClick();labeled(e,"Save binding").performClick();assertEquals(ThorHotkeyVisual.Mode.NONE,saved[0].visual.mode);
            labeled(e,"Snapshot").performClick();labeled(e,"Use crop").performClick();((CheckBox)labeled(e,"Show label over image")).setChecked(true);labeled(e,"Save binding").performClick();assertTrue(saved[0].visual.showLabel);assertEquals(1,saved[0].value);
            labeled(e,"Text only").performClick();labeled(e,"Save binding").performClick();assertEquals(ThorHotkeyVisual.Mode.NONE,saved[0].visual.mode);assertEquals(1,saved[0].value);
        }
    }
    @Test public void pendingCaptureCannotSaveAndUnavailableCaptureKeepsOldBinding(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ImageSink sink=new ImageSink();sink.delayed=true;ThorInputAction[] saved={null};ThorActionEditor e=editor(c.get(),sink,ThorInputAction.key("W",KeyEvent.KEYCODE_W),a->saved[0]=a);
            labeled(e,"Snapshot").performClick();assertFalse(labeled(e,"Save binding").isEnabled());sink.pending.accept(null);assertTrue(labeled(e,"Save binding").isEnabled());labeled(e,"Save binding").performClick();assertEquals(ThorHotkeyVisual.Mode.NONE,saved[0].visual.mode);
        }
    }
    @Test public void liveIconsBatchTheirRegionsAndNeverOverlapCaptureRequests() throws Exception {
        Context c=RuntimeEnvironment.getApplication();String id=ThorImageStore.saveCrop(c,picture(),new RectF(0,0,1,1));ImageSink sink=new ImageSink();sink.delayed=true;ThorLiveIcons live=new ThorLiveIcons(sink);
        for(RectF area:new RectF[]{new RectF(.1f,.2f,.2f,.3f),new RectF(.7f,.2f,.8f,.3f)})live.add(new ThorIconButton(c,new ThorHotkeyVisual(ThorHotkeyVisual.Mode.LIVE,id,area,2,false)));
        live.start();shadowOf(Looper.getMainLooper()).idle();assertEquals(1,sink.captures);assertEquals(new RectF(.1f,.2f,.8f,.3f),sink.areas.get(0));shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500));assertEquals(1,sink.captures);
        Consumer<ThorFrame> old=sink.pending;live.stop();live.start();shadowOf(Looper.getMainLooper()).idle();assertEquals(1,sink.captures);old.accept(new ThorFrame(picture(),sink.areas.get(0),800,400));shadowOf(Looper.getMainLooper()).idle();assertEquals(2,sink.captures);live.stop();sink.pending.accept(null);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2));assertEquals(2,sink.captures);
    }
    @Test public void cropTouchCoordinatesStayInsideTheSourceAndDoNotReachTheHost(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            RectF[] result={null};ThorCropEditor e=new ThorCropEditor(theme(c.get()),picture(),new RectF(.4f,.4f,.6f,.6f),area->result[0]=area,()->{});c.get().setContentView(e);layout(e);View v=e.crop;
            touch(v,0,MotionEvent.ACTION_DOWN,30,60);touch(v,20,MotionEvent.ACTION_MOVE,150,130);touch(v,30,MotionEvent.ACTION_UP,150,130);e.crop.zoom(2);labeled(e,"Use crop").performClick();assertTrue(result[0].left>=0&&result[0].top>=0&&result[0].right<=1&&result[0].bottom<=1);assertTrue(result[0].width()>0&&result[0].height()>0);
        }
    }
}
