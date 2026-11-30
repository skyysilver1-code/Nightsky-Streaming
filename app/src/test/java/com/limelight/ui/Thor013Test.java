package com.limelight.ui;

import android.app.Application;
import android.view.View;
import android.widget.TextView;
import android.view.ContextThemeWrapper;
import com.limelight.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static com.limelight.ui.ThorControlsPanelTest.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
public class Thor013Test {
    @Test public void latencyLabelUsesMillisecondsAndUnavailableDataDoesNotBecomeZero(){
        assertEquals("120 FPS · 10 ms", new ThorStreamStats(120, 60, 10).text());
        assertEquals("60 FPS · 15 ms", new ThorStreamStats(-1, 60, 14.5f).text());
        assertEquals("— FPS · — ms", ThorStreamStats.UNKNOWN.text());
        assertEquals("— FPS · — ms", new ThorStreamStats(-1, 0, -1).text());
    }
    @Test public void performanceMatchesClockAndTheExistingThemeChoiceBecomesDeepBlue(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            android.preference.PreferenceManager.getDefaultSharedPreferences(c.get()).edit().putBoolean(ThorTheme.PREF,true).apply();ThorBindings bindings=new ThorBindings();bindings.performance=true;bindings.save(c.get());DesktopControlsPanel panel=new DesktopControlsPanel(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),new Sink(),()->{},()->{},true);c.get().setContentView(panel);
            ThorPerformanceView stats=(ThorPerformanceView)find(panel,ThorPerformanceView.class);ThorStatusView status=(ThorStatusView)find(panel,ThorStatusView.class);TextView clock=(TextView)status.getChildAt(1);assertEquals(clock.getCurrentTextColor(),stats.getCurrentTextColor());assertEquals(0xff838d99,stats.getCurrentTextColor());assertEquals(0xff02050b,ThorTheme.background(c.get()));assertEquals(0xff0b1422,ThorTheme.surface(c.get()));
        }
    }
}
