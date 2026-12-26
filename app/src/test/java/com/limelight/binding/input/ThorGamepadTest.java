package com.limelight.binding.input;

import com.limelight.nvstream.input.ControllerPacket;
import org.junit.Test;
import static org.junit.Assert.*;

public class ThorGamepadTest {
    private ThorGamepad.Report physical(int slot,int mask,int buttons,int lt,int lx){return new ThorGamepad.Report((short)slot,(short)mask,buttons,(byte)lt,(byte)0,(short)lx,(short)0,(short)0,(short)0);}
    @Test public void hotkeysMergeWithPhysicalInputsAndReleasesPreservePhysicalHolds(){
        ThorGamepad pad=new ThorGamepad();pad.physical(physical(0,1,ControllerPacket.A_FLAG,120,17000));ThorGamepad.Report r=pad.control(1,true);assertEquals(ControllerPacket.A_FLAG|ControllerPacket.B_FLAG,r.buttons);assertEquals(120,Byte.toUnsignedInt(r.lt));assertEquals(17000,r.lx);r=pad.control(1,false);assertEquals(ControllerPacket.A_FLAG,r.buttons);
        pad.control(0,true);r=pad.physical(physical(0,1,0,0,0));assertEquals(ControllerPacket.A_FLAG,r.buttons);r=pad.control(0,false);assertEquals(0,r.buttons);assertEquals(1,r.mask);
    }
    @Test public void triggersSticksOppositesAndOtherPlayersKeepTheirState(){
        ThorGamepad pad=new ThorGamepad();pad.physical(physical(0,3,0,60,0));assertEquals(255,Byte.toUnsignedInt(pad.control(15,true).lt));assertEquals(60,Byte.toUnsignedInt(pad.control(15,false).lt));assertEquals(32767,pad.control(20,true).lx);assertEquals(0,pad.control(19,true).lx);assertEquals(-32767,pad.control(20,false).lx);
        ThorGamepad.Report r=pad.physical(physical(1,3,ControllerPacket.Y_FLAG,80,1000));assertEquals(1,r.slot);assertEquals(ControllerPacket.Y_FLAG,r.buttons);assertEquals(1000,r.lx);assertEquals(3,r.mask);assertNull(pad.control(100,true));
    }

    @org.junit.Test public void aControllersBrakeIsToldOnceAsItGoesDown() {
        ThorGamepad pad = new ThorGamepad();
        int[] told = {0};
        pad.onBrake = () -> told[0]++;
        for (int lt : new int[] {0, 10, 80, 255, 255, 5, 60})
            pad.physical(new ThorGamepad.Report((short) 0, (short) 1, 0, (byte) lt, (byte) 0, (short) 0, (short) 0, (short) 0, (short) 0));
        org.junit.Assert.assertEquals(2, told[0]);
    }
}
