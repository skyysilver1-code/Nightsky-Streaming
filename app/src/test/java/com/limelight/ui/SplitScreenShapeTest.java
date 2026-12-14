package com.limelight.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SplitScreenShapeTest {
    @Test
    public void areaIsWhatTheContentLeavesAbovePanelGapAndNavigation() {
        // 1000 x 2000, panel 35 % = 700, gap 10, navigation 40: 2000 - 700 - 10 - 40 - 40 (bar) = 1210
        assertArrayEquals(new int[] {1000, 1210}, SplitScreenShape.videoArea(1000, 2000, 0, 0, 0, 40, 35, 10, 40));
    }

    @Test
    public void nothingLeftIsNull() {
        assertNull(SplitScreenShape.videoArea(1000, 400, 0, 0, 0, 0, 50, 10, 200));
    }

    @Test
    public void launchSizeKeepsTheAreaShapeAtTheLongSide() {
        assertArrayEquals(new int[] {1440, 1920}, SplitScreenShape.launchSize(1080, 1440, 1920));
        assertArrayEquals(new int[] {1424, 1920}, SplitScreenShape.launchSize(1070, 1443, 1920));
    }

    @Test
    public void launchSizeRejectsEmptyInput() {
        assertNull(SplitScreenShape.launchSize(0, 1440, 1920));
        assertNull(SplitScreenShape.launchSize(1080, 1440, 0));
    }
}
