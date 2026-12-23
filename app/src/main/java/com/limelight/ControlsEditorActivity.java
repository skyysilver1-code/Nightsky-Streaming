package com.limelight;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.ui.DesktopControlsPanel;
import com.limelight.ui.ScreenCurve;
import com.limelight.ui.ThorControlsPresentation;
import com.limelight.utils.UiHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Nightsky: the controls panel without a PC, to edit its layouts: a black screen in the video's place and the same panel a
 * stream has, on the AYN Thor's bottom screen or under the video's place on a phone held upright. It has the size it has in
 * a stream (layouts are kept per size) and writes the same settings, so what is changed here is there in the next stream.
 * Nothing it presses goes anywhere.
 */
public class ControlsEditorActivity extends Activity {
    /** The game whose own gamepad layouts are edited (GameThorControls.gamepadGameId), or none for the layout of all games. */
    static final String EXTRA_GAME = "com.limelight.controls.GAME";

    private ThorControlsPresentation window;
    private FrameLayout holder;
    private DesktopControlsPanel panel;
    private int curve;

    public static Intent intent(Context context, String gameId) {
        Intent intent = new Intent(context, ControlsEditorActivity.class);
        return gameId == null ? intent : intent.putExtra(EXTRA_GAME, gameId);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        UiHelper.setLocale(this);
        // The stream's own window flags (GameStreamUiSetup), so the panel gets the same room.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        View blank = new View(this);
        blank.setBackgroundColor(0xFF000000);
        setContentView(blank);
        hideBars();
        // No second screen: the panel sits under the video's place, which only the upright phone has.
        if (secondScreen() == null) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if (state == null) Toast.makeText(this, R.string.controls_offline_help, Toast.LENGTH_LONG).show();
    }

    @Override protected void onStart() {
        super.onStart();
        Display second = secondScreen();
        if (second == null || !showOn(second)) showBelow();
    }

    @Override protected void onStop() {
        close();
        super.onStop();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) hideBars();
    }

    @SuppressWarnings("deprecation") private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private SharedPreferences prefs() { return PreferenceManager.getDefaultSharedPreferences(this); }

    /** The screen a stream would put the panel on: another device's TV or monitor only when it was chosen there before. */
    @SuppressWarnings("deprecation") private Display secondScreen() {
        if (!GameThorControls.isThor(Build.MANUFACTURER, Build.MODEL) && !prefs().contains(GameThorControls.DISPLAY)) return null;
        DisplayManager manager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        int own = getWindowManager().getDefaultDisplay().getDisplayId();
        List<Display> others = new ArrayList<>();
        for (Display display : manager.getDisplays()) {
            if (GameThorControls.eligible(display.getDisplayId(), own, own, display.isValid())) others.add(display);
        }
        return others.isEmpty() ? null : GameThorControls.preferred(prefs(), others);
    }

    private boolean showOn(Display display) {
        ThorControlsPresentation shown = new ThorControlsPresentation(this, display, new Nowhere(false), this::finish);
        try {
            shown.show();
        } catch (WindowManager.InvalidDisplayException | WindowManager.BadTokenException | SecurityException e) {
            LimeLog.warning("Controls editor: no window on the second screen: " + e.getClass().getSimpleName());
            return false;
        }
        window = shown;
        shown.setActive(true);
        shown.setOnDismissListener(dialog -> { if (window == shown) { window = null; finish(); } });
        return true;
    }

    /** The phone's split screen, as GameThorControls lays it out in a stream. */
    private void showBelow() {
        ViewGroup content = findViewById(android.R.id.content);
        Context themed = new android.view.ContextThemeWrapper(this, R.style.Theme_Nightjar_ThorControls);
        panel = new DesktopControlsPanel(themed, new Nowhere(true), () -> { }, this::finish, true);
        holder = new FrameLayout(themed);
        holder.setBackgroundColor(ThorControlsPresentation.background(themed));
        holder.setClickable(true);
        int line = Math.max(1, Math.round(getResources().getDisplayMetrics().density));
        FrameLayout.LayoutParams under = new FrameLayout.LayoutParams(-1, -1);
        under.topMargin = line;
        holder.addView(panel, under);
        View top = new View(themed);
        top.setBackgroundColor(ThorControlsPresentation.line(themed));
        top.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        holder.addView(top, new FrameLayout.LayoutParams(-1, line, Gravity.TOP));
        content.addView(holder, new FrameLayout.LayoutParams(-1, 1, Gravity.BOTTOM));
        content.addOnLayoutChangeListener(sized);
        // The panel builds its buttons anew as it is used; the corner ones follow the screen's curve each time.
        holder.getViewTreeObserver().addOnGlobalLayoutListener(() -> { if (panel != null) ScreenCurve.apply(panel, curve); });
        size();
        panel.setConnectionActive(true);
    }

    private final View.OnLayoutChangeListener sized = (v, l, t, r, b, ol, ot, or, ob) -> { if (b - t != ob - ot) size(); };

    private void size() {
        FrameLayout shown = holder;
        if (shown == null) return;
        shown.post(() -> {
            View content = findViewById(android.R.id.content);
            if (holder != shown || content.getHeight() <= 0) return;
            int height = panelHeight(content.getHeight(), PreferenceConfiguration.readPreferences(this).phoneSplitSize);
            int bar = GameThorControls.navigationBarHeight(content);
            FrameLayout.LayoutParams at = (FrameLayout.LayoutParams) shown.getLayoutParams();
            if (at.height != height || at.bottomMargin != bar) {
                at.height = height;
                at.bottomMargin = bar;
                shown.setLayoutParams(at);
            }
            curve = GameThorControls.shapeToScreen(shown, content, bar);
            ScreenCurve.apply(panel, curve);
        });
    }

    static int panelHeight(int contentHeight, int percent) { return Math.round(contentHeight * percent / 100f); }

    private void close() {
        ThorControlsPresentation shown = window;
        window = null;
        if (shown != null) shown.dismiss();
        if (holder != null) {
            panel.releaseInputs();
            ViewGroup content = findViewById(android.R.id.content);
            content.removeOnLayoutChangeListener(sized);
            content.removeView(holder);   // an open layout editor saves as it leaves the window
            holder = null;
            panel = null;
        }
    }

    /** Takes what the panel sends and drops it. */
    private final class Nowhere implements DesktopControlsPanel.Sink {
        private final boolean phone;
        Nowhere(boolean phone) { this.phone = phone; }
        @Override public boolean phoneHaptics() { return phone; }
        @Override public String gamepadGame() { return getIntent().getStringExtra(EXTRA_GAME); }
        @Override public void quitStream() { finish(); }
        @Override public void sendKeys(int[] keys) { }
        @Override public void move(float dx, float dy) { }
        @Override public void scroll(float vertical, float horizontal) { }
        @Override public void mouseButton(int button, boolean down) { }
    }
}
