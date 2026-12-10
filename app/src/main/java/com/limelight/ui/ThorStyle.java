package com.limelight.ui;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.Button;
/** Shared interaction surfaces for every bottom-screen editor. */
final class ThorStyle {
    static final int SETTINGS_FOOTER_HEIGHT_DP = 52;

    static LinearLayout settingsFields(Context context) {
        LinearLayout fields = new LinearLayout(context);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(dp(context, 14), dp(context, 8), dp(context, 14), dp(context, 12));
        return fields;
    }

    static LinearLayout settingsFooter(Context context) {
        LinearLayout footer = new LinearLayout(context);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(context, 8), dp(context, 2), dp(context, 8), dp(context, 6));
        return footer;
    }

    private static int dp(Context context, int size) {
        return Math.round(size * context.getResources().getDisplayMetrics().density);
    }

    // Roles apply only to the existing keyboard keys. No layout/input properties change.
    static void keycap(Button b,int role,boolean selected){
        if(!ThorTheme.raised(b.getContext()))return;
        android.content.Context c=b.getContext();StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},new ThorKeycapDrawable(c,role,true,selected));
        states.addState(new int[]{},new ThorKeycapDrawable(c,role,false,selected));b.setBackgroundTintList(null);b.setBackground(states);
        b.setTextColor(ThorTheme.retro(c)&&role!=0?0xff242321:ThorTheme.text(c));
    }
    static void button(Button button, boolean selected) {
        button.setSelected(selected);
        styleButton(button, selected);
    }

    static void primaryAction(Button button) {
        Context context = button.getContext();
        if (ThorTheme.classic(context)) {
            button.setSelected(false);
            button.setBackgroundTintList(null);
            button.setStateListAnimator(null);
            button.setTextColor(0xffffffff);
            StateListDrawable ruby = new StateListDrawable();
            ruby.addState(new int[]{android.R.attr.state_pressed}, ThorButtonShape.drawable(context, ThorTheme.RUBY_LO, ThorTheme.RUBY_HI));
            ruby.addState(new int[]{}, ThorButtonShape.drawable(context, ThorTheme.RUBY, ThorTheme.RUBY_HI));
            button.setBackground(ruby);
            button.setSoundEffectsEnabled(false);
            button.setHapticFeedbackEnabled(false);
            button.setTypeface(button.getTypeface(), Typeface.BOLD);
            return;
        }
        button.setSelected(false);
        styleButton(button, !ThorTheme.flatGlass(button.getContext()));
        button.setTypeface(button.getTypeface(), Typeface.BOLD);
    }

    private static void styleButton(Button button, boolean highlighted) {
        Context context = button.getContext();
        button.setBackgroundTintList(null);
        button.setStateListAnimator(null);
        button.setTextColor(ThorTheme.text(context));
        int accent = ThorTheme.accent(context);
        button.setBackground(ThorButtonShape.buttonStates(context,
                highlighted ? ThorTheme.pressed(context) : ThorTheme.surface(context),
                highlighted ? accent : ThorTheme.line(context), accent));
        button.setSoundEffectsEnabled(false);
        button.setHapticFeedbackEnabled(false);
    }
}
