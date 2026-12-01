package com.limelight.ui;

import android.app.Application;
import android.view.MotionEvent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, application = Application.class)
public class ThorTrackpadStatisticsTest {
    @Test public void overlayNeverConsumesTrackpadTouch() {
        ThorTrackpadStatistics view = new ThorTrackpadStatistics(
                RuntimeEnvironment.getApplication(), () -> "120 FPS", enabled -> {});
        MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 10, 10, 0);
        try {
            assertFalse(view.dispatchTouchEvent(down));
            assertFalse(view.isFocusable());
        } finally {
            down.recycle();
        }
    }

    @Test public void collectionFollowsVisibleActiveView() {
        java.util.List<Boolean> requests = new java.util.ArrayList<>();
        try (org.robolectric.android.controller.ActivityController<UiNavigationTest.Screen> controller =
                     org.robolectric.Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            ThorTrackpadStatistics view = new ThorTrackpadStatistics(controller.get(),
                    () -> "120 FPS", requests::add);
            controller.get().setContentView(view);
            view.active(true);
            assertEquals(Boolean.TRUE, requests.get(requests.size() - 1));
            assertEquals("120 FPS", view.getText().toString());
            view.active(false);
            assertEquals(Boolean.FALSE, requests.get(requests.size() - 1));
            view.active(true);
            controller.get().setContentView(new android.widget.FrameLayout(controller.get()));
            assertEquals(Boolean.FALSE, requests.get(requests.size() - 1));
        }
    }

    @Test public void optionalStatisticsPreferenceSurvivesReload() {
        Application context = RuntimeEnvironment.getApplication();
        ThorBindings bindings = ThorBindings.load(context);
        assertFalse(bindings.trackpadStatistics);
        bindings.trackpadStatistics = true;
        bindings.save(context);
        assertTrue(ThorBindings.load(context).trackpadStatistics);
        bindings.trackpadStatistics = false;
        bindings.save(context);
        assertFalse(ThorBindings.load(context).trackpadStatistics);
    }
}
