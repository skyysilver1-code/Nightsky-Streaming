package com.limelight.ui;

import android.app.Application;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=29,application=Application.class)
public class AxisScrollPadTest {
    private float vertical,horizontal;private int ticks;private AxisScrollPad pad;private long time;

    @Before public void setUp(){
        Application c=RuntimeEnvironment.getApplication();
        pad=new AxisScrollPad(c,(v,h)->{vertical+=v;horizontal+=h;},100,true,false,()->ticks++);
        FrameLayout parent=new FrameLayout(c);parent.addView(pad,new FrameLayout.LayoutParams(400,800));
        time=SystemClock.uptimeMillis();
    }
    private void touch(int action,float x,float y){time+=10;MotionEvent e=MotionEvent.obtain(time,time,action,x,y,0);pad.onTouchEvent(e);e.recycle();}
    private float dp(float n){return n*RuntimeEnvironment.getApplication().getResources().getDisplayMetrics().density;}

    @Test public void aDragThatStartsDownwardOnlyScrollsUpAndDown(){
        touch(MotionEvent.ACTION_DOWN,100,100);
        // Mostly vertical, but with a sideways wobble the whole way.
        for(int i=1;i<=20;i++)touch(MotionEvent.ACTION_MOVE,100+(i%2==0?dp(4):-dp(4)),100+dp(i*3));
        touch(MotionEvent.ACTION_UP,100,100+dp(60));
        assertTrue(vertical>0);assertEquals(0f,horizontal,0f);
    }
    @Test public void aDragThatStartsSidewaysOnlyScrollsLeftAndRight(){
        touch(MotionEvent.ACTION_DOWN,100,100);
        for(int i=1;i<=20;i++)touch(MotionEvent.ACTION_MOVE,100+dp(i*3),100+(i%2==0?dp(4):-dp(4)));
        touch(MotionEvent.ACTION_UP,100+dp(60),100);
        assertTrue(horizontal<0);assertEquals(0f,vertical,0f);
    }
    @Test public void aTinyMoveScrollsNothingAndTheNextDragChoosesItsOwnAxis(){
        touch(MotionEvent.ACTION_DOWN,100,100);touch(MotionEvent.ACTION_MOVE,100+dp(2),100+dp(2));touch(MotionEvent.ACTION_UP,100,100);
        assertEquals(0f,vertical,0f);assertEquals(0f,horizontal,0f);assertEquals(0,pad.axis());
        touch(MotionEvent.ACTION_DOWN,100,100);for(int i=1;i<=10;i++)touch(MotionEvent.ACTION_MOVE,100+dp(i*3),100);
        assertEquals(2,pad.axis());
        touch(MotionEvent.ACTION_UP,100,100);
        touch(MotionEvent.ACTION_DOWN,100,100);for(int i=1;i<=10;i++)touch(MotionEvent.ACTION_MOVE,100,100+dp(i*3));
        assertEquals(1,pad.axis());
    }
    @Test public void scrollingTicksAsItGoes(){
        touch(MotionEvent.ACTION_DOWN,100,100);for(int i=1;i<=30;i++)touch(MotionEvent.ACTION_MOVE,100,100+dp(i*3));
        assertTrue(ticks>=4);
    }
}
