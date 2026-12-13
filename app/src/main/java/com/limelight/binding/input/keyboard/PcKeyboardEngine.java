package com.limelight.binding.input.keyboard;

import com.limelight.binding.input.KeyboardTranslator;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/**
 * Turns presses on the on-screen keyboard into key events for the host, and guarantees that every
 * key and modifier it pressed is released again. It has no view or connection: the owner passes the
 * time in and receives each event through {@link Output}.
 *
 * <p>A key is sent down when it is pressed and up when it is released, so a game sees it held. While it
 * is held it repeats like a PC keyboard. A modifier that was only armed is held down for the one key
 * that uses it; a locked modifier is held from the moment it locks until it unlocks.
 */
public final class PcKeyboardEngine {
    /** The first repeat comes after this long, then one every {@link #REPEAT_MS}. */
    public static final long REPEAT_DELAY_MS = 400;
    public static final long REPEAT_MS = 40;

    public interface Output {
        /** One key event for the host; {@code modifiers} are the {@code KeyboardPacket.MODIFIER_*} bits then down. */
        void send(int vk, boolean down, byte modifiers);
    }

    private static final class Held {
        final Object owner;
        final PcKey key;
        final List<PcModifier> usedUp = new ArrayList<>(2);
        long nextRepeat;

        Held(Object owner, PcKey key) {
            this.owner = owner;
            this.key = key;
        }
    }

    private static final PcModifier[] MODIFIERS = PcModifier.values();
    /** A key Windows ignores, sent between a lone Alt or Win going down and up so it is not taken as a tap. */
    public static final int NEUTRAL_VK = 0xE8;

    private final Output output;
    private final boolean openStartOnWinDisarm;
    private boolean capsLockActive;
    private final StickyModifiers sticky = new StickyModifiers();
    private final EnumMap<PcModifier, Boolean> hostDown = new EnumMap<>(PcModifier.class);
    /** Whether a key was pressed while the modifier was down, so letting it go is not a lone tap. */
    private final boolean[] combined = new boolean[MODIFIERS.length];
    private final List<Held> held = new ArrayList<>();
    // Nightsky: with touch-held modifiers a finger on Shift, Ctrl, Alt or Win sends the real key while it rests there
    // (so it registers in a keyboard test), a quick tap arms it for the next key, and a second quick tap keeps it armed
    // until it is tapped again, as on the AYN Thor's bottom-screen keyboard.
    public static final long MODIFIER_TAP_MS = 400, MODIFIER_DOUBLE_TAP_MS = 300;
    private boolean touchModifiers;
    private long lastNow;
    private final List<ModifierTouch> modifierTouches = new ArrayList<>(2);
    private final EnumMap<PcModifier, Long> lastModifierTap = new EnumMap<>(PcModifier.class);

    private static final class ModifierTouch {
        final Object owner;
        final PcModifier modifier;
        final StickyModifiers.State before;
        final long down;
        boolean combinedWithKey;

        ModifierTouch(Object owner, PcModifier modifier, StickyModifiers.State before, long down) {
            this.owner = owner;
            this.modifier = modifier;
            this.before = before;
            this.down = down;
        }
    }

    /** Switches finger-held modifiers on: hold sends the key, tap arms, double tap keeps it armed. */
    public void setTouchModifiers(boolean enabled) {
        touchModifiers = enabled;
    }

    /** Whether a finger is resting on the modifier key, so the view draws it pressed. */
    public boolean isModifierTouched(PcKey key) {
        if (key.modifier == null) return false;
        for (int i = 0; i < modifierTouches.size(); i++) {
            if (modifierTouches.get(i).modifier == key.modifier) return true;
        }
        return false;
    }

    private ModifierTouch findModifierTouch(Object owner) {
        for (int i = 0; i < modifierTouches.size(); i++) {
            if (modifierTouches.get(i).owner.equals(owner)) return modifierTouches.get(i);
        }
        return null;
    }

    private void modifierDown(PcModifier modifier, Object owner, long now) {
        if (findModifierTouch(owner) != null) return;
        modifierTouches.add(new ModifierTouch(owner, modifier, sticky.state(modifier), now));
        setHostDown(modifier, true);
    }

