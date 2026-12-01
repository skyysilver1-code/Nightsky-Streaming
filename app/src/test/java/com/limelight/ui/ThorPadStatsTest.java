package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;

import com.limelight.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.time.Duration;

import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Nightsky: the stream stats inside the AYN Thor trackpad, in normal and fullscreen layouts. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorPadStatsTest {
    static class StatsSink extends Sink {
        Boolean wanted;
        public CharSequence padStatsText() { return "1920x1080 · HEVC · 60.00 FPS\nNetwork RTT: 3 ms"; }
        public void padStatsWanted(boolean value) { wanted = value; }
    }

    private static Context theme(Context c) { return new ContextThemeWrapper(c, R.style.Theme_Nightjar_ThorControls); }

    private static void layout(View v) {
        v.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 640, 480);
    }

    private static ThorPadStatsView stats(View v) {
        if (v instanceof ThorPadStatsView found) return found;
        if (v instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                ThorPadStatsView found = stats(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void settle() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100)); }

    @Test
    public void statsShowOnTheTrackpadAndInFullscreenAndHideUnderTheKeyboard() {
        try (ActivityController<UiNavigationTest.Screen> c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            StatsSink sink = new StatsSink();
            DesktopControlsPanel p = new DesktopControlsPanel(theme(c.get()), sink, () -> { }, () -> { }, true);
            c.get().setContentView(p);
            p.setMode(DesktopControlsPanel.Mode.TRACKPAD);
            p.setConnectionActive(true);
            layout(p);
            assertNull("off by default", stats(p));

            p.showCustomization();
            ((CheckBox) labeled(p, "Show stream stats on the trackpad")).setChecked(true);
            labeled(p, "Apply").performClick();
            layout(p);
            settle();
            assertTrue(ThorBindings.load(c.get()).padStats);
            ThorPadStatsView shown = stats(p);
            assertNotNull(shown);
            assertEquals(View.VISIBLE, shown.getVisibility());
            assertTrue(shown.getText().toString().contains("Network RTT"));
            assertEquals(Boolean.TRUE, sink.wanted);
            assertFalse("touches go to the trackpad", shown.isClickable());

            described(p, c.get().getString(R.string.thor_toggle_keyboard)).performClick();
            layout(p);
            ThorPadStatsView hidden = stats(p);
            assertTrue("the keyboard covers the trackpad", hidden == null || !hidden.isShown());
            assertEquals(Boolean.FALSE, sink.wanted);

            described(p, "Enter fullscreen").performClick();
            layout(p);
            settle();
            ThorPadStatsView fullscreen = stats(p);
            assertNotNull(fullscreen);
            assertEquals(View.VISIBLE, fullscreen.getVisibility());
            assertEquals(Boolean.TRUE, sink.wanted);

            p.setConnectionActive(false);
            assertEquals(Boolean.FALSE, sink.wanted);
        }
    }
}
