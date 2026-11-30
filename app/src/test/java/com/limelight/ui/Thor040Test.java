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
public class Thor040Test {
 static class Inputs extends Thor034Test.Inputs {int events;@Override public void key(int k,boolean d){events++;}@Override public void sendKeys(int[] k){events++;}@Override public void mouseButton(int b,boolean d){events++;}@Override public void gamepad(int b,boolean d){events++;}@Override public void tapScreen(ThorScreenPoint p){events++;}}
 @Test public void clearIsConfirmedProfileLocalBlankAndReusableWithoutScrollReset()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  Bitmap source=Bitmap.createBitmap(8,8,Bitmap.Config.ARGB_8888);String image=ThorImageStore.saveCrop(c.get(),source,new RectF(0,0,1,1));source.recycle();ThorBindings b=new ThorBindings();b.visible=true;b.hotkeys[7]=new ThorInputAction(ThorInputAction.Kind.SCREEN_TAP,"Heal",null,0,false,new ThorHotkeyVisual(ThorHotkeyVisual.Mode.LIVE,image,new RectF(.2f,.3f,.4f,.6f),16f/9,true,ThorHotkeyVisual.Fit.FILL),new ThorScreenPoint(.3f,.45f,16f/9));String original=b.hotkeys[7].toJson().toString();b.create("Other",true);b.select("Default");b.save(c.get());Inputs sink=new Inputs();DesktopControlsPanel p=Thor019Test.panel(c.get(),sink);p.showCustomization();labeled(p,"Hotkey profiles & buttons").performClick();labeled(p,"Edit 15 hotkeys").performClick();Thor019Test.layout(p,640,480);View edit=described(p,"Edit hotkey 8");ViewGroup fields=(ViewGroup)edit.getParent().getParent();ScrollView scroll=(ScrollView)fields.getParent();scroll.scrollTo(0,300);int offset=scroll.getScrollY();
  described(p,"Clear hotkey 8").performClick();Thor019Test.layout(p,640,480);assertEquals(original,ThorBindings.load(c.get()).hotkeys[7].toJson().toString());described(p,"Cancel clearing hotkey 8").performClick();Thor019Test.layout(p,640,480);assertEquals(offset,scroll.getScrollY());assertEquals(original,ThorBindings.load(c.get()).hotkeys[7].toJson().toString());
  described(p,"Clear hotkey 8").performClick();described(p,"Confirm clear hotkey 8").performClick();Thor019Test.layout(p,640,480);assertSame(scroll,fields.getParent());assertEquals(offset,scroll.getScrollY());ThorBindings cleared=ThorBindings.load(c.get());assertEquals(ThorInputAction.Kind.NONE,cleared.hotkeys[7].kind);assertEquals("",cleared.hotkeys[7].label);assertEquals(0,cleared.hotkeys[7].keys.length);assertNull(cleared.hotkeys[7].point);assertEquals(ThorHotkeyVisual.Mode.NONE,cleared.hotkeys[7].visual.mode);assertEquals(original,cleared.profiles.get("Other")[7].toJson().toString());assertNotNull(ThorImageStore.load(c.get(),image));assertEquals("Left click",cleared.bottomButtons[0].label);assertEquals("8. Empty",((TextView)edit).getText().toString());
  String output=System.getenv("NIGHTJAR_THOR_PREVIEW");if(output!=null)render(p,output,"040-clear-hotkey-list.png");labeled(p,"Done").performClick();labeled(p,"Done").performClick();labeled(p,"Cancel").performClick();Thor019Test.layout(p,640,480);described(p,c.get().getString(com.limelight.R.string.thor_toggle_keyboard)).performClick();Thor019Test.layout(p,640,480);Button blank=(Button)described(p,"Hotkey 8: Empty");assertNotNull(blank);assertEquals("",blank.getText().toString());blank.performClick();assertEquals(0,sink.events);if(output!=null)render(p,output,"040-blank-hotkey.png");
  p.showCustomization();labeled(p,"Hotkey profiles & buttons").performClick();labeled(p,"Edit 15 hotkeys").performClick();described(p,"Edit hotkey 8").performClick();labeled(p,"Keyboard").performClick();labeled(p,"Save binding").performClick();assertEquals(ThorInputAction.Kind.KEY,ThorBindings.load(c.get()).hotkeys[7].kind);
 }}
 @Test public void editorBackReturnsToListAndCloseReturnsToControls(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   DesktopControlsPanel panel=Thor019Test.panel(c.get(),new Inputs());
   panel.showCustomization();
   labeled(panel,"Hotkey profiles & buttons").performClick();
   labeled(panel,"Edit 15 hotkeys").performClick();
   described(panel,"Edit hotkey 1").performClick();
   labeled(panel,"Image").performClick();
   assertNotNull(labeled(panel,"Snapshot"));
   described(panel,"Back").performClick();
   assertNotNull(described(panel,"Edit hotkey 1"));

   described(panel,"Edit hotkey 1").performClick();
   labeled(panel,"Label").performClick();
   labeled(panel,"Clear label").performClick();
   described(panel,"Close settings").performClick();
   assertNull(described(panel,"Close settings"));
   assertNotNull(described(panel,"Bottom toolbar"));
   assertNotEquals("",ThorBindings.load(c.get()).hotkeys[0].label);
  }
 }
 void render(View p,String folder,String name)throws Exception{Thor019Test.layout(p,640,480);Bitmap image=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);p.draw(new Canvas(image));try(FileOutputStream f=new FileOutputStream(new File(folder,name))){image.compress(Bitmap.CompressFormat.PNG,100,f);}image.recycle();}
}
