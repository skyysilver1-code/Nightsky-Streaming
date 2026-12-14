package com.limelight.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ScreenCurveTest {
    @Test public void aButtonClearOfTheCurveKeepsItsCorner() {
        assertEquals(0f, ScreenCurve.cornerRadius(100, 120, 5, 6), 0f);
        assertEquals(0f, ScreenCurve.cornerRadius(100, 5, 120, 6), 0f);
        assertEquals(0f, ScreenCurve.cornerRadius(0, 5, 5, 6), 0f);
    }

    @Test public void aCornerButtonCurvesConcentricallyWithTheScreen() {
        // Inset 10 from both edges of a 100 px curve: concentric radius 90.
        assertEquals(90f, ScreenCurve.cornerRadius(100, 10, 10, 6), .01f);
        // Unequal insets use their mean.
        assertEquals(80f, ScreenCurve.cornerRadius(100, 30, 10, 6), .01f);
    }

    @Test public void theCurveNeverGetsTighterThanTheMinimum() {
        assertEquals(6f, ScreenCurve.cornerRadius(100, 99, 99, 6), .01f);
    }
}
