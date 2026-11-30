package com.limelight.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ImageView;
import java.util.LinkedHashSet;
import java.util.function.Consumer;

/** Inline binding editor. Its label keyboard works in a non-focusable Presentation window. */
final class ThorActionEditor extends LinearLayout {
    private final ThorUiFeedback uiFeedback;
    private final int TEXT,DIM;
    private final boolean gesture;
    private final LinearLayout fields;
    private final LinearLayout sections;
    private final ScrollView scroll;
    private final Runnable exitSettings;
    private enum Section { BINDING, LABEL, IMAGE }
    private Section section = Section.BINDING;
    private ThorInputAction.Kind kind;
    private String label;
    private boolean hold,labelKeys,uppercase,inputOnly;
    private int primary=KeyEvent.KEYCODE_W,mouse=1,wheel=120;
    private final LinkedHashSet<Integer> modifiers=new LinkedHashSet<>();
    private final Consumer<ThorInputAction> save;
    private final DesktopControlsPanel.Sink sink;
    private ThorHotkeyVisual visual;
    private String imageStatus="";
    private String targetStatus="";
    private boolean loading;
    private final Button saveButton;
    private String importProfile;
    private int importSlot;
    private Runnable imported;
    private ThorScreenPoint point;
    private int gamepad;
    private StreamMenu.Item streamItem;
    private boolean waitingPoint;
    void setImportTarget(String profile,int slot,Runnable finished){
        importProfile=profile;importSlot=slot;imported=finished;
        sections.setVisibility(VISIBLE);
        showFields();
    }

