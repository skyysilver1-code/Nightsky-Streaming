package com.limelight;

import android.graphics.PointF;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Toast;
import com.limelight.nvstream.NvConnection;
import com.limelight.ui.StreamView;
import com.limelight.ui.ThorScreenPoint;

/** Converts the displayed surface's saved coordinate to the stream's host mouse plane. */
final class GameScreenTap {
    private final Game game;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private NvConnection held;
    private final Runnable up=this::release;
    GameScreenTap(Game game){this.game=game;}
    static PointF hostPoint(ThorScreenPoint point,float sourceAspect,float videoAspect,boolean stretch){
        if(point==null||!point.valid()||sourceAspect<=0||videoAspect<=0||!Float.isFinite(sourceAspect)||!Float.isFinite(videoAspect)||Math.abs(sourceAspect-point.aspect)/point.aspect>.02f)return null;
        float x=point.x,y=point.y;
        if(!stretch){if(sourceAspect>videoAspect){float width=videoAspect/sourceAspect;x=(x-(1-width)/2)/width;}else{float height=sourceAspect/videoAspect;y=(y-(1-height)/2)/height;}}
        return x>=0&&x<=1&&y>=0&&y<=1?new PointF(x,y):null;
    }
    static float sourceAspect(StreamView view){
        if(view==null)return 0;try{if(view.getTextureView()!=null)return view.getTextureView().getWidth()/(float)view.getTextureView().getHeight();Rect frame=view.getHolder().getSurfaceFrame();return frame.width()/(float)frame.height();}catch(RuntimeException invalid){return 0;}
    }
    void tap(ThorScreenPoint point){
        if(!game.touchInput.canSendDesktopInput()||game.prefConfig==null)return;
        StreamView video=game.renderView!=null?game.renderView:game.streamView;
        PointF host=hostPoint(point,sourceAspect(video),game.prefConfig.width/(float)game.prefConfig.height,game.prefConfig.stretchVideo);
        if(host==null){Toast.makeText(game,"Re-select the screen-tap target for this video layout",Toast.LENGTH_SHORT).show();return;}
        release();NvConnection connection=game.conn;
        if(connection.beginScreenTap(host.x,host.y)){held=connection;if(game.trackpadPointer!=null)game.trackpadPointer.syncScreenTap(host.x,host.y);handler.postDelayed(up,60);}
        else Toast.makeText(game,"Release the left mouse button before using a screen tap",Toast.LENGTH_SHORT).show();
    }
    void release(){handler.removeCallbacks(up);NvConnection previous=held;held=null;if(previous!=null)previous.endScreenTap();}
}
