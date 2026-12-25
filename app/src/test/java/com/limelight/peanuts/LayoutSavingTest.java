package com.limelight.peanuts;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.view.View;

import com.limelight.peanuts.touch.ControlsDoc;
import com.limelight.peanuts.touch.EditorModel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

/** Nightsky: a layout edited once is there the next time, in every game and at every height the panel takes, on both pages. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class LayoutSavingTest {
    private static final String GAME = "00000000000000AA", OTHER = "00000000000000BB";

    private static TouchControls open(Context context, String game, boolean wheel, int height) {
        TouchControls pad = TouchControls.forPanel(context, (b, lt, rt, lx, ly, rx, ry) -> { }, game, wheel);
        size(pad, height);
        return pad;
    }

    private static void size(TouchControls pad, int height) {
        pad.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        pad.layout(0, 0, 640, height);
    }

    /** The editor opened, the D-pad put at x, Done */
    private static void edit(TouchControls pad, float x) {
        pad.startEditLayout();
        EditorModel editor = ReflectionHelpers.getField(pad, "editor");
        editor.begin();
        editor.get(editor.index("dpad")).x = x;
        pad.endEditLayout();
    }

    private static float dpad(TouchControls pad) {
        List<ControlsDoc.Control> list = ReflectionHelpers.getField(pad, "list");
        for (ControlsDoc.Control c : list) if (c.id.equals("dpad")) return c.x;
        throw new AssertionError("no D-pad");
    }

    @Test
    public void anEditIsThereInEveryGameAndAtEveryPanelHeight() {
        try (var c = Robolectric.buildActivity(Activity.class).setup()) {
            for (boolean wheel : new boolean[] {false, true}) {
                edit(open(c.get(), GAME, wheel, 400), 0.41f);
                assertEquals(0.41f, dpad(open(c.get(), GAME, wheel, 400)), 0.001f);
                assertEquals("another game", 0.41f, dpad(open(c.get(), OTHER, wheel, 400)), 0.001f);
                assertEquals("without a game", 0.41f, dpad(open(c.get(), null, wheel, 400)), 0.001f);
                assertEquals("a lower panel", 0.41f, dpad(open(c.get(), GAME, wheel, 340)), 0.001f);
                // Edited at the other height: the first one must not bring the older layout back.
                edit(open(c.get(), GAME, wheel, 340), 0.47f);
                assertEquals(0.47f, dpad(open(c.get(), GAME, wheel, 400)), 0.001f);
            }
            edit(open(c.get(), GAME, true, 400), 0.52f);
            assertEquals("the pages stay apart", 0.47f, dpad(open(c.get(), GAME, false, 400)), 0.001f);
        }
    }

    @Test
    public void aLayoutAnEarlierBuildKeptForOneGameIsSharedAndANamedOneIsNot() {
        try (var c = Robolectric.buildActivity(Activity.class).setup()) {
            edit(open(c.get(), null, false, 400), 0.41f);
            var prefs = Prefs.open(c.get(), "touch_controls");
            String text = prefs.getString("layout", null);
            prefs.edit().remove("layout").putString("layout@" + GAME, text).commit();
            assertEquals(0.41f, dpad(open(c.get(), GAME, false, 400)), 0.001f);
            assertEquals("now in the others too", 0.41f, dpad(open(c.get(), OTHER, false, 400)), 0.001f);
            assertTrue(TouchControls.gamesWithLayout(c.get()).isEmpty());

            ControlsDoc named = ControlsDoc.read(text);
            named.name = "Racing";
            prefs.edit().remove("layout").putString("layout@" + GAME, named.write()).commit();
            edit(open(c.get(), GAME, false, 400), 0.55f);
            assertEquals("its own is edited", 0.55f, dpad(open(c.get(), GAME, false, 400)), 0.001f);
            assertNotEquals("and stays its own", 0.55f, dpad(open(c.get(), OTHER, false, 400)), 0.001f);
            assertEquals(Set.of(GAME), TouchControls.gamesWithLayout(c.get()));
        }
    }

    @Test
    public void aSizeStillInTheOpenBarIsKeptWhenThePanelCloses() {
        EditorModel editor = new EditorModel(com.limelight.peanuts.touch.Defaults.controls(true), false);
        assertFalse(editor.changed());
        editor.openBar(0);
        editor.setSize(0, 2f);
        assertTrue(editor.changed());
        editor.cancelBar();
        assertTrue("put back, which is kept too", editor.changed());
        assertEquals(1f, editor.get(0).size, 0f);
    }
}
