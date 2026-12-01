package com.limelight;

import android.app.Application;
import android.content.Context;
import android.graphics.PointF;
import android.graphics.RectF;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.StreamConfiguration;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.ui.StreamView;
import com.limelight.ui.ThorScreenPoint;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.util.ReflectionHelpers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class,shadows={GameScreenTapTest.Bridge.class,GameScreenTapTest.Forwarders.class},instrumentedPackages="com.limelight.nvstream.jni")
public class GameScreenTapTest {
    @Implements(MoonBridge.class)
    public static class Bridge {
        static final List<String> events=new ArrayList<>();
        @Implementation protected static void __staticInitializer__(){}
    }
    // 7.0.1 declares the input sends on MoonBridge's parent, which MoonBridge inherits.
    @Implements(com.limelight.nvstream.jni.MoonBridgeForwarders.class)
    public static class Forwarders {
        @Implementation protected static void __staticInitializer__(){}
        @Implementation protected static void sendMousePosition(short x,short y,short w,short h){Bridge.events.add("position:"+x+":"+y+":"+w+":"+h);}
        @Implementation protected static void sendMouseButton(byte event,byte button){Bridge.events.add("button:"+event+":"+button);}
    }
    static class Connection extends NvConnection {
        boolean allowed=true;
        Connection(){super(null,new ComputerDetails.AddressTuple("127.0.0.1",47989),47984,"test",new StreamConfiguration.Builder().build(),null,null);}
        @Override public boolean canSendInput(){return allowed;}
    }
    static class Video extends StreamView {
        final TextureView texture;
        Video(Context c){super(c);texture=new TextureView(c);texture.layout(0,0,640,360);}
        @Override public TextureView getTextureView(){return texture;}
        @Override public RectF videoBoundsOnScreen(){return new RectF(0,0,640,360);}
    }
    @Before public void reset(){Bridge.events.clear();}
    @Test public void normalizedTargetAccountsForBarsAndRejectsWrongLayouts(){
        PointF p=GameScreenTap.hostPoint(new ThorScreenPoint(.5f,.5f,2),2,16f/9,false);assertEquals(.5f,p.x,.00001f);assertEquals(.5f,p.y,.00001f);
        assertNull(GameScreenTap.hostPoint(new ThorScreenPoint(.01f,.5f,2),2,16f/9,false));
        assertEquals(.01f,GameScreenTap.hostPoint(new ThorScreenPoint(.01f,.5f,2),2,16f/9,true).x,0);
        assertNull(GameScreenTap.hostPoint(new ThorScreenPoint(.5f,.5f,2),1,16f/9,false));
    }
    @Test public void positionAndClickAreOrderedAndExistingHoldsAreNotDragged(){
        Connection c=new Connection();assertTrue(c.beginScreenTap(.25f,.75f));assertEquals(Arrays.asList("position:8192:24575:32767:32767","button:7:1"),Bridge.events);assertFalse(c.beginScreenTap(.5f,.5f));c.endScreenTap();assertEquals("button:8:1",Bridge.events.get(2));
        c.sendMouseButtonDown((byte)1);int before=Bridge.events.size();assertFalse(c.beginScreenTap(.1f,.1f));assertEquals(before,Bridge.events.size());c.endScreenTap();assertEquals(before,Bridge.events.size());c.sendMouseButtonUp((byte)1);assertEquals("button:8:1",Bridge.events.get(before));
    }
    @Test public void screenTapReleaseDoesNotReleaseANewPhysicalHold(){
        Connection c=new Connection();assertTrue(c.beginScreenTap(.5f,.5f));c.sendMouseButtonDown((byte)1);c.endScreenTap();assertEquals(2,Bridge.events.size());c.sendMouseButtonUp((byte)1);assertEquals(3,Bridge.events.size());
        c.allowed=false;assertFalse(c.beginScreenTap(.5f,.5f));assertFalse(c.beginScreenTap(Float.NaN,0));
    }
    @Test public void directTargetSelectionConsumesTheTouchWithoutSendingInput(){
        Game game=Robolectric.buildActivity(Game.class).get();game.foreground=true;game.connected=true;game.renderView=new Video(game);ThorScreenPoint[] selected={null};Consumer<ThorScreenPoint> receive=p->selected[0]=p;
        ReflectionHelpers.callInstanceMethod(game.thorControls,"pickPoint",ReflectionHelpers.ClassParameter.from(Consumer.class,receive));
        MotionEvent down=MotionEvent.obtain(0,0,MotionEvent.ACTION_DOWN,160,270,0),up=MotionEvent.obtain(0,20,MotionEvent.ACTION_UP,160,270,0);try{assertTrue(game.onTouch(game.renderView,down));assertTrue(game.onTouch(game.renderView,up));}finally{down.recycle();up.recycle();}
        assertNotNull(selected[0]);assertEquals(.25f,selected[0].x,0);assertEquals(.75f,selected[0].y,0);assertTrue(Bridge.events.isEmpty());game.thorControls.destroy();
    }
    @Test public void losingPermissionClearsLocalScreenTapOwnership(){
        Connection conn=new Connection();assertTrue(conn.beginScreenTap(.5f,.5f));conn.allowed=false;conn.endScreenTap();conn.allowed=true;assertTrue(conn.beginScreenTap(.5f,.5f));conn.endScreenTap();assertEquals(5,Bridge.events.size());
    }
    @Test public void gameTapAutomaticallyReleasesAndClosingControlsCancelsEarly(){
        Game game=Robolectric.buildActivity(Game.class).get();Connection conn=new Connection();game.conn=conn;game.foreground=game.connected=game.grabbedInput=game.desktopWindowFocused=true;game.renderView=new Video(game);game.prefConfig=new PreferenceConfiguration();game.prefConfig.width=1920;game.prefConfig.height=1080;game.prefConfig.stretchVideo=true;
        game.keyboardOverlay=new com.limelight.ui.KeyboardOverlay(game,(Consumer<int[]>)keys->{},()->{},()->{});
        GameScreenTap taps=ReflectionHelpers.getField(game.thorControls,"screenTap");taps.tap(new ThorScreenPoint(.5f,.5f,16f/9));assertEquals(2,Bridge.events.size());shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(61));assertEquals("button:8:1",Bridge.events.get(2));
        taps.tap(new ThorScreenPoint(.5f,.5f,16f/9));game.thorControls.releaseInputs();assertEquals("button:8:1",Bridge.events.get(5));shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));assertEquals(6,Bridge.events.size());game.thorControls.destroy();
    }
}
