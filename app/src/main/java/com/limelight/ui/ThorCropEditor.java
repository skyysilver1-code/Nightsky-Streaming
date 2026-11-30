package com.limelight.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.content.res.ColorStateList;
import android.preference.PreferenceManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Consumer;

/** Cropping is local: touches here never reach the host. Pinch/drag with two fingers to zoom/pan. */
final class ThorCropEditor extends LinearLayout {
    private final ThorUiFeedback uiFeedback;
    final CropView crop;
    ThorCropEditor(Context c,Bitmap image,RectF initial,Consumer<RectF> use,Runnable cancel){
        this(c,image,initial,use,cancel,"Use crop");
    }
    ThorCropEditor(Context c,Bitmap image,RectF initial,Consumer<RectF> use,Runnable cancel,String useLabel){
        this(c,image,initial,use,cancel,useLabel,"Drag a box around the icon. Drag inside to move; drag corners to resize. Pinch to zoom and pan.",true);
    }
    ThorCropEditor(Context c,Bitmap image,RectF initial,Consumer<RectF> use,Runnable cancel,String useLabel,String guide){
        this(c,image,initial,use,cancel,useLabel,guide,false);
    }
    private ThorCropEditor(Context c,Bitmap image,RectF initial,Consumer<RectF> use,Runnable cancel,String useLabel,String guide,boolean imageCrop){
        super(c);uiFeedback=new ThorUiFeedback(c);setOrientation(VERTICAL);setBackground(ThorTheme.backdrop(getContext()));
        TextView help=new TextView(c);help.setText(guide);help.setTextSize(13);help.setTextColor(ThorTheme.text(getContext()));help.setPadding(dp(10),dp(6),dp(10),dp(6));addView(help,new LayoutParams(-1,-2));
        crop=new CropView(c,image,initial);addView(crop,new LayoutParams(-1,0,1));
        if(imageCrop){
            CheckBox square=new ThorToggle(c);square.setText("Square crop (1:1)");square.setTextColor(ThorTheme.text(getContext()));square.setTextSize(14);square.setButtonTintList(ColorStateList.valueOf(ThorTheme.accent(getContext())));
            square.setChecked(PreferenceManager.getDefaultSharedPreferences(c).getBoolean("thor_controls_square_crop",false));crop.square(square.isChecked());
            square.setOnCheckedChangeListener((button,checked)->{crop.square(checked);PreferenceManager.getDefaultSharedPreferences(c).edit().putBoolean("thor_controls_square_crop",checked).apply();});
            uiFeedback.click(square,()->{});addView(square,new LayoutParams(-1,dp(40)));
        }
        LinearLayout tools=new LinearLayout(c);tools.addView(button("−",()->crop.zoom(.75f)),weight());tools.addView(button("Reset view",crop::resetView),weight());tools.addView(button("+",()->crop.zoom(1.35f)),weight());addView(tools,new LayoutParams(-1,dp(40)));
        LinearLayout actions=ThorStyle.settingsFooter(c);
        actions.addView(button("Cancel crop",cancel),weight());
        Button save=button(useLabel,()->use.accept(crop.selection()));
        ThorStyle.primaryAction(save);
        actions.addView(save,weight());
        addView(actions,new LayoutParams(-1,dp(ThorStyle.SETTINGS_FOOTER_HEIGHT_DP)));
    }
    private int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private LayoutParams weight(){LayoutParams p=new LayoutParams(0,-1,1);p.setMargins(dp(2),dp(2),dp(2),dp(2));return p;}
    private Button button(String label,Runnable run){Button b=new Button(getContext());b.setText(label);b.setAllCaps(false);b.setTextColor(ThorTheme.accent(getContext()));b.setTextSize(14);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(0,0,0,0);ThorStyle.button(b,false);uiFeedback.click(b,run);return b;}
    static final class CropView extends View {
        private final Bitmap image;
        private final RectF selected;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private float zoom=1,panX,panY,startX,startY,lastFocusX,lastFocusY;
        private int drag;
        private boolean square;
        private RectF start;
        private final ScaleGestureDetector detector;
        CropView(Context c,Bitmap image,RectF initial){super(c);this.image=image;selected=new RectF(initial);setContentDescription("Select image crop");
            detector=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector d){zoomAt(d.getScaleFactor(),d.getFocusX(),d.getFocusY());return true;}});
        }
        RectF selection(){
            if(square){
                int width=image.getWidth(),height=image.getHeight();int side=Math.max(1,Math.min(Math.min(width,height),Math.round(Math.min(selected.width()*width,selected.height()*height))));
                int left=Math.max(0,Math.min(width-side,Math.round(selected.left*width))),top=Math.max(0,Math.min(height-side,Math.round(selected.top*height)));
                // Stay just inside integer pixel edges so outward crop rounding retains equal sides.
                return new RectF((left+.001f)/width,(top+.001f)/height,(left+side-.001f)/width,(top+side-.001f)/height);
            }
            float w=Math.max(.0001f,Math.min(1,selected.width())),h=Math.max(.0001f,Math.min(1,selected.height()));float l=Math.max(0,Math.min(1-w,selected.left)),t=Math.max(0,Math.min(1-h,selected.top));return new RectF(l,t,l+w,t+h);
        }
        void square(boolean enabled){square=enabled;if(enabled){float side=Math.min(selected.width()*image.getWidth(),selected.height()*image.getHeight());centerSquare(selected.centerX()*image.getWidth(),selected.centerY()*image.getHeight(),side);}invalidate();}
        private float minimumSide(){return Math.min(8,Math.min(image.getWidth(),image.getHeight()));}
        private void centerSquare(float cx,float cy,float side){
            side=Math.max(minimumSide(),Math.min(Math.min(image.getWidth(),image.getHeight()),side));
            float left=Math.max(0,Math.min(image.getWidth()-side,cx-side/2)),top=Math.max(0,Math.min(image.getHeight()-side,cy-side/2));
            selected.set(left/image.getWidth(),top/image.getHeight(),(left+side)/image.getWidth(),(top+side)/image.getHeight());
        }
        private void resizeSquare(float ax,float ay,float x,float y,int sx,int sy){
            float width=image.getWidth(),height=image.getHeight(),anchorX=ax*width,anchorY=ay*height;
            float limit=Math.min(sx>0?width-anchorX:anchorX,sy>0?height-anchorY:anchorY);
            if(limit<minimumSide()){centerSquare(anchorX,anchorY,minimumSide());return;}
            float side=Math.min(limit,Math.max(minimumSide(),Math.max((x-ax)*width*sx,(y-ay)*height*sy)));
            float endX=anchorX+sx*side,endY=anchorY+sy*side;
            selected.set(Math.min(anchorX,endX)/width,Math.min(anchorY,endY)/height,Math.max(anchorX,endX)/width,Math.max(anchorY,endY)/height);
        }
        private float scale(){return Math.min(getWidth()/(float)image.getWidth(),getHeight()/(float)image.getHeight())*zoom;}
        private float x0(){return (getWidth()-image.getWidth()*scale())/2+panX;}
        private float y0(){return (getHeight()-image.getHeight()*scale())/2+panY;}
        private float nx(float x){return Math.max(0,Math.min(1,(x-x0())/(image.getWidth()*scale())));}
        private float ny(float y){return Math.max(0,Math.min(1,(y-y0())/(image.getHeight()*scale())));}
        void resetView(){zoom=1;panX=panY=0;invalidate();}
        void zoom(float factor){zoomAt(factor,x0()+selected.centerX()*image.getWidth()*scale(),y0()+selected.centerY()*image.getHeight()*scale());}
        private void zoomAt(float factor,float focusX,float focusY){float before=zoom,next=Math.max(1,Math.min(8,zoom*factor));float ratio=next/before;panX=(panX+getWidth()/2f-focusX)*ratio-getWidth()/2f+focusX;panY=(panY+getHeight()/2f-focusY)*ratio-getHeight()/2f+focusY;zoom=next;if(zoom==1)panX=panY=0;invalidate();}
        @Override protected void onDraw(Canvas c){
            c.drawColor(0xff101010);float w=image.getWidth()*scale(),h=image.getHeight()*scale(),x=x0(),y=y0();paint.setColor(Color.WHITE);paint.setAlpha(255);paint.setStyle(Paint.Style.FILL);c.drawBitmap(image,null,new RectF(x,y,x+w,y+h),paint);
            RectF box=new RectF(x+selected.left*w,y+selected.top*h,x+selected.right*w,y+selected.bottom*h);
            paint.setColor(0x99000000);c.drawRect(0,0,getWidth(),Math.max(0,box.top),paint);c.drawRect(0,Math.min(getHeight(),box.bottom),getWidth(),getHeight(),paint);c.drawRect(0,Math.max(0,box.top),Math.max(0,box.left),Math.min(getHeight(),box.bottom),paint);c.drawRect(Math.min(getWidth(),box.right),Math.max(0,box.top),getWidth(),Math.min(getHeight(),box.bottom),paint);
            paint.setStyle(Paint.Style.STROKE);paint.setColor(ThorTheme.accent(getContext()));paint.setStrokeWidth(2*getResources().getDisplayMetrics().density);c.drawRect(box,paint);paint.setStyle(Paint.Style.FILL);for(float cx:new float[]{box.left,box.right})for(float cy:new float[]{box.top,box.bottom})c.drawCircle(cx,cy,4*getResources().getDisplayMetrics().density,paint);
        }
        @SuppressLint("ClickableViewAccessibility") @Override public boolean onTouchEvent(MotionEvent e){
            detector.onTouchEvent(e);
            if(e.getPointerCount()>1){float x=(e.getX(0)+e.getX(1))/2,y=(e.getY(0)+e.getY(1))/2;if(e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN){lastFocusX=x;lastFocusY=y;}else if(e.getActionMasked()==MotionEvent.ACTION_MOVE){panX+=x-lastFocusX;panY+=y-lastFocusY;lastFocusX=x;lastFocusY=y;invalidate();}drag=0;return true;}
            float x=nx(e.getX()),y=ny(e.getY()),dx=18*getResources().getDisplayMetrics().density/Math.max(1,image.getWidth()*scale()),dy=18*getResources().getDisplayMetrics().density/Math.max(1,image.getHeight()*scale());
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);startX=x;startY=y;start=new RectF(selected);
                    if(Math.abs(x-selected.left)<dx&&Math.abs(y-selected.top)<dy)drag=2;
                    else if(Math.abs(x-selected.right)<dx&&Math.abs(y-selected.top)<dy)drag=3;
                    else if(Math.abs(x-selected.left)<dx&&Math.abs(y-selected.bottom)<dy)drag=4;
                    else if(Math.abs(x-selected.right)<dx&&Math.abs(y-selected.bottom)<dy)drag=5;
                    else if(selected.contains(x,y))drag=1;
                    else{drag=6;if(square)centerSquare(x*image.getWidth(),y*image.getHeight(),minimumSide());else selected.set(x,y,Math.min(1,x+.01f),Math.min(1,y+.01f));}invalidate();return true;
                case MotionEvent.ACTION_MOVE:
                    if(drag==0)return true;
                    float minX=Math.min(.02f,8f/image.getWidth()),minY=Math.min(.02f,8f/image.getHeight());
                    if(drag==1){float mx=Math.max(-start.left,Math.min(1-start.right,x-startX)),my=Math.max(-start.top,Math.min(1-start.bottom,y-startY));selected.set(start);selected.offset(mx,my);}
                    else if(square){
                        if(drag==6)resizeSquare(startX,startY,x,y,x<startX?-1:1,y<startY?-1:1);
                        else{boolean left=drag==2||drag==4,top=drag==2||drag==3;resizeSquare(left?start.right:start.left,top?start.bottom:start.top,x,y,left?-1:1,top?-1:1);}
                    }
                    else if(drag==6){selected.set(Math.min(startX,x),Math.min(startY,y),Math.max(startX,x),Math.max(startY,y));if(selected.width()<minX)selected.right=Math.min(1,selected.left+minX);if(selected.height()<minY)selected.bottom=Math.min(1,selected.top+minY);}
                    else{if(drag==2||drag==4)selected.left=Math.min(x,selected.right-minX);else selected.right=Math.max(x,selected.left+minX);if(drag==2||drag==3)selected.top=Math.min(y,selected.bottom-minY);else selected.bottom=Math.max(y,selected.top+minY);}invalidate();return true;
                case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:drag=0;getParent().requestDisallowInterceptTouchEvent(false);return true;
                default:return true;
            }
        }
    }
}
