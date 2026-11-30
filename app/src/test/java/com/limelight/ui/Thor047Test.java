package com.limelight.ui;

import android.app.Application;
import android.graphics.*;
import android.graphics.drawable.StateListDrawable;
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
public class Thor047Test {
 @Test public void newThemesApplyAndCancelWithoutChangingPreferencesOrInputs()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorBindings b=new ThorBindings();b.visible=true;b.hotkeys[0]=ThorInputAction.key("Heal",KeyEvent.KEYCODE_F1);b.save(c.get());String before=b.hotkeys[0].toJson().toString();
  for(String label:new String[]{"Stealth Black","Retro Ceramic","Stealth Black Darker"}){DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor019Test.Inputs());int old=ThorTheme.mode(c.get());p.showCustomization();described(p,"Theme: "+label).performClick();assertTrue(described(p,"Theme: "+label).isSelected());labeled(p,"Cancel").performClick();assertEquals(old,ThorTheme.mode(c.get()));p.showCustomization();described(p,"Theme: "+label).performClick();labeled(p,"Apply").performClick();assertEquals(switch(label){case "Stealth Black" -> 4; case "Retro Ceramic" -> 5; default -> ThorTheme.STEALTH_DARKER;},ThorTheme.mode(c.get()));assertEquals(before,ThorBindings.load(c.get()).hotkeys[0].toJson().toString());assertTrue(ThorBindings.load(c.get()).visible);}
 }}
 @Test public void sculptedThemesPreserveAllControlBoundsAndKeyboardInput()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  Map<String,Rect> original=new HashMap<>();ThorBindings b=new ThorBindings();b.visible=true;b.extraAtTop=true;b.extraBottomButtons.add(ThorInputAction.key("Target",KeyEvent.KEYCODE_T));b.save(c.get());
  for(int mode:new int[]{0,4,5}){ThorTheme.saveMode(c.get(),mode);Thor019Test.Inputs sink=new Thor019Test.Inputs();DesktopControlsPanel p=Thor019Test.panel(c.get(),sink);
   for(boolean keyboard:new boolean[]{true,false}){p.setMode(keyboard?DesktopControlsPanel.Mode.COMBINED:DesktopControlsPanel.Mode.TRACKPAD);
    for(int[] size:new int[][]{{640,480},{960,540},{540,620}}){Thor019Test.layout(p,size[0],size[1]);for(String desc:new String[]{"Bottom toolbar","Extra bottom buttons","Bottom left button: Left click",keyboard?"PC keyboard":"Hotkey bar"}){View v=described(p,desc);int[] pos=new int[2];v.getLocationOnScreen(pos);Rect rect=new Rect(pos[0],pos[1],pos[0]+v.getWidth(),pos[1]+v.getHeight());String key=desc+keyboard+Arrays.toString(size);if(mode==0)original.put(key,rect);else assertEquals(key,original.get(key),rect);}}
    if(mode>=4){if(keyboard){View w=labeled(p,"w");touch(w,0,MotionEvent.ACTION_DOWN,10,10);touch(w,20,MotionEvent.ACTION_UP,10,10);assertEquals(Arrays.asList(KeyEvent.KEYCODE_W+":true",KeyEvent.KEYCODE_W+":false"),sink.held);sink.held.clear();StateListDrawable states=(StateListDrawable)((android.graphics.drawable.InsetDrawable)w.getBackground()).getDrawable();assertEquals(1,((ThorKeycapDrawable)states.getCurrent()).role);assertEquals(mode==5?0xff242321:ThorTheme.text(c.get()),((TextView)w).getCurrentTextColor());StateListDrawable space=(StateListDrawable)((android.graphics.drawable.InsetDrawable)labeled(p,"Space").getBackground()).getDrawable();assertEquals(2,((ThorKeycapDrawable)space.getCurrent()).role);}else{assertTrue(described(p,"Vertical scroll strip").getBackground() instanceof ThorTexturedSurface);assertTrue(find(p,DesktopTrackpad.class).isShown());}render(p,(mode==4?"047-stealth-":"047-retro-")+(keyboard?"keyboard":"trackpad")+".png");}
   }
   if(mode>=4){p.showCustomization();render(p,(mode==4?"047-stealth-":"047-retro-")+"settings.png");}
  }
 }}
 @Test public void textureAndRaisedRimAreVisibleWithoutTapHighlights(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  for(int mode:new int[]{4,5}){ThorTheme.saveMode(c.get(),mode);DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor019Test.Inputs());p.setMode(DesktopControlsPanel.Mode.TRACKPAD);Thor019Test.layout(p,640,480);View pad=find(p,DesktopTrackpad.class);Bitmap before=picture(pad);Set<Integer> colors=new HashSet<>();for(int y=30;y<46;y++)for(int x=30;x<46;x++)colors.add(before.getPixel(x,y));assertTrue("visible fine texture",colors.size()>3);assertNotEquals(before.getPixel(2,40),before.getPixel(20,40));touch(pad,0,MotionEvent.ACTION_DOWN,40,40);Bitmap touched=picture(pad);assertTrue("pad does not highlight on touch",before.sameAs(touched));touch(pad,20,MotionEvent.ACTION_UP,40,40);before.recycle();touched.recycle();}
 }}
 @Test public void imageHotkeysRetainRaisedEdgesAndStoredLabels()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  Bitmap source=Bitmap.createBitmap(12,12,Bitmap.Config.ARGB_8888);source.eraseColor(Color.GREEN);String image=ThorImageStore.saveCrop(c.get(),source,new RectF(0,0,1,1));source.recycle();
  for(int mode:new int[]{4,5}){ThorTheme.saveMode(c.get(),mode);ThorBindings b=new ThorBindings();b.visible=true;b.hotkeys[0]=ThorInputAction.key("Heal",KeyEvent.KEYCODE_F1).withVisual(new ThorHotkeyVisual(ThorHotkeyVisual.Mode.FILE,image,new RectF(0,0,1,1),1,true,ThorHotkeyVisual.Fit.FILL));b.save(c.get());String action=b.hotkeys[0].toJson().toString();DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor019Test.Inputs());p.setMode(DesktopControlsPanel.Mode.TRACKPAD);Thor019Test.layout(p,640,480);ViewGroup grid=(ViewGroup)described(p,"Hotkey bar");Button key=(Button)((ViewGroup)grid.getChildAt(1)).getChildAt(0);Bitmap icon=picture(key);assertEquals(Color.GREEN,icon.getPixel(icon.getWidth()/2,icon.getHeight()/2));assertNotEquals(Color.GREEN,icon.getPixel(1,icon.getHeight()/2));assertNotEquals(Color.GREEN,icon.getPixel(icon.getWidth()/2,icon.getHeight()-2));assertTrue(key.getPaddingBottom()>=5);icon.recycle();assertEquals(action,ThorBindings.load(c.get()).hotkeys[0].toJson().toString());}
 }}
 private Bitmap picture(View view){Bitmap b=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);view.draw(new Canvas(b));return b;}
 private void render(View view,String name)throws Exception{String dir=System.getenv("NIGHTJAR_THOR_PREVIEW");if(dir==null)return;Thor019Test.layout(view,640,480);Thor019Test.layout(view,640,480);Bitmap b=picture(view);try(FileOutputStream f=new FileOutputStream(new File(dir,name))){b.compress(Bitmap.CompressFormat.PNG,100,f);}b.recycle();}
}
