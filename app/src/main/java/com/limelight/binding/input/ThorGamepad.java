package com.limelight.binding.input;

import com.limelight.nvstream.input.ControllerPacket;

/** Validated, protocol-level player-one bindings; no Android input injection. */
public final class ThorGamepad {
    public static final String[] NAMES={"A","B","X","Y","LB","RB","Back","Start","L3","R3","D-pad up","D-pad down","D-pad left","D-pad right","Guide","LT","RT","Left stick up","Left stick down","Left stick left","Left stick right","Right stick up","Right stick down","Right stick left","Right stick right"};
    private static final int[] FLAGS={ControllerPacket.A_FLAG,ControllerPacket.B_FLAG,ControllerPacket.X_FLAG,ControllerPacket.Y_FLAG,ControllerPacket.LB_FLAG,ControllerPacket.RB_FLAG,ControllerPacket.BACK_FLAG,ControllerPacket.PLAY_FLAG,ControllerPacket.LS_CLK_FLAG,ControllerPacket.RS_CLK_FLAG,ControllerPacket.UP_FLAG,ControllerPacket.DOWN_FLAG,ControllerPacket.LEFT_FLAG,ControllerPacket.RIGHT_FLAG,ControllerPacket.SPECIAL_BUTTON_FLAG};
    public static boolean valid(int control){return control>=0&&control<NAMES.length;}
    public static String name(int control){return valid(control)?NAMES[control]:"Unknown";}
    public static final class Report {
        public final short slot,mask;public final int buttons;public final byte lt,rt;public final short lx,ly,rx,ry;
        public Report(short slot,short mask,int buttons,byte lt,byte rt,short lx,short ly,short rx,short ry){this.slot=slot;this.mask=mask;this.buttons=buttons;this.lt=lt;this.rt=rt;this.lx=lx;this.ly=ly;this.rx=rx;this.ry=ry;}
    }
    private final boolean[] controls=new boolean[NAMES.length];
    private Report physical=new Report((short)0,(short)0,0,(byte)0,(byte)0,(short)0,(short)0,(short)0,(short)0);
    private short mask;private boolean attached;
    public synchronized boolean attached(){return attached;}
    public synchronized boolean physicalActive(){return (mask&1)!=0;}
    /** Nightsky: run as a controller's left trigger goes past a tenth, on the thread its input came on; null for nothing. */
    public volatile Runnable onBrake;
    private boolean braking;
    private void brake(byte lt){boolean now=(lt&0xff)>25;Runnable run=onBrake;if(now&&!braking&&run!=null)run.run();braking=now;}
    public synchronized Report physical(Report next){brake(next.lt);mask=next.mask;if(next.slot==0)physical=next;return merge(next);}
    public synchronized Report control(int control,boolean down){if(!valid(control))return null;controls[control]=down;if(down)attached=true;return merge(physical);}
    // Nightsky: the panel's on-screen gamepad (Peanuts' layout): its whole state, merged into player 1 as the controls are.
    private int padButtons;private byte padLt,padRt;private short padLx,padLy,padRx,padRy;
    public synchronized Report pad(int buttons,byte lt,byte rt,short lx,short ly,short rx,short ry){
        padButtons=buttons;padLt=lt;padRt=rt;padLx=lx;padLy=ly;padRx=rx;padRy=ry;
        if(buttons!=0||lt!=0||rt!=0||lx!=0||ly!=0||rx!=0||ry!=0)attached=true;
        return merge(physical);
    }
    private Report merge(Report p){
        short active=(short)(mask|(attached?1:0));if(p.slot!=0)return new Report(p.slot,active,p.buttons,p.lt,p.rt,p.lx,p.ly,p.rx,p.ry);
        int flags=p.buttons|padButtons;for(int i=0;i<FLAGS.length;i++)if(controls[i])flags|=FLAGS[i];
        byte lt=larger(p.lt,padLt),rt=larger(p.rt,padRt);
        return new Report(p.slot,active,flags,controls[15]?(byte)255:lt,controls[16]?(byte)255:rt,
                axis(larger(p.lx,padLx),controls[19],controls[20]),axis(larger(p.ly,padLy),controls[18],controls[17]),
                axis(larger(p.rx,padRx),controls[23],controls[24]),axis(larger(p.ry,padRy),controls[22],controls[21]));
    }
    private static byte larger(byte a,byte b){return (a&0xff)>=(b&0xff)?a:b;}
    private static short larger(short a,short b){return Math.abs((int)a)>=Math.abs((int)b)?a:b;}
    private short axis(short physical,boolean negative,boolean positive){int hotkey=(positive?32767:0)-(negative?32767:0);return Math.abs((int)physical)>=Math.abs(hotkey)?physical:(short)hotkey;}
}
