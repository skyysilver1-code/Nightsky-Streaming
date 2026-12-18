package com.limelight.ui;

import android.content.Context;
import android.widget.Toast;

import com.limelight.R;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.preferences.PresetShortcuts;

import java.util.List;
import java.util.function.Function;

/**
 * Nightsky: picks the PC whose Desktop a preset's home screen shortcut starts, then pins it. One
 * saved PC is used without asking; with none, the shortcut only applies the preset and opens the app.
 */
public final class PresetShortcutPicker {
    private PresetShortcutPicker() {}

    /** pin pins the shortcut for the PC chosen (null: no PC) and says whether the launcher took it. */
    public static void pick(Context context, Function<ComputerDetails, Boolean> pin) {
        List<ComputerDetails> computers = PresetShortcuts.computers(context);
        if (computers.size() <= 1) {
            pinned(context, pin.apply(computers.isEmpty() ? null : computers.get(0)));
            return;
        }
        String[] names = new String[computers.size()];
        for (int i = 0; i < names.length; i++) names[i] = computers.get(i).displayName();
        new NavigationDialogBuilder(context).setTitle(R.string.preset_shortcut_pick_pc)
                .setItems(names, (dialog, which) -> pinned(context, pin.apply(computers.get(which))))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private static void pinned(Context context, Boolean ok) {
        if (!Boolean.TRUE.equals(ok)) {
            Toast.makeText(context, R.string.preset_shortcut_unsupported, Toast.LENGTH_LONG).show();
        }
    }
}
