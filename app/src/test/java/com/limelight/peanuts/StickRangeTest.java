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
            assertEquals(10, slider(pad, context, "Left stick deadzone").getProgress());
            slider(pad, context, "Right stick deadzone").setProgress(0);
            assertEquals("kept, for the wheel page too", 0, slider(wheel, context, "Right stick deadzone").getProgress());
            assertNull(slider(pad, context, "Wheel center deadzone"));
            assertEquals(0, slider(wheel, context, "Wheel center deadzone").getProgress());
            slider(wheel, context, "Cancel the game's deadzone").setProgress(25);
            assertEquals(25, slider(wheel, context, "Cancel the game's deadzone").getProgress());
            SeekBar same = slider(wheel, context, "Right stick input radius");
            assertEquals(same.getMax(), same.getProgress());
        }
    }

    /** Where the drawn knob is: the brightest pixels' middle on the line up from the stick's centre, the held knob being white */
    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void theKnobGoesAsFarAsTheInputRadiusSays() {
        assertTrue(ControlsPainter.knobTravel(true, 100, 1) > 0);
        for (boolean pictures : new boolean[] {false, true}) {
            float usual = ControlsPainter.knobTravel(pictures, 100, 1);
            assertEquals("as much further as the finger goes", usual + 2 * 80, ControlsPainter.knobTravel(pictures, 100, 3), 0.01f);
            assertEquals(usual / 2, ControlsPainter.knobTravel(pictures, 100, 0.5f), 0.01f);
        }
        assertEquals("kept in the view", 52, ControlsPainter.inside(-40, 52, 1000), 0f);
        assertEquals(948, ControlsPainter.inside(1200, 52, 1000), 0f);
        assertEquals(300, ControlsPainter.inside(300, 52, 1000), 0f);

        ControlsPainter painter = new ControlsPainter(1);
        painter.opacity = 1;
        int[] top = new int[2];
        for (int k = 0; k < 2; k++) {
            var bitmap = android.graphics.Bitmap.createBitmap(800, 800, android.graphics.Bitmap.Config.ARGB_8888);
            var canvas = new android.graphics.Canvas(bitmap);
            canvas.drawColor(0xFF000000);
            painter.stick(canvas, "stick_l", 400, 600, 100, 0, 1, com.limelight.peanuts.touch.Colors.NONE, k == 0 ? 1 : 3, 800, 800);
            int bright = 0, sum = 0;
            for (int y = 0; y < 800; y++) if ((bitmap.getPixel(400, y) & 0xFF) > 170) { bright++; sum += y; }
            assertTrue("a knob is drawn", bright > 40);
            top[k] = sum / bright;
        }
        assertEquals("above the stick's middle, by about the usual 50", 550, top[0], 20);   // the knob is lit from above: its bright part's middle is a little higher
        assertEquals("as much further as the finger goes", 160, top[0] - top[1], 3);
    }
}
