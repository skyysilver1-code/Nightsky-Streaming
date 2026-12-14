package com.limelight.preferences;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;

import com.google.android.material.button.MaterialButton;
import com.limelight.R;
import com.limelight.binding.input.KeyboardShortcuts;
import com.limelight.binding.input.KeyboardShortcuts.Shortcut;
import com.limelight.binding.input.touch.FingerShortcuts;
import com.limelight.binding.input.touch.FingerTapGesture;
import com.limelight.ui.NavigationDialogBuilder;
import com.limelight.ui.NightjarActivity;
import com.limelight.ui.TopAppBar;
import com.limelight.utils.UiHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Nightsky: picks the key combination that each three- or four-finger tap and swipe presses on the PC. Each gesture
 * is one row showing its combination or Off; choosing it offers the user's saved shortcuts and a few common ones, or
 * a combination typed in. A tap is also switched to "Key combination" in Touch & mouse so the two lists agree.
 */
public final class FingerShortcutsActivity extends NightjarActivity {
    /** The common combinations offered first; the chord is what is stored. */
    static final String[] COMMON = {
            "WIN + D", "ALT + TAB", "WIN + TAB", "ALT + F4", "WIN + CTRL + LEFT", "WIN + CTRL + RIGHT",
            "WIN + SHIFT + S", "CTRL + SHIFT + ESC", "WIN + E", "WIN"};

    private LinearLayout content;
    private AlertDialog dialog;

    @Override
    protected boolean compactOnTelevision() {
        return true;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        UiHelper.setLocale(this);
        android.widget.FrameLayout page = TopAppBar.setUpPage(this, R.string.finger_shortcuts_title, this::finish);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        TopAppBar.addScrollingBody(page, content);
        refresh();
        UiHelper.notifyNewRootView(this);
    }

    private SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(this);
    }

    private void refresh() {
        content.removeAllViews();
        TextView intro = new TextView(this);
        intro.setTextAppearance(this, R.style.TextAppearance_Nightjar_Body);
        intro.setText(R.string.finger_shortcuts_help);
        content.addView(intro);
        for (int fingers = 3; fingers <= 4; fingers++) {
            row(getString(R.string.finger_shortcuts_tap, fingers), FingerShortcuts.tapSlot(fingers), fingers);
            for (int direction = FingerShortcuts.UP; direction <= FingerShortcuts.RIGHT; direction++) {
                row(getString(R.string.finger_shortcuts_swipe, fingers, directionName(direction)),
                        FingerShortcuts.swipeSlot(fingers, direction), 0);
            }
        }
        com.limelight.ui.SubPageFocus.apply(this, findViewById(R.id.page_content));
    }

    private String directionName(int direction) {
        switch (direction) {
            case FingerShortcuts.UP: return getString(R.string.finger_shortcuts_up);
            case FingerShortcuts.DOWN: return getString(R.string.finger_shortcuts_down);
            case FingerShortcuts.LEFT: return getString(R.string.finger_shortcuts_left);
            default: return getString(R.string.finger_shortcuts_right);
        }
    }

    private void row(String title, String slot, int tapFingers) {
        String chord = FingerShortcuts.chord(prefs(), slot);
        MaterialButton button = new MaterialButton(this, null, R.attr.nightjarButtonTextStyle);
        button.setAllCaps(false);
        button.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
        button.setText(title + "\n" + (chord == null ? getString(R.string.stream_disabled)
                : label(KeyboardShortcuts.parseChord(chord))));
        button.setOnClickListener(view -> choose(title, slot, tapFingers));
        content.addView(button, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    /** A chord for display: keys joined with plus signs, arrows as arrows. */
    static String label(int[] keys) {
        return KeyboardShortcuts.format(keys).replace("DPAD_UP", "↑").replace("DPAD_DOWN", "↓")
                .replace("DPAD_LEFT", "←").replace("DPAD_RIGHT", "→");
    }

    private void choose(String title, String slot, int tapFingers) {
        if (dialog != null) return;
        List<String> labels = new ArrayList<>();
        List<String> chords = new ArrayList<>();
        labels.add(getString(R.string.stream_disabled));
        chords.add(null);
        for (Shortcut saved : KeyboardShortcuts.load(this)) {
            labels.add(saved.name + " · " + label(saved.keys()));
            chords.add(KeyboardShortcuts.format(saved.keys()));
        }
        for (String common : COMMON) {
            labels.add(label(KeyboardShortcuts.parseChord(common)));
            chords.add(common);
        }
        labels.add(getString(R.string.finger_shortcuts_type));
        AlertDialog built = new NavigationDialogBuilder(this).setTitle(title)
                .setItems(labels.toArray(new CharSequence[0]), (which, index) -> {
                    if (index == labels.size() - 1) {
                        type(title, slot, tapFingers);
                    } else {
                        store(slot, tapFingers, chords.get(index));
                    }
                })
                .setNegativeButton(android.R.string.cancel, null).create();
        dialog = built;
        built.setOnDismissListener(ignored -> dialog = null);
        built.show();
    }

    private void type(String title, String slot, int tapFingers) {
        EditText chord = new EditText(this);
        chord.setHint(R.string.keyboard_shortcuts_chord);
        chord.setSingleLine(true);
        chord.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        chord.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(256)});
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout holder = new LinearLayout(this);
        holder.setPadding(padding, 0, padding, 0);
        holder.addView(chord, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        AlertDialog built = new NavigationDialogBuilder(this).setTitle(title).setView(holder)
                .setPositiveButton(R.string.keyboard_shortcuts_save, null)
                .setNegativeButton(android.R.string.cancel, null).create();
        dialog = built;
        built.setOnDismissListener(ignored -> dialog = null);
        built.setOnShowListener(ignored -> built.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                store(slot, tapFingers, KeyboardShortcuts.format(KeyboardShortcuts.parseChord(chord.getText().toString())));
                built.dismiss();
            } catch (IllegalArgumentException e) {
                chord.setError(getString(R.string.keyboard_shortcuts_invalid));
            }
        }));
        built.show();
    }

    private void store(String slot, int tapFingers, String chord) {
        SharedPreferences prefs = prefs();
        FingerShortcuts.save(prefs, slot, chord);
        if (tapFingers != 0) {
            // The tap lists in Touch & mouse name the action, so a chosen combination switches the tap to it, and
            // turning the combination Off turns the tap Off with it.
            String key = tapFingers == 3 ? "list_three_finger_tap" : "list_four_finger_tap";
            if (chord != null) {
                prefs.edit().putString(key, FingerTapGesture.SHORTCUT).apply();
            } else if (FingerTapGesture.SHORTCUT.equals(prefs.getString(key, null))) {
                prefs.edit().putString(key, FingerTapGesture.NONE).apply();
            }
        }
        refresh();
    }

    @Override protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        super.onDestroy();
    }
}
