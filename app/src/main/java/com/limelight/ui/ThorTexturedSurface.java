package com.limelight.ui;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;

/** A quiet woven surface inside a raised rim. Texture tiles/shaders are reused while drawing. */
final class ThorTexturedSurface extends GradientDrawable {
    static final String PREF="thor_surface_texture";
    static final String[] NAMES={"Woven","Fine grain","Brushed","Smooth"};
    private static final Bitmap[][] tiles=new Bitmap[3][4];
    static int style(Context c){return Math.max(0,Math.min(3,android.preference.PreferenceManager.getDefaultSharedPreferences(c).getInt(PREF,ThorTheme.raised(c)?0:3)));}
    static boolean enabled(Context c){return ThorTheme.raised(c)||style(c)!=3;}
    static void save(Context c,int style){android.preference.PreferenceManager.getDefaultSharedPreferences(c).edit().putInt(PREF,Math.max(0,Math.min(3,style))).apply();}
    private final float d,radius;
    private final boolean retro,raised,glass;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF outer=new RectF(),rim=new RectF(),surface=new RectF();
    private final Path clip=new Path();
    private final Shader texture;
    private Shader edge;
    private int alpha=255;
    ThorTexturedSurface(Context c){d=c.getResources().getDisplayMetrics().density;radius=14*d;retro=ThorTheme.retro(c);raised=ThorTheme.raised(c);glass=ThorTheme.glass(c);texture=new BitmapShader(tile(glass?2:retro?1:0,style(c)),Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);Matrix scale=new Matrix();scale.setScale(d,d);texture.setLocalMatrix(scale);}
    private static synchronized Bitmap tile(int palette,int style){
        Bitmap cached=tiles[palette][style];if(cached!=null)return cached;
        Bitmap image=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);
        int seed=0x49f007;
        for(int y=0;y<32;y++)for(int x=0;x<32;x++){
            // Low-contrast grain, without repeated diagonal lines or a crosshatch pattern.
            seed=1664525*seed+1013904223;int noise=((seed>>>24)%5)-2;int base=palette==1?22:palette==2?16:18,n;
            if(style==0){int weave=((x+y)%4==0?3:0)+((x-y+32)%4==0?1:0);n=base+weave+noise;}
            else if(style==1)n=base+noise;
            else if(style==2)n=base+(y%4==0?3:y%4==2?-1:0)+noise/2;
            else n=base;
            image.setPixel(x,y,Color.rgb(n+(palette==1?1:0),n,n));
        }
        tiles[palette][style]=image;return image;
    }
    @Override protected void onBoundsChange(Rect b){super.onBoundsChange(b);if(b.width()<=0||b.height()<=0)return;
        outer.set(b.left+d,b.top+d,b.right-d,b.bottom-d);rim.set(outer);rim.inset(Math.max(1,Math.round(d)),Math.max(1,Math.round(d)));surface.set(outer);surface.inset(3.5f*d,3.5f*d);
        edge=new LinearGradient(0,outer.top,0,outer.bottom,glass?new int[]{0xff383838,0xff272727,0xff222222}:new int[]{retro?0xff68685d:0xff454c50,retro?0xff515348:0xff363c40,retro?0xff40443b:0xff2b3135},new float[]{0,.5f,1},Shader.TileMode.CLAMP);
        clip.rewind();clip.addRoundRect(surface,radius-3*d,radius-3*d,Path.Direction.CW);
    }
    @Override public void draw(Canvas c){if(edge==null)return;
        paint.setStyle(Paint.Style.FILL);paint.setAlpha(alpha);paint.setShader(edge);c.drawRoundRect(outer,radius,radius,paint);
        paint.setShader(null);paint.setColor(glass?0xff171717:raised?(retro?0xff393a33:0xff22272a):0xff171a1d);paint.setAlpha(alpha);c.drawRoundRect(rim,radius-d,radius-d,paint);
        paint.setShader(texture);int save=c.save();c.clipPath(clip);c.drawRect(surface,paint);c.restoreToCount(save);
        paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(d);paint.setColor(0xff08090a);paint.setAlpha(alpha);c.drawRoundRect(surface,radius-3*d,radius-3*d,paint);
    }
    @Override public void setAlpha(int alpha){this.alpha=alpha;invalidateSelf();}
    @Override public int getAlpha(){return alpha;}
    @Override public ConstantState getConstantState(){return null;}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
