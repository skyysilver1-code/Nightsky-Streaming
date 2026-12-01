package com.limelight.binding.video;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** Nightsky: the lead CAS and Luma add to a frame's decode before the host's phase lock counts it ready. */
public class GlesPhaseLeadTest {
    @Test
    public void noSampleYetUsesTheFloor() {
        assertEquals(GlesUpscaler.PHASE_LEAD_MIN_NS, GlesUpscaler.phaseLead(new long[8], 0));
    }

    @Test
    public void theSlowestRecentFramePlusItsGpuTimeAndAMargin() {
        long[] samples = {1_200_000L, 2_500_000L, 1_800_000L, 0, 0, 0, 0, 0};
        assertEquals(2_500_000L + 700_000L + GlesUpscaler.PHASE_LEAD_MARGIN_NS, GlesUpscaler.phaseLead(samples, 700_000L));
        // No GPU time measured yet (-1 ms from the policy) counts as none.
        assertEquals(2_500_000L + GlesUpscaler.PHASE_LEAD_MARGIN_NS, GlesUpscaler.phaseLead(samples, -1_000_000L));
    }

    @Test
    public void theLeadStaysBetweenTwoAndEightMilliseconds() {
        assertEquals(GlesUpscaler.PHASE_LEAD_MIN_NS, GlesUpscaler.phaseLead(new long[] {100_000L}, 0));
        assertEquals(GlesUpscaler.PHASE_LEAD_MAX_NS, GlesUpscaler.phaseLead(new long[] {30_000_000L}, 0));
    }
}
