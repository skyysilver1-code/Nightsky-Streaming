package com.limelight.ui;

import android.app.Application;
import android.view.ContextThemeWrapper;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import com.limelight.R;
import com.limelight.binding.input.DesktopControlsConfig;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.*;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.robolectric.Shadows.shadowOf;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorBottomButtonsTest {
    static class Inputs extends Sink {
        final List<String> gamepads=new ArrayList<>();int taps;boolean picture;boolean original;final Map<String,Integer> filters=new HashMap<>();
        @Override public boolean pictureFiltersAvailable(){return picture;}
        @Override public int pictureFilter(String key){return filters.getOrDefault(key,0);}
        @Override public void setPictureFilter(String key,int value){filters.put(key,value);}
        @Override public void pictureComparison(boolean value){original=value;}
        @Override public void gamepad(int control,boolean down){gamepads.add(control+":"+down);}
        @Override public void tapScreen(ThorScreenPoint point){taps++;}
    }
    private DesktopControlsPanel panel(UiNavigationTest.Screen screen,Inputs sink){
        DesktopControlsConfig config=DesktopControlsConfig.loadDocked(screen);config.middleButton=true;config.saveDocked(screen);
        DesktopControlsPanel p=new DesktopControlsPanel(new ContextThemeWrapper(screen,R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);
        screen.setContentView(p);p.setMode(DesktopControlsPanel.Mode.COMBINED);layout(p);return p;
    }
    private static void layout(View p){p.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(480,View.MeasureSpec.EXACTLY));p.layout(0,0,640,480);}
    private static void click(View p,String label){View v=labeled(p,label);assertNotNull(label,v);v.performClick();}
    private static void tap(View v){touch(v,0,MotionEvent.ACTION_DOWN,10,10);touch(v,20,MotionEvent.ACTION_UP,10,10);}
    @Test public void bottomButtonCanSaveAndRunAStreamAction() {
        try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            List<StreamMenu.Item> invoked = new ArrayList<>();
            Inputs sink = new Inputs() {
                @Override public List<StreamMenu.Entry> streamActions() {
                    return List.of(new StreamMenu.Entry(StreamMenu.Section.QUICK, StreamMenu.Item.CAS,
                            R.string.sharp_cas_menu, R.drawable.ic_cas, null, false));
                }
                @Override public void streamAction(StreamMenu.Item item) { invoked.add(item); }
            };
            DesktopControlsPanel p = panel(c.get(), sink);
            p.showCustomization();
            click(p, "Bottom-row button bindings");
            described(p, "Edit bottom left button").performClick();
            click(p, c.get().getString(R.string.thor_stream_menu_action));
            click(p, c.get().getString(R.string.sharp_cas_menu));
            click(p, "Save binding");
            ThorInputAction binding = ThorBindings.load(c.get()).bottomButtons[0];
            assertEquals(ThorInputAction.Kind.STREAM_MENU, binding.kind);
            assertEquals(StreamMenu.Item.CAS, binding.streamItem);
            click(p, "Done");
            click(p, "Apply");
            click(p, c.get().getString(R.string.sharp_cas_menu));
            assertEquals(List.of(StreamMenu.Item.CAS), invoked);
            assertTrue(sink.buttons.isEmpty());
        }
    }

    @Test public void pictureSlidersChangeIndependentlyAndComparisonResetsOnExit() throws Exception {
        try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Inputs sink=new Inputs();sink.picture=true;DesktopControlsPanel p=panel(c.get(),sink);p.showCustomization();layout(p);
            ((android.widget.SeekBar)described(p,"Noise reduction")).setProgress(20);
            ((android.widget.SeekBar)described(p,"Debanding")).setProgress(15);
            assertEquals(Integer.valueOf(20),sink.filters.get("noise"));assertEquals(Integer.valueOf(15),sink.filters.get("deband"));
            String output=System.getenv("NIGHTJAR_THOR_PREVIEW");if(output!=null){Bitmap image=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);p.draw(new Canvas(image));try(var out=new FileOutputStream(new File(output,"640-picture-settings.png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}image.recycle();}
            labeled(p,"Compare with original").performClick();assertTrue(sink.original);
            labeled(p,"Cancel").performClick();assertFalse(sink.original);
            assertEquals("immediate-save sliders survive Cancel",Integer.valueOf(20),sink.filters.get("noise"));
        }
    }
    @Test public void movingBottomBindingsSavesWholeActionsAndLeavesKeyboardAvailable() throws Exception {
        try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Inputs sink=new Inputs();DesktopControlsPanel p=panel(c.get(),sink);
            ThorControlsLayout layout=(ThorControlsLayout)find(p,ThorControlsLayout.class);
            java.lang.reflect.Method swap=ThorControlsLayout.class.getDeclaredMethod("swapBottom",int.class,int.class,boolean.class);swap.setAccessible(true);
            swap.invoke(layout,0,2,false);
            ThorBindings saved=ThorBindings.load(c.get());
            assertEquals("Right click",saved.bottomButtons[0].displayLabel(0));assertEquals("Left click",saved.bottomButtons[2].displayLabel(2));
            assertNotNull(described(p,c.get().getString(R.string.thor_toggle_keyboard)));
        }
    }
    @Test public void originalMouseDefaultsAndNoExtraButtonsSurviveOldPreferences(){
        try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Inputs sink=new Inputs();DesktopControlsPanel p=panel(c.get(),sink);tap(labeled(p,"Left click"));tap(labeled(p,"Middle"));tap(labeled(p,"Right click"));
            assertEquals(Arrays.asList("1:true","1:false","2:true","2:false","3:true","3:false"),sink.buttons);
            assertTrue(ThorBindings.load(c.get()).extraBottomButtons.isEmpty());assertNotNull(described(p,c.get().getString(R.string.thor_toggle_keyboard)));
        }
    }
    @Test public void editorSavesWinDChordAndCancelRetainsTheOriginalBinding(){
        try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Inputs sink=new Inputs();DesktopControlsPanel p=panel(c.get(),sink);p.showCustomization();click(p,"Bottom-row button bindings");
            described(p,"Edit bottom left button").performClick();click(p,"Keyboard");click(p,"Key: W");click(p,"D");click(p,"Win");((CheckBox)labeled(p,"Hold while pressed")).setChecked(false);click(p,"Save binding");
            ThorInputAction saved=ThorBindings.load(c.get()).bottomButtons[0];assertArrayEquals(new int[]{KeyEvent.KEYCODE_META_LEFT,KeyEvent.KEYCODE_D},saved.keys);assertFalse(saved.hold);
            described(p,"Edit bottom left button").performClick();click(p,"Disabled");click(p,"Cancel");assertEquals(ThorInputAction.Kind.KEY,ThorBindings.load(c.get()).bottomButtons[0].kind);
            click(p,"Done");click(p,"Apply");layout(p);tap(labeled(p,"Left click"));shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(70));
            assertEquals(Arrays.asList(KeyEvent.KEYCODE_META_LEFT+":true",KeyEvent.KEYCODE_D+":true",KeyEvent.KEYCODE_D+":false",KeyEvent.KEYCODE_META_LEFT+":false"),sink.held);
            assertTrue(sink.buttons.isEmpty());assertNull(labeled(p,"From files"));
        }
    }
    @Test public void customFooterSharesHeldOwnershipAndReleasesGamepadOnSettings(){
        try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings b=ThorBindings.load(c.get());b.visible=true;b.bottomButtons[0]=ThorInputAction.key("Walk",KeyEvent.KEYCODE_W);b.bottomButtons[1]=new ThorInputAction(ThorInputAction.Kind.GAMEPAD,"Guard",null,0,true);b.bottomButtons[2]=new ThorInputAction(ThorInputAction.Kind.SCREEN_TAP,"Skill",null,0,false,ThorHotkeyVisual.NONE,new ThorScreenPoint(.5f,.5f,16f/9));b.save(c.get());
            Inputs sink=new Inputs();DesktopControlsPanel p=panel(c.get(),sink);
            View walk=labeled(p,"Walk"),w=labeled(p,"w");touch(walk,0,MotionEvent.ACTION_DOWN,5,5);touch(w,1,MotionEvent.ACTION_DOWN,5,5);touch(walk,2,MotionEvent.ACTION_UP,5,5);assertEquals(1,sink.held.size());touch(w,3,MotionEvent.ACTION_UP,5,5);assertEquals(2,sink.held.size());
            tap(labeled(p,"Skill"));shadowOf(Looper.getMainLooper()).idle();assertEquals(1,sink.taps);touch(labeled(p,"Guard"),4,MotionEvent.ACTION_DOWN,5,5);p.showCustomization();assertEquals(Arrays.asList("0:true","0:false"),sink.gamepads);
        }
    }
    @Test public void tenExtrasFitInTwoRowsWithKeyboardAndHotkeysAndEnforceTheCap() throws Exception {
        try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings b=ThorBindings.load(c.get());b.visible=true;for(int i=0;i<12;i++)b.extraBottomButtons.add(ThorInputAction.key("Skill "+(i+1),KeyEvent.KEYCODE_F1+i));b.save(c.get());
            assertEquals(10,ThorBindings.load(c.get()).extraBottomButtons.size());Inputs sink=new Inputs();DesktopControlsPanel p=panel(c.get(),sink);
            ViewGroup extra=(ViewGroup)described(p,"Extra bottom buttons");assertEquals(2,extra.getChildCount());
            for(int i=1;i<=10;i++){View button=labeled(extra,"Skill "+i);Rect bounds=new Rect(0,0,button.getWidth(),button.getHeight());p.offsetDescendantRectToMyCoords(button,bounds);assertTrue(bounds.top>=0&&bounds.bottom<=480);assertTrue(button.getWidth()>=100);assertTrue(button.getHeight()>=36);}
            String output=System.getenv("NIGHTJAR_THOR_PREVIEW");if(output!=null){shadowOf(Looper.getMainLooper()).idle();layout(p);Bitmap image=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);p.draw(new Canvas(image));try(var out=new FileOutputStream(new File(output,"640-bottom-buttons.png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}image.recycle();}
            View space=labeled(find(p,android.widget.ScrollView.class),"Space");Rect rect=new Rect();assertTrue("Space must remain visible",space.getGlobalVisibleRect(rect));assertTrue("Space visible height="+rect.height()+" measured height="+space.getHeight()+" root height="+p.getHeight(),rect.height()>=30);
            tap(labeled(extra,"Skill 10"));assertEquals(KeyEvent.KEYCODE_F10+":true",sink.held.get(0));

            p.showCustomization();click(p,"Bottom-row button bindings");assertFalse(described(p,"Add bottom button").isEnabled());described(p,"Remove extra bottom button 10").performClick();assertEquals(9,ThorBindings.load(c.get()).extraBottomButtons.size());
            described(p,"Add bottom button").performClick();click(p,"Cancel");assertEquals(9,ThorBindings.load(c.get()).extraBottomButtons.size());
        }
    }

    @Test public void hideButtonCanQuitOnHoldAndAlignsTheBatteryWithTheFooter() {
        try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            int[] quits = {0};
            Inputs sink = new Inputs() {
                @Override public void quitStream() { quits[0]++; }
            };
            DesktopControlsPanel panel = panel(c.get(), sink);
            String hide = c.get().getString(R.string.desktop_controls_hide);
            assertFalse(described(panel, hide).isLongClickable());
            panel.showCustomization();
            described(panel, "Settings category: Buttons").performClick();
            click(panel, c.get().getString(R.string.thor_hold_hide_to_quit));
            click(panel, "Apply");
            layout(panel);

            assertTrue(ThorBindings.load(c.get()).holdHideToQuit);
            assertTrue(described(panel, hide).performLongClick());
            assertEquals(1, quits[0]);
            View battery = ((ThorStatusView) find(panel, ThorStatusView.class)).getChildAt(0);
            int[] batteryAt = new int[2], buttonAt = new int[2];
            battery.getLocationOnScreen(batteryAt);
            labeled(panel, "Left click").getLocationOnScreen(buttonAt);
            assertEquals(buttonAt[0], batteryAt[0]);
        }
    }

    @Test public void extraButtonsPerRowSavesAndWrapsTheRemainingButtons() {
        try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            ThorBindings bindings = ThorBindings.load(c.get());
            for (int i = 0; i < 10; i++) bindings.extraBottomButtons.add(ThorInputAction.key("Skill " + i, KeyEvent.KEYCODE_F1 + i));
            bindings.save(c.get());
            DesktopControlsPanel panel = panel(c.get(), new Inputs());
            for (int count : new int[] {6, 7}) {
                panel.showCustomization();
                click(panel, "Bottom-row button bindings");
                described(panel, count + " extra buttons per row").performClick();
                assertEquals(count, ThorBindings.load(c.get()).extraPerRow);
                click(panel, "Done");
                click(panel, "Apply");
                layout(panel);
                ViewGroup extras = (ViewGroup) described(panel, "Extra bottom buttons");
                assertEquals(2, extras.getChildCount());
                assertEquals(count, ((ViewGroup) extras.getChildAt(0)).getChildCount());
                assertEquals(10 - count, ((ViewGroup) extras.getChildAt(1)).getChildCount());
            }
        }
    }
}
