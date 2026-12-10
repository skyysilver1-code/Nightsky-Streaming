package com.limelight.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.preference.PreferenceManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The bottom screen's Classic theme: Nightjar 7.3.1's obsidian panels and ruby accent, drawn flat like the glass themes. */
@RunWith(RobolectricTestRunner.class)
public class ThorClassicThemeTest {
    private static Context context() {
        Context context = RuntimeEnvironment.getApplication();
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear().commit();
        return context;
    }

    @Test
    public void classicIsAStorableFlatTheme() {
        Context context = context();
        ThorTheme.saveMode(context, ThorTheme.CLASSIC);
        assertEquals(ThorTheme.CLASSIC, ThorTheme.mode(context));
        assertTrue(ThorTheme.classic(context));
        assertTrue(ThorTheme.flatGlass(context));
        assertFalse(ThorTheme.raised(context));
        assertFalse(ThorTheme.glass(context));
    }

    @Test
    public void classicUsesTheObsidianAndRubyPalette() {
        Context context = context();
        ThorTheme.saveMode(context, ThorTheme.CLASSIC);
        assertEquals(0xff090a0d, ThorTheme.background(context));
        assertEquals(0xff111319, ThorTheme.surface(context));
        assertEquals(0xfff5f7fa, ThorTheme.text(context));
        assertEquals(0xffce1e49, ThorTheme.accent(context));
    }

    @Test
    public void aModeBeyondClassicFallsBackToTheDefault() {
        Context context = context();
        PreferenceManager.getDefaultSharedPreferences(context).edit().putInt(ThorTheme.MODE_PREF, ThorTheme.CLASSIC + 1).commit();
        assertEquals(0, ThorTheme.mode(context));
    }

    @Test
    public void otherThemesAreNotClassic() {
        Context context = context();
        for (int mode : new int[] {0, 1, 2, 4, 5, ThorTheme.GLASS, ThorTheme.STEALTH_DARKER, ThorTheme.STUDIO_GLASS}) {
            ThorTheme.saveMode(context, mode);
            assertFalse("mode " + mode, ThorTheme.classic(context));
        }
    }

    @Test
    public void classicPadsAndKeysAreNotTheGlassOnes() {
        Context context = context();
        ThorTheme.saveMode(context, ThorTheme.CLASSIC);
        android.graphics.drawable.GradientDrawable pad = ThorButtonShape.glassTrackpad(context);
        assertFalse(pad instanceof ThorButtonShape.GlassRim);
        assertEquals(0xff14171e, pad.getColors()[0]);
        assertFalse(ThorButtonShape.glassScrollPad(context) instanceof ThorButtonShape.GlassRim);
        android.graphics.drawable.GradientDrawable key = ThorButtonShape.drawable(context,
                ThorTheme.surface(context), ThorTheme.line(context));
        assertEquals(0xff1a1d26, key.getColors()[0]);
        android.graphics.drawable.GradientDrawable primary = ThorButtonShape.drawable(context,
                ThorTheme.RUBY, ThorTheme.RUBY_HI);
        assertEquals(ThorTheme.RUBY, primary.getColor().getDefaultColor());
    }
}
