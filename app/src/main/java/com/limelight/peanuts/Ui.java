/*
 * From Peanuts Native (https://github.com/igawa6/peanuts-native), GPL-3.0, as Nightsky is. Nightsky
 * keeps only what the on-screen gamepad uses of it.
 */
package com.limelight.peanuts;

import android.content.Context;

/** Peanuts' danger confirmation (dev.nxnative.android.Ui.confirmDanger) on its own sheet. */
final class Ui {
    private Ui() {}
    static void confirmDanger(Context a, String title, String message, String action, Runnable go) {
        new com.limelight.peanuts.ui.Sheet(a).setTitle(title).setMessage(message)
                .setPositiveButton(action, (d, w) -> go.run()).setNegativeButton("Cancel", null).show();
    }
}
