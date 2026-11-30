package com.limelight.ui;

import android.app.Application;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import com.limelight.R;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.limelight.ui.ThorControlsPanelTest.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor044Test {
 @Test public void keyboardTemporarilyHidesHotkeysAcrossEveryThemeAndReleasesHeldInput()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  for(int mode=0;mode<=ThorTheme.STUDIO_GLASS;mode++){
   if(mode==ThorTheme.RETIRED_AION)continue;
   ThorTheme.saveMode(c.get(),mode);ThorBindings b=new ThorBindings();b.visible=true;b.hotkeys[0]=ThorInputAction.key("Walk",KeyEvent.KEYCODE_W);b.save(c.get());String action=b.hotkeys[0].toJson().toString();Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=Thor019Test.panel(c.get(),sink);
   assertNull(described(p,"Hotkey bar"));assertTrue(ThorBindings.load(c.get()).visible);
   described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();Thor019Test.layout(p,640,480);assertNotNull(described(p,"Hotkey bar"));
   View walk=described(p,"Hotkey 1: Walk · "+b.hotkeys[0].description());touch(walk,0,MotionEvent.ACTION_DOWN,10,10);
   described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();Thor019Test.layout(p,640,480);assertNull(described(p,"Hotkey bar"));assertTrue(ThorBindings.load(c.get()).visible);assertEquals(action,ThorBindings.load(c.get()).hotkeys[0].toJson().toString());assertNotNull(described(p,"Win"));assertEquals(Arrays.asList(KeyEvent.KEYCODE_W+":true",KeyEvent.KEYCODE_W+":false"),sink.held);
   described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();assertNotNull(described(p,"Hotkey bar"));labeled(p,"Fn").performClick();assertNull(described(p,"Hotkey bar"));assertTrue(ThorBindings.load(c.get()).visible);
   described(p,"Show or hide hotkeys").performClick();assertFalse(ThorBindings.load(c.get()).visible);described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();assertNull(described(p,"Hotkey bar"));
  }
 }}
 @Test public void studioGlassChangesPaletteWithoutChangingControlsOrTheirPositions()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorBindings b=new ThorBindings();b.visible=true;b.performance=true;b.extraAtTop=true;b.extraBottomButtons.add(ThorInputAction.key("Target",KeyEvent.KEYCODE_T));b.save(c.get());
  Map<String,Rect> original=new HashMap<>();
  for(int mode:new int[]{0,ThorTheme.STUDIO_GLASS}){
   ThorTheme.saveMode(c.get(),mode);DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor019Test.Inputs());
   for(boolean keyboard:new boolean[]{true,false}){
    p.setMode(keyboard?DesktopControlsPanel.Mode.COMBINED:DesktopControlsPanel.Mode.TRACKPAD);
    for(int[] size:new int[][]{{640,480},{960,540},{540,620}}){Thor019Test.layout(p,size[0],size[1]);
     for(String description:new String[]{"Bottom toolbar","Extra bottom buttons","Bottom left button: Left click","Bottom right button: Right click",c.get().getString(R.string.thor_toggle_keyboard),keyboard?"PC keyboard":"Hotkey bar"}){
      View v=described(p,description);assertNotNull(description,v);int[] pos=new int[2];v.getLocationOnScreen(pos);Rect rect=new Rect(pos[0],pos[1],pos[0]+v.getWidth(),pos[1]+v.getHeight());String id=description+keyboard+Arrays.toString(size);if(mode==0)original.put(id,rect);else assertEquals(id,original.get(id),rect);
     }
     assertNull(labeled(p,"Task View"));assertNull(labeled(p,"Desktop"));
     assertEquals(Button.class,labeled(p,"Left click").getClass());
     if(!keyboard){ViewGroup grid=(ViewGroup)described(p,"Hotkey bar");assertEquals(6,grid.getChildCount());for(int y=1;y<6;y++)for(int x=0;x<3;x++){View key=((ViewGroup)grid.getChildAt(y)).getChildAt(x);assertEquals(key.getWidth(),key.getHeight());}}
    }
    if(mode==ThorTheme.STUDIO_GLASS){assertEquals(ThorTheme.text(c.get()),((TextView)labeled(p,"Left click")).getCurrentTextColor());if(keyboard)assertEquals(ThorTheme.text(c.get()),((TextView)labeled(p,"w")).getCurrentTextColor());render(p,keyboard?"139-studio-glass-keyboard.png":"139-studio-glass-trackpad.png");}
   }
   if(mode==ThorTheme.STUDIO_GLASS){p.showCustomization();render(p,"139-studio-glass-settings.png");}
  }
 }}
 @Test public void retiredAionFallsBackAndStudioGlassSavesOnApply() throws Exception {
  try (var controller = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
   var context = controller.get();
   android.preference.PreferenceManager.getDefaultSharedPreferences(context).edit()
           .putInt(ThorTheme.MODE_PREF, ThorTheme.RETIRED_AION).apply();
   assertEquals(0, ThorTheme.mode(context));

   ThorBindings bindings = new ThorBindings();
   bindings.visible = true;
   bindings.hotkeys[0] = ThorInputAction.key("Custom", KeyEvent.KEYCODE_F5);
   bindings.save(context);
   String action = bindings.hotkeys[0].toJson().toString();

   DesktopControlsPanel panel = Thor019Test.panel(context, new Thor019Test.Inputs());
   panel.showCustomization();
   assertNull(described(panel, "Theme: AION 2 OLED"));
   assertNotNull(described(panel, "Theme: Nightsky Glass"));
   described(panel, "Theme: Studio Glass").performClick();
   assertNotNull(labeled(panel, "Selected theme: Studio Glass"));
   labeled(panel, "Cancel").performClick();
   assertEquals(0, ThorTheme.mode(context));

   panel.showCustomization();
   described(panel, "Theme: Studio Glass").performClick();
   labeled(panel, "Apply").performClick();
   assertEquals(ThorTheme.STUDIO_GLASS, ThorTheme.mode(context));
   assertEquals(action, ThorBindings.load(context).hotkeys[0].toJson().toString());
   assertTrue(ThorBindings.load(context).visible);
  }
 }
 @Test public void studioGlassDrawsFlatFillAndStraightHighlights() {
  var context = RuntimeEnvironment.getApplication();
  ThorTheme.saveMode(context, ThorTheme.STUDIO_GLASS);
  var drawable = ThorButtonShape.drawable(context, ThorTheme.surface(context), ThorTheme.line(context));
  drawable.setBounds(0, 0, 140, 44);
  Bitmap pixels = Bitmap.createBitmap(140, 44, Bitmap.Config.ARGB_8888);
  drawable.draw(new Canvas(pixels));
  assertEquals(0xff151515, pixels.getPixel(70, 22));
  assertEquals(0xff747474, pixels.getPixel(70, 0));
  assertEquals(0xff595959, pixels.getPixel(70, 43));

  var pad = ThorButtonShape.glassTrackpad(context);
  pad.setBounds(0, 0, 140, 44);
  pad.draw(new Canvas(pixels));
  assertEquals(0xff0e0e0e, pixels.getPixel(70, 22));
  assertEquals(0xff696969, pixels.getPixel(70, 0));
  pixels.recycle();
 }
 private void render(View view,String name)throws Exception{String folder=System.getenv("NIGHTJAR_THOR_PREVIEW");if(folder==null)return;Thor019Test.layout(view,640,480);Bitmap image=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);view.draw(new Canvas(image));try(FileOutputStream f=new FileOutputStream(new File(folder,name))){image.compress(Bitmap.CompressFormat.PNG,100,f);}image.recycle();}
}
