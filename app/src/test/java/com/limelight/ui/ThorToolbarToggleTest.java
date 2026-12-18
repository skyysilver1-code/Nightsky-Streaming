package com.limelight.ui;

import android.app.Application;
import android.graphics.Bitmap;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static com.limelight.ui.ThorControlsPanelTest.described;
import static org.junit.Assert.*;

/** Nightsky: the keyboard toolbar's toggles (123, scroll pad) switch without lighting up. */
@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThorToolbarToggleTest {
    @Test
    public void numberPadAndScrollPadTogglesAreNotHighlightedWhenOn() {
        try (var c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            DesktopControlsPanel p = Thor019Test.panel(c.get(), new Thor019Test.Inputs());
            Thor019Test.layout(p, 640, 480);
            for (String name : new String[] {"Number pad", "Show or hide the scroll pad"}) {
                View off = described(p, name);
                assertNotNull(name, off);
                Bitmap before = draw(off);
                off.performClick();
                Thor019Test.layout(p, 640, 480);
                View on = described(p, name);
                assertNotNull(name, on);
                assertFalse(name + " is not marked selected", on.isSelected());
                assertEquals(name + " says it is on", "On", String.valueOf(androidx.core.view.ViewCompat.getStateDescription(on)));
                Bitmap after = draw(on);
                assertTrue(name + " looks the same on as off", before.sameAs(after));
                before.recycle();
                after.recycle();
            }
            assertTrue(ThorBindings.load(c.get()).padScroll);
        }
    }

    private static Bitmap draw(View v) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, v.getWidth()), Math.max(1, v.getHeight()), Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(b));
        return b;
    }
}