    private void modifierUp(ModifierTouch touch, long now) {
        modifierTouches.remove(touch);
        PcModifier modifier = touch.modifier;
        boolean tap = !touch.combinedWithKey && now - touch.down < MODIFIER_TAP_MS;
        if (tap) {
            Long last = lastModifierTap.get(modifier);
            if (touch.before == StickyModifiers.State.LOCKED) {
                sticky.set(modifier, StickyModifiers.State.OFF);
                lastModifierTap.remove(modifier);
            } else if (touch.before == StickyModifiers.State.ONCE) {
                boolean quick = last != null && now - last <= MODIFIER_DOUBLE_TAP_MS;
                lastModifierTap.remove(modifier);
                if (quick && modifier == PcModifier.WIN) {
                    // A double tap on Win is the Start menu: Win goes down and up on its own, with nothing to hide it.
                    sticky.set(modifier, StickyModifiers.State.OFF);
                    setHostDown(modifier, false, true);
                    return;
                }
                sticky.set(modifier, quick ? StickyModifiers.State.LOCKED : StickyModifiers.State.OFF);
            } else {
                sticky.set(modifier, StickyModifiers.State.ONCE);
                lastModifierTap.put(modifier, now);
            }
        } else if (touch.before != StickyModifiers.State.LOCKED) {
            // Held and used, or held long: let it go, and drop an arming it was resting on.
            sticky.set(modifier, StickyModifiers.State.OFF);
            lastModifierTap.remove(modifier);
        }
        // A locked modifier stays down; every other one is let go of now (an armed one rejoins with the next key).
        if (sticky.state(modifier) != StickyModifiers.State.LOCKED && !usedByHeldKey(modifier)
                && !modifierStillTouched(modifier)) {
            setHostDown(modifier, false);
        }
    }

    private boolean modifierStillTouched(PcModifier modifier) {
        for (int i = 0; i < modifierTouches.size(); i++) {
            if (modifierTouches.get(i).modifier == modifier) return true;
        }
        return false;
    }

    public PcKeyboardEngine(Output output) {
        this(output, false);
    }

    PcKeyboardEngine(Output output, boolean openStartOnWinDisarm) {
        this.output = output;
        this.openStartOnWinDisarm = openStartOnWinDisarm;
    }

    /** The Caps Lock state requested with this on-screen keyboard. */
    public boolean capsLockActive() {
        return capsLockActive;
    }

    public StickyModifiers modifiers() {
        return sticky;
    }

    /** Whether any key is held, so the owner knows to keep calling {@link #tick}. */
    public boolean hasHeldKeys() {
        return !held.isEmpty();
    }

    public boolean isHeld(Object owner) {
        return find(owner) != null;
    }

    /** Whether the key is down now, for any owner; the view draws it pressed. */
    public boolean isKeyHeld(PcKey key) {
        if (isModifierTouched(key)) return true;
        for (int i = 0; i < held.size(); i++) {
            if (held.get(i).key == key) return true;
        }
        return false;
    }

    /** Press a key for the given owner (a touch pointer or a controller button). A modifier key only changes state. */
    public void press(PcKey key, Object owner, long now) {
        lastNow = now;
        if (key.modifier != null) {
            if (touchModifiers && owner instanceof Integer) modifierDown(key.modifier, owner, now);
            else tapModifier(key.modifier);
            return;
        }
        if (find(owner) != null) return;
        for (int i = 0; i < modifierTouches.size(); i++) modifierTouches.get(i).combinedWithKey = true;
        if (key.vk == KeyboardTranslator.VK_CAPS_LOCK) {
            if (isKeyHeld(key)) return;
            capsLockActive = !capsLockActive;
        }
        Held entry = new Held(owner, key);
        for (PcModifier modifier : MODIFIERS) {
            if (isHostDown(modifier)) combined[modifier.ordinal()] = true;
            if (!sticky.isActive(modifier)) continue;
            setHostDown(modifier, true);
            combined[modifier.ordinal()] = true;
            // The key uses an armed modifier up; a locked one stays down for the keys after it.
            if (sticky.state(modifier) == StickyModifiers.State.ONCE) entry.usedUp.add(modifier);
        }
        entry.nextRepeat = now + REPEAT_DELAY_MS;
        held.add(entry);
        output.send(key.vk, true, hostBits());
        for (PcModifier modifier : entry.usedUp) sticky.set(modifier, StickyModifiers.State.OFF);
    }

    /** Release the key the owner pressed, and the armed modifiers it used. */
    public void release(Object owner) {
        release(owner, lastNow);
    }

