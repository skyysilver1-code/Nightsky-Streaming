package com.limelight.binding.video;

import org.junit.Test;
import static org.junit.Assert.*;

public class TrackpadStatisticsPolicyTest {
    @Test public void trackpadCollectsWhileMainOverlayIsHidden() {
        assertTrue(MediaCodecDecoderRenderer.statisticsNeeded(false, true));
        assertTrue(MediaCodecDecoderRenderer.statisticsNeeded(true, false));
        assertTrue(MediaCodecDecoderRenderer.statisticsNeeded(true, true));
        assertFalse(MediaCodecDecoderRenderer.statisticsNeeded(false, false));
    }
}
