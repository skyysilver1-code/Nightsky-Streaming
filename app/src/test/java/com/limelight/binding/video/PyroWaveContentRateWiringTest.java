package com.limelight.binding.video;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.assertTrue;

/**
 * Lower refresh rate's "matched to the game" with PyroWave: the session starts the host frame
 * clock's content rate tracking, and every PyroWave frame the PC sent is noted with its host time
 * (also one replaced before decode), so GameVideoRefresh can vote the game's rate as with MediaCodec.
 * PyroWave needs a GPU and a stream, so this pins the wiring in the sources.
 */
public class PyroWaveContentRateWiringTest {
    private static final String SESSION = "src/main/java/com/limelight/binding/video/MediaCodecSession.java";
    private static final String LOOP = "src/main/java/com/limelight/binding/video/MediaCodecDecodeLoop.java";

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private static String body(String source, String signature) {
        int start = source.indexOf(signature);
        assertTrue(signature + " is there", start >= 0);
        int open = source.indexOf('{', start);
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') depth++;
            if (c == '}' && --depth == 0) return source.substring(open, i + 1);
        }
        throw new AssertionError("unbalanced " + signature);
    }

    @Test public void pyroWaveStartTracksTheContentRateWhenMatchedToTheGame() throws Exception {
        String start = body(read(SESSION), "void startPyroWave()");
        assertTrue(start.contains("r.prefs.contentRateFrameRate && hostAnnouncesClockSync()"));
        assertTrue(start.contains("this.trackContentRate = trackContentRate"));
        assertTrue(start.contains("r.hostFrameClock.start(0, false, hostAnnouncesClockSync(), trackContentRate)"));
    }

    @Test public void everyPyroWaveFrameIsNotedBeforeOneCanBeReplaced() throws Exception {
        String prepare = body(read(LOOP), "long preparePyroWaveFrame(");
        int noted = prepare.indexOf("if (r.session.trackContentRate) r.hostFrameClock.onQueued(ptsUs, presentationTimeUs);");
        int replaced = prepare.indexOf("MoonBridge.getPendingVideoFrames() > 0");
        assertTrue("the frame's host time is noted", noted >= 0);
        assertTrue("before a frame replaced before decode returns", replaced > noted);
    }
}
