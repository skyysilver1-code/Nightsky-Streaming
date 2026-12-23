package com.limelight.ui;

import android.app.Activity;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.preferences.CustomStreamPresets;
import com.limelight.preferences.PresetShortcuts;

import org.json.JSONException;

import java.io.IOException;

public final class CustomStreamPresetDialog {
    private CustomStreamPresetDialog() {}

    public static void show(Activity activity) {
        String[] names = CustomStreamPresets.names(activity).toArray(new String[0]);
        // Nightsky: with preset shortcuts on the home screen, a last row renames them (built-in presets' too).
        boolean shortcuts = !PresetShortcuts.pinned(activity, null).isEmpty();
        String[] rows = new String[names.length + 2 + (shortcuts ? 1 : 0)];
        // The controls panel without a PC, to edit its layouts.
        rows[names.length + 1] = activity.getString(R.string.controls_offline);
        rows[0] = activity.getString(R.string.custom_preset_save);
        if (shortcuts) rows[rows.length - 1] = activity.getString(R.string.preset_shortcut_list);
        CustomStreamPresets.Selection selected = CustomStreamPresets.selection(activity);
        for (int i = 0; i < names.length; i++) {
            rows[i + 1] = selected != null && selected.name().equals(names[i])
                    ? activity.getString(R.string.custom_preset_selected, selected.label(activity, false))
                    : names[i];
        }
        NavigationDialogBuilder chooser = new NavigationDialogBuilder(activity);
        chooser.setTitle(R.string.custom_presets);
        chooser.setItems(rows, (dialog, which) -> {
            if (which == 0) editName(activity, null);
            else if (which == names.length + 1) editControls(activity, names);
            else if (which > names.length) PresetShortcutPicker.rename(activity, null);
            else apply(activity, names[which - 1]);
        });
        if (names.length != 0) chooser.setNeutralButton(R.string.custom_preset_manage, (dialog, which) -> manage(activity, names));
        chooser.setNegativeButton(android.R.string.cancel, null).show();
    }

