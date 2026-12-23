package com.limelight.ui;

import android.app.Application;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import com.limelight.R;
import com.limelight.peanuts.TouchControls;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static com.limelight.ui.ThorControlsPanelTest.described;
import static org.junit.Assert.*;

/** Nightsky: the controls panel's on-screen gamepad (Peanuts Native's), switched on from the top bar. */
@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w640dp-h480dp-land-mdpi")
public class ThorGamepadPanelTest {
    static final class Pads extends Thor019Test.Inputs {
        final List<int[]> reports = new ArrayList<>();
        @Override public void gamepadPad(int buttons, byte lt, byte rt, short lx, short ly, short rx, short ry) {
            reports.add(new int[] {buttons, lt & 0xff, rt & 0xff, lx, ly, rx, ry});
        }
        @Override public String gamepadGame() { return "0123456789ABCDEF"; }
    }

    private static View startsWith(View v, String prefix) {
        CharSequence d = v.getContentDescription();
        if (d != null && d.toString().startsWith(prefix)) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View found = startsWith(((ViewGroup) v).getChildAt(i), prefix);
            if (found != null) return found;
        }
        return null;
    }

    private static void touch(View v, int action, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(now, now, action, x, y, 0);
        v.dispatchTouchEvent(e);
        e.recycle();
    }

    @Test
    public void theTopBarSwapsTheTrackpadForTheGamepadAndHidesTheMouseButtonsAndKeyboardButton() {
        try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Pads pads = new Pads();
            DesktopControlsPanel p = Thor019Test.panel(c.get(), pads);
            Thor019Test.layout(p, 640, 480);
            String keyboard = c.get().getString(R.string.thor_toggle_keyboard);
            assertNotNull("the keyboard button shows first", described(p, keyboard));
            assertNull(described(p, "Gamepad"));

            described(p, "Show or hide the gamepad").performClick();
            Thor019Test.layout(p, 640, 480);
            View pad = described(p, "Gamepad");
            assertTrue("the gamepad fills the panel", pad instanceof TouchControls);
            assertTrue(pad.getHeight() > 200);
            assertNull("no keyboard button", described(p, keyboard));
            assertNull("no mouse buttons", startsWith(p, "Bottom left button"));
            assertNull(startsWith(p, "Bottom right button"));
            assertNotNull("the top bar stays", described(p, "Show or hide the gamepad"));

            // A finger somewhere on the controls presses something, and lifting lets go of it
            boolean pressed = false;
            for (float y = 0.15f; y < 0.95f && !pressed; y += 0.05f)
                for (float x = 0.05f; x < 0.97f && !pressed; x += 0.03f) {
                    touch(pad, MotionEvent.ACTION_DOWN, x * pad.getWidth(), y * pad.getHeight());
                    int[] last = pads.reports.isEmpty() ? null : pads.reports.get(pads.reports.size() - 1);
                    pressed = last != null && (last[0] != 0 || last[1] != 0 || last[2] != 0);
                    touch(pad, MotionEvent.ACTION_UP, x * pad.getWidth(), y * pad.getHeight());
                }
            assertTrue("a touch pressed a button: " + pads.reports.size() + " reports", pressed);
            int[] last = pads.reports.get(pads.reports.size() - 1);
            assertArrayEquals("lifted: nothing held", new int[7], last);

            described(p, "Show or hide the gamepad").performClick();
            Thor019Test.layout(p, 640, 480);
            assertNull(described(p, "Gamepad"));
            assertNotNull("the keyboard button is back", described(p, keyboard));
        }
    }

    @Test
    public void theStreamMenuShowsTheGamepadAndOpensItsLayoutEditor() {
        try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            DesktopControlsPanel p = Thor019Test.panel(c.get(), new Pads());
            Thor019Test.layout(p, 640, 480);
            assertNull(described(p, "Gamepad"));
            p.gamepad(true, true);
            Thor019Test.layout(p, 640, 480);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            View pad = described(p, "Gamepad");
            assertTrue(pad instanceof TouchControls);
            assertTrue("Show gamepad remembers it", ThorControlsLayout.gamepadOn(c.get()));
            assertTrue("Edit gamepad layout opens the editor", ((TouchControls) pad).isEditing());
            p.gamepad(false, false);
            Thor019Test.layout(p, 640, 480);
            assertNull(described(p, "Gamepad"));
            assertFalse(ThorControlsLayout.gamepadOn(c.get()));
        }
    }

    private static void move(View v, int action, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(now, now, action, x, y, 0);
        v.dispatchTouchEvent(e);
        e.recycle();
    }

    @Test
    public void wheelModeIsAPageOfItsOwnWithASteeringWheelAndPedals() {
        try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Pads pads = new Pads();
            DesktopControlsPanel p = Thor019Test.panel(c.get(), pads);
            Thor019Test.layout(p, 640, 480);
            assertNull("no wheel button without the gamepad", described(p, "Wheel mode"));
            described(p, "Show or hide the gamepad").performClick();
            Thor019Test.layout(p, 640, 480);
            View gamepad = described(p, "Gamepad");
            assertNotNull(gamepad);

            described(p, "Wheel mode").performClick();
            Thor019Test.layout(p, 640, 480);
            View wheel = described(p, "Wheel");
            assertTrue(wheel instanceof TouchControls);
            assertTrue(((TouchControls) wheel).isWheel());
            assertNull("the gamepad page is put away", described(p, "Gamepad"));
            assertNotSame(gamepad, wheel);

            // The wheel: the left of the view (Defaults.wheel, landscape: at 0.215, 0.56); a finger on it turned a quarter right
            float cx = 0.215f * wheel.getWidth(), cy = 0.56f * wheel.getHeight(), d = 0.1f * wheel.getHeight();
            move(wheel, MotionEvent.ACTION_DOWN, cx, cy - d);
            for (int k = 1; k <= 9; k++) {
                double t = Math.toRadians(10 * k);
                move(wheel, MotionEvent.ACTION_MOVE, cx + (float) Math.sin(t) * d, cy - (float) Math.cos(t) * d);
            }
            int[] turned = pads.reports.get(pads.reports.size() - 1);
            assertEquals("a quarter turn right: full right at the 180 degree lock", 32767, turned[3]);
            assertEquals("steering only", 0, turned[4]);
            move(wheel, MotionEvent.ACTION_UP, cx + d, cy);
            assertEquals("let go: back to the middle", 0, pads.reports.get(pads.reports.size() - 1)[3]);

            // The gas pedal (RT): half way up it, about half; let go, nothing
            float gx = 0.905f * wheel.getWidth(), gy = 0.535f * wheel.getHeight();
            move(wheel, MotionEvent.ACTION_DOWN, gx, gy);
            int[] gas = pads.reports.get(pads.reports.size() - 1);
            assertTrue("the gas about half: " + gas[2], gas[2] > 90 && gas[2] < 170);
            assertEquals(0, gas[1]);
            // Its picture follows: each step of the finger draws the page anew, and so does letting go
            for (int k = 1; k <= 3; k++) {
                org.robolectric.Shadows.shadowOf(wheel).clearWasInvalidated();
                move(wheel, MotionEvent.ACTION_MOVE, gx, gy - 8 * k);
                assertTrue("the cap moves with the finger", org.robolectric.Shadows.shadowOf(wheel).wasInvalidated());
            }
            org.robolectric.Shadows.shadowOf(wheel).clearWasInvalidated();
            move(wheel, MotionEvent.ACTION_UP, gx, gy);
            assertEquals(0, pads.reports.get(pads.reports.size() - 1)[2]);
            assertTrue("the cap goes back", org.robolectric.Shadows.shadowOf(wheel).wasInvalidated());

            described(p, "Wheel mode").performClick();
            Thor019Test.layout(p, 640, 480);
            assertNotNull("back to the gamepad page", described(p, "Gamepad"));
            assertNull(described(p, "Wheel"));
        }
    }

    @Test
    public void aPedalWorksByItselfAllOverItEvenWithAHiddenRightStickThatTakesItsHalf() {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        for (String name : new String[] {"peanuts_touch_controls", "peanuts_touch_controls_wheel"})
            context.getSharedPreferences(name, android.content.Context.MODE_PRIVATE).edit().putString("stick_r", "hidden").commit();
        try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Pads pads = new Pads();
            DesktopControlsPanel p = Thor019Test.panel(c.get(), pads);
            Thor019Test.layout(p, 640, 480);
            described(p, "Show or hide the gamepad").performClick();
            Thor019Test.layout(p, 640, 480);
            described(p, "Wheel mode").performClick();
            Thor019Test.layout(p, 640, 480);
            View wheel = described(p, "Wheel");
            float gx = 0.905f * wheel.getWidth(), gy = 0.535f * wheel.getHeight() - 90;   // near its top; no finger on the wheel
            pads.reports.clear();
            move(wheel, MotionEvent.ACTION_DOWN, gx, gy);
            move(wheel, MotionEvent.ACTION_MOVE, gx, gy - 1);
            assertFalse("the gas is pressed", pads.reports.isEmpty());
            int[] gas = pads.reports.get(pads.reports.size() - 1);
            assertTrue("nearly full: " + gas[2], gas[2] > 200);
            assertEquals("the right stick keeps still", 0, gas[5] | gas[6]);
        }
    }
}
