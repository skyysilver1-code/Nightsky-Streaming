package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.SeekBar;
import com.limelight.R;
import com.limelight.binding.input.DesktopControlsConfig;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor011Test {
    static class Sink011 extends Sink {
        final List<String> gamepad=new ArrayList<>();int samples;
        public void gamepad(int key,boolean down){gamepad.add(key+":"+down);}
        public ThorStreamStats streamStats(){samples++;return new ThorStreamStats(119.9f,-1,14.5f);}
    }
    private Context theme(Context c){return new ContextThemeWrapper(c,R.style.Theme_Nightjar_ThorControls);}
    private void layout(View v,int w,int h){v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));v.layout(0,0,w,h);}
    private DesktopControlsPanel panel(UiNavigationTest.Screen c,Sink011 sink){DesktopControlsPanel p=new DesktopControlsPanel(theme(c),sink,()->{},()->{},true);c.setContentView(p);p.setMode(DesktopControlsPanel.Mode.COMBINED);layout(p,640,480);return p;}
    @Test public void newSettingsApplyTogetherAndCancelPreservesDefaults(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink011());
            p.showCustomization();((CheckBox)labeled(p,"Show FPS and latency")).setChecked(true);described(p,"Theme: Deep Navy").performClick();((CheckBox)labeled(p,"Scroll momentum")).setChecked(true);((SeekBar)described(p,"Two-finger scroll speed")).setProgress(175);labeled(p,"Cancel").performClick();
            assertFalse(ThorBindings.load(c.get()).performance);assertFalse(ThorTheme.dark(c.get()));assertEquals(100,ThorBindings.load(c.get()).twoFingerSpeed);
            p.showCustomization();((CheckBox)labeled(p,"Show FPS and latency")).setChecked(true);described(p,"Theme: Deep Navy").performClick();((CheckBox)labeled(p,"Scroll momentum")).setChecked(true);((SeekBar)described(p,"Two-finger scroll speed")).setProgress(175);labeled(p,"Apply").performClick();
            ThorBindings saved=ThorBindings.load(c.get());assertTrue(saved.performance);assertTrue(saved.scrollMomentum);assertEquals(200,saved.twoFingerSpeed);assertTrue(ThorTheme.dark(c.get()));assertEquals(0xff02050b,ThorTheme.background(c.get()));assertEquals(0xff0b1422,ThorTheme.surface(c.get()));
        }
    }
    @Test public void hotkeysStayHiddenWhileKeyboardRetainsModifierRowAndSpaceFits(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink011());assertNotNull(described(p,"Win"));assertNotNull(described(p,"Esc"));
            described(p,"Show or hide hotkeys").performClick();layout(p,640,480);assertNotNull(described(p,"Win"));assertNotNull(described(p,"Esc"));assertNull(described(p,"Hotkey bar"));View space=described(p,"Space");assertNotNull(space);int[] where=new int[2];space.getLocationOnScreen(where);assertTrue(where[1]+space.getHeight()<=480-52);
            described(p,"Show or hide hotkeys").performClick();layout(p,640,480);assertNotNull(described(p,"Win"));assertNotNull(described(p,"Esc"));
        }
    }
    @Test public void gamepadBindingsRoundTripAndSharedHoldsReleaseOnlyTheLastOwner() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings b=new ThorBindings();b.visible=true;b.hotkeys[0]=new ThorInputAction(ThorInputAction.Kind.GAMEPAD,"Jump",null,0,true);b.hotkeys[1]=b.hotkeys[0];b.hotkeys[2]=new ThorInputAction(ThorInputAction.Kind.GAMEPAD,"LT",null,15,false);b.save(c.get());Sink011 sink=new Sink011();DesktopControlsPanel p=panel(c.get(),sink);
            described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();layout(p,640,480);android.view.ViewGroup grid=(android.view.ViewGroup)described(p,"Hotkey bar"),row=(android.view.ViewGroup)grid.getChildAt(1);View first=row.getChildAt(0),second=row.getChildAt(1);
            int[] origin=new int[2],buttonPos=new int[2];p.getLocationOnScreen(origin);first.getLocationOnScreen(buttonPos);float x=buttonPos[0]-origin[0]+first.getWidth()/2f,y=buttonPos[1]-origin[1]+first.getHeight()/2f;touch(p,0,MotionEvent.ACTION_DOWN,x,y);assertEquals(Arrays.asList("0:true"),sink.gamepad);touch(second,10,MotionEvent.ACTION_DOWN,10,10);touch(p,20,MotionEvent.ACTION_UP,x,y);assertEquals(Arrays.asList("0:true"),sink.gamepad);p.releaseInputs();assertEquals(Arrays.asList("0:true","0:false"),sink.gamepad);
            row.getChildAt(2).performClick();assertEquals("15:true",sink.gamepad.get(2));shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(65));assertEquals("15:false",sink.gamepad.get(3));
            ThorInputAction loaded=ThorInputAction.fromJson(b.hotkeys[2].toJson(),null);assertEquals(15,loaded.value);assertFalse(loaded.hold);assertEquals("Gamepad: LT",loaded.description());
            assertNull(ThorInputAction.fromJson(new org.json.JSONObject("{\"kind\":\"GAMEPAD\",\"value\":100}"),null));
        }
    }
    @Test public void editorRestoresAndSavesTheChosenGamepadControl() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorInputAction[] saved={null};ThorInputAction initial=new ThorInputAction(ThorInputAction.Kind.GAMEPAD,"Skill",null,16,true);ThorActionEditor e=new ThorActionEditor(theme(c.get()),"Hotkey",initial,false,a->saved[0]=a,()->{});c.get().setContentView(e);labeled(e,"Save binding").performClick();assertEquals(16,saved[0].value);labeled(e,"Left stick up").performClick();labeled(e,"Save binding").performClick();assertEquals(17,saved[0].value);assertEquals("Skill",saved[0].label);assertTrue(saved[0].hold);String output=System.getenv("NIGHTJAR_THOR_PREVIEW");if(output!=null){layout(e,640,480);((android.widget.ScrollView)find(e,android.widget.ScrollView.class)).scrollTo(0,220);render(e,new File(output,"640-gamepad-editor.png"));}
        }
    }
    @Test public void performanceIsCenteredUpdatesWhileActiveAndStopsWhenHidden() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings b=new ThorBindings();b.visible=true;b.performance=true;b.save(c.get());android.preference.PreferenceManager.getDefaultSharedPreferences(c.get()).edit().putBoolean(ThorTheme.PREF,true).apply();Sink011 sink=new Sink011();DesktopControlsPanel p=panel(c.get(),sink);p.setConnectionActive(true);layout(p,640,480);ThorPerformanceView performance=(ThorPerformanceView)find(p,ThorPerformanceView.class);int[] pos=new int[2];performance.getLocationOnScreen(pos);/* Nightsky: the stats sit after the battery and clock, at the left of the status bar. */assertTrue(pos[0]>0&&pos[0]+performance.getWidth()/2<320);assertEquals("120 FPS · 15 ms",performance.getText().toString());
            int before=sink.samples;shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100));assertTrue(sink.samples>before);p.setConnectionActive(false);before=sink.samples;shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2100));assertEquals(before,sink.samples);p.setConnectionActive(true);
            String output=System.getenv("NIGHTJAR_THOR_PREVIEW");if(output!=null){render(p,new File(output,"640-dark-performance.png"));p.showCustomization();render(p,new File(output,"640-new-settings.png"));}
            assertEquals(14,ThorStreamStats.total(3,10,6),0);assertEquals(-1,ThorStreamStats.total(-1,10,6),0);assertEquals(-1,ThorStreamStats.total(3,Float.NaN,6),0);
        }
    }
    @Test public void twoFingerSpeedAndMomentumAreIndependentOfPointerMotionAndCancelCleanly(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink011 sink=new Sink011();DesktopTrackpad pad=new DesktopTrackpad(theme(c.get()),new DesktopControlsConfig(),sink,true);pad.setScrollOptions(200,true);c.get().setContentView(pad);layout(pad,400,240);
            touch(pad,0,MotionEvent.ACTION_DOWN,20,20);multi(pad,20,MotionEvent.ACTION_POINTER_DOWN|256,20,20,60,20);multi(pad,40,MotionEvent.ACTION_MOVE,20,60,60,60);multi(pad,45,MotionEvent.ACTION_POINTER_UP|256,20,60,60,60);touch(pad,50,MotionEvent.ACTION_UP,20,60);assertEquals(240,sink.scrolls.get(0)[0],.01f);assertTrue(sink.moves.isEmpty());assertTrue(sink.buttons.isEmpty());
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(80));assertTrue(sink.scrolls.size()>1);pad.releaseInputs();int before=sink.scrolls.size();shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));assertEquals(before,sink.scrolls.size());
        }
    }
    @Test public void inertiaExpiresAndIgnoresStaleOrCancelledGestures(){
        List<float[]> output=new ArrayList<>();ThorScrollMomentum momentum=new ThorScrollMomentum((v,h)->output.add(new float[]{v,h}));momentum.begin(0);momentum.record(100,0,20);momentum.fling(25);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500));assertFalse(output.isEmpty());int before=output.size();shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));assertEquals(before,output.size());momentum.begin(0);momentum.record(100,0,20);momentum.fling(200);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));assertEquals(before,output.size());
    }
    private void render(View view,File file) throws Exception {shadowOf(Looper.getMainLooper()).idle();layout(view,640,480);Bitmap image=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);view.draw(new Canvas(image));try(FileOutputStream out=new FileOutputStream(file)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}}
    private void multi(View view,long time,int action,float x,float y,float x2,float y2){MotionEvent.PointerProperties[] properties=new MotionEvent.PointerProperties[2];MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[2];for(int i=0;i<2;i++){properties[i]=new MotionEvent.PointerProperties();properties[i].id=i;properties[i].toolType=MotionEvent.TOOL_TYPE_FINGER;coords[i]=new MotionEvent.PointerCoords();coords[i].x=i==0?x:x2;coords[i].y=i==0?y:y2;coords[i].pressure=coords[i].size=1;}MotionEvent event=MotionEvent.obtain(0,time,action,2,properties,coords,0,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);try{view.onTouchEvent(event);}finally{event.recycle();}}
}
