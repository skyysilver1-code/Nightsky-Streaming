package com.limelight.ui;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Bounded wheel inertia. New touches and all release/cancel paths stop it. */
final class ThorScrollMomentum {
    interface Output{void scroll(float vertical,float horizontal);}
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Output output;
    private float vertical,horizontal;
    private long sampleTime,lastTick,started;
    private boolean sampled;
    private final Runnable tick=new Runnable(){public void run(){
        long now=SystemClock.uptimeMillis();float dt=Math.min(32,Math.max(1,now-lastTick));lastTick=now;
        float decay=(float)Math.exp(-dt/180f);float area=180*(1-decay)/1000;
        output.scroll(vertical*area,horizontal*area);vertical*=decay;horizontal*=decay;
        if(now-started<1200&&Math.hypot(vertical,horizontal)>30)handler.postDelayed(this,16);else stop();
    }};
    ThorScrollMomentum(Output output){this.output=output;}
    void begin(long time){stop();sampleTime=time;}
    void record(float v,float h,long time){long dt=time-sampleTime;if(dt>100){vertical=horizontal=0;sampled=false;}if(dt>0&&dt<=100){float factor=sampled?.45f:1;vertical=clamp(vertical*(1-factor)+v*1000/dt*factor);horizontal=clamp(horizontal*(1-factor)+h*1000/dt*factor);sampled=true;}sampleTime=time;}
    void fling(long time){handler.removeCallbacks(tick);if(!sampled||time-sampleTime>80||Math.hypot(vertical,horizontal)<100){stop();return;}started=lastTick=SystemClock.uptimeMillis();handler.postDelayed(tick,16);}
    void stop(){handler.removeCallbacks(tick);vertical=horizontal=0;sampled=false;sampleTime=0;}
    private float clamp(float n){return Math.max(-12000,Math.min(12000,n));}
}
