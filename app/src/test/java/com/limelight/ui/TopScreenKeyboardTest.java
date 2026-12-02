package com.limelight.ui;

import android.app.Application;
import android.view.View;

import com.limelight.binding.input.keyboard.PcKeyboardController;
import com.limelight.binding.input.keyboard.PcKeyboardLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Nightsky: Remote Input's top-screen keyboard is the PC layout with F keys, stretched over the whole screen. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, application = Application.class)
public class TopScreenKeyboardTest {
    private static PcKeyboardView view() {
        PcKeyboardController controller = new PcKeyboardController(PcKeyboardLayout.COMPACT_ANSI, (vk, down, modifiers) -> { },
                new PcKeyboardController.Host() {
                    @Override public void close() { }
                    @Override public void changed() { }
                }, true);
        return new PcKeyboardView(RuntimeEnvironment.getApplication(), controller);
    }

    @Test public void filledKeysTakeTheWholeHeightGiven() {
        PcKeyboardView keys = view();
        keys.setFillHeight(true);
        keys.measure(View.MeasureSpec.makeMeasureSpec(1904, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1064, View.MeasureSpec.EXACTLY));
        assertEquals(1904, keys.getMeasuredWidth());
        assertEquals(1064, keys.getMeasuredHeight());
    }

    @Test public void otherwiseTheKeysStayAboutSquare() {
        PcKeyboardView keys = view();
        keys.measure(View.MeasureSpec.makeMeasureSpec(1904, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1064, View.MeasureSpec.EXACTLY));
        assertTrue(keys.getMeasuredHeight() < 1064);
    }

    @Test public void theLayoutHasTheFunctionKeys() {
        for (int i = 1; i <= 12; i++) assertEquals(0x6f + i, PcKeyboardLayout.COMPACT_ANSI.key("F" + i).vk);
    }
}
