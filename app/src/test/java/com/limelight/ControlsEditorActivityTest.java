package com.limelight;

import android.app.Application;
import android.content.Context;
import android.preference.PreferenceManager;
import android.view.View;
import android.view.ViewGroup;

import com.limelight.peanuts.TouchControls;
import com.limelight.ui.DesktopControlsPanel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

/** Nightsky: the controls panel opens without a PC, under a black screen, with the size it has in a stream. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w400dp-h880dp-port-mdpi",
        shadows = PcViewLifecycleTest.NoNativeMoonBridge.class, instrumentedPackages = "com.limelight.nvstream.jni")
public class ControlsEditorActivityTest {
    private static <T extends View> T find(View v, Class<T> type) {
        if (type.isInstance(v)) return type.cast(v);
        if (v instanceof ViewGroup group) for (int i = 0; i < group.getChildCount(); i++) {
            T found = find(group.getChildAt(i), type);
            if (found != null) return found;
        }
        return null;
    }

    private static void idle() { Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); }

    @Test
    public void thePanelShowsUnderABlankScreenAndItsGamepadCanBeEditedWithNoPc() {
        Context context = RuntimeEnvironment.getApplication();
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putBoolean("thor_controls_gamepad", true).putBoolean("thor_controls_wheel", true).commit();
        try (var c = Robolectric.buildActivity(ControlsEditorActivity.class, ControlsEditorActivity.intent(context, null)).setup()) {
            idle();
            View content = c.get().findViewById(android.R.id.content);
            DesktopControlsPanel panel = find(content, DesktopControlsPanel.class);
            assertNotNull("the controls panel", panel);
            View holder = (View) panel.getParent();
            assertEquals(ControlsEditorActivity.panelHeight(content.getHeight(), 35), holder.getLayoutParams().height);
            TouchControls wheel = find(panel, TouchControls.class);
            assertNotNull(wheel);
            assertTrue(wheel.isWheel());
            panel.gamepad(true, true);
            idle();
            assertTrue("its layout editor opens", wheel.isEditing());
            c.pause().stop();
            assertNull("closed with the screen", find(content, DesktopControlsPanel.class));
            assertFalse("an open editor is closed, and saved, with it", wheel.isEditing());
            c.start().resume();
            idle();
            assertNotNull("back with it", find(content, DesktopControlsPanel.class));
        }
    }

    @Test
    public void onlyGamesWithALayoutOfTheirOwnAreOffered() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        String pc = "11111111-2222-3333-4444-555555555555";
        com.limelight.nvstream.http.ComputerDetails details = new com.limelight.nvstream.http.ComputerDetails();
        details.uuid = pc;
        details.name = "Rubylight";
        var db = new com.limelight.computers.ComputerDatabaseManager(context);
        try { db.updateComputer(details); } finally { db.close(); }
        try (java.io.OutputStream out = com.limelight.utils.CacheHelper.openCacheFileForOutput(context.getCacheDir(), "applist", pc)) {
            out.write(("<root status_code=\"200\"><App><AppTitle>Steam</AppTitle><ID>7</ID></App>"
                    + "<App><AppTitle>Desktop</AppTitle><ID>42</ID></App></root>").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        assertTrue(ControlsEditorGames.withOwnLayout(context).isEmpty());
        String id = GameThorControls.gamepadGameId(pc, null, 42);
        context.getSharedPreferences("peanuts_touch_controls_wheel", Context.MODE_PRIVATE).edit().putString("layout@" + id, "{}").commit();
        var games = ControlsEditorGames.withOwnLayout(context);
        assertEquals(1, games.size());
        assertEquals("Desktop", games.get(0).name());
        assertEquals(id, games.get(0).id());
    }

    /** Home starts a game without its UUID, the PC's list with it: one game, one set of layouts. */
    @Test
    public void aGameKeepsItsLayoutHoweverItIsStarted() {
        java.util.Set<String> none = java.util.Set.of();
        String fromList = GameThorControls.gamepadGameId(none, "pc", "uuid", "uuid", 42);
        assertEquals(fromList, GameThorControls.gamepadGameId(none, "pc", "", "uuid", 42));
        String old = GameThorControls.gamepadGameId("pc", null, 42);
        assertEquals("what an earlier build kept by number is found", old,
                GameThorControls.gamepadGameId(java.util.Set.of(old), "pc", "uuid", "uuid", 42));
        assertEquals(old, GameThorControls.gamepadGameId(none, "pc", "", null, 42));
    }
}
