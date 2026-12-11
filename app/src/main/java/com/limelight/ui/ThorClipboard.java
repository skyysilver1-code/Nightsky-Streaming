package com.limelight.ui;
import android.content.Context;
import android.content.ClipboardManager;
import android.content.ClipData;
import java.util.ArrayList;
import java.util.List;
/**
 * Explicit user reads only. Nightsky keeps a short list of texts copied on this device while the app runs (memory only,
 * never written to disk) so the bottom-screen clipboard can show them, paste one, remove one or clear them all.
 */
final class ThorClipboard {
 static final int MAX_ITEMS=20;
 private static final List<String> HISTORY=new ArrayList<>();
 private static String dismissed;
 static String text(Context context){
  try { ClipboardManager manager=(ClipboardManager)context.getSystemService(Context.CLIPBOARD_SERVICE);
   ClipData clip=manager==null?null:manager.getPrimaryClip();
   if(clip==null||clip.getItemCount()==0)return "";
   CharSequence text=clip.getItemAt(0).getText();return text==null?"":limit(text.toString(),16384);
  } catch(RuntimeException unavailable){return "";}
 }
 static String limit(String text,int count){int end=text.offsetByCodePoints(0,Math.min(count,text.codePointCount(0,text.length())));return text.substring(0,end);}
 /** Newest first. A repeated text moves to the top instead of being listed twice. */
 static synchronized void remember(String text){
  if(text==null||text.trim().isEmpty())return;
  if(text.equals(dismissed))return;
  dismissed=null;
  HISTORY.remove(text);HISTORY.add(0,text);
  while(HISTORY.size()>MAX_ITEMS)HISTORY.remove(HISTORY.size()-1);
 }
 /** Adds whatever is on this device's clipboard right now, then returns the list, newest first. */
 static synchronized List<String> items(Context context){remember(text(context));return new ArrayList<>(HISTORY);}
 static synchronized String latest(Context context){List<String> all=items(context);return all.isEmpty()?"":all.get(0);}
 /** A removed text stays gone even while it is still on the device clipboard; a new copy brings it back. */
 static synchronized void remove(String text){HISTORY.remove(text);dismissed=text;}
 static synchronized void clear(Context context){HISTORY.clear();String now=text(context);dismissed=now.isEmpty()?null:now;}
 static synchronized void reset(){HISTORY.clear();dismissed=null;}
 /** One line for a list row. */
 static String preview(String text,int max){String line=text.replaceAll("\\s+"," ").trim();return line.length()>max?line.substring(0,max)+"…":line;}
}
