package com.limelight.ui;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.view.LayoutInflater;
import android.widget.FrameLayout;

import android.widget.TextView;
import com.limelight.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;

@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class, shadows = com.limelight.PcViewLifecycleTest.NoNativeMoonBridge.class,
        instrumentedPackages = "com.limelight.nvstream.jni")
public class PcListFooterTest {
    @Test
    public void discoveryShowsAnAnimatedRingBesidePlainStatusText() {
        try (var controller = Robolectric.buildActivity(MotionTest.Screen.class).setup().visible()) {
            Activity activity = controller.get();
            FrameLayout host = new FrameLayout(activity);
            View root = LayoutInflater.from(activity).inflate(R.layout.activity_pc_view, host, false);
            View popup = root.findViewById(R.id.pc_discovery_popup);
            TextView status = root.findViewById(R.id.pc_discovery_status);
            var spinner = (com.google.android.material.progressindicator.CircularProgressIndicator)
                    root.findViewById(R.id.pc_discovery_spinner);
            assertNull(popup.getBackground());
            assertTrue(spinner.isIndeterminate());
            assertTrue(spinner.getIndicatorSize() > 0);
            assertNull(status.getBackground());
            assertFalse(status.isClickable());
            assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, status.getAccessibilityLiveRegion());
        }
    }
}
