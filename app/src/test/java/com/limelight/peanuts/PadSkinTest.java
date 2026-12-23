package com.limelight.peanuts;

import org.junit.Test;

import java.io.File;

import static org.junit.Assert.*;

/** Nightsky: the gamepad's themes (PadSkin, from BananaNative Enhanced): every picture they name is in the APK's assets. */
public class PadSkinTest {
    private static File asset(String path) { return new File("src/main/assets/" + path); }

    @Test
    public void everyPictureAThemeNamesIsInTheAssets() {
        java.util.List<String> all = PadSkin.all();
        assertTrue(all.size() > 60);
        for (String path : all) assertTrue(path, asset(path).isFile());
    }

    @Test
    public void theFaceButtonsFollowTheirPlaceAsOnAnXboxOrPlayStationPad() {
        // Peanuts' a is the right face button: Xbox B, PlayStation Circle; b the bottom one: Xbox A, Cross
        assertEquals("padskin/xbox/b.png", PadSkin.button(PadSkin.XBOX, "a", false));
        assertEquals("padskin/xbox/a_pressed.png", PadSkin.button(PadSkin.XBOX, "b", true));
        assertEquals("padskin/playstation/circle.png", PadSkin.button(PadSkin.PLAYSTATION, "a", false));
        assertEquals("padskin/playstation/cross.png", PadSkin.button(PadSkin.PLAYSTATION, "b", false));
        assertEquals("padskin/xbox_classic/back.png", PadSkin.button(PadSkin.XBOX_CLASSIC, "minus", false));
        assertEquals("padskin/switch2/zr.png", PadSkin.button(PadSkin.SWITCH2, "zr", false));
        assertNull("the default look draws its own", PadSkin.button(PadSkin.DEFAULT, "a", false));
        assertNull("a button of your own keeps the default look", PadSkin.button(PadSkin.XBOX, "extra1", false));
    }

    @Test
    public void switch2HasItsHomeAndCaptureAndTheOthersDrawThem() {
        assertEquals("padskin/switch2/home_pressed.png", PadSkin.icon(PadSkin.SWITCH2, true, true));
        assertEquals("padskin/switch2/capture.png", PadSkin.icon(PadSkin.SWITCH2, false, false));
        assertNull(PadSkin.icon(PadSkin.XBOX, true, false));
    }

    @Test
    public void theThemesHaveNamesAndAnUnknownOneIsTheDefault() {
        assertEquals(PadSkin.COUNT, PadSkin.NAMES.length);
        assertEquals("Switch 2 Graphite", PadSkin.NAMES[PadSkin.SWITCH2]);
        assertEquals(PadSkin.DEFAULT, PadSkin.style(99));
        assertEquals("padskin/dpad_full/up_left.png", PadSkin.dpadFull(true, false, false, true));
        assertEquals("padskin/dpad_full/neutral.png", PadSkin.dpadFull(true, false, true, false));
    }

    /** The shoulders' pictures are as high as wide (their first ones were half as high), pressed ones too */
    @Test
    public void theShouldersPicturesHaveTheirShape() throws Exception {
        for (int theme = 1; theme < PadSkin.COUNT; theme++) for (String key : new String[] {"l", "r", "zl", "zr"}) for (boolean held : new boolean[] {false, true}) {
            assertEquals(1f, PadSkin.aspect(theme, key), 0f);
            String path = PadSkin.button(theme, key, held);
            try (var in = new java.io.DataInputStream(new java.io.FileInputStream(asset(path)))) {
                in.skipBytes(16);   // PNG: signature, IHDR's length and name
                assertEquals(path, in.readInt(), in.readInt());
            }
        }
    }
}
