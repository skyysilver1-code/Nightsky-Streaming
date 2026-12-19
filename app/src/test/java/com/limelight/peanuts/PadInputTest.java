package com.limelight.peanuts;

import com.limelight.nvstream.input.ControllerPacket;

import org.junit.Test;

import static org.junit.Assert.*;

/** Nightsky: Peanuts' touch mapping (input_map.c's nxin_touch) as ported to Java, and its Xbox output. */
public class PadInputTest {
    // A 2:1 view: a left stick, a D-pad, and A (right) / B (bottom) face buttons side by side
    private static PadInput pad() {
        PadInput p = new PadInput();
        p.layout(200, 100, 0, 0, 0, 0);   // no game picture: a touch on no control goes nowhere
        p.setLayout(new float[] {
                PadInput.NXT_STICK, 0, 0, 0.15f, 0.5f, 0.2f,
                PadInput.NXT_DPAD, PadInput.BTN_UP | PadInput.BTN_DOWN | PadInput.BTN_LEFT | PadInput.BTN_RIGHT, 0, 0.45f, 0.5f, 0.15f,
                PadInput.NXT_BUTTON, PadInput.BTN_A, 0, 0.90f, 0.5f, 0.08f,
                PadInput.NXT_BUTTON, PadInput.BTN_B, 0, 0.80f, 0.5f, 0.08f,
        });
        return p;
    }

    @Test
    public void aFingerOnAButtonPressesItUntilItLifts() {
        PadInput p = pad();
        assertEquals(1, p.event(PadInput.AM_DOWN, 0, 0.90f, 0.5f, 0) & 1);
        assertEquals(PadInput.BTN_A, p.buttons());
        p.event(PadInput.AM_UP, 0, 0.90f, 0.5f, 0);
        assertEquals(0, p.buttons());
    }

    @Test
    public void betweenTwoFaceButtonsBothArePressed() {
        PadInput p = pad();
        p.event(PadInput.AM_DOWN, 0, 0.85f, 0.5f, 0);   // the middle of A and B
        assertEquals(PadInput.BTN_A | PadInput.BTN_B, p.buttons());
    }

    @Test
    public void aFingerSlidesFromButtonToButton() {
        PadInput p = pad();
        p.event(PadInput.AM_DOWN, 0, 0.90f, 0.5f, 0);
        p.event(PadInput.AM_MOVE, 0, 0.785f, 0.5f, 0);
        assertEquals(PadInput.BTN_B, p.buttons());
    }

    @Test
    public void theDpadPressesTheDirectionAndDiagonals() {
        PadInput p = pad();
        p.event(PadInput.AM_DOWN, 0, 0.45f, 0.40f, 0);   // above the centre
        assertEquals(PadInput.BTN_UP, p.buttons());
        p.event(PadInput.AM_MOVE, 0, 0.47f, 0.42f, 0);   // up and right
        assertEquals(PadInput.BTN_UP | PadInput.BTN_RIGHT, p.buttons());
    }

    @Test
    public void aStickTiltsWithItsFingerAndKeepsIt() {
        PadInput p = pad();
        p.event(PadInput.AM_DOWN, 0, 0.15f, 0.5f, 0);
        p.event(PadInput.AM_MOVE, 0, 0.15f + 0.2f * 0.8f / 2, 0.5f, 0);   // full tilt at 0.8 radii, as wide as high
        assertEquals(1f, p.sx[0], 1e-3f);
        assertEquals(0f, p.sy[0], 1e-3f);
        p.event(PadInput.AM_MOVE, 0, 0.15f, 0.5f - 0.2f * 0.8f, 0);   // up: y up
        assertEquals(1f, p.sy[0], 1e-3f);
        p.event(PadInput.AM_MOVE, 0, 0.90f, 0.5f, 0);   // over A: still the stick's
        assertEquals(0, p.buttons());
        p.event(PadInput.AM_UP, 0, 0.90f, 0.5f, 0);
        assertEquals(0f, p.sx[0], 0f);
    }

    @Test
    public void aTouchOnNoControlGoesNowhereAndCancelLetsGo() {
        PadInput p = pad();
        assertEquals(0, p.event(PadInput.AM_DOWN, 0, 0.62f, 0.05f, 0));
        p.event(PadInput.AM_POINTER_DOWN, 1, 0.90f, 0.5f, 0);
        assertEquals(PadInput.BTN_A, p.buttons());
        p.event(PadInput.AM_CANCEL, 0, 0, 0, 0);
        assertEquals(0, p.buttons());
    }

    @Test
    public void switchedOffLetsGoOfEveryFinger() {
        PadInput p = pad();
        p.event(PadInput.AM_DOWN, 0, 0.90f, 0.5f, 0);
        p.enable(false);
        assertEquals(0, p.buttons());
    }

    @Test
    public void theButtonsReachThePcAsAnXboxPadsByPlace() {
        // Peanuts' A is the right face button: Xbox B; its B the bottom one: Xbox A
        assertEquals(ControllerPacket.B_FLAG, PadInput.xboxFlags(PadInput.BTN_A));
        assertEquals(ControllerPacket.A_FLAG, PadInput.xboxFlags(PadInput.BTN_B));
        assertEquals(ControllerPacket.Y_FLAG, PadInput.xboxFlags(PadInput.BTN_X));
        assertEquals(ControllerPacket.X_FLAG, PadInput.xboxFlags(PadInput.BTN_Y));
        assertEquals(ControllerPacket.LB_FLAG | ControllerPacket.RB_FLAG, PadInput.xboxFlags(PadInput.BTN_L | PadInput.BTN_R));
        assertEquals(ControllerPacket.PLAY_FLAG | ControllerPacket.BACK_FLAG, PadInput.xboxFlags(PadInput.BTN_PLUS | PadInput.BTN_MINUS));
        assertEquals(ControllerPacket.LS_CLK_FLAG | ControllerPacket.RS_CLK_FLAG, PadInput.xboxFlags(PadInput.BTN_LS | PadInput.BTN_RS));
        assertEquals(0, PadInput.xboxFlags(PadInput.BTN_ZL | PadInput.BTN_ZR));   // the triggers go as triggers
        assertEquals(32767, PadInput.axis(1));
        assertEquals(-32767, PadInput.axis(-2));
    }

    @Test
    public void theLabelsFollowTheButtonStyle() {
        int before = com.limelight.peanuts.touch.ControlsDoc.style;
        try {
            com.limelight.peanuts.touch.ControlsDoc.style = com.limelight.peanuts.touch.ControlsDoc.XBOX;
            assertEquals("A", com.limelight.peanuts.touch.ControlsDoc.pressName("b"));   // the bottom button
            assertEquals("LT", com.limelight.peanuts.touch.ControlsDoc.pressName("zl"));
            assertEquals("View", com.limelight.peanuts.touch.ControlsDoc.pressWord("minus"));
            com.limelight.peanuts.touch.ControlsDoc.style = com.limelight.peanuts.touch.ControlsDoc.PLAYSTATION;
            assertEquals("✕", com.limelight.peanuts.touch.ControlsDoc.pressName("b"));
            assertEquals("Triangle", com.limelight.peanuts.touch.ControlsDoc.pressWord("x"));
            assertEquals("R2", com.limelight.peanuts.touch.ControlsDoc.pressName("zr"));
        } finally {
            com.limelight.peanuts.touch.ControlsDoc.style = before;
        }
    }
}
