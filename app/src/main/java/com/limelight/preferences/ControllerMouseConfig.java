package com.limelight.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.preferences.PreferenceConfiguration.AnalogStickForScrolling;

import java.util.Locale;

/** Controller mouse settings shared by both stream displays. */
public record ControllerMouseConfig(AnalogStickForScrolling scrollStick, int pointerSpeed,
                                    int scrollSpeed, Button left, Button right, Button middle,
                                    boolean invertScroll, int stickDeadzone) {
    public static final int MIN_SPEED = 25;
    public static final int MAX_SPEED = 400;
    public static final int MAX_DEADZONE = 50;

    public enum Button {
        NONE(0, "Unassigned"), A(ControllerPacket.A_FLAG, "A"), B(ControllerPacket.B_FLAG, "B"),
        X(ControllerPacket.X_FLAG, "X"), Y(ControllerPacket.Y_FLAG, "Y"),
        LB(ControllerPacket.LB_FLAG, "LB / L1"), RB(ControllerPacket.RB_FLAG, "RB / R1"),
        LS(ControllerPacket.LS_CLK_FLAG, "Left stick click"), RS(ControllerPacket.RS_CLK_FLAG, "Right stick click");

        public final int flag;
        public final String label;
        Button(int flag, String label) {
            this.flag = flag;
            this.label = label;
        }
    }

    public static final ControllerMouseConfig DEFAULT =
            new ControllerMouseConfig(AnalogStickForScrolling.RIGHT, 100, 100, Button.A, Button.B, Button.NONE, false, 25);

    public ControllerMouseConfig {
        if (scrollStick == null) scrollStick = AnalogStickForScrolling.RIGHT;
        pointerSpeed = Math.max(MIN_SPEED, Math.min(MAX_SPEED, pointerSpeed));
        scrollSpeed = Math.max(MIN_SPEED, Math.min(MAX_SPEED, scrollSpeed));
        stickDeadzone = Math.max(0, Math.min(MAX_DEADZONE, stickDeadzone));
        if (right == left) right = Button.NONE;
        if (middle == left || middle == right) middle = Button.NONE;
    }

    public int verticalScrollDirection() {
        return invertScroll ? -1 : 1;
    }

    public boolean uses(Button button) {
        return left == button || right == button || middle == button;
    }

    public static ControllerMouseConfig load(Context context) {
        return load(context, PreferenceConfiguration.getAnalogStickForScrollingValue(context));
    }

    public static ControllerMouseConfig load(Context context, AnalogStickForScrolling scrollStick) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return new ControllerMouseConfig(scrollStick,
                prefs.getInt("controller_mouse_speed", DEFAULT.pointerSpeed),
                prefs.getInt("controller_mouse_scroll_speed", DEFAULT.scrollSpeed),
                button(prefs, "controller_mouse_left", DEFAULT.left), button(prefs, "controller_mouse_right", DEFAULT.right),
                button(prefs, "controller_mouse_middle", DEFAULT.middle),
                prefs.getBoolean("controller_mouse_invert_scroll", DEFAULT.invertScroll),
                prefs.getInt("controller_mouse_stick_deadzone", DEFAULT.stickDeadzone));
    }

    private static Button button(SharedPreferences prefs, String key, Button fallback) {
        try {
            return Button.valueOf(prefs.getString(key, fallback.name()));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    public void save(Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(PreferenceConfiguration.ANALOG_SCROLLING_PREF_STRING, scrollStick.name().toLowerCase(Locale.ROOT))
                .putInt("controller_mouse_speed", pointerSpeed).putInt("controller_mouse_scroll_speed", scrollSpeed)
                .putString("controller_mouse_left", left.name()).putString("controller_mouse_right", right.name())
                .putString("controller_mouse_middle", middle.name())
                .putBoolean("controller_mouse_invert_scroll", invertScroll)
                .putInt("controller_mouse_stick_deadzone", stickDeadzone).apply();
    }
}
