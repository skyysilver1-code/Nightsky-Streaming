package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.BatteryManager;
import android.os.Looper;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class ThorBatteryStatusTest {
    @Test public void batteryUpdatesOnBroadcastAndPicksUpCurrentStateAfterReattachment() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            FrameLayout host = new FrameLayout(activity);
            activity.setContentView(host);
            publishBatteryState(activity, 20, false);

            ThorStatusView status = new ThorStatusView(activity, false, false, true);
            host.addView(status);
            assertEquals("Battery 20%", status.getChildAt(0).getContentDescription());

            publishBatteryState(activity, 10, false);
            assertEquals("Battery 10%", status.getChildAt(0).getContentDescription());
            publishBatteryState(activity, 10, true);
            assertEquals("Battery 10%, charging", status.getChildAt(0).getContentDescription());

            host.removeView(status);
            publishBatteryState(activity, 40, false);
            assertEquals("Battery 10%, charging", status.getChildAt(0).getContentDescription());
            host.addView(status);
            assertEquals("Battery 40%", status.getChildAt(0).getContentDescription());
        }
    }

    @SuppressWarnings("deprecation")
    private static void publishBatteryState(Activity activity, int level, boolean charging) {
        Intent state = new Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, level)
                .putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(BatteryManager.EXTRA_STATUS, charging
                        ? BatteryManager.BATTERY_STATUS_CHARGING : BatteryManager.BATTERY_STATUS_DISCHARGING);
        activity.sendStickyBroadcast(state);
        shadowOf(Looper.getMainLooper()).idle();
    }
}
