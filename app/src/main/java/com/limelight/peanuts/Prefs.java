/*
 * From Peanuts Native (https://github.com/igawa6/peanuts-native), GPL-3.0, as Nightsky is. Nightsky
 * keeps only what the on-screen gamepad uses of it.
 */
package com.limelight.peanuts;

import android.content.Context;
import android.content.SharedPreferences;

/** Peanuts' preference files (dev.nxnative.android.Prefs.open): the gamepad's own file, apart from Nightsky's settings. */
final class Prefs {
    private Prefs() {}
    static SharedPreferences open(Context c, String name) { return c.getSharedPreferences("peanuts_" + name, Context.MODE_PRIVATE); }
}
