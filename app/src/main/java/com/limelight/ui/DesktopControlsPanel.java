package com.limelight.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.TooltipCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.limelight.R;
import com.limelight.binding.input.DesktopControlsConfig;
import com.limelight.binding.video.UpscalingPolicy;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Desktop controls with local state only. The owner validates every outgoing input event. */
@SuppressLint("ViewConstructor")
public class DesktopControlsPanel extends LinearLayout {
    public enum Mode { KEYBOARD, TRACKPAD, COMBINED }
    private enum HeaderPicker { NONE, MODE, BANK }

    public interface Sink {
        void sendKeys(int[] keys);
        /** The panel sits on a phone, under the video: its buzz is on unless turned off. */
        default boolean phoneHaptics() { return false; }
        /** Nightsky: the settings were saved; the invisible trackpad over the video follows its switch. */
        default void screenPadChanged() { }
        default void sendText(String text) { }
        default void quitStream() { }
        default void saveControllerMouseSettings(com.limelight.preferences.ControllerMouseConfig config) { }
        default java.util.List<StreamMenu.Entry> streamActions() { return java.util.List.of(); }
        default void streamAction(StreamMenu.Item item) { }
        /** Held key transition. Tap-only owners retain their existing fallback. */
        default void key(int keyCode, boolean down) { if (down) sendKeys(new int[] {keyCode}); }
        default ThorStreamStats streamStats() { return ThorStreamStats.UNKNOWN; }
        /** Nightsky: the stream statistics shown on the bottom screen's trackpad, or null while there are none. */
        default CharSequence padStatsText() { return null; }
        /** Nightsky: the trackpad stats are on screen, so the stream keeps measuring them with the overlay off. */
        default void padStatsWanted(boolean wanted) { }
        /** Nightsky: the trackpad's stream stats and/or the PC GPU and frame time block, each on its own. */
        default CharSequence padStatsText(boolean stream, boolean gpu, int mode, boolean frameTime) { return stream ? padStatsText() : null; }
        default void padGpuWanted(boolean wanted) { }
        /** Nightsky: the keyboard button opens a keyboard on another screen (Remote Input's top screen). */
        default boolean keyboardOnOtherScreen() { return false; }
        default void toggleOtherScreenKeyboard() { }
        /** Nightsky: Fn changed the keys; the keyboard on the other screen is rebuilt to match. */
        default void otherScreenKeyboardChanged() { }
        default void gamepad(int control,boolean down) { }
        /** Nightsky: the panel's on-screen gamepad (Peanuts'), its whole state as an Xbox pad's. */
        default void gamepadPad(int buttons, byte leftTrigger, byte rightTrigger, short leftX, short leftY, short rightX, short rightY) { }
        /** Nightsky: the wheel page is to be a USB steering wheel on the PC, or a gamepad again. */
        default void steeringWheel(boolean usb) { }
        /** Nightsky: steering -1..1, pedals 0..1, to the PC's steering wheel; false while it has none. */
        default boolean steer(float steering, float gas, float brake) { return false; }
        /** Nightsky: the wheel page's cruise holds the gas now, or no longer: a controller's brake ends it ({@link #cruiseOff}). */
        default void cruising(boolean on) { }
        /** Nightsky: this device's motor plays the game's rumble now, so the wheel page's ticks wait. */
        default boolean rumbling() { return false; }
        /** Nightsky: the game streaming now, as 16 hex digits, for the gamepad's own layouts per game; null for none. */
        default String gamepadGame() { return null; }
        default boolean pictureFiltersAvailable() { return false; }
        default int pictureFilter(String key) { return 0; }
        default void setPictureFilter(String key,int value) { }
        default void pictureComparison(boolean original) { }
        default boolean casAvailable() { return false; }
        default UpscalingPolicy.Mode activeSharpeningMode() {
            return casAvailable() ? UpscalingPolicy.Mode.SHARPEN : UpscalingPolicy.Mode.OFF;
        }
        default UpscalingPolicy.Mode savedSharpeningMode() { return activeSharpeningMode(); }
        default void saveSharpeningMode(UpscalingPolicy.Mode mode) { }
        default boolean casEnabled() { return true; }
        default void setCasEnabled(boolean enabled) { }
        default int casIntensity() { return 50; }
        default void setCasIntensity(int percent) { }
        default void saveCasIntensity(int percent) { }
        default int sharpeningIntensity(UpscalingPolicy.Mode mode) {
            return mode == activeSharpeningMode() ? casIntensity() : 50;
        }
        default void saveSharpeningIntensity(UpscalingPolicy.Mode mode, int percent) {
            if (mode == activeSharpeningMode()) saveCasIntensity(percent);
        }
        default String casStatus() { return ""; }
        /** Callbacks run on the UI thread. Null means unavailable or cancelled. */
        default void captureRegion(android.graphics.RectF region,int maxSide,Consumer<ThorFrame> result){result.accept(null);}
        default void chooseImage(Consumer<android.graphics.Bitmap> result){result.accept(null);}
        default boolean importHotkeyImage(String profile,int slot,String binding,Runnable finished){return false;}
        default void tapScreen(ThorScreenPoint point){}
        default void pickScreenPoint(Consumer<ThorScreenPoint> result){result.accept(null);}
        default void cancelScreenPointPick(){}
        default void sendSaved(com.limelight.binding.input.KeyboardShortcuts.Shortcut saved) { sendKeys(saved.keys()); }
        /** Relative screen pixels, with panel sensitivity already applied. */
        void move(float dx, float dy);
        /** High-resolution wheel units (120 per notch); positive vertical means wheel up. */
        void scroll(float vertical, float horizontal);
        /** Moonlight mouse buttons: left=1, middle=2, right=3, back=4, forward=5. */
        void mouseButton(int button, boolean down);
        /** The PC's system: windows, linux, macos, or unknown. */
        default String hostPlatform() { return "unknown"; }
    }

