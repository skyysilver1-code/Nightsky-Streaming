package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.RectF;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.View;
import android.widget.CheckBox;
import com.limelight.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor008Test {
    static class Sink008 extends ThorImagesTest.ImageSink {
        Consumer<ThorScreenPoint> pick;final List<ThorScreenPoint> taps=new ArrayList<>();
        public void pickScreenPoint(Consumer<ThorScreenPoint> result){pick=result;}
        public void cancelScreenPointPick(){Consumer<ThorScreenPoint> old=pick;pick=null;if(old!=null)old.accept(null);}
        public void tapScreen(ThorScreenPoint point){taps.add(point);}
    }
    private Context theme(Context c){return new ContextThemeWrapper(c,R.style.Theme_Nightjar_ThorControls);}
    private ThorHotkeyVisual image(Context c) throws Exception {String id=ThorImageStore.saveCrop(c,ThorImagesTest.picture(),new RectF(0,0,1,1));return new ThorHotkeyVisual(ThorHotkeyVisual.Mode.LIVE,id,new RectF(.4f,.4f,.6f,.6f),2,false);}
    @Test public void visibilityAndImageLabelsAreProfileSpecificAndDoNotEraseIcons() throws Exception {
        Context c=RuntimeEnvironment.getApplication();ThorBindings b=new ThorBindings();b.hotkeys[0]=b.hotkeys[0].withVisual(image(c));b.imagesVisible(false);b.imageLabels(true);assertTrue(b.create("Copy",true));assertFalse(b.imagesVisible());b.imagesVisible(true);b.imageLabels(false);b.save(c);ThorBindings read=ThorBindings.load(c);assertTrue(read.imagesVisible());assertFalse(read.hotkeys[0].visual.showLabel);read.select("Default");assertFalse(read.imagesVisible());assertTrue(read.hotkeys[0].visual.showLabel);assertEquals(ThorHotkeyVisual.Mode.LIVE,read.hotkeys[0].visual.mode);assertTrue(read.rename("Renamed"));assertFalse(read.imagesVisible());read.save(c);assertFalse(ThorBindings.load(c).imagesVisible());
    }
    @Test public void fitModesHaveDifferentAspectPoliciesAndRoundTrip() throws Exception {
        assertEquals(new RectF(27,2,63,38),ThorIconButton.imageBounds(100,100,90,40,ThorHotkeyVisual.Fit.FIT));
        RectF fill=ThorIconButton.imageBounds(100,100,90,40,ThorHotkeyVisual.Fit.FILL);assertEquals(2,fill.left,0);assertTrue(fill.top<2);assertEquals(new RectF(2,2,88,38),ThorIconButton.imageBounds(100,100,90,40,ThorHotkeyVisual.Fit.STRETCH));
        ThorHotkeyVisual v=image(RuntimeEnvironment.getApplication()).fit(ThorHotkeyVisual.Fit.FILL).labels(true);ThorHotkeyVisual stored=ThorHotkeyVisual.fromJson(v.toJson());assertEquals(ThorHotkeyVisual.Fit.FILL,stored.fit);assertTrue(stored.showLabel);
    }
    @Test public void hiddenProfileDoesNotCopyLiveImagesAndButtonsStillSendTheirInputs() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings b=new ThorBindings();b.visible=true;b.hotkeys[0]=b.hotkeys[0].withVisual(image(c.get()));b.imagesVisible(false);b.save(c.get());Sink008 sink=new Sink008();DesktopControlsPanel p=new DesktopControlsPanel(theme(c.get()),sink,()->{},()->{},true);c.get().setContentView(p);p.setConnectionActive(true);shadowOf(Looper.getMainLooper()).idle();assertEquals(0,sink.captures);ThorIconButton icon=(ThorIconButton)find(p,ThorIconButton.class);assertEquals(ThorHotkeyVisual.Mode.NONE,icon.visual.mode);icon.performClick();assertEquals(KeyEvent.KEYCODE_ESCAPE+":true",sink.held.get(0));p.releaseInputs();
        }
    }
    @Test public void pointCanBeSelectedFromPreviewAndSavedWithoutInputLeakage() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink008 sink=new Sink008();ThorInputAction[] result={null};ThorActionEditor e=new ThorActionEditor(theme(c.get()),"Hotkey",ThorInputAction.key("Skill",KeyEvent.KEYCODE_1),false,a->result[0]=a,()->{},sink);c.get().setContentView(e);labeled(e,"Screen tap").performClick();assertFalse(labeled(e,"Save binding").isEnabled());labeled(e,"Choose target in preview").performClick();labeled(e,"Use target").performClick();labeled(e,"Save binding").performClick();assertEquals(ThorInputAction.Kind.SCREEN_TAP,result[0].kind);assertEquals(.5f,result[0].point.x,.0001f);assertFalse(result[0].hold);assertTrue(sink.taps.isEmpty());assertTrue(sink.buttons.isEmpty());
        }
    }
    @Test public void directPointPickerUpdatesDraftAndHotkeyFiresOneTap() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink008 sink=new Sink008();ThorInputAction[] result={null};ThorActionEditor e=new ThorActionEditor(theme(c.get()),"Hotkey",ThorInputAction.key("Skill",KeyEvent.KEYCODE_1),false,a->result[0]=a,()->{},sink);c.get().setContentView(e);labeled(e,"Screen tap").performClick();labeled(e,"Pick by tapping top screen").performClick();assertFalse(labeled(e,"Save binding").isEnabled());sink.pick.accept(new ThorScreenPoint(.25f,.75f,2));labeled(e,"Save binding").performClick();assertEquals(.25f,result[0].point.x,0);
            ThorBindings b=new ThorBindings();b.visible=true;b.hotkeys[0]=result[0];b.save(c.get());DesktopControlsPanel panel=new DesktopControlsPanel(theme(c.get()),sink,()->{},()->{},true);c.get().setContentView(panel);labeled(panel,"Skill").performClick();assertEquals(1,sink.taps.size());assertEquals(.75f,sink.taps.get(0).y,0);
        }
    }
    @Test public void replacingAnImagePreservesScreenTapMetadataAndMalformedPointsAreRejected() throws Exception {
        ThorScreenPoint p=new ThorScreenPoint(.2f,.8f,2);ThorInputAction a=new ThorInputAction(ThorInputAction.Kind.SCREEN_TAP,"Skill",null,0,false,ThorHotkeyVisual.NONE,p);a=a.withVisual(image(RuntimeEnvironment.getApplication()).fit(ThorHotkeyVisual.Fit.STRETCH));ThorInputAction decoded=ThorInputAction.fromJson(a.toJson(),null);assertEquals(p.x,decoded.point.x,0);assertEquals(ThorHotkeyVisual.Fit.STRETCH,decoded.visual.fit);assertNull(ThorInputAction.fromJson(new org.json.JSONObject("{\"kind\":\"SCREEN_TAP\",\"point\":{\"x\":2,\"y\":0,\"aspect\":2}}"),null));
    }
    @Test public void switchingInputTypeCancelsAnUnfinishedDirectSelection(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink008 sink=new Sink008();ThorActionEditor e=new ThorActionEditor(theme(c.get()),"Hotkey",ThorInputAction.key("Skill",KeyEvent.KEYCODE_1),false,a->{},()->{},sink);c.get().setContentView(e);labeled(e,"Screen tap").performClick();labeled(e,"Pick by tapping top screen").performClick();assertNotNull(sink.pick);labeled(e,"Keyboard").performClick();assertNull(sink.pick);assertTrue(labeled(e,"Save binding").isEnabled());
        }
    }
}
