package com.limelight.binding.input.touch;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.SharedPreferences;
import android.view.KeyEvent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, application = Application.class)
public class FingerShortcutsTest {
    private static SharedPreferences prefs() {
        SharedPreferences prefs = RuntimeEnvironment.getApplication().getSharedPreferences("finger", 0);
        prefs.edit().clear().commit();
        return prefs;
    }

    @Test
    public void aSavedChordComesBackForItsSlotOnly() {
        SharedPreferences prefs = prefs();
        assertTrue(FingerShortcuts.save(prefs, FingerShortcuts.swipeSlot(3, FingerShortcuts.UP), "WIN + D"));
        assertTrue(FingerShortcuts.save(prefs, FingerShortcuts.tapSlot(4), "ALT + TAB"));
        FingerShortcuts shortcuts = FingerShortcuts.load(prefs);
        assertArrayEquals(new int[] {KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_D},
                shortcuts.swipe(3, FingerShortcuts.UP));
        assertNull(shortcuts.swipe(3, FingerShortcuts.DOWN));
        assertNull(shortcuts.swipe(4, FingerShortcuts.UP));
        assertEquals(KeyEvent.KEYCODE_TAB, shortcuts.tap(4)[1]);
        assertNull(shortcuts.tap(3));
        assertTrue(shortcuts.hasSwipes(3));
        assertFalse(shortcuts.hasSwipes(4));
        assertEquals("WIN + D", FingerShortcuts.chord(prefs, "swipe3_up"));
    }

    @Test
    public void clearingASlotAndBadChordsLeaveNothingBehind() {
        SharedPreferences prefs = prefs();
        assertTrue(FingerShortcuts.save(prefs, "swipe3_left", "CTRL + Z"));
        assertTrue(FingerShortcuts.save(prefs, "swipe3_left", null));
        assertFalse(FingerShortcuts.load(prefs).hasSwipes());
        assertFalse("a chord that does not parse is refused", FingerShortcuts.save(prefs, "swipe3_left", "NOT A KEY"));
        assertNull(FingerShortcuts.chord(prefs, "swipe3_left"));
        prefs.edit().putString(FingerShortcuts.PREF, "{broken").commit();
        assertFalse("a damaged value means no shortcuts", FingerShortcuts.load(prefs).hasSwipes());
    }

    @Test
    public void swipeDirectionNeedsDistanceAndAClearAxis() {
        assertEquals(-1, FingerShortcuts.direction(10, -30, 56));
        assertEquals(FingerShortcuts.UP, FingerShortcuts.direction(10, -90, 56));
        assertEquals(FingerShortcuts.DOWN, FingerShortcuts.direction(-20, 90, 56));
        assertEquals(FingerShortcuts.LEFT, FingerShortcuts.direction(-90, 30, 56));
        assertEquals(FingerShortcuts.RIGHT, FingerShortcuts.direction(90, -30, 56));
        assertEquals("a diagonal waits, then is given up", -1, FingerShortcuts.direction(70, 70, 56));
        assertEquals(-2, FingerShortcuts.direction(120, 120, 56));
    }
}
