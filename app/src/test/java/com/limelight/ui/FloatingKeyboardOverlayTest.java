package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;

import com.limelight.binding.input.keyboard.PcKey;
import com.limelight.binding.input.keyboard.PcKeyboardLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, application = Application.class)
public class FloatingKeyboardOverlayTest {
    @Test public void compactLayoutFitsEveryKeyWithoutOverlaps() {
        PcKeyboardLayout layout = PcKeyboardLayout.COMPACT_ANSI;
        assertEquals(6, layout.rowCount());
        assertEquals(0x08, layout.key("Backspace").vk);
        assertEquals(0xBE, layout.key("Period").vk);
        for (int i = 1; i <= 12; i++) assertEquals(0x6f + i, layout.key("F" + i).vk);
        for (String id : Arrays.asList("Home", "PgUp", "PgDn", "End", "Del", "Left", "Right", "Up", "Down")) {
            assertNotNull(id, layout.key(id));
        }
        assertEquals(layout.key("Up").x, layout.key("Down").x, 0);
        for (List<PcKey> row : layout.rows()) {
            float end = 0;
            for (PcKey key : row) {
                assertTrue(key.id, key.x >= end);
                end = key.x + key.width;
            }
            assertTrue(end <= layout.widthUnits());
        }
    }

    @Test public void resizeAndMoveStayInBoundsAndPersistWithTheme() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        layout(root, 1000, 620);
        FloatingKeyboardOverlay overlay = addPanel(root, new ArrayList<>());
        FrameLayout panel = (FrameLayout) overlay.panelView();
        View move = panel.getChildAt(1);
        View resize = panel.getChildAt(4);
        float originalX = panel.getX(), originalY = panel.getY();
        drag(move, -100, -100);
        assertTrue("Moving the keyboard must schedule a window layout", root.isLayoutRequested());
        layout(root, 1000, 620);
        assertTrue(panel.getX() < originalX);
        assertTrue(panel.getY() < originalY);
        int originalWidth = panel.getWidth();
        drag(resize, 100, 40);
        layout(root, 1000, 620);
        assertTrue(panel.getWidth() > originalWidth);
        assertInside(panel, root);
        assertEquals(0xFF0E0E0E, ((GradientDrawable) panel.getBackground()).getColor().getDefaultColor());
        ImageButton theme = (ImageButton) panel.getChildAt(2);
        assertNotNull(theme.getDrawable());
        assertTrue(theme.getContentDescription().toString().contains("Stealth Black"));
        theme.performClick();
        assertTrue(theme.getContentDescription().toString().contains("All Black OLED"));
        assertEquals(0xFF000000, ((GradientDrawable) panel.getBackground()).getColor().getDefaultColor());
        float x = panel.getX(), y = panel.getY();
        int width = panel.getWidth();
        root.removeView(overlay);
        View reopened = addPanel(root, new ArrayList<>()).panelView();
        assertEquals(width, reopened.getWidth());
        assertEquals(x, reopened.getX(), 1);
        assertEquals(y, reopened.getY(), 1);
        assertEquals(0xFF000000, ((GradientDrawable) reopened.getBackground()).getColor().getDefaultColor());
        layout(root, 620, 1000);
        assertInside(reopened, root);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void panelDrawsAndReceivesTouchesAwayFromItsOldFrameAfterResize() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        int streamColor = 0xFF476182;
        root.setBackgroundColor(streamColor);
        layout(root, 1000, 620);
        List<String> output = new ArrayList<>();
        FrameLayout panel = (FrameLayout) addPanel(root, output).panelView();
        int oldBottom = panel.getBottom();
        int oldHeight = panel.getHeight();

