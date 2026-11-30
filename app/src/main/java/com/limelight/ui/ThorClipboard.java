package com.limelight.ui;
import android.content.Context;
import android.content.ClipboardManager;
import android.content.ClipData;
/** Explicit user reads only; never stores clipboard history. */
final class ThorClipboard {
 static String text(Context context){
  try { ClipboardManager manager=(ClipboardManager)context.getSystemService(Context.CLIPBOARD_SERVICE);
   ClipData clip=manager==null?null:manager.getPrimaryClip();
   if(clip==null||clip.getItemCount()==0)return "";
   CharSequence text=clip.getItemAt(0).getText();return text==null?"":limit(text.toString(),16384);
  } catch(RuntimeException unavailable){return "";}
 }
 static String limit(String text,int count){int end=text.offsetByCodePoints(0,Math.min(count,text.codePointCount(0,text.length())));return text.substring(0,end);}
}