    private static void editName(Activity activity, String original) {
        boolean renaming = original != null;
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint(R.string.custom_preset_name);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(40)});
        if (renaming) {
            input.setText(original);
            input.selectAll();
        }
        FrameLayout body = new FrameLayout(activity);
        int margin = Math.round(24 * activity.getResources().getDisplayMetrics().density);
        body.setPadding(margin, 0, margin, 0);
        body.addView(input);
        AlertDialog dialog = new NavigationDialogBuilder(activity)
                .setTitle(renaming ? R.string.custom_preset_rename : R.string.custom_preset_save).setView(body)
                .setPositiveButton(renaming ? R.string.custom_preset_rename_action : R.string.custom_preset_save_action, null)
                .setNegativeButton(android.R.string.cancel, null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                input.setError(activity.getString(R.string.custom_preset_name_required));
            } else if (renaming) {
                try {
                    if (CustomStreamPresets.rename(activity, original, name)) {
                        if (!original.equals(name)) {
                            PresetShortcuts.customGone(activity, original, activity.getString(R.string.preset_shortcut_renamed));
                        }
                        dialog.dismiss();
                    } else {
                        input.setError(activity.getString(R.string.custom_preset_name_taken));
                    }
                } catch (IOException e) {
                    failed(activity, e);
                }
            } else if (CustomStreamPresets.names(activity).contains(name)) {
                input.setError(activity.getString(R.string.custom_preset_name_taken));
            } else if (save(activity, name)) {
                dialog.dismiss();
            }
        }));
        dialog.show();
    }

    /** Edit controls without a PC: the preset to load first (or the settings as they are), then whose layout, then the panel. */
    private static void editControls(Activity activity, String[] names) {
        if (names.length == 0) {
            editControlsOf(activity, false);
            return;
        }
        String[] rows = new String[names.length + 1];
        rows[0] = activity.getString(R.string.controls_offline_current);
        System.arraycopy(names, 0, rows, 1, names.length);
        new NavigationDialogBuilder(activity).setTitle(R.string.controls_offline_preset).setItems(rows, (dialog, which) -> {
            if (which > 0) {
                try {
                    CustomStreamPresets.load(activity, names[which - 1]);
                } catch (IOException | JSONException e) {
                    failed(activity, e);
                    return;
                }
            }
            editControlsOf(activity, which > 0);
        }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private static void editControlsOf(Activity activity, boolean loaded) {
        java.util.List<com.limelight.ControlsEditorGames.Entry> games = com.limelight.ControlsEditorGames.withOwnLayout(activity);
        if (games.isEmpty()) {
            openControls(activity, null, loaded);
            return;
        }
        String[] rows = new String[games.size() + 1];
        rows[0] = activity.getString(R.string.controls_offline_all_games);
        for (int i = 0; i < games.size(); i++) rows[i + 1] = games.get(i).name();
        new NavigationDialogBuilder(activity).setTitle(R.string.controls_offline_layout)
                .setItems(rows, (dialog, which) -> openControls(activity, which == 0 ? null : games.get(which - 1).id(), loaded))
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> { if (loaded) activity.recreate(); }).show();
    }

    private static void openControls(Activity activity, String gameId, boolean loaded) {
        activity.startActivity(com.limelight.ControlsEditorActivity.intent(activity, gameId));
        if (loaded) activity.recreate();   // the screen behind shows the preset's settings
    }

    private static void apply(Activity activity, String name) {
        try {
            CustomStreamPresets.load(activity, name);
            Toast.makeText(activity, activity.getString(R.string.custom_preset_loaded, name), Toast.LENGTH_SHORT).show();
            activity.recreate();
        } catch (IOException | JSONException e) {
            failed(activity, e);
        }
    }

    static void pin(Activity activity, String name) {
        PresetShortcutPicker.pick(activity, name, (computer, label) -> PresetShortcuts.pinCustom(activity, name, computer, label));
    }

    private static boolean save(Activity activity, String name) {
        try {
            CustomStreamPresets.save(activity, name);
            Toast.makeText(activity, activity.getString(R.string.custom_preset_saved, name), Toast.LENGTH_SHORT).show();
            return true;
        } catch (IOException | JSONException e) {
            failed(activity, e);
            return false;
        }
    }

    private static void manage(Activity activity, String[] names) {
        new NavigationDialogBuilder(activity).setTitle(R.string.custom_preset_manage)
                .setItems(names, (dialog, which) -> {
                    String name = names[which];
                    // Nightsky: "Add to home screen" pins a shortcut that loads this preset, where the launcher allows it.
                    boolean pinnable = PresetShortcuts.supported(activity);
                    boolean pinned = !PresetShortcuts.pinned(activity, name).isEmpty();
                    java.util.List<String> list = new java.util.ArrayList<>(java.util.Arrays.asList(activity.getString(R.string.custom_preset_rename),
                            activity.getString(R.string.custom_preset_replace), activity.getString(R.string.custom_preset_delete)));
                    if (pinnable) list.add(activity.getString(R.string.preset_shortcut_add));
                    if (pinned) list.add(activity.getString(R.string.preset_shortcut_rename));
                    String[] actions = list.toArray(new String[0]);
                    new NavigationDialogBuilder(activity).setTitle(name).setItems(actions, (menu, action) -> {
                        if (action == 0) editName(activity, name);
                        else if (action == 1) save(activity, name);
                        else if (actions[action].equals(activity.getString(R.string.preset_shortcut_add))) pin(activity, name);
                        else if (actions[action].equals(activity.getString(R.string.preset_shortcut_rename))) PresetShortcutPicker.rename(activity, name);
                        else new NavigationDialogBuilder(activity).setTitle(R.string.custom_preset_delete)
                                .setMessage(name).setNegativeButton(android.R.string.cancel, null)
                                .setPositiveButton(R.string.custom_preset_delete, (confirm, button) -> {
                                    CustomStreamPresets.delete(activity, name);
                                    PresetShortcuts.customGone(activity, name, activity.getString(R.string.preset_shortcut_deleted));
                                }).show();
                    }).setNegativeButton(android.R.string.cancel, null).show();
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private static void failed(Activity activity, Exception e) {
        LimeLog.warning("Custom preset operation failed: " + e.getClass().getSimpleName());
        Toast.makeText(activity, R.string.custom_preset_failed, Toast.LENGTH_LONG).show();
    }
}
