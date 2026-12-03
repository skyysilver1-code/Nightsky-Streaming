package com.limelight.ui;

import android.app.Application;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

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
}
