package com.limelight.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.limelight.R;
import org.json.JSONObject;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A document import survives the streaming Activity being stopped/recreated by Android. */
public final class ThorImageImportActivity extends Activity {
    public static final String PROFILE="profile",SLOT="slot",BINDING="binding",RESULT="import_result";
    private static final int PICK=1;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private ThorInputAction binding;
    private String profile,uri;
    private int slot;
    private boolean destroyed,awaiting,saved,resultSent;
    private ThorUiFeedback uiFeedback;
    @Override protected void onCreate(Bundle state){
        setTheme(R.style.Theme_Nightjar_ThorControls);super.onCreate(state);uiFeedback=new ThorUiFeedback(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN|WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        profile=getIntent().getStringExtra(PROFILE);slot=getIntent().getIntExtra(SLOT,-1);
        try{binding=ThorInputAction.fromJson(new JSONObject(getIntent().getStringExtra(BINDING)),null);}catch(Exception invalid){binding=null;}
        if(binding==null||slot<0||slot>=15||!ThorBindings.load(this).profiles.containsKey(profile)){finish();return;}
        uri=state==null?null:state.getString("uri");awaiting=state!=null&&state.getBoolean("awaiting");
        page("Choose a photo or image for hotkey "+(slot+1)+". The image and binding save together.");
        if(uri!=null)decode(Uri.parse(uri));else if(!awaiting)pick();
    }
    private void page(String message){LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackground(ThorTheme.backdrop(this));root.setPadding(16,16,16,16);TextView text=new TextView(this);text.setText(message);text.setTextColor(ThorTheme.text(this));text.setTextSize(17);root.addView(text,new LinearLayout.LayoutParams(-1,0,1));Button retry=new Button(this);retry.setText("Choose image");ThorStyle.button(retry,false);uiFeedback.click(retry,this::pick);root.addView(retry);Button cancel=new Button(this);cancel.setText("Cancel");ThorStyle.button(cancel,false);uiFeedback.click(cancel,this::finish);root.addView(cancel);setContentView(root);}
    private void pick(){
        if(awaiting)return;awaiting=true;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NO_USER_ACTION).putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{android.app.ActivityOptions options=android.app.ActivityOptions.makeBasic();if(android.os.Build.VERSION.SDK_INT>=26)options.setLaunchDisplayId(getWindowManager().getDefaultDisplay().getDisplayId());startActivityForResult(intent,PICK,options.toBundle());}catch(RuntimeException unavailable){awaiting=false;page("An image picker is unavailable on this device.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=PICK)return;awaiting=false;
        if(result!=RESULT_OK||data==null||data.getData()==null){finish();return;}uri=data.getData().toString();decode(data.getData());
    }
    private void decode(Uri selected){
        page("Opening image…");worker.execute(()->{
            Bitmap image=null;try{image=ThorImageStore.importImage(this,selected);}catch(java.io.IOException|RuntimeException|OutOfMemoryError invalid){}
            Bitmap ready=image;ui.post(()->{if(destroyed)return;if(ready==null){uri=null;page("Could not open image. Choose a supported image under 16 MB.");return;}
                setContentView(new ThorCropEditor(this,ready,new RectF(.1f,.1f,.9f,.9f),area->{
                    try{
                        String id=ThorImageStore.saveCrop(this,ready,area);ThorBindings preferences=ThorBindings.load(this);ThorInputAction[] target=preferences.profiles.get(profile);if(target==null){page("This hotkey profile no longer exists.");return;}
                        target[slot]=binding.withVisual(new ThorHotkeyVisual(ThorHotkeyVisual.Mode.FILE,id,area,0,false,binding.visual.fit));preferences.save(this);saved=true;setResult(RESULT_OK);finish();
                    }catch(java.io.IOException|RuntimeException|OutOfMemoryError invalid){page("Could not save image. Choose a smaller image and try again.");}
                },this::finish,"Save image & binding"));
            });
        });
    }
    @Override public void finish(){
        if(!resultSent){resultSent=true;android.os.ResultReceiver receiver=getIntent().getParcelableExtra(RESULT);if(receiver!=null)receiver.send(saved?RESULT_OK:RESULT_CANCELED,Bundle.EMPTY);}
        super.finish();
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("uri",uri);state.putBoolean("awaiting",awaiting);}
    @Override protected void onDestroy(){destroyed=true;worker.shutdownNow();super.onDestroy();}
}