    private final Sink sink;
    private final Runnable systemKeyboard, hide;
    private final DesktopControlsDialogs dialogs;
    private DesktopControlsConfig config;
    private Mode mode;
    private String bank;
    private LinearLayout header;
    private HeaderPicker headerPicker = HeaderPicker.NONE;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean wide, haptics = true, pendingWideRebuild;
    private final Runnable wideRebuild = () -> {
        if (!pendingWideRebuild) return;
        pendingWideRebuild = false;
        if (mode == Mode.COMBINED) {
            rebuild();
        }
    };
    private DesktopTrackpad trackpad;
    private ThorControlsLayout thorLayout;
    private boolean connectionActive;
    private final Set<Integer> selectedModifiers = new LinkedHashSet<>();
    private final List<MaterialButton> modifierButtons = new ArrayList<>();
    private final List<MaterialButton> mouseViews = new ArrayList<>();
    // The gesture pad and held buttons can own the same button without releasing each other.
    private final boolean[] buttonHeld = new boolean[6], padHeld = new boolean[6];
    private AlertDialog resetDialog;

    // Nightsky: docked on its own screen (the AYN Thor's bottom display) instead of floating over the stream.
    final boolean docked;

    public DesktopControlsPanel(Context context, Sink sink, Runnable systemKeyboard, Runnable hide) {
        this(context, sink, systemKeyboard, hide, false);
    }

    public DesktopControlsPanel(Context context, Sink sink, Runnable systemKeyboard, Runnable hide, boolean docked) {
        super(context);
        this.docked = docked;
        this.sink = sink;
        this.systemKeyboard = systemKeyboard;
        this.hide = hide;
        this.dialogs = new DesktopControlsDialogs(this);
        config = docked ? DesktopControlsConfig.loadDocked(context) : DesktopControlsConfig.load(context);
        mode = Mode.valueOf(config.mode.toUpperCase(Locale.ROOT));
        bank = config.bank;
        wide = context.getResources().getDisplayMetrics().widthPixels >= dp(650);
        setOrientation(VERTICAL);
        // Empty space, including cutout padding, belongs to the panel rather than the stream.
        setClickable(true);
        setFocusable(false);
        setMotionEventSplittingEnabled(true);
        setPadding(dp(4), dp(3), dp(4), dp(3));
        setElevation(dp(12));
        setContentDescription(context.getString(R.string.desktop_controls_title));
        rebuild();
    }

    /** Nightsky: the bottom screen's keyboard by itself, for Remote Input's top screen. */
    public static android.widget.LinearLayout keyboardOnly(Context context, Sink sink) {
        return ThorControlsLayout.keyboardOnly(context, sink);
    }

    /** Nightsky: the bottom screen's "Show the keyboard on the top screen" choice for Remote Input. */
    public static boolean remoteKeyboardOnTop(Context context) {
        return ThorBindings.load(context).remoteKeyboardTop;
    }

