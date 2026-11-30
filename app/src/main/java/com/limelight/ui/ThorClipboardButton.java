package com.limelight.ui;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.Button;
/** Monochrome clipboard outline, independent of the system emoji font. */
final class ThorClipboardButton extends ThorKeyButton {
 private final Paint icon=new Paint(Paint.ANTI_ALIAS_FLAG);
 ThorClipboardButton(Context context){super(context);}
 @Override protected void drawLegend(Canvas canvas){
  super.drawLegend(canvas);
  float density=getResources().getDisplayMetrics().density;
  float h=Math.min(21*density,getHeight()*.55f),w=h*.76f,x=getWidth()/2f+getScrollX(),y=getHeight()/2f+getScrollY();
  icon.setColor(getCurrentTextColor());icon.setStyle(Paint.Style.STROKE);icon.setStrokeWidth(Math.max(density,h*.065f));icon.setStrokeCap(Paint.Cap.ROUND);
  float left=x-w/2,right=x+w/2,top=y-h/2,bottom=y+h/2;
  canvas.drawLine(left,top,left,bottom,icon);canvas.drawLine(left,bottom,right,bottom,icon);canvas.drawLine(right,bottom,right,top,icon);
  canvas.drawLine(left,top,x-w*.22f,top,icon);canvas.drawLine(x+w*.22f,top,right,top,icon);
  canvas.drawRoundRect(x-w*.22f,top-h*.06f,x+w*.22f,top+h*.12f,h*.04f,h*.04f,icon);
  canvas.drawLine(left+w*.23f,top+h*.4f,right-w*.23f,top+h*.4f,icon);
  canvas.drawLine(left+w*.23f,top+h*.63f,right-w*.23f,top+h*.63f,icon);
 }
}
