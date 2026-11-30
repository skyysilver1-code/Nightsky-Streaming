package com.limelight;
import org.junit.Test;
import static org.junit.Assert.*;

public class GameThorControlsPolicyTest {
    @Test public void neverPlacesControlsOnTheStreamOrActivityDisplay() {
        assertFalse(GameThorControls.eligible(0,0,0,true));
        assertFalse(GameThorControls.eligible(4,0,4,true));
        assertFalse(GameThorControls.eligible(4,4,0,true));
        assertFalse(GameThorControls.eligible(4,0,0,false));
        assertTrue(GameThorControls.eligible(4,0,0,true));
    }
    @Test public void autoOpenRecognizesThorButDoesNotClaimOtherDevices() {
        assertTrue(GameThorControls.isThor("AYN","Thor Max"));
        assertTrue(GameThorControls.isThor("AYN","THOR"));
        assertFalse(GameThorControls.isThor("HONOR","MagicPad 2"));
        assertFalse(GameThorControls.isThor(null,null));
    }
}