    public Mode getMode() { return mode; }
    private void saveConfiguration() {
        if (docked) config.saveDocked(getContext()); else config.save(getContext());
    }
    public DesktopControlsConfig getConfig() { return config.copy(); }
    public int getPreferredHeightDp() {
        return preferredHeightDp(wide);
    }

    private int preferredHeightDp(boolean isWide) {
        if (config.panelHeightCustomized) return config.panelHeightDp;
        // The bank selector now shares the toolbar. Return its former row to the stream,
        // without reducing the space available to the keys or changing custom heights.
        if (mode == Mode.COMBINED && !isWide) return 384;
        return mode == Mode.TRACKPAD ? config.panelHeightDp : config.panelHeightDp - 36;
    }

    public void setMode(Mode mode) {
        if (mode == null) return;
        releaseInputs();
        this.mode = mode;
        headerPicker = HeaderPicker.NONE;
        config.mode = mode.name().toLowerCase(Locale.ROOT);
        saveConfiguration();
        rebuild();
    }

    /** Reload on reopening so the standalone shortcut editor's changes become visible. */
    public void reloadConfiguration() {
        releaseInputs();
        config = docked ? DesktopControlsConfig.loadDocked(getContext()) : DesktopControlsConfig.load(getContext());
        mode = Mode.valueOf(config.mode.toUpperCase(Locale.ROOT));
        bank = config.bank;
        headerPicker = HeaderPicker.NONE;
        rebuild();
    }

    int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private int color(int attribute) { return MaterialColors.getColor(getContext(), attribute, Color.DKGRAY); }

    void applyConfig(DesktopControlsConfig draft) {
        config = draft.copy();
        saveConfiguration();
        rebuild();
    }

    void rebuild() {
        pendingWideRebuild = false;
        mainHandler.removeCallbacks(wideRebuild);
        releaseInputs();
        removeAllViews();
        modifierButtons.clear();
        mouseViews.clear();
        trackpad = null;
        if (docked) {
            setPadding(0, 0, 0, 0);
            setElevation(0);
            setBackgroundColor(Color.BLACK);
            thorLayout = new ThorControlsLayout(getContext(), config, sink, updated -> {
                config = updated.copy();
                mode = Mode.valueOf(config.mode.toUpperCase(Locale.ROOT));
                saveConfiguration();
            }, hide);
            thorLayout.setConnectionActive(connectionActive);
            addView(thorLayout, fill());
            return;
        }
        if (!bankEnabled(bank)) bank = "typing";
        // The stream's glass for what stays up while the game plays: no blur, the keys carry their own fill. The opacity
        // setting is the panel fill's alpha, as before; the keys stay opaque.
        GlassPanelDrawable background = GlassPanelDrawable.hud(getContext(), new float[] {dp(18), dp(18), dp(18), dp(18), 0, 0, 0, 0});
        background.setFillOpacity(config.opacityPercent / 100f);
        setBackground(background);
        if (docked) setBackgroundColor(Color.BLACK);
        addHeader();
        if (docked && mode != Mode.TRACKPAD) {
            HorizontalScrollView banksScroll = new HorizontalScrollView(getContext());
            banksScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout banks = new LinearLayout(getContext());
            banksScroll.addView(banks);
            addBank(banks, "typing", R.string.desktop_controls_typing);
            if (config.functionBank) addBank(banks, "function", R.string.desktop_controls_function);
            if (config.navigationBank) addBank(banks, "navigation", R.string.desktop_controls_navigation);
            if (config.numpadBank) addBank(banks, "numpad", R.string.desktop_controls_numpad);
            if (config.shortcutsBank) addBank(banks, "shortcuts", R.string.desktop_controls_shortcuts);
            addView(banksScroll, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));
        }

