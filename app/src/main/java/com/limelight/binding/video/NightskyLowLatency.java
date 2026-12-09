package com.limelight.binding.video;

import com.limelight.preferences.PreferenceConfiguration;

/** Nightsky: the decoder low-latency choices Nightjar 7.3 made automatic, back as settings. Auto is what 7.3 does. */
final class NightskyLowLatency {
    private NightskyLowLatency() {}

    static final int AUTO = 0, ON = 1, OFF = 2;

    /** Android's own low-latency mode: Auto is on unless this device has a decoder known to corrupt with it. */
    static boolean android(PreferenceConfiguration prefs) {
        int mode = prefs == null ? AUTO : prefs.nightskyAndroidLowLatency;
        if (mode == ON) return true;
        if (mode == OFF) return false;
        return !MediaCodecHelper.hasLowLatencyCorruptingDecoder();
    }

    /** The chipset's own low-latency keys. */
    static boolean vendor(PreferenceConfiguration prefs) {
        return prefs == null || prefs.nightskyVendorLowLatency;
    }

    /** The HEVC low-latency flags (Nightjar's own Auto/On/Off setting): one of the PreferenceConfiguration.HEVC_LOW_LATENCY_* values. */
    static int hevc(PreferenceConfiguration prefs) {
        return prefs == null ? PreferenceConfiguration.HEVC_LOW_LATENCY_AUTO : prefs.hevcLowLatency();
    }

    /** The decoder performance hints. */
    static boolean performanceHints(PreferenceConfiguration prefs) {
        return prefs == null || prefs.nightskyPerformanceHints;
    }
}
