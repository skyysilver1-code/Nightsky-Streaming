package com.limelight;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.SurfaceHolder;
import android.view.TextureView;
import com.limelight.ui.StreamView;
import com.limelight.ui.ThorFrame;
import java.util.function.Consumer;

/** Copies the final video surface, independent of codec, CAS or GLES/Vulkan renderer selection. */
final class GameThorCapture {
    static Rect pixels(RectF normalized,int width,int height){
        if(normalized==null||width<1||height<1||!Float.isFinite(normalized.left)||!Float.isFinite(normalized.top)||!Float.isFinite(normalized.right)||!Float.isFinite(normalized.bottom)||normalized.width()<=0||normalized.height()<=0)return null;
        int l=Math.max(0,Math.min(width-1,(int)Math.floor(normalized.left*width))),t=Math.max(0,Math.min(height-1,(int)Math.floor(normalized.top*height)));
        return new Rect(l,t,Math.max(l+1,Math.min(width,(int)Math.ceil(normalized.right*width))),Math.max(t+1,Math.min(height,(int)Math.ceil(normalized.bottom*height))));
    }
    static void request(Game game,RectF region,int maxSide,Consumer<ThorFrame> callback){
        StreamView view=game.renderView!=null?game.renderView:game.streamView;
        if(Build.VERSION.SDK_INT<26||!game.foreground||!game.connected||view==null){callback.accept(null);return;}
        int limit=Math.max(64,Math.min(1920,maxSide));
        try{
            TextureView texture=view.getTextureView();
            if(texture!=null){
                if(!texture.isAvailable()){callback.accept(null);return;}
                int w=texture.getWidth(),h=texture.getHeight();Rect area=pixels(region,w,h);if(area==null){callback.accept(null);return;}
                float down=Math.min(1f,1920f/Math.max(w,h));Bitmap full=texture.getBitmap(Math.max(1,Math.round(w*down)),Math.max(1,Math.round(h*down)));if(full==null){callback.accept(null);return;}
                Rect scaled=pixels(region,full.getWidth(),full.getHeight());Bitmap crop=Bitmap.createBitmap(full,scaled.left,scaled.top,scaled.width(),scaled.height());float ratio=Math.min(1f,limit/(float)Math.max(crop.getWidth(),crop.getHeight()));Bitmap output=Bitmap.createScaledBitmap(crop,Math.max(1,Math.round(crop.getWidth()*ratio)),Math.max(1,Math.round(crop.getHeight()*ratio)),true);
                callback.accept(new ThorFrame(output,new RectF(area.left/(float)w,area.top/(float)h,area.right/(float)w,area.bottom/(float)h),w,h));return;
            }
            SurfaceHolder holder=view.getHolder();Rect frame=holder.getSurfaceFrame();int w=frame.width(),h=frame.height();Rect area=pixels(region,w,h);
            if(area==null||holder.getSurface()==null||!holder.getSurface().isValid()){callback.accept(null);return;}
            float ratio=Math.min(1f,limit/(float)Math.max(area.width(),area.height()));Bitmap output=Bitmap.createBitmap(Math.max(1,Math.round(area.width()*ratio)),Math.max(1,Math.round(area.height()*ratio)),Bitmap.Config.ARGB_8888);
            RectF actual=new RectF(area.left/(float)w,area.top/(float)h,area.right/(float)w,area.bottom/(float)h);
            PixelCopy.request(holder.getSurface(),area,output,result->{if(result==PixelCopy.SUCCESS)callback.accept(new ThorFrame(output,actual,w,h));else callback.accept(null);},new Handler(Looper.getMainLooper()));
        }catch(RuntimeException|OutOfMemoryError unavailable){callback.accept(null);}
    }
}
