package com.limelight.ui;
import android.app.Application;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.lang.reflect.Field;
import static org.junit.Assert.*;
import static com.limelight.ui.ThorControlsPanelTest.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor037Test {
 void labels(View v){if(v instanceof Button)assertEquals(((Button)v).getText().toString(),ThorTheme.CLOCK_COLOR,((Button)v).getCurrentTextColor());if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)labels(((ViewGroup)v).getChildAt(i));}
 @Test public void labelsMatchClockInAllThemesAndNavyToolbarIsBlack(){for(int mode=0;mode<3;mode++)try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorTheme.saveMode(c.get(),mode);DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor034Test.Inputs());Thor019Test.layout(p,640,480);labels(p);described(p,"Show or hide hotkeys").performClick();labels(p);if(mode==1)assertEquals(Color.BLACK,((ColorDrawable)described(p,"Bottom toolbar").getBackground()).getColor());p.showCustomization();assertNotNull(labeled(p,"Settings"));if(mode==1)assertEquals(Color.BLACK,((ColorDrawable)described(p,"Settings toolbar").getBackground()).getColor());assertNull(labeled(p,"Bottom-screen settings"));labels(p);labeled(p,"Hotkey profiles & buttons").performClick();labels(p);labeled(p,"Edit 15 hotkeys").performClick();described(p,"Edit hotkey 1").performClick();labels(p);
 }}
 @Test public void batteryPercentageUsesClockGrayEvenWhileChargingOrLow()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  for(int mode=0;mode<3;mode++){ThorTheme.saveMode(c.get(),mode);ThorStatusView status=new ThorStatusView(c.get(),false,true);View battery=status.getChildAt(0);Field pct=battery.getClass().getDeclaredField("pct"),charging=battery.getClass().getDeclaredField("charging"),paint=battery.getClass().getDeclaredField("paint");pct.setAccessible(true);charging.setAccessible(true);paint.setAccessible(true);Thor019Test.layout(battery,24,12);for(int level:new int[]{10,83})for(boolean charge:new boolean[]{false,true}){pct.setInt(battery,level);charging.setBoolean(battery,charge);Bitmap image=Bitmap.createBitmap(24,12,Bitmap.Config.ARGB_8888);battery.draw(new Canvas(image));assertEquals(ThorTheme.CLOCK_COLOR,((Paint)paint.get(battery)).getColor());image.recycle();}}
 }}
 @Test public void glassAppliesThroughAppearanceAndUsesTheSameHeaderInHotkeySettings()throws Exception{
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   DesktopControlsPanel panel=Thor019Test.panel(c.get(),new Thor034Test.Inputs());
   panel.setMode(DesktopControlsPanel.Mode.TRACKPAD);
   panel.showCustomization();
   assertNotNull(labeled(panel,"Selected theme: Black OLED"));
   labeled(panel,"Deep Navy").performClick();
   assertNotNull(labeled(panel,"Selected theme: Deep Navy"));
   assertEquals(0,ThorTheme.mode(c.get()));
   labeled(panel,"Nightsky Glass").performClick();
   assertNotNull(labeled(panel,"Selected theme: Nightsky Glass"));
   labeled(panel,"Apply").performClick();
   assertEquals(ThorTheme.GLASS,ThorTheme.mode(c.get()));
   assertEquals(Color.BLACK,((ColorDrawable)ThorTheme.backdrop(c.get())).getColor());
   var glass=ThorButtonShape.drawable(c.get(),ThorTheme.surface(c.get()),ThorTheme.line(c.get()));
   int[] tones=glass.getColors();
   for(int tone:tones){
    assertEquals(Color.red(tone),Color.green(tone));
    assertEquals(Color.red(tone),Color.blue(tone));
    assertTrue(Color.red(tone)<72);
   }
   assertTrue(Color.red(tones[0])>Color.red(tones[tones.length-1]));
   assertFalse(ThorTheme.raised(c.get()));
   assertEquals(3,ThorTexturedSurface.style(c.get()));
   assertTrue(described(panel,"Bottom toolbar").getBackground() instanceof android.graphics.drawable.GradientDrawable);
   renderGlass(panel,"077-glass-trackpad.png");
   panel.showCustomization();
   described(panel,"Settings category: Hotkeys").performClick();
   labeled(panel,"Hotkey profiles & buttons").performClick();
   View profileHeader=described(panel,"Settings toolbar");
   assertTrue(profileHeader.getParent() instanceof ThorEditorHeader);
   assertTrue(profileHeader.getBackground() instanceof android.graphics.drawable.GradientDrawable);
   renderGlass(panel,"077-glass-profiles.png");
   labeled(panel,"Edit 15 hotkeys").performClick();
   described(panel,"Edit hotkey 1").performClick();
   View editorHeader=described(panel,"Settings toolbar");
   assertTrue(editorHeader.getParent() instanceof ThorEditorHeader);
   assertTrue(editorHeader.getBackground() instanceof android.graphics.drawable.GradientDrawable);
   renderGlass(panel,"077-glass-binding.png");
   described(panel,"Close settings").performClick();
   assertNotNull(described(panel,"Bottom toolbar"));
  }
 }
 @Test public void glassApplyUsesTheRestingFinishWhileTheCurrentPageIsSelected() {
  try (var activity = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
   ThorTheme.saveMode(activity.get(), ThorTheme.GLASS);
   DesktopControlsPanel panel = Thor019Test.panel(activity.get(), new Thor019Test.Inputs());
   panel.showCustomization();
   Thor019Test.layout(panel, 640, 480);
   View apply = labeled(panel, "Apply");
   View cancel = labeled(panel, "Cancel");
   View page = described(panel, "Settings category: Appearance");
   assertFalse(apply.isSelected());
   assertTrue(page.isSelected());
   Bitmap rest = Bitmap.createBitmap(120, 44, Bitmap.Config.ARGB_8888);
   Bitmap action = Bitmap.createBitmap(120, 44, Bitmap.Config.ARGB_8888);
   Bitmap selected = Bitmap.createBitmap(120, 44, Bitmap.Config.ARGB_8888);
   try {
    drawButtonBackground(cancel, rest);
    drawButtonBackground(apply, action);
    drawButtonBackground(page, selected);
    assertTrue(rest.sameAs(action));
    assertFalse(rest.sameAs(selected));
   } finally {
    rest.recycle();
    action.recycle();
    selected.recycle();
   }
  }
 }

 private static void drawButtonBackground(View view, Bitmap target) {
  android.graphics.drawable.Drawable background = view.getBackground();
  android.graphics.Rect bounds = new android.graphics.Rect(background.getBounds());
  background.setBounds(0, 0, target.getWidth(), target.getHeight());
  background.draw(new Canvas(target));
  background.setBounds(bounds);
 }

 @Test public void glassRimLightsBothEdgesAndKeyboardKeepsTightVisualSpacing() {
  try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
   ThorTheme.saveMode(c.get(), ThorTheme.GLASS);
   var button = ThorButtonShape.drawable(c.get(), ThorTheme.surface(c.get()), ThorTheme.line(c.get()));
   var pad = ThorButtonShape.glassTrackpad(c.get());
   Bitmap art = Bitmap.createBitmap(180, 100, Bitmap.Config.ARGB_8888);
   Canvas canvas = new Canvas(art);
   button.setBounds(0, 0, 64, 48);
   pad.setBounds(80, 0, 180, 100);
   button.draw(canvas);
   pad.draw(canvas);
   int top = Color.red(art.getPixel(32, 0));
   int bottom = Color.red(art.getPixel(32, 47));
   int side = Color.red(art.getPixel(0, 24));
   assertEquals(192, top);
   assertTrue(bottom > side && bottom <= 100);
   assertEquals(0xff131313, art.getPixel(32, 24));
   int flatFill = art.getPixel(130, 50);
   assertEquals(0xff0e0e0e, flatFill);
   assertEquals(flatFill, art.getPixel(130, 3));
   assertEquals(flatFill, art.getPixel(130, 96));
   assertEquals(top, Color.red(art.getPixel(130, 0)));
   int padBottom = Color.red(art.getPixel(130, 99));
   assertTrue(padBottom > Color.red(art.getPixel(80, 50)) && padBottom <= 100);
   art.recycle();

   DesktopControlsPanel panel = Thor019Test.panel(c.get(), new Thor019Test.Inputs());
   Thor019Test.layout(panel, 640, 480);
   View scroll = described(panel, "Vertical scroll strip");
   Bitmap scrollFace = Bitmap.createBitmap(44, 100, Bitmap.Config.ARGB_8888);
   try {
    drawButtonBackground(scroll, scrollFace);
    assertEquals(flatFill, scrollFace.getPixel(22, 50));
    assertEquals(flatFill, scrollFace.getPixel(22, 3));
    assertEquals(top, Color.red(scrollFace.getPixel(22, 0)));
   } finally {
    scrollFace.recycle();
   }
   View t = labeled(panel, "t");
   View y = labeled(panel, "y");
   View left = labeled(panel, "Left click");
   View right = labeled(panel, "Right click");
   assertNotNull(t);
   assertNotNull(y);
   assertNotNull(left);
   assertNotNull(right);
   assertEquals(0, y.getLeft() - t.getRight());
   t.getBackground().setBounds(0, 0, t.getWidth(), t.getHeight());
   y.getBackground().setBounds(0, 0, y.getWidth(), y.getHeight());
   var tFace = ((android.graphics.drawable.InsetDrawable) t.getBackground()).getDrawable();
   var yFace = ((android.graphics.drawable.InsetDrawable) y.getBackground()).getDrawable();
   assertEquals(2, t.getWidth() - tFace.getBounds().right + yFace.getBounds().left);
   assertEquals(2, right.getLeft() - left.getRight());
  }
 }
 @Test public void selectedGlassModifierReflectsAtThreeEdges() {
  try (var activity = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
   ThorTheme.saveMode(activity.get(), ThorTheme.GLASS);
   ThorBindings bindings = new ThorBindings();
   bindings.holdModifiers = false;
   bindings.save(activity.get());
   DesktopControlsPanel panel = Thor019Test.panel(activity.get(), new Thor019Test.Inputs());
   panel.setMode(DesktopControlsPanel.Mode.COMBINED);
   Thor019Test.layout(panel, 640, 480);
   View ctrl = labeled(panel, "Ctrl");
   assertNotNull(ctrl);
   assertFalse(ctrl.isSelected());
   int width = ctrl.getWidth(), height = ctrl.getHeight();
   int[] panelLocation = new int[2], keyLocation = new int[2];
   panel.getLocationOnScreen(panelLocation);
   ctrl.getLocationOnScreen(keyLocation);
   int keyX = keyLocation[0] - panelLocation[0], keyY = keyLocation[1] - panelLocation[1];
   Bitmap unselected = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888);
   Bitmap selected = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888);
   try {
    panel.draw(new Canvas(unselected));
    assertTrue(ctrl.performClick());
    assertTrue(ctrl.isSelected());
    panel.draw(new Canvas(selected));
    for (int[] point : new int[][]{{7, 1}, {width - 2, height / 2}, {width / 2, height - 2}}) {
     int x = keyX + point[0], y = keyY + point[1];
     assertTrue(Color.red(selected.getPixel(x, y)) > Color.red(unselected.getPixel(x, y)) + 45);
    }
   } finally {
    unselected.recycle();
    selected.recycle();
   }
  }
 }
 @Test public void pressingARegularGlassKeyShowsTheReflectionUntilRelease() {
  try (var activity = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
   ThorTheme.saveMode(activity.get(), ThorTheme.GLASS);
   DesktopControlsPanel panel = Thor019Test.panel(activity.get(), new Thor019Test.Inputs());
   panel.setMode(DesktopControlsPanel.Mode.COMBINED);
   Thor019Test.layout(panel, 640, 480);
   View key = labeled(panel, "w");
   assertNotNull(key);
   int[] panelLocation = new int[2], keyLocation = new int[2];
   panel.getLocationOnScreen(panelLocation);
   key.getLocationOnScreen(keyLocation);
   int x = keyLocation[0] - panelLocation[0] + key.getWidth() / 2;
   int y = keyLocation[1] - panelLocation[1] + key.getHeight() - 2;
   Bitmap image = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888);
   try {
    Canvas canvas = new Canvas(image);
    panel.draw(canvas);
    int resting = image.getPixel(x, y);
    touch(key, 0, MotionEvent.ACTION_DOWN, 10, 10);
    assertTrue(key.isPressed());
    panel.draw(canvas);
    assertTrue(Color.red(image.getPixel(x, y)) > Color.red(resting) + 45);
    touch(key, 30, MotionEvent.ACTION_UP, 10, 10);
    assertFalse(key.isPressed());
    panel.draw(canvas);
    assertEquals(resting, image.getPixel(x, y));
   } finally {
    image.recycle();
   }
  }
 }
 private static void renderGlass(View panel,String name)throws Exception{
  String output=System.getenv("NIGHTJAR_THOR_PREVIEW");
  if(output==null)return;
  Thor019Test.layout(panel,640,480);
  Bitmap bitmap=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);
  panel.draw(new Canvas(bitmap));
  try(var stream=new java.io.FileOutputStream(new java.io.File(output,name))){
   assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,stream));
  }finally{bitmap.recycle();}
 }

}
