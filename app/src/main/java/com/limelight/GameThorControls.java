package com.limelight;

import com.limelight.binding.video.UpscalingPolicy;
import com.limelight.preferences.ThorCasSettings;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.preference.PreferenceManager;
import android.view.Display;
import android.view.WindowManager;
import android.widget.Toast;
import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.graphics.RectF;
import com.limelight.ui.ThorFrame;
import com.limelight.ui.ThorImageImportActivity;
import com.limelight.ui.ThorScreenPoint;
import com.limelight.ui.StreamView;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewGroup;
import java.util.function.Consumer;

import com.limelight.binding.input.DesktopControlsConfig;
import com.limelight.ui.DesktopControlsPanel;
import com.limelight.ui.NavigationDialogBuilder;
import com.limelight.ui.ThorControlsPresentation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The stream owns the second-screen window, input permission checks and lifecycle. */
final class GameThorControls {
    static final String ENABLED = "thor_controls_enabled";
    static final String DISPLAY = "thor_controls_display";
    private final Game game;
    private ThorControlsPresentation presentation;
    private boolean hiddenForStreamMenu;
    private static final int IMAGE_REQUEST=0x5448;
    private Runnable imageFinished;
    private boolean imagePipSuppressed;
    private com.limelight.ui.ThorImageBrowserDialog imageBrowser;
    private boolean destroyed;
    private final GameScreenTap screenTap;
    private Consumer<ThorScreenPoint> pointResult;
    private boolean pointCancelled;

    GameThorControls(Game game) { this.game = game;screenTap=new GameScreenTap(game); }

    private SharedPreferences prefs() { return PreferenceManager.getDefaultSharedPreferences(game); }

    List<Display> candidates() {
        List<Display> result = new ArrayList<>();
        DisplayManager manager = (DisplayManager) game.getSystemService(Context.DISPLAY_SERVICE);
        int activity = game.getWindowManager().getDefaultDisplay().getDisplayId();
        int video = game.videoOutput.getVideoDisplay().getDisplayId();
        for (Display display : manager.getDisplays()) {
            if (eligible(display.getDisplayId(), activity, video, display.isValid())) result.add(display);
        }
        return result;
    }

    static boolean eligible(int display, int activity, int video, boolean valid) {
        return valid && display != activity && display != video;
    }

    static boolean isThor(String manufacturer, String model) {
        return ((manufacturer == null ? "" : manufacturer) + " " + (model == null ? "" : model))
                .toLowerCase(Locale.ROOT).contains("thor");
    }

    boolean isAvailable() { return splitWanted() || (!videoUsesSecondScreen() && !candidates().isEmpty()); }

    private boolean videoUsesSecondScreen() {
        // A side of a split screen has no room for the controls panel, and two of them would fight over the second screen.
        return game.dualScreenStarted || DualScreen.isSecond(game.getIntent()) || game instanceof GameSplitSide;
    }
    boolean hasControlsWindow() { return presentation != null; }

    boolean isVisible() { return !hiddenForStreamMenu && presentation != null && presentation.isShowing(); }

    /** True while a panel that can send input is up: on its own screen, or under the video in the portrait split. */
    boolean acceptsInput() {
        return isVisible() || (inlinePanel != null && inlineHolder != null && inlineHolder.getVisibility() == View.VISIBLE);
    }

    private boolean hideForStreamMenuEnabled() {
        return DesktopControlsConfig.loadDocked(game).hideForStreamMenu;
    }

    void hideForStreamMenu() {
        if (!isVisible() || !hideForStreamMenuEnabled()) return;
        ThorControlsPresentation window = presentation;
        hiddenForStreamMenu = true;
        releaseInputs();
        if (presentation == window) {
            window.setActive(false);
            window.hide();
        }
    }

    void restoreAfterStreamMenu() {
        if (!hiddenForStreamMenu || game.streamMenu != null || !game.foreground ||
                !game.connected || game.isFinishing()) return;
        hiddenForStreamMenu = false;
        if (presentation == null) return;
        try {
            presentation.show();
            updateStatus();
        } catch (WindowManager.InvalidDisplayException | WindowManager.BadTokenException | SecurityException e) {
            dismiss();
        }
    }

    // Nightsky: on a phone held upright the same panel sits under the video, in the stream's own window, instead of
    // on a second display. The stream's area shrinks by the panel's height (AdaptiveLayout.setExtraBottom).
    // No space between the video and the panel's top line.
    static final int SPLIT_GAP_DP = 0;
    private View inlineHolder;
    private DesktopControlsPanel inlinePanel;
    private View.OnLayoutChangeListener inlineLayout;
    // Nightsky: the video is fitted into the room above the panel and can leave a few black pixels under it; the panel
    // reaches up over them (inlineExtend pixels) so its top line meets the picture.
    private int inlineExtend, inlineBaseHeight, inlineLineHeight;
    private android.view.ViewTreeObserver.OnGlobalLayoutListener gapListener;

