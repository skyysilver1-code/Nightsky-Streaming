package com.limelight.ui;

import android.app.Application;
import android.content.*;
import android.graphics.*;
import android.preference.PreferenceManager;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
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
public class Thor050Test {
 @Test public void texturesHaveDistinctPatternsAndSettingsApplyCancelKeepsBindings()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorTheme.saveMode(c.get(),4);assertEquals(0,ThorTexturedSurface.style(c.get()));ThorBindings b=new ThorBindings();b.hotkeys[0]=ThorInputAction.key("Heal",KeyEvent.KEYCODE_F1);b.save(c.get());String action=b.hotkeys[0].toJson().toString();DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor019Test.Inputs());Set<Integer> signatures=new HashSet<>();
  for(int style=0;style<4;style++){p.showCustomization();described(p,"Settings category: Trackpad").performClick();described(p,"Texture: "+ThorTexturedSurface.NAMES[style]).performClick();assertTrue(described(p,"Texture: "+ThorTexturedSurface.NAMES[style]).isSelected());int old=ThorTexturedSurface.style(c.get());labeled(p,"Cancel").performClick();assertEquals(old,ThorTexturedSurface.style(c.get()));p.showCustomization();described(p,"Settings category: Trackpad").performClick();described(p,"Texture: "+ThorTexturedSurface.NAMES[style]).performClick();labeled(p,"Apply").performClick();assertEquals(style,ThorTexturedSurface.style(c.get()));assertEquals(action,ThorBindings.load(c.get()).hotkeys[0].toJson().toString());p.setMode(DesktopControlsPanel.Mode.TRACKPAD);Thor019Test.layout(p,640,480);assertTrue(described(p,"Vertical scroll strip").getBackground() instanceof ThorTexturedSurface);Bitmap image=picture(find(p,DesktopTrackpad.class));int signature=1;Set<Integer> colors=new HashSet<>();for(int y=30;y<62;y++)for(int x=30;x<62;x++){int color=image.getPixel(x,y);colors.add(color);signature=31*signature+color;}if(style==3)assertEquals(1,colors.size());else assertTrue(colors.size()>2);signatures.add(signature);image.recycle();render(p,"050-texture-"+style+".png");}
  assertEquals(4,signatures.size());
 }}
 @Test public void flatThemeDefaultsStayFlatAndNewThemeDefaultsToWovenUntilUserChooses(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  assertEquals(3,ThorTexturedSurface.style(c.get()));assertFalse(ThorTexturedSurface.enabled(c.get()));DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor019Test.Inputs());p.showCustomization();described(p,"Theme: Stealth Black").performClick();labeled(p,"Apply").performClick();assertEquals(0,ThorTexturedSurface.style(c.get()));assertFalse(PreferenceManager.getDefaultSharedPreferences(c.get()).contains(ThorTexturedSurface.PREF));p.showCustomization();described(p,"Settings category: Trackpad").performClick();described(p,"Texture: Brushed").performClick();described(p,"Settings category: Appearance").performClick();described(p,"Theme: Black OLED").performClick();labeled(p,"Apply").performClick();assertEquals(2,ThorTexturedSurface.style(c.get()));assertTrue(ThorTexturedSurface.enabled(c.get()));
 }}
 @Test public void shiftAndReturnIconsRemainCrispAccessibleAndKeepInputSemantics()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorTheme.saveMode(c.get(),5);Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=Thor019Test.panel(c.get(),sink);Thor019Test.layout(p,640,480);View keyboard=described(p,"PC keyboard");Button shift=(Button)described(keyboard,"⇧"),enter=(Button)described(keyboard,"↵");assertTrue(shift instanceof ThorKeyboardIconButton);assertTrue(enter instanceof ThorKeyboardIconButton);AccessibilityNodeInfo info=shift.createAccessibilityNodeInfo();assertEquals("Shift",info.getContentDescription());info=enter.createAccessibilityNodeInfo();assertEquals("Return",info.getContentDescription());enter.performClick();assertArrayEquals(new int[]{KeyEvent.KEYCODE_ENTER},sink.keys.get(0));shift.performClick();shift.performClick();assertEquals("⇪",shift.getText().toString());info=shift.createAccessibilityNodeInfo();assertEquals("Caps Lock on",info.getStateDescription());assertArrayEquals(new int[]{KeyEvent.KEYCODE_CAPS_LOCK},sink.keys.get(1));Bitmap normal=picture(shift);assertTrue(countInk(normal,shift.getCurrentTextColor())>10);normal.recycle();shift.performClick();assertEquals("⇧",shift.getText().toString());render(p,"050-retro-keyboard.png");
 }}
 @Test public void pressedKeysVisuallyTravelWithoutMovingHitAreasAndReleaseOnCancel()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  for(int mode:new int[]{0,4,5}){ThorTheme.saveMode(c.get(),mode);Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=Thor019Test.panel(c.get(),sink);Thor019Test.layout(p,640,480);View w=labeled(p,"w");assertTrue(w instanceof ThorKeyButton);int[] location=new int[2];w.getLocationOnScreen(location);Bitmap rest=picture(w);float y=inkY(rest,((TextView)w).getCurrentTextColor());touch(w,0,MotionEvent.ACTION_DOWN,10,10);assertTrue(w.isPressed());Bitmap down=picture(w);assertFalse(rest.sameAs(down));assertEquals(y+1,inkY(down,((TextView)w).getCurrentTextColor()),.15f);int[] held=new int[2];w.getLocationOnScreen(held);assertArrayEquals(location,held);assertEquals(0,w.getTranslationY(),0);assertEquals(Collections.singletonList(KeyEvent.KEYCODE_W+":true"),sink.held);if(mode==4)render(p,"050-stealth-key-down.png");touch(w,20,MotionEvent.ACTION_CANCEL,10,10);assertFalse(w.isPressed());assertEquals(Arrays.asList(KeyEvent.KEYCODE_W+":true",KeyEvent.KEYCODE_W+":false"),sink.held);Bitmap up=picture(w);assertTrue(rest.sameAs(up));rest.recycle();down.recycle();up.recycle();if(mode==4)render(p,"050-stealth-keyboard.png");}
 }}
 private int countInk(Bitmap b,int color){int count=0;for(int y=3;y<b.getHeight()-3;y++)for(int x=3;x<b.getWidth()-3;x++)if(b.getPixel(x,y)==color)count++;return count;}
 private float inkY(Bitmap b,int color){int count=0;float sum=0;for(int y=3;y<b.getHeight()-3;y++)for(int x=3;x<b.getWidth()-3;x++)if(b.getPixel(x,y)==color){count++;sum+=y;}assertTrue(count>0);return sum/count;}
 private Bitmap picture(View view){Bitmap b=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(b);canvas.translate(-view.getScrollX(),-view.getScrollY());view.draw(canvas);return b;}
 private void render(View view,String name)throws Exception{String dir=System.getenv("NIGHTJAR_THOR_PREVIEW");if(dir==null)return;Thor019Test.layout(view,640,480);Thor019Test.layout(view,640,480);Bitmap b=picture(view);try(FileOutputStream f=new FileOutputStream(new File(dir,name))){b.compress(Bitmap.CompressFormat.PNG,100,f);}b.recycle();}
}
