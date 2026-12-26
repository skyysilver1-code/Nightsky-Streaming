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
    public void theSecondSlowestRecentFramePlusItsGpuTimeAndAMargin() {
        long[] samples = {1_200_000L, 9_500_000L, 2_500_000L, 1_800_000L, 0, 0, 0, 0};
        assertEquals(2_500_000L + 700_000L + GlesUpscaler.PHASE_LEAD_MARGIN_NS, GlesUpscaler.phaseLead(samples, 700_000L));
        assertEquals("the order doesn't matter", 2_500_000L + GlesUpscaler.PHASE_LEAD_MARGIN_NS,
                GlesUpscaler.phaseLead(new long[] {2_500_000L, 1_200_000L, 9_500_000L}, 0));
        // No GPU time measured yet counts as none.
        assertEquals(2_500_000L + GlesUpscaler.PHASE_LEAD_MARGIN_NS, GlesUpscaler.phaseLead(samples, -1_000_000L));
    }

    @Test
    public void aLongerLeadCountsAtOnceAndAShorterOneOnlyWhenItIsClearlyShorter() {
        assertEquals(3_200_000L, GlesUpscaler.steadyLead(3_000_000L, 3_200_000L));
        assertEquals(3_200_000L, GlesUpscaler.steadyLead(3_200_000L, 3_000_000L));
        assertEquals(3_200_000L, GlesUpscaler.steadyLead(3_200_000L, 3_200_000L - GlesUpscaler.PHASE_LEAD_KEEP_NS));
        assertEquals(2_100_000L, GlesUpscaler.steadyLead(3_200_000L, 2_100_000L));
    }

    @Test
    public void waitingForAScreenBufferIsNoWork() {
        assertEquals("released, drawn, swapped", 2_300_000L, GlesUpscaler.leadSample(10_000_000L, 0, 12_000_000L, 12_300_000L));
        assertEquals("the swap waited for a buffer", 2_000_000L + GlesUpscaler.SWAP_COUNTS_NS,
                GlesUpscaler.leadSample(10_000_000L, 0, 12_000_000L, 20_000_000L));
        assertEquals("the one before it did", 1_300_000L,
                GlesUpscaler.leadSample(10_000_000L, 16_000_000L, 17_000_000L, 17_300_000L));
    }

    @Test
    public void theLeadStaysBetweenTwoAndEightMilliseconds() {
        assertEquals(GlesUpscaler.PHASE_LEAD_MIN_NS, GlesUpscaler.phaseLead(new long[] {100_000L}, 0));
        assertEquals(GlesUpscaler.PHASE_LEAD_MAX_NS, GlesUpscaler.phaseLead(new long[] {30_000_000L}, 0));
    }
}
