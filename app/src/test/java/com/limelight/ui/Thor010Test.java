package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import com.limelight.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static com.limelight.ui.ThorControlsPanelTest.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,qualifiers="w640dp-h480dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Thor010Test {
    private Context theme(Context c){return new ContextThemeWrapper(c,R.style.Theme_Nightjar_ThorControls);}
    private void layout(View v,int w,int h){v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));v.layout(0,0,w,h);}
    @Test public void squareGridKeepsAllFifteenButtonsVisibleWithKeyboardHiddenOrExtended(){
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings bindings=new ThorBindings();bindings.visible=true;bindings.save(c.get());DesktopControlsPanel panel=new DesktopControlsPanel(theme(c.get()),new Sink(),()->{},()->{},true);c.get().setContentView(panel);
            for(boolean keyboard:new boolean[]{false,true}){
                panel.setMode(keyboard?DesktopControlsPanel.Mode.COMBINED:DesktopControlsPanel.Mode.TRACKPAD);
                for(int[] size:new int[][]{{640,480},{360,620},{800,620},{480,320}}){layout(panel,size[0],size[1]);ViewGroup grid=(ViewGroup)described(panel,"Hotkey bar");View pad=find(panel,DesktopTrackpad.class);if(keyboard){assertNull(grid);continue;}int side=-1;
                    for(int y=1;y<=5;y++){ViewGroup row=(ViewGroup)grid.getChildAt(y);for(int x=0;x<3;x++){View button=row.getChildAt(x);assertTrue(button.getWidth()>0);assertEquals(button.getWidth(),button.getHeight());if(side<0)side=button.getWidth();assertEquals(side,button.getWidth());assertTrue(row.getTop()+button.getBottom()<=grid.getHeight());}}
                    View beside=keyboard?described(panel,"PC keyboard"):pad;assertTrue(grid.getRight()<=beside.getLeft());assertTrue(beside.getWidth()>=grid.getWidth());
                }
            }
            labeled(panel,"Fn").performClick();layout(panel,640,480);ViewGroup grid=(ViewGroup)described(panel,"Hotkey bar");assertNull(grid);
        }
    }
    @Test public void bulkSizingChangesOnlyCurrentProfileImagesAndPreservesInputs() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorBindings bindings=new ThorBindings();String id=ThorImageStore.saveCrop(c.get(),ThorImagesTest.picture(),new RectF(0,0,1,1));
            for(int i=0;i<15;i++)bindings.hotkeys[i]=bindings.hotkeys[i].withVisual(new ThorHotkeyVisual(ThorHotkeyVisual.Mode.values()[1+i%3],id,new RectF(.1f,.1f,.3f,.3f),2,i%2==0));
            bindings.hotkeys[0]=new ThorInputAction(ThorInputAction.Kind.SCREEN_TAP,"Tap",null,0,false,bindings.hotkeys[0].visual,new ThorScreenPoint(.3f,.4f,2));
            bindings.create("Copy",true);bindings.select("Default");bindings.imagesVisible(false);bindings.save(c.get());
            DesktopControlsPanel panel=new DesktopControlsPanel(theme(c.get()),new Sink(),()->{},()->{},true);c.get().setContentView(panel);panel.showCustomization();labeled(panel,"Hotkey profiles & buttons").performClick();
            for(String label:new String[]{"Fill all","Stretch all","Fit all"}){labeled(panel,label).performClick();ThorBindings saved=ThorBindings.load(c.get());ThorHotkeyVisual.Fit fit=label.startsWith("Fill")?ThorHotkeyVisual.Fit.FILL:label.startsWith("Stretch")?ThorHotkeyVisual.Fit.STRETCH:ThorHotkeyVisual.Fit.FIT;
                for(int i=0;i<15;i++){assertEquals(fit,saved.hotkeys[i].visual.fit);assertEquals(id,saved.hotkeys[i].visual.image);assertEquals(i%2==0,saved.hotkeys[i].visual.showLabel);}
                assertFalse(saved.imagesVisible());assertEquals(ThorInputAction.Kind.SCREEN_TAP,saved.hotkeys[0].kind);assertEquals(.3f,saved.hotkeys[0].point.x,0);saved.select("Copy");for(ThorInputAction action:saved.hotkeys)assertEquals(ThorHotkeyVisual.Fit.FIT,action.visual.fit);
            }
        }
    }
    @Test public void squareSelectionStaysSquareInSourcePixelsDuringDragResizeMoveAndZoom() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            for(int[] size:new int[][]{{800,400},{400,800},{853,479}}){Bitmap image=Bitmap.createBitmap(size[0],size[1],Bitmap.Config.ARGB_8888);ThorCropEditor editor=new ThorCropEditor(theme(c.get()),image,new RectF(.35f,.35f,.65f,.65f),a->{},()->{});c.get().setContentView(editor);layout(editor,640,480);((CheckBox)labeled(editor,"Square crop (1:1)")).setChecked(true);View crop=editor.crop;
                assertSquare(c.get(),image,editor.crop.selection());
                for(float[] gesture:new float[][]{{20,20,580,300},{320,180,630,370},{580,300,30,30},{100,100,100,350}}){touch(crop,0,MotionEvent.ACTION_DOWN,gesture[0],gesture[1]);touch(crop,20,MotionEvent.ACTION_MOVE,gesture[2],gesture[3]);touch(crop,30,MotionEvent.ACTION_UP,gesture[2],gesture[3]);assertSquare(c.get(),image,editor.crop.selection());}
                editor.crop.zoom(2);editor.crop.resetView();assertSquare(c.get(),image,editor.crop.selection());
                ((CheckBox)labeled(editor,"Square crop (1:1)")).setChecked(false);RectF free=editor.crop.selection();assertTrue(free.width()>0&&free.height()>0);
            }
        }
    }
    @Test public void liveAndSnapshotSquareTogglesPersistWithoutSendingHostInput() throws Exception {
        try(ActivityController<UiNavigationTest.Screen> c=Robolectric.buildActivity(UiNavigationTest.Screen.class).setup()){
            ThorImagesTest.ImageSink sink=new ThorImagesTest.ImageSink();
            for(String label:new String[]{"Live crop","Snapshot"}){ThorInputAction[] saved={null};ThorActionEditor editor=new ThorActionEditor(theme(c.get()),"Hotkey",ThorInputAction.key("Heal",android.view.KeyEvent.KEYCODE_F5),false,a->saved[0]=a,()->{},sink);c.get().setContentView(editor);layout(editor,640,480);labeled(editor,label).performClick();layout(editor,640,480);CheckBox square=(CheckBox)labeled(editor,"Square crop (1:1)");if(label.equals("Snapshot"))assertTrue(square.isChecked());square.setChecked(true);labeled(editor,"Use crop").performClick();labeled(editor,"Save binding").performClick();Bitmap icon=ThorImageStore.load(c.get(),saved[0].visual.image);assertEquals(icon.getWidth(),icon.getHeight());assertEquals("Heal",saved[0].label);}
            assertTrue(sink.keys.isEmpty());assertTrue(sink.held.isEmpty());assertTrue(sink.buttons.isEmpty());
        }
    }
    private void assertSquare(Context c,Bitmap image,RectF area) throws Exception {assertTrue(area.left>=0&&area.top>=0&&area.right<=1&&area.bottom<=1);assertEquals(area.width()*image.getWidth(),area.height()*image.getHeight(),.003f);Bitmap icon=ThorImageStore.load(c,ThorImageStore.saveCrop(c,image,area));assertEquals(icon.getWidth(),icon.getHeight());}
}
