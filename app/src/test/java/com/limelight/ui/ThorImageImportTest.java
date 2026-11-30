package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Looper;
import android.view.KeyEvent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.util.ReflectionHelpers;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorImageImportTest {
    private Intent intent(Context c) throws Exception {return new Intent(c,ThorImageImportActivity.class).putExtra("profile","Default").putExtra("slot",0).putExtra("binding",ThorInputAction.key("Heal",KeyEvent.KEYCODE_F6).toJson().toString());}
    @Test public void filesPickerRequestsOnlyAUserChosenImageReadGrant() throws Exception {
        Context c=RuntimeEnvironment.getApplication();new ThorBindings().save(c);
        try(ActivityController<ThorImageImportActivity> ctl=Robolectric.buildActivity(ThorImageImportActivity.class,intent(c)).setup()){
            ShadowActivity.IntentForResult pick=shadowOf(ctl.get()).getNextStartedActivityForResult();assertEquals(activityDisplay(ctl.get()),((android.app.ActivityOptions)ReflectionHelpers.callStaticMethod(android.app.ActivityOptions.class,"fromBundle",ReflectionHelpers.ClassParameter.from(android.os.Bundle.class,pick.options))).getLaunchDisplayId());assertEquals(Intent.ACTION_OPEN_DOCUMENT,pick.intent.getAction());assertEquals("image/*",pick.intent.getType());assertTrue(pick.intent.hasCategory(Intent.CATEGORY_OPENABLE));assertEquals(0,pick.intent.getFlags()&Intent.FLAG_GRANT_WRITE_URI_PERMISSION);assertTrue(pick.intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
        }
    }
    @Test public void imageAndBindingSaveWithoutAnyStreamingActivityRemainingAlive() throws Exception {
        Context c=RuntimeEnvironment.getApplication();new ThorBindings().save(c);File file=new File(c.getCacheDir(),"skill.png");try(FileOutputStream out=new FileOutputStream(file)){ThorImagesTest.picture().compress(Bitmap.CompressFormat.PNG,100,out);}
        int[] callbacks={0},status={99};Intent request=intent(c).putExtra(ThorImageImportActivity.RESULT,new android.os.ResultReceiver(new android.os.Handler(Looper.getMainLooper())){@Override protected void onReceiveResult(int code,android.os.Bundle data){callbacks[0]++;status[0]=code;}});
        try(ActivityController<ThorImageImportActivity> ctl=Robolectric.buildActivity(ThorImageImportActivity.class,request).setup()){
            ThorImageImportActivity activity=ctl.get();ReflectionHelpers.callInstanceMethod(activity,"onActivityResult",ReflectionHelpers.ClassParameter.from(int.class,1),ReflectionHelpers.ClassParameter.from(int.class,Activity.RESULT_OK),ReflectionHelpers.ClassParameter.from(Intent.class,new Intent().setData(Uri.fromFile(file))));
            ExecutorService worker=ReflectionHelpers.getField(activity,"worker");worker.submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idle();assertNotNull(described(activity.getWindow().getDecorView(),"Select image crop"));labeled(activity.getWindow().getDecorView(),"Save image & binding").performClick();
            ThorInputAction action=ThorBindings.load(c).hotkeys[0];assertEquals("Heal",action.label);assertEquals(KeyEvent.KEYCODE_F6,action.keys[0]);assertEquals(ThorHotkeyVisual.Mode.FILE,action.visual.mode);assertNotNull(ThorImageStore.load(c,action.visual.image));assertTrue(activity.isFinishing());assertEquals(Activity.RESULT_OK,shadowOf(activity).getResultCode());shadowOf(Looper.getMainLooper()).idle();assertEquals(1,callbacks[0]);assertEquals(Activity.RESULT_OK,status[0]);
        }
    }
    @Test public void cancelledImportLeavesTheExistingHotkeyAlone() throws Exception {
        Context c=RuntimeEnvironment.getApplication();new ThorBindings().save(c);
        try(ActivityController<ThorImageImportActivity> ctl=Robolectric.buildActivity(ThorImageImportActivity.class,intent(c)).setup()){
            ReflectionHelpers.callInstanceMethod(ctl.get(),"onActivityResult",ReflectionHelpers.ClassParameter.from(int.class,1),ReflectionHelpers.ClassParameter.from(int.class,Activity.RESULT_CANCELED),ReflectionHelpers.ClassParameter.from(Intent.class,null));assertTrue(ctl.get().isFinishing());assertEquals(KeyEvent.KEYCODE_ESCAPE,ThorBindings.load(c).hotkeys[0].keys[0]);assertEquals(ThorHotkeyVisual.Mode.NONE,ThorBindings.load(c).hotkeys[0].visual.mode);
        }
    }
    private int activityDisplay(Activity a){return a.getWindowManager().getDefaultDisplay().getDisplayId();}
    @Test public void recreationDoesNotCancelAndFinishNotifiesReceiverOnlyOnce() throws Exception {
        Context c=RuntimeEnvironment.getApplication();new ThorBindings().save(c);int[] results={0},code={99};Intent request=intent(c).putExtra(ThorImageImportActivity.RESULT,new android.os.ResultReceiver(new android.os.Handler(Looper.getMainLooper())){@Override protected void onReceiveResult(int result,android.os.Bundle data){results[0]++;code[0]=result;}});
        android.os.Bundle state=new android.os.Bundle();ActivityController<ThorImageImportActivity> first=Robolectric.buildActivity(ThorImageImportActivity.class,request).setup();assertNotNull(shadowOf(first.get()).getNextStartedActivityForResult());first.pause().saveInstanceState(state).stop().destroy();shadowOf(Looper.getMainLooper()).idle();assertEquals(0,results[0]);
        try(ActivityController<ThorImageImportActivity> next=Robolectric.buildActivity(ThorImageImportActivity.class,request).create(state).start().resume().visible()){
            assertNull(shadowOf(next.get()).getNextStartedActivityForResult());ReflectionHelpers.callInstanceMethod(next.get(),"onActivityResult",ReflectionHelpers.ClassParameter.from(int.class,1),ReflectionHelpers.ClassParameter.from(int.class,Activity.RESULT_CANCELED),ReflectionHelpers.ClassParameter.from(Intent.class,null));next.get().finish();shadowOf(Looper.getMainLooper()).idle();assertEquals(1,results[0]);assertEquals(Activity.RESULT_CANCELED,code[0]);
        }
    }

}
