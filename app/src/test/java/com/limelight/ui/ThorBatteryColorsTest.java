package com.limelight.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ThorBatteryColorsTest {
    @Test public void batteryFillUsesTheThresholdsAndChargingTakesPrecedence() {
        int fallback = 0xffeeeeee;
        assertEquals(fallback, ThorStatusView.fillColor(true, 21, false, fallback));
        assertEquals(0xffff9c42, ThorStatusView.fillColor(true, 20, false, fallback));
        assertEquals(0xffff9c42, ThorStatusView.fillColor(true, 11, false, fallback));
        assertEquals(0xffff605c, ThorStatusView.fillColor(true, 10, false, fallback));
        assertEquals(0xffff605c, ThorStatusView.fillColor(true, 0, false, fallback));
        assertEquals(0xff54d482, ThorStatusView.fillColor(true, 5, true, fallback));
        assertEquals(fallback, ThorStatusView.fillColor(false, 5, true, fallback));
        assertEquals(fallback, ThorStatusView.fillColor(true, -1, false, fallback));
    }
}
