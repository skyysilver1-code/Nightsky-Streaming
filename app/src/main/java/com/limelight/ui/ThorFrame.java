package com.limelight.ui;

import android.graphics.Bitmap;
import android.graphics.RectF;

/** One bounded copy of the displayed video. Crop coordinates refer to the whole source surface. */
public final class ThorFrame {
    public final Bitmap bitmap;
    public final RectF region;
    public final int sourceWidth,sourceHeight;
    public ThorFrame(Bitmap bitmap,RectF region,int width,int height){this.bitmap=bitmap;this.region=new RectF(region);sourceWidth=width;sourceHeight=height;}
}
