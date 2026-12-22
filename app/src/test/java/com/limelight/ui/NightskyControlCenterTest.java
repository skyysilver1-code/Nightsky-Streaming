package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import com.limelight.nvstream.http.NvApp;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.limelight.ui.ControlCenterTest.everything;
import static com.limelight.ui.ControlCenterTest.open;
import static com.limelight.ui.StreamMenu.Item.*;
import static org.junit.Assert.*;

/**
 * Nightsky's own tiles on the Control Center: each one has a module, the Android-only rows are placed where the old menu
 * had them, and the customize-buttons editor moves a tile between its tab's cards and its list.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = ControlCenterTest.HANDHELD)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NightskyControlCenterTest {
    @Before
    public void quiet() {
        ControlCenterTest.quietDevice();
    }

    @After
    public void forget() {
        ControlCenterTest.forgetDevice();
    }

    private static StreamMenu.Options nightsky() throws Exception {
        StreamMenu.Options o = everything(NvApp.Role.STREAM);
        o.thorControlsAvailable = true;
        o.customPresetsAvailable = true;
        o.presetLabel = "Handheld 60";
        return o;
    }

    private static boolean onCards(ControlCenterModel.Page page, String id) {
        for (StreamMenuModel.Cell cell : page.cards) if (id.equals(cell.id)) return true;
        return false;
    }

    @Test
    public void nightskysTilesHaveAModuleAndTheAndroidRowsSitWhereTheyDid() throws Exception {
        try (var controller = Robolectric.buildActivity(Activity.class).setup().visible()) {
            List<StreamMenu.Item> chosen = new ArrayList<>();
            StreamMenu menu = open(controller.get(), nightsky(), chosen, null);
            ControlCenterModel.Dock dock = menu.dock();
            assertNotNull(dock);
            assertEquals(ControlCenterModel.QUICK, dock.moduleOf("floating_keyboard"));
            assertEquals(ControlCenterModel.QUICK, dock.moduleOf("thor_controls"));
            assertEquals(ControlCenterModel.PICTURE, dock.moduleOf("cas"));
            assertEquals("Apply preset is on Quick", ControlCenterModel.QUICK, dock.moduleOf("apply_preset"));
            List<String> quickRows = dock.page(ControlCenterModel.QUICK).rows;
            assertEquals("Customize buttons ends Quick's list", "menu_buttons", quickRows.get(quickRows.size() - 1));
            for (String id : new String[] {"floating_keyboard", "thor_controls", "cas", "apply_preset"}) {
                int pages = 0;
                for (ControlCenterModel.Page page : dock.pages) if (page.holds(id)) pages++;
                assertEquals(id + " is on exactly one page", 1, pages);
                assertNotNull(id + " is drawn", menu.reveal(StreamMenuCatalog.find(
                        StreamMenuCatalog.pageEntries(controller.get(), StreamMenu.Page.MAIN, nightsky()), id).item));
            }
            menu.sheet().dismiss();
        }
    }

    @Test
    public void aTileMovedToTheListStaysThereUntilReset() throws Exception {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        prefs.edit().putStringSet("nightsky_stream_menu_moved_to_more", Set.of("floating_keyboard")).commit();
        try (var controller = Robolectric.buildActivity(Activity.class).setup().visible()) {
            StreamMenu menu = open(controller.get(), nightsky(), new ArrayList<>(), null);
            ControlCenterModel.Page quick = menu.dock().page(ControlCenterModel.QUICK);
            assertFalse(onCards(quick, "floating_keyboard"));
            assertTrue("moved to Quick's list", quick.rows.contains("floating_keyboard"));
            menu.sheet().dismiss();
        }
        prefs.edit().remove("nightsky_stream_menu_moved_to_more").commit();
        try (var controller = Robolectric.buildActivity(Activity.class).setup().visible()) {
            StreamMenu menu = open(controller.get(), nightsky(), new ArrayList<>(), null);
            assertTrue(onCards(menu.dock().page(ControlCenterModel.QUICK), "floating_keyboard"));
            menu.sheet().dismiss();
        }
    }

    @Test
    public void everyNightskyItemHasALabel() throws Exception {
        try (var controller = Robolectric.buildActivity(Activity.class).setup().visible()) {
            for (StreamMenu.Item item : new StreamMenu.Item[] {FLOATING_KEYBOARD, THOR_CONTROLS, CAS, APPLY_PRESET,
                    CONTROLLER_MOUSE_SETTINGS, MENU_BUTTONS, RATE_CHANGE, BITRATE}) {
                assertNotNull(item.name(), StreamMenuCatalog.id(item));
            }
            assertFalse(controller.get().getString(com.limelight.R.string.stream_buttons_list).isEmpty());
        }
    }

    @Test
    public void theGamepadAndItsLayoutEditorAreQuickCardsWithTheControlsPanel() throws Exception {
        try (var controller = Robolectric.buildActivity(Activity.class).setup().visible()) {
            StreamMenu menu = open(controller.get(), nightsky(), new ArrayList<>(), null);
            ControlCenterModel.Page quick = menu.dock().page(ControlCenterModel.QUICK);
            assertTrue("Show gamepad", onCards(quick, "gamepad"));
            assertTrue("Edit gamepad layout", onCards(quick, "gamepad_layout"));
            assertEquals("Gamepad", controller.get().getString(StreamMenu.tileLabel("gamepad")));
            assertEquals("Edit gamepad", controller.get().getString(StreamMenu.tileLabel("gamepad_layout")));
            menu.sheet().dismiss();
        }
        try (var controller = Robolectric.buildActivity(Activity.class).setup().visible()) {
            StreamMenu.Options o = nightsky();
            o.thorControlsAvailable = false;
            StreamMenu menu = open(controller.get(), o, new ArrayList<>(), null);
            ControlCenterModel.Page quick = menu.dock().page(ControlCenterModel.QUICK);
            assertFalse("no controls panel, no gamepad", onCards(quick, "gamepad"));
            menu.sheet().dismiss();
        }
    }
}
