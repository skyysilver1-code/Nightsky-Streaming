package com.limelight.ui;

import android.view.KeyEvent;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.LinkedHashSet;

/** A validated bottom-screen input or stream menu binding. */
final class ThorInputAction {
    enum Kind { NONE, KEY, MOUSE, WHEEL, KEYBOARD, HOTKEYS, SCREEN_TAP, GAMEPAD, STREAM_MENU }
    final Kind kind;
    final String label;
    final int[] keys;
    final int value;
    final boolean hold;
    final ThorHotkeyVisual visual;
    final ThorScreenPoint point;
    final StreamMenu.Item streamItem;

    ThorInputAction(Kind kind, String label, int[] keys, int value, boolean hold) {
        this(kind,label,keys,value,hold,ThorHotkeyVisual.NONE);
    }
    ThorInputAction(Kind kind,String label,int[] keys,int value,boolean hold,ThorHotkeyVisual visual){
        this(kind,label,keys,value,hold,visual,null);
    }
    ThorInputAction(Kind kind,String label,int[] keys,int value,boolean hold,ThorHotkeyVisual visual,ThorScreenPoint point){
        this(kind, label, keys, value, hold, visual, point, null);
    }
    ThorInputAction(Kind kind, String label, int[] keys, int value, boolean hold, ThorHotkeyVisual visual,
                    ThorScreenPoint point, StreamMenu.Item streamItem) {
        this.kind = kind;
        this.streamItem = streamItem;
        String clean = label == null ? "" : label.replaceAll("[\\p{Cntrl}]", " ").trim();
        this.label = ThorClipboard.limit(clean,24);
        this.keys = keys == null ? new int[0] : keys.clone();
        this.value = value;
        this.hold = hold;
        this.visual=visual;
        this.point=point;
    }
    ThorInputAction withVisual(ThorHotkeyVisual v){return new ThorInputAction(kind,label,keys,value,hold,v,point,streamItem);}
    static ThorInputAction key(String label, int code) { return new ThorInputAction(Kind.KEY, label, new int[]{code}, 0, true); }
    static ThorInputAction mouse(String label, int button) { return new ThorInputAction(Kind.MOUSE, label, null, button, true); }
    static ThorInputAction simple(Kind kind) { return new ThorInputAction(kind, "", null, 0, false); }
    static final int[] KEY_CODES;
    static {
        ArrayList<Integer> codes = new ArrayList<>();
        for (int c = KeyEvent.KEYCODE_A; c <= KeyEvent.KEYCODE_Z; c++) codes.add(c);
        for (int c = KeyEvent.KEYCODE_0; c <= KeyEvent.KEYCODE_9; c++) codes.add(c);
        for (int c = KeyEvent.KEYCODE_F1; c <= KeyEvent.KEYCODE_F12; c++) codes.add(c);
        for (int c : new int[]{KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_TAB,KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_SPACE,KeyEvent.KEYCODE_DEL,KeyEvent.KEYCODE_FORWARD_DEL,
                KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_INSERT,KeyEvent.KEYCODE_MOVE_HOME,KeyEvent.KEYCODE_MOVE_END,
                KeyEvent.KEYCODE_PAGE_UP,KeyEvent.KEYCODE_PAGE_DOWN,KeyEvent.KEYCODE_SYSRQ,
                KeyEvent.KEYCODE_BREAK,KeyEvent.KEYCODE_SCROLL_LOCK,KeyEvent.KEYCODE_NUM_LOCK,KeyEvent.KEYCODE_CAPS_LOCK,
                KeyEvent.KEYCODE_MINUS,KeyEvent.KEYCODE_EQUALS,KeyEvent.KEYCODE_LEFT_BRACKET,KeyEvent.KEYCODE_RIGHT_BRACKET,
                KeyEvent.KEYCODE_BACKSLASH,KeyEvent.KEYCODE_SEMICOLON,KeyEvent.KEYCODE_APOSTROPHE,
                KeyEvent.KEYCODE_COMMA,KeyEvent.KEYCODE_PERIOD,KeyEvent.KEYCODE_SLASH,KeyEvent.KEYCODE_GRAVE,
                KeyEvent.KEYCODE_SHIFT_LEFT,KeyEvent.KEYCODE_CTRL_LEFT,KeyEvent.KEYCODE_ALT_LEFT,KeyEvent.KEYCODE_META_LEFT}) codes.add(c);
        for (int c = KeyEvent.KEYCODE_NUMPAD_0; c <= KeyEvent.KEYCODE_NUMPAD_EQUALS; c++) codes.add(c);
        KEY_CODES = new int[codes.size()]; for (int i=0;i<codes.size();i++) KEY_CODES[i]=codes.get(i);
    }
    static boolean validKey(int code) { for (int c:KEY_CODES) if(c==code) return true; return false; }
    static String keyName(int code) {
        if(code>=KeyEvent.KEYCODE_A&&code<=KeyEvent.KEYCODE_Z)return String.valueOf((char)('A'+code-KeyEvent.KEYCODE_A));
        if(code>=KeyEvent.KEYCODE_0&&code<=KeyEvent.KEYCODE_9)return String.valueOf((char)('0'+code-KeyEvent.KEYCODE_0));
        if(code>=KeyEvent.KEYCODE_F1&&code<=KeyEvent.KEYCODE_F12)return "F"+(code-KeyEvent.KEYCODE_F1+1);
        if(code>=KeyEvent.KEYCODE_NUMPAD_0&&code<=KeyEvent.KEYCODE_NUMPAD_9)return "Num "+(code-KeyEvent.KEYCODE_NUMPAD_0);
        switch(code) {
            case KeyEvent.KEYCODE_TAB:return "Tab";
            case KeyEvent.KEYCODE_ENTER:return "Enter";
            case KeyEvent.KEYCODE_SPACE:return "Space";
            case KeyEvent.KEYCODE_SHIFT_LEFT:return "Shift";
            case KeyEvent.KEYCODE_CTRL_LEFT:return "Ctrl";
            case KeyEvent.KEYCODE_ALT_LEFT:return "Alt";
            case KeyEvent.KEYCODE_META_LEFT:return "Win";
            case KeyEvent.KEYCODE_ESCAPE:return "Esc";
            case KeyEvent.KEYCODE_DEL:return "Backspace";
            case KeyEvent.KEYCODE_FORWARD_DEL:return "Delete";
            case KeyEvent.KEYCODE_MOVE_HOME:return "Home";
            case KeyEvent.KEYCODE_MOVE_END:return "End";
            case KeyEvent.KEYCODE_DPAD_UP:return "↑";
            case KeyEvent.KEYCODE_DPAD_DOWN:return "↓";
            case KeyEvent.KEYCODE_DPAD_LEFT:return "←";
            case KeyEvent.KEYCODE_DPAD_RIGHT:return "→";
            case KeyEvent.KEYCODE_INSERT:return "Insert";
            case KeyEvent.KEYCODE_PAGE_UP:return "Page Up";
            case KeyEvent.KEYCODE_PAGE_DOWN:return "Page Down";
            case KeyEvent.KEYCODE_SYSRQ:return "PrtSc";
            case KeyEvent.KEYCODE_BREAK:return "Pause";
            case KeyEvent.KEYCODE_SCROLL_LOCK:return "Scroll Lock";
            case KeyEvent.KEYCODE_NUM_LOCK:return "Num Lock";
            case KeyEvent.KEYCODE_CAPS_LOCK:return "Caps Lock";
            case KeyEvent.KEYCODE_MINUS:return "-";
            case KeyEvent.KEYCODE_EQUALS:return "=";
            case KeyEvent.KEYCODE_LEFT_BRACKET:return "[";
            case KeyEvent.KEYCODE_RIGHT_BRACKET:return "]";
            case KeyEvent.KEYCODE_BACKSLASH:return "\\";
            case KeyEvent.KEYCODE_SEMICOLON:return ";";
            case KeyEvent.KEYCODE_APOSTROPHE:return "'";
            case KeyEvent.KEYCODE_COMMA:return ",";
            case KeyEvent.KEYCODE_PERIOD:return ".";
            case KeyEvent.KEYCODE_SLASH:return "/";
            case KeyEvent.KEYCODE_GRAVE:return "`";
            case KeyEvent.KEYCODE_NUMPAD_DIVIDE:return "Num /";
            case KeyEvent.KEYCODE_NUMPAD_MULTIPLY:return "Num *";
            case KeyEvent.KEYCODE_NUMPAD_SUBTRACT:return "Num -";
            case KeyEvent.KEYCODE_NUMPAD_ADD:return "Num +";
            case KeyEvent.KEYCODE_NUMPAD_DOT:return "Num .";
            case KeyEvent.KEYCODE_NUMPAD_COMMA:return "Num ,";
            case KeyEvent.KEYCODE_NUMPAD_ENTER:return "Num Enter";
            case KeyEvent.KEYCODE_NUMPAD_EQUALS:return "Num =";
            default:return KeyEvent.keyCodeToString(code).replace("KEYCODE_", "").replace('_',' ');
        }
    }
    String description() {
        switch(kind) {
            case STREAM_MENU:
                if (streamItem == null) return "Stream menu";
                String title = streamItem.name().replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
                return Character.toUpperCase(title.charAt(0)) + title.substring(1);
            case GAMEPAD:return "Gamepad: "+com.limelight.binding.input.ThorGamepad.name(value);
            case SCREEN_TAP:return point==null?"Screen tap · choose target":String.format(java.util.Locale.ROOT,"Screen tap · %.1f%%, %.1f%%",point.x*100,point.y*100);
            case KEY:
                StringBuilder b=new StringBuilder(); for(int code:keys){if(b.length()>0)b.append(" + ");b.append(keyName(code));}return b.toString();
            case MOUSE:return new String[]{"", "Left click", "Middle click", "Right click", "Mouse back", "Mouse forward"}[Math.max(0,Math.min(5,value))];
            case WHEEL:return value>0?"Wheel up":"Wheel down";
            case KEYBOARD:return "Toggle keyboard";
            case HOTKEYS:return "Toggle hotkeys";
            default:return "Disabled";
        }
    }
    String displayLabel(int slot) { return !label.isEmpty()?label:kind==Kind.NONE?"+ "+(slot+1):description(); }
    JSONObject toJson() throws JSONException {
        JSONObject o=new JSONObject();o.put("kind",kind.name());o.put("label",label);o.put("value",value);o.put("hold",hold);
        JSONArray a=new JSONArray();for(int key:keys)a.put(key);o.put("keys",a);o.put("visual",visual.toJson());if(point!=null)o.put("point",point.toJson());
        if (streamItem != null) o.put("streamItem", streamItem.name());
        return o;
    }
    static ThorInputAction fromJson(JSONObject o,ThorInputAction fallback) {
        if(o==null)return fallback;
        try {
            Kind kind=Kind.valueOf(o.getString("kind"));int value=o.optInt("value");
            JSONArray a=o.optJSONArray("keys");LinkedHashSet<Integer> codes=new LinkedHashSet<>();
            if(a!=null){if(a.length()>5)return fallback;for(int i=0;i<a.length();i++){int key=a.getInt(i);if(!validKey(key))return fallback;codes.add(key);}}
            if(kind==Kind.GAMEPAD&&!com.limelight.binding.input.ThorGamepad.valid(value))return fallback;
            if(kind==Kind.KEY&&codes.isEmpty()||kind==Kind.MOUSE&&(value<1||value>5)||kind==Kind.WHEEL&&Math.abs(value)!=120)return fallback;
            int[] keys=new int[codes.size()];int i=0;for(int key:codes)keys[i++]=key;
            ThorScreenPoint point=ThorScreenPoint.fromJson(o.optJSONObject("point"));if(kind==Kind.SCREEN_TAP&&point==null)return fallback;
            StreamMenu.Item item = kind == Kind.STREAM_MENU ? StreamMenu.Item.valueOf(o.getString("streamItem")) : null;
            return new ThorInputAction(kind,o.optString("label",""),keys,value,kind!=Kind.SCREEN_TAP&&o.optBoolean("hold",true),ThorHotkeyVisual.fromJson(o.optJSONObject("visual")),point,item);
        }catch(JSONException|IllegalArgumentException ex){return fallback;}
    }
}
