package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.widget.CheckBox;

/** A trailing switch with CompoundButton semantics and no animated or timed work. */
final class ThorToggle extends CheckBox {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    ThorToggle(Context c){
        super(c);setButtonDrawable((android.graphics.drawable.Drawable)null);
        setBackground(null);setTextColor(ThorTheme.text(getContext()));setTextSize(14);
        setGravity(Gravity.CENTER_VERTICAL);setMinHeight(dp(50));
        setPadding(dp(2),dp(8),dp(56),dp(8));setSoundEffectsEnabled(false);setHapticFeedbackEnabled(false);
    }
    // With no framework button/background drawable, CompoundButton does not always
    // dirty the hardware display list when checked state changes. Our custom art must.
    @Override public void setChecked(boolean checked){super.setChecked(checked);invalidate();}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float right=getWidth()-dp(2),left=right-dp(36),mid=getHeight()/2f;
        paint.setStyle(Paint.Style.FILL);paint.setColor(isChecked()?ThorTheme.accent(getContext()):ThorTheme.line(getContext()));
        c.drawRoundRect(new RectF(left,mid-dp(10),right,mid+dp(10)),dp(10),dp(10),paint);
        paint.setColor(isEnabled()?0xffeeeeee:ThorTheme.text(getContext()));
        c.drawCircle(isChecked()?right-dp(10):left+dp(10),mid,dp(7),paint);
    }
}
