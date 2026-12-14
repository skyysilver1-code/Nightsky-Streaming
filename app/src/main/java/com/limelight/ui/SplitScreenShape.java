package com.limelight.ui;

/** The shape of the video area above the portrait split screen's panel, before the window has been laid out. */
public final class SplitScreenShape {
    private SplitScreenShape() {
    }

    /**
     * The area left for the video: the content minus the system bars, the panel (a percentage of the content's
     * height), the gap and the navigation bar's clearance. {width, height}, or null when nothing is left.
     */
    public static int[] videoArea(int contentWidth, int contentHeight, int left, int top, int right, int bottom,
                                  int panelPercent, int gap, int navigation) {
        int panel = Math.round(contentHeight * panelPercent / 100f);
        int width = contentWidth - left - right;
        int height = contentHeight - top - bottom - (panel + gap + navigation);
        return width > 0 && height > 0 ? new int[] {width, height} : null;
    }

    /** The room kept under the panel for the navigation pill: what the system reserves, but never more than this. */
    public static final int PILL_CLEARANCE_DP = 16;

    /** The clearance under the panel: the system's navigation reserve, capped to a small strip for the pill. */
    public static int clearance(int systemReserve, float density) {
        return Math.max(0, Math.min(systemReserve, Math.round(PILL_CLEARANCE_DP * density)));
    }

    /** The smallest long side the size setting goes down to, so the desktop never gets too small for a host to take. */
    public static final int MIN_LONG_SIDE = 480;

    /** The long side after the size setting's percentage, never below MIN_LONG_SIDE and never above the original. */
    public static int scaledLongSide(int longSide, int percent) {
        int scaled = Math.round(longSide * percent / 100f);
        return Math.min(longSide, Math.max(scaled, MIN_LONG_SIDE));
    }

    /** A stream of that shape whose long side is longSide, both sides even. {width, height}, or null. */
    public static int[] launchSize(int areaWidth, int areaHeight, int longSide) {
        if (areaWidth <= 0 || areaHeight <= 0 || longSide <= 0) return null;
        double scale = longSide / (double) Math.max(areaWidth, areaHeight);
        int width = (int) Math.round(areaWidth * scale) & ~1;
        int height = (int) Math.round(areaHeight * scale) & ~1;
        return width > 0 && height > 0 ? new int[] {width, height} : null;
    }
}
