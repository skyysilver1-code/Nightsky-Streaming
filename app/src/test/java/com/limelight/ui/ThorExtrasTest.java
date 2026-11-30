package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import com.limelight.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import java.time.Duration;
import java.util.Arrays;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static com.limelight.ui.ThorControlsPanelTest.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
public class ThorExtrasTest {
    private Context theme(Context c){return new ContextThemeWrapper(c,R.style.Theme_Nightjar_ThorControls);}
    private DesktopControlsPanel panel(UiNavigationTest.Screen screen,Sink sink){DesktopControlsPanel p=new DesktopControlsPanel(theme(screen),sink,()->{},()->{},true);screen.setContentView(p);p.setMode(DesktopControlsPanel.Mode.COMBINED);layout(p,640,480);return p;}
    private void layout(View v,int w,int h){v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));v.layout(0,0,w,h);}
    private View hotkey(View root,int slot){ViewGroup grid=(ViewGroup)described(root,"Hotkey bar");return ((ViewGroup)grid.getChildAt(1+(slot-1)/3)).getChildAt((slot-1)%3);}
    private void swipe(View p,float x,float y,float endX,float endY){touch(p,0,MotionEvent.ACTION_DOWN,x,y);touch(p,30,MotionEvent.ACTION_MOVE,endX,endY);touch(p,60,MotionEvent.ACTION_UP,endX,endY);}

    @Test public void hotkeysHaveThreeColumnsFiveRowsAndSquareButtons(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink());described(p,"Show or hide hotkeys").performClick();p.setMode(DesktopControlsPanel.Mode.TRACKPAD);
            for(int[] size:new int[][]{{640,480},{360,620},{800,620}}){layout(p,size[0],size[1]);ViewGroup grid=(ViewGroup)described(p,"Hotkey bar");View pad=find(p,DesktopTrackpad.class);
                assertEquals(6,grid.getChildCount());for(int y=1;y<=5;y++){ViewGroup row=(ViewGroup)grid.getChildAt(y);assertEquals(3,row.getChildCount());assertTrue(row.getHeight()>=34);for(int x=0;x<3;x++){View button=row.getChildAt(x);assertEquals(button.getWidth(),button.getHeight());assertTrue(button.getWidth()>0);}}
                assertTrue(pad.isShown());assertTrue(pad.getWidth()>=grid.getWidth());assertTrue(grid.getRight()<=pad.getLeft());
            }
            assertTrue(ThorBindings.load(c.get()).visible);described(p,"Show or hide hotkeys").performClick();assertNull(described(p,"Hotkey bar"));
        }
    }
    @Test public void hotkeysShareKeyAndFooterMouseOwnershipSafely(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings binding=new ThorBindings();binding.hotkeys[4]=ThorInputAction.key("Walk one",KeyEvent.KEYCODE_W);binding.hotkeys[5]=ThorInputAction.key("Walk two",KeyEvent.KEYCODE_W);binding.save(c.get());Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink);described(p,"Show or hide hotkeys").performClick();p.setMode(DesktopControlsPanel.Mode.TRACKPAD);layout(p,640,480);
            View hotW=hotkey(p,5),w=hotkey(p,6);touch(hotW,0,MotionEvent.ACTION_DOWN,10,10);touch(w,10,MotionEvent.ACTION_DOWN,10,10);
            assertEquals(Arrays.asList(KeyEvent.KEYCODE_W+":true"),sink.held);touch(hotW,20,MotionEvent.ACTION_UP,10,10);assertEquals(1,sink.held.size());touch(w,30,MotionEvent.ACTION_UP,10,10);assertEquals(KeyEvent.KEYCODE_W+":false",sink.held.get(1));
            View hotLeft=hotkey(p,13),footer=labeled(p,"Left click");touch(hotLeft,40,MotionEvent.ACTION_DOWN,10,10);touch(footer,50,MotionEvent.ACTION_DOWN,10,10);touch(hotLeft,60,MotionEvent.ACTION_UP,10,10);
            assertEquals(Arrays.asList("1:true"),sink.buttons);p.releaseInputs();assertEquals(Arrays.asList("1:true","1:false"),sink.buttons);
        }
    }
    @Test public void edgeSwipesToggleOnceWithoutMovingOrClickingThePc(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink);assertTrue(labeled(p,"q").isShown());
            swipe(p,638,80,575,80);layout(p,640,480);assertFalse(labeled(p,"q").isShown());
            swipe(p,638,80,575,80);layout(p,640,480);assertTrue(labeled(p,"q").isShown());
            swipe(p,2,80,65,80);layout(p,640,480);assertNull(described(p,"Hotkey bar"));assertTrue(ThorBindings.load(c.get()).visible);swipe(p,638,80,575,80);layout(p,640,480);assertNotNull(described(p,"Hotkey bar"));
            assertTrue(sink.moves.isEmpty());assertTrue(sink.buttons.isEmpty());assertTrue(sink.held.isEmpty());
        }
    }
    @Test public void mappedGesturePulsesChordOnceAndVerticalScrollIsPreserved(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings b=new ThorBindings();b.right=new ThorInputAction(ThorInputAction.Kind.KEY,"",new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_K},0,false);b.save(c.get());Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink);
            touch(p,0,MotionEvent.ACTION_DOWN,638,80);touch(p,20,MotionEvent.ACTION_MOVE,570,80);touch(p,30,MotionEvent.ACTION_MOVE,500,80);touch(p,40,MotionEvent.ACTION_UP,500,80);
            assertEquals(Arrays.asList(KeyEvent.KEYCODE_CTRL_LEFT+":true",KeyEvent.KEYCODE_K+":true"),sink.held);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(61));assertEquals(Arrays.asList(KeyEvent.KEYCODE_CTRL_LEFT+":true",KeyEvent.KEYCODE_K+":true",KeyEvent.KEYCODE_K+":false",KeyEvent.KEYCODE_CTRL_LEFT+":false"),sink.held);
            described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();layout(p,640,480);swipe(p,620,60,620,120);assertFalse(sink.scrolls.isEmpty());assertTrue(sink.moves.isEmpty());assertTrue(sink.buttons.isEmpty());described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();assertTrue(labeled(p,"q").isShown());
        }
    }
    @Test public void keyboardLetterEdgesAreOutsideTheGestureBand(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink);View a=labeled(p,"a");int[] pos=new int[2];a.getLocationOnScreen(pos);int[] root=new int[2];p.getLocationOnScreen(root);float y=pos[1]-root[1]+a.getHeight()/2f;
            float x=pos[0]-root[0]+a.getWidth()/2f;swipe(p,x,y,x+70,y);assertTrue(labeled(p,"q").isShown());assertTrue(sink.held.contains(KeyEvent.KEYCODE_A+":true"));assertTrue(sink.held.contains(KeyEvent.KEYCODE_A+":false"));
        }
    }
    @Test public void scrollSideIsAppliedAndCancelRetainsPreviousSide(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink());p.showCustomization();((CheckBox)labeled(p,"Scroll strip on the left")).setChecked(true);labeled(p,"Cancel").performClick();layout(p,640,480);assertFalse(ThorBindings.load(c.get()).scrollLeft);
            p.showCustomization();((CheckBox)labeled(p,"Scroll strip on the left")).setChecked(true);labeled(p,"Apply").performClick();layout(p,640,480);
            View pad=find(p,DesktopTrackpad.class),strip=described(p,"Vertical scroll strip");assertTrue(strip.getRight()<=pad.getLeft());assertTrue(ThorBindings.load(c.get()).scrollLeft);
        }
    }
    @Test public void inlineEditorSavesLabelAndChordWithoutOpeningADialog(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink());android.app.Dialog before=org.robolectric.shadows.ShadowDialog.getLatestDialog();p.showCustomization();labeled(p,"Hotkey profiles & buttons").performClick();labeled(p,"Edit 15 hotkeys").performClick();described(p,"Edit hotkey 1").performClick();
            labeled(p,"Label").performClick();labeled(p,"Edit label").performClick();labeled(p,"Clear label").performClick();for(String ch:new String[]{"h","e","a","l"})labeled(p,ch).performClick();labeled(p,"Binding").performClick();labeled(p,"Key: Esc").performClick();labeled(p,"F5").performClick();labeled(p,"Ctrl").performClick();labeled(p,"Save binding").performClick();
            ThorInputAction action=ThorBindings.load(c.get()).hotkeys[0];assertEquals("heal",action.label);assertArrayEquals(new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_F5},action.keys);assertSame(before,org.robolectric.shadows.ShadowDialog.getLatestDialog());
        }
    }
    @Test public void profileCreationDuplicationAndSwitchReleaseHeldInputs(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink);described(p,"Show or hide hotkeys").performClick();p.setMode(DesktopControlsPanel.Mode.TRACKPAD);layout(p,640,480);View w=hotkey(p,5);touch(w,0,MotionEvent.ACTION_DOWN,10,10);described(p,"Hotkey profile: Default").performClick();assertEquals(KeyEvent.KEYCODE_W+":false",sink.held.get(1));
            labeled(p,"Duplicate").performClick();labeled(p,"Clear name").performClick();for(String ch:new String[]{"A","I","O","N","2"})labeled(p,ch).performClick();labeled(p,"Save profile").performClick();assertEquals("AION2",ThorBindings.load(c.get()).profile);
            described(p,"Select profile: Default").performClick();labeled(p,"Done").performClick();layout(p,640,480);assertNotNull(described(p,"Hotkey profile: Default"));assertEquals(2,ThorBindings.load(c.get()).profiles.size());
        }
    }
    @Test public void headerShowsOnlyBatteryAndClock(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Intent battery=new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL,42).putExtra(BatteryManager.EXTRA_SCALE,100).putExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_CHARGING);c.get().sendStickyBroadcast(battery);
            DesktopControlsPanel p=panel(c.get(),new Sink());p.setConnectionActive(true);ThorStatusView status=(ThorStatusView)find(p,ThorStatusView.class);assertNotNull(described(status,"Battery 42%, charging"));assertEquals(2,status.getChildCount());
            assertTrue(((TextView)status.getChildAt(1)).getText().toString().matches("\\d{1,2}:\\d{2}.*"));assertNull(labeled(p,"Connected · Bottom screen"));
        }
    }
    @Test public void mouseGestureCannotReleaseAHeldFooterButton(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings b=new ThorBindings();b.right=ThorInputAction.mouse("",1);b.save(c.get());Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink);View footer=labeled(p,"Left click");touch(footer,0,MotionEvent.ACTION_DOWN,10,10);
            swipe(p,638,80,575,80);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(61));assertEquals(Arrays.asList("1:true"),sink.buttons);touch(footer,100,MotionEvent.ACTION_UP,10,10);assertEquals(Arrays.asList("1:true","1:false"),sink.buttons);
        }
    }
    @Test public void cancelledEdgeDoesNotFireAndNextTouchWorks(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink);touch(p,0,MotionEvent.ACTION_DOWN,638,80);touch(p,20,MotionEvent.ACTION_CANCEL,638,80);assertTrue(sink.held.isEmpty());assertTrue(sink.buttons.isEmpty());assertTrue(labeled(p,"q").isShown());
            swipe(p,638,80,575,80);layout(p,640,480);assertFalse(labeled(p,"q").isShown());
        }
    }
    @Test public void fullPanelRoutesTwoHotkeyFingersAndReleasesOnClose(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink);described(p,"Show or hide hotkeys").performClick();p.setMode(DesktopControlsPanel.Mode.TRACKPAD);layout(p,640,480);
            View w=hotkey(p,5),d=hotkey(p,9);int[] root=new int[2],a=new int[2],b=new int[2];p.getLocationOnScreen(root);w.getLocationOnScreen(a);d.getLocationOnScreen(b);
            float x=a[0]-root[0]+w.getWidth()/2f,y=a[1]-root[1]+w.getHeight()/2f,dx=b[0]-root[0]+d.getWidth()/2f,dy=b[1]-root[1]+d.getHeight()/2f;
            multi(p,0,MotionEvent.ACTION_DOWN,new int[]{0},new float[]{x,y});multi(p,10,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{0,1},new float[]{x,y,dx,dy});
            assertEquals(Arrays.asList(KeyEvent.KEYCODE_W+":true",KeyEvent.KEYCODE_D+":true"),sink.held);p.releaseInputs();assertTrue(sink.held.contains(KeyEvent.KEYCODE_W+":false"));assertTrue(sink.held.contains(KeyEvent.KEYCODE_D+":false"));assertEquals(4,sink.held.size());
        }
    }
}