        dragFromRoot(root, panel, panel.getChildAt(1), -100, -400);
        assertTrue(root.isLayoutRequested());
        layout(root, 1000, 620);
        assertEquals(panel.getLeft(), panel.getX(), 0);
        assertEquals(panel.getTop(), panel.getY(), 0);
        dragFromRoot(root, panel, panel.getChildAt(4), -300, -120);
        layout(root, 1000, 620);
        assertTrue(panel.getHeight() < oldHeight);
        int narrowRight = panel.getRight();
        dragFromRoot(root, panel, panel.getChildAt(4), 180, 75);
        layout(root, 1000, 620);
        assertTrue(panel.getRight() > narrowRight + 4);
        assertTrue(panel.getBottom() < oldBottom);

        int resizedLeft = panel.getLeft();
        dragFromRoot(root, panel, panel.getChildAt(1), 400, 30);
        assertTrue("Dragging after resizing must refresh the window layout again", root.isLayoutRequested());
        layout(root, 1000, 620);
        assertTrue(panel.getLeft() > resizedLeft + 200);

        Bitmap image = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            root.draw(new Canvas(image));
            int y = panel.getTop() + panel.getHeight() / 2;
            assertEquals(0xFF0E0E0E, image.getPixel(panel.getLeft() + 3, y));
            assertEquals(0xFF0E0E0E, image.getPixel(panel.getRight() - 4, y));
            assertEquals(streamColor, image.getPixel(panel.getLeft() + 3, oldBottom - 12));
        } finally {
            image.recycle();
        }

        View keys = panel.getChildAt(0);
        PcKeyboardLayout layout = PcKeyboardLayout.COMPACT_ANSI;
        float x = panel.getLeft() + keys.getLeft() + keys.getWidth() * 3f / layout.widthUnits();
        float y = panel.getTop() + keys.getTop() + keys.getHeight() * 2.5f / layout.rowCount();
        dispatch(root, MotionEvent.ACTION_DOWN, x, y);
        dispatch(root, MotionEvent.ACTION_UP, x, y);
        assertEquals(Arrays.asList("87 true", "87 false"), output);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void neighboringKeyBordersHaveVisibleSpaceBetweenThem() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        layout(root, 1000, 620);
        FrameLayout panel = (FrameLayout) addPanel(root, new ArrayList<>()).panelView();
        View keys = panel.getChildAt(0);
        PcKeyboardLayout layout = PcKeyboardLayout.COMPACT_ANSI;
        float unit = keys.getWidth() / layout.widthUnits();
        int boundary = keys.getLeft() + Math.round(layout.key("W").x * unit);
        int y = keys.getTop() + Math.round(keys.getHeight() * 2.5f / layout.rowCount());

        Bitmap image = Bitmap.createBitmap(panel.getWidth(), panel.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            panel.draw(new Canvas(image));
            // The panel colour shows in the gap; the glass keys on both sides are lighter than it.
            assertNotEquals(0xFF0E0E0E, image.getPixel(boundary - 6, y));
            assertEquals(0xFF0E0E0E, image.getPixel(boundary - 1, y));
            assertEquals(0xFF0E0E0E, image.getPixel(boundary, y));
            assertNotEquals(0xFF0E0E0E, image.getPixel(boundary + 6, y));
        } finally {
            image.recycle();
        }
    }

    @Test public void touchesOutsideThePanelReachTheStream() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        View stream = new View(activity);
        int[] taps = {0};
        stream.setOnClickListener(view -> taps[0]++);
        root.addView(stream, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        layout(root, 1000, 620);
        addPanel(root, new ArrayList<>());
        dispatch(root, MotionEvent.ACTION_DOWN, 12, 12);
        dispatch(root, MotionEvent.ACTION_UP, 12, 12);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals(1, taps[0]);
    }

    @Test @Config(shadows = ThorSoundsTest.Recorder.class)
    public void floatingKeysClickOncePerTouchWhileRepeatingHostInput() {
        ThorSoundsTest.Recorder.volumes.clear();
        ThorSoundsTest.Recorder.loads = 0;
        ThorSoundsTest.Recorder.fail = false;
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        layout(root, 1000, 620);
        List<String> output = new ArrayList<>();
        FrameLayout panel = (FrameLayout) addPanel(root, output).panelView();
        View keys = panel.getChildAt(0);
        float x = keys.getWidth() * 3f / PcKeyboardLayout.COMPACT_ANSI.widthUnits();
        float y = keys.getHeight() * 2.5f / PcKeyboardLayout.COMPACT_ANSI.rowCount();

        dispatch(keys, MotionEvent.ACTION_DOWN, x, y);
        com.limelight.binding.input.keyboard.PcKeyboardController controller =
                org.robolectric.util.ReflectionHelpers.getField(keys, "controller");
        controller.engine().tick(1000);
        dispatch(keys, MotionEvent.ACTION_UP, x, y);

        assertTrue("Holding W should still repeat host input", output.size() > 2);
        assertEquals(1, ThorSoundsTest.Recorder.volumes.size());
        assertEquals(1, ThorSoundsTest.Recorder.loads);
    }

    @Test public void releasesHeldKeyWhenClosedOrDetached() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        layout(root, 1000, 620);
        List<String> output = new ArrayList<>();
        FloatingKeyboardOverlay panel = addPanel(root, output);
        View keys = ((FrameLayout) panel.panelView()).getChildAt(0);
        float x = keys.getWidth() * 3f / PcKeyboardLayout.COMPACT_ANSI.widthUnits();
        float y = keys.getHeight() * 2.5f / PcKeyboardLayout.COMPACT_ANSI.rowCount();
        dispatch(keys, MotionEvent.ACTION_DOWN, x, y);
        assertEquals(Arrays.asList("87 true"), output);
        panel.releaseInputs();
        assertEquals(Arrays.asList("87 true", "87 false"), output);
        dispatch(keys, MotionEvent.ACTION_UP, x, y);
        assertEquals(2, output.size());
        dispatch(keys, MotionEvent.ACTION_DOWN, x, y);
        root.removeView(panel);
        assertEquals(Arrays.asList("87 true", "87 false", "87 true", "87 false"), output);
    }

    private static FloatingKeyboardOverlay addPanel(FrameLayout root, List<String> output) {
        FloatingKeyboardOverlay panel = new FloatingKeyboardOverlay(root.getContext(),
                (vk, down, modifiers) -> output.add(vk + " " + down), () -> {});
        root.addView(panel, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        panel.show();
        layout(root, root.getWidth(), root.getHeight());
        return panel;
    }

    private static void layout(View view, int w, int h) {
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, w, h);
    }

    private static void drag(View handle, int dx, int dy) {
        dispatch(handle, MotionEvent.ACTION_DOWN, 20, 12);
        dispatch(handle, MotionEvent.ACTION_MOVE, 20 + dx, 12 + dy);
        dispatch(handle, MotionEvent.ACTION_UP, 20 + dx, 12 + dy);
    }

    private static void dragFromRoot(FrameLayout root, View panel, View handle, int dx, int dy) {
        float x = panel.getLeft() + handle.getLeft() + handle.getWidth() / 2f;
        float y = panel.getTop() + handle.getTop() + handle.getHeight() / 2f;
        dispatch(root, MotionEvent.ACTION_DOWN, x, y);
        dispatch(root, MotionEvent.ACTION_MOVE, x + dx, y + dy);
        dispatch(root, MotionEvent.ACTION_UP, x + dx, y + dy);
    }

    private static void dispatch(View view, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(1, 10, action, x, y, 0);
        try {
            assertTrue(view.dispatchTouchEvent(event));
        } finally {
            event.recycle();
        }
    }

    private static void assertInside(View panel, View viewport) {
        assertTrue(panel.getX() >= 0);
        assertTrue(panel.getY() >= 0);
        assertTrue(panel.getX() + panel.getWidth() <= viewport.getWidth());
        assertTrue(panel.getY() + panel.getHeight() <= viewport.getHeight());
    }
}
