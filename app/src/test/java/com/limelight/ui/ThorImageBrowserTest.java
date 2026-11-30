package com.limelight.ui;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.ProviderInfo;
import android.database.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.KeyEvent;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowContentResolver;
import org.robolectric.util.ReflectionHelpers;
import java.io.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static com.limelight.ui.ThorControlsPanelTest.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorImageBrowserTest {
 static class Images extends ContentProvider {
  public boolean onCreate(){return true;}
  public Cursor query(Uri u,String[] p,String s,String[] a,String sort){MatrixCursor c=new MatrixCursor(p);c.addRow(new Object[]{1L,"AION2_Inventory.png","Download/"});c.addRow(new Object[]{2L,"AION2_Skills.png","Pictures/Icons/"});return c;}
  public String getType(Uri u){return "image/png";}public Uri insert(Uri u,ContentValues v){return null;}public int delete(Uri u,String s,String[] a){return 0;}public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
 }
 String snapshot()throws Exception{return ThorInputAction.key("Inventory",KeyEvent.KEYCODE_I).withVisual(new ThorHotkeyVisual(ThorHotkeyVisual.Mode.FILE,"0".repeat(64)+".png",new android.graphics.RectF(0,0,1,1),0,true,ThorHotkeyVisual.Fit.FILL)).toJson().toString();}
 void await(ThorImageBrowserDialog d)throws Exception{ExecutorService worker=ReflectionHelpers.getField(d,"worker");worker.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idle();}
 @Test public void localImageSelectionAndCropSaveWithoutLaunchingAnActivity()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  new ThorBindings().save(c.get());shadowOf(c.get().getApplication()).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES);Images provider=new Images();ProviderInfo info=new ProviderInfo();info.authority="media";provider.attachInfo(c.get(),info);ShadowContentResolver.registerProviderInternal("media",provider);ByteArrayOutputStream bytes=new ByteArrayOutputStream();ThorImagesTest.picture().compress(Bitmap.CompressFormat.PNG,100,bytes);Uri image=ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,1);shadowOf(c.get().getContentResolver()).registerInputStreamSupplier(image,()->new ByteArrayInputStream(bytes.toByteArray()));
  ThorImageBrowserDialog d=new ThorImageBrowserDialog(c.get(),"Default",0,snapshot(),()->fail("Already granted"));d.show();await(d);assertNull(shadowOf(c.get()).getNextStartedActivity());render(d,"043-image-folders.png");labeled(d.getWindow().getDecorView(),"Download · 1").performClick();labeled(d.getWindow().getDecorView(),"AION2_Inventory.png").performClick();await(d);assertNotNull(described(d.getWindow().getDecorView(),"Select image crop"));render(d,"043-image-crop.png");labeled(d.getWindow().getDecorView(),"Save image & binding").performClick();shadowOf(Looper.getMainLooper()).idle();assertTrue(d.saved());assertFalse(d.isShowing());ThorInputAction a=ThorBindings.load(c.get()).hotkeys[0];assertEquals("Inventory",a.label);assertEquals(KeyEvent.KEYCODE_I,a.keys[0]);assertEquals(ThorHotkeyVisual.Mode.FILE,a.visual.mode);assertEquals(ThorHotkeyVisual.Fit.FILL,a.visual.fit);assertNotNull(ThorImageStore.load(c.get(),a.visual.image));assertNull(shadowOf(c.get()).getNextStartedActivity());
 }}
 @Test public void permissionAndCancellationNeverLaunchFilesOrChangeBinding()throws Exception{try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
  new ThorBindings().save(c.get());String before=ThorBindings.load(c.get()).hotkeys[0].toJson().toString();int[] requests={0};ThorImageBrowserDialog d=new ThorImageBrowserDialog(c.get(),"Default",0,snapshot(),()->requests[0]++);d.show();assertSame(c.get(),d.getOwnerActivity());labeled(d.getWindow().getDecorView(),"Allow photo access").performClick();assertEquals(1,requests[0]);assertNull(shadowOf(c.get()).getNextStartedActivity());labeled(d.getWindow().getDecorView(),"Cancel").performClick();assertFalse(d.saved());assertEquals(before,ThorBindings.load(c.get()).hotkeys[0].toJson().toString());
 }}
 @Test public void selectedPhotoGrantIsAcceptedOnAndroid14(){Context c=RuntimeEnvironment.getApplication();assertFalse(ThorImageBrowserDialog.allowed(c));shadowOf((Application)c).grantPermissions(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);assertTrue(ThorImageBrowserDialog.allowed(c));}
 void render(Dialog d,String name)throws Exception{String output=System.getenv("NIGHTJAR_THOR_PREVIEW");if(output==null)return;android.view.View v=d.getWindow().getDecorView();Thor019Test.layout(v,616,456);Bitmap b=Bitmap.createBitmap(616,456,Bitmap.Config.ARGB_8888);v.draw(new android.graphics.Canvas(b));try(FileOutputStream out=new FileOutputStream(new File(output,name))){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();}
 @Test @Config(sdk=33) public void thorAndroid13RequestsPhotosOnly(){assertArrayEquals(new String[]{Manifest.permission.READ_MEDIA_IMAGES},ThorImageBrowserDialog.permissions());}
}
