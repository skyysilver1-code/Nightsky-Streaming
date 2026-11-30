package com.limelight;

import android.app.Application;
import android.app.Dialog;
import android.preference.PreferenceManager;
import android.view.View;

import com.limelight.binding.input.DesktopControlsConfig;
import com.limelight.ui.ThorControlsPresentation;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, application = Application.class, shadows = PcViewLifecycleTest.NoNativeMoonBridge.class,
        instrumentedPackages = "com.limelight.nvstream.jni")
public class GameThorMenuTest {
    @Test public void menuHidesTheSameControlsUntilDismissedOnlyWhenEnabled() {
        Game game = Robolectric.buildActivity(Game.class).get();
        game.foreground = game.connected = true;
        GameThorImageTest.attachControls(game);
        ThorControlsPresentation window = ReflectionHelpers.getField(game.thorControls, "presentation");
        window.show();
        try {
            game.thorControls.hideForStreamMenu();
            assertTrue(game.thorControls.isVisible());

            DesktopControlsConfig config = DesktopControlsConfig.loadDocked(game);
            config.hideForStreamMenu = true;
            config.saveDocked(game);
            game.streamMenu = new Dialog(game);
            game.thorControls.hideForStreamMenu();
            assertFalse(game.thorControls.isVisible());
            assertEquals(View.GONE, window.getWindow().getDecorView().getVisibility());
            assertTrue(game.thorControls.hasControlsWindow());
            game.thorControls.restoreAfterStreamMenu();
            assertFalse(game.thorControls.isVisible());

            game.streamMenu = null;
            game.thorControls.restoreAfterStreamMenu();
            assertTrue(game.thorControls.isVisible());
            assertSame(window, ReflectionHelpers.getField(game.thorControls, "presentation"));

            game.thorControls.hideForStreamMenu();
            game.thorControls.toggle();
            game.thorControls.restoreAfterStreamMenu();
            assertFalse(game.thorControls.hasControlsWindow());
            assertFalse(PreferenceManager.getDefaultSharedPreferences(game).getBoolean(GameThorControls.ENABLED, true));
        } finally {
            game.thorControls.destroy();
        }
    }
}
