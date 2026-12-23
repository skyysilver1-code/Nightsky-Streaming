package com.limelight.peanuts;

import android.app.Application;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

/** Nightsky: the input radius sliders in the gamepad's settings, one a stick, shared by the gamepad and the wheel page. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class StickRangeTest {
    private static SeekBar slider(TouchControls view, Context context, String name) {
        LinearLayout box = new LinearLayout(context);
        view.settingsRows(context, box, () -> { });
        for (int i = 0; i < box.getChildCount(); i++) {
            View v = box.getChildAt(i);
            if (v instanceof SeekBar bar && name.equals(String.valueOf(v.getContentDescription()))) return bar;
        }
        return null;
    }

    @Test
    public void eachStickHasItsOwnSliderAndItIsKept() {
        try (var c = Robolectric.buildActivity(android.app.Activity.class).setup()) {
            Context context = c.get();
            TouchControls pad = TouchControls.forPanel(context, (b, lt, rt, lx, ly, rx, ry) -> { }, null, false);
            assertEquals(100, pad.stickRange(0));
            SeekBar left = slider(pad, context, "Left stick input radius"), right = slider(pad, context, "Right stick input radius");
            assertNotNull(left);
            assertNotNull(right);
            right.setProgress(right.getMax());
            assertEquals(TouchControls.STICK_RANGE_MAX, pad.stickRange(1));
            assertEquals("the other one stays", 100, pad.stickRange(0));

            TouchControls wheel = TouchControls.forPanel(context, (b, lt, rt, lx, ly, rx, ry) -> { }, null, true);
            assertNull("the wheel page has no left stick", slider(wheel, context, "Left stick input radius"));
            SeekBar same = slider(wheel, context, "Right stick input radius");
            assertEquals(same.getMax(), same.getProgress());
        }
    }
}