    /** As {@link #release(Object)}, at the time the finger lifted. */
    public void release(Object owner, long now) {
        lastNow = Math.max(lastNow, now);
        ModifierTouch touch = findModifierTouch(owner);
        if (touch != null) {
            modifierUp(touch, now);
            return;
        }
        Held entry = find(owner);
        if (entry == null) return;
        held.remove(entry);
        output.send(entry.key.vk, false, hostBits());
        for (PcModifier modifier : entry.usedUp) {
            if (sticky.state(modifier) != StickyModifiers.State.LOCKED && !usedByHeldKey(modifier)) {
                setHostDown(modifier, false);
            }
        }
    }

    /** Repeat held keys that are due. Allocation-free. */
    public void tick(long now) {
        for (int i = 0; i < held.size(); i++) {
            Held entry = held.get(i);
            if (!entry.key.repeats || now < entry.nextRepeat) continue;
            entry.nextRepeat = now + REPEAT_MS;
            output.send(entry.key.vk, true, hostBits());
        }
    }

    /**
     * Tap a modifier: arm it, lock it, or release it.
     * For Win, a second tap while armed sends a standalone Windows key press and release
     * (opening the Start menu, issue #209) instead of locking and suppressing Start on release.
     */
    public void tapModifier(PcModifier modifier) {
        if (modifier == PcModifier.WIN && sticky.state(PcModifier.WIN) == StickyModifiers.State.ONCE) {
            sticky.set(PcModifier.WIN, StickyModifiers.State.OFF);
            if (!isHostDown(PcModifier.WIN)) {
                byte withWin = (byte) (hostBits() | PcModifier.WIN.bit);
                output.send(PcModifier.WIN.vk, true, withWin);
                output.send(PcModifier.WIN.vk, false, hostBits());
            }
            return;
        }
        StickyModifiers.State state = sticky.tap(modifier);
        // Armed modifiers reach the host with the next key; a locked one is held from now on. One a held
        // key still uses is let go with that key.
        if (state == StickyModifiers.State.LOCKED) setHostDown(modifier, true);
        else if (state == StickyModifiers.State.OFF && !usedByHeldKey(modifier)) setHostDown(modifier, false);
    }

    /** Release every key held by a touch pointer, leaving pad-owned keys and locked modifiers intact. */
    public void releaseTouches() {
        for (int i = modifierTouches.size() - 1; i >= 0; i--) {
            // A touch the system took away is a hold, not a tap.
            ModifierTouch touch = modifierTouches.get(i);
            touch.combinedWithKey = true;
            modifierUp(touch, lastNow);
        }
        for (int i = held.size() - 1; i >= 0; i--) {
            if (held.get(i).owner instanceof Integer) {
                release(held.get(i).owner);
            }
        }
    }

    /** Release every key and modifier this engine pressed and forget the sticky state. */
    public void releaseAll() {
        for (int i = held.size() - 1; i >= 0; i--) {
            Held entry = held.remove(i);
            output.send(entry.key.vk, false, hostBits());
        }
        modifierTouches.clear();
        lastModifierTap.clear();
        for (PcModifier modifier : MODIFIERS) setHostDown(modifier, false);
        sticky.clear();
    }

    private Held find(Object owner) {
        for (int i = 0; i < held.size(); i++) {
            if (held.get(i).owner.equals(owner)) return held.get(i);
        }
        return null;
    }

    private boolean usedByHeldKey(PcModifier modifier) {
        for (int i = 0; i < held.size(); i++) {
            if (held.get(i).usedUp.contains(modifier)) return true;
        }
        return false;
    }

    private boolean isHostDown(PcModifier modifier) {
        return Boolean.TRUE.equals(hostDown.get(modifier));
    }

    private void setHostDown(PcModifier modifier, boolean down) {
        setHostDown(modifier, down, false);
    }

    private void setHostDown(PcModifier modifier, boolean down, boolean allowMenuTap) {
        if (isHostDown(modifier) == down) return;
        if (down) {
            combined[modifier.ordinal()] = false;
        } else if (!allowMenuTap && !combined[modifier.ordinal()] &&
                (modifier == PcModifier.ALT || modifier == PcModifier.WIN)) {
            // Alt or Win let go with nothing between would open the menu bar or the Start menu, as on a PC.
            output.send(NEUTRAL_VK, true, hostBits());
            output.send(NEUTRAL_VK, false, hostBits());
        }
        hostDown.put(modifier, down);
        output.send(modifier.vk, down, hostBits());
    }

    private byte hostBits() {
        int bits = 0;
        for (PcModifier modifier : MODIFIERS) {
            if (isHostDown(modifier)) bits |= modifier.bit;
        }
        return (byte) bits;
    }
}
