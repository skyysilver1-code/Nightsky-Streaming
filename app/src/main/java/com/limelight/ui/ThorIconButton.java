package com.limelight.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.Gravity;
import android.widget.Button;

/** Images are drawn inside the existing input button; all held/multi-touch handling stays intact. */
final class ThorIconButton extends Button {
    final ThorHotkeyVisual visual;
    boolean labelsVisible=true;
    private final Bitmap fallback;
    private ThorFrame frame;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path imageMask=new Path();
    private final RectF interior=new RectF();
    private boolean stale=true;
    ThorIconButton(Context c,ThorHotkeyVisual visual){super(c);this.visual=visual;fallback=visual.mode==ThorHotkeyVisual.Mode.NONE?null:ThorImageStore.load(c,visual.image);}
    void frame(ThorFrame next){frame=next;stale=next==null;invalidate();}
    @Override protected void onDraw(Canvas canvas){
        float inset=ThorButtonShape.border(getContext());
        interior.set(inset,inset,Math.max(inset,getWidth()-inset),Math.max(inset,getHeight()-inset));
        if(ThorTheme.raised(getContext())){float d=getResources().getDisplayMetrics().density;interior.set(3*d,2*d,Math.max(3*d,getWidth()-3*d),Math.max(2*d,getHeight()-5*d));}
        float radius=Math.max(0,ThorButtonShape.radius(getContext())-inset);
        imageMask.rewind();imageMask.addRoundRect(interior,radius,radius,Path.Direction.CW);
        int clipped=canvas.save();canvas.clipPath(imageMask);
        Bitmap image=frame!=null?frame.bitmap:fallback;
        if(image!=null&&!image.isRecycled()){
            Rect src=new Rect(0,0,image.getWidth(),image.getHeight());
            if(frame!=null){RectF area=frame.region;src.set(Math.max(0,(int)((visual.left-area.left)/area.width()*image.getWidth())),Math.max(0,(int)((visual.top-area.top)/area.height()*image.getHeight())),Math.min(image.getWidth(),(int)Math.ceil((visual.right-area.left)/area.width()*image.getWidth())),Math.min(image.getHeight(),(int)Math.ceil((visual.bottom-area.top)/area.height()*image.getHeight())));}
            if(src.width()>0&&src.height()>0){RectF dst=imageBounds(src.width(),src.height(),getWidth(),getHeight(),visual.fit,inset);paint.setAlpha(stale&&visual.mode==ThorHotkeyVisual.Mode.LIVE?130:255);canvas.drawBitmap(image,src,dst,paint);}
        }
        if(image!=null&&isPressed()){paint.setColor(0x55102536);canvas.drawRect(interior,paint);}
        if(visual.mode!=ThorHotkeyVisual.Mode.NONE&&(visual.showLabel&&labelsVisible)){paint.setAlpha(210);paint.setColor(Color.BLACK);canvas.drawRect(0,getHeight()-getTextSize()-4,getWidth(),getHeight(),paint);}
        if(labelsVisible&&(visual.mode==ThorHotkeyVisual.Mode.NONE||visual.showLabel||image==null))super.onDraw(canvas);
        if(visual.mode==ThorHotkeyVisual.Mode.LIVE&&stale){paint.setAlpha(255);paint.setColor(ThorTheme.text(getContext()));paint.setTextSize(11*getResources().getDisplayMetrics().scaledDensity);canvas.drawText("!",getWidth()-12,13,paint);}
        canvas.restoreToCount(clipped);
    }
    static RectF imageBounds(int sourceWidth,int sourceHeight,int width,int height,ThorHotkeyVisual.Fit fit){
        return imageBounds(sourceWidth,sourceHeight,width,height,fit,2);
    }
    private static RectF imageBounds(int sourceWidth,int sourceHeight,int width,int height,ThorHotkeyVisual.Fit fit,float inset){
        if(fit==ThorHotkeyVisual.Fit.STRETCH)return new RectF(inset,inset,width-inset,height-inset);
        float x=(width-2*inset)/sourceWidth,y=(height-2*inset)/sourceHeight,ratio=fit==ThorHotkeyVisual.Fit.FILL?Math.max(x,y):Math.min(x,y);float w=sourceWidth*ratio,h=sourceHeight*ratio;return new RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2);
    }
}
