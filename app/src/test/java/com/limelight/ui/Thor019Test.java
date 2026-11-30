package com.limelight.ui;
import android.app.Application;
import android.content.*;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import com.limelight.R;
import com.limelight.binding.input.DesktopControlsConfig;
import org.junit.Test;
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
public class Thor019Test {
 static class Inputs extends Sink { final List<String> texts=new ArrayList<>(); @Override public void sendText(String text){texts.add(text);} }
 static void layout(View v,int w,int h){org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle();v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));v.layout(0,0,w,h);}
 static DesktopControlsPanel panel(UiNavigationTest.Screen a,Inputs sink){DesktopControlsConfig config=DesktopControlsConfig.loadDocked(a);config.mode="combined";config.saveDocked(a);DesktopControlsPanel p=new DesktopControlsPanel(new ContextThemeWrapper(a,R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);a.setContentView(p);p.setMode(DesktopControlsPanel.Mode.COMBINED);return p;}
 @Test public void keyboardAndFnHidePadAndWeightedRowsFillAvailableSpace() throws Exception {
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
   DesktopControlsPanel p=panel(c.get(),new Inputs());
   for(boolean hotkeys:new boolean[]{false,true}) {
    if(hotkeys)described(p,"Show or hide hotkeys").performClick();
    for(int fn=0;fn<2;fn++) {
     if(fn==1)labeled(p,"Fn").performClick();
     for(int[] size:new int[][]{{640,480},{540,620},{960,540}}) {
      layout(p,size[0],size[1]);assertFalse(find(p,DesktopTrackpad.class).isShown());
      ScrollView keyboard=(ScrollView)described(p,"PC keyboard");LinearLayout rows=(LinearLayout)keyboard.getChildAt(0);
      for(int y=0;y<rows.getChildCount();y++){ViewGroup row=(ViewGroup)rows.getChildAt(y);for(int x=0;x<row.getChildCount();x++){View key=row.getChildAt(x);assertTrue("keys must retain weighted width",key.getWidth()>0);int[] keyPos=new int[2],viewportPos=new int[2];key.getLocationOnScreen(keyPos);keyboard.getLocationOnScreen(viewportPos);Rect rect=new Rect(keyPos[0],keyPos[1],keyPos[0]+key.getWidth(),keyPos[1]+key.getHeight()),viewport=new Rect(viewportPos[0],viewportPos[1],viewportPos[0]+keyboard.getWidth(),viewportPos[1]+keyboard.getHeight());assertTrue("key "+((Button)key).getText()+" "+rect+" outside "+viewport+" at "+size[0]+"x"+size[1],viewport.contains(rect));}}
     }
     View space=labeled(described(p,"PC keyboard"),"Space"),letter=labeled(described(p,"PC keyboard"),"a");assertTrue("Space is wider than an ordinary letter",space.getWidth()>letter.getWidth()*2);
     String dir=System.getenv("NIGHTJAR_THOR_PREVIEW");if(dir!=null){layout(p,640,480);Bitmap b=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);p.draw(new Canvas(b));try(var f=new FileOutputStream(new File(dir,"030-"+hotkeys+"-fn"+fn+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,f);}b.recycle();}
    }
    labeled(p,"Fn").performClick();
   }
   described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();layout(p,640,480);assertTrue(find(p,DesktopTrackpad.class).isShown());
   View toolbar=described(p,"Bottom toolbar"),gear=described(p,c.get().getString(R.string.desktop_controls_customize));int[] bar=new int[2],button=new int[2];toolbar.getLocationOnScreen(bar);gear.getLocationOnScreen(button);assertEquals(6,button[1]-bar[1]);assertEquals(48,toolbar.getHeight());
  }
 }
 @Test public void hidingFooterReleasesHeldInputAndSurvivesReload() {
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
   ThorBindings b=ThorBindings.load(c.get());b.extraBottomButtons.add(ThorInputAction.key("Extra",KeyEvent.KEYCODE_Q));b.save(c.get());Inputs sink=new Inputs();DesktopControlsPanel p=panel(c.get(),sink);layout(p,640,480);
   View left=labeled(p,"Left click");touch(left,0,MotionEvent.ACTION_DOWN,10,10);assertTrue(sink.buttons.contains("1:true"));
   described(p,"Show or hide extra bottom buttons").performClick();layout(p,640,480);assertTrue(sink.buttons.contains("1:false"));assertNull(labeled(p,"Extra"));assertNotNull("left click row stays",labeled(p,"Left click"));assertNotNull("right click row stays",labeled(p,"Right click"));assertFalse(ThorBindings.load(c.get()).bottomVisible);assertNotNull(described(p,c.get().getString(R.string.thor_toggle_keyboard)));
   described(p,"Show or hide extra bottom buttons").performClick();assertNotNull(labeled(p,"Extra"));
  }
 }
 @Test public void clipboardRequiresExplicitSendAndLabelsPreserveUnicode(){
  try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
   String text="⚙ 📋 → hello";((ClipboardManager)c.get().getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("text",text));Inputs sink=new Inputs();DesktopControlsPanel p=panel(c.get(),sink);layout(p,640,480);
   View clipboard=described(p,"Clipboard");assertTrue(clipboard instanceof ThorClipboardButton);assertEquals("",((Button)clipboard).getText().toString());
   Bitmap drawing=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888);p.draw(new Canvas(drawing));int[] iconPos=new int[2],rootPos=new int[2];clipboard.getLocationOnScreen(iconPos);p.getLocationOnScreen(rootPos);int cx=iconPos[0]-rootPos[0]+clipboard.getWidth()/2,cy=iconPos[1]-rootPos[1]+clipboard.getHeight()/2,pixels=0;
   for(int y=cy-10;y<=cy+10;y++)for(int x=cx-8;x<=cx+8;x++){int color=drawing.getPixel(x,y);if(Color.red(color)>100&&Math.abs(Color.red(color)-Color.green(color))<30&&Math.abs(Color.green(color)-Color.blue(color))<30)pixels++;}drawing.recycle();assertTrue("monochrome outline must actually draw",pixels>5);
   clipboard.performClick();assertTrue(sink.texts.isEmpty());labeled(p,"Type clipboard on PC").performClick();assertEquals(Collections.singletonList(text),sink.texts);
   final ThorInputAction[] saved={null};ThorActionEditor editor=new ThorActionEditor(p.getContext(),"Footer",ThorInputAction.mouse("",1),false,a->saved[0]=a,()->{});editor.inputOnly();c.get().setContentView(editor);described(editor,"Clipboard").performClick();labeled(editor,"Use clipboard as label").performClick();labeled(editor,"Save binding").performClick();assertEquals(text,saved[0].label);
   labeled(editor,"Icon label").performClick();labeled(editor,"⚙").performClick();labeled(editor,"Save binding").performClick();assertEquals("⚙",saved[0].label);
   assertEquals(24,new ThorInputAction(ThorInputAction.Kind.NONE,"📋".repeat(30),null,0,false).label.codePointCount(0,48));
  }
 }
 @Test public void batteryNumberPreferenceSavesWithoutChangingBindings(){try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){DesktopControlsPanel p=panel(c.get(),new Inputs());p.showCustomization();((CheckBox)labeled(p,"Show battery percentage")).setChecked(true);labeled(p,"Cancel").performClick();assertFalse(ThorBindings.load(c.get()).batteryNumber);p.showCustomization();((CheckBox)labeled(p,"Show battery percentage")).setChecked(true);labeled(p,"Apply").performClick();assertTrue(ThorBindings.load(c.get()).batteryNumber);assertEquals("Left click",ThorBindings.load(c.get()).bottomButtons[0].label);}}
}
