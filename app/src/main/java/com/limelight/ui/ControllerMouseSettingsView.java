package com.limelight.ui;

import android.content.Context;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.limelight.R;
import com.limelight.preferences.ControllerMouseConfig;
import com.limelight.preferences.PreferenceConfiguration.AnalogStickForScrolling;

import java.util.function.IntConsumer;

/** Inline settings work on the main display and on the non-focusable bottom display. */
public final class ControllerMouseSettingsView extends LinearLayout {
    private final boolean bottomScreen;
    private AnalogStickForScrolling scrollStick;
    private int pointerSpeed;
    private int scrollSpeed;
    private boolean invertScroll;
    private int stickDeadzone;
    private final ControllerMouseConfig.Button[] clicks;
    private LinearLayout form;
    private LinearLayout choices;

    public ControllerMouseSettingsView(Context context, ControllerMouseConfig config, boolean bottomScreen) {
        super(context);
        this.bottomScreen = bottomScreen;
        scrollStick = config.scrollStick();
        pointerSpeed = config.pointerSpeed();
        scrollSpeed = config.scrollSpeed();
        invertScroll = config.invertScroll();
        stickDeadzone = config.stickDeadzone();
        clicks = new ControllerMouseConfig.Button[]{config.left(), config.right(), config.middle()};
        setOrientation(VERTICAL);
        render();
    }

    public ControllerMouseConfig value() {
        return new ControllerMouseConfig(scrollStick, pointerSpeed, scrollSpeed, clicks[0], clicks[1], clicks[2],
                invertScroll, stickDeadzone);
    }

    private void render() {
        removeAllViews();
        choices = null;
        form = new LinearLayout(getContext());
        form.setOrientation(VERTICAL);
        addView(form);
        text(form, getContext().getString(R.string.controller_mouse_settings_summary));
        text(form, getContext().getString(R.string.controller_mouse_stick_mapping));
        chooseRow(stickLabel(scrollStick), () -> {
            openChoices(R.string.controller_mouse_stick_mapping);
            for (AnalogStickForScrolling candidate : AnalogStickForScrolling.values()) {
                addButton(choices, stickLabel(candidate), candidate == scrollStick, () -> {
                    scrollStick = candidate;
                    render();
                });
            }
        });
        int[] labels = {R.string.controller_mouse_left_click, R.string.controller_mouse_right_click,
                R.string.controller_mouse_middle_click};
        for (int i = 0; i < labels.length; i++) {
            int slot = i;
            int label = labels[i];
            chooseRow(getContext().getString(R.string.controller_mouse_binding, getContext().getString(label),
                    clicks[i].label), () -> {
                openChoices(label);
                for (ControllerMouseConfig.Button candidate : ControllerMouseConfig.Button.values()) {
                    addButton(choices, candidate.label, candidate == clicks[slot], () -> {
                        for (int other = 0; other < clicks.length; other++) {
                            if (candidate != ControllerMouseConfig.Button.NONE && other != slot && clicks[other] == candidate) {
                                clicks[other] = clicks[slot];
                            }
                        }
                        clicks[slot] = candidate;
                        render();
                    });
                }
            });
        }
        percentSlider(R.string.controller_mouse_pointer_speed, pointerSpeed,
                ControllerMouseConfig.MIN_SPEED, ControllerMouseConfig.MAX_SPEED, value -> pointerSpeed = value);
        percentSlider(R.string.controller_mouse_stick_deadzone, stickDeadzone,
                0, ControllerMouseConfig.MAX_DEADZONE, value -> stickDeadzone = value);
        percentSlider(R.string.controller_mouse_scroll_speed, scrollSpeed,
                ControllerMouseConfig.MIN_SPEED, ControllerMouseConfig.MAX_SPEED, value -> scrollSpeed = value);
        CheckBox invert = bottomScreen ? new ThorToggle(getContext()) : new CheckBox(getContext());
        invert.setText(R.string.controller_mouse_invert_scroll);
        invert.setChecked(invertScroll);
        invert.setOnCheckedChangeListener((button, checked) -> invertScroll = checked);
        form.addView(invert, new LayoutParams(-1, -2));
    }

    private String stickLabel(AnalogStickForScrolling stick) {
        return getContext().getString(switch (stick) {
            case LEFT -> R.string.controller_mouse_right_moves;
            case RIGHT -> R.string.controller_mouse_left_moves;
            case NONE -> R.string.controller_mouse_both_move;
        });
    }

    private void chooseRow(String label, Runnable click) {
        addButton(form, label, false, click);
    }

    private void openChoices(int title) {
        form.setVisibility(GONE);
        choices = new LinearLayout(getContext());
        choices.setOrientation(VERTICAL);
        addView(choices);
        text(choices, getContext().getString(title));
        addButton(choices, getContext().getString(android.R.string.cancel), false, this::render);
    }

    private TextView text(LinearLayout parent, String value) {
        TextView label = new TextView(getContext());
        label.setText(value);
        label.setPadding(0, dp(6), 0, dp(6));
        if (bottomScreen) label.setTextColor(ThorTheme.text(getContext()));
        parent.addView(label, new LayoutParams(-1, -2));
        return label;
    }

    private void addButton(LinearLayout parent, String label, boolean selected, Runnable click) {
        Button button = new Button(getContext());
        button.setText(label);
        button.setAllCaps(false);
        button.setSelected(selected);
        if (bottomScreen) {
            ThorStyle.button(button, selected);
            button.setTextColor(ThorTheme.text(getContext()));
        }
        button.setOnClickListener(view -> click.run());
        parent.addView(button, new LayoutParams(-1, -2));
    }

    private void percentSlider(int title, int initial, int min, int max, IntConsumer change) {
        String label = getContext().getString(title);
        TextView value = text(form, getContext().getString(R.string.controller_mouse_percent_value, label, initial));
        SeekBar slider = new SeekBar(getContext());
        slider.setContentDescription(label);
        slider.setMax(max - min);
        slider.setProgress(initial - min);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                int percent = progress + min;
                value.setText(getContext().getString(R.string.controller_mouse_percent_value, label, percent));
                change.accept(percent);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        form.addView(slider, new LayoutParams(-1, dp(42)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
