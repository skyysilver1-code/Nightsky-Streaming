package com.limelight.binding.input.touch;

import android.content.SharedPreferences;

import com.limelight.binding.input.KeyboardShortcuts;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Nightsky: the key combinations that three- and four-finger taps and swipes press on the PC. They live in one stored
 * JSON object, slot name to chord ("WIN + D"), so the settings list stays short; a slot with no chord keeps the
 * gesture's normal action.
 */
public final class FingerShortcuts {
    public static final String PREF = "finger_shortcuts";
    public static final int UP = 0, DOWN = 1, LEFT = 2, RIGHT = 3;
    private static final String[] DIRECTIONS = {"up", "down", "left", "right"};

    private final int[][] taps = new int[2][];
    private final int[][][] swipes = new int[2][4][];

    /** The slot name of a tap with three or four fingers. */
    public static String tapSlot(int fingers) {
        return "tap" + fingers;
    }

    /** The slot name of a swipe with three or four fingers in a direction ({@link #UP} to {@link #RIGHT}). */
    public static String swipeSlot(int fingers, int direction) {
        return "swipe" + fingers + "_" + DIRECTIONS[direction];
    }

    public static FingerShortcuts load(SharedPreferences prefs) {
        FingerShortcuts shortcuts = new FingerShortcuts();
        String stored = prefs.getString(PREF, null);
        if (stored == null) return shortcuts;
        try {
            JSONObject json = new JSONObject(stored);
            for (int fingers = 3; fingers <= 4; fingers++) {
                shortcuts.taps[fingers - 3] = parse(json.optString(tapSlot(fingers), null));
                for (int direction = UP; direction <= RIGHT; direction++) {
                    shortcuts.swipes[fingers - 3][direction] = parse(json.optString(swipeSlot(fingers, direction), null));
                }
            }
        } catch (JSONException e) {
            // A damaged value is the same as none: every gesture keeps its normal action.
        }
        return shortcuts;
    }

    /** The chord stored for a slot as text, or null when none is set. */
    public static String chord(SharedPreferences prefs, String slot) {
        String stored = prefs.getString(PREF, null);
        if (stored == null) return null;
        try {
            String chord = new JSONObject(stored).optString(slot, null);
            return parse(chord) == null ? null : chord;
        } catch (JSONException e) {
            return null;
        }
    }

    /** Stores a chord for a slot, or clears the slot when {@code chord} is null. Returns false for a chord that does not parse. */
    public static boolean save(SharedPreferences prefs, String slot, String chord) {
        if (chord != null && parse(chord) == null) return false;
        JSONObject json;
        try {
            String stored = prefs.getString(PREF, null);
            json = stored == null ? new JSONObject() : new JSONObject(stored);
            if (chord == null) json.remove(slot);
            else json.put(slot, chord);
        } catch (JSONException e) {
            return false;
        }
        prefs.edit().putString(PREF, json.toString()).apply();
        return true;
    }

    public int[] tap(int fingers) {
        return fingers >= 3 && fingers <= 4 ? taps[fingers - 3] : null;
    }

    public int[] swipe(int fingers, int direction) {
        return fingers >= 3 && fingers <= 4 && direction >= UP && direction <= RIGHT ? swipes[fingers - 3][direction] : null;
    }

    /** Whether any swipe has a chord for this many fingers, so a swipe with them is worth watching for. */
    public boolean hasSwipes(int fingers) {
        if (fingers < 3 || fingers > 4) return false;
        for (int[] keys : swipes[fingers - 3]) if (keys != null) return true;
        return false;
    }

    public boolean hasSwipes() {
        return hasSwipes(3) || hasSwipes(4);
    }

    private static int[] parse(String chord) {
        if (chord == null || chord.isEmpty()) return null;
        try {
            return KeyboardShortcuts.parseChord(chord);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * The direction of a swipe moving {@code dx}, {@code dy} (screen pixels, y down) at least {@code minDistance},
     * mostly along one axis; -1 while it is too short, and -2 for a clearly diagonal one.
     */
    public static int direction(float dx, float dy, float minDistance) {
        float ax = Math.abs(dx), ay = Math.abs(dy);
        if (Math.max(ax, ay) < minDistance) return -1;
        if (ax >= ay * 1.5f) return dx < 0 ? LEFT : RIGHT;
        if (ay >= ax * 1.5f) return dy < 0 ? UP : DOWN;
        return Math.max(ax, ay) >= minDistance * 2 ? -2 : -1;
    }
}
