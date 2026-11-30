package com.limelight.ui;

import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.view.accessibility.AccessibilityNodeInfo;

/** Shift/caps and Return line art shares the toolbar's weight and theme color, without font glyphs. */
final class ThorKeyboardIconButton extends ThorKeyButton {
    private final boolean shift;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    ThorKeyboardIconButton(Context c,boolean shift){super(c);this.shift=shift;}
    @Override protected void drawLegend(Canvas canvas){
        float d=getResources().getDisplayMetrics().density,scale=Math.min(1f,Math.min(getWidth()/(30*d),getHeight()/(28*d)));int save=canvas.save();canvas.translate(getWidth()/2f+getScrollX(),getHeight()/2f+getScrollY());canvas.scale(d*scale,d*scale);
        paint.setColor(getCurrentTextColor());paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);path.rewind();
        if(shift){path.moveTo(-8,0);path.lineTo(0,-8);path.lineTo(8,0);path.lineTo(3.5f,0);path.lineTo(3.5f,7);path.lineTo(-3.5f,7);path.lineTo(-3.5f,0);path.close();canvas.drawPath(path,paint);if("⇪".contentEquals(getText()))canvas.drawLine(-4,10,4,10,paint);}
        else{path.moveTo(8,-7);path.lineTo(8,1);path.quadTo(8,4,5,4);path.lineTo(-8,4);path.moveTo(-3,-1);path.lineTo(-8,4);path.lineTo(-3,9);canvas.drawPath(path,paint);}
        canvas.restoreToCount(save);
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(info);String name=shift?"Shift":"Return";info.setText(name);info.setContentDescription(name);if(shift&&Build.VERSION.SDK_INT>=30)info.setStateDescription("⇪".contentEquals(getText())?"Caps Lock on":isSelected()?"Shift armed":"Shift off");}
}
