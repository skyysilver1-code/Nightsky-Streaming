package com.limelight.ui;

import android.content.Context;
import android.media.AudioManager;

/** Local system click effect, with an independent app volume and no audio-focus request. */
final class ThorSounds {
    private final AudioManager audio;
    private boolean loaded;
    ThorSounds(Context context){
        AudioManager manager;
        try{manager=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);}
        catch(RuntimeException unavailable){manager=null;}
        audio=manager;
    }
    void play(boolean enabled,int volume){
        int amount=Math.max(0,Math.min(100,volume));
        if(!enabled||amount==0||audio==null)return;
        try{
            if(!loaded){audio.loadSoundEffects();loaded=true;}
            // AudioManager accepts a raw scalar; use a logarithmic -40 dB to 0 dB UI curve.
            float gain=(float)Math.pow(10.0,(amount-100)/50.0);
            audio.playSoundEffect(AudioManager.FX_KEY_CLICK,gain);
        }catch(RuntimeException unavailable){
            // Audio feedback must never block PC input when the audio service is unavailable.
        }
    }
}
