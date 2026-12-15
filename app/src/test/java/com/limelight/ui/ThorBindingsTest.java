package com.limelight.ui;

import android.app.Application;
import android.preference.PreferenceManager;
import android.view.KeyEvent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class)
public class ThorBindingsTest {
    @Test public void everyPickerKeyHasAHostTranslation(){
        com.limelight.binding.input.KeyboardTranslator translator=new com.limelight.binding.input.KeyboardTranslator();
        for(int code:ThorInputAction.KEY_CODES)assertNotEquals(ThorInputAction.keyName(code),0,translator.translate(code,-1));
    }
    @Test public void profilesPersistIndependentButtonsAndTheSelectedProfile(){
        Application c=RuntimeEnvironment.getApplication();ThorBindings b=ThorBindings.load(c);
        assertEquals(15,b.hotkeys.length);assertEquals("Default",b.profile);
        assertTrue(b.create("Aion 2",true));b.hotkeys[0]=new ThorInputAction(ThorInputAction.Kind.KEY,"Heal",new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_F5},0,true);
        assertTrue(b.create("Desktop",false));b.hotkeys[0]=ThorInputAction.mouse("Back",4);
        b.select("Aion 2");b.visible=true;b.scrollLeft=true;b.clock24=true;b.left=ThorInputAction.mouse("",3);b.save(c);
        ThorBindings loaded=ThorBindings.load(c);assertEquals("Aion 2",loaded.profile);assertEquals("Heal",loaded.hotkeys[0].label);assertArrayEquals(new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_F5},loaded.hotkeys[0].keys);
        assertTrue(loaded.visible);assertTrue(loaded.scrollLeft);assertTrue(loaded.clock24);assertEquals(3,loaded.left.value);
        assertTrue(loaded.select("Default"));assertEquals(KeyEvent.KEYCODE_ESCAPE,loaded.hotkeys[0].keys[0]);
        assertTrue(loaded.select("Desktop"));assertEquals(4,loaded.hotkeys[0].value);
    }
    @Test public void screenPadIsOffUntilTurnedOnAndPersists(){
        Application c=RuntimeEnvironment.getApplication();assertFalse(ScreenPad.enabled(c));
        ThorBindings b=ThorBindings.load(c);b.screenPad=true;b.save(c);assertTrue(ScreenPad.enabled(c));
    }
    @Test public void scrollPadAndHiddenToolbarButtonsAreOffUntilChosenAndPersist(){
        Application c=RuntimeEnvironment.getApplication();ThorBindings b=ThorBindings.load(c);
        assertFalse(b.padScroll);assertEquals(0,b.topHidden);
        b.padScroll=true;b.topHidden=ThorBindings.TOP_FN|ThorBindings.TOP_FULLSCREEN|512;b.save(c);
        ThorBindings loaded=ThorBindings.load(c);assertTrue(loaded.padScroll);
        assertTrue(loaded.topHidden(ThorBindings.TOP_FN));assertTrue(loaded.topHidden(ThorBindings.TOP_FULLSCREEN));
        assertFalse(loaded.topHidden(ThorBindings.TOP_HOTKEYS));assertEquals("unknown bits are dropped",ThorBindings.TOP_FN|ThorBindings.TOP_FULLSCREEN,loaded.topHidden);
    }
    @Test public void scrollPadWidthDefaultsToOneHundredPersistsAndStaysInRange(){
        Application c=RuntimeEnvironment.getApplication();ThorBindings b=ThorBindings.load(c);
        assertEquals(100,b.scrollPadWidth);
        b.scrollPadWidth=140;b.save(c);assertEquals(140,ThorBindings.load(c).scrollPadWidth);
        b.scrollPadWidth=900;b.save(c);assertEquals(ThorBindings.SCROLL_PAD_WIDTH_MAX,ThorBindings.load(c).scrollPadWidth);
        b.scrollPadWidth=1;b.save(c);assertEquals(ThorBindings.SCROLL_PAD_WIDTH_MIN,ThorBindings.load(c).scrollPadWidth);
    }
    @Test public void scrollVibrationIsOnAndBackspaceStaysInPlaceUntilChosen(){
        Application c=RuntimeEnvironment.getApplication();ThorBindings b=ThorBindings.load(c);
        assertTrue(b.scrollHaptics);assertFalse(b.backspaceTop);
        b.scrollHaptics=false;b.backspaceTop=true;b.save(c);
        ThorBindings loaded=ThorBindings.load(c);assertFalse(loaded.scrollHaptics);assertTrue(loaded.backspaceTop);
    }
    @Test public void namesAreUniqueBoundedAndLastProfileCannotBeDeleted(){
        ThorBindings b=new ThorBindings();assertFalse(b.delete());assertFalse(b.create("  ",false));assertFalse(b.create("default",false));
        assertTrue(b.create(" Aion 2 ",true));assertEquals("Aion 2",b.profile);assertFalse(b.rename("DEFAULT"));assertTrue(b.rename("Games"));
        assertTrue(b.delete());assertEquals("Default",b.profile);
        for(int i=1;i<20;i++)assertTrue(b.create("Profile "+i,false));assertFalse(b.create("Overflow",false));
    }
    @Test public void corruptMappingsFallBackToSafeDefaults(){
        Application c=RuntimeEnvironment.getApplication();PreferenceManager.getDefaultSharedPreferences(c).edit().putString(ThorBindings.PREF,"{\"hotkeys\":[{\"kind\":\"MOUSE\",\"value\":900}],\"right\":{\"kind\":\"KEY\",\"keys\":[3]},\"profiles\":[{\"name\":\"\"}]}").apply();
        ThorBindings b=ThorBindings.load(c);assertEquals(KeyEvent.KEYCODE_ESCAPE,b.hotkeys[0].keys[0]);assertEquals(ThorInputAction.Kind.KEYBOARD,b.right.kind);assertEquals(1,b.profiles.size());
        PreferenceManager.getDefaultSharedPreferences(c).edit().putString(ThorBindings.PREF,"bad json").apply();assertEquals(15,ThorBindings.load(c).hotkeys.length);
    }
}
