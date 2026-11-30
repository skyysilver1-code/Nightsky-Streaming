package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.view.ContextThemeWrapper;
import android.graphics.Bitmap;
import android.os.Vibrator;
import android.view.View;
import com.limelight.R;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.robolectric.Shadows.shadowOf;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi",shadows={ThorHapticsTest.Recorder.class,ThorSoundsTest.Recorder.class})
public class ThorUiFeedbackTest {
    @Before public void reset(){ThorHapticsTest.Recorder.clear();ThorSoundsTest.Recorder.volumes.clear();ThorSoundsTest.Recorder.fail=false;}
    private void enable(Context c,boolean enabled){Vibrator vibrator=(Vibrator)c.getSystemService(Context.VIBRATOR_SERVICE);shadowOf(vibrator).setHasVibrator(true);shadowOf(vibrator).setHasAmplitudeControl(true);ThorBindings b=ThorBindings.load(c);b.haptics=b.sounds=enabled;b.hapticIntensity=75;b.soundVolume=65;b.save(c);}
    private void count(int n){assertEquals(n,ThorHapticsTest.Recorder.effects.size());assertEquals(n,ThorSoundsTest.Recorder.volumes.size());}
    @Test public void toolbarSettingsNavigationAndAccessibleInputClicksHaveOneFeedbackEach(){
        try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            enable(c.get(),true);Sink sink=new Sink();int[] closed={0};DesktopControlsPanel p=new DesktopControlsPanel(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),sink,()->{},()->closed[0]++,true);c.get().setContentView(p);p.setMode(DesktopControlsPanel.Mode.COMBINED);
            described(p,"Show or hide hotkeys").performClick();count(1);described(p,c.get().getString(R.string.thor_toggle_keyboard)).performClick();count(2);labeled(p,"Fn").performClick();count(3);
            described(p,c.get().getString(R.string.desktop_controls_customize)).performClick();count(4);labeled(p,"Bottom-row button bindings").performClick();count(5);labeled(p,"Done").performClick();count(6);labeled(p,"Cancel").performClick();count(7);
            assertTrue(sink.held.isEmpty());assertTrue(sink.keys.isEmpty());assertTrue(sink.buttons.isEmpty());labeled(p,"w").performClick();count(8);assertFalse(sink.keys.isEmpty());
            described(p,c.get().getString(R.string.desktop_controls_hide)).performClick();count(9);assertEquals(1,closed[0]);
        }
    }
    @Test public void editorButtonsAndCropControlsUseSavedFeedbackWithoutDoubleSystemClicks(){
        try(var c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            enable(c.get(),true);Context context=new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls);
            ThorNameEditor name=new ThorNameEditor(context,"Profile","",v->true,()->{});labeled(name,"Clear name").performClick();count(1);assertFalse(labeled(name,"Clear name").isSoundEffectsEnabled());
            ThorActionEditor action=new ThorActionEditor(context,"Binding",ThorInputAction.key("",29),false,v->{},()->{});labeled(action,"Mouse").performClick();count(2);labeled(action,"Cancel").performClick();count(3);
            Bitmap bitmap=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);ThorCropEditor crop=new ThorCropEditor(context,bitmap,null,r->{},()->{});labeled(crop,"Reset view").performClick();count(4);labeled(crop,"Square crop (1:1)").performClick();count(5);bitmap.recycle();
        }
    }
    @Test public void disabledFeedbackAndZeroLevelsStaySilent(){
        Context c=RuntimeEnvironment.getApplication();enable(c,false);android.widget.Button button=new android.widget.Button(c);new ThorUiFeedback(c).click(button,()->{});button.performClick();count(0);
        ThorBindings b=ThorBindings.load(c);b.haptics=b.sounds=true;b.hapticIntensity=b.soundVolume=0;b.save(c);new ThorUiFeedback(c).click(button,()->{});button.performClick();count(0);
    }
}
