package com.limelight.peanuts;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;

import com.limelight.peanuts.touch.ControlsDoc;
import com.limelight.peanuts.touch.Defaults;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSystemClock;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** Nightsky: the wheel page's Cruise holds the gas until the brake is touched or it is tapped again. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class CruiseTest {
    private static final class Pc implements TouchControls.Sink {
        int buttons, gas, brake; boolean cruising;
        @Override public void pad(int b, byte lt, byte rt, short lx, short ly, short rx, short ry) { buttons = b; brake = lt & 0xff; gas = rt & 0xff; }
        @Override public void cruising(boolean on) { cruising = on; }
    }

    private static TouchControls open(Context c, Pc pc) {
        TouchControls page = TouchControls.forPanel(c, pc, null, true);
        page.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, 640, 480);
        return page;
    }

    private static List<ControlsDoc.Control> list(TouchControls page) { return ReflectionHelpers.getField(page, "list"); }
    private static ControlsDoc.Control control(TouchControls page, String id) { for (ControlsDoc.Control c : list(page)) if (c.id.equals(id)) return c; return null; }

    /** Where a control is drawn, in pixels */
    private static float[] at(TouchControls page, String id) {
        int[] src = ReflectionHelpers.getField(page, "src");
        float[] cx = ReflectionHelpers.getField(page, "cx"), cy = ReflectionHelpers.getField(page, "cy");
        int n = ReflectionHelpers.getField(page, "n");
        for (int i = 0; i < n; i++) if (list(page).get(src[i]).id.equals(id)) return new float[] {cx[i], cy[i]};
        return null;
    }

    private static void touch(TouchControls page, int action, float[] p) {
        long t = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(t, t, action, p[0], p[1], 0);
        page.onTouchEvent(e);
        e.recycle();
    }
    private static void tap(TouchControls page, String id) { touch(page, MotionEvent.ACTION_DOWN, at(page, id)); touch(page, MotionEvent.ACTION_UP, at(page, id)); }

    @Test
    public void theGasStaysAsTheThumbLeftItUntilTheBrakeOrAnotherTap() {
        try (var c = Robolectric.buildActivity(Activity.class).setup()) {
            Pc pc = new Pc();
            TouchControls page = open(c.get(), pc);
            tap(page, "zr");
            assertEquals("without cruise the gas goes with the finger", 0, pc.gas);
            tap(page, "cruise");   // the same thumb, a moment later
            assertTrue(pc.cruising);
            assertEquals(128, pc.gas, 4);
            assertEquals("no button goes to the PC", 0, pc.buttons);
            tap(page, "a");
            assertEquals("other buttons leave it", 128, pc.gas, 4);
            tap(page, "zl");
            assertEquals("the brake ends it", 0, pc.gas);
            assertFalse(pc.cruising);

            ShadowSystemClock.advanceBy(Duration.ofSeconds(10));
            tap(page, "cruise");
            assertTrue(pc.cruising);
            assertEquals("no gas lately: it waits for the pedal", 0, pc.gas);
            tap(page, "zr");
            assertEquals(128, pc.gas, 4);
            tap(page, "cruise");
            assertEquals("tapped again: off", 0, pc.gas);

            tap(page, "zr"); tap(page, "cruise");
            page.cruiseOff();
            assertEquals("a controller's brake", 0, pc.gas);
            tap(page, "zr"); tap(page, "cruise");
            page.release();
            assertEquals("the page closes", 0, pc.gas);
            assertFalse(pc.cruising);
        }
    }

    @Test
    public void aLayoutFromBeforeGetsItOnAFreeSpot() {
        List<ControlsDoc.Control> old = new ArrayList<>();
        for (ControlsDoc.Control k : Defaults.wheel(true)) if (!k.id.equals("cruise")) old.add(k);
        ControlsDoc.Control free = Defaults.withCruise(old, 640, 480, 1, PadInput.PEDAL_H).get(old.size());
        assertEquals("the default's place", 0.78f, free.x, 0f);
        for (ControlsDoc.Control k : old) if (k.id.equals("r")) { k.x = 0.78f; k.y = 0.09f; }   // the player has LB there
        List<ControlsDoc.Control> now = Defaults.withCruise(old, 640, 480, 1, PadInput.PEDAL_H);
        ControlsDoc.Control moved = now.get(old.size());
        float[][] at = ControlsDoc.place(now, 640, 480, 1, false);
        int j = old.size();
        for (int i = 0; i < j; i++) if (at[2][i] > 0) assertTrue(now.get(i).id + " is clear of " + moved.x + " " + moved.y,
                Math.hypot(at[0][i] - at[0][j], at[1][i] - at[1][j]) >= at[2][i] + at[2][j] - 0.5f);
        assertSame("one is enough", now, Defaults.withCruise(now, 640, 480, 1, PadInput.PEDAL_H));
        ControlsDoc d = new ControlsDoc();
        d.screens.put("16x12", now);
        assertEquals("kept and read", now.get(j).x, ControlsDoc.read(d.write()).screens.get("16x12").get(j).x, 1e-4f);
    }

    @Test
    public void theSettingsSwitchTakesItAwayAndKeepsThat() {
        try (var c = Robolectric.buildActivity(Activity.class).setup()) {
            Pc pc = new Pc();
            TouchControls page = open(c.get(), pc);
            assertNotNull(at(page, "cruise"));
            box(page, c.get(), "Cruise button").setChecked(false);
            assertNull(at(page, "cruise"));
            TouchControls again = open(c.get(), pc);
            assertNull(at(again, "cruise"));
            assertFalse(box(again, c.get(), "Cruise button").isChecked());
            box(again, c.get(), "Cruise button").setChecked(true);
            assertNotNull(at(again, "cruise"));
            assertTrue(box(page, c.get(), "Wheel and pedal haptics").isChecked());
            box(page, c.get(), "Wheel and pedal haptics").setChecked(false);
            assertFalse(box(open(c.get(), pc), c.get(), "Wheel and pedal haptics").isChecked());
            assertNull("the gamepad has neither", box(TouchControls.forPanel(c.get(), pc, null, false), c.get(), "Cruise button"));
        }
    }

    /** What the motor is told follows the sliders and the switch: how long a pulse is, since not every motor has strengths */
    @Test
    public void theHapticsSettingsChangeWhatTheMotorPlays() {
        try (var c = Robolectric.buildActivity(Activity.class).setup()) {
            TouchControls page = open(c.get(), new Pc());
            LinearLayout rows = new LinearLayout(c.get());
            page.settingsRows(c.get(), rows, () -> { });
            android.widget.SeekBar strength = null;
            for (int i = 0; i < rows.getChildCount(); i++) if (rows.getChildAt(i) instanceof android.widget.SeekBar b && "Wheel vibration".contentEquals(String.valueOf(b.getContentDescription()))) strength = b;
            assertNotNull(strength);
            strength.setProgress(10);
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1));
            long weak = turn(c.get(), page);
            strength.setProgress(100);
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1));
            long strong = turn(c.get(), page);
            assertTrue(weak + " and " + strong, weak > 0 && strong >= weak * 1.5);
            assertTrue(WheelMotor.level(1f) >= 2 * WheelMotor.level(0.3f));
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1));
            box(page, c.get(), "Wheel and pedal haptics").setChecked(false);
            org.robolectric.shadows.ShadowVibrator v = vibrator(c.get());
            org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);
            assertFalse(v.isVibrating());
            turn(c.get(), page);
            assertFalse("off", v.isVibrating());
        }
    }

    private static org.robolectric.shadows.ShadowVibrator vibrator(Context c) { return org.robolectric.Shadows.shadowOf((android.os.Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE)); }

    /** A few degrees of the wheel; the length of the last pulse */
    private static long turn(Context c, TouchControls page) {
        float[] mid = at(page, "stick_l");
        float r = 60;
        touch(page, MotionEvent.ACTION_DOWN, new float[] {mid[0], mid[1] - r});
        double a = Math.toRadians(5);
        touch(page, MotionEvent.ACTION_MOVE, new float[] {mid[0] + r * (float) Math.sin(a), mid[1] - r * (float) Math.cos(a)});
        long ms = vibrator(c).getMilliseconds();
        ShadowSystemClock.advanceBy(Duration.ofSeconds(1));
        touch(page, MotionEvent.ACTION_UP, new float[] {mid[0], mid[1] - r});
        return ms;
    }

    private static CheckBox box(TouchControls page, Context c, String name) {
        LinearLayout rows = new LinearLayout(c);
        page.settingsRows(c, rows, () -> { });
        for (int i = 0; i < rows.getChildCount(); i++) if (rows.getChildAt(i) instanceof CheckBox b && name.contentEquals(b.getText())) return b;
        return null;
    }
}
