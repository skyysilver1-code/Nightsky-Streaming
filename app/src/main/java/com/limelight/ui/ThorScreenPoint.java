package com.limelight.ui;

import org.json.JSONObject;
import org.json.JSONException;

/** Normalized position on the copied video surface, with aspect-ratio drift detection. */
public final class ThorScreenPoint {
    public final float x,y,aspect;
    public ThorScreenPoint(float x,float y,float aspect){this.x=x;this.y=y;this.aspect=aspect;}
    public boolean valid(){return Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(aspect)&&x>=0&&x<=1&&y>=0&&y<=1&&aspect>0&&aspect<=100;}
    JSONObject toJson() throws JSONException {JSONObject o=new JSONObject();o.put("x",x);o.put("y",y);o.put("aspect",aspect);return o;}
    static ThorScreenPoint fromJson(JSONObject o){if(o==null)return null;ThorScreenPoint p=new ThorScreenPoint((float)o.optDouble("x",-1),(float)o.optDouble("y",-1),(float)o.optDouble("aspect",0));return p.valid()?p:null;}
}
