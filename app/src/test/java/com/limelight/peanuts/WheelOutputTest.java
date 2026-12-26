package com.limelight.peanuts;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

/** Nightsky: the wheel page is a USB steering wheel while the PC has one, and a gamepad's stick and triggers otherwise. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class WheelOutputTest {
    private static final class Pc implements TouchControls.Sink {
        boolean hasWheel, asked;
        short stick; byte gas;
        float steering, wheelGas;
        @Override public void pad(int buttons, byte lt, byte rt, short lx, short ly, short rx, short ry) { stick = lx; gas = rt; }
        @Override public void wheelMode(boolean usb) { asked = usb; }
        @Override public boolean wheel(float steering, float gas, float brake) {
            if (!hasWheel) return false;
            this.steering = steering; wheelGas = gas;
            return true;
        }
    }

    /** As the finger's turn and press leave them, then sent */
    private static void drive(TouchControls page, float steering, float gas) {
        PadInput nat = ReflectionHelpers.getField(page, "nat");
        nat.steering = steering; nat.sx[0] = PadInput.steer(steering, 0, nat.wheelStart); nat.pedal[1] = gas;
        ReflectionHelpers.callInstanceMethod(page, "publish");
    }

    private static TouchControls open(Activity c, Pc pc) {
        TouchControls page = TouchControls.forPanel(c, pc, null, true);
        c.setContentView(page);
        page.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, 640, 400);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        return page;
    }

    @Test
    public void theWheelGoesToTheUsbWheelOnlyWhenChosenAndThere() {
        try (var c = Robolectric.buildActivity(Activity.class).setup()) {
            Pc pc = new Pc();
            pc.hasWheel = true;
            TouchControls page = open(c.get(), pc);
            assertFalse("a gamepad unless chosen", pc.asked);
            drive(page, 0.5f, 1);
            assertEquals(PadInput.axis(0.24f + 0.76f / 2), pc.stick, 2);
            assertEquals((byte) 0xFF, pc.gas);
            assertEquals(0f, pc.steering, 0f);

            Prefs.open(c.get(), "touch_controls_wheel").edit().putBoolean("wheel_usb", true).commit();
            pc = new Pc();
            page = open(c.get(), pc);
            assertTrue(pc.asked);
            drive(page, 0.5f, 1);
            assertTrue("the gamepad steers until the PC has the wheel", pc.stick > 0);
            pc.hasWheel = true;
            drive(page, 0.6f, 1);
            assertEquals(0.6f, pc.steering, 0f);
            assertEquals(1f, pc.wheelGas, 0f);
            assertEquals("and lets go once it has", 0, pc.stick);
            assertEquals(0, pc.gas);
            page.release();
            assertEquals(0f, pc.steering, 0f);
            assertEquals(0f, pc.wheelGas, 0f);
        }
    }
}
