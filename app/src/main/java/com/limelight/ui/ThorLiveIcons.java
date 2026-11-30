package com.limelight.ui;

import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;

/** One union-region surface copy for the entire visible profile, capped at ten updates/second. */
final class ThorLiveIcons {
    private final DesktopControlsPanel.Sink sink;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final List<ThorIconButton> buttons=new ArrayList<>();
    private int generation;
    private boolean running,inFlight;
    private final Runnable tick=this::copy;
    ThorLiveIcons(DesktopControlsPanel.Sink sink){this.sink=sink;}
    void add(ThorIconButton button){if(button.visual.mode==ThorHotkeyVisual.Mode.LIVE)buttons.add(button);}
    void clear(){stop();buttons.clear();}
    void start(){if(running||buttons.isEmpty())return;running=true;generation++;handler.post(tick);}
    void stop(){running=false;generation++;handler.removeCallbacks(tick);for(ThorIconButton b:buttons)b.frame(null);}
    private void copy(){
        if(!running||inFlight||buttons.isEmpty())return;
        RectF union=new RectF(buttons.get(0).visual.region());for(ThorIconButton b:buttons)union.union(b.visual.region());
        int request=generation;inFlight=true;
        sink.captureRegion(union,1024,frame->{
            inFlight=false;
            if(!running)return;
            if(request!=generation){handler.post(tick);return;}
            for(ThorIconButton b:buttons){boolean compatible=frame!=null&&(b.visual.aspect==0||Math.abs(frame.sourceWidth/(float)frame.sourceHeight-b.visual.aspect)/b.visual.aspect<.02f);b.frame(compatible?frame:null);}
            handler.postDelayed(tick,frame==null?1000:100);
        });
    }
}
