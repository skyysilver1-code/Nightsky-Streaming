package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.LinearLayout;

import com.limelight.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;

/** Nightsky: Remote Input's keyboard on the top screen, opened from the bottom screen's keyboard button. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorRemoteKeyboardTest {
    static class RemoteSink extends Sink {
        boolean onTop = true;
        int toggles, changes;
        public boolean keyboardOnOtherScreen() { return onTop; }
        public void toggleOtherScreenKeyboard() { toggles++; }
        public void otherScreenKeyboardChanged() { changes++; }
    }

    private static void layout(View v) {
        v.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 640, 480);
    }

    @Test
    public void theKeyboardButtonOpensTheTopScreenKeyboardAndTheTrackpadStays() {
        try (ActivityController<UiNavigationTest.Screen> c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Context theme = new ContextThemeWrapper(c.get(), R.style.Theme_Nightjar_ThorControls);
            RemoteSink sink = new RemoteSink();
            DesktopControlsPanel p = new DesktopControlsPanel(theme, sink, () -> { }, () -> { }, true);
            c.get().setContentView(p);
            p.setMode(DesktopControlsPanel.Mode.TRACKPAD);
            layout(p);
            View keyboard = described(p, "PC keyboard");
            assertTrue(keyboard == null || !keyboard.isShown());

            described(p, c.get().getString(R.string.thor_toggle_keyboard)).performClick();
            layout(p);
            assertEquals(1, sink.toggles);
            View stillHidden = described(p, "PC keyboard");
            assertTrue("the bottom screen keeps its trackpad", stillHidden == null || !stillHidden.isShown());
            assertEquals(DesktopControlsPanel.Mode.TRACKPAD, p.getMode());

            described(p, c.get().getString(R.string.thor_extended_keys)).performClick();
            assertEquals("Fn changes the top keyboard", 1, sink.changes);

            // Outside Remote Input the button works as before.
            sink.onTop = false;
            described(p, c.get().getString(R.string.thor_toggle_keyboard)).performClick();
            layout(p);
            assertEquals(1, sink.toggles);
            assertTrue(described(p, "PC keyboard").isShown());
        }
    }

    @Test
    public void theKeyboardOnlyLayoutHasNoToolbarOrTrackpadAndSendsKeys() {
        try (ActivityController<UiNavigationTest.Screen> c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Context theme = new ContextThemeWrapper(c.get(), R.style.Theme_Nightjar_ThorControls);
            RemoteSink sink = new RemoteSink();
            LinearLayout keyboard = DesktopControlsPanel.keyboardOnly(theme, sink);
            c.get().setContentView(keyboard);
            layout(keyboard);
            assertNotNull(described(keyboard, "PC keyboard"));
            assertTrue(described(keyboard, "PC keyboard").isShown());
            assertNull(described(keyboard, "Bottom toolbar"));
            assertNull(find(keyboard, DesktopTrackpad.class));
            View q = labeled(keyboard, "q");
            assertNotNull(q);
            q.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 0, android.view.MotionEvent.ACTION_DOWN, 5, 5, 0));
            q.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 10, android.view.MotionEvent.ACTION_UP, 5, 5, 0));
            assertFalse("keys go through the shared sink", sink.held.isEmpty() && sink.keys.isEmpty());
        }
    }
}
