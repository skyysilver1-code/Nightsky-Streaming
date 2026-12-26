package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.preference.PreferenceManager;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.SeekBar;
import com.limelight.R;
import org.junit.Test;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.Resetter;
import org.robolectric.shadows.ShadowSystemVibrator;
import org.robolectric.util.ReflectionHelpers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi",shadows=ThorHapticsTest.Recorder.class)
public class ThorHapticsTest {
    @Before public void resetRecording(){Recorder.clear();}
    @Implements(className="android.os.SystemVibrator")
    public static class Recorder extends ShadowSystemVibrator {
        static final List<VibrationEffect> effects=new ArrayList<>();
        static boolean fail;
        static AudioAttributes attributes;
        @Implementation(minSdk=29,maxSdk=30)
        protected void vibrate(int uid,String pkg,VibrationEffect effect,String reason,AudioAttributes attrs){
            if(fail)throw new SecurityException("Vibration unavailable");effects.add(effect);attributes=attrs;
            super.vibrate(uid,pkg,effect,reason,attrs);
        }
        @Resetter public static void clear(){effects.clear();fail=false;attributes=null;}
    }
    private Vibrator device(Context c,boolean amplitude){Vibrator v=(Vibrator)c.getSystemService(Context.VIBRATOR_SERVICE);shadowOf(v).setHasVibrator(true);shadowOf(v).setHasAmplitudeControl(amplitude);return v;}
    private int amplitude(int index){return ReflectionHelpers.callInstanceMethod(Recorder.effects.get(index),"getAmplitude");}
    private long duration(int index){return ReflectionHelpers.callInstanceMethod(Recorder.effects.get(index),"getDuration");}
    private void layout(View p){p.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(480,View.MeasureSpec.EXACTLY));p.layout(0,0,640,480);}
    private DesktopControlsPanel panel(UiNavigationTest.Screen screen,Sink sink,boolean enabled){
        device(screen,true);ThorBindings b=ThorBindings.load(screen);b.haptics=enabled;b.visible=true;b.save(screen);
        DesktopControlsPanel p=new DesktopControlsPanel(new ContextThemeWrapper(screen,R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);screen.setContentView(p);p.setMode(DesktopControlsPanel.Mode.COMBINED);layout(p);return p;
    }
    private View hotkey(View p,int slot){ViewGroup grid=(ViewGroup)described(p,"Hotkey bar");return ((ViewGroup)grid.getChildAt(1+(slot-1)/3)).getChildAt((slot-1)%3);}
    private void tap(View v){touch(v,0,MotionEvent.ACTION_DOWN,10,10);touch(v,20,MotionEvent.ACTION_UP,10,10);}
    private void swipe(View p){touch(p,0,MotionEvent.ACTION_DOWN,638,80);touch(p,20,MotionEvent.ACTION_MOVE,575,80);touch(p,30,MotionEvent.ACTION_MOVE,500,80);touch(p,40,MotionEvent.ACTION_UP,500,80);}

    @Test public void strengthUsesAmplitudeAndMutedOrMissingHardwareDoesNothing(){
        Context c=RuntimeEnvironment.getApplication();Vibrator v=device(c,true);ThorHaptics h=new ThorHaptics(c);
        h.pulse(false,80);h.pulse(true,0);assertTrue(Recorder.effects.isEmpty());h.pulse(true,20);h.pulse(true,80);
        assertEquals(2,Recorder.effects.size());assertEquals(51,amplitude(0));assertEquals(204,amplitude(1));assertEquals(24,duration(0));assertEquals(24,duration(1));assertEquals(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION,Recorder.attributes.getUsage());
        shadowOf(v).setHasVibrator(false);h.pulse(true,100);assertEquals(2,Recorder.effects.size());
    }
    @Test public void hardwareWithoutAmplitudeControlUsesShortBoundedDurations(){
        Context c=RuntimeEnvironment.getApplication();device(c,false);ThorHaptics h=new ThorHaptics(c);h.pulse(true,20);h.pulse(true,80);h.pulse(true,900);
        assertEquals(VibrationEffect.DEFAULT_AMPLITUDE,amplitude(0));assertTrue(duration(0)<duration(1));assertEquals(30,duration(2));assertFalse(shadowOf((Vibrator)c.getSystemService(Context.VIBRATOR_SERVICE)).isCancelled());
    }
    @Test public void hotkeysKeyboardMouseAndRecognizedSwipesPulseOnceEach(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink(),true);View w=labeled(p,"w");touch(w,0,MotionEvent.ACTION_DOWN,10,10);assertEquals(1,Recorder.effects.size());
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500));touch(w,1510,MotionEvent.ACTION_MOVE,11,10);touch(w,1520,MotionEvent.ACTION_UP,11,10);assertEquals(1,Recorder.effects.size());
            p.setMode(DesktopControlsPanel.Mode.TRACKPAD);layout(p);tap(hotkey(p,1));assertEquals(2,Recorder.effects.size());tap(hotkey(p,13));assertEquals(3,Recorder.effects.size());tap(labeled(p,"Left click"));assertEquals(4,Recorder.effects.size());
            View pad=find(p,DesktopTrackpad.class);tap(pad);assertEquals(5,Recorder.effects.size());swipe(p);assertEquals(6,Recorder.effects.size());
            touch(p,0,MotionEvent.ACTION_DOWN,638,80);touch(p,20,MotionEvent.ACTION_CANCEL,638,80);assertEquals(6,Recorder.effects.size());
        }
    }
    /** Under a phone's video the panel buzzes by default, and once a tap: the view's own touch feedback made it two. */
    @Test public void aPhonesPanelPulsesOnceForEachTapUntilTurnedOff(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink phone=new Sink(){@Override public boolean phoneHaptics(){return true;}};
            DesktopControlsPanel p=panel(c.get(),phone,false);View layout=find(p,ThorControlsLayout.class);
            tap(labeled(p,"w"));assertEquals(1,Recorder.effects.size());tap(labeled(p,"Space"));assertEquals(2,Recorder.effects.size());
            labeled(p,"!#").performClick();assertEquals(3,Recorder.effects.size());
            ReflectionHelpers.callInstanceMethod(layout,"scrollTick");assertEquals(4,Recorder.effects.size());
            p.setMode(DesktopControlsPanel.Mode.TRACKPAD);layout(p);tap(labeled(p,"Left click"));assertEquals(5,Recorder.effects.size());
            assertEquals("no touch feedback on top of the pulse",-1,shadowOf(layout).lastHapticFeedbackPerformed());
            ThorBindings b=ThorBindings.load(c.get());b.haptics=false;b.hapticsChosen=true;b.save(c.get());p.reloadConfiguration();
            tap(labeled(p,"Left click"));assertEquals(5,Recorder.effects.size());
        }
    }
    /** The pad's own touch feedback came on top of the panel's pulse for the same click, on every device. */
    @Test public void aTapAndAHoldOnThePadPulseOnceEach(){
        for(boolean phone:new boolean[]{false,true})for(boolean enabled:new boolean[]{true,false})try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Recorder.clear();PreferenceManager.getDefaultSharedPreferences(c.get()).edit().remove(ThorBindings.PREF).apply();
            Sink sink=new Sink(){@Override public boolean phoneHaptics(){return phone;}};
            DesktopControlsPanel p=panel(c.get(),sink,enabled);p.setMode(DesktopControlsPanel.Mode.TRACKPAD);layout(p);View pad=find(p,DesktopTrackpad.class);
            // A phone's panel vibrates until it is turned off.
            int each=enabled||phone?1:0;
            touch(pad,0,MotionEvent.ACTION_DOWN,60,60);assertEquals(0,Recorder.effects.size());touch(pad,20,MotionEvent.ACTION_UP,60,60);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));assertEquals("tap",each,Recorder.effects.size());
            touch(pad,1000,MotionEvent.ACTION_DOWN,60,60);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500));assertEquals("hold",2*each,Recorder.effects.size());
            touch(pad,2500,MotionEvent.ACTION_UP,60,60);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));assertEquals("lift",2*each,Recorder.effects.size());
            assertEquals("the pad adds none of its own",-1,shadowOf(pad).lastHapticFeedbackPerformed());
            assertTrue("a tap and a drag still click",sink.buttons.size()>=4);
        }
    }
    @Test public void modifiersSymbolsAndAccessibleKeyClicksHaveSingleFeedback(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink(),true);described(p,"Show or hide hotkeys").performClick();Recorder.effects.clear();View keyboard=find(p,android.widget.ScrollView.class);labeled(keyboard,"Ctrl").performClick();labeled(p,"w").performClick();assertEquals(2,Recorder.effects.size());
            labeled(p,"!#").performClick();labeled(p,"!").performClick();assertEquals(4,Recorder.effects.size());tap(labeled(p,"!"));assertEquals(5,Recorder.effects.size());
        }
    }
    @Test public void disabledInputHapticsKeepInputsWorking(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink,false);tap(labeled(p,"w"));p.setMode(DesktopControlsPanel.Mode.TRACKPAD);layout(p);tap(hotkey(p,13));tap(labeled(p,"Left click"));swipe(p);assertTrue(Recorder.effects.isEmpty());assertFalse(sink.held.isEmpty());assertFalse(sink.buttons.isEmpty());
            Recorder.fail=true;ThorBindings b=ThorBindings.load(c.get());b.haptics=true;b.save(c.get());p.reloadConfiguration();tap(labeled(p,"w"));assertEquals(4,sink.held.size());
        }
    }
    @Test public void settingsPreviewCancelApplyAndProfileNavigationPreservePreferences(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink(),false);p.showCustomization();((CheckBox)labeled(p,"Vibrate on input")).setChecked(true);((SeekBar)described(p,"Vibration strength")).setProgress(80);labeled(p,"Test vibration").performClick();assertEquals(204,amplitude(Recorder.effects.size()-1));
            labeled(p,"Cancel").performClick();assertFalse(ThorBindings.load(c.get()).haptics);assertEquals(50,ThorBindings.load(c.get()).hapticIntensity);
            p.showCustomization();((CheckBox)labeled(p,"Vibrate on input")).setChecked(true);((SeekBar)described(p,"Vibration strength")).setProgress(75);labeled(p,"Hotkey profiles").performClick();labeled(p,"Done").performClick();
            assertTrue(((CheckBox)labeled(p,"Vibrate on input")).isChecked());assertEquals(75,((SeekBar)described(p,"Vibration strength")).getProgress());labeled(p,"Apply").performClick();assertTrue(ThorBindings.load(c.get()).haptics);assertEquals(75,ThorBindings.load(c.get()).hapticIntensity);
        }
    }
    @Test public void oldSettingsGetOffByDefaultAndIntensityIsClamped(){
        Context c=RuntimeEnvironment.getApplication();PreferenceManager.getDefaultSharedPreferences(c).edit().putString(ThorBindings.PREF,"{\"hapticIntensity\":999}").apply();ThorBindings b=ThorBindings.load(c);assertFalse(b.haptics);assertEquals(100,b.hapticIntensity);
        b.haptics=true;b.hapticIntensity=-20;b.save(c);b=ThorBindings.load(c);assertTrue(b.haptics);assertEquals(0,b.hapticIntensity);
    }
}
