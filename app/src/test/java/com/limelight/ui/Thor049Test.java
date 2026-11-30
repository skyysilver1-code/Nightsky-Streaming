package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor049Test {
 private Bitmap key(Context c,int role,int width,boolean pressed,boolean selected){ThorKeycapDrawable d=new ThorKeycapDrawable(c,role,pressed,selected);d.setBounds(0,0,width,60);Bitmap image=Bitmap.createBitmap(width,60,Bitmap.Config.ARGB_8888);image.eraseColor(Color.BLACK);d.draw(new Canvas(image));return image;}
 @Test public void narrowAndWideKeycapsHaveSymmetricLightingAndIdenticalCrossSections(){
  Context c=RuntimeEnvironment.getApplication();
  for(int mode:new int[]{4,5,ThorTheme.STEALTH_DARKER}){ThorTheme.saveMode(c,mode);for(int role=0;role<3;role++)for(boolean pressed:new boolean[]{false,true})for(boolean selected:new boolean[]{false,true}){
   Bitmap small=key(c,role,40,pressed,selected),wide=key(c,role,200,pressed,selected);
   for(int y=0;y<60;y++){
    // Compare straight face/rim sections; corner antialias coverage can vary
    // between Skia curve tessellations without changing the physical contour.
    if(y>=12&&y<48)for(int x=0;x<20;x++)near(small.getPixel(x,y),small.getPixel(39-x,y));
    near(small.getPixel(20,y),wide.getPixel(100,y));
    if(y>=12&&y<48)for(int x=0;x<10;x++){near(small.getPixel(x,y),wide.getPixel(x,y));near(wide.getPixel(x,y),wide.getPixel(199-x,y));}
   }
   int a=small.getPixel(20,10),b=small.getPixel(20,48);assertTrue(Math.abs(Color.red(a)-Color.red(b))<=12);assertTrue(Math.abs(Color.green(a)-Color.green(b))<=12);assertTrue(Math.abs(Color.blue(a)-Color.blue(b))<=12);small.recycle();wide.recycle();
  }}
 }
 @Test public void darkerStealthKeepsTheAccentAndDarkensTheKeycap() {
  Context context = RuntimeEnvironment.getApplication();
  ThorTheme.saveMode(context, 4);
  int originalAccent = ThorTheme.accent(context);
  int originalText = ThorTheme.text(context);
  Bitmap original = key(context, 0, 64, false, false);
  ThorTheme.saveMode(context, ThorTheme.STEALTH_DARKER);
  Bitmap darker = key(context, 0, 64, false, false);
  try {
   assertTrue(ThorTheme.raised(context));
   assertEquals(originalAccent, ThorTheme.accent(context));
   assertEquals(originalText, ThorTheme.text(context));
   assertTrue(Color.red(darker.getPixel(32, 30)) < Color.red(original.getPixel(32, 30)));
   assertTrue(Color.red(darker.getPixel(32, 1)) < Color.red(original.getPixel(32, 1)));
  } finally {
   darker.recycle();
   original.recycle();
  }
 }
 @Test public void padTextureHasLowContrastAndSymmetricRim(){Context c=RuntimeEnvironment.getApplication();for(int mode:new int[]{4,5,ThorTheme.STEALTH_DARKER}){ThorTheme.saveMode(c,mode);ThorTexturedSurface.save(c,1);ThorTexturedSurface d=new ThorTexturedSurface(c);d.setBounds(0,0,240,160);Bitmap b=Bitmap.createBitmap(240,160,Bitmap.Config.ARGB_8888);b.eraseColor(Color.BLACK);d.draw(new Canvas(b));int min=255,max=0;for(int y=40;y<56;y++)for(int x=40;x<56;x++){int n=Color.red(b.getPixel(x,y));min=Math.min(min,n);max=Math.max(max,n);}assertTrue(max-min<=4);assertTrue(max>min);for(int y=16;y<144;y++)for(int x=0;x<3;x++)near(b.getPixel(x,y),b.getPixel(239-x,y));b.recycle();}}
 // Compare visible pixels over the app's black backdrop. Unpremultiplied RGB at
 // almost-transparent antialiased corners can differ despite identical appearance.
 private int visible(int color,int channel){return Math.round(channel*Color.alpha(color)/255f);}
 private void near(int a,int b){assertTrue("visible colors must match: "+Integer.toHexString(a)+" / "+Integer.toHexString(b),Math.abs(Color.alpha(a)-Color.alpha(b))<=2&&Math.abs(visible(a,Color.red(a))-visible(b,Color.red(b)))<=2&&Math.abs(visible(a,Color.green(a))-visible(b,Color.green(b)))<=2&&Math.abs(visible(a,Color.blue(a))-visible(b,Color.blue(b)))<=2);}
}