    private void closeVideoGap() {
        View holder = inlineHolder;
        DesktopControlsPanel panel = inlinePanel;
        com.limelight.ui.StreamView video = game.renderView != null ? game.renderView : game.streamView;
        if (holder == null || panel == null || video == null || inlineBaseHeight <= 0 || holder.getHeight() <= 0) return;
        android.graphics.RectF bounds = video.videoBoundsOnScreen();
        if (bounds == null || bounds.height() <= 0) return;
        int[] at = new int[2];
        holder.getLocationOnScreen(at);
        int baseTop = at[1] + inlineExtend;
        float limit = 24 * game.getResources().getDisplayMetrics().density;
        float gap = baseTop - bounds.bottom;
        int extend = gap > 0 && gap <= limit ? Math.round(gap) : 0;
        if (extend == inlineExtend) return;
        inlineExtend = extend;
        android.widget.FrameLayout.LayoutParams params = (android.widget.FrameLayout.LayoutParams) holder.getLayoutParams();
        params.height = inlineBaseHeight + extend;
        holder.setLayoutParams(params);
        android.widget.FrameLayout.LayoutParams panelParams = (android.widget.FrameLayout.LayoutParams) panel.getLayoutParams();
        panelParams.topMargin = inlineLineHeight + extend;
        panel.setLayoutParams(panelParams);
    }
    private boolean inlineClosed;
    private boolean inlineWasActive = true;

    boolean isInline() { return inlinePanel != null; }

    /** The window turned or changed shape: a panel closed by its own button comes back when the phone turns. */
    void onConfigurationChanged() {
        inlineClosed = false;
        autoShow();
    }

    /** The portrait split screen applies now: the setting is on and the phone is held upright. */
    private boolean splitWanted() {
        return !destroyed && game.prefConfig != null && game.prefConfig.phoneSplitControls &&
                !videoUsesSecondScreen() && !game.isFinishing() &&
                game.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT &&
                !(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && game.isInPictureInPictureMode());
    }

