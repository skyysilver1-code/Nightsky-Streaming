package com.limelight.binding.input.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.limelight.nvstream.input.KeyboardPacket;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PcKeyboardEngineTest {
    private final List<String> events = new ArrayList<>();
    private final List<Byte> modifierBits = new ArrayList<>();
    private final PcKeyboardLayout layout = PcKeyboardLayout.byId(PcKeyboardLayout.US);
    private final PcKeyboardEngine engine = new PcKeyboardEngine((vk, down, modifiers) -> {
        events.add(Integer.toHexString(vk).toUpperCase() + (down ? "+" : "-"));
        modifierBits.add(modifiers);
    });

    private PcKey key(String id) {
        return layout.key(id);
    }

    private static final String SHIFT = "A0", CTRL = "A2", ALT = "A4", A = "41", B = "42";

    /** Every key down has been followed by its up. */
    private void assertNothingStuck() {
        Map<String, Integer> down = new HashMap<>();
        for (String event : events) {
            String vk = event.substring(0, event.length() - 1);
            int now = down.getOrDefault(vk, 0);
            down.put(vk, event.endsWith("+") ? 1 : 0);
            assertTrue(event, now == 1 || event.endsWith("+"));
        }
        for (Map.Entry<String, Integer> entry : down.entrySet()) {
            assertEquals("key " + entry.getKey() + " left down: " + events, 0, (int) entry.getValue());
        }
    }

    @Test
    public void aTouchIsKeyDownThenKeyUpSoGamesSeeItHeld() {
        engine.press(key("A"), 1, 0);
        assertEquals(List.of(A + "+"), events);
        engine.release(1);
        assertEquals(List.of(A + "+", A + "-"), events);
    }

    @Test
    public void anArmedModifierIsHeldForExactlyOneKey() {
        engine.tapModifier(PcModifier.SHIFT);
        assertTrue("nothing reaches the host until a key is pressed", events.isEmpty());
        engine.press(key("A"), 1, 0);
        engine.release(1);
        assertEquals(List.of(SHIFT + "+", A + "+", A + "-", SHIFT + "-"), events);
        assertEquals(KeyboardPacket.MODIFIER_SHIFT, (byte) modifierBits.get(1));
        assertFalse(engine.modifiers().isActive(PcModifier.SHIFT));

        events.clear();
        engine.press(key("B"), 1, 10);
        engine.release(1);
        assertEquals(List.of(B + "+", B + "-"), events);
    }

    @Test
    public void aLockedModifierStaysDownUntilTappedAgain() {
        engine.tapModifier(PcModifier.CTRL);
        engine.tapModifier(PcModifier.CTRL);
        assertEquals(List.of(CTRL + "+"), events);
        for (String id : new String[] {"C", "V"}) {
            engine.press(key(id), 1, 0);
            engine.release(1);
        }
        assertEquals(List.of(CTRL + "+", "43+", "43-", "56+", "56-"), events);
        assertEquals(StickyModifiers.State.LOCKED, engine.modifiers().state(PcModifier.CTRL));
        engine.tapModifier(PcModifier.CTRL);
        assertEquals(CTRL + "-", events.get(events.size() - 1));
        assertEquals(StickyModifiers.State.OFF, engine.modifiers().state(PcModifier.CTRL));
        assertNothingStuck();
    }

    @Test
    public void tappingTheModifierKeysUsesTheSameStateMachine() {
        engine.press(key("ShiftL"), 1, 0);
        engine.release(1);
        assertEquals(StickyModifiers.State.ONCE, engine.modifiers().state(PcModifier.SHIFT));
        engine.press(key("ShiftR"), 2, 0);
        assertEquals(StickyModifiers.State.LOCKED, engine.modifiers().state(PcModifier.SHIFT));
        engine.press(key("ShiftL"), 3, 0);
        assertEquals(StickyModifiers.State.OFF, engine.modifiers().state(PcModifier.SHIFT));
        assertNothingStuck();
    }

    @Test
    public void severalModifiersTogetherReleaseInTheirOwnTime() {
        engine.tapModifier(PcModifier.CTRL);
        engine.tapModifier(PcModifier.ALT);
        engine.press(key("Del"), 1, 0);
        byte bits = KeyboardPacket.MODIFIER_CTRL | KeyboardPacket.MODIFIER_ALT;
        assertEquals(bits, (byte) modifierBits.get(modifierBits.size() - 1));
        engine.release(1);
        assertNothingStuck();
        assertFalse(engine.modifiers().any());
    }

    private static final String WIN = "5B", NEUTRAL = "E8";

    @Test
    public void aLockedAltNeverUsedWithAKeyIsNotTakenAsAMenuTap() {
        events.clear();
        engine.tapModifier(PcModifier.ALT);
        engine.tapModifier(PcModifier.ALT);
        assertEquals(List.of(ALT + "+"), events);
        engine.tapModifier(PcModifier.ALT);
        assertEquals(List.of(ALT + "+", NEUTRAL + "+", NEUTRAL + "-", ALT + "-"), events);
        assertNothingStuck();
    }

    @Test
    public void tappingWinTwiceSendsAStandaloneWindowsKeyTapWithoutNeutralKey() {
        // First tap arms Win for combos (Win+D, Win+R, ...); second tap sends a standalone
        // Win press+release so the Windows Start menu opens cleanly (issue #209).
        engine.tapModifier(PcModifier.WIN);
        assertEquals(StickyModifiers.State.ONCE, engine.modifiers().state(PcModifier.WIN));
        assertTrue(events.isEmpty());
        engine.tapModifier(PcModifier.WIN);
        assertEquals(StickyModifiers.State.OFF, engine.modifiers().state(PcModifier.WIN));
        assertEquals(List.of(WIN + "+", WIN + "-"), events);
        assertNothingStuck();
    }

    @Test
    public void floatingWinDisarmsWithAnUnmodifiedStartTapAndStillSupportsShortcuts() {
        PcKeyboardEngine floating = new PcKeyboardEngine((vk, down, modifiers) -> {
            events.add(Integer.toHexString(vk).toUpperCase() + (down ? "+" : "-"));
            modifierBits.add(modifiers);
        }, true);
        floating.tapModifier(PcModifier.WIN);
        assertTrue(events.isEmpty());
        assertEquals(StickyModifiers.State.ONCE, floating.modifiers().state(PcModifier.WIN));
        floating.tapModifier(PcModifier.WIN);
        assertEquals(List.of(WIN + "+", WIN + "-"), events);
        assertEquals(List.of(KeyboardPacket.MODIFIER_META, (byte) 0), modifierBits);
        assertFalse(floating.modifiers().isActive(PcModifier.WIN));

        events.clear();
        floating.tapModifier(PcModifier.WIN);
        floating.press(key("E"), 1, 0);
        floating.release(1);
        assertEquals(List.of(WIN + "+", "45+", "45-", WIN + "-"), events);
        floating.tapModifier(PcModifier.WIN);
        floating.releaseAll();
        assertEquals(4, events.size());
    }

    @Test
    public void floatingLettersFollowCapsAndShiftAndCapsSurvivesClosing() {
        assertFalse(engine.capsLockActive());
        assertEquals("a", key("A").floatingLabelFor(false, false, engine.capsLockActive()));
        assertEquals("A", key("A").floatingLabelFor(true, false, engine.capsLockActive()));

        engine.press(key("Caps"), 1, 0);
        engine.press(key("Caps"), 2, 0);
        engine.release(2);
        assertEquals(List.of("14+"), events);
        assertTrue(engine.capsLockActive());
        assertEquals("A", key("A").floatingLabelFor(false, false, engine.capsLockActive()));
        assertEquals("a", key("A").floatingLabelFor(true, false, engine.capsLockActive()));
        assertEquals("2", key("2").floatingLabelFor(false, false, engine.capsLockActive()));
        assertEquals("@", key("2").floatingLabelFor(true, false, engine.capsLockActive()));

        engine.releaseAll();
        assertTrue(engine.capsLockActive());
        engine.press(key("Caps"), 1, 1);
        engine.release(1);
        assertFalse(engine.capsLockActive());
        assertEquals("a", key("A").floatingLabelFor(false, false, engine.capsLockActive()));
        assertNothingStuck();
    }

    @Test
    public void closingWithALockedAltSendsTheNeutralKeyBeforeLettingGo() {
        engine.tapModifier(PcModifier.ALT);
        engine.tapModifier(PcModifier.ALT);
        engine.releaseAll();
        assertEquals(List.of(ALT + "+", NEUTRAL + "+", NEUTRAL + "-", ALT + "-"), events);
    }

    @Test
    public void aWinHeldForAKeyIsNotFollowedByTheNeutralKey() {
        engine.tapModifier(PcModifier.WIN);
        engine.press(key("E"), 1, 0);
        engine.release(1);
        assertEquals(List.of(WIN + "+", "45+", "45-", WIN + "-"), events);
    }

    @Test
    public void aHeldKeyRepeatsAfterTheDelayAndOnlyWhileHeld() {
        engine.press(key("A"), 1, 1000);
        engine.tick(1000 + PcKeyboardEngine.REPEAT_DELAY_MS - 1);
        assertEquals(1, events.size());
        engine.tick(1000 + PcKeyboardEngine.REPEAT_DELAY_MS);
        assertEquals(List.of(A + "+", A + "+"), events);
        engine.tick(1000 + PcKeyboardEngine.REPEAT_DELAY_MS + PcKeyboardEngine.REPEAT_MS - 1);
        assertEquals(2, events.size());
        engine.tick(1000 + PcKeyboardEngine.REPEAT_DELAY_MS + PcKeyboardEngine.REPEAT_MS);
        assertEquals(3, events.size());
        engine.release(1);
        engine.tick(100000);
        assertEquals(4, events.size());
        assertFalse(engine.hasHeldKeys());
    }

    @Test
    public void keysThatDoNotRepeatNeverDo() {
        engine.press(key("Caps"), 1, 0);
        engine.press(key("Esc"), 2, 0);
        engine.tick(100000);
        assertEquals(List.of("14+", "1B+"), events);
        engine.releaseAll();
        assertNothingStuck();
    }

    @Test
    public void twoFingersHoldTwoKeysAndTheSameFingerCannotPressTwice() {
        engine.press(key("W"), 1, 0);
        engine.press(key("D"), 2, 0);
        engine.press(key("D"), 2, 0);
        assertEquals(List.of("57+", "44+"), events);
        engine.release(1);
        engine.release(2);
        assertNothingStuck();
    }

    @Test
    public void closingReleasesHeldKeysLockedAndArmedModifiers() {
        engine.tapModifier(PcModifier.CTRL);
        engine.tapModifier(PcModifier.CTRL);
        engine.tapModifier(PcModifier.SHIFT);
        engine.tapModifier(PcModifier.ALT);
        engine.tapModifier(PcModifier.ALT);
        engine.press(key("A"), 1, 0);
        engine.press(key("Space"), 2, 0);
        engine.releaseAll();
        assertNothingStuck();
        assertFalse(engine.hasHeldKeys());
        assertFalse(engine.modifiers().any());
        // The packets of the releases carry no modifier that was already let go.
        assertEquals(0, (byte) modifierBits.get(modifierBits.size() - 1));

        events.clear();
        engine.tick(1_000_000);
        engine.release(1);
        assertTrue("a late release after closing sends nothing", events.isEmpty());
    }

    @Test
    public void closingWithNothingPressedSendsNothing() {
        engine.releaseAll();
        assertTrue(events.isEmpty());
    }

    @Test
    public void armedModifierUsedByAHeldKeyIsNotReleasedUnderIt() {
        engine.tapModifier(PcModifier.SHIFT);
        engine.press(key("A"), 1, 0);
        // The key is still down, so Shift tapped again arms for the next key without releasing early.
        engine.tapModifier(PcModifier.SHIFT);
        engine.release(1);
        engine.press(key("B"), 2, 0);
        engine.release(2);
        assertNothingStuck();
    }

    @Test
    public void releaseTouchesReleasesTouchKeysAndArmedModifiersWhileKeepingPadAndLockedModifiers() {
        engine.tapModifier(PcModifier.CTRL);
        engine.tapModifier(PcModifier.CTRL); // locked
        engine.tapModifier(PcModifier.SHIFT); // armed once
        engine.press(key("A"), 1, 0); // touch pointer 1 consumes armed Shift
        engine.press(key("B"), PcKeyboardController.Pad.A, 0); // pad holds B

        engine.releaseTouches();
        assertFalse("touch key A released", engine.isHeld(1));
        assertTrue("pad key B stays held", engine.isHeld(PcKeyboardController.Pad.A));
        assertEquals(StickyModifiers.State.LOCKED, engine.modifiers().state(PcModifier.CTRL));
        assertFalse("armed shift released with touch key", engine.modifiers().isActive(PcModifier.SHIFT));
        assertTrue(events.contains(A + "-"));
        assertTrue(events.contains(SHIFT + "-"));
        assertFalse(events.contains(B + "-"));
        assertFalse(events.contains(CTRL + "-"));

        engine.releaseAll();
        assertNothingStuck();
    }

    // Finger-held modifiers, as on the bottom-screen keyboard: hold sends the key, tap arms, double tap keeps it armed.

    @Test
    public void aFingerHeldModifierSendsTheRealKeyWhileItRests() {
        engine.setTouchModifiers(true);
        engine.press(key("CtrlL"), 1, 0);
        assertEquals(List.of(CTRL + "+"), events);
        engine.release(1, 900);
        assertEquals(List.of(CTRL + "+", CTRL + "-"), events);
        assertFalse(engine.modifiers().isActive(PcModifier.CTRL));
        assertNothingStuck();
    }

    @Test
    public void aHeldModifierJoinsTheKeyPressedMeanwhile() {
        engine.setTouchModifiers(true);
        engine.press(key("ShiftL"), 1, 0);
        engine.press(key("A"), 2, 100);
        engine.release(2, 150);
        engine.release(1, 200);
        assertEquals(List.of(SHIFT + "+", A + "+", A + "-", SHIFT + "-"), events);
        assertFalse("a hold that joined a key arms nothing", engine.modifiers().isActive(PcModifier.SHIFT));
    }

    @Test
    public void aQuickTapArmsTheModifierForTheNextKey() {
        engine.setTouchModifiers(true);
        engine.press(key("CtrlL"), 1, 0);
        engine.release(1, 80);
        assertTrue(engine.modifiers().isActive(PcModifier.CTRL));
        events.clear();
        engine.press(key("A"), 2, 500);
        engine.release(2, 540);
        assertEquals(List.of(CTRL + "+", A + "+", A + "-", CTRL + "-"), events);
        assertFalse(engine.modifiers().isActive(PcModifier.CTRL));
    }

    @Test
    public void aDoubleTapKeepsTheModifierArmedUntilTappedAgain() {
        engine.setTouchModifiers(true);
        engine.press(key("AltL"), 1, 0);
        engine.release(1, 60);
        engine.press(key("AltL"), 2, 120);
        engine.release(2, 180);
        assertEquals(StickyModifiers.State.LOCKED, engine.modifiers().state(PcModifier.ALT));
        int start = events.size();
        engine.press(key("A"), 3, 500);
        engine.release(3, 540);
        engine.press(key("B"), 3, 600);
        engine.release(3, 640);
        assertEquals("Alt stays down under both keys", List.of(A + "+", A + "-", B + "+", B + "-"),
                events.subList(start, events.size()));
        assertEquals(KeyboardPacket.MODIFIER_ALT, (byte) modifierBits.get(start));
        assertEquals(KeyboardPacket.MODIFIER_ALT, (byte) modifierBits.get(start + 2));
        assertEquals(StickyModifiers.State.LOCKED, engine.modifiers().state(PcModifier.ALT));
        engine.press(key("AltL"), 4, 2000);
        engine.release(4, 2060);
        assertFalse(engine.modifiers().isActive(PcModifier.ALT));
        engine.releaseAll();
        assertNothingStuck();
    }

    @Test
    public void aSlowSecondTapOnAnArmedModifierDisarmsIt() {
        engine.setTouchModifiers(true);
        engine.press(key("ShiftL"), 1, 0);
        engine.release(1, 60);
        engine.press(key("ShiftL"), 2, 1000);
        engine.release(2, 1060);
        assertFalse(engine.modifiers().isActive(PcModifier.SHIFT));
        engine.releaseAll();
        assertNothingStuck();
    }

    @Test
    public void aCancelledTouchOnAModifierLeavesNothingStuck() {
        engine.setTouchModifiers(true);
        engine.press(key("ShiftL"), 1, 0);
        engine.releaseTouches();
        assertFalse(engine.modifiers().isActive(PcModifier.SHIFT));
        assertNothingStuck();
    }

    @Test
    public void aDoubleFingerTapOnWinOpensTheStartMenuInsteadOfLockingIt() {
        engine.setTouchModifiers(true);
        engine.press(key("WinL"), 1, 0);
        engine.release(1, 60);
        engine.press(key("WinL"), 2, 120);
        engine.release(2, 180);
        assertEquals(StickyModifiers.State.OFF, engine.modifiers().state(PcModifier.WIN));
        assertEquals("Win goes down and up alone, with no neutral key to hide the Start menu",
                List.of(WIN + "+", WIN + "-", WIN + "+", WIN + "-"),
                events.stream().filter(e -> !e.startsWith(NEUTRAL)).collect(java.util.stream.Collectors.toList()));
        assertFalse(events.subList(2, events.size()).contains(NEUTRAL + "+"));
        assertNothingStuck();
    }
}
