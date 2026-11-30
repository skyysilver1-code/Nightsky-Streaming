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
public class Thor035Test {
 @Test public void customSwitchInvalidatesAndRedrawsOnEachToggle(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorToggle t=new ThorToggle(c.get());t.setText("Vibrate on input");c.get().setContentView(t);Thor019Test.layout(t,400,60);Bitmap off=bitmap(t,400,60);org.robolectric.Shadows.shadowOf(t).clearWasInvalidated();t.performClick();assertTrue(t.isChecked());assertTrue(org.robolectric.Shadows.shadowOf(t).wasInvalidated());Bitmap on=bitmap(t,400,60);assertNotEquals(off.getPixel(366,30),on.getPixel(366,30));org.robolectric.Shadows.shadowOf(t).clearWasInvalidated();t.performClick();assertFalse(t.isChecked());assertTrue(org.robolectric.Shadows.shadowOf(t).wasInvalidated());Bitmap again=bitmap(t,400,60);assertEquals(off.getPixel(366,30),again.getPixel(366,30));off.recycle();on.recycle();again.recycle();
 }}
 @Test public void threeThemeChoicesPreserveDraftAndUsePureBlackSurfaces(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor034Test.Inputs());p.showCustomization();for(String name:new String[]{"Black OLED","Deep Navy","All Black OLED"})assertNotNull(described(p,"Theme: "+name));described(p,"Theme: All Black OLED").performClick();labeled(p,"Cancel").performClick();assertEquals(0,ThorTheme.mode(c.get()));p.showCustomization();described(p,"Theme: All Black OLED").performClick();labeled(p,"Apply").performClick();assertEquals(2,ThorTheme.mode(c.get()));assertEquals(Color.BLACK,ThorTheme.background(c.get()));assertEquals(Color.BLACK,ThorTheme.surface(c.get()));assertEquals(Color.BLACK,ThorTheme.pressed(c.get()));Thor019Test.layout(p,640,480);View win=described(described(p,"PC keyboard"),"Win");Bitmap normal=bitmap(p,640,480);win.performClick();Thor019Test.layout(p,640,480);Bitmap armed=bitmap(p,640,480);assertTrue(win.isSelected());assertFalse("All-black still indicates an armed modifier",normal.sameAs(armed));normal.recycle();armed.recycle();
 }}
 @Test public void movingBindingsKeepsSamePageAndExactScrollOffset(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorBindings b=new ThorBindings();for(int i=0;i<10;i++)b.extraBottomButtons.add(ThorInputAction.key("Action "+i,KeyEvent.KEYCODE_A+i));b.save(c.get());DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor034Test.Inputs());p.showCustomization();labeled(p,"Bottom-row button bindings").performClick();Thor019Test.layout(p,640,480);View edit=described(p,"Edit extra bottom button 8");ViewGroup fields=(ViewGroup)edit.getParent().getParent();ScrollView scroll=(ScrollView)fields.getParent();scroll.scrollTo(0,300);int offset=scroll.getScrollY();assertTrue(offset>0);described(p,"Move extra button 8 right").performClick();Thor019Test.layout(p,640,480);assertSame(scroll,fields.getParent());assertEquals(offset,scroll.getScrollY());assertEquals("Action 8",ThorBindings.load(c.get()).extraBottomButtons.get(7).label);assertEquals("Extra 8: Action 8",((TextView)edit).getText().toString());described(p,"Move extra button 8 left").performClick();Thor019Test.layout(p,640,480);assertEquals(offset,scroll.getScrollY());
 }}
 @Test public void headerDividersIconsAndExtraRowGapArePresent(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  ThorBindings b=new ThorBindings();b.extraAtTop=true;b.extraBottomButtons.add(ThorInputAction.key("Inventory",KeyEvent.KEYCODE_I));b.save(c.get());DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor034Test.Inputs());p.setMode(DesktopControlsPanel.Mode.TRACKPAD);Thor019Test.layout(p,640,480);View line=described(p,"Bottom toolbar divider"),extra=described(p,"Extra bottom buttons"),pad=find(p,DesktopTrackpad.class);assertEquals(1,line.getHeight());int[] e=new int[2],a=new int[2];extra.getLocationOnScreen(e);pad.getLocationOnScreen(a);assertEquals(6,a[1]-e[1]-extra.getHeight());p.showCustomization();Thor019Test.layout(p,640,480);assertEquals(1,described(p,"Settings header divider").getHeight());for(String name:new String[]{"Appearance","Keyboard","Trackpad","Hotkeys","Buttons","Feedback"})assertTrue(described(p,"Settings category: "+name) instanceof ThorCategoryButton);
 }}
 @Test public void renderThreeThemesAndLiveSwitchStates()throws Exception{
  String output=System.getenv("NIGHTJAR_THOR_PREVIEW");Assume.assumeTrue(output!=null);new File(output).mkdirs();for(int mode=0;mode<3;mode++)try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
   ThorTheme.saveMode(c.get(),mode);ThorBindings b=new ThorBindings();b.extraAtTop=true;b.performance=true;b.batteryNumber=true;for(int i=0;i<5;i++)b.extraBottomButtons.add(ThorInputAction.key("Skill "+(i+1),KeyEvent.KEYCODE_F1+i));b.save(c.get());DesktopControlsPanel p=Thor019Test.panel(c.get(),new Thor034Test.Inputs());p.setMode(DesktopControlsPanel.Mode.TRACKPAD);render(p,output,"035-theme"+mode+"-trackpad");p.setMode(DesktopControlsPanel.Mode.COMBINED);render(p,output,"035-theme"+mode+"-keyboard");p.showCustomization();render(p,output,"035-theme"+mode+"-settings");described(p,"Settings category: Feedback").performClick();render(p,output,"035-theme"+mode+"-switch-off");labeled(p,"Vibrate on input").performClick();render(p,output,"035-theme"+mode+"-switch-on");
  }
 }
 Bitmap bitmap(View p,int w,int h){Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);p.draw(new Canvas(b));return b;}
 void render(View p,String folder,String name)throws Exception{Thor019Test.layout(p,640,480);Bitmap b=bitmap(p,640,480);try(FileOutputStream f=new FileOutputStream(new File(folder,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,f);}b.recycle();}
}
