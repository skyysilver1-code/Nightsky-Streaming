package com.limelight.ui;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;

/** Fixed-size native keycap art: lighting and travel remain inside the existing touch bounds. */
final class ThorKeycapDrawable extends GradientDrawable {
    private final float d,radius;
    private final boolean retro,darker,pressed,selected;
    final int role;
    private final int accent;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF body=new RectF(),face=new RectF(),selectedFace=new RectF();
    private Shader bodyLight,faceLight,edgeLight;
    private int opacity=255;
    private ColorFilter filter;
    ThorKeycapDrawable(Context c,int role,boolean pressed,boolean selected){
        this.role=role;this.pressed=pressed;this.selected=selected;retro=ThorTheme.retro(c);darker=ThorTheme.mode(c)==ThorTheme.STEALTH_DARKER;accent=ThorTheme.accent(c);d=c.getResources().getDisplayMetrics().density;radius=ThorButtonShape.radius(c);
    }
    @Override protected void onBoundsChange(Rect bounds){
        super.onBoundsChange(bounds);float w=bounds.width(),h=bounds.height();if(w<=0||h<=0)return;
        float depth=Math.max(1,Math.round(2*d)),inset=Math.max(1,Math.round(1.5f*d)),outer=Math.max(1,Math.round(d));
        body.set(bounds.left+outer,bounds.top+outer,bounds.right-outer,bounds.bottom-outer);
        float travel=Math.min(depth,Math.max(1,Math.round(d)));
        face.set(body.left+inset,body.top+(pressed?travel:0),body.right-inset,body.bottom-(pressed?depth-travel:depth));
        selectedFace.set(face);float selectionInset=Math.max(1,Math.round(d));selectedFace.inset(selectionInset,selectionInset);
        int[] bodyColors = retro ? new int[]{0xff737369, 0xff44463f, 0xff30322e}
                : new int[]{0xff383c3e, 0xff25282a, 0xff17191b};
        int[] edgeColors = retro ? new int[]{0xff969387, 0xff747469, 0xff595b51}
                : new int[]{0xff484e51, 0xff3d4245, 0xff33383b};
        if (darker) {
            darken(bodyColors, .32f);
            darken(edgeColors, .25f);
        }
        bodyLight = new LinearGradient(0, body.top, 0, body.bottom, bodyColors, null, Shader.TileMode.CLAMP);
        int[] colors=retro?(role==1?new int[]{0xffe7ddc6,0xffe3d8bf,0xffdfd4ba}:role==2?new int[]{0xffd68b50,0xffd1864b,0xffcb7f44}:new int[]{0xff585951,0xff54554d,0xff505149}):new int[]{0xff242729,0xff222527,0xff202325};
        if (darker) darken(colors, .45f);
        if (pressed) darken(colors, .06f);
        faceLight=new LinearGradient(0,face.top,0,face.bottom,colors,new float[]{0,.5f,1},Shader.TileMode.CLAMP);
        edgeLight=new LinearGradient(0,face.top,0,face.bottom,edgeColors,null,Shader.TileMode.CLAMP);
    }
    private static void darken(int[] colors, float amount) {
        for (int i = 0; i < colors.length; i++) {
            colors[i] = mix(colors[i], Color.BLACK, amount);
        }
    }

    static int mix(int a,int b,float amount){return Color.rgb(Math.round(Color.red(a)*(1-amount)+Color.red(b)*amount),Math.round(Color.green(a)*(1-amount)+Color.green(b)*amount),Math.round(Color.blue(a)*(1-amount)+Color.blue(b)*amount));}
    @Override public void draw(Canvas canvas){
        if(bodyLight==null)return;paint.setColorFilter(filter);paint.setAlpha(opacity);paint.setStyle(Paint.Style.FILL);paint.setShader(bodyLight);canvas.drawRoundRect(body,radius,radius,paint);
        paint.setShader(faceLight);canvas.drawRoundRect(face,radius-1*d,radius-1*d,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(.8f*d);paint.setShader(edgeLight);canvas.drawRoundRect(face,radius-1*d,radius-1*d,paint);
        paint.setShader(null);
        if(selected){paint.setStyle(Paint.Style.FILL);paint.setColor(accent);paint.setAlpha(opacity);canvas.drawRoundRect(face,radius-d,radius-d,paint);paint.setShader(faceLight);canvas.drawRoundRect(selectedFace,radius-2*d,radius-2*d,paint);}
        paint.setShader(null);
    }
    @Override public void setAlpha(int alpha){opacity=alpha;invalidateSelf();}
    @Override public int getAlpha(){return opacity;}
    @Override public void setColorFilter(ColorFilter filter){this.filter=filter;invalidateSelf();}
    @Override public ConstantState getConstantState(){return null;}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
