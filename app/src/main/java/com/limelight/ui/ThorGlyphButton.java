package com.limelight.ui;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.Button;

/** Monochrome toolbar art, independent of installed emoji fonts. */
final class ThorGlyphButton extends Button {
    private final String kind;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    ThorGlyphButton(Context c,String kind){super(c);this.kind=kind;}
    private boolean locked;
    boolean isLocked(){return locked;}
    /** Draws a small padlock in the corner while the bottom screen is locked. */
    void setLocked(boolean locked){if(this.locked!=locked){this.locked=locked;invalidate();}}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);int save=c.save();float d=getResources().getDisplayMetrics().density;
        c.translate(getWidth()/2f+getScrollX(),getHeight()/2f+getScrollY());c.scale(d,d);
        p.setColor(getCurrentTextColor());p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        if(kind.equals("grid")){for(int y=-1;y<=1;y+=2)for(int x=-1;x<=1;x+=2)c.drawRoundRect(x*5-3,y*5-3,x*5+3,y*5+3,1,1,p);}
        else if(kind.equals("rows")){c.drawRoundRect(-9,-7,9,7,2,2,p);for(int y=-3;y<=3;y+=6)c.drawLine(-5,y,5,y,p);}
        else if (kind.equals("fullscreen")) drawFullscreen(c, p);
        else if(kind.equals("scrollpad")){c.drawLine(-8,0,8,0,p);c.drawLine(0,-8,0,8,p);for(int sgn=-1;sgn<=1;sgn+=2){c.drawLine(-2.5f,sgn*5.5f,0,sgn*8,p);c.drawLine(2.5f,sgn*5.5f,0,sgn*8,p);c.drawLine(sgn*5.5f,-2.5f,sgn*8,0,p);c.drawLine(sgn*5.5f,2.5f,sgn*8,0,p);}}
        // Nightsky: the on-screen gamepad: a pad outline, a D-pad cross on the left and two buttons on the right.
        else if(kind.equals("gamepad")){android.graphics.Path g=new android.graphics.Path();g.moveTo(-6,-6);g.lineTo(6,-6);g.cubicTo(10,-6,11,-2,11.5f,3);g.cubicTo(12,7,9,8.5f,7,6);g.lineTo(4.5f,3.5f);g.lineTo(-4.5f,3.5f);g.lineTo(-7,6);g.cubicTo(-9,8.5f,-12,7,-11.5f,3);g.cubicTo(-11,-2,-10,-6,-6,-6);g.close();c.drawPath(g,p);c.drawLine(-7.5f,-1,-3.5f,-1,p);c.drawLine(-5.5f,-3,-5.5f,1,p);c.drawCircle(4,-2.2f,.9f,p);c.drawCircle(6.6f,.2f,.9f,p);}
        // Nightsky: wheel mode: a steering wheel (rim, three spokes, a hub).
        else if(kind.equals("wheel")){c.drawCircle(0,0,10,p);c.drawCircle(0,0,2.6f,p);c.drawLine(-10,0.5f,-2.6f,0,p);c.drawLine(10,0.5f,2.6f,0,p);c.drawLine(0,10,0,2.6f,p);}
        else if(kind.equals("close")){c.drawLine(-6,-6,6,6,p);c.drawLine(-6,6,6,-6,p);}
        else if(kind.equals("settings")){c.drawCircle(0,0,6,p);c.drawCircle(0,0,2,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;c.drawLine((float)Math.cos(a)*6,(float)Math.sin(a)*6,(float)Math.cos(a)*9,(float)Math.sin(a)*9,p);}}
        else {c.drawRoundRect(-10,-7,10,7,2,2,p);p.setStrokeWidth(1.2f);for(int y=-3;y<=1;y+=4)for(int x=-6;x<=6;x+=4)c.drawPoint(x,y,p);c.drawLine(-5,4,5,4,p);}
        if(locked){
            p.setStyle(Paint.Style.FILL_AND_STROKE);p.setStrokeWidth(1.2f);
            c.drawRoundRect(4,2,11,9,1.5f,1.5f,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);
            c.drawArc(5.2f,-3f,9.8f,4f,180,180,false,p);
        }
        c.restoreToCount(save);
    }

    private static void drawFullscreen(Canvas canvas, Paint paint) {
        for (int x = -1; x <= 1; x += 2) {
            for (int y = -1; y <= 1; y += 2) {
                canvas.drawLine(4 * x, 8 * y, 8 * x, 8 * y, paint);
                canvas.drawLine(8 * x, 8 * y, 8 * x, 4 * y, paint);
            }
        }
    }

    static final class FullscreenKey extends ThorKeyButton {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        FullscreenKey(Context context) {
            super(context);
            paint.setStrokeWidth(1.5f);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override protected void drawLegend(Canvas canvas) {
            float density = getResources().getDisplayMetrics().density;
            float scale = Math.min(density, Math.min(getWidth(), getHeight()) / 21f);
            canvas.translate(getWidth() / 2f + getScrollX(), getHeight() / 2f + getScrollY());
            canvas.scale(scale, scale);
            paint.setColor(getCurrentTextColor());
            drawFullscreen(canvas, paint);
        }
    }
}
