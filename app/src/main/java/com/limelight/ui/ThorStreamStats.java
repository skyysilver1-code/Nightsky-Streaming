package com.limelight.ui;

import java.util.Locale;

/** Host presentation FPS or client stream FPS, plus the stream latency estimate. */
public final class ThorStreamStats {
    public static final ThorStreamStats UNKNOWN = new ThorStreamStats(-1, -1, -1);
    private final float hostFps;
    private final float streamFps;
    private final float totalMs;

    public ThorStreamStats(float hostFps, float streamFps, float totalMs) {
        this.hostFps = hostFps;
        this.streamFps = streamFps;
        this.totalMs = totalMs;
    }

    public static float total(float hostMs, float rttMs, float clientMs) {
        return valid(hostMs) && valid(rttMs) && valid(clientMs) ? hostMs + rttMs / 2 + clientMs : -1;
    }

    private static boolean valid(float value) {
        return Float.isFinite(value) && value >= 0;
    }

    /** The game's frame time in ms (the PC's presented rate, else the stream's), or -1 when unknown. */
    public float frameTimeMs() {
        float fps = valid(hostFps) && hostFps > 0 ? hostFps : streamFps;
        return valid(fps) && fps > 0 ? 1000f / fps : -1;
    }

    String text() {
        Locale locale = Locale.getDefault();
        float fps = valid(hostFps) && hostFps > 0 ? hostFps : streamFps;
        String rate = valid(fps) && fps > 0 ? String.format(locale, "%.0f FPS", fps) : "— FPS";
        String latency = valid(totalMs) ? String.format(locale, "%.0f ms", totalMs) : "— ms";
        return rate + " · " + latency;
    }
}
