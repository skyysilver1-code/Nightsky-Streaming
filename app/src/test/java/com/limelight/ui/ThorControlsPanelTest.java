package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;

import com.google.android.material.color.MaterialColors;
import com.limelight.R;
import com.limelight.binding.input.DesktopControlsConfig;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDisplayManager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, application = Application.class, qualifiers = "w540dp-h620dp-port-mdpi")
public class ThorControlsPanelTest {
    static class Sink implements DesktopControlsPanel.Sink, DesktopTrackpad.Sink {
        final List<int[]> keys = new ArrayList<>();
        final List<String> held = new ArrayList<>();
        final List<String> buttons = new ArrayList<>();
        final List<float[]> moves = new ArrayList<>();
        final List<float[]> scrolls = new ArrayList<>();
        @Override public void sendKeys(int[] value) { keys.add(value); }
        @Override public void key(int code,boolean down) { held.add(code+":"+down); }
        @Override public void move(float x, float y) { moves.add(new float[] {x,y}); }
        @Override public void scroll(float v, float h) { scrolls.add(new float[]{v,h}); }
        @Override public void mouseButton(int b, boolean down) { buttons.add(b + ":" + down); }
    }

    @Test public void statisticsHideForKeyboardAndReturnAfterClosingIt() {
        try (ActivityController<UiNavigationTest.Screen> controller =
                     Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Context context = new ContextThemeWrapper(controller.get(), R.style.Theme_Nightjar_ThorControls);
            ThorBindings bindings = ThorBindings.load(context);
            bindings.trackpadStatistics = true;
            bindings.save(context);
            DesktopControlsConfig config = new DesktopControlsConfig();
            config.mode = "trackpad";
            ThorControlsLayout layout = new ThorControlsLayout(context, config, new Sink(),
                    ignored -> {}, () -> {});
            controller.get().setContentView(layout);
            assertTrue(find(layout, ThorTrackpadStatistics.class).isShown());
            described(layout, "Show or hide keyboard").performClick();
            assertFalse(find(layout, ThorTrackpadStatistics.class).isShown());
            assertTrue(described(layout, "PC keyboard").isShown());
            described(layout, "Show or hide keyboard").performClick();
            assertTrue(find(layout, ThorTrackpadStatistics.class).isShown());
            assertTrue(ThorBindings.load(context).trackpadStatistics);
            described(layout, "Enter fullscreen").performClick();
            assertFalse(find(layout, ThorTrackpadStatistics.class).isShown());
            described(layout, "Exit fullscreen").performClick();
            assertTrue(find(layout, ThorTrackpadStatistics.class).isShown());
        }
    }

