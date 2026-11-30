package com.limelight.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.TextView;
import java.util.function.Supplier;

final class ThorPerformanceView extends TextView {
    private final Supplier<ThorStreamStats> sample;
    private boolean active;
    private final Runnable tick=new Runnable(){public void run(){
        if(!active||!isAttachedToWindow()||!isShown())return;
        ThorStreamStats value=sample.get();if(value==null)value=ThorStreamStats.UNKNOWN;
        setText(value.text());setContentDescription("Stream performance. "+value.text()+". Latency is an estimate through client display handoff.");postDelayed(this,1000);
    }};
    ThorPerformanceView(Context c,Supplier<ThorStreamStats> sample){super(c);this.sample=sample;setTextColor(ThorTheme.text(getContext()));setGravity(Gravity.CENTER);setTextSize(11);setSingleLine(true);setText(ThorStreamStats.UNKNOWN.text());
        if(android.os.Build.VERSION.SDK_INT>=26)setAutoSizeTextTypeUniformWithConfiguration(7,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    }
    void active(boolean active){this.active=active;removeCallbacks(tick);if(active&&isAttachedToWindow()&&isShown())tick.run();else setText(ThorStreamStats.UNKNOWN.text());}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();active(active);}
    @Override protected void onDetachedFromWindow(){removeCallbacks(tick);super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(sample!=null)active(active);}
}
