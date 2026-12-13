package com.limelight.ui;
import android.app.Application;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.time.Duration;
import java.util.*;
import static org.junit.Assert.*;
import static com.limelight.ui.ThorControlsPanelTest.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor031Test {
 private void idle(long ms){org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
 private DesktopControlsPanel panel(UiNavigationTest.Screen activity,Thor019Test.Inputs sink,boolean hold){ThorBindings b=ThorBindings.load(activity);b.holdModifiers=hold;b.save(activity);DesktopControlsPanel p=Thor019Test.panel(activity,sink);Thor019Test.layout(p,640,480);return p;}
 private View key(View p,String label){return described(described(p,"PC keyboard"),label);}
 @Test public void modifierLabelsMatchKeysRestoredShiftAndToolbarHasSmallGaps(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   DesktopControlsPanel p=panel(c.get(),new Thor019Test.Inputs(),false);int expected=((TextView)key(p,"a")).getCurrentTextColor();
   for(String label:new String[]{"Win","Ctrl","Alt","⇧"})assertEquals(expected,((TextView)key(p,label)).getCurrentTextColor());
   ScrollView keyboard=(ScrollView)described(p,"PC keyboard");ViewGroup rows=(ViewGroup)keyboard.getChildAt(0),top=(ViewGroup)rows.getChildAt(0);assertEquals("Shift follows Win directly", "⇧",((TextView)top.getChildAt(2)).getText().toString());
   int shifts=0;for(int y=0;y<rows.getChildCount();y++){ViewGroup row=(ViewGroup)rows.getChildAt(y);for(int x=0;x<row.getChildCount();x++)if("⇧".contentEquals(((TextView)row.getChildAt(x)).getText()))shifts++;}assertEquals(2,shifts);
   ViewGroup toolbar=(ViewGroup)labeled(p,"Fn").getParent();for(int i=1;i<toolbar.getChildCount();i++)assertEquals(3,toolbar.getChildAt(i).getLeft()-toolbar.getChildAt(i-1).getRight());
  }
 }
 @Test public void ctrlLiftBeforeLetterDoesNotLeaveCtrlHeld(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,false);
   View ctrl=key(p,"Ctrl"),w=key(p,"w");touch(ctrl,0,MotionEvent.ACTION_DOWN,10,10);touch(w,20,MotionEvent.ACTION_DOWN,10,10);touch(ctrl,30,MotionEvent.ACTION_UP,10,10);touch(w,50,MotionEvent.ACTION_UP,10,10);
   assertEquals(Arrays.asList(KeyEvent.KEYCODE_CTRL_LEFT+":true",KeyEvent.KEYCODE_W+":true",KeyEvent.KEYCODE_CTRL_LEFT+":false",KeyEvent.KEYCODE_W+":false"),sink.held);
   assertTrue("physical holds do not latch on release",sink.keys.isEmpty());
   touch(key(p,"Alt"),100,MotionEvent.ACTION_DOWN,10,10);p.showCustomization();assertEquals(KeyEvent.KEYCODE_ALT_LEFT+":false",sink.held.get(sink.held.size()-1));
  }
 }
 @Test public void heldWinShortcutFlushesBeforeLetterAndCancelledWinNeverFiresLater(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,true);View win=key(p,"Win"),d=key(p,"d");
   touch(win,0,MotionEvent.ACTION_DOWN,10,10);touch(d,20,MotionEvent.ACTION_DOWN,10,10);touch(win,30,MotionEvent.ACTION_UP,10,10);touch(d,40,MotionEvent.ACTION_UP,10,10);idle(800);
   assertEquals(Arrays.asList(KeyEvent.KEYCODE_META_LEFT+":true",KeyEvent.KEYCODE_D+":true",KeyEvent.KEYCODE_META_LEFT+":false",KeyEvent.KEYCODE_D+":false"),sink.held);assertTrue(sink.keys.isEmpty());
   int before=sink.held.size();touch(win,300,MotionEvent.ACTION_DOWN,10,10);touch(win,320,MotionEvent.ACTION_CANCEL,10,10);idle(800);assertEquals(before,sink.held.size());
  }
 }
 @Test public void doubleShiftTogglesCapsWithoutShiftingNumbersInBothModes(){
  for(boolean hold:new boolean[]{false,true})try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,hold);View shift=key(p,"⇧");
   if(hold){touch(shift,0,MotionEvent.ACTION_DOWN,10,10);touch(shift,60,MotionEvent.ACTION_UP,10,10);}else shift.performClick();idle(80);
   if(hold){touch(shift,140,MotionEvent.ACTION_DOWN,10,10);touch(shift,200,MotionEvent.ACTION_UP,10,10);}else shift.performClick();
   assertEquals(1,sink.keys.size());assertArrayEquals(new int[]{KeyEvent.KEYCODE_CAPS_LOCK},sink.keys.get(0));assertEquals("A",((TextView)key(p,"a")).getText().toString());assertEquals("1",((TextView)key(p,"1")).getText().toString());assertEquals("⇪",((TextView)shift).getText().toString());
   idle(400);if(hold){touch(shift,700,MotionEvent.ACTION_DOWN,10,10);idle(600);touch(shift,1400,MotionEvent.ACTION_UP,10,10);assertEquals("a long hold does not toggle caps",1,sink.keys.size());}
  }
 }
 @Test public void ctrlAltAndWinHoldTapAndDoubleTapLikeShift(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,false);
   View ctrl=key(p,"Ctrl"),w=key(p,"w");
   touch(ctrl,0,MotionEvent.ACTION_DOWN,10,10);assertEquals("Ctrl goes down at once, as a real key",KeyEvent.KEYCODE_CTRL_LEFT+":true",sink.held.get(0));
   touch(ctrl,40,MotionEvent.ACTION_UP,10,10);assertTrue("a tap arms it",ctrl.isSelected());
   touch(w,200,MotionEvent.ACTION_DOWN,10,10);touch(w,240,MotionEvent.ACTION_UP,10,10);assertFalse("armed Ctrl is used up by one key",ctrl.isSelected());
   idle(600);touch(ctrl,1000,MotionEvent.ACTION_DOWN,10,10);touch(ctrl,1040,MotionEvent.ACTION_UP,10,10);touch(ctrl,1100,MotionEvent.ACTION_DOWN,10,10);touch(ctrl,1140,MotionEvent.ACTION_UP,10,10);
   assertTrue("a double tap keeps it armed",ctrl.isSelected());
   touch(w,1400,MotionEvent.ACTION_DOWN,10,10);touch(w,1440,MotionEvent.ACTION_UP,10,10);assertTrue("still armed after a key",ctrl.isSelected());
   touch(ctrl,3000,MotionEvent.ACTION_DOWN,10,10);touch(ctrl,3040,MotionEvent.ACTION_UP,10,10);assertFalse("a tap on a kept Ctrl clears it",ctrl.isSelected());
   idle(600);View win=key(p,"Win");touch(win,4000,MotionEvent.ACTION_DOWN,10,10);touch(win,4040,MotionEvent.ACTION_UP,10,10);assertTrue(win.isSelected());
  }
 }
 @Test public void doubleTapOnWinOpensTheStartMenuInsteadOfKeepingItArmed(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,false);View win=key(p,"Win");
   touch(win,1000,MotionEvent.ACTION_DOWN,10,10);touch(win,1040,MotionEvent.ACTION_UP,10,10);assertTrue("a tap arms Win",win.isSelected());
   touch(win,1100,MotionEvent.ACTION_DOWN,10,10);touch(win,1140,MotionEvent.ACTION_UP,10,10);
   assertFalse("a double tap does not keep Win armed",win.isSelected());
   assertEquals(1,sink.keys.size());assertArrayEquals(new int[]{KeyEvent.KEYCODE_META_LEFT},sink.keys.get(0));
  }
 }
 @Test public void shiftBesideWinSendsRightShift(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,false);
   ViewGroup rows=(ViewGroup)((ScrollView)described(p,"PC keyboard")).getChildAt(0),top=(ViewGroup)rows.getChildAt(0);View shift=top.getChildAt(2);
   touch(shift,0,MotionEvent.ACTION_DOWN,10,10);assertEquals(KeyEvent.KEYCODE_SHIFT_RIGHT+":true",sink.held.get(0));touch(shift,40,MotionEvent.ACTION_UP,10,10);
  }
 }
 @Test public void numpadToggleSwapsLettersForRealNumpadKeys(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,false);
   described(p,"Number pad").performClick();Thor019Test.layout(p,640,480);
   View seven=key(p,"7");seven.performClick();assertArrayEquals(new int[]{KeyEvent.KEYCODE_NUMPAD_7},sink.keys.get(sink.keys.size()-1));
   key(p,"+").performClick();assertArrayEquals(new int[]{KeyEvent.KEYCODE_NUMPAD_ADD},sink.keys.get(sink.keys.size()-1));
   assertNotNull(key(p,"Num"));assertNotNull(key(p,"0"));
   described(p,"Number pad").performClick();Thor019Test.layout(p,640,480);assertNotNull(key(p,"q"));
  }
 }
 @Test public void clipboardKeyTapDoubleTapAndHoldList(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   ThorClipboard.reset();
   ((android.content.ClipboardManager)c.get().getSystemService(android.content.Context.CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("t","first copy"));
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,false);
   View clip=described(p,"Clipboard");
   clip.performClick();idle(500);assertArrayEquals("one tap is a real Ctrl+C",new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_C},sink.keys.get(sink.keys.size()-1));
   clip.performClick();clip.performClick();idle(500);assertEquals("a double tap pastes the newest copied text",java.util.Collections.singletonList("first copy"),sink.texts);
   clip.performLongClick();assertNotNull(described(p,"Paste: first copy"));
   described(p,"Remove: first copy").performClick();assertNull(described(p,"Paste: first copy"));
  }
 }
 private static float seen(View v){float a=1f;for(View x=v;x!=null;){a*=x.getAlpha();x=x.getParent() instanceof View?(View)x.getParent():null;}return a;}
 private static int absLeft(View v,View top){int x=0;for(View c=v;c!=top&&c!=null;){x+=c.getLeft();c=c.getParent() instanceof View?(View)c.getParent():null;}return x;}
 @Test public void numpadDropsFunctionAndModifierKeysAndPutsArrowsBesideIt(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,false);
   described(p,"Number pad").performClick();Thor019Test.layout(p,640,480);
   assertNull(key(p,"Ctrl"));assertNull(key(p,"Alt"));assertNull(key(p,"Esc"));assertNull(key(p,"Tab"));
   key(p,"↑").performClick();assertArrayEquals(new int[]{KeyEvent.KEYCODE_DPAD_UP},sink.keys.get(sink.keys.size()-1));
   key(p,"←").performClick();assertArrayEquals(new int[]{KeyEvent.KEYCODE_DPAD_LEFT},sink.keys.get(sink.keys.size()-1));
   assertNotNull(key(p,"↓"));assertNotNull(key(p,"→"));
   assertTrue("arrows sit left of the pad",absLeft(key(p,"←"),p)<absLeft(key(p,"7"),p));
  }
 }
 @Test public void holdingTheKeyboardButtonLocksEverythingElseAndTapUnlocks(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=panel(c.get(),sink,false);
   View kb=described(p,c.get().getString(com.limelight.R.string.thor_toggle_keyboard)),fn=described(p,"Number pad");
   assertEquals(1f,seen(fn),0f);
   kb.performLongClick();
   assertEquals("other buttons are dimmed",.35f,seen(fn),.01f);assertEquals("the keyboard button stays bright",1f,seen(kb),0f);
   kb.performClick();assertEquals("a tap unlocks",1f,seen(fn),0f);
  }
 }
}
