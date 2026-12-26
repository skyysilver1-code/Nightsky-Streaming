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

    // Wheel mode: a wheel at the left, the brake (LT) and gas (RT) pedals at the right, in a square view
    private static PadInput wheel() {
        PadInput p = new PadInput();
        p.layout(100, 100, 0, 0, 0, 0);
        p.wheelLock = (float) Math.toRadians(180);   // 90 degrees each way
        p.setLayout(new float[] {
                PadInput.NXT_WHEEL, 0, 0, 0.30f, 0.50f, 0.25f,
                PadInput.NXT_PEDAL, 0, 0, 0.70f, 0.60f, 0.08f,
                PadInput.NXT_PEDAL, 0, 1, 0.90f, 0.60f, 0.08f,
        });
        return p;
    }

    @Test
    public void theWheelTurnsWithTheFingerAroundItsCentreAndCentresWhenLetGo() {
        PadInput p = wheel();
        p.event(PadInput.AM_DOWN, 0, 0.30f, 0.30f, 0);   // the top of the rim
        assertEquals(0f, p.sx[0], 1e-4f);
        p.event(PadInput.AM_MOVE, 0, 0.30f + 0.2f * (float) Math.sin(Math.toRadians(45)), 0.50f - 0.2f * (float) Math.cos(Math.toRadians(45)), 0);
        assertEquals("45 of 90 degrees right: half right", 0.5f, p.sx[0], 1e-3f);
        assertEquals("steering only", 0f, p.sy[0], 0f);
        p.event(PadInput.AM_MOVE, 0, 0.50f, 0.50f, 0);   // a quarter turn: full lock
        assertEquals(1f, p.sx[0], 1e-3f);
        p.event(PadInput.AM_MOVE, 0, 0.30f, 0.70f, 0);   // on past the lock: stays at full
        assertEquals(1f, p.sx[0], 1e-3f);
        p.event(PadInput.AM_MOVE, 0, 0.50f, 0.50f, 0);   // back a quarter: from the lock, not from where the finger went, so the middle
        assertEquals(0f, p.sx[0], 1e-3f);
        p.event(PadInput.AM_MOVE, 0, 0.30f, 0.30f, 0);   // and on round to the top: a quarter left, full lock left
        assertEquals(-1f, p.sx[0], 1e-3f);
        p.event(PadInput.AM_UP, 0, 0.30f, 0.30f, 0);
        assertEquals(0f, p.wheelTurn, 0f);
        assertEquals(0f, p.sx[0], 0f);
    }

    @Test
    public void aRealWheelIsSteeredEvenlyAndOnlyTheStickMakesUpForTheGamesDeadzone() {
        PadInput p = wheel();
        p.wheelStart = 0.24f;
        p.event(PadInput.AM_DOWN, 0, 0.30f, 0.30f, 0);
        p.event(PadInput.AM_MOVE, 0, 0.30f + 0.2f * (float) Math.sin(Math.toRadians(45)), 0.50f - 0.2f * (float) Math.cos(Math.toRadians(45)), 0);
        assertEquals(0.5f, p.steering, 1e-3f);
        assertEquals(0.24f + 0.76f / 2, p.sx[0], 1e-3f);
        p.event(PadInput.AM_UP, 0, 0.30f, 0.30f, 0);
        assertEquals(0f, p.steering, 0f);
    }

    @Test
    public void aLargerLockTurnsLessForTheSameTurnOfTheFinger() {
        PadInput p = wheel();
        p.wheelLock = (float) Math.toRadians(360);
        p.event(PadInput.AM_DOWN, 0, 0.30f, 0.30f, 0);
        p.event(PadInput.AM_MOVE, 0, 0.50f, 0.50f, 0);   // a quarter turn of 180 each way
        assertEquals(0.5f, p.sx[0], 1e-3f);
        p.event(PadInput.AM_MOVE, 0, 0.30f, 0.70f, 0);   // anticlockwise the other way round: left
        p.event(PadInput.AM_MOVE, 0, 0.10f, 0.50f, 0);
        p.event(PadInput.AM_MOVE, 0, 0.30f, 0.30f, 0);   // back at the top, a full turn later: on the lock
        assertEquals(1f, p.sx[0], 1e-3f);
    }

    @Test
    public void aPedalIsWhereTheFingerIsOnItAndOffWhenItLifts() {
        PadInput p = wheel();
        float travel = 0.08f * PadInput.PEDAL_TRAVEL, top = 0.60f - travel, bottom = 0.60f + travel;
        p.event(PadInput.AM_DOWN, 0, 0.90f, 0.60f, 0);   // gas, half way
        assertEquals(0.5f, p.pedal[1], 1e-3f);
        assertEquals(0f, p.pedal[0], 0f);
        p.event(PadInput.AM_MOVE, 0, 0.90f, top, 0);
        assertEquals(1f, p.pedal[1], 0f);
        p.event(PadInput.AM_MOVE, 0, 0.98f, top - 0.2f, 0);   // off its top and side: still the gas, full
        assertEquals(1f, p.pedal[1], 0f);
        p.event(PadInput.AM_POINTER_DOWN, 1, 0.70f, bottom, 0);   // the brake, on the cap where it rests: off
        assertEquals(0f, p.pedal[0], 0f);
        p.event(PadInput.AM_MOVE, 1, 0.70f, 0.60f + travel / 2, 0);   // a quarter up
        assertEquals(0.25f, p.pedal[0], 0.01f);
        p.event(PadInput.AM_POINTER_UP, 0, 0.98f, top, 0);
        assertEquals(0f, p.pedal[1], 0f);
        assertTrue(p.pedal[0] > 0);
        p.event(PadInput.AM_CANCEL, 0, 0, 0, 0);
        assertEquals(0f, p.pedal[0], 0f);
    }

    @Test
    public void resetOnTheWheelPagePutsTheWheelPagesOwnDefaultsBack() {
        for (boolean landscape : new boolean[] {false, true}) {
            var start = com.limelight.peanuts.touch.Defaults.wheel(landscape);
            var editor = new com.limelight.peanuts.touch.EditorModel(start, false);
            editor.wheel = true;
            int w = editor.index("stick_l");
            float size = editor.get(w).size;
            assertTrue(size > 1.2f);
            editor.get(w).size = 0.7f; editor.get(w).x = 0.9f;
            editor.reset(w, landscape);
            assertEquals(size, editor.get(w).size, 0f);
            editor.get(w).x = 0.9f;
            editor.resetAll(landscape);
            assertEquals(start.get(w).x, editor.get(editor.index("stick_l")).x, 0f);
            assertEquals(size, editor.get(editor.index("stick_l")).size, 0f);
        }
    }

    @Test
    public void theGridIsCentredSoTheMiddleAndMirroredPlacesAreOnIt() {
        var editor = new com.limelight.peanuts.touch.EditorModel(com.limelight.peanuts.touch.Defaults.wheel(false), true);
        int i = editor.index("stick_l"), w = 1271, h = 1003;   // neither a whole number of grid steps
        float g = 56;
        editor.moveTo(i, 0.51f, 0.49f, w, h, g);
        assertEquals(0.5f, editor.get(i).x, 1e-5f);
        assertEquals(0.5f, editor.get(i).y, 1e-5f);
        for (float x = 0.05f; x < 0.5f; x += 0.07f) {
            editor.moveTo(i, x, x, w, h, g);
            float left = editor.get(i).x, top = editor.get(i).y;
            assertEquals(0, Math.IEEEremainder((left - 0.5) * w, g), 0.01);
            editor.moveTo(i, 1 - x, 1 - x, w, h, g);
            assertEquals(1 - left, editor.get(i).x, 1e-5f);
            assertEquals(1 - top, editor.get(i).y, 1e-5f);
        }
        editor.grid = false;
        editor.moveTo(i, 0.51f, 0.49f, w, h, g);
        assertEquals(0.51f, editor.get(i).x, 1e-5f);
    }

    @Test
    public void aTallShoulderIsPressedAllOverItsShapeAndARoundButtonOnlyInItsCircle() {
        PadInput p = new PadInput();
        p.layout(1000, 1000, 0, 0, 0, 0);
        long lb = 1L << 6;
        p.setLayout(new float[] {PadInput.NXT_BUTTON, lb, 1.24f, 0.2f, 0.2f, 0.1f, PadInput.NXT_BUTTON, PadInput.BTN_A, 0, 0.7f, 0.2f, 0.1f});
        p.event(PadInput.AM_DOWN, 0, 0.29f, 0.31f, 0);   // its bottom right corner
        assertEquals(lb, p.buttons());
        p.event(PadInput.AM_UP, 0, 0.29f, 0.31f, 0);
        p.event(PadInput.AM_DOWN, 0, 0.2f, 0.34f, 0);   // under it
        assertEquals(0, p.buttons());
        p.event(PadInput.AM_UP, 0, 0.2f, 0.34f, 0);
        p.event(PadInput.AM_DOWN, 0, 0.79f, 0.29f, 0);   // a round button's corner
        assertEquals(0, p.buttons());
    }

    @Test
    public void aFixedStickStaysWhereItIsUntilTheFingerMoves() {
        PadInput p = pad();
        p.event(PadInput.AM_DOWN, 0, 0.15f, 0.5f - 0.15f, 0);   // its top
        assertEquals("a tap does not tilt it", 0f, p.sy[0], 0f);
        assertEquals(0f, p.sx[0], 0f);
        p.event(PadInput.AM_MOVE, 0, 0.15f, 0.5f - 0.15f - 0.08f, 0);   // half its way up from there
        assertEquals(0.5f, p.sy[0], 1e-3f);
        p.event(PadInput.AM_MOVE, 0, 0.15f, 0.5f - 0.15f + 0.08f, 0);   // down past where it came down, still above the centre
        assertEquals(-0.5f, p.sy[0], 1e-3f);
        p.event(PadInput.AM_UP, 0, 0.15f, 0.5f, 0);
        assertEquals(0f, p.sy[0], 0f);
    }

    @Test
    public void aLargerInputRadiusNeedsALongerSlideForTheSameTilt() {
        PadInput p = pad();
        p.stickRange[0] = 2;   // twice as far
        p.event(PadInput.AM_DOWN, 0, 0.15f, 0.5f, 0);
        p.event(PadInput.AM_MOVE, 0, 0.15f, 0.5f - 0.08f, 0);   // half way at 100 % (aFixedStickStays...)
        assertEquals(0.25f, p.sy[0], 1e-3f);
        p.event(PadInput.AM_MOVE, 0, 0.15f, 0.5f - 0.32f, 0);   // off the stick, still its finger
        assertEquals(1f, p.sy[0], 1e-3f);
    }

    @Test
    public void aSticksDeadzoneCanBeNoneOrLarger() {
        PadInput p = pad();   // full tilt is 0.16 of the height away
        float[][] at = {{0.1f, 0.05f, 0}, {0.1f, 0.2f, 0.2f}, {0f, 0.05f, 0.05f}, {0f, 1f, 1f}, {0.4f, 0.35f, 0}, {0.4f, 0.7f, 0.55f}, {0.4f, 1f, 1f}};   // deadzone, slide, tilt
        for (float[] a : at) {
            p.stickDead[0] = a[0];
            p.event(PadInput.AM_DOWN, 0, 0.15f, 0.5f, 0);
            assertEquals("no tilt without a slide", 0f, p.sy[0], 0f);
            p.event(PadInput.AM_MOVE, 0, 0.15f, 0.5f - 0.16f * a[1], 0);
            assertEquals(a[0] + " at " + a[1], a[2], p.sy[0], 1e-3f);
            p.event(PadInput.AM_UP, 0, 0.15f, 0.5f, 0);
        }
    }

    @Test
    public void theWheelsDeadzoneCanBeNoneAndAGamesOwnCanBeMadeUpFor() {
        assertEquals(0.01f, PadInput.steer(0.01f, 0, 0), 1e-6f);
        assertEquals(0f, PadInput.steer(0, 0, 0.25f), 0f);   // straight stays straight
        assertEquals(0.2575f, PadInput.steer(0.01f, 0, 0.25f), 1e-6f);
        assertEquals(-0.2575f, PadInput.steer(-0.01f, 0, 0.25f), 1e-6f);
        assertEquals(0f, PadInput.steer(0.2f, 0.2f, 0.25f), 0f);
        assertEquals(0.5f, PadInput.steer(0.6f, 0.2f, 0), 1e-6f);
        for (float dead : new float[] {0, 0.3f}) for (float start : new float[] {0, 0.3f}) assertEquals(-1f, PadInput.steer(-1, dead, start), 1e-6f);
    }
}
