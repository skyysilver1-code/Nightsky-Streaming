package com.limelight.ui;
import android.app.Application;
import android.content.Context;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.time.Duration;
import static org.junit.Assert.*;
import static com.limelight.ui.ThorControlsPanelTest.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi",shadows={ThorHapticsTest.Recorder.class,ThorSoundsTest.Recorder.class})
public class Thor033Test {
 void idle(long n){org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(n));}
 @Test public void singleShiftTapDisablesCapsInBothModes(){for(boolean hold:new boolean[]{false,true})try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorBindings b=ThorBindings.load(c.get());b.holdModifiers=hold;b.save(c.get());Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=Thor019Test.panel(c.get(),sink);Thor019Test.layout(p,640,480);View shift=described(described(p,"PC keyboard"),"⇧");
  for(int i=0;i<2;i++){if(hold){touch(shift,100*i,MotionEvent.ACTION_DOWN,10,10);touch(shift,100*i+40,MotionEvent.ACTION_UP,10,10);}else shift.performClick();idle(60);}
  assertEquals("⇪",((TextView)shift).getText().toString());assertEquals(1,sink.keys.size());
  if(hold){touch(shift,300,MotionEvent.ACTION_DOWN,10,10);touch(shift,340,MotionEvent.ACTION_UP,10,10);}else shift.performClick();
  assertEquals(2,sink.keys.size());assertArrayEquals(new int[]{KeyEvent.KEYCODE_CAPS_LOCK},sink.keys.get(1));assertEquals("⇧",((TextView)shift).getText().toString());assertEquals("a",((TextView)described(described(p,"PC keyboard"),"a")).getText().toString());
 }}
 @Test public void filterSlidersFollowCasAndMoveArrowsShareBindingRow(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  Thor019Test.Inputs sink=new Thor019Test.Inputs(){@Override public boolean casAvailable(){return true;}@Override public boolean pictureFiltersAvailable(){return true;}};DesktopControlsPanel p=Thor019Test.panel(c.get(),sink);p.showCustomization();View cas=described(p,"Sharpening strength"),noise=described(p,"Noise reduction");ViewGroup strength=(ViewGroup)cas.getParent();ViewGroup picture=(ViewGroup)strength.getParent();assertSame(picture,noise.getParent());assertTrue(picture.indexOfChild(strength)<picture.indexOfChild(noise));
  labeled(p,"Bottom-row button bindings").performClick();View edit=described(p,"Edit bottom left button"),left=described(p,"Move standard button 1 left"),right=described(p,"Move standard button 1 right");assertSame(edit.getParent(),left.getParent());assertSame(edit.getParent(),right.getParent());assertEquals(3,((ViewGroup)edit.getParent()).getChildCount());assertFalse(left.isEnabled());right.performClick();assertEquals("Left click",ThorBindings.load(c.get()).bottomButtons[1].label);
 }}
}
