package com.limelight.ui;
import android.app.Application;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.*;
import static org.junit.Assert.*;
import static com.limelight.ui.ThorControlsPanelTest.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor039Test {
 @Test public void reorderingPersistsWholeActionsWithinProfileAndKeepsScroll()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorBindings b=new ThorBindings();String image="0".repeat(64)+".png";
  b.hotkeys[7]=new ThorInputAction(ThorInputAction.Kind.SCREEN_TAP,"Target",null,0,false,new ThorHotkeyVisual(ThorHotkeyVisual.Mode.SNAPSHOT,image,new RectF(.2f,.3f,.4f,.6f),16f/9,false,ThorHotkeyVisual.Fit.STRETCH),new ThorScreenPoint(.3f,.45f,16f/9));
  b.hotkeys[8]=new ThorInputAction(ThorInputAction.Kind.GAMEPAD,"Guard",null,3,true,new ThorHotkeyVisual(ThorHotkeyVisual.Mode.LIVE,image,new RectF(.1f,.2f,.5f,.6f),16f/9,true,ThorHotkeyVisual.Fit.FILL),null);
  String target=b.hotkeys[7].toJson().toString(),guard=b.hotkeys[8].toJson().toString(),third=b.hotkeys[2].toJson().toString(),fourth=b.hotkeys[3].toJson().toString();b.create("Other",true);b.select("Default");b.save(c.get());
  DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor034Test.Inputs());p.showCustomization();labeled(p,"Hotkey profiles & buttons").performClick();labeled(p,"Edit 15 hotkeys").performClick();Thor019Test.layout(p,640,480);
  assertFalse(described(p,"Move hotkey 1 left").isEnabled());assertFalse(described(p,"Move hotkey 15 right").isEnabled());
  View edit=described(p,"Edit hotkey 8");assertSame(edit.getParent(),described(p,"Move hotkey 8 right").getParent());ViewGroup fields=(ViewGroup)edit.getParent().getParent();ScrollView scroll=(ScrollView)fields.getParent();scroll.scrollTo(0,300);int offset=scroll.getScrollY();assertTrue(offset>0);
  described(p,"Move hotkey 8 right").performClick();Thor019Test.layout(p,640,480);assertSame(scroll,fields.getParent());assertEquals(offset,scroll.getScrollY());ThorBindings moved=ThorBindings.load(c.get());assertEquals(target,moved.hotkeys[8].toJson().toString());assertEquals(guard,moved.hotkeys[7].toJson().toString());assertEquals(target,moved.profiles.get("Other")[7].toJson().toString());assertEquals(guard,moved.profiles.get("Other")[8].toJson().toString());assertEquals("Left click",moved.bottomButtons[0].label);assertTrue(((TextView)edit).getText().toString().contains("Guard"));
  described(p,"Move hotkey 3 right").performClick();Thor019Test.layout(p,640,480);assertEquals(offset,scroll.getScrollY());moved=ThorBindings.load(c.get());assertEquals(third,moved.hotkeys[3].toJson().toString());assertEquals(fourth,moved.hotkeys[2].toJson().toString());
  String output=System.getenv("NIGHTJAR_THOR_PREVIEW");if(output!=null){Bitmap bitmap=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);p.draw(new Canvas(bitmap));try(FileOutputStream f=new FileOutputStream(new File(output,"039-hotkey-reorder.png"))){bitmap.compress(Bitmap.CompressFormat.PNG,100,f);}bitmap.recycle();}
  described(p,"Edit hotkey 9").performClick();assertEquals("Target",((TextView)described(p,"Current hotkey label")).getText().toString());
 }}
}
