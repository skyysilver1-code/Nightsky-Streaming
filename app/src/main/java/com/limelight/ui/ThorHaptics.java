package com.limelight.ui;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Short local touch feedback. Finite effects only; no global cancel request. */
final class ThorHaptics {
    private final Vibrator vibrator;
    private final AudioAttributes attributes=new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    ThorHaptics(Context context){
        Vibrator device;
        try{device=(Vibrator)context.getSystemService(Context.VIBRATOR_SERVICE);}
        catch(RuntimeException unavailable){device=null;}
        vibrator=device;
    }
    void pulse(boolean enabled,int intensity){
        int amount=Math.max(0,Math.min(100,intensity));
        if(!enabled||amount==0||vibrator==null)return;
        try{
            if(!vibrator.hasVibrator())return;
            if(Build.VERSION.SDK_INT>=26){
                boolean amplitude=vibrator.hasAmplitudeControl();
                int strength=amplitude?Math.max(1,Math.round(amount*255f/100f)):VibrationEffect.DEFAULT_AMPLITUDE;
                long duration=amplitude?24:6+Math.round(amount*24f/100f);
                vibrator.vibrate(VibrationEffect.createOneShot(duration,strength),attributes);
            }else vibrator.vibrate(6+Math.round(amount*24f/100f),attributes);
        }catch(RuntimeException unavailable){
            // Missing/disabled vibration hardware must never interrupt an outgoing input.
        }
    }
}
