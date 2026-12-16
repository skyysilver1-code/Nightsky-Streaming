package com.limelight.ui;

import android.app.Activity;
import android.app.Presentation;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;

import com.limelight.R;

/** Controls on a second display, owned by the stream Activity; never an application overlay. */
public final class ThorControlsPresentation extends Presentation {
    private final DesktopControlsPanel.Sink sink;
    private final Runnable close;
    private DesktopControlsPanel panel;
    private boolean active;

    public ThorControlsPresentation(Activity owner, Display display, DesktopControlsPanel.Sink sink, Runnable close) {
        super(owner, display, R.style.Theme_Nightjar_ThorControls);
        this.sink = sink;
        this.close = close;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN |
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        LinearLayout root = new LinearLayout(getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ThorTheme.background(getContext()));
        panel = new DesktopControlsPanel(getContext(), sink, () -> { }, close, true);
        root.addView(panel, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        getWindow().setLayout(-1, -1);
        setActive(active);
    }

    /** The panel's background, for the phone's split screen to draw behind the same panel. */
    public static int background(android.content.Context context) { return ThorTheme.background(context); }

    /** The theme's divider colour, for the thin line above the phone's split-screen panel. */
    public static int line(android.content.Context context) { return ThorTheme.line(context); }

    public void setActive(boolean value) {
        active = value;
        if (panel == null) return;
        panel.setConnectionActive(value);
        panel.setAlpha(value ? 1f : .45f);
        if (!value) releaseInputs();
    }

    public void releaseInputs() { if (panel != null) panel.releaseInputs(); }
    public DesktopControlsPanel panel() { return panel; }

    @Override protected void onStop() {
        releaseInputs();
        super.onStop();
    }
}
