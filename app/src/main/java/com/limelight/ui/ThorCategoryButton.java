package com.limelight.ui;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.widget.Button;

/** Settings navigation icons share the toolbar's monochrome line style. */
final class ThorCategoryButton extends Button {
    private final String category;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    ThorCategoryButton(Context c,String category){super(c);this.category=category;}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);int save=c.save();float d=getResources().getDisplayMetrics().density;
        c.translate(getScrollX()+d*18,getScrollY()+getHeight()/2f);c.scale(d,d);
        p.setColor(getCurrentTextColor());p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        switch(category){
            case "Appearance":c.drawRoundRect(-8,-6,8,4,1.5f,1.5f,p);c.drawLine(0,4,0,7,p);c.drawLine(-4,7,4,7,p);break;
            case "Keyboard":c.drawRoundRect(-9,-6,9,6,2,2,p);for(int y=-3;y<=1;y+=4)for(int x=-5;x<=5;x+=5)c.drawPoint(x,y,p);c.drawLine(-4,4,4,4,p);break;
            case "Trackpad":c.drawRoundRect(-8,-7,8,7,2,2,p);c.drawLine(-8,2,8,2,p);c.drawLine(0,2,0,7,p);break;
            case "Hotkeys":for(int y=-1;y<=1;y+=2)for(int x=-1;x<=1;x+=2)c.drawRoundRect(x*4.5f-3,y*4.5f-3,x*4.5f+3,y*4.5f+3,1,1,p);break;
            case "Buttons":c.drawRoundRect(-9,-6,9,6,4,4,p);c.drawLine(-6,0,-1,0,p);c.drawLine(-3.5f,-2.5f,-3.5f,2.5f,p);c.drawCircle(4,-2,1,p);c.drawCircle(6,2,1,p);break;
            default:Path speaker=new Path();speaker.moveTo(-8,-3);speaker.lineTo(-4,-3);speaker.lineTo(1,-7);speaker.lineTo(1,7);speaker.lineTo(-4,3);speaker.lineTo(-8,3);speaker.close();c.drawPath(speaker,p);c.drawArc(0,-5,9,5,-60,120,false,p);c.drawArc(-2,-8,14,8,-50,100,false,p);
        }
        c.restoreToCount(save);
    }
}
