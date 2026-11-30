package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.widget.Button;

/** A small visual-only legend drop. The legend moves independently of the button’s hit area. */
class ThorKeyButton extends Button {
    private int horizontalInset;
    private int verticalInset;

    ThorKeyButton(Context c){super(c);}

    // Keep the visual gutter inside the button so it still receives touches there.
    void setKeycapInsets(int horizontal, int vertical) {
        Drawable keycap = getBackground();
        horizontalInset = horizontal;
        verticalInset = vertical;
        setBackground(keycap);
    }

    @Override public void setBackground(Drawable background) {
        if (background != null && (horizontalInset != 0 || verticalInset != 0)) {
            background = new InsetDrawable(background, horizontalInset, verticalInset, horizontalInset, verticalInset);
        }
        super.setBackground(background);
    }
    @Override protected void onDraw(Canvas canvas){int save=canvas.save();if(isPressed())canvas.translate(0,Math.max(1,Math.round(getResources().getDisplayMetrics().density)));drawLegend(canvas);canvas.restoreToCount(save);}
    protected void drawLegend(Canvas canvas){super.onDraw(canvas);}
}
