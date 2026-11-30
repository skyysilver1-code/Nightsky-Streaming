package com.limelight.ui;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.net.Uri;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import com.limelight.R;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;

/** Local-image browsing/cropping in Game's own window; never launches an Activity. */
public final class ThorImageBrowserDialog extends Dialog {
    public static final int PERMISSION_REQUEST=0x5449;
    private final Activity owner;
    private final String profile;
    private final int slot;
    private final ThorInputAction binding;
    private final Runnable askPermission;
    private final ThorUiFeedback feedback;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private LinearLayout root,fields;
    private final List<Entry> images=new ArrayList<>();
    private boolean closed,saved,loading;
    static final class Entry {final Uri uri;final String name,folder;Entry(Uri u,String n,String f){uri=u;name=n;folder=f;}}

    public ThorImageBrowserDialog(Activity owner,String profile,int slot,String snapshot,Runnable askPermission){
        super(owner,R.style.Theme_Nightjar_ThorImageBrowser);this.owner=owner;this.profile=profile;this.slot=slot;this.askPermission=askPermission;feedback=new ThorUiFeedback(owner);setOwnerActivity(owner);setCanceledOnTouchOutside(false);
        try{binding=ThorInputAction.fromJson(new JSONObject(snapshot),null);}catch(Exception invalid){throw new IllegalArgumentException("Invalid hotkey",invalid);}
        if(binding==null||slot<0||slot>=15)throw new IllegalArgumentException("Invalid hotkey");
    }
    public boolean saved(){return saved;}
    public static String[] permissions(){
        if(Build.VERSION.SDK_INT>=34)return new String[]{Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED};
        return new String[]{Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_IMAGES:Manifest.permission.READ_EXTERNAL_STORAGE};
    }
    static boolean allowed(Context c){if(Build.VERSION.SDK_INT<23)return true;for(String permission:permissions())if(c.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED)return true;return false;}
    @Override protected void onCreate(android.os.Bundle state){super.onCreate(state);page("Choose image");permissionResult();}
    @Override public void show(){super.show();Window window=getWindow();if(window!=null){window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));android.graphics.Point size=new android.graphics.Point();owner.getWindowManager().getDefaultDisplay().getSize(size);window.setLayout(Math.max(1,size.x-dp(24)),Math.max(1,size.y-dp(24)));window.setGravity(Gravity.CENTER);}}
    public void permissionResult(){if(closed)return;if(allowed(owner))scan();else{page("Photo access");message("Allow Photos access to browse local images without leaving the stream. Only the image you choose is copied into the hotkey.");add("Allow photo access",askPermission);message("If access was denied permanently, enable Photos in Android app settings and reopen this browser.");}}
    private int dp(float n){return Math.round(n*getContext().getResources().getDisplayMetrics().density);}
    private Button button(String label,Runnable run){Button b=new Button(getContext());b.setText(label);b.setContentDescription(label);b.setTextColor(ThorTheme.text(getContext()));b.setAllCaps(false);b.setTextSize(14);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(8),0,dp(8),0);b.setMaxLines(2);b.setEllipsize(android.text.TextUtils.TruncateAt.END);ThorStyle.button(b,false);feedback.click(b,run);return b;}
    private void page(String title){
        Context context=getContext();
        root=new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(ThorTheme.backdrop(context));
        root.addView(new ThorEditorHeader(context,title,null,this::dismiss,feedback),new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(context);
        fields=ThorStyle.settingsFields(context);
        scroll.addView(fields);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=ThorStyle.settingsFooter(context);
        footer.addView(button("Cancel",this::dismiss),new LinearLayout.LayoutParams(-1,-1));
        root.addView(footer,new LinearLayout.LayoutParams(-1,dp(ThorStyle.SETTINGS_FOOTER_HEIGHT_DP)));
        setContentView(root);
    }
    private void message(String text){TextView t=new TextView(getContext());t.setText(text);t.setTextColor(ThorTheme.text(getContext()));t.setTextSize(13);t.setPadding(dp(4),dp(8),dp(4),dp(8));fields.addView(t);}
    private void add(String label,Runnable run){LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,dp(50));size.bottomMargin=dp(4);fields.addView(button(label,run),size);}
    private void scan(){
        if(loading)return;loading=true;page("Choose image");message("Loading local images…");worker.execute(()->{List<Entry> found=new ArrayList<>();String failure=null;
            String folder=Build.VERSION.SDK_INT>=29?MediaStore.Images.Media.RELATIVE_PATH:MediaStore.Images.Media.BUCKET_DISPLAY_NAME;
            try(Cursor c=owner.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,new String[]{MediaStore.Images.Media._ID,MediaStore.Images.Media.DISPLAY_NAME,folder},null,null,MediaStore.Images.Media.DATE_ADDED+" DESC")){
                if(c!=null)while(found.size()<2000&&c.moveToNext()){String name=c.getString(1),path=c.getString(2);found.add(new Entry(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,c.getLong(0)),name==null?"Image":name,path==null||path.isEmpty()?"Other images":path.replaceAll("/+$","")));}
            }catch(RuntimeException unavailable){failure="Images could not be read. Check Photos permission, then try again.";}
            String error=failure;ui.post(()->{loading=false;if(closed)return;images.clear();images.addAll(found);if(error!=null){page("Choose image");message(error);add("Try again",this::permissionResult);}else folders();});
        });
    }
    private void folders(){
        page("Choose image");message("Recent local images · "+images.size()+" available (up to2000). Download cloud images to this device first. For missing files, save them in Pictures or Downloads and refresh.");add("Refresh images",this::permissionResult);
        if(images.isEmpty()){message("No accessible indexed images found. Check Photos permission or save an image to Pictures/Downloads.");return;}
        add("Recent images",()->list(null,0));Map<String,Integer> counts=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);for(Entry e:images)counts.put(e.folder,counts.getOrDefault(e.folder,0)+1);for(Map.Entry<String,Integer> folder:counts.entrySet()){String name=folder.getKey();add(name+" · "+folder.getValue(),()->list(name,0));}
    }
    private void list(String folder,int page){
        List<Entry> selected=new ArrayList<>();for(Entry e:images)if(folder==null||folder.equals(e.folder))selected.add(e);page(folder==null?"Recent images":folder);add("‹ Folders",this::folders);int start=page*100,end=Math.min(start+100,selected.size());message((start+1)+"–"+end+" of "+selected.size());for(int i=start;i<end;i++){Entry e=selected.get(i);add(e.name,()->open(e));}if(page>0)add("Previous page",()->list(folder,page-1));if(end<selected.size())add("Next page",()->list(folder,page+1));
    }
    private void open(Entry entry){
        if(loading)return;loading=true;page(entry.name);message("Opening image…");worker.execute(()->{Bitmap image=null;try{image=ThorImageStore.importImage(owner,entry.uri);}catch(java.io.IOException|RuntimeException|OutOfMemoryError invalid){}Bitmap ready=image;ui.post(()->{loading=false;if(closed)return;if(ready==null){page("Choose image");message("Could not open this image. Choose a supported image under16MB.");add("‹ Folders",this::folders);return;}crop(ready);});});
    }
    void crop(Bitmap image){
        ThorCropEditor editor=new ThorCropEditor(getContext(),image,new RectF(.1f,.1f,.9f,.9f),area->{try{ThorBindings preferences=ThorBindings.load(owner);ThorInputAction[] target=preferences.profiles.get(profile);if(target==null){page("Choose image");message("This profile no longer exists.");return;}String id=ThorImageStore.saveCrop(owner,image,area);target[slot]=binding.withVisual(new ThorHotkeyVisual(ThorHotkeyVisual.Mode.FILE,id,area,0,false,binding.visual.fit));preferences.save(owner);saved=true;dismiss();}catch(java.io.IOException|RuntimeException|OutOfMemoryError unavailable){page("Choose image");message("Could not save this image. Try a smaller image.");add("‹ Folders",this::folders);}},this::folders,"Save image & binding");
        editor.addView(new ThorEditorHeader(getContext(),"Crop hotkey image",this::folders,this::dismiss,feedback),
                0,new LinearLayout.LayoutParams(-1,-2));
        setContentView(editor);
    }
    @Override public void dismiss(){closed=true;worker.shutdownNow();super.dismiss();}
}
