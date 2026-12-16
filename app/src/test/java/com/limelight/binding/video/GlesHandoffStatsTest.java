package com.limelight.binding.video;

import org.junit.Test;
import static org.junit.Assert.*;

public class GlesHandoffStatsTest {
    private static void decode(FrameLatencyStats stats,int index,long pts,long base){
        stats.onFrameReceived(base);
        stats.onDecoderInput((int)pts,pts,base,base,base+1_000_000,(char)0);
        stats.onDecoderQueued(pts,base+1_000_000);
        stats.onDecoderOutput(index,pts,base+4_000_000);
    }
    @Test public void finalGlSwapAddsDisplayWaitAndClientLatencyWithoutClaimingScanout(){
        FrameLatencyStats stats=new FrameLatencyStats();decode(stats,0,17,1_000_000);
        long pts=stats.onOutputToPresenter(0,6_000_000);
        assertEquals(17,pts);assertEquals(0,stats.summarize()[2][0],0);
        assertEquals(-1, stats.averageMs(FrameLatencyStats.CLIENT_STAGE), 0);
        stats.onPresenterHandedOff(pts,9_000_000,0);
        assertEquals("the capture clock hears of a sharpened frame too",9_000_000,stats.lastCaptureSubmitNs);
        assertEquals(stats.summarize()[FrameLatencyStats.CLIENT_STAGE][1],
                stats.averageMs(FrameLatencyStats.CLIENT_STAGE), 0.0001);
        assertArrayEquals(new double[]{1,4,4,4},stats.summarize()[2],0);
        assertArrayEquals(new double[]{1,8,8,8},stats.summarize()[3],0);
        assertEquals(0,stats.summarize()[FrameLatencyStats.SCREEN_STAGE][0],0);
        assertEquals(-1,stats.getFrameRates(10_000_000)[FrameLatencyStats.PRESENTED_STAGE],0);
        stats.onPresenterHandedOff(pts,10_000_000,0);
        assertEquals("late duplicate must not count twice",1,stats.summarize()[2][0],0);
    }
    @Test public void coalescingOverflowAndCloseNeverCountUnpresentedFrames(){
        FrameLatencyStats stats=new FrameLatencyStats();
        UpscalingFrameQueue queue=new UpscalingFrameQueue(stats::onFrameReplaced);
        long token=0;
        for(int i=1;i<=70;i++){
            long base=i*1_000_000L;decode(stats,0,i,base);
            token=queue.release(base+5_000_000,0,stats.onOutputToPresenter(0,base+5_000_000));
        }
        long[] frame=new long[4];assertTrue(queue.consume(token,frame));assertEquals(70,frame[3]);assertEquals(69,frame[2]);
        stats.onPresenterHandedOff(frame[3],80_000_000,0);
        assertEquals(1,stats.summarize()[2][0],0);
        for(int i=1;i<70;i++)stats.onPresenterHandedOff(i,81_000_000,0);
        assertEquals(1,stats.summarize()[2][0],0);
        decode(stats,0,100,90_000_000);queue.release(95_000_000,0,stats.onOutputToPresenter(0,95_000_000));queue.clear();
        stats.onPresenterHandedOff(100,100_000_000,0);assertEquals(1,stats.summarize()[2][0],0);
    }
    @Test public void plannedPresentationUsesTheSameBoundAsTheDirectPath(){
        FrameLatencyStats stats=new FrameLatencyStats();decode(stats,0,1,1_000_000);
        stats.onOutputToPresenter(0,6_000_000);stats.onPresenterHandedOff(1,8_000_000,12_000_000);
        assertEquals(7,stats.summarize()[2][1],0);
    }
    @Test public void failedCodecReleaseAndExpiredFramesCannotLaterAddSamples(){
        FrameLatencyStats stats=new FrameLatencyStats();decode(stats,0,1,1_000_000);
        stats.onOutputToPresenter(0,6_000_000);stats.onReleaseFailed(6_000_000);stats.onPresenterHandedOff(1,8_000_000,0);
        assertEquals(0,stats.summarize()[2][0],0);
        decode(stats,0,2,10_000_000);stats.onOutputToPresenter(0,15_000_000);stats.expire(6_000_000_000L);
        stats.onPresenterHandedOff(2,6_001_000_000L,0);assertEquals(0,stats.summarize()[2][0],0);
    }
}
