package com.limelight.nvstream;

import android.app.Application;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.nvstream.jni.MoonBridge;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.Implementation;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,shadows={ThorGamepadConnectionTest.Bridge.class,ThorGamepadConnectionTest.Forwarders.class},instrumentedPackages="com.limelight.nvstream.jni")
public class ThorGamepadConnectionTest {
    @Implements(MoonBridge.class) public static class Bridge {
        static List<Integer> buttons=new ArrayList<>();static List<String> events=new ArrayList<>();static int arrivals;
        @Implementation protected static void __staticInitializer__(){}
    }
    // 7.0.1 declares the input sends on MoonBridge's parent, which MoonBridge inherits.
    @Implements(com.limelight.nvstream.jni.MoonBridgeForwarders.class) public static class Forwarders {
        @Implementation protected static void __staticInitializer__(){}
        @Implementation protected static void sendMultiControllerInput(short slot,short mask,int flags,byte lt,byte rt,short lx,short ly,short rx,short ry){Bridge.buttons.add(flags);Bridge.events.add("input");}
        @Implementation protected static int sendControllerArrivalEvent(byte slot,short mask,byte type,int buttons,short caps){Bridge.arrivals++;Bridge.events.add("arrival");return 0;}
    }
    static class Connection extends NvConnection {
        boolean allowed=true;
        Connection(){super(null,new ComputerDetails.AddressTuple("127.0.0.1",47989),47984,"test",new StreamConfiguration.Builder().build(),null,null);}
        @Override public boolean canSendControllerInput(){return allowed;}
    }
    @Test public void connectionPreservesPhysicalButtonsAndDoesNotReplaceTheirArrival(){
        Bridge.buttons.clear();Bridge.arrivals=0;Connection c=new Connection();c.sendControllerInput((short)0,(short)1,ControllerPacket.B_FLAG,(byte)0,(byte)0,(short)0,(short)0,(short)0,(short)0);c.setThorGamepad(0,true);assertEquals(ControllerPacket.A_FLAG|ControllerPacket.B_FLAG,Bridge.buttons.get(1).intValue());assertEquals(0,Bridge.arrivals);c.setThorGamepad(0,false);assertEquals(ControllerPacket.B_FLAG,Bridge.buttons.get(2).intValue());
    }
    @Test public void firstArrivalFlushesOlderInputBeforeAnnouncingTheVirtualController(){
        Bridge.events.clear();Connection c=new Connection();com.limelight.binding.input.InputBatcher batch=org.robolectric.util.ReflectionHelpers.getField(c,"inputBatcher");
        batch.controller((short)1,(short)2,0,(byte)0,(byte)0,()->{});batch.controller((short)1,(short)2,0,(byte)0,(byte)0,()->Bridge.events.add("older"));
        c.setThorGamepad(0,true);assertEquals(java.util.Arrays.asList("older","arrival","input"),Bridge.events);
    }
    @Test public void standaloneArrivalAndPermissionLossDoNotLeaveHotkeysLocallyHeld(){
        Bridge.buttons.clear();Bridge.arrivals=0;Connection c=new Connection();c.setThorGamepad(0,true);assertEquals(1,Bridge.arrivals);c.allowed=false;c.setThorGamepad(0,false);c.setThorGamepad(1,true);assertEquals(1,Bridge.buttons.size());c.allowed=true;c.setThorGamepad(2,true);assertEquals(ControllerPacket.X_FLAG,Bridge.buttons.get(1).intValue());c.setThorGamepad(2,false);assertEquals(0,Bridge.buttons.get(2).intValue());assertEquals(1,Bridge.arrivals);
    }
}
