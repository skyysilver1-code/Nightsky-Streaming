package com.limelight.ui;
import android.app.Application;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static com.limelight.ui.ThorControlsPanelTest.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
public class Thor030Test {
 @Test public void inwardSwipesWorkAcrossEntireEdgesIncludingKeyboardAndFooter(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   ThorBindings bindings=ThorBindings.load(c.get());bindings.left=new ThorInputAction(ThorInputAction.Kind.KEY,"",new int[]{android.view.KeyEvent.KEYCODE_K},0,false);bindings.right=bindings.left;bindings.save(c.get());
   Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=Thor019Test.panel(c.get(),sink);Thor019Test.layout(p,640,480);
   for(float y:new float[]{12,80,240,430,470})for(boolean right:new boolean[]{false,true}){
    int before=sink.held.size();float x=right?638:2,end=right?570:70;
    touch(p,0,MotionEvent.ACTION_DOWN,x,y);touch(p,30,MotionEvent.ACTION_MOVE,end,y);touch(p,60,MotionEvent.ACTION_UP,end,y);
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(80));
    assertEquals("one press/release at edge y="+y,before+2,sink.held.size());
   }
  }
 }
 @Test public void rowsFillKeyboardWithThorPadWeightsAndFooterStaysWhenExtrasHide(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   ThorBindings bindings=ThorBindings.load(c.get());for(int i=0;i<10;i++)bindings.extraBottomButtons.add(ThorInputAction.mouse("Extra "+i,1));bindings.save(c.get());
   DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor019Test.Inputs());
   for(boolean hotkeys:new boolean[]{false,true}){
    if(hotkeys)described(p,"Show or hide hotkeys").performClick();
    for(int fn=0;fn<2;fn++){
     if(fn==1)labeled(p,"Fn").performClick();
     for(int[] size:new int[][]{{640,480},{480,320},{960,540}}){
      Thor019Test.layout(p,size[0],size[1]);ScrollView viewport=(ScrollView)described(p,"PC keyboard");LinearLayout keys=(LinearLayout)viewport.getChildAt(0);int rowsHeight=0;
      for(int y=0;y<keys.getChildCount();y++){
       LinearLayout row=(LinearLayout)keys.getChildAt(y);rowsHeight+=row.getHeight();int occupied=0;
       for(int i=0;i<row.getChildCount();i++){View key=row.getChildAt(i);LinearLayout.LayoutParams s=(LinearLayout.LayoutParams)key.getLayoutParams();assertTrue(s.weight>0);assertTrue(key.getHeight()>0);occupied+=key.getWidth()+s.leftMargin+s.rightMargin;}
       assertEquals("each row fills horizontally",row.getWidth(),occupied);
      }
      assertEquals("no empty vertical keyboard band beyond the gutters",viewport.getHeight(),rowsHeight+keys.getPaddingTop()+keys.getPaddingBottom());
      assertTrue(labeled(viewport,"Space").getWidth()>labeled(viewport,"a").getWidth()*2);
     }
    }
    labeled(p,"Fn").performClick();
   }
   described(p,"Show or hide extra bottom buttons").performClick();Thor019Test.layout(p,640,480);assertNull(described(p,"Extra bottom buttons"));assertNotNull(labeled(p,"Left click"));assertNotNull(labeled(p,"Right click"));assertFalse(ThorBindings.load(c.get()).bottomVisible);
  }
 }
}
