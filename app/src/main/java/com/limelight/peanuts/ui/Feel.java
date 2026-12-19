/*
 * From Peanuts Native (https://github.com/igawa6/peanuts-native), GPL-3.0, as Nightsky is. Nightsky
 * keeps only what the on-screen gamepad uses of it.
 */
package com.limelight.peanuts.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;

/** Peanuts' dialog feel (dev.peanuts.ui.Feel): Nightsky's dialogs keep their own, so these pass through. */
public final class Feel {
    private Feel() {}
    public static DialogInterface.OnClickListener confirm(DialogInterface.OnClickListener l) { return l; }
    public static void dialog(AlertDialog d) { }
}