    /** True while the portrait split screen is in force, whether or not its panel is up yet. */
    private boolean syncInline() {
        boolean wanted = splitWanted();
        if (!wanted) {
            removeInline();
            return false;
        }
        if (inlineClosed) return true;
        if (inlinePanel != null) {
            applyInlineSize();
            updateStatus();
            return true;
        }
        if (!game.foreground || !game.connected || game.conn == null || !game.conn.canSendInput()) return true;
        ViewGroup content = game.findViewById(android.R.id.content);
        if (content == null) return true;
        android.content.Context themed = new android.view.ContextThemeWrapper(game, R.style.Theme_Nightjar_ThorControls);
        DesktopControlsPanel panel = new DesktopControlsPanel(themed, sink(), () -> { }, () -> {
            inlineClosed = true;
            removeInline();
        }, true);
        android.widget.FrameLayout holder = new android.widget.FrameLayout(themed);
        holder.setBackgroundColor(ThorControlsPresentation.background(themed));
        holder.setClickable(true);
        // The stream keeps the keyboard focus, so a hardware keyboard still reaches it.
        holder.setFocusable(false);
        holder.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        // A subtle 1 dp line in the theme's divider colour along the panel's top edge, between the video and the keys.
        int lineHeight = Math.max(1, Math.round(game.getResources().getDisplayMetrics().density));
        android.widget.FrameLayout.LayoutParams panelParams = new android.widget.FrameLayout.LayoutParams(-1, -1);
        panelParams.topMargin = lineHeight;
        inlineLineHeight = lineHeight;
        inlineExtend = 0;
        holder.addView(panel, panelParams);
        View topLine = new View(themed);
        topLine.setBackgroundColor(ThorControlsPresentation.line(themed));
        topLine.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        holder.addView(topLine, new android.widget.FrameLayout.LayoutParams(-1, lineHeight, android.view.Gravity.TOP));
        content.addView(holder, new android.widget.FrameLayout.LayoutParams(-1, 1, android.view.Gravity.BOTTOM));
        inlineHolder = holder;
        inlinePanel = panel;
        gapListener = this::closeVideoGap;
        holder.getViewTreeObserver().addOnGlobalLayoutListener(gapListener);
        inlineWasActive = true;
        inlineLayout = (v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot) applyInlineSize();
        };
        content.addOnLayoutChangeListener(inlineLayout);
        applyInlineSize();
        updateStatus();
        return true;
    }

    private void applyInlineSize() {
        View holder = inlineHolder;
        if (holder == null) return;
        holder.post(() -> {
            ViewGroup content = game.findViewById(android.R.id.content);
            if (inlineHolder != holder || content == null || content.getHeight() <= 0) return;
            int height = Math.round(content.getHeight() * game.prefConfig.phoneSplitSize / 100f);
            int gap = Math.round(SPLIT_GAP_DP * game.getResources().getDisplayMetrics().density);
            android.widget.FrameLayout.LayoutParams params = (android.widget.FrameLayout.LayoutParams) holder.getLayoutParams();
            // The panel sits in the room AdaptiveLayout keeps under the video, below the root's padding.
            inlineBaseHeight = height;
            if (params.height != height + inlineExtend || params.bottomMargin != -(height + gap)) {
                params.height = height + inlineExtend;
                params.bottomMargin = -(height + gap);
                holder.setLayoutParams(params);
            }
            // The panel stops above the navigation gesture bar (the pill), which stays clear below it.
            int nav = navigationBarHeight(content);
            if (game.adaptiveLayout != null) {
                game.adaptiveLayout.setClearCutoutTop(game.prefConfig.phoneSplitClearCutout);
                game.adaptiveLayout.setExtraBottom(height + gap + nav);
            }
            followScreenCurve(holder, content, nav);
            syncScreenPad(content, height + gap + nav);
        });
    }

    // Nightsky: the invisible trackpad and scroll pads over the bottom of the video, when the panel's settings ask for them.
    private View screenPad;

    private void syncScreenPad(ViewGroup content, int below) {
        boolean wanted = inlineHolder != null && com.limelight.ui.ScreenPad.enabled(game);
        if (!wanted) {
            removeScreenPad();
            return;
        }
        if (screenPad == null) {
            android.content.Context themed = new android.view.ContextThemeWrapper(game, R.style.Theme_Nightjar_ThorControls);
            com.limelight.ui.ScreenPad pad = new com.limelight.ui.ScreenPad(themed, new com.limelight.ui.DesktopTrackpad.Sink() {
                @Override public void move(float dx, float dy) { sink().move(dx, dy); }
                @Override public void scroll(float v, float h) { sink().scroll(v, h); }
                @Override public void mouseButton(int button, boolean down) { sink().mouseButton(button, down); }
            });
            content.addView(pad, new android.widget.FrameLayout.LayoutParams(-1, 1, android.view.Gravity.BOTTOM));
            screenPad = pad;
        }
        int area = content.getHeight() - content.getPaddingTop() - below;
        android.widget.FrameLayout.LayoutParams params = (android.widget.FrameLayout.LayoutParams) screenPad.getLayoutParams();
        int height = Math.max(0, Math.round(area * com.limelight.ui.ScreenPad.VIDEO_SHARE));
        // Its bottom edge is the video area's: the root's bottom padding already keeps the panel's room clear.
        if (params.height != height) {
            params.height = height;
            screenPad.setLayoutParams(params);
        }
    }

    private void removeScreenPad() {
        if (screenPad == null) return;
        ViewGroup parent = (ViewGroup) screenPad.getParent();
        if (parent != null) parent.removeView(screenPad);
        screenPad = null;
    }

    // The panel's bottom corners follow the phone's own screen corners (Android 12 and newer report their radius).
    static int navigationBarHeight(View content) {
        android.view.WindowInsets platform = content.getRootWindowInsets();
        if (platform == null) return 0;
        androidx.core.view.WindowInsetsCompat insets = androidx.core.view.WindowInsetsCompat.toWindowInsetsCompat(platform, content);
        return com.limelight.ui.SplitScreenShape.clearance(
                Math.max(insets.getInsetsIgnoringVisibility(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom,
                        insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.mandatorySystemGestures()).bottom),
                content.getResources().getDisplayMetrics().density);
    }

    private void followScreenCurve(View holder, View content, int navigationBar) {
        curveRadius = shapeToScreen(holder, content, navigationBar);
        curveButtons();
    }

    /** Gives the panel's holder the screen's bottom corners and keeps its keys clear of them; the corners' radius. */
    static int shapeToScreen(View holder, View content, int navigationBar) {
        int radius = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            android.view.WindowInsets insets = content.getRootWindowInsets();
            if (insets != null) {
                android.view.RoundedCorner left = insets.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_LEFT);
                android.view.RoundedCorner right = insets.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_RIGHT);
                radius = Math.max(left == null ? 0 : left.getRadius(), right == null ? 0 : right.getRadius());
            }
        }
        // The panel ends above the navigation bar, so its own corners need only what is left of the curve.
        final int corner = Math.max(0, radius - navigationBar);
        // A rounded rectangle that reaches up past the panel's top rounds only its bottom corners.
        holder.setOutlineProvider(corner <= 0 ? ViewOutlineProvider.BACKGROUND : new ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, -corner, view.getWidth(), view.getHeight(), corner);
            }
        });
        holder.setClipToOutline(corner > 0);
        // Keys keep clear of the curve.
        holder.setPadding(0, 0, 0, Math.round(corner * .3f));
        return radius;
    }

    private int curveRadius;
    private android.view.ViewTreeObserver.OnGlobalLayoutListener curveListener;

    // The buttons in the bottom corners curve with the screen too, in every theme.
    private void curveButtons() {
        if (inlineHolder == null) return;
        if (curveListener == null) {
            curveListener = () -> { if (inlinePanel != null) com.limelight.ui.ScreenCurve.apply(inlinePanel, curveRadius); };
            inlineHolder.getViewTreeObserver().addOnGlobalLayoutListener(curveListener);
        }
        com.limelight.ui.ScreenCurve.apply(inlinePanel, curveRadius);
    }

    private void removeInline() {
        removeScreenPad();
        View holder = inlineHolder;
        DesktopControlsPanel panel = inlinePanel;
        inlineHolder = null;
        inlinePanel = null;
        if (holder != null && curveListener != null && holder.getViewTreeObserver().isAlive()) {
            holder.getViewTreeObserver().removeOnGlobalLayoutListener(curveListener);
        }
        curveListener = null;
        if (holder != null && gapListener != null && holder.getViewTreeObserver().isAlive()) {
            holder.getViewTreeObserver().removeOnGlobalLayoutListener(gapListener);
        }
        gapListener = null;
        inlineExtend = 0;
        ViewGroup content = game.findViewById(android.R.id.content);
        if (content != null && inlineLayout != null) content.removeOnLayoutChangeListener(inlineLayout);
        inlineLayout = null;
        if (panel != null) panel.releaseInputs();
        if (holder != null && holder.getParent() instanceof ViewGroup parent) parent.removeView(holder);
        if (game.adaptiveLayout != null) {
            game.adaptiveLayout.setExtraBottom(0);
            game.adaptiveLayout.setClearCutoutTop(false);
        }
        if (panel != null) game.keyboardInput.releaseThorKeys();
    }

    void autoShow() {
        if (syncInline()) return;
        if (!game.foreground || !game.connected || game.isFinishing() || game.conn == null ||
                !game.conn.canSendInput() || videoUsesSecondScreen() || imagePipSuppressed || hasControlsWindow() ||
                !prefs().getBoolean(ENABLED, true) || (game.streamMenu != null && hideForStreamMenuEnabled())) return;
        // Other devices may opt in from the stream menu; a TV/monitor is never auto-used on them.
        if (!isThor(Build.MANUFACTURER, Build.MODEL) && !prefs().contains(DISPLAY)) return;
        List<Display> displays = candidates();
        if (!displays.isEmpty()) show(preferred(displays));
    }

    private Display preferred(List<Display> displays) { return preferred(prefs(), displays); }

    static Display preferred(SharedPreferences prefs, List<Display> displays) {
        int remembered = prefs.getInt(DISPLAY, -1);
        for (Display display : displays) if (display.getDisplayId() == remembered) return display;
        // AYN Thor's bottom panel is normally display 4; discovery remains the source of truth.
        for (Display display : displays) if (display.getDisplayId() == 4) return display;
        return displays.get(0);
    }

    void toggle() {
        // The portrait split screen's panel: the stream menu shows or hides it under the video.
        if (splitWanted()) {
            if (inlinePanel != null) {
                inlineClosed = true;
                removeInline();
            } else {
                inlineClosed = false;
                syncInline();
            }
            return;
        }
        if (hasControlsWindow()) { closeByUser(); return; }
        if (!game.foreground || !game.connected || game.conn == null || !game.conn.canSendInput()) return;
        List<Display> displays = candidates();
        if (displays.isEmpty()) {
            Toast.makeText(game, R.string.thor_controls_unavailable, Toast.LENGTH_LONG).show();
            return;
        }
        if (displays.size() > 1 && !prefs().contains(DISPLAY)) {
            String[] names = new String[displays.size()];
            for (int i = 0; i < names.length; i++) names[i] = displays.get(i).getName() + " · " + displays.get(i).getDisplayId();
            game.menuActions.showStreamDialog(new NavigationDialogBuilder(game).setTitle(R.string.thor_controls_display)
                    .setItems(names, (dialog, which) -> game.getWindow().getDecorView().post(() -> show(displays.get(which))))
                    .setNegativeButton(android.R.string.cancel, null).create());
        } else show(preferred(displays));
    }

    // ---- Nightsky: the controls panel's gamepad (Peanuts') from the stream menu ----

    /** Whether the gamepad shows: the panel is open with its gamepad on */
    boolean gamepadShown() { return android.preference.PreferenceManager.getDefaultSharedPreferences(game).getBoolean("thor_controls_gamepad", false) && (hasControlsWindow() || isInline()); }

    /** Show / Hide gamepad: showing it opens the controls panel when it is closed */
    void toggleGamepad() { setGamepad(!gamepadShown(), false); }

    /** Edit gamepad layout: the gamepad shown, and Peanuts' layout editor open on it */
    void editGamepadLayout() { setGamepad(true, true); }

    private void setGamepad(boolean on, boolean edit) {
        DualScreen.saveSettings(game, editor -> editor.putBoolean("thor_controls_gamepad", on));
        if (!hasControlsWindow() && !isInline()) {
            if (!on) return;
            toggle();   // the panel opens built with the gamepad on
        }
        DesktopControlsPanel panel = inlinePanel != null ? inlinePanel : presentation != null ? presentation.panel() : null;
        if (panel != null) panel.gamepad(on, edit);
    }

    private void show(Display display) {
        if (videoUsesSecondScreen() || !game.foreground || !game.connected || game.isFinishing() || !display.isValid() ||
                game.conn == null || !game.conn.canSendInput()) return;
        dismiss();
        ThorControlsPresentation window = new ThorControlsPresentation(game, display, sink(), this::closeByUser);
        presentation = window;
        window.setOnDismissListener(dialog -> {
            window.releaseInputs();
            if (presentation == window) {
                presentation = null;
                hiddenForStreamMenu = false;
            }
        });
        try {
            window.show();
            prefs().edit().putBoolean(ENABLED, true).putInt(DISPLAY, display.getDisplayId()).apply();
            updateStatus();
        } catch (WindowManager.InvalidDisplayException | WindowManager.BadTokenException | SecurityException e) {
            dismiss();
            Toast.makeText(game, R.string.thor_controls_failed, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Nightsky: the game a stream runs, as the 16 hex digits Peanuts' gamepad keys a game's own layout by (it keys Switch
     * title IDs): the PC and its app, hashed (FNV-1a, 64 bits). Null without a PC.
     */
    static String gamepadGameId(String pcUuid, String appUuid, int appId) {
        if (pcUuid == null || pcUuid.isEmpty()) return null;
        String key = pcUuid + "/" + (appUuid != null && !appUuid.isEmpty() ? appUuid : Integer.toString(appId));
        long h = 0xcbf29ce484222325L;
        for (byte b : key.getBytes(java.nio.charset.StandardCharsets.UTF_8)) { h ^= b & 0xff; h *= 0x100000001b3L; }
        return String.format(java.util.Locale.ROOT, "%016X", h);
    }

    /**
     * The game's ID for its own gamepad layouts. Home leaves the app's UUID out and gives a stable ID (that UUID when the
     * game has one), so one game can have been kept under several: the first of them that has a layout, else the first.
     */
    static String gamepadGameId(java.util.Set<String> own, String pcUuid, String appUuid, String stableId, int appId) {
        String first = gamepadGameId(pcUuid, appUuid != null && !appUuid.isEmpty() ? appUuid : stableId, appId);
        for (String id : new String[] {first, gamepadGameId(pcUuid, stableId, appId), gamepadGameId(pcUuid, null, appId)}) {
            if (id != null && own.contains(id)) return id;
        }
        return first;
    }

    /** The wheel page is set to be a USB steering wheel; said once in a stream when the PC takes none. */
    private boolean wheelWanted, wheelSaid;
    private static final long WHEEL_WAIT_MS = 6000;
    private final Runnable wheelMissing = this::sayWheelMissing;

    private void sayWheelMissing() {
        if (!wheelWanted || !game.connected || game.isFinishing() || game.conn == null || game.conn.offersUsbForwarding()) return;
        wheelSaid = true;
        game.messages.alert(game.getText(R.string.usb_wheel_unavailable), Toast.LENGTH_LONG);
    }

    /** Plugs the USB steering wheel in when it is wanted and the PC takes USB devices; also once the PC has said so. */
    void plugWheel() {
        if (!wheelWanted || !game.connected || game.isFinishing() || game.conn == null || !game.conn.offersUsbForwarding()) return;
        game.menuActions.usbForwarding().setWheel(true, game.getString(R.string.usb_wheel_name));
    }

    /** Steering -1..1 as the USB wheel's 0..65535, 32768 in the middle */
    static int wheelAxis(float steering) {
        float t = Math.max(-1, Math.min(1, steering));
        return 32768 + Math.round(t * (t < 0 ? 32768 : 32767));
    }

    /** One sink for the bottom screen and for Remote Input's keyboard on the top screen. */
    private DesktopControlsPanel.Sink sink;

    private DesktopControlsPanel.Sink sink() {
        if (sink != null) return sink;
        sink = new DesktopControlsPanel.Sink() {
            // Nightsky: Remote Input can show the keyboard on the black top screen.
            @Override public boolean keyboardOnOtherScreen() { return remoteKeyboardOnTop(); }
            @Override public void toggleOtherScreenKeyboard() { toggleTopKeyboard(); }
            @Override public void otherScreenKeyboardChanged() { if (topKeyboard != null) { hideTopKeyboard(); showTopKeyboard(); } }
            @Override public void quitStream() {
                // Holding X under the video leaves the stream even when the PC's app cannot be quit from here.
                if (!game.menuActions.quitGameFromThor() && isInline()) game.finish();
            }
            @Override public void sendText(String text) { if(game.touchInput.canSendDesktopInput()&&game.conn!=null)game.conn.sendUtf8Text(text); }
            @Override public void sendKeys(int[] keys) {
                if (game.touchInput.canSendDesktopInput()) game.keyboardInput.sendKeyboardShortcut(keys);
            }
            @Override public CharSequence padStatsText(){return game.connected&&game.foreground?game.overlays.thorPadStatsText(true,false,0,false):null;}
            @Override public CharSequence padStatsText(boolean stream,boolean gpu,int mode,boolean frameTime){return game.connected&&game.foreground?game.overlays.thorPadStatsText(stream,gpu,mode,frameTime):null;}
            @Override public void padGpuWanted(boolean wanted){game.thorPadGpuWanted=wanted;game.overlays.updateHardwareMetricsPolling();}
            @Override public void padStatsWanted(boolean wanted){game.thorPadStatsWanted=wanted;if(game.decoderRenderer!=null)game.decoderRenderer.setExtraStatsWanted(wanted);}
            @Override public com.limelight.ui.ThorStreamStats streamStats(){return game.connected&&game.foreground&&game.decoderRenderer!=null?game.decoderRenderer.getThorStreamStats():com.limelight.ui.ThorStreamStats.UNKNOWN;}
            @Override public void gamepad(int control,boolean down){if(game.conn!=null&&(!down||game.touchInput.canSendDesktopInput()))game.conn.setThorGamepad(control,down);}
            // Nightsky: the panel's on-screen gamepad (Peanuts'), merged into player 1 like the gamepad hotkeys.
            @Override public void gamepadPad(int buttons,byte lt,byte rt,short lx,short ly,short rx,short ry){
                boolean any=buttons!=0||lt!=0||rt!=0||lx!=0||ly!=0||rx!=0||ry!=0;
                if(game.conn!=null&&(!any||game.touchInput.canSendDesktopInput()))game.conn.setThorPad(buttons,lt,rt,lx,ly,rx,ry);
            }
            // Nightsky: the wheel page as a USB steering wheel, for PCs that take USB devices (Rubylight).
            @Override public void steeringWheel(boolean usb){
                boolean asked=wheelWanted;
                wheelWanted=usb;
                game.bitrateHandler.removeCallbacks(wheelMissing);
                if(!usb){if(game.usbForwarding!=null)game.usbForwarding.setWheel(false,null);return;}
                plugWheel();
                // The panel can open before the PC said what it takes.
                if(!asked&&!wheelSaid)game.bitrateHandler.postDelayed(wheelMissing,WHEEL_WAIT_MS);
            }
            @Override public boolean steer(float steering,float gas,float brake){
                if(game.usbForwarding==null||!game.usbForwarding.wheelAttached())return false;
                boolean idle=steering==0&&gas==0&&brake==0;
                if(idle||game.touchInput.canSendDesktopInput())com.limelight.nvstream.jni.MoonBridge.wheelInput(wheelAxis(steering),Math.round(gas*65535),Math.round(brake*65535));
                return true;
            }
            @Override public void cruising(boolean on){if(game.conn!=null)game.conn.setPadBrakeListener(on?()->game.runOnUiThread(GameThorControls.this::cruiseOff):null);}
            @Override public boolean rumbling(){return game.controllerHandler!=null&&game.controllerHandler.isDeviceHostRumbleActive();}
            @Override public String gamepadGame(){
                Intent stream=game.getIntent();
                return gamepadGameId(com.limelight.peanuts.TouchControls.gamesWithLayout(game),stream.getStringExtra(Game.EXTRA_PC_UUID),stream.getStringExtra(Game.EXTRA_APP_UUID),
                        stream.getStringExtra(Game.EXTRA_APP_STABLE_ID),stream.getIntExtra(Game.EXTRA_APP_ID,0));
            }
            @Override public boolean pictureFiltersAvailable() { return game.decoderRenderer!=null && game.decoderRenderer.pictureFiltersAvailable(); }
            @Override public int pictureFilter(String key) { return game.decoderRenderer==null?0:game.decoderRenderer.pictureFilter(key); }
            @Override public void setPictureFilter(String key,int value) { if(game.decoderRenderer!=null)game.decoderRenderer.setPictureFilter(key,value); }
            @Override public void pictureComparison(boolean original) { if(game.decoderRenderer!=null)game.decoderRenderer.setPictureComparison(original); }
            @Override public boolean casAvailable() { return game.decoderRenderer != null && game.decoderRenderer.isSharpeningSelected(); }
            @Override public UpscalingPolicy.Mode activeSharpeningMode() {
                return game.prefConfig == null ? UpscalingPolicy.Mode.OFF : game.prefConfig.upscalingMode;
            }
            @Override public UpscalingPolicy.Mode savedSharpeningMode() {
                Intent stream = game.getIntent();
                return ThorCasSettings.mode(game, stream.getStringExtra(Game.EXTRA_PC_UUID),
                        stream.getStringExtra(Game.EXTRA_APP_UUID), stream.getIntExtra(Game.EXTRA_APP_ID, 0));
            }
            @Override public void saveSharpeningMode(UpscalingPolicy.Mode mode) {
                Intent stream = game.getIntent();
                ThorCasSettings.saveMode(game, stream.getStringExtra(Game.EXTRA_PC_UUID),
                        stream.getStringExtra(Game.EXTRA_APP_UUID), stream.getIntExtra(Game.EXTRA_APP_ID, 0), mode);
            }
            @Override public boolean casEnabled() { return game.decoderRenderer == null || game.decoderRenderer.isCasPreviewEnabled(); }
            @Override public void setCasEnabled(boolean enabled) { if (game.decoderRenderer != null) game.decoderRenderer.setCasPreviewEnabled(enabled); }
            @Override public int casIntensity() { return game.decoderRenderer == null ? 50 : game.decoderRenderer.getCasIntensity(); }
            @Override public void setCasIntensity(int percent) { if (game.decoderRenderer != null) game.decoderRenderer.setCasIntensity(percent); }
            @Override public int sharpeningIntensity(UpscalingPolicy.Mode mode) {
                if (game.decoderRenderer != null && mode == activeSharpeningMode()) {
                    return game.decoderRenderer.getCasIntensity();
                }
                Intent stream = game.getIntent();
                return ThorCasSettings.strength(game, stream.getStringExtra(Game.EXTRA_PC_UUID),
                        stream.getStringExtra(Game.EXTRA_APP_UUID), stream.getIntExtra(Game.EXTRA_APP_ID, 0), mode);
            }
            @Override public void saveSharpeningIntensity(UpscalingPolicy.Mode mode, int percent) {
                if (game.decoderRenderer != null && mode == activeSharpeningMode()) {
                    game.decoderRenderer.setCasIntensity(percent);
                    if (game.prefConfig != null) game.prefConfig.upscalingSharpness = percent;
                }
                Intent stream = game.getIntent();
                ThorCasSettings.save(game, stream.getStringExtra(Game.EXTRA_PC_UUID),
                        stream.getStringExtra(Game.EXTRA_APP_UUID), stream.getIntExtra(Game.EXTRA_APP_ID, 0),
                        mode, percent);
            }
            @Override public String casStatus() { return game.decoderRenderer == null ? "" : game.decoderRenderer.getCasStatus(); }
            @Override public void captureRegion(RectF region,int side,Consumer<ThorFrame> result){GameThorCapture.request(game,region,side,result);}
            @Override public boolean importHotkeyImage(String profile,int slot,String binding,Runnable finished){return openImage(profile,slot,binding,finished);}
            @Override public void tapScreen(ThorScreenPoint point){screenTap.tap(point);}
            @Override public void pickScreenPoint(Consumer<ThorScreenPoint> result){pickPoint(result);}
            @Override public void cancelScreenPointPick(){cancelPointPick();}
            @Override public void key(int code, boolean down) {
                if (!down || game.touchInput.canSendDesktopInput()) game.keyboardInput.sendThorKey(code, down);
            }
            @Override public void saveControllerMouseSettings(com.limelight.preferences.ControllerMouseConfig config) {
                game.menuActions.saveControllerMouseSettings(config);
            }
            @Override public java.util.List<com.limelight.ui.StreamMenu.Entry> streamActions() {
                return game.menuActions.bottomStreamActions();
            }
            @Override public void streamAction(com.limelight.ui.StreamMenu.Item item) {
                game.menuActions.runBottomStreamAction(item);
            }
            @Override public boolean phoneHaptics() { return isInline(); }
            @Override public void screenPadChanged() { applyInlineSize(); }
            @Override public void move(float dx, float dy) { game.touchInput.sendDesktopMotion(dx, dy); }
            @Override public void scroll(float v, float h) { game.touchInput.sendDesktopScroll(v, h); }
            @Override public void mouseButton(int button, boolean down) { game.touchInput.sendDesktopButton(button, down); }
        };
        return sink;
    }

    // Nightsky: Remote Input's keyboard on the top screen, over its black cover.
    private View topKeyboard;

    private boolean remoteKeyboardOnTop() {
        return game.app != null && game.app.getRole() == com.limelight.nvstream.http.NvApp.Role.INPUT_ONLY
                && game.externalPresentation == null && !videoUsesSecondScreen()
                && DesktopControlsPanel.remoteKeyboardOnTop(game);
    }

    boolean isTopKeyboardShown() { return topKeyboard != null; }

    void toggleTopKeyboard() {
        if (topKeyboard != null) hideTopKeyboard(); else showTopKeyboard();
    }

    /** Nightsky: the margin around the Remote Input keyboard, which fills the rest of the top screen. */
    static final int TOP_KEYBOARD_MARGIN_DP = 8;
    private com.limelight.binding.input.keyboard.PcKeyboardController topKeys;

    private void showTopKeyboard() {
        if (topKeyboard != null || !game.connected || game.isFinishing() || !remoteKeyboardOnTop()) return;
        ViewGroup content = game.findViewById(android.R.id.content);
        if (content == null) return;
        // A PC-style keyboard with the F keys (the floating keyboard's compact layout), over the whole black top screen.
        android.widget.FrameLayout frame = new android.widget.FrameLayout(game);
        frame.setBackgroundColor(0xFF000000);
        frame.setClickable(true);
        frame.setMotionEventSplittingEnabled(true);
        frame.setContentDescription(game.getString(R.string.thor_top_keyboard));
        com.limelight.ui.PcKeyboardView[] view = new com.limelight.ui.PcKeyboardView[1];
        topKeys = new com.limelight.binding.input.keyboard.PcKeyboardController(
                com.limelight.binding.input.keyboard.PcKeyboardLayout.COMPACT_ANSI, game.keyboardInput::sendTopKeyboardKey,
                new com.limelight.binding.input.keyboard.PcKeyboardController.Host() {
                    @Override public void close() { hideTopKeyboard(); }
                    @Override public void changed() { if (view[0] != null) view[0].changed(); }
                }, true);
        view[0] = new com.limelight.ui.PcKeyboardView(game, topKeys);
        view[0].setFloatingTheme(true);
        view[0].setFillHeight(true);
        int margin = Math.round(TOP_KEYBOARD_MARGIN_DP * game.getResources().getDisplayMetrics().density);
        android.widget.FrameLayout.LayoutParams keys = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        keys.setMargins(margin, margin, margin, margin);
        frame.addView(view[0], keys);
        content.addView(frame, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        topKeyboard = frame;
    }

    void hideTopKeyboard() {
        View keyboard = topKeyboard;
        topKeyboard = null;
        com.limelight.binding.input.keyboard.PcKeyboardController keys = topKeys;
        topKeys = null;
        if (keys != null) keys.release();
        if (keyboard == null) return;
        if (keyboard.getParent() instanceof ViewGroup parent) parent.removeView(keyboard);
        game.keyboardInput.releaseThorKeys();
    }

    void updateStatus() {
        if (inlinePanel != null) {
            boolean active = game.foreground && game.connected && game.grabbedInput && game.desktopWindowFocused &&
                    game.streamMenu == null && !imagePipSuppressed && game.conn != null && game.conn.canSendInput();
            inlinePanel.setConnectionActive(active);
            inlinePanel.setAlpha(active ? 1f : .45f);
            // Armed toggles are cleared once when the panel goes quiet, not on every status refresh.
            if (!active && inlineWasActive) inlinePanel.releaseInputs();
            inlineWasActive = active;
        }
        if (presentation != null) presentation.setActive(game.foreground && game.connected && game.grabbedInput &&
                game.desktopWindowFocused && game.streamMenu == null && !hiddenForStreamMenu && !imagePipSuppressed &&
                game.conn != null && game.conn.canSendInput() &&
                presentation.getDisplay().getState() != Display.STATE_OFF);
    }

    boolean isPickingImage(){return imagePipSuppressed;}
    void suspendForImagePicker(){releaseInputs();if(presentation!=null)presentation.setActive(false);}
    private boolean openImage(String profile,int slot,String binding,Runnable finished){
        if(destroyed||imagePipSuppressed)return true;
        releaseInputs();imageFinished=finished;imagePipSuppressed=true;game.suppressPipRefCount++;game.videoOutput.updatePipAutoEnter();
        // A dialog remains in Game's window: no display/task migration or opaque
        // DocumentsUI Activity can stop Game or destroy its video SurfaceView.
        try{
            imageBrowser=new com.limelight.ui.ThorImageBrowserDialog(game,profile,slot,binding,()->game.requestPermissions(com.limelight.ui.ThorImageBrowserDialog.permissions(),com.limelight.ui.ThorImageBrowserDialog.PERMISSION_REQUEST));
            imageBrowser.setOnDismissListener(ignored->{boolean saved=imageBrowser!=null&&imageBrowser.saved();imageBrowser=null;onImageResult(IMAGE_REQUEST,saved?Activity.RESULT_OK:Activity.RESULT_CANCELED,null);});
            imageBrowser.show();
        }catch(RuntimeException unavailable){if(imageBrowser!=null)imageBrowser.dismiss();imageBrowser=null;imageFinished=null;restoreImagePip();Toast.makeText(game,"Image browser could not be opened",Toast.LENGTH_LONG).show();}
        return true;
    }
    boolean onPhotoPermissionResult(int request){if(request!=com.limelight.ui.ThorImageBrowserDialog.PERMISSION_REQUEST)return false;if(imageBrowser!=null)imageBrowser.permissionResult();return true;}
    private void restoreImagePip(){if(imagePipSuppressed){imagePipSuppressed=false;game.suppressPipRefCount--;game.videoOutput.updatePipAutoEnter();}}
    boolean onImageResult(int request,int result,Intent data){
        if(request!=IMAGE_REQUEST)return false;Runnable finished=imageFinished;imageFinished=null;restoreImagePip();
        if(finished!=null&&!destroyed&&result==Activity.RESULT_OK)finished.run();updateStatus();return true;
    }
    void destroy(){destroyed=true;imageFinished=null;if(imageBrowser!=null){com.limelight.ui.ThorImageBrowserDialog previous=imageBrowser;imageBrowser=null;previous.dismiss();}restoreImagePip();dismiss();}

    void displayChanged(int removed) {
        if (presentation != null && (presentation.getDisplay().getDisplayId() == removed ||
                !presentation.getDisplay().isValid())) dismiss();
        autoShow();
        updateStatus();
    }

    private void cruiseOff() {
        if (inlinePanel != null) inlinePanel.cruiseOff();
        if (presentation != null && presentation.panel() != null) presentation.panel().cruiseOff();
    }

    void releaseInputs() {
        screenTap.release();cancelPointPick();
        if (inlinePanel != null) inlinePanel.releaseInputs();
        if (presentation != null) presentation.releaseInputs();
        game.keyboardInput.releaseThorKeys();
    }

    void closeByUser() {
        prefs().edit().putBoolean(ENABLED, false).apply();
        dismiss();
    }

    void dismiss() {
        removeInline();
        hideTopKeyboard();
        if(game.decoderRenderer!=null)game.decoderRenderer.setPictureComparison(false);
        screenTap.release();cancelPointPick();
        ThorControlsPresentation previous = presentation;
        presentation = null;
        hiddenForStreamMenu = false;
        if (previous != null) { previous.releaseInputs(); previous.dismiss(); }
        game.keyboardInput.releaseThorKeys();
    }
    private void pickPoint(Consumer<ThorScreenPoint> result){
        releaseInputs();if(!game.foreground||!game.connected||game.renderView==null&&game.streamView==null){result.accept(null);return;}pointResult=result;pointCancelled=false;Toast.makeText(game,"Tap the target on the top-screen video. This tap selects the target.",Toast.LENGTH_LONG).show();
    }
    private void cancelPointPick(){Consumer<ThorScreenPoint> previous=pointResult;pointResult=null;if(previous!=null)previous.accept(null);}
    boolean handlePointPick(View touched,MotionEvent event){
        if(pointResult==null)return false;
        if(!game.foreground||!game.connected){cancelPointPick();return true;}
        int action=event.getActionMasked();if(action==MotionEvent.ACTION_DOWN)pointCancelled=false;
        if(event.getPointerCount()>1)pointCancelled=true;
        if(action==MotionEvent.ACTION_CANCEL){cancelPointPick();return true;}
        if(action==MotionEvent.ACTION_UP&&!pointCancelled){
            StreamView video=game.renderView!=null?game.renderView:game.streamView;RectF bounds=video.videoBoundsOnScreen();float aspect=GameScreenTap.sourceAspect(video);
            if(touched!=null&&touched.getDisplay()!=null&&video.getDisplay()!=null&&touched.getDisplay().getDisplayId()!=video.getDisplay().getDisplayId())return true;
            if(bounds!=null&&bounds.width()>0&&bounds.height()>0&&bounds.contains(event.getRawX(),event.getRawY())){
                ThorScreenPoint point=new ThorScreenPoint((event.getRawX()-bounds.left)/bounds.width(),(event.getRawY()-bounds.top)/bounds.height(),aspect);
                if(point.valid()){Consumer<ThorScreenPoint> result=pointResult;pointResult=null;result.accept(point);}
            }
        }return true;
    }
}
