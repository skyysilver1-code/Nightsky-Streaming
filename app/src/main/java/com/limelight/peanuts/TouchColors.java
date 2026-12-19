/*
 * From Peanuts Native (https://github.com/igawa6/peanuts-native), GPL-3.0, as Nightsky is. Nightsky
 * keeps only its colour picker: the layout editor's Look › Color.
 */
package com.limelight.peanuts;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;

import com.limelight.R;
import com.limelight.peanuts.touch.Colors;
import com.limelight.peanuts.ui.PUi;

/** Peanuts' colour picker (dev.nxnative.android.TouchColors.pick). */
final class TouchColors {
    private TouchColors() {}

    /** The colours a custom design picks from */
    private static final int[] SWATCHES = {0x121213, 0x5A5A63, 0xF4F4F6, 0xFFFFFF, 0xCD2D2D, 0xE63728, 0xF08C14, 0xEBB919,
            0x23964B, 0x2EB88A, 0x0096C8, 0x2D5FCD, 0x6A4BC4, 0xC2378C, 0x8A5A3C, 0x9A6400};

    /** A colour from the swatches or as #RRGGBB; picked gets "#RRGGBB", or null for the neutral button (none: Use base color, Each preset's own, As the others).
     *  Also the layout editor's, for one control's own colour (TouchControls) */
    static void pick(Context ctx, String title, String now, String none, java.util.function.Consumer<String> picked) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        GridLayout grid = new GridLayout(ctx);
        grid.setColumnCount(4);
        int size = PUi.dp(ctx, 44), gap = PUi.dp(ctx, 6);
        android.app.AlertDialog[] dlg = new android.app.AlertDialog[1];
        for (int rgb : SWATCHES) {
            View sw = new View(ctx);
            String hex = Colors.hex(rgb);
            sw.setBackground(PUi.round(0xFF000000 | rgb, size / 2f, hex.equals(now) ? PUi.col(ctx, R.color.bn_accent) : 0x55FFFFFF, PUi.dp(ctx, hex.equals(now) ? 3 : 1)));
            sw.setContentDescription(hex);
            sw.setFocusable(true);
            sw.setOnClickListener(v -> { picked.accept(hex); dlg[0].dismiss(); });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = size; lp.height = size; lp.setMargins(gap, gap, gap, gap);
            grid.addView(sw, lp);
        }
        box.addView(grid);
        EditText hex = new EditText(ctx);
        hex.setSingleLine();
        hex.setHint("#RRGGBB");
        if (now != null) hex.setText(now);
        PUi.add(box, hex, 8);
        dlg[0] = new com.limelight.peanuts.ui.Sheet(ctx).setTitle(title).setView(box)
                .setPositiveButton("OK", (d, b) -> {
                    String t = hex.getText().toString().trim();
                    if (!t.startsWith("#")) t = "#" + t;
                    if (t.matches("#[0-9A-Fa-f]{6}")) picked.accept(t.toUpperCase(java.util.Locale.ROOT));
                    else if (!t.equals("#")) new com.limelight.peanuts.ui.Sheet(ctx).setTitle("Not a color").setMessage("Nothing was changed. Write a color as # and six digits or letters A to F, for example #F08C14.")
                            .setPositiveButton("OK", null).show();
                })
                .setNeutralButton(none, (d, b) -> picked.accept(null))
                .setNegativeButton("Cancel", null).show();
    }
}