        LinearLayout body = new LinearLayout(getContext());
        body.setOrientation(mode == Mode.COMBINED && wide ? HORIZONTAL : VERTICAL);
        body.setMotionEventSplittingEnabled(true);
        addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        if (mode == Mode.KEYBOARD) body.addView(createKeyboard(), fill());
        else if (mode == Mode.TRACKPAD) body.addView(createPad(), fill());
        else {
            View keyboard = createKeyboard(), pad = createPad();
            if (wide) {
                if (config.leftHanded) {
                    body.addView(pad, new LayoutParams(0, LayoutParams.MATCH_PARENT, .36f));
                    body.addView(keyboard, new LayoutParams(0, LayoutParams.MATCH_PARENT, .64f));
                } else {
                    body.addView(keyboard, new LayoutParams(0, LayoutParams.MATCH_PARENT, .64f));
                    body.addView(pad, new LayoutParams(0, LayoutParams.MATCH_PARENT, .36f));
                }
            } else {
                body.addView(keyboard, new LayoutParams(LayoutParams.MATCH_PARENT, 0, .66f));
                body.addView(pad, new LayoutParams(LayoutParams.MATCH_PARENT, 0, .34f));
            }
        }
        requestLayout();
    }

    private LayoutParams fill() { return new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT); }

    private void addHeader() {
        header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));
        rebuildHeader();
    }

    private int modeTitle(Mode value) {
        switch (value) {
            case TRACKPAD: return R.string.desktop_controls_trackpad;
            case COMBINED: return R.string.desktop_controls_combined;
            default: return R.string.desktop_controls_keyboard;
        }
    }

    private int bankTitle() {
        switch (bank) {
            case "function": return R.string.desktop_controls_function;
            case "navigation": return R.string.desktop_controls_navigation;
            case "numpad": return R.string.desktop_controls_numpad;
            case "shortcuts": return R.string.desktop_controls_shortcuts;
            default: return R.string.desktop_controls_typing;
        }
    }

    private void rebuildHeader() {
        if (docked) {
            header.removeAllViews();
            for (Mode option : new Mode[] {Mode.TRACKPAD, Mode.KEYBOARD, Mode.COMBINED}) {
                int label = option == Mode.COMBINED ? R.string.thor_controls_both : modeTitle(option);
                MaterialButton choice = button(getContext().getString(label), () -> setMode(option));
                choice.setTextSize(13);
                selected(choice, mode == option);
                header.addView(choice, new LayoutParams(0, dp(48), 1));
            }
            header.addView(headerIcon(R.drawable.ic_settings, R.string.desktop_controls_customize,
                    this::showCustomization), new LayoutParams(dp(44), dp(48)));
            header.addView(headerIcon(R.drawable.ic_close, R.string.desktop_controls_hide,
                    () -> { releaseInputs(); hide.run(); }), new LayoutParams(dp(44), dp(48)));
            return;
        }
        // Inline pickers retain the stream's focus and locally selected modifiers.
        // Opening a dialog or popup here would release them on window focus loss.
        header.removeAllViews();
        if (headerPicker != HeaderPicker.NONE) {
            MaterialButton back = headerIcon(R.drawable.ic_arrow_back, R.string.sheet_back, () -> {
                headerPicker = HeaderPicker.NONE;
                rebuildHeader();
            });
            header.addView(back, new LayoutParams(dp(48), dp(48)));
        }
        if (headerPicker == HeaderPicker.MODE) {
            for (Mode choice : Mode.values()) {
                MaterialButton button = button(getContext().getString(modeTitle(choice)), () -> setMode(choice));
                button.setTextSize(12);
                button.setPadding(dp(2), 0, dp(2), 0);
                describe(button, getContext().getString(modeTitle(choice)));
                selected(button, mode == choice);
                header.addView(button, new LayoutParams(0, dp(48), 1));
            }
        } else if (headerPicker == HeaderPicker.BANK) {
            HorizontalScrollView scroll = new HorizontalScrollView(getContext());
            scroll.setHorizontalScrollBarEnabled(false);
            LinearLayout banks = new LinearLayout(getContext());
            scroll.addView(banks);
            addBank(banks, "typing", R.string.desktop_controls_typing);
            if (config.functionBank) addBank(banks, "function", R.string.desktop_controls_function);
            if (config.navigationBank) addBank(banks, "navigation", R.string.desktop_controls_navigation);
            if (config.numpadBank) addBank(banks, "numpad", R.string.desktop_controls_numpad);
            if (config.shortcutsBank) addBank(banks, "shortcuts", R.string.desktop_controls_shortcuts);
            header.addView(scroll, new LayoutParams(0, dp(48), 1));
        } else {
            addSelector(modeTitle(mode), R.string.desktop_controls_choose_mode, HeaderPicker.MODE);
            if (mode != Mode.TRACKPAD) {
                addSelector(bankTitle(), R.string.desktop_controls_choose_bank, HeaderPicker.BANK);
            }
            MaterialButton phone = headerIcon(R.drawable.ic_keyboard, R.string.desktop_controls_system_keyboard,
                    () -> { releaseInputs(); systemKeyboard.run(); });
            header.addView(phone, new LayoutParams(dp(48), dp(48)));
            MaterialButton settings = headerIcon(R.drawable.ic_settings, R.string.desktop_controls_customize,
                    this::showCustomization);
            header.addView(settings, new LayoutParams(dp(48), dp(48)));
        }
        MaterialButton close = headerIcon(R.drawable.ic_close, R.string.desktop_controls_hide,
                () -> { releaseInputs(); hide.run(); });
        header.addView(close, new LayoutParams(dp(48), dp(48)));
    }

    private MaterialButton headerIcon(int icon, int description, Runnable action) {
        MaterialButton button = button("", action);
        button.setIconResource(icon);
        button.setIconSize(dp(24));
        button.setIconPadding(0);
        button.setIconTint(button.getTextColors());
        button.setPadding(0, 0, 0, 0);
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        describe(button, getContext().getString(description));
        return button;
    }

    private void addSelector(int title, int description, HeaderPicker picker) {
        String label = getContext().getString(title);
        MaterialButton selector = button(label, () -> {
            headerPicker = picker;
            rebuildHeader();
        });
        selector.setTextSize(12);
        selector.setIconResource(R.drawable.ic_expand_more);
        selector.setIconSize(dp(18));
        selector.setIconPadding(dp(4));
        selector.setIconTint(selector.getTextColors());
        selector.setIconGravity(MaterialButton.ICON_GRAVITY_END);
        describe(selector, getContext().getString(description, label));
        header.addView(selector, new LayoutParams(0, dp(48), 1));
    }

    private void describe(View view, String text) {
        view.setContentDescription(text);
        TooltipCompat.setTooltipText(view, text);
    }

    private LinearLayout createKeyboard() {
        LinearLayout keyboard = new LinearLayout(getContext());
        keyboard.setOrientation(VERTICAL);
        ScrollView scroll = new ScrollView(getContext());
        scroll.setFillViewport(docked);
        keyboard.addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout keys = new LinearLayout(getContext());
        keys.setOrientation(VERTICAL);
        scroll.addView(keys, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        DesktopControlsKeyBanks.populate(this, keys, bank);
        return keyboard;
    }

    private boolean bankEnabled(String value) {
        switch (value) {
            case "typing": return true;
            case "function": return config.functionBank;
            case "navigation": return config.navigationBank;
            case "numpad": return config.numpadBank;
            case "shortcuts": return config.shortcutsBank;
            default: return false;
        }
    }

    private void addBank(LinearLayout parent, String name, int title) {
        MaterialButton button = button(getContext().getString(title), () -> {
            // Changing key banks keeps local modifiers, so Ctrl then Function then F4 is possible.
            Set<Integer> modifiers = new LinkedHashSet<>(selectedModifiers);
            releaseInputs();
            bank = name;
            config.bank = name;
            saveConfiguration();
            headerPicker = HeaderPicker.NONE;
            rebuild();
            selectedModifiers.addAll(modifiers);
            updateModifiers();
        });
        button.setTextSize(docked ? 14 : 12);
        selected(button, name.equals(bank));
        parent.addView(button, new LayoutParams(LayoutParams.WRAP_CONTENT, dp(48)));
    }

    LinearLayout keyRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        // A dedicated screen can grow its keys to use the available height; long banks still scroll.
        parent.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, dp(config.keyHeightDp), docked ? 1 : 0));
        return row;
    }

    MaterialButton key(LinearLayout row, String label, int code) { return key(row, label, code, 1); }
    MaterialButton key(LinearLayout row, String label, int code, float weight) {
        MaterialButton button = button(label, () -> {
            int[] keys = new int[selectedModifiers.size() + 1];
            int index = 0;
            for (int modifier : selectedModifiers) keys[index++] = modifier;
            keys[index] = code;
            sink.sendKeys(keys);
            if (!config.lockModifiers) resetModifiers();
        });
        addKeyView(row, button, weight);
        return button;
    }

    /** Ctrl+Alt+Del opens Windows' security screen. A Linux desktop logs out with it. */
    boolean offersSecurityScreen() {
        String platform = sink.hostPlatform();
        return !"linux".equals(platform) && !"macos".equals(platform);
    }

    void sendSaved(com.limelight.binding.input.KeyboardShortcuts.Shortcut saved) {
        sink.sendSaved(saved);
        if (!config.lockModifiers) resetModifiers();
    }

    void sendChord(int[] keys) {
        sink.sendKeys(keys.clone());
        if (!config.lockModifiers) resetModifiers();
    }

    void modifier(LinearLayout row, String label, int code) {
        MaterialButton button = button(label, () -> {
            if (!selectedModifiers.remove(code)) selectedModifiers.add(code);
            updateModifiers();
        });
        button.setTag(code);
        button.setContentDescription(getContext().getString(R.string.desktop_controls_modifier_action, label));
        androidx.appcompat.widget.TooltipCompat.setTooltipText(button,
                getContext().getString(R.string.desktop_controls_modifier_action, label));
        button.setOnLongClickListener(view -> {
            sink.sendKeys(new int[] {code});
            resetModifiers();
            return true;
        });
        modifierButtons.add(button);
        addKeyView(row, button, 1.2f);
    }

    private void updateModifiers() {
        for (MaterialButton button : modifierButtons) {
            boolean checked = selectedModifiers.contains((Integer) button.getTag());
            selected(button, checked);
            button.setContentDescription(checked ? getContext().getString(R.string.desktop_controls_selected_modifier,
                    button.getText()) : getContext().getString(R.string.desktop_controls_modifier_action, button.getText()));
        }
    }

    public void resetModifiers() {
        selectedModifiers.clear();
        updateModifiers();
    }

    void addKeyView(LinearLayout row, MaterialButton button, float weight) {
        float opacity = Math.max(0f, Math.min(1f, config.opacityPercent / 100f));
        button.setTypeface(AppTheme.strongFace(getContext()));
        button.setTextSize(docked ? 14 : 12);
        button.setPadding(0, 0, 0, 0);
        button.setBackgroundTintList(null);
        GlassControlDrawable keyBg = new GlassControlDrawable(getContext(), GlassControlDrawable.Kind.KEY, dp(7));
        keyBg.setFillOpacity(opacity);
        button.setBackground(keyBg);
        applyKeyLabelStyle(button, false, opacity);
        button.setStateListAnimator(null);
        LayoutParams params = new LayoutParams(0, LayoutParams.MATCH_PARENT, weight);
        params.setMargins(dp(1), dp(2), dp(1), dp(2));
        row.addView(button, params);
        // A key answers the finger going down, like the PC keyboard's and the mouse buttons here; the click still sends it.
        button.setOnTouchListener((view, event) -> {
            if (haptics && event.getActionMasked() == MotionEvent.ACTION_DOWN) Haptics.perform(view, Haptics.Kind.KEY);
            return false;
        });
    }

    private void applyKeyLabelStyle(MaterialButton button, boolean selected, float opacity) {
        int baseColor = selected
                ? MaterialColors.getColor(StreamGlass.themed(getContext()), R.attr.glassOnSelected, 0)
                : ContextCompat.getColor(getContext(), AppTheme.isHighContrast(getContext())
                        ? R.color.nj_hc_color_label : R.color.nj_color_label);
        float labelAlpha = Math.max(0.75f, opacity);
        int alpha = Math.round(Color.alpha(baseColor) * labelAlpha);
        button.setTextColor(androidx.core.graphics.ColorUtils.setAlphaComponent(baseColor, alpha));
        if (opacity < 0.99f) {
            button.setShadowLayer(dp(2), 0f, dp(1), 0xCC000000);
        } else {
            button.setShadowLayer(0f, 0f, 0f, 0);
        }
    }

    MaterialButton button(String title, Runnable action) {
        MaterialButton button = new MaterialButton(getContext(), null, androidx.appcompat.R.attr.borderlessButtonStyle);
        button.setText(title);
        button.setAllCaps(false);
        button.setSingleLine(true);
        button.setEllipsize(android.text.TextUtils.TruncateAt.END);
        button.setMinWidth(0); button.setMinimumWidth(0);
        button.setMinHeight(0); button.setMinimumHeight(0);
        button.setInsetTop(0); button.setInsetBottom(0);
        button.setCornerRadius(dp(7));
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setFocusable(false); // Keep Android IME focus on the stream view.
        button.setTextColor(color(com.google.android.material.R.attr.colorOnSurface));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private void selected(MaterialButton button, boolean selected) {
        button.setSelected(selected);
        if (button.getBackground() instanceof GlassControlDrawable) {
            // A key's own drawable shows it selected.
            applyKeyLabelStyle(button, selected, Math.max(0f, Math.min(1f, config.opacityPercent / 100f)));
            return;
        }
        button.setBackgroundTintList(ColorStateList.valueOf(selected ?
                color(com.google.android.material.R.attr.colorPrimaryContainer) : Color.TRANSPARENT));
        button.setTextColor(color(selected ? com.google.android.material.R.attr.colorOnPrimaryContainer :
                com.google.android.material.R.attr.colorOnSurface));
    }

    private LinearLayout createPad() {
        LinearLayout pad = new LinearLayout(getContext());
        pad.setOrientation(VERTICAL);
        pad.setClickable(true);
        pad.setFocusable(false);
        pad.setPadding(dp(4), dp(3), dp(4), dp(3));
        trackpad = new DesktopTrackpad(getContext(), config, new DesktopTrackpad.Sink() {
            @Override public void move(float dx, float dy) { sink.move(dx, dy); }
            @Override public void scroll(float vertical, float horizontal) { sink.scroll(vertical, horizontal); }
            @Override public void mouseButton(int button, boolean down) { mouse(button, down, true); }
        });
        trackpad.setHaptics(haptics);
        pad.addView(trackpad, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        if (config.mouseButtons) {
            LinearLayout buttons = new LinearLayout(getContext());
            buttons.setMotionEventSplittingEnabled(true);
            pad.addView(buttons, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));
            if (config.extraButtons) mouseButton(buttons, "‹", R.string.desktop_controls_back_button, 4);
            mouseButton(buttons, docked ? "Left click" : "L", R.string.desktop_controls_left_button, 1);
            if (config.middleButton) mouseButton(buttons, docked ? "Middle" : "M", R.string.desktop_controls_middle_button, 2);
            mouseButton(buttons, docked ? "Right click" : "R", R.string.desktop_controls_right_button, 3);
            if (config.extraButtons) mouseButton(buttons, "›", R.string.desktop_controls_forward_button, 5);
        }
        return pad;
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called on release; direct accessibility clicks also send input.
    private void mouseButton(LinearLayout parent, String label, int description, int code) {
        boolean[] touchClick = {false};
        int[] pointer = {-1};
        MaterialButton button = button(label, () -> {
            if (!touchClick[0]) {
                mouse(code, true, false);
                mouse(code, false, false);
            }
        });
        button.setTextSize(16);
        if (docked) {
            button.setBackgroundTintList(ColorStateList.valueOf(color(com.google.android.material.R.attr.colorSurfaceContainerHigh)));
            button.setStrokeWidth(dp(1));
            button.setStrokeColor(ColorStateList.valueOf(color(com.google.android.material.R.attr.colorOutlineVariant)));
        }
        button.setContentDescription(getContext().getString(description));
        button.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pointer[0] = event.getPointerId(0);
                    view.setPressed(true);
                    mouse(code, true, false);
                    if (haptics) Haptics.perform(view, Haptics.Kind.CLICK);
                    return true;
                case MotionEvent.ACTION_UP:
                    mouse(code, false, false);
                    pointer[0] = -1;
                    view.setPressed(false);
                    if ((event.getFlags() & MotionEvent.FLAG_CANCELED) == 0) {
                        touchClick[0] = true;
                        try { view.performClick(); } finally { touchClick[0] = false; }
                    }
                    return true;
                case MotionEvent.ACTION_POINTER_UP:
                    if (event.getPointerId(event.getActionIndex()) != pointer[0]) return true;
                    // Fall through: the owning finger lifted while another remains.
                case MotionEvent.ACTION_CANCEL:
                    mouse(code, false, false);
                    pointer[0] = -1;
                    view.setPressed(false);
                    return true;
                default: return true;
            }
        });
        mouseViews.add(button);
        LayoutParams buttonParams = new LayoutParams(0, dp(48), 1);
        if (docked) buttonParams.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(button, buttonParams);
    }

    private void mouse(int button, boolean down, boolean fromPad) {
        if (button < 1 || button >= buttonHeld.length) return;
        boolean before = buttonHeld[button] || padHeld[button];
        (fromPad ? padHeld : buttonHeld)[button] = down;
        boolean after = buttonHeld[button] || padHeld[button];
        if (before != after) sink.mouseButton(button, after);
    }

    /** Whether the trackpad's taps and the mouse buttons vibrate: the stream's Vibrate on press. */
    public void setHaptics(boolean haptics) {
        this.haptics = haptics;
        if (trackpad != null) trackpad.setHaptics(haptics);
    }

    /** Nightsky: a brake was pressed on a controller. */
    public void cruiseOff() { if (thorLayout != null) thorLayout.cruiseOff(); }

    public void releaseInputs() {
        if (thorLayout != null) thorLayout.releaseInputs();
        if (trackpad != null) trackpad.releaseInputs();
        for (int button = 1; button < buttonHeld.length; button++) {
            boolean down = buttonHeld[button] || padHeld[button];
            buttonHeld[button] = padHeld[button] = false;
            if (down) sink.mouseButton(button, false);
        }
        for (MaterialButton button : mouseViews) button.setPressed(false);
        resetModifiers();
    }

    public void showCustomization() {
        if (docked) {
            if (thorLayout != null) thorLayout.showSettings();
            return;
        }
        dialogs.showCustomization(config);
    }

    public void setConnectionActive(boolean active) {
        connectionActive = active;
        if (thorLayout != null) thorLayout.setConnectionActive(active);
    }

    /** Nightsky: the controls panel's gamepad from the stream menu (edit: and its layout editor) */
    public void gamepad(boolean on, boolean edit) { if (thorLayout != null) thorLayout.setGamepad(on, edit); }

    void editShortcuts() {
        dialogs.editShortcuts();
    }

    void confirmReset() {
        resetDialog = new NavigationDialogBuilder(getContext()).startOnCancel().setTitle(R.string.desktop_controls_reset_title)
                .setMessage(R.string.desktop_controls_reset_message)
                .setPositiveButton(R.string.desktop_controls_reset, (dialog, which) -> {
                    config = new DesktopControlsConfig();
                    if (docked) {
                        config.mode = "trackpad";
                        config.keyHeightDp = 48;
                        config.opacityPercent = 100;
                        config.holdToDrag = true;
                    }
                    saveConfiguration();
                    mode = docked ? Mode.TRACKPAD : Mode.KEYBOARD;
                    bank = "typing";
                    rebuild();
                }).setNegativeButton(android.R.string.cancel, null).create();
        resetDialog.setOnDismissListener(dialog -> resetDialog = null);
        StreamGlass.show(resetDialog);
    }

    void addSlider(LinearLayout fields, int label, int initial, int minimum, int maximum, IntConsumer changed) {
        TextView title = new TextView(getContext());
        title.setText(getContext().getString(label, initial));
        title.setPadding(dp(4), dp(8), 0, 0);
        fields.addView(title);
        StepSlider slider = new StepSlider(getContext());
        slider.setMax(maximum - minimum);
        slider.setPosition(initial - minimum);
        slider.setContentDescription(title.getText());
        slider.setPositionText(progress -> valueOf(getContext().getString(label, minimum + progress), minimum + progress));
        slider.setOnPositionChangeListener((bar, progress) -> {
            int value = minimum + progress;
            changed.accept(value);
            title.setText(getContext().getString(label, value));
            bar.setContentDescription(title.getText());
        });
        fields.addView(slider, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));
    }

    /** The value and its unit out of a slider's title, {@code 40 dp} out of {@code Key height: 40 dp}. */
    static String valueOf(String title, int value) {
        int at = title.lastIndexOf(String.valueOf(value));
        return at < 0 ? String.valueOf(value) : title.substring(at).trim();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        boolean nowWide = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
                ? wide : MeasureSpec.getSize(widthMeasureSpec) >= dp(650);
        if (wide != nowWide) {
            wide = nowWide;
            if (mode == Mode.COMBINED && !pendingWideRebuild) {
                pendingWideRebuild = true;
                mainHandler.post(wideRebuild);
            }
        }
        int preferredPx = dp(preferredHeightDp(nowWide));
        int available = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED
                ? preferredPx : MeasureSpec.getSize(heightMeasureSpec);
        // Nightsky: docked under the split screen's video or on the bottom screen, the panel fills its place.
        int height = docked ? available : Math.min(preferredPx, available);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus) releaseInputs();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE && selectedModifiers != null) releaseInputs();
    }

    @Override protected void onDetachedFromWindow() {
        pendingWideRebuild = false;
        mainHandler.removeCallbacks(wideRebuild);
        releaseInputs();
        dialogs.dismissAll();
        if (resetDialog != null) resetDialog.dismiss();
        super.onDetachedFromWindow();
    }
}
