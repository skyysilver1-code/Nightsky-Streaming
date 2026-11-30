package com.limelight.ui;

import android.content.Context;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.Predicate;

/** Small local text keyboard: no system IME or extra window is needed on the second display. */
final class ThorNameEditor extends LinearLayout {
    private final ThorUiFeedback uiFeedback;
    private String value;
    private boolean upper=true;
    private final LinearLayout keys;
    private final TextView display,error;
    ThorNameEditor(Context c,String title,String initial,Predicate<String> commit,Runnable cancel){
        this(c,title,initial,commit,cancel,cancel);
    }
    ThorNameEditor(Context c,String title,String initial,Predicate<String> commit,Runnable cancel,Runnable close){
        super(c);uiFeedback=new ThorUiFeedback(c);setOrientation(VERTICAL);setBackground(ThorTheme.backdrop(getContext()));value=initial;
        addView(new ThorEditorHeader(c,title,cancel,close,uiFeedback),new LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(c);LinearLayout content=ThorStyle.settingsFields(c);scroll.addView(content);addView(scroll,new LayoutParams(-1,0,1));
        display=text(value,20);display.setContentDescription("Profile name");display.setPadding(dp(6),dp(8),dp(6),dp(8));content.addView(display);
        error=text("Up to 24 characters. Names must be unique.",13);error.setTextColor(ThorTheme.text(getContext()));content.addView(error);
        content.addView(button("Clear name",()->{value="";refresh();}),new LayoutParams(-1,dp(40)));
        keys=new LinearLayout(c);keys.setOrientation(VERTICAL);content.addView(keys);buildKeys();
        LinearLayout footer=ThorStyle.settingsFooter(c);
        footer.addView(button("Cancel",cancel),weight());
        Button save=button("Save profile",()->{
            if(!commit.test(value)){error.setText("Enter a unique name (1–24 characters). Maximum 20 profiles.");error.setTextColor(0xffe0836b);}
        });
        ThorStyle.primaryAction(save);
        footer.addView(save,weight());
        addView(footer,new LayoutParams(-1,dp(ThorStyle.SETTINGS_FOOTER_HEIGHT_DP)));
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LayoutParams weight(){LayoutParams p=new LayoutParams(0,-1,1);p.setMargins(dp(2),dp(2),dp(2),dp(2));return p;}
    private TextView text(String s,int size){TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);t.setTextColor(ThorTheme.text(getContext()));return t;}
    private Button button(String label,Runnable run){Button b=new Button(getContext());b.setText(label);b.setContentDescription(label);b.setTextColor(ThorTheme.text(getContext()));b.setAllCaps(false);b.setTextSize(14);b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(0,0,0,0);b.setStateListAnimator(null);b.setBackgroundTintList(null);ThorStyle.button(b,false);uiFeedback.click(b,run);return b;}
    private void refresh(){display.setText(value);}
    private void buildKeys(){
        keys.removeAllViews();for(String chars:new String[]{"1234567890",upper?"QWERTYUIOP":"qwertyuiop",upper?"ASDFGHJKL":"asdfghjkl",upper?"ZXCVBNM":"zxcvbnm","-_./+"}){
            LinearLayout row=new LinearLayout(getContext());for(char ch:chars.toCharArray())row.addView(button(String.valueOf(ch),()->{if(value.length()<24)value+=ch;refresh();}),weight());keys.addView(row,new LayoutParams(-1,dp(42)));
        }
        LinearLayout row=new LinearLayout(getContext());row.addView(button("Aa",()->{upper=!upper;buildKeys();}),weight());row.addView(button("Space",()->{if(value.length()<24)value+=" ";refresh();}),weight());row.addView(button("⌫",()->{if(!value.isEmpty())value=value.substring(0,value.offsetByCodePoints(value.length(),-1));refresh();}),weight());keys.addView(row,new LayoutParams(-1,dp(42)));
    }
}
