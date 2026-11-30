package com.limelight.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The arrow returns to the parent editor and X closes the entire bottom-screen settings flow. */
final class ThorEditorHeader extends LinearLayout {
    ThorEditorHeader(Context context, String title, Runnable back, Runnable close, ThorUiFeedback feedback) {
        super(context);
        setOrientation(VERTICAL);
        LinearLayout bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(10), 0, dp(10), 0);
        bar.setBackground(ThorTheme.header(context, ThorTheme.dark(context) ? Color.BLACK : ThorTheme.background(context)));
        bar.setContentDescription("Settings toolbar");
        if (back != null) bar.addView(action("‹", "Back", back, feedback), new LayoutParams(dp(40), dp(40)));

        TextView heading = new TextView(context);
        heading.setText(title);
        heading.setTextSize(18);
        heading.setTextColor(ThorTheme.text(context));
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setSingleLine();
        heading.setEllipsize(TextUtils.TruncateAt.END);
        heading.setPadding(dp(12), 0, dp(8), 0);
        bar.addView(heading, new LayoutParams(0, -2, 1));
        bar.addView(action("×", "Close settings", close, feedback), new LayoutParams(dp(40), dp(40)));
        addView(bar, new LayoutParams(-1, dp(56)));

        View line = new View(context);
        line.setBackgroundColor(ThorTheme.dark(context) ? 0xff282828 : ThorTheme.line(context));
        line.setContentDescription("Settings header divider");
        addView(line, new LayoutParams(-1, dp(1)));
    }

    private Button action(String icon, String label, Runnable run, ThorUiFeedback feedback) {
        Button button = new Button(getContext());
        button.setText(icon);
        button.setTextSize(23);
        button.setContentDescription(label);
        button.setMinimumWidth(0);
        button.setMinWidth(0);
        button.setPadding(0, 0, 0, 0);
        ThorStyle.button(button, false);
        if (ThorTheme.dark(getContext())) {
            android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
            states.addState(new int[] {android.R.attr.state_pressed}, ThorButtonShape.drawable(getContext(), 0xff151515, 0xff282828));
            states.addState(new int[0], ThorButtonShape.drawable(getContext(), Color.BLACK, 0xff282828));
            button.setBackground(states);
        }
        feedback.click(button, run);
        return button;
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}
