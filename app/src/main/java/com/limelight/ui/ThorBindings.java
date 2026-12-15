package com.limelight.ui;

import android.content.Context;
import android.preference.PreferenceManager;
import android.view.KeyEvent;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.LinkedHashMap;

/** Independent bottom-screen preferences; older desktop shortcut banks are untouched. */
final class ThorBindings {
    static final int DEFAULT_EXTRA_PER_ROW = 5, MAX_EXTRA_PER_ROW = 7;
    static final String PREF="thor_controls_bindings_v1";
    ThorInputAction[] hotkeys=new ThorInputAction[15];
    final ThorInputAction[] bottomButtons={ThorInputAction.mouse("Left click",1),ThorInputAction.mouse("Middle",2),ThorInputAction.mouse("Right click",3)};
    final java.util.ArrayList<ThorInputAction> extraBottomButtons=new java.util.ArrayList<>();
    final LinkedHashMap<String,ThorInputAction[]> profiles=new LinkedHashMap<>();
    final LinkedHashMap<String,Boolean> profileImages=new LinkedHashMap<>();
    String profile="Default";
    ThorInputAction left=ThorInputAction.simple(ThorInputAction.Kind.HOTKEYS);
    ThorInputAction right=ThorInputAction.simple(ThorInputAction.Kind.KEYBOARD);
    boolean screenPad,visible,scrollLeft,clock24,performance,padStats,remoteKeyboardTop,scrollMomentum,batteryNumber,batteryColors;
    boolean bottomVisible=true;
    boolean holdHideToQuit;
    /** Nightsky: the toolbar's scroll pad toggle; shows the two-way scroll pad over the left of the trackpad. */
    boolean padScroll;
    /** Nightsky: a vibration tick while scrolling with the scroll strip or the scroll pad. */
    boolean scrollHaptics=true;
    /** Nightsky: how wide the left scroll pad is, in percent of its default width. */
    int scrollPadWidth=100;
    static final int SCROLL_PAD_WIDTH_MIN=50,SCROLL_PAD_WIDTH_MAX=200;
    /** Nightsky: Backspace sits in the top row after the arrow keys and the right Shift takes its old place. */
    boolean backspaceTop;
    /** Nightsky: toolbar buttons the player hid (bits of TOP_*); settings and close always stay. */
    int topHidden;
    static final int TOP_HOTKEYS=1,TOP_FN=2,TOP_NUMPAD=4,TOP_ROWS=8,TOP_SCROLL=16,TOP_FULLSCREEN=32,TOP_ALL=63;
    boolean topHidden(int bit){return (topHidden&bit)!=0;}
    int extraPerRow=DEFAULT_EXTRA_PER_ROW;
    boolean extraAtTop;
    boolean hotkeyLabels=true;
    boolean holdModifiers;
    /** Nightsky: the trackpad stream stats' style: 0 Statistics, 1 Compact, 2 Micro. */
    int padMode;
    /** Nightsky: hide the frame time line and graph in the trackpad's Statistics. */
    boolean padHideFrameTime;
    int twoFingerSpeed=100;
    boolean haptics;
    /** The player has chosen Vibrate on input; until then a phone's panel vibrates by default. */
    boolean hapticsChosen;
    int hapticIntensity=50;
    boolean sounds;
    int soundVolume=50;
    ThorBindings(){
        int[] codes={KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_TAB,KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_Q,KeyEvent.KEYCODE_W,KeyEvent.KEYCODE_E,
                KeyEvent.KEYCODE_A,KeyEvent.KEYCODE_S,KeyEvent.KEYCODE_D,
                KeyEvent.KEYCODE_SHIFT_LEFT,KeyEvent.KEYCODE_SPACE,KeyEvent.KEYCODE_CTRL_LEFT};
        for(int i=0;i<codes.length;i++)hotkeys[i]=ThorInputAction.key(ThorInputAction.keyName(codes[i]),codes[i]);
        hotkeys[12]=ThorInputAction.mouse("LMB",1);hotkeys[13]=ThorInputAction.mouse("RMB",3);hotkeys[14]=ThorInputAction.mouse("MMB",2);
        profiles.put(profile,hotkeys);
        profileImages.put(profile,true);
    }
    boolean imagesVisible(){return profileImages.getOrDefault(profile,true);}
    void imagesVisible(boolean visible){profileImages.put(profile,visible);}
    void imageLabels(boolean show){for(int i=0;i<15;i++)if(hotkeys[i].visual.mode!=ThorHotkeyVisual.Mode.NONE)hotkeys[i]=hotkeys[i].withVisual(hotkeys[i].visual.labels(show));}
    void imageFit(ThorHotkeyVisual.Fit fit){for(int i=0;i<15;i++)if(hotkeys[i].visual.mode!=ThorHotkeyVisual.Mode.NONE)hotkeys[i]=hotkeys[i].withVisual(hotkeys[i].visual.fit(fit));}
    static String cleanName(String name){return name==null?"":name.replaceAll("[\\p{Cntrl}]"," ").trim();}
    boolean validNewName(String name){name=cleanName(name);if(name.isEmpty()||name.length()>24)return false;for(String n:profiles.keySet())if(n.equalsIgnoreCase(name))return false;return true;}
    boolean create(String name,boolean duplicate){
        name=cleanName(name);if(profiles.size()>=20||!validNewName(name))return false;
        ThorInputAction[] keys=duplicate?hotkeys.clone():new ThorBindings().hotkeys;
        profileImages.put(name,duplicate?imagesVisible():true);profiles.put(name,keys);profile=name;hotkeys=keys;return true;
    }
    boolean select(String name){ThorInputAction[] keys=profiles.get(name);if(keys==null)return false;profile=name;hotkeys=keys;return true;}
    boolean rename(String name){
        name=cleanName(name);if(name.equals(profile))return true;if(name.isEmpty()||name.length()>24)return false;
        for(String old:profiles.keySet())if(!old.equals(profile)&&old.equalsIgnoreCase(name))return false;
        LinkedHashMap<String,ThorInputAction[]> replacement=new LinkedHashMap<>();for(String old:profiles.keySet())replacement.put(old.equals(profile)?name:old,profiles.get(old));
        boolean images=imagesVisible();profileImages.remove(profile);profileImages.put(name,images);profiles.clear();profiles.putAll(replacement);profile=name;return true;
    }
    boolean delete(){if(profiles.size()==1)return false;profiles.remove(profile);profileImages.remove(profile);return select(profiles.keySet().iterator().next());}
    static ThorBindings load(Context c){
        ThorBindings result=new ThorBindings();
        try{
            JSONObject o=new JSONObject(PreferenceManager.getDefaultSharedPreferences(c).getString(PREF,"{}"));
            JSONArray bottom=o.optJSONArray("bottomButtons");if(bottom!=null)for(int i=0;i<3;i++)result.bottomButtons[i]=bottomAction(bottom.optJSONObject(i),result.bottomButtons[i]);
            JSONArray extra=o.optJSONArray("extraBottomButtons");if(extra!=null)for(int i=0;i<Math.min(10,extra.length());i++)result.extraBottomButtons.add(bottomAction(extra.optJSONObject(i),ThorInputAction.simple(ThorInputAction.Kind.NONE)));
            JSONArray a=o.optJSONArray("hotkeys");if(a!=null)for(int i=0;i<15;i++)result.hotkeys[i]=ThorInputAction.fromJson(a.optJSONObject(i),result.hotkeys[i]);
            result.left=ThorInputAction.fromJson(o.optJSONObject("left"),result.left);
            result.right=ThorInputAction.fromJson(o.optJSONObject("right"),result.right);
            result.screenPad=o.optBoolean("screenPad",false);result.performance=o.optBoolean("performance",false);result.padStats=o.optBoolean("padStats",false);result.padMode=Math.max(0,Math.min(2,o.optInt("padMode",0)));result.padHideFrameTime=o.optBoolean("padHideFrameTime",false);result.remoteKeyboardTop=o.optBoolean("remoteKeyboardTop",false);result.scrollMomentum=o.optBoolean("scrollMomentum",false);result.twoFingerSpeed=Math.max(25,Math.min(300,o.optInt("twoFingerSpeed",100)));
            result.extraPerRow=Math.max(DEFAULT_EXTRA_PER_ROW,Math.min(MAX_EXTRA_PER_ROW,o.optInt("extraPerRow",DEFAULT_EXTRA_PER_ROW)));
            result.extraAtTop=o.optBoolean("extraAtTop",false);result.hotkeyLabels=o.optBoolean("hotkeyLabels",true);
            result.holdModifiers=o.optBoolean("holdModifiers",false);
            result.holdHideToQuit=o.optBoolean("holdHideToQuit",false);
            result.padScroll=o.optBoolean("padScroll",false);result.scrollHaptics=o.optBoolean("scrollHaptics",true);result.scrollPadWidth=Math.max(SCROLL_PAD_WIDTH_MIN,Math.min(SCROLL_PAD_WIDTH_MAX,o.optInt("scrollPadWidth",100)));result.backspaceTop=o.optBoolean("backspaceTop",false);result.topHidden=o.optInt("topHidden",0)&TOP_ALL;
            result.bottomVisible=o.optBoolean("bottomVisible",true);result.batteryNumber=o.optBoolean("batteryNumber",false);
            result.batteryColors=o.optBoolean("batteryColors",false);
            result.visible=o.optBoolean("visible",false);result.scrollLeft=o.optBoolean("scrollLeft",false);result.clock24=o.optBoolean("clock24",false);
            result.haptics=o.optBoolean("haptics",false);result.hapticsChosen=o.has("haptics");result.hapticIntensity=Math.max(0,Math.min(100,o.optInt("hapticIntensity",50)));
            result.sounds=o.optBoolean("sounds",false);result.soundVolume=Math.max(0,Math.min(100,o.optInt("soundVolume",50)));
            JSONArray profiles=o.optJSONArray("profiles");
            if(profiles!=null&&profiles.length()>0){
                result.profiles.clear();result.profileImages.clear();
                for(int n=0;n<Math.min(20,profiles.length());n++){
                    JSONObject p=profiles.optJSONObject(n);if(p==null)continue;String name=cleanName(p.optString("name"));
                    if(!result.validNewName(name))continue;
                    ThorInputAction[] keys=new ThorBindings().hotkeys;JSONArray entries=p.optJSONArray("hotkeys");
                    if(entries!=null)for(int i=0;i<15;i++)keys[i]=ThorInputAction.fromJson(entries.optJSONObject(i),keys[i]);
                    result.profiles.put(name,keys);
                    result.profileImages.put(name,p.optBoolean("showImages",true));
                }
                if(result.profiles.isEmpty())result.profiles.put("Default",result.hotkeys);
                if(!result.select(o.optString("profile")))result.select(result.profiles.keySet().iterator().next());
            }
        }catch(JSONException|ClassCastException ignored){}
        return result;
    }
    private static ThorInputAction bottomAction(JSONObject object,ThorInputAction fallback){
        ThorInputAction action=ThorInputAction.fromJson(object,fallback);
        if(action.kind==ThorInputAction.Kind.KEYBOARD||action.kind==ThorInputAction.Kind.HOTKEYS)return fallback;
        return action.withVisual(ThorHotkeyVisual.NONE);
    }
    void save(Context c){
        try{
            JSONObject o=new JSONObject();JSONArray a=new JSONArray();for(ThorInputAction action:hotkeys)a.put(action.toJson());
            o.put("screenPad",screenPad);o.put("performance",performance);o.put("padStats",padStats);o.put("padMode",padMode);o.put("padHideFrameTime",padHideFrameTime);o.put("remoteKeyboardTop",remoteKeyboardTop);o.put("scrollMomentum",scrollMomentum);o.put("twoFingerSpeed",twoFingerSpeed);
            JSONArray bottom=new JSONArray();for(ThorInputAction action:bottomButtons)bottom.put(action.withVisual(ThorHotkeyVisual.NONE).toJson());o.put("bottomButtons",bottom);
            JSONArray extra=new JSONArray();for(int i=0;i<Math.min(10,extraBottomButtons.size());i++)extra.put(extraBottomButtons.get(i).withVisual(ThorHotkeyVisual.NONE).toJson());o.put("extraBottomButtons",extra);
            o.put("extraPerRow",extraPerRow);o.put("extraAtTop",extraAtTop);o.put("hotkeyLabels",hotkeyLabels);
            o.put("holdHideToQuit",holdHideToQuit);o.put("padScroll",padScroll);o.put("scrollHaptics",scrollHaptics);o.put("scrollPadWidth",Math.max(SCROLL_PAD_WIDTH_MIN,Math.min(SCROLL_PAD_WIDTH_MAX,scrollPadWidth)));o.put("backspaceTop",backspaceTop);o.put("topHidden",topHidden&TOP_ALL);
            o.put("holdModifiers",holdModifiers);o.put("bottomVisible",bottomVisible);o.put("batteryNumber",batteryNumber);o.put("batteryColors",batteryColors);
            o.put("hotkeys",a);o.put("left",left.toJson());o.put("right",right.toJson());o.put("visible",visible);o.put("scrollLeft",scrollLeft);o.put("clock24",clock24);
            if(hapticsChosen||haptics)o.put("haptics",haptics);o.put("hapticIntensity",Math.max(0,Math.min(100,hapticIntensity)));
            o.put("sounds",sounds);o.put("soundVolume",Math.max(0,Math.min(100,soundVolume)));
            JSONArray all=new JSONArray();for(String name:profiles.keySet()){
                JSONObject p=new JSONObject();p.put("name",name);p.put("showImages",profileImages.getOrDefault(name,true));JSONArray keys=new JSONArray();for(ThorInputAction action:profiles.get(name))keys.put(action.toJson());p.put("hotkeys",keys);all.put(p);
            }o.put("profiles",all);o.put("profile",profile);
            PreferenceManager.getDefaultSharedPreferences(c).edit().putString(PREF,o.toString()).apply();
        }catch(JSONException impossible){throw new IllegalStateException(impossible);}
    }
}
