package com.limelight.preferences;
import android.app.Application;
import android.preference.Preference;
import android.preference.PreferenceGroup;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,shadows=com.limelight.PcViewLifecycleTest.NoNativeMoonBridge.class,instrumentedPackages="com.limelight.nvstream.jni")
public class SharpSettingsVisibilityTest {
 @Test public void allSectionsExposeTheirRowsWithoutMoreButtons() {
  try(var controller=Robolectric.buildActivity(StreamSettings.class).setup()) {
   StreamSettings screen=controller.get();
   for(String section:StreamSettings.SECTIONS.keySet()) {
    screen.moreOpen.clear();screen.showSection(section);SettingsStructureTest.settle(screen);
    StreamSettings.SettingsFragment f=(StreamSettings.SettingsFragment)SettingsStructureTest.shown(screen);
    assertNoMore(f.getPreferenceScreen());
   }
   screen.showSection("display");SettingsStructureTest.settle(screen);
   StreamSettings.SettingsFragment f=(StreamSettings.SettingsFragment)SettingsStructureTest.shown(screen);
   assertNotNull("formerly folded display control must be directly reachable",f.getPreferenceScreen().findPreference("checkbox_stretch_video"));
  }
 }
 private void assertNoMore(PreferenceGroup group) {
  for(int i=0;i<group.getPreferenceCount();i++) {
   Preference p=group.getPreference(i);
   assertFalse("More row still shown: "+p.getKey(),p.getKey()!=null&&p.getKey().startsWith("more_"));
   if(p instanceof PreferenceGroup)assertNoMore((PreferenceGroup)p);
  }
 }
}
