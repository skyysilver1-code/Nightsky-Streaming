package com.limelight.ui;
import android.app.Application;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.preference.PreferenceManager;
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
public class Thor034Test {
 static class Inputs extends Thor019Test.Inputs {
  @Override public boolean casAvailable(){return true;}
  @Override public boolean pictureFiltersAvailable(){return true;}
 }
 void nav(View p,String name){described(p,"Settings category: "+name).performClick();Thor019Test.layout(p,640,480);}
 @Test public void draftSurvivesCategoriesAndEditorsCancelDoesNotSave(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  DesktopControlsPanel p=Thor019Test.panel(c.get(),new Inputs());p.showCustomization();described(p,"Theme: Deep Navy").performClick();nav(p,"Hotkeys");((CheckBox)labeled(p,"Show labels on image hotkeys")).setChecked(false);nav(p,"Buttons");((CheckBox)labeled(p,"Put extra buttons above the trackpad")).setChecked(true);labeled(p,"Bottom-row buttons").performClick();nav(p,"Hotkeys");assertFalse(((CheckBox)labeled(p,"Show labels on image hotkeys")).isChecked());labeled(p,"Cancel").performClick();assertFalse(ThorTheme.dark(c.get()));assertTrue(ThorBindings.load(c.get()).hotkeyLabels);assertFalse(ThorBindings.load(c.get()).extraAtTop);
  p.showCustomization();described(p,"Theme: Deep Navy").performClick();((CheckBox)labeled(p,"Show labels on image hotkeys")).setChecked(false);((CheckBox)labeled(p,"Put extra buttons above the trackpad")).setChecked(true);labeled(p,"Apply").performClick();assertTrue(ThorTheme.dark(c.get()));assertFalse(ThorBindings.load(c.get()).hotkeyLabels);assertTrue(ThorBindings.load(c.get()).extraAtTop);
 }}
 @Test public void addedRowsMoveAbovePadWithoutMovingMouseRowAndRemainHideable(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorBindings b=new ThorBindings();b.extraAtTop=true;for(int i=0;i<10;i++)b.extraBottomButtons.add(ThorInputAction.key("Extra "+i,KeyEvent.KEYCODE_A));b.save(c.get());DesktopControlsPanel p=Thor019Test.panel(c.get(),new Inputs());p.setMode(DesktopControlsPanel.Mode.TRACKPAD);Thor019Test.layout(p,640,480);
  View extra=described(p,"Extra bottom buttons"),pad=find(p,DesktopTrackpad.class),mouse=described(p,"Bottom left button: Left click");int[] e=new int[2],a=new int[2],m=new int[2];extra.getLocationOnScreen(e);pad.getLocationOnScreen(a);mouse.getLocationOnScreen(m);assertTrue(e[1]+extra.getHeight()<=a[1]);assertTrue(a[1]+pad.getHeight()<=m[1]);assertTrue(pad.getHeight()>100);
  described(p,"Show or hide extra bottom buttons").performClick();Thor019Test.layout(p,640,480);assertNull(described(p,"Extra bottom buttons"));assertTrue(described(p,"Bottom left button: Left click").isShown());
 }}
 @Test public void globalImageLabelChoiceLeavesPlainTextHotkeysReadable(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorBindings b=new ThorBindings();b.visible=true;b.hotkeyLabels=false;b.hotkeys[0]=b.hotkeys[0].withVisual(new ThorHotkeyVisual(ThorHotkeyVisual.Mode.LIVE,"0".repeat(64)+".png",new RectF(0,0,1,1),1,true,ThorHotkeyVisual.Fit.FILL));b.save(c.get());DesktopControlsPanel p=Thor019Test.panel(c.get(),new Inputs());p.setMode(DesktopControlsPanel.Mode.TRACKPAD);Thor019Test.layout(p,640,480);ThorIconButton icon=(ThorIconButton)described(p,"Hotkey 1: Esc · Esc");assertNotNull(icon);assertFalse(icon.labelsVisible);ViewGroup row=(ViewGroup)icon.getParent();assertTrue(((ThorIconButton)row.getChildAt(1)).labelsVisible);assertTrue(icon.getContentDescription().toString().contains("Esc"));
 }}
 @Test public void migrationRetainsOldThemeAndDefaults(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  PreferenceManager.getDefaultSharedPreferences(c.get()).edit().putBoolean(ThorTheme.PREF,true).putString(ThorBindings.PREF,"{\"bottomVisible\":false}").apply();ThorBindings b=ThorBindings.load(c.get());assertFalse(b.extraAtTop);assertTrue(b.hotkeyLabels);assertFalse(b.bottomVisible);assertEquals(0xff02050b,ThorTheme.background(c.get()));assertEquals(0xff0b1422,ThorTheme.surface(c.get()));
 }}
 @Test public void renderBothThemesAndEveryCategory() throws Exception {
  String output=System.getenv("NIGHTJAR_THOR_PREVIEW");Assume.assumeTrue(output!=null);new File(output).mkdirs();
  for(boolean navy:new boolean[]{false,true})try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   PreferenceManager.getDefaultSharedPreferences(c.get()).edit().putBoolean(ThorTheme.PREF,navy).apply();ThorBindings b=new ThorBindings();b.extraBottomButtons.add(ThorInputAction.key("Inventory",KeyEvent.KEYCODE_I));b.extraAtTop=true;b.save(c.get());DesktopControlsPanel p=Thor019Test.panel(c.get(),new Inputs());String prefix=navy?"navy-":"black-";render(p,output,prefix+"keyboard");p.setMode(DesktopControlsPanel.Mode.TRACKPAD);render(p,output,prefix+"trackpad");p.showCustomization();
   for(String category:new String[]{"Appearance","Keyboard","Trackpad","Hotkeys","Buttons","Feedback"}){nav(p,category);assertTrue(described(p,category+" settings").isShown());render(p,output,prefix+category);}
   nav(p,"Hotkeys");labeled(p,"Hotkey profiles").performClick();render(p,output,prefix+"profiles");labeled(p,"Edit 15 hotkeys").performClick();described(p,"Edit hotkey 1").performClick();render(p,output,prefix+"binding");labeled(p,"Cancel").performClick();labeled(p,"Done").performClick();labeled(p,"Done").performClick();nav(p,"Buttons");labeled(p,"Bottom-row buttons").performClick();render(p,output,prefix+"button-bindings");
  }
 }
 void render(View p,String folder,String name)throws Exception {Thor019Test.layout(p,640,480);Bitmap b=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);p.draw(new Canvas(b));try(FileOutputStream f=new FileOutputStream(new File(folder,"034-"+name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,f);}b.recycle();}
}
