package com.limelight.ui;

import android.content.Context;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.limelight.R;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.preferences.PresetShortcuts;

import java.util.List;

/**
 * Nightsky: adds a preset's home screen shortcut (the PC whose Desktop it starts, then its name) and renames the
 * ones already there. One saved PC is used without asking; with none, the shortcut only applies the preset and opens
 * the app.
 */
public final class PresetShortcutPicker {
    private PresetShortcutPicker() {}

    /** What pins the shortcut: for the PC chosen (null: no PC) and with the name given; whether the launcher took it. */
    public interface Pin { boolean pin(ComputerDetails computer, String label); }

    /** Picks the PC, asks the shortcut's name (name first), then pins it. */
    public static void pick(Context context, String name, Pin pin) {
        List<ComputerDetails> computers = PresetShortcuts.computers(context);
        if (computers.size() <= 1) {
            named(context, name, computers.isEmpty() ? null : computers.get(0), pin);
            return;
        }
        String[] names = new String[computers.size()];
        for (int i = 0; i < names.length; i++) names[i] = computers.get(i).displayName();
        new NavigationDialogBuilder(context).setTitle(R.string.preset_shortcut_pick_pc)
                .setItems(names, (dialog, which) -> named(context, name, computers.get(which), pin))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private static void named(Context context, String name, ComputerDetails computer, Pin pin) {
        askName(context, R.string.preset_shortcut_add, R.string.preset_shortcut_add_action, name, label -> {
            if (!pin.pin(computer, label)) {
                Toast.makeText(context, R.string.preset_shortcut_unsupported, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Renames a preset's home screen shortcut: customName's (null: any preset's); the one to rename is picked when there are several. */
    public static void rename(Context context, String customName) {
        List<PresetShortcuts.Pinned> pinned = PresetShortcuts.pinned(context, customName);
        if (pinned.isEmpty()) {
            Toast.makeText(context, R.string.preset_shortcut_none, Toast.LENGTH_LONG).show();
            return;
        }
        if (pinned.size() == 1) {
            renameOne(context, pinned.get(0));
            return;
        }
        String[] labels = new String[pinned.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = pinned.get(i).label;
        new NavigationDialogBuilder(context).setTitle(R.string.preset_shortcut_rename)
                .setItems(labels, (dialog, which) -> renameOne(context, pinned.get(which)))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private static void renameOne(Context context, PresetShortcuts.Pinned shortcut) {
        askName(context, R.string.preset_shortcut_rename, R.string.custom_preset_rename_action, shortcut.label, label -> {
            if (!PresetShortcuts.rename(context, shortcut.id, label)) {
                Toast.makeText(context, R.string.preset_shortcut_rename_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static void askName(Context context, int title, int action, String name,
                                java.util.function.Consumer<String> done) {
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setHint(R.string.preset_shortcut_name);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(PresetShortcuts.NAME_MAX)});
        if (name != null) {
            input.setText(name.length() > PresetShortcuts.NAME_MAX ? name.substring(0, PresetShortcuts.NAME_MAX) : name);
            input.selectAll();
        }
        FrameLayout body = new FrameLayout(context);
        int margin = Math.round(24 * context.getResources().getDisplayMetrics().density);
        body.setPadding(margin, 0, margin, 0);
        body.addView(input);
        AlertDialog dialog = new NavigationDialogBuilder(context).setTitle(title).setView(body)
                .setPositiveButton(action, null).setNegativeButton(android.R.string.cancel, null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            String label = input.getText().toString().trim();
            if (label.isEmpty()) {
                input.setError(context.getString(R.string.custom_preset_name_required));
                return;
            }
            dialog.dismiss();
            done.accept(label);
        }));
        dialog.show();
    }
}
