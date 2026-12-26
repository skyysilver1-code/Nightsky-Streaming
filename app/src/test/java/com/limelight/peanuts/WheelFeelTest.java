package com.limelight.peanuts;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** Nightsky: what the wheel page's steering wheel and pedals feel like, without a motor. */
public class WheelFeelTest {
    private final List<Integer> played = new ArrayList<>();
    private final List<Float> strengths = new ArrayList<>();
    private final WheelFeel feel = new WheelFeel((effect, strength) -> { played.add(effect); strengths.add(strength); return 14; });
    private boolean rumble;
    private long now = 1000;

    public WheelFeelTest() { feel.wheel = 0.4f; feel.pedals = 0.6f; }

    private void turn(float degrees) { feel.update(degrees, 90, true, 0, 0, now += 200, () -> rumble); }
    private void press(float brake, float gas) { feel.update(0, 90, false, brake, gas, now += 100, () -> rumble); }
    private List<Integer> took() { List<Integer> p = new ArrayList<>(played); played.clear(); return p; }

    @Test
    public void everyFineStepOfTheWheelTicksOnce() {
        turn(0); turn(1); turn(1.9f);
        assertEquals("not a notch yet", List.of(), took());
        turn(2.1f); turn(4.1f); turn(6.1f);
        assertEquals(List.of(1, 1, 1), took());
        turn(5.9f); turn(6.2f); turn(5.8f);
        assertEquals("trembling on a notch is not felt", List.of(), took());
        turn(3.9f);
        assertEquals(List.of(1), took());
        feel.wheelNotch = 1; feel.reset();
        for (int d = 1; d <= 10; d++) turn(d);
        assertEquals("as close as the slider goes", 10, took().size());
    }

    @Test
    public void theMiddleClicksTheLockThudsAndLettingGoTicks() {
        turn(0); turn(10); took();
        turn(-1);
        assertEquals(List.of(WheelFeel.CLICK), took());
        turn(1); turn(-1);
        assertEquals("once, until it was turned away", List.of(), took());
        turn(-90);
        assertEquals(List.of(WheelFeel.THUD), took());
        turn(-90); turn(-89); turn(-90);
        assertEquals(List.of(), took());
        feel.update(0, 90, false, 0, 0, now += 100, () -> false);
        assertEquals("back in the middle", List.of(WheelFeel.TICK), took());
    }

    @Test
    public void thePedalsGrowStrongerAndCloserAndEndInAClickOrAThud() {
        press(0, 0.04f); press(0, 0.10f);
        assertEquals(List.of(WheelFeel.TICK, WheelFeel.TICK), took());
        press(0, 0.70f);
        assertTrue(strengths.get(2) > strengths.get(1));
        took();
        press(0, 0.71f); press(0, 0.735f);
        assertTrue("three hundredths apart", took().size() <= 1);
        press(0, 0.90f); took();
        press(0, 0.92f); press(0, 0.94f); press(0, 0.96f);
        assertEquals("closer near the end", 3, took().size());
        press(0, 1);
        assertEquals(List.of(WheelFeel.CLICK), took());
        press(0, 0);
        assertEquals("let go: nothing", List.of(), took());
        press(0.5f, 0); press(1, 0);
        assertEquals(List.of(WheelFeel.LOW_TICK, WheelFeel.THUD), took());
    }

    @Test
    public void aFastTurnIsNotMoreThanTheMotorCanPlayAndRumbleAndTheSwitchSilenceIt() {
        for (int k = 1; k <= 40; k++) feel.update(k * 2, 90, true, 0, 0, 5000 + k * 5, () -> false);
        int close = took().size();
        assertTrue("fast, but not faster than the motor", close >= 6 && close <= 200 / (14 + WheelFeel.TICK_REST_MS) + 1);
        feel.wheelNotch = 10; feel.reset();
        for (int k = 1; k <= 40; k++) feel.update(k * 2, 90, true, 0, 0, 7000 + k * 5, () -> false);
        assertTrue("wide notches are still single ticks", took().size() <= 3);
        feel.wheelNotch = 2; feel.reset();
        rumble = true; now = 9000; turn(0); turn(20);
        assertEquals("the game's rumble goes on", List.of(), took());
        rumble = false; feel.on = false; turn(40); feel.sample(WheelFeel.TICK, 1, now);
        assertEquals(List.of(), took());
        feel.on = true; feel.wheel = 0; turn(60);
        assertEquals("at 0", List.of(), took());
    }
}
