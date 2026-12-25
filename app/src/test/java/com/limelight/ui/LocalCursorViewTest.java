package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.graphics.Region;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, application = Application.class)
public class LocalCursorViewTest {
    private static final class Square extends ColorDrawable {
        @Override public int getIntrinsicWidth() {
            return 16;
        }

        @Override public int getIntrinsicHeight() {
            return 16;
        }
    }

    @Test
    public void thePointerStaysOverItsSpotWhenTheViewIsLaidOutAfterItWasMoved() {
        LocalCursorView cursor = new LocalCursorView(RuntimeEnvironment.getApplication());
        cursor.setCursor(new Square(), 2, 3);
        cursor.layout(0, 0, 1920, 1080);
        cursor.moveTo(100, 80);
        assertEquals(98, cursor.drawX(), 0);
        assertEquals(77, cursor.drawY(), 0);

        // A padding change moves the view; the pointer was already placed with the old left/top.
        cursor.layout(40, 24, 1880, 1056);
        assertEquals(100, cursor.getLeft() + cursor.drawX() + 2, 0);
        assertEquals(80, cursor.getTop() + cursor.drawY() + 3, 0);
    }

    // A view only as large as the cursor, moved by translation, was clipped to a patch over the video.
    @Test
    public void movingThePointerNeitherResizesNorTranslatesTheView() {
        LocalCursorView cursor = new LocalCursorView(RuntimeEnvironment.getApplication());
        cursor.layout(0, 0, 1920, 1080);
        cursor.setCursor(new Square(), 0, 0);
        cursor.moveTo(1500, 900);
        assertEquals(1920, cursor.getWidth());
        assertEquals(1080, cursor.getHeight());
        assertEquals(0, cursor.getTranslationX(), 0);
        assertEquals(0, cursor.getTranslationY(), 0);
    }

    @Test
    @Config(sdk = {30, 36})
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void movingWithoutLayoutKeepsThePointerOutOfTheTransparentRegion() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            FrameLayout overlay = new FrameLayout(activity);
            activity.setContentView(overlay);
            LocalCursorView cursor = new LocalCursorView(activity);
            overlay.addView(cursor);
            cursor.setStreamCursor(new Square(), 16, 16, 2, 3);
            cursor.moveTo(20, 20);
            overlay.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(180, View.MeasureSpec.EXACTLY));
            overlay.layout(24, 12, 344, 192);

            // SurfaceView adds the video rectangle to this window-space hint during layout.
            // Include an adjacent strip outside the overlay to check the scope of the change.
            int[] origin = new int[2];
            overlay.getLocationInWindow(origin);
            Region video = new Region(origin[0] - 16, origin[1], origin[0] + 320, origin[1] + 180);
            Region transparent = new Region(video);
            overlay.gatherTransparentRegion(transparent);
            assertTrue(transparent.contains(origin[0] - 1, origin[1] + 20));
            assertFalse(transparent.contains(origin[0] + 20, origin[1] + 20));

            // A mouse move only changes the translation. Android still uses the same hint.
            cursor.moveTo(240, 120);
            assertFalse(cursor.isLayoutRequested());
            int[] moved = new int[2];
            cursor.getLocationInWindow(moved);
            // Nightsky: the view stays and draws the cursor where it is.
            moved[0] += Math.round(cursor.drawX());
            moved[1] += Math.round(cursor.drawY());
            assertEquals(origin[0] + 238, moved[0]);
            assertEquals(origin[1] + 117, moved[1]);
            assertFalse("the moved pointer must still be composited over the video",
                    transparent.contains(moved[0] + 2, moved[1] + 3));

            cursor.setVisibility(View.GONE);
            transparent.set(video);
            overlay.gatherTransparentRegion(transparent);
            assertEquals("a hidden cursor leaves the video alone", video, transparent);
        }
    }
}
