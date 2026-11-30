package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.media.AudioManager;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.SeekBar;
import com.limelight.R;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowAudioManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import static org.robolectric.Shadows.shadowOf;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi",shadows=ThorSoundsTest.Recorder.class)
public class ThorSoundsTest {
    @Implements(AudioManager.class)
    public static class Recorder extends ShadowAudioManager {
        static final List<Float> volumes=new ArrayList<>();static int loads;static boolean fail;
        @Implementation protected void loadSoundEffects(){loads++;}
        @Implementation protected void playSoundEffect(int effect,float volume){if(fail)throw new IllegalStateException("Audio unavailable");assertEquals(AudioManager.FX_KEY_CLICK,effect);volumes.add(volume);}
    }
    @Before public void resetRecording(){Recorder.volumes.clear();Recorder.loads=0;Recorder.fail=false;}
    private DesktopControlsPanel panel(UiNavigationTest.Screen screen,Sink sink,boolean enabled){ThorBindings b=ThorBindings.load(screen);b.sounds=enabled;b.visible=true;b.save(screen);DesktopControlsPanel p=new DesktopControlsPanel(new ContextThemeWrapper(screen,R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);screen.setContentView(p);p.setMode(DesktopControlsPanel.Mode.COMBINED);layout(p);return p;}
    private void layout(View p){p.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(480,View.MeasureSpec.EXACTLY));p.layout(0,0,640,480);}
    private void tap(View v){touch(v,0,MotionEvent.ACTION_DOWN,10,10);touch(v,20,MotionEvent.ACTION_UP,10,10);}
    @Test public void volumeMuteAndLoadingAreIndependentOfHaptics(){
        ThorSounds s=new ThorSounds(RuntimeEnvironment.getApplication());s.play(false,100);s.play(true,0);assertTrue(Recorder.volumes.isEmpty());assertEquals(0,Recorder.loads);
        s.play(true,25);s.play(true,75);s.play(true,900);assertEquals(1,Recorder.loads);assertEquals(3,Recorder.volumes.size());assertTrue(Recorder.volumes.get(0)<Recorder.volumes.get(1));assertEquals(1f,Recorder.volumes.get(2),.00001f);
    }
    @Test public void keysHotkeysMouseAndEdgesHaveOneSoundWithoutHeldRepeats(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink(),true);View w=labeled(p,"w");assertFalse(w.isSoundEffectsEnabled());touch(w,0,MotionEvent.ACTION_DOWN,10,10);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200));touch(w,1210,MotionEvent.ACTION_UP,10,10);assertEquals(1,Recorder.volumes.size());
            p.setMode(DesktopControlsPanel.Mode.TRACKPAD);layout(p);ViewGroup grid=(ViewGroup)described(p,"Hotkey bar");tap(((ViewGroup)grid.getChildAt(1)).getChildAt(0));assertEquals(2,Recorder.volumes.size());tap(labeled(p,"Left click"));assertEquals(3,Recorder.volumes.size());tap(find(p,DesktopTrackpad.class));assertEquals(4,Recorder.volumes.size());
            touch(p,0,MotionEvent.ACTION_DOWN,638,80);touch(p,20,MotionEvent.ACTION_MOVE,570,80);touch(p,30,MotionEvent.ACTION_MOVE,500,80);touch(p,40,MotionEvent.ACTION_UP,500,80);assertEquals(5,Recorder.volumes.size());
        }
    }
    @Test public void settingsCancelAndApplyKeepSeparateSoundAndVibrationOptions(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            DesktopControlsPanel p=panel(c.get(),new Sink(),false);p.showCustomization();((CheckBox)labeled(p,"Click sounds")).setChecked(true);((SeekBar)described(p,"Click volume")).setProgress(80);labeled(p,"Test sound").performClick();assertEquals((float)Math.pow(10,-.4),Recorder.volumes.get(Recorder.volumes.size()-1),.00001f);labeled(p,"Cancel").performClick();assertFalse(ThorBindings.load(c.get()).sounds);
            p.showCustomization();((CheckBox)labeled(p,"Click sounds")).setChecked(true);((SeekBar)described(p,"Click volume")).setProgress(65);labeled(p,"Apply").performClick();ThorBindings b=ThorBindings.load(c.get());assertTrue(b.sounds);assertEquals(65,b.soundVolume);assertFalse(b.haptics);
        }
    }
    @Test public void playbackFailureDoesNotBlockKeyboardInputAndOldProfilesStayMuted(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            assertFalse(ThorBindings.load(c.get()).sounds);Sink sink=new Sink();DesktopControlsPanel p=panel(c.get(),sink,true);Recorder.fail=true;tap(labeled(p,"w"));assertEquals(2,sink.held.size());assertTrue(Recorder.volumes.isEmpty());
            PreferenceManager.getDefaultSharedPreferences(c.get()).edit().putString(ThorBindings.PREF,"{\"soundVolume\":999}").apply();assertEquals(100,ThorBindings.load(c.get()).soundVolume);
        }
    }
}