    ThorActionEditor(Context c,String title,ThorInputAction action,boolean gesture,Consumer<ThorInputAction> save,Runnable cancel){
        this(c,title,action,gesture,save,cancel,new DesktopControlsPanel.Sink(){public void sendKeys(int[] k){}public void move(float x,float y){}public void scroll(float v,float h){}public void mouseButton(int b,boolean down){}});
    }
    ThorActionEditor(Context c,String title,ThorInputAction action,boolean gesture,Consumer<ThorInputAction> save,Runnable cancel,DesktopControlsPanel.Sink sink){
        this(c,title,action,gesture,save,cancel,sink,cancel);
    }
    ThorActionEditor(Context c,String title,ThorInputAction action,boolean gesture,Consumer<ThorInputAction> save,Runnable cancel,DesktopControlsPanel.Sink sink,Runnable close){
        super(c);TEXT=DIM=ThorTheme.text(c);uiFeedback=new ThorUiFeedback(c);this.gesture=gesture;this.save=save;this.sink=sink;kind=action.kind;label=action.label;hold=action.hold;visual=action.visual;point=action.point;
        streamItem=action.streamItem;
        if(kind==ThorInputAction.Kind.GAMEPAD)gamepad=action.value;
        if(kind==ThorInputAction.Kind.MOUSE)mouse=action.value;
        if(kind==ThorInputAction.Kind.WHEEL)wheel=action.value;
        for(int i=0;i<action.keys.length;i++){
            int key=action.keys[i];if(i<action.keys.length-1&&isModifier(key))modifiers.add(key);else primary=key;
        }
        setOrientation(VERTICAL);setBackground(ThorTheme.backdrop(getContext()));
        Runnable back=()->{sink.cancelScreenPointPick();cancel.run();};
        exitSettings=()->{sink.cancelScreenPointPick();close.run();};
        addView(new ThorEditorHeader(c,title,back,exitSettings,uiFeedback),new LayoutParams(-1,-2));
        sections=row();
        sections.setPadding(dp(8),dp(3),dp(8),dp(3));
        sections.setVisibility(GONE);
        addView(sections,new LayoutParams(-1,dp(50)));
        scroll=new ScrollView(c);scroll.setFillViewport(false);fields=ThorStyle.settingsFields(c);scroll.addView(fields);addView(scroll,new LayoutParams(-1,0,1));
        LinearLayout footer=ThorStyle.settingsFooter(c);footer.addView(button("Cancel",back,false),weight());saveButton=button("Save binding",()->save.accept(action()),false);ThorStyle.primaryAction(saveButton);footer.addView(saveButton,weight());addView(footer,new LayoutParams(-1,dp(ThorStyle.SETTINGS_FOOTER_HEIGHT_DP)));
        showFields();
    }
    private boolean isModifier(int key){return key==KeyEvent.KEYCODE_SHIFT_LEFT||key==KeyEvent.KEYCODE_CTRL_LEFT||key==KeyEvent.KEYCODE_ALT_LEFT||key==KeyEvent.KEYCODE_META_LEFT;}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout row(){LinearLayout r=new LinearLayout(getContext());r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private LayoutParams weight(){LayoutParams p=new LayoutParams(0,-1,1);p.setMargins(dp(2),dp(2),dp(2),dp(2));return p;}
    private TextView text(String s,int size){TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);t.setTextColor(TEXT);return t;}
    private Button button(String s,Runnable click,boolean selected){
        Button b=s.equals("📋")?new ThorClipboardButton(getContext()):new Button(getContext());b.setText(s.equals("📋")?"":s);b.setContentDescription(s.equals("📋")?"Clipboard":s);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(TEXT);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(4),0,dp(4),0);b.setStateListAnimator(null);b.setMaxLines(2);b.setEllipsize(android.text.TextUtils.TruncateAt.END);b.setBackgroundTintList(null);
        ThorStyle.button(b,selected);uiFeedback.click(b,click);return b;
    }
    private ThorInputAction action(){
        LinkedHashSet<Integer> chord=new LinkedHashSet<>(modifiers);chord.add(primary);int[] keys=new int[chord.size()];int i=0;for(int code:chord)keys[i++]=code;
        return new ThorInputAction(kind,label,kind==ThorInputAction.Kind.KEY?keys:null,kind==ThorInputAction.Kind.MOUSE?mouse:kind==ThorInputAction.Kind.WHEEL?wheel:kind==ThorInputAction.Kind.GAMEPAD?gamepad:0,!gesture&&kind!=ThorInputAction.Kind.SCREEN_TAP&&hold,visual,point,kind==ThorInputAction.Kind.STREAM_MENU?streamItem:null);
    }
    private void type(LinearLayout row,String caption,ThorInputAction.Kind type){row.addView(button(caption,()->{if(waitingPoint)sink.cancelScreenPointPick();kind=type;labelKeys=false;showFields();},kind==type),weight());}
    void inputOnly(){inputOnly=true;visual=ThorHotkeyVisual.NONE;showFields();}
    private void showFields(){
        saveButton.setEnabled(!loading&&!waitingPoint&&(kind!=ThorInputAction.Kind.SCREEN_TAP||point!=null)
                &&(kind!=ThorInputAction.Kind.STREAM_MENU||streamItem!=null));
        fields.removeAllViews();
        if(importProfile!=null){
            sections.removeAllViews();
            for(Section choice:Section.values()){
                String name=switch(choice){case BINDING->"Binding";case LABEL->"Label";case IMAGE->"Image";};
                Button tab=button(name,()->{
                    section=choice;
                    if(waitingPoint&&choice!=Section.BINDING)sink.cancelScreenPointPick();
                    showFields();
                    scroll.scrollTo(0,0);
                },section==choice);
                tab.setSelected(section==choice);
                sections.addView(tab,weight());
            }
            if(section==Section.LABEL){labelOptions();return;}
            if(section==Section.IMAGE){imageOptions();return;}
            TextView current=text(label.isEmpty()?"Automatic label":label,18);
            current.setContentDescription("Current hotkey label");
            current.setPadding(0,dp(7),0,0);
            fields.addView(current);
            bindingOptions();
            return;
        }
        if(!gesture){
            labelOptions();
            if(!inputOnly)imageOptions();
        }
        bindingOptions();
    }
    private void labelOptions(){
        fields.addView(text("Button label · up to 24 characters",13));
        TextView preview=text(label.isEmpty()?"Automatic: "+action().description():label,18);preview.setContentDescription("Current hotkey label");preview.setPadding(dp(6),dp(6),dp(6),dp(6));fields.addView(preview);
        LinearLayout labelRow=row();labelRow.addView(button(labelKeys?"Hide label keyboard":"Edit label",()->{labelKeys=!labelKeys;showFields();},labelKeys),weight());labelRow.addView(button("Clear label",()->{label="";showFields();},false),weight());fields.addView(labelRow,new LayoutParams(-1,dp(44)));
        LinearLayout icons=row();icons.addView(button("📋",this::labelClipboard,false),weight());icons.addView(button("Icon label",this::labelIcons,false),weight());fields.addView(icons,new LayoutParams(-1,dp(44)));
        if(labelKeys)labelKeyboard();
    }
    private void bindingOptions(){
        if (inputOnly) {
            String title = getContext().getString(com.limelight.R.string.thor_stream_menu_action);
            fields.addView(button(title, this::showStreamActions, false),
                    new LayoutParams(-1, dp(48)));
        }
        TextView help=text(gesture?"Swipe inward anywhere along the edge, including beside the keyboard. Key and mouse actions send one tap.":"Choose a PC input. Held bindings release when your finger lifts.",13);help.setTextColor(DIM);help.setPadding(0,dp(8),0,dp(8));fields.addView(help);
        LinearLayout types=row();type(types,"Keyboard",ThorInputAction.Kind.KEY);type(types,"Mouse",ThorInputAction.Kind.MOUSE);type(types,"Wheel",ThorInputAction.Kind.WHEEL);fields.addView(types,new LayoutParams(-1,dp(48)));
        types=row();if(gesture){type(types,"Toggle keyboard",ThorInputAction.Kind.KEYBOARD);type(types,"Toggle hotkeys",ThorInputAction.Kind.HOTKEYS);}else{type(types,"Screen tap",ThorInputAction.Kind.SCREEN_TAP);type(types,"Gamepad",ThorInputAction.Kind.GAMEPAD);}type(types,"Disabled",ThorInputAction.Kind.NONE);fields.addView(types,new LayoutParams(-1,dp(48)));
        if(kind==ThorInputAction.Kind.SCREEN_TAP){
            fields.addView(text(point==null?"Choose an area on the top-screen video.":action().description(),14));
            fields.addView(button("Choose target in preview",this::targetPreview,false),new LayoutParams(-1,dp(48)));
            fields.addView(button(waitingPoint?"Cancel top-screen selection":"Pick by tapping top screen",()->{if(waitingPoint)sink.cancelScreenPointPick();else{waitingPoint=true;targetStatus="Tap the target on the top-screen stream. Selection sends no PC input.";showFields();sink.pickScreenPoint(chosen->{waitingPoint=false;if(chosen!=null)point=chosen;targetStatus=chosen==null?"Target selection cancelled.":"Target selected. Save binding to keep it.";showFields();});}},false),new LayoutParams(-1,dp(48)));
            if(!targetStatus.isEmpty())fields.addView(text(targetStatus,13));
        }
        if(kind==ThorInputAction.Kind.KEY){
            fields.addView(button("Key: "+ThorInputAction.keyName(primary),this::showKeyPicker,false),new LayoutParams(-1,dp(48)));
            LinearLayout mods=row();for(int code:new int[]{KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_SHIFT_LEFT,KeyEvent.KEYCODE_ALT_LEFT,KeyEvent.KEYCODE_META_LEFT})mods.addView(button(ThorInputAction.keyName(code),()->{if(!modifiers.remove(code))modifiers.add(code);showFields();},modifiers.contains(code)),weight());fields.addView(mods,new LayoutParams(-1,dp(44)));
        }else if(kind==ThorInputAction.Kind.MOUSE){
            for(int start=1;start<=5;start+=3){LinearLayout choices=row();for(int i=start;i<Math.min(start+3,6);i++){final int code=i;String name=ThorInputAction.mouse("",code).description();choices.addView(button(name,()->{mouse=code;showFields();},mouse==code),weight());}fields.addView(choices,new LayoutParams(-1,dp(48)));}
        }else if(kind==ThorInputAction.Kind.WHEEL){
            LinearLayout choices=row();choices.addView(button("Wheel up",()->{wheel=120;showFields();},wheel>0),weight());choices.addView(button("Wheel down",()->{wheel=-120;showFields();},wheel<0),weight());fields.addView(choices,new LayoutParams(-1,dp(48)));
        }
        if(kind==ThorInputAction.Kind.GAMEPAD){
            fields.addView(text("Player 1. Stick directions use full deflection; opposite directions cancel.",13));
            for(int start=0;start<com.limelight.binding.input.ThorGamepad.NAMES.length;start+=3){LinearLayout choices=row();for(int i=start;i<Math.min(start+3,com.limelight.binding.input.ThorGamepad.NAMES.length);i++){final int code=i;choices.addView(button(com.limelight.binding.input.ThorGamepad.name(code),()->{gamepad=code;showFields();},gamepad==code),weight());}fields.addView(choices,new LayoutParams(-1,dp(48)));}
        }
        if(!gesture&&(kind==ThorInputAction.Kind.KEY||kind==ThorInputAction.Kind.MOUSE||kind==ThorInputAction.Kind.GAMEPAD)){
            CheckBox h=new ThorToggle(getContext());h.setText("Hold while pressed");h.setTextColor(TEXT);h.setChecked(hold);h.setMinHeight(dp(48));h.setOnCheckedChangeListener((b,on)->hold=on);uiFeedback.click(h,()->{});fields.addView(h);
        }
        TextView summary=text("Assigned: "+action().description(),14);summary.setTextColor(ThorTheme.text(getContext()));summary.setPadding(0,dp(8),0,dp(8));fields.addView(summary);
    }
    private void showStreamActions() {
        fields.removeAllViews();
        saveButton.setEnabled(false);
        scroll.scrollTo(0, 0);
        fields.addView(button("Back", this::showFields, false), new LayoutParams(-1, dp(44)));
        for (StreamMenu.Entry entry : sink.streamActions()) {
            StreamMenu.Item item = StreamMenu.bottomButtonItem(entry.item);
            String title = getContext().getString(StreamMenu.bottomButtonLabel(entry));
            fields.addView(button(title, () -> {
                if (kind == ThorInputAction.Kind.MOUSE &&
                        (label.equals(action().description()) || mouse == 2 && label.equals("Middle"))) {
                    label = "";
                }
                kind = ThorInputAction.Kind.STREAM_MENU;
                streamItem = item;
                showFields();
            }, item == streamItem), new LayoutParams(-1, dp(48)));
        }
    }

    private void imageOptions(){
        fields.addView(text("Button image · "+visual.mode.name().toLowerCase(java.util.Locale.ROOT),14));
        if(visual.mode!=ThorHotkeyVisual.Mode.NONE){ImageView preview=new ImageView(getContext());preview.setImageBitmap(ThorImageStore.load(getContext(),visual.image));preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setContentDescription("Hotkey image preview");fields.addView(preview,new LayoutParams(-1,dp(72)));CheckBox labels=new ThorToggle(getContext());labels.setText("Show label over image");labels.setTextColor(TEXT);labels.setChecked(visual.showLabel);labels.setOnCheckedChangeListener((b,on)->visual=visual.labels(on));uiFeedback.click(labels,()->{});fields.addView(labels);
            LinearLayout fit=row();for(ThorHotkeyVisual.Fit choice:ThorHotkeyVisual.Fit.values()){String caption=choice==ThorHotkeyVisual.Fit.FIT?"Fit image":choice==ThorHotkeyVisual.Fit.FILL?"Fill button":"Stretch";fit.addView(button(caption,()->{visual=visual.fit(choice);showFields();},visual.fit==choice),weight());}fields.addView(fit,new LayoutParams(-1,dp(44)));
        }
        LinearLayout row=row();row.addView(button("Snapshot",()->capture(false),visual.mode==ThorHotkeyVisual.Mode.SNAPSHOT),weight());row.addView(button("Live crop",()->capture(true),visual.mode==ThorHotkeyVisual.Mode.LIVE),weight());fields.addView(row,new LayoutParams(-1,dp(44)));
        row=row();row.addView(button("From files",this::pickFile,visual.mode==ThorHotkeyVisual.Mode.FILE),weight());row.addView(button("Text only",()->{if(!loading){visual=ThorHotkeyVisual.NONE;imageStatus="";showFields();}},visual.mode==ThorHotkeyVisual.Mode.NONE),weight());fields.addView(row,new LayoutParams(-1,dp(44)));
        if(!imageStatus.isEmpty())fields.addView(text(imageStatus,13));
        if(visual.mode==ThorHotkeyVisual.Mode.LIVE){TextView tip=text("Live icons update up to 10 times/sec while visible. ! marks a paused/unavailable crop. Re-select the area if the game's layout or aspect ratio changes.",12);tip.setTextColor(DIM);fields.addView(tip);}
    }
    private void capture(boolean live){
        if(waitingPoint)sink.cancelScreenPointPick();
        if(loading)return;loading=true;imageStatus="Capturing the stream…";showFields();
        sink.captureRegion(new RectF(0,0,1,1),1920,frame->{loading=false;if(frame==null){imageStatus="Stream image unavailable. Start/resume the stream, then try again.";showFields();return;}openCrop(frame.bitmap,live?ThorHotkeyVisual.Mode.LIVE:ThorHotkeyVisual.Mode.SNAPSHOT,frame.sourceWidth/(float)frame.sourceHeight);});
    }
    private void pickFile(){
        if(waitingPoint)sink.cancelScreenPointPick();
        if(importProfile!=null&&!loading){try{if(sink.importHotkeyImage(importProfile,importSlot,action().toJson().toString(),imported))return;}catch(org.json.JSONException impossible){return;}}
        if(loading)return;loading=true;imageStatus="Choose an image in Files…";showFields();sink.chooseImage(image->{loading=false;if(image==null){imageStatus="No image selected.";showFields();return;}openCrop(image,ThorHotkeyVisual.Mode.FILE,0);});
    }
    private void openCrop(Bitmap bitmap,ThorHotkeyVisual.Mode mode,float aspect){
        RectF initial=mode==ThorHotkeyVisual.Mode.FILE?new RectF(.1f,.1f,.9f,.9f):visual.mode==ThorHotkeyVisual.Mode.LIVE||visual.mode==ThorHotkeyVisual.Mode.SNAPSHOT?visual.region():new RectF(.4f,.4f,.6f,.6f);
        for(int i=0;i<getChildCount();i++)getChildAt(i).setVisibility(GONE);
        ThorCropEditor[] editor=new ThorCropEditor[1];Runnable close=()->returnFromCrop(editor[0]);
        editor[0]=new ThorCropEditor(getContext(),bitmap,initial,area->{
            try{String id=ThorImageStore.saveCrop(getContext(),bitmap,area);visual=new ThorHotkeyVisual(mode,id,area,aspect,false,visual.fit);imageStatus="Image ready. Save binding to keep it.";}
            catch(java.io.IOException|RuntimeException|OutOfMemoryError unavailable){imageStatus="Could not save this image. Try a smaller image.";}close.run();
        },close);
        editor[0].addView(new ThorEditorHeader(getContext(),"Crop hotkey image",close,exitSettings,uiFeedback),0,new LayoutParams(-1,-2));
        addView(editor[0],new LayoutParams(-1,-1));
    }
    private void targetPreview(){
        if(waitingPoint)sink.cancelScreenPointPick();if(loading)return;loading=true;showFields();
        sink.captureRegion(new RectF(0,0,1,1),1920,frame->{loading=false;if(frame==null){targetStatus="Stream image unavailable. Resume the stream and try again.";showFields();return;}
            for(int i=0;i<getChildCount();i++)getChildAt(i).setVisibility(GONE);
            RectF initial=point==null?new RectF(.45f,.45f,.55f,.55f):new RectF(Math.max(0,point.x-.03f),Math.max(0,point.y-.03f),Math.min(1,point.x+.03f),Math.min(1,point.y+.03f));
            ThorCropEditor[] picker=new ThorCropEditor[1];Runnable close=()->returnFromCrop(picker[0]);
            picker[0]=new ThorCropEditor(getContext(),frame.bitmap,initial,area->{point=new ThorScreenPoint(area.centerX(),area.centerY(),frame.sourceWidth/(float)frame.sourceHeight);targetStatus="Target selected. Save binding to keep it.";close.run();},close,"Use target","Select the target area. The hotkey will tap its center. Pinch to zoom for accuracy.");
            picker[0].addView(new ThorEditorHeader(getContext(),"Screen tap target",close,exitSettings,uiFeedback),0,new LayoutParams(-1,-2));
            addView(picker[0],new LayoutParams(-1,-1));
        });
    }
    private void returnFromCrop(ThorCropEditor crop){
        removeView(crop);
        for(int i=0;i<getChildCount();i++)getChildAt(i).setVisibility(VISIBLE);
        if(importProfile==null)sections.setVisibility(GONE);
        showFields();
    }
    private void labelClipboard(){
        fields.removeAllViews();fields.addView(text("Clipboard → button label",17));String copied=ThorClipboard.text(getContext());
        fields.addView(text(copied.isEmpty()?"Clipboard is empty or unavailable.":copied,15));
        Button use=button("Use clipboard as label",()->{label=ThorClipboard.limit(copied,24);labelKeys=false;showFields();},false);use.setEnabled(!copied.isEmpty());fields.addView(use,new LayoutParams(-1,dp(48)));
        fields.addView(button("Back",this::showFields,false),new LayoutParams(-1,dp(44)));
    }
    private void labelIcons(){
        fields.removeAllViews();fields.addView(text("Choose an icon label",17));
        String[] symbols={"⚙","⌨","📋","▦","▤","×","←","↑","↓","→","↵","⌫","▶","■","●","★","♡","⚔","🛡","✚"};
        for(int start=0;start<symbols.length;start+=5){LinearLayout line=row();for(int i=start;i<Math.min(start+5,symbols.length);i++){final String icon=symbols[i];Button b=button(icon,()->{label=icon;labelKeys=false;showFields();},false);b.setTextSize(21);line.addView(b,weight());}fields.addView(line,new LayoutParams(-1,dp(48)));}
        fields.addView(button("Back",this::showFields,false),new LayoutParams(-1,dp(44)));
    }
    private void labelKeyboard(){
        for(String letters:new String[]{"1234567890",uppercase?"QWERTYUIOP":"qwertyuiop",uppercase?"ASDFGHJKL":"asdfghjkl",uppercase?"ZXCVBNM":"zxcvbnm","-+_/!.?"}){
            LinearLayout r=row();for(char ch:letters.toCharArray()){Button b=button(String.valueOf(ch),()->{if(label.length()<24)label+=ch;showFields();},false);b.setTextSize(12);b.setPadding(0,0,0,0);r.addView(b,weight());}fields.addView(r,new LayoutParams(-1,dp(36)));
        }
        LinearLayout r=row();r.addView(button("Aa",()->{uppercase=!uppercase;showFields();},uppercase),weight());r.addView(button("Space",()->{if(label.length()<24)label+=" ";showFields();},false),weight());r.addView(button("⌫",()->{if(!label.isEmpty())label=label.substring(0,label.offsetByCodePoints(label.length(),-1));showFields();},false),weight());fields.addView(r,new LayoutParams(-1,dp(40)));
    }
    private void showKeyPicker(){
        fields.removeAllViews();fields.addView(button("‹ Back to binding",this::showFields,false),new LayoutParams(-1,dp(44)));fields.addView(text("Choose a PC key",16));
        for(int start=0;start<ThorInputAction.KEY_CODES.length;start+=6){LinearLayout r=row();for(int i=start;i<Math.min(start+6,ThorInputAction.KEY_CODES.length);i++){int code=ThorInputAction.KEY_CODES[i];Button b=button(ThorInputAction.keyName(code),()->{primary=code;showFields();scroll.smoothScrollTo(0,0);},primary==code);b.setTextSize(11);r.addView(b,weight());}fields.addView(r,new LayoutParams(-1,dp(48)));}
        scroll.smoothScrollTo(0,0);
    }
}
