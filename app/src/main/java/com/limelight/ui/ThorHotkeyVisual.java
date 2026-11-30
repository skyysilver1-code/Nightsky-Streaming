package com.limelight.ui;

import android.graphics.RectF;
import org.json.JSONObject;
import org.json.JSONException;

/** A private thumbnail, or a normalized live region plus a private fallback thumbnail. */
final class ThorHotkeyVisual {
    enum Mode { NONE, SNAPSHOT, LIVE, FILE }
    enum Fit { FIT, FILL, STRETCH }
    static final ThorHotkeyVisual NONE=new ThorHotkeyVisual(Mode.NONE,"",new RectF(0,0,1,1),0,true);
    final Mode mode;final String image;final float left,top,right,bottom,aspect;final boolean showLabel;
    final Fit fit;
    ThorHotkeyVisual(Mode mode,String image,RectF area,float aspect,boolean showLabel){this(mode,image,area,aspect,showLabel,Fit.FIT);}
    ThorHotkeyVisual(Mode mode,String image,RectF area,float aspect,boolean showLabel,Fit fit){this.mode=mode;this.image=image;left=area.left;top=area.top;right=area.right;bottom=area.bottom;this.aspect=aspect;this.showLabel=showLabel;this.fit=fit;}
    RectF region(){return new RectF(left,top,right,bottom);}
    ThorHotkeyVisual labels(boolean show){return new ThorHotkeyVisual(mode,image,region(),aspect,show,fit);}
    ThorHotkeyVisual fit(Fit value){return new ThorHotkeyVisual(mode,image,region(),aspect,showLabel,value);}
    JSONObject toJson() throws JSONException {JSONObject o=new JSONObject();o.put("mode",mode.name());o.put("image",image);o.put("left",left);o.put("top",top);o.put("right",right);o.put("bottom",bottom);o.put("aspect",aspect);o.put("showLabel",showLabel);o.put("fit",fit.name());return o;}
    static ThorHotkeyVisual fromJson(JSONObject o){
        if(o==null)return NONE;
        try{
            Mode mode=Mode.valueOf(o.getString("mode"));if(mode==Mode.NONE)return NONE;
            String image=o.optString("image");if(!image.matches("[a-f0-9]{64}\\.png"))return NONE;
            float l=(float)o.optDouble("left",0),t=(float)o.optDouble("top",0),r=(float)o.optDouble("right",1),b=(float)o.optDouble("bottom",1),a=(float)o.optDouble("aspect",0);
            if(!Float.isFinite(l)||!Float.isFinite(t)||!Float.isFinite(r)||!Float.isFinite(b)||!Float.isFinite(a)||l<0||t<0||r>1||b>1||r-l<.0001f||b-t<.0001f||a<0||a>100)return NONE;
            Fit fit;try{fit=Fit.valueOf(o.optString("fit","FIT"));}catch(IllegalArgumentException invalid){fit=Fit.FIT;}
            return new ThorHotkeyVisual(mode,image,new RectF(l,t,r,b),a,o.optBoolean("showLabel",false),fit);
        }catch(JSONException|IllegalArgumentException invalid){return NONE;}
    }
}