    @Test public void fullscreenShowsKeyboardAbovePadAndLimitsShortcutsToSixAcrossThemes() {
        try (ActivityController<UiNavigationTest.Screen> controller =
                     Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Context context = new ContextThemeWrapper(controller.get(), R.style.Theme_Nightjar_ThorControls);
            ThorBindings bindings = ThorBindings.load(context);
            bindings.performance = true;
            for (int i = 1; i <= 8; i++) {
                bindings.extraBottomButtons.add(ThorInputAction.key("Shortcut " + i, KeyEvent.KEYCODE_F1 + i - 1));
            }
            bindings.save(context);
            DesktopControlsConfig config = new DesktopControlsConfig();
            config.mode = "trackpad";
            for (int theme = 0; theme <= ThorTheme.STUDIO_GLASS; theme++) {
                if (theme == ThorTheme.RETIRED_AION) continue;
                ThorTheme.saveMode(context, theme);
                Sink sink = new Sink();
                ThorControlsLayout layout = new ThorControlsLayout(context, config, sink,
                        ignored -> fail("Fullscreen must preserve the normal mode"), () -> fail("Closed stream controls"));
                controller.get().setContentView(layout);
                described(layout, "Enter fullscreen").performClick();
                measureFullscreen(layout);

                View keyboard = described(layout, "PC keyboard");
                View pad = find(layout, DesktopTrackpad.class);
                View exit = described(layout, "Exit fullscreen");
                assertEquals(288, keyboard.getHeight());
                View keyArea = ((ViewGroup) keyboard).getChildAt(0);
                assertEquals(10, keyArea.getPaddingLeft());
                assertEquals(10, keyArea.getPaddingRight());
                assertEquals(5, keyArea.getPaddingTop());
                assertEquals(5, keyArea.getPaddingBottom());
                assertEquals(288, layout.getChildAt(1).getTop());
                assertTrue(pad.isShown());
                assertTrue(described(layout, "Vertical scroll strip").isShown());
                assertNull(described(layout, "Bottom toolbar"));
                assertNull(described(layout, "Show or hide keyboard"));
                assertNull(described(layout, "Clipboard"));
                assertTrue(exit instanceof ThorGlyphButton.FullscreenKey);
                assertSame(exit, ((ViewGroup) exit.getParent()).getChildAt(10));

                View left = labeled(layout, "L");
                touch(left, 0, MotionEvent.ACTION_DOWN, 10, 10);
                touch(left, 10, MotionEvent.ACTION_UP, 10, 10);
                assertEquals(Arrays.asList("1:true", "1:false"), sink.buttons);
                assertTrue(labeled(layout, "M").getTop() > left.getTop());
                assertTrue(labeled(layout, "R").getTop() > labeled(layout, "M").getTop());
                View stats = find(layout, ThorPerformanceView.class);
                int[] compactStatus = new int[2];
                stats.getLocationOnScreen(compactStatus);
                int[] compactPad = new int[2];
                pad.getLocationOnScreen(compactPad);
                assertEquals(compactPad[0] + 6, screenLeft(left));

                described(layout, "Show or hide fullscreen shortcuts").performClick();
                measureFullscreen(layout);
                ViewGroup grid = (ViewGroup) described(layout, "Fullscreen shortcuts");
                assertEquals(3, grid.getChildCount());
                for (int row = 0; row < 3; row++) {
                    assertEquals(2, ((ViewGroup) grid.getChildAt(row)).getChildCount());
                }
                assertNotNull(labeled(layout, "Shortcut\n6"));
                assertNull(labeled(layout, "Shortcut\n7"));
                stats = find(layout, ThorPerformanceView.class);
                assertTrue(screenLeft(stats) > compactStatus[0]);
                pad = find(layout, DesktopTrackpad.class);
                left = labeled(layout, "L");
                assertTrue(screenLeft(left) + left.getWidth() <= screenLeft(grid));
                assertTrue(screenLeft(grid) + grid.getWidth() < screenLeft(pad));
                assertTrue(screenLeft(stats) >= screenLeft(pad));
                View toggle = described(layout, "Show or hide fullscreen shortcuts");
                View firstShortcut = labeled(layout, "Shortcut\n1");
                View lastShortcut = labeled(layout, "Shortcut\n6");
                // The trackpad face and individual buttons each have a one-pixel rim inset.
                assertEquals(screenTop(pad) + 1, screenTop(left));
                assertEquals(screenTop(pad) + 1, screenTop(firstShortcut));
                assertEquals(screenTop(pad) + pad.getHeight() - 1, screenTop(toggle) + toggle.getHeight());
                assertEquals(screenTop(pad) + pad.getHeight() - 1,
                        screenTop(lastShortcut) + lastShortcut.getHeight());

                described(layout, "Toggle function keys").performClick();
                assertNull(labeled(layout, "q"));
                labeled(layout, "F12").performClick();
                labeled(layout, "Del").performClick();
                assertArrayEquals(new int[]{KeyEvent.KEYCODE_F12}, sink.keys.get(0));
                assertArrayEquals(new int[]{KeyEvent.KEYCODE_FORWARD_DEL}, sink.keys.get(1));
                described(layout, "Toggle function keys").performClick();
                assertNotNull(labeled(layout, "q"));
                assertNull(labeled(layout, "F12"));
                described(layout, "Exit fullscreen").performClick();
                assertNotNull(described(layout, "Bottom toolbar"));
                assertFalse(labeled(layout, "q").isShown());
                assertNotNull(labeled(layout, "Shortcut 8"));
            }
        }
    }

    private static int screenLeft(View view) {
        int[] position = new int[2];
        view.getLocationOnScreen(position);
        return position[0];
    }

    private static int screenTop(View view) {
        int[] position = new int[2];
        view.getLocationOnScreen(position);
        return position[1];
    }

    private static void measureFullscreen(View view) {
        view.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 640, 480);
    }

    @Test public void dockCopiesThorPadArrangementAndKeepsPreferencesSeparate() {
        try (ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Context themed=new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls);
            Sink sink=new Sink();DesktopControlsPanel panel=new DesktopControlsPanel(themed,sink,()->{},()->{},true);
            c.get().setContentView(panel);
            assertNotNull(find(panel,DesktopTrackpad.class));
            assertFalse(labeled(panel,"q").isShown());
            described(panel,"Show or hide keyboard").performClick();
            assertTrue(labeled(panel,"q").isShown());
            labeled(panel,"Ctrl").performClick();labeled(panel,"a").performClick();
            assertArrayEquals(new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_A},sink.keys.get(0));
            labeled(panel,"Fn").performClick();labeled(panel,"F5").performClick();
            assertArrayEquals(new int[]{KeyEvent.KEYCODE_F5},sink.keys.get(1));
            assertEquals("combined",DesktopControlsConfig.loadDocked(themed).mode);
            assertEquals("keyboard",DesktopControlsConfig.load(themed).mode);
            assertNull(described(panel,"Android Home"));assertNull(described(panel,"Recents"));
        }
    }

    @Test public void keyboardHidesPadAndRestoredRightScrollLaneSendsOnlyWheelInput() {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Sink sink=new Sink();DesktopControlsPanel panel=new DesktopControlsPanel(
                    new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);
            c.get().setContentView(panel);panel.setMode(DesktopControlsPanel.Mode.COMBINED);assertFalse(find(panel,DesktopTrackpad.class).isShown());panel.setMode(DesktopControlsPanel.Mode.TRACKPAD);
            for(int[] size:new int[][]{{360,620},{540,620},{640,480},{800,620}}){
                panel.measure(View.MeasureSpec.makeMeasureSpec(size[0],View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(size[1],View.MeasureSpec.EXACTLY));panel.layout(0,0,size[0],size[1]);
                View pad=find(panel,DesktopTrackpad.class),strip=described(panel,"Vertical scroll strip");
                assertNotNull(strip);assertTrue(strip.getWidth()>=44);assertTrue(pad.getHeight()>=80);
                assertTrue(strip.getLeft()>=pad.getRight());
                assertTrue(pad.isShown());
                touch(strip,0,MotionEvent.ACTION_DOWN,20,20);touch(strip,30,MotionEvent.ACTION_MOVE,20,80);touch(strip,50,MotionEvent.ACTION_UP,20,80);
            }
            assertFalse(sink.scrolls.isEmpty());assertTrue(sink.moves.isEmpty());assertTrue(sink.buttons.isEmpty());
        }
    }

    @Test public void symbolsSendPcKeyChordsAndHeldMouseOwnersDoNotReleaseEachOther() {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Sink sink=new Sink();DesktopControlsPanel panel=new DesktopControlsPanel(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);c.get().setContentView(panel);panel.setMode(DesktopControlsPanel.Mode.COMBINED);
            labeled(panel,"!#").performClick();labeled(panel,":").performClick();labeled(panel,"\"").performClick();
            assertArrayEquals(new int[]{KeyEvent.KEYCODE_SHIFT_LEFT,KeyEvent.KEYCODE_SEMICOLON},sink.keys.get(0));
            assertArrayEquals(new int[]{KeyEvent.KEYCODE_SHIFT_LEFT,KeyEvent.KEYCODE_APOSTROPHE},sink.keys.get(1));
            View pad=find(panel,DesktopTrackpad.class),left=labeled(panel,"Left click");
            touch(pad,0,MotionEvent.ACTION_DOWN,10,10);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(430));
            touch(left,440,MotionEvent.ACTION_DOWN,10,10);touch(pad,450,MotionEvent.ACTION_UP,10,10);
            assertEquals(Arrays.asList("1:true"),sink.buttons);
            touch(left,460,MotionEvent.ACTION_CANCEL,10,10);assertEquals(Arrays.asList("1:true","1:false"),sink.buttons);
        }
    }

    @Test public void keyboardHoldsWasdForMultipleFingersAndSettingsReleasesThem() {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Sink sink=new Sink();DesktopControlsPanel panel=new DesktopControlsPanel(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);c.get().setContentView(panel);panel.setMode(DesktopControlsPanel.Mode.COMBINED);
            panel.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(480,View.MeasureSpec.EXACTLY));panel.layout(0,0,640,480);
            View w=labeled(panel,"w"),d=labeled(panel,"d");touch(w,0,MotionEvent.ACTION_DOWN,10,10);touch(d,10,MotionEvent.ACTION_DOWN,10,10);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500));
            assertEquals(Arrays.asList(KeyEvent.KEYCODE_W+":true",KeyEvent.KEYCODE_D+":true"),sink.held);
            touch(w,1600,MotionEvent.ACTION_UP,10,10);
            assertEquals(KeyEvent.KEYCODE_W+":false",sink.held.get(2));
            panel.showCustomization();assertEquals(KeyEvent.KEYCODE_D+":false",sink.held.get(3));
            touch(d,1700,MotionEvent.ACTION_CANCEL,10,10);assertEquals(4,sink.held.size());assertTrue(sink.keys.isEmpty());
        }
    }

    @Test public void smallerHeaderIconsFitWithinTheToolbar() {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            DesktopControlsPanel panel=new DesktopControlsPanel(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),new Sink(),()->{},()->{},true);c.get().setContentView(panel);
            for(int width:new int[]{320,360,640}){
                panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(480,View.MeasureSpec.EXACTLY));panel.layout(0,0,width,480);
                for(String label:new String[]{"Fn",c.get().getString(R.string.desktop_controls_customize),c.get().getString(R.string.desktop_controls_hide)}){View icon=label.equals("Fn")?labeled(panel,label):described(panel,label);assertEquals(36,icon.getWidth());assertEquals(36,icon.getHeight());assertTrue(icon.getTop()+icon.getHeight()<=40);}
            }
        }
    }

    @Test public void liveCasComparisonUpdatesImmediatelyAndCancelRestoresIt() {
        class CasSink extends Sink {
            boolean enabled=true;
            public boolean casAvailable(){return true;}
            public boolean casEnabled(){return enabled;}
            public void setCasEnabled(boolean on){enabled=on;}
            public String casStatus(){return enabled?"AMD CAS: active · 50%":"AMD CAS: off for comparison";}
        }
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            CasSink sink=new CasSink();DesktopControlsPanel panel=new DesktopControlsPanel(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);c.get().setContentView(panel);
            panel.showCustomization();String label="Preview AMD CAS sharpening";
            ((android.widget.CheckBox)labeled(panel,label)).setChecked(false);assertFalse(sink.enabled);
            assertNotNull(labeled(panel,"AMD CAS: off for comparison"));labeled(panel,"Cancel").performClick();assertTrue(sink.enabled);
            panel.showCustomization();((android.widget.CheckBox)labeled(panel,label)).setChecked(false);
            labeled(panel,c.get().getString(R.string.desktop_controls_apply)).performClick();assertFalse(sink.enabled);
        }
    }

    @Test public void fullPanelRoutesTwoFingerWasdToSeparateKeys() {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Sink sink=new Sink();DesktopControlsPanel panel=new DesktopControlsPanel(new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls),sink,()->{},()->{},true);c.get().setContentView(panel);panel.setMode(DesktopControlsPanel.Mode.COMBINED);
            panel.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(480,View.MeasureSpec.EXACTLY));panel.layout(0,0,640,480);
            int[] root=new int[2],a=new int[2],b=new int[2];panel.getLocationOnScreen(root);View w=labeled(panel,"w"),d=labeled(panel,"d");w.getLocationOnScreen(a);d.getLocationOnScreen(b);
            float x=a[0]-root[0]+w.getWidth()/2f,y=a[1]-root[1]+w.getHeight()/2f,dx=b[0]-root[0]+d.getWidth()/2f,dy=b[1]-root[1]+d.getHeight()/2f;
            multi(panel,0,MotionEvent.ACTION_DOWN,new int[]{0},new float[]{x,y});
            multi(panel,10,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{0,1},new float[]{x,y,dx,dy});
            assertEquals(Arrays.asList(KeyEvent.KEYCODE_W+":true",KeyEvent.KEYCODE_D+":true"),sink.held);
            multi(panel,800,MotionEvent.ACTION_POINTER_UP,new int[]{0,1},new float[]{x,y,dx,dy});
            assertEquals(KeyEvent.KEYCODE_W+":false",sink.held.get(2));
            multi(panel,900,MotionEvent.ACTION_UP,new int[]{1},new float[]{dx,dy});
            assertEquals(KeyEvent.KEYCODE_D+":false",sink.held.get(3));
        }
    }

    @Test public void fastOverlappingTapsReachTheKeysThroughTheGlassGaps() {
        try (var activity = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Context context = new ContextThemeWrapper(activity.get(), R.style.Theme_Nightjar_ThorControls);
            ThorTheme.saveMode(context, ThorTheme.GLASS);
            Sink sink = new Sink();
            DesktopControlsPanel panel = new DesktopControlsPanel(context, sink, () -> {}, () -> {}, true);
            activity.get().setContentView(panel);
            panel.setMode(DesktopControlsPanel.Mode.COMBINED);
            Thor019Test.layout(panel, 640, 480);

            View w = labeled(panel, "w");
            View e = labeled(panel, "e");
            View d = labeled(panel, "d");
            int[] panelPosition = new int[2];
            int[] first = new int[2];
            int[] second = new int[2];
            int[] third = new int[2];
            panel.getLocationOnScreen(panelPosition);
            w.getLocationOnScreen(first);
            e.getLocationOnScreen(second);
            d.getLocationOnScreen(third);
            assertEquals("Touch targets meet across the visual key gap", first[0] + w.getWidth(), second[0]);
            assertEquals("Touch targets meet between rows", first[1] + w.getHeight(), third[1]);
            // Tap inside the visual gutters, just within each key's touch area.
            float wx = first[0] - panelPosition[0] + w.getWidth() - 1;
            float wy = first[1] - panelPosition[1] + w.getHeight() - 1;
            float ex = second[0] - panelPosition[0] + 1;
            float ey = second[1] - panelPosition[1] + 1;
            float dx = third[0] - panelPosition[0] + 1;
            float dy = third[1] - panelPosition[1] + 1;
            int secondPointer = 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT;
            multi(panel, 0, MotionEvent.ACTION_DOWN, new int[] {0}, new float[] {wx, wy});
            multi(panel, 10, MotionEvent.ACTION_POINTER_DOWN | secondPointer,
                    new int[] {0, 1}, new float[] {wx, wy, ex, ey});
            multi(panel, 20, MotionEvent.ACTION_POINTER_UP,
                    new int[] {0, 1}, new float[] {wx, wy, ex, ey});
            multi(panel, 30, MotionEvent.ACTION_POINTER_DOWN | secondPointer,
                    new int[] {1, 2}, new float[] {ex, ey, dx, dy});
            multi(panel, 40, MotionEvent.ACTION_POINTER_UP,
                    new int[] {1, 2}, new float[] {ex, ey, dx, dy});
            multi(panel, 50, MotionEvent.ACTION_UP, new int[] {2}, new float[] {dx, dy});
            assertEquals(Arrays.asList(KeyEvent.KEYCODE_W + ":true", KeyEvent.KEYCODE_E + ":true",
                    KeyEvent.KEYCODE_W + ":false", KeyEvent.KEYCODE_D + ":true",
                    KeyEvent.KEYCODE_E + ":false", KeyEvent.KEYCODE_D + ":false"), sink.held);
        }
    }

    static void multi(View v,long time,int action,int[] ids,float[] xy){
        MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[ids.length];MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[ids.length];
        for(int i=0;i<ids.length;i++){props[i]=new MotionEvent.PointerProperties();props[i].id=ids[i];props[i].toolType=MotionEvent.TOOL_TYPE_FINGER;coords[i]=new MotionEvent.PointerCoords();coords[i].x=xy[2*i];coords[i].y=xy[2*i+1];coords[i].pressure=1;coords[i].size=1;}
        MotionEvent e=MotionEvent.obtain(0,time,action,ids.length,props,coords,0,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);
        try{v.dispatchTouchEvent(e);}finally{e.recycle();}
    }

    @Test public void settingsAreInlineAndCancelDoesNotPersistEdits() {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            Context themed=new ContextThemeWrapper(c.get(),R.style.Theme_Nightjar_ThorControls);
            DesktopControlsPanel panel=new DesktopControlsPanel(themed,new Sink(),()->{},()->{},true);c.get().setContentView(panel);
            android.app.Dialog before=org.robolectric.shadows.ShadowDialog.getLatestDialog();panel.showCustomization();
            assertSame(before,org.robolectric.shadows.ShadowDialog.getLatestDialog());
            android.widget.CheckBox toggle=(android.widget.CheckBox)labeled(panel,themed.getString(R.string.desktop_controls_tap_to_click));
            boolean original=toggle.isChecked();toggle.setChecked(!original);labeled(panel,"Cancel").performClick();
            assertEquals(original,DesktopControlsConfig.loadDocked(themed).tapToClick);
            panel.showCustomization();toggle=(android.widget.CheckBox)labeled(panel,themed.getString(R.string.desktop_controls_tap_to_click));toggle.setChecked(!original);labeled(panel,themed.getString(R.string.desktop_controls_apply)).performClick();
            assertEquals(!original,DesktopControlsConfig.loadDocked(themed).tapToClick);
        }
    }

    @Test public void holdToDragReleasesOnLiftAndCancelAndDoesNotClickTwice() {
        try (ActivityController<UiNavigationTest.Screen> c = Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            DesktopControlsConfig cfg=new DesktopControlsConfig();cfg.holdToDrag=true;
            Sink sink=new Sink();DesktopTrackpad pad=new DesktopTrackpad(c.get(),cfg,sink);
            touch(pad,0,MotionEvent.ACTION_DOWN,10,10);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(430));
            assertEquals(Arrays.asList("1:true"),sink.buttons);
            touch(pad,450,MotionEvent.ACTION_MOVE,80,40);
            touch(pad,500,MotionEvent.ACTION_UP,80,40);
            assertEquals(Arrays.asList("1:true","1:false"),sink.buttons);
            assertFalse(sink.moves.isEmpty());
            touch(pad,600,MotionEvent.ACTION_DOWN,10,10);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(430));
            touch(pad,1100,MotionEvent.ACTION_CANCEL,10,10);
            assertEquals(Arrays.asList("1:true","1:false","1:true","1:false"),sink.buttons);
        }
    }

    @Test public void movingBeforeTheHoldTimeoutNeverStartsADrag() {
        try (ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            DesktopControlsConfig cfg=new DesktopControlsConfig();cfg.holdToDrag=true;
            Sink sink=new Sink();DesktopTrackpad pad=new DesktopTrackpad(c.get(),cfg,sink);
            touch(pad,0,MotionEvent.ACTION_DOWN,0,0);touch(pad,60,MotionEvent.ACTION_MOVE,100,100);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500));
            touch(pad,600,MotionEvent.ACTION_UP,100,100);
            assertTrue(sink.buttons.isEmpty());
        }
    }

    @Test public void presentationPreservesStreamFocusAndReleasesHeldButtonsWhenDismissed() {
        try (ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()) {
            int id=ShadowDisplayManager.addDisplay("w540dp-h620dp-port-mdpi");
            DisplayManager displays=(DisplayManager)c.get().getSystemService(Context.DISPLAY_SERVICE);
            Sink sink=new Sink();
            ThorControlsPresentation p=new ThorControlsPresentation(c.get(),displays.getDisplay(id),sink,()->{});
            p.show();p.setActive(true);
            assertTrue(p.isShowing());
            assertTrue((p.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)!=0);
            android.app.Dialog before=org.robolectric.shadows.ShadowDialog.getLatestDialog();
            p.panel().showCustomization();
            assertSame(before,org.robolectric.shadows.ShadowDialog.getLatestDialog());
            labeled(p.panel(),"Cancel").performClick();
            View left=labeled(p.panel(),"Left click");assertNotNull(left);
            touch(left,0,MotionEvent.ACTION_DOWN,5,5);
            assertEquals(Arrays.asList("1:true"),sink.buttons);
            p.dismiss();
            assertEquals(Arrays.asList("1:true","1:false"),sink.buttons);
        }
    }

    static View described(View v,String text) {
        if(text.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){View found=described(((ViewGroup)v).getChildAt(i),text);if(found!=null)return found;}return null;
    }
    static View find(View v,Class<?> type){if(type.isInstance(v))return v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){View found=find(((ViewGroup)v).getChildAt(i),type);if(found!=null)return found;}return null;}
    static View labeled(View v,String text) {
        if(v instanceof TextView && text.contentEquals(((TextView)v).getText())) return v;
        if(v instanceof ViewGroup) for(int i=0;i<((ViewGroup)v).getChildCount();i++) {
            View found=labeled(((ViewGroup)v).getChildAt(i),text);if(found!=null)return found;
        }
        return null;
    }
    static void touch(View v,long time,int action,float x,float y) {
        MotionEvent event=MotionEvent.obtain(0,time,action,x,y,0);
        try { v.dispatchTouchEvent(event); } finally {event.recycle();}
    }
}
