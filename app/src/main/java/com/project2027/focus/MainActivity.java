package com.project2027.focus;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.*;
import android.util.Base64;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.*;
import java.io.ByteArrayOutputStream;
import org.json.*;
public class MainActivity extends Activity {
 private WebView web;
 @Override public void onCreate(Bundle state) {
 super.onCreate(state);
 FrameLayout root=new FrameLayout(this);
 root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
 web=new WebView(this);
 web.getSettings().setJavaScriptEnabled(true);
 web.getSettings().setDomStorageEnabled(true);
 web.getSettings().setAllowContentAccess(false);
 web.getSettings().setAllowFileAccess(false);
 web.getSettings().setAllowFileAccessFromFileURLs(false);
 web.getSettings().setAllowUniversalAccessFromFileURLs(false);
 web.addJavascriptInterface(new Bridge(),"Native");
 web.setWebChromeClient(new WebChromeClient());
 web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return true;}});
 root.addView(web,new FrameLayout.LayoutParams(-1,-1));setContentView(root);web.loadUrl("file:///android_asset/index.html");
 }
 private void launch(Intent i){try{startActivity(i);}catch(Exception e){Toast.makeText(this,"No supported app available",Toast.LENGTH_SHORT).show();}}
 private class Bridge {
 @JavascriptInterface public void openLink(String link){runOnUiThread(()->{Uri u=Uri.parse(link);if("https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null)launch(new Intent(Intent.ACTION_VIEW,u));});}
 @JavascriptInterface public void requestCalendar(){runOnUiThread(()->{if(checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR},103);else web.evaluateJavascript("window.calendarPermissionResult()",null);});}
 @JavascriptInterface public String calendarDay(String date){
 JSONObject out=new JSONObject();try{boolean granted=checkSelfPermission(android.Manifest.permission.READ_CALENDAR)==PackageManager.PERMISSION_GRANTED;out.put("granted",granted);if(!granted)return out.toString();
 java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);fmt.setLenient(false);Calendar c=Calendar.getInstance();c.setTime(fmt.parse(date));long start=c.getTimeInMillis();c.add(Calendar.DAY_OF_MONTH,1);long end=c.getTimeInMillis();
 Uri.Builder uri=CalendarContract.Instances.CONTENT_URI.buildUpon();ContentUris.appendId(uri,start);ContentUris.appendId(uri,end);
 JSONArray arr=new JSONArray();java.text.SimpleDateFormat clock=new java.text.SimpleDateFormat("HH:mm",Locale.US);
 try(android.database.Cursor cur=getContentResolver().query(uri.build(),new String[]{CalendarContract.Instances.EVENT_ID,CalendarContract.Instances.TITLE,CalendarContract.Instances.BEGIN,CalendarContract.Instances.ALL_DAY},CalendarContract.Instances.VISIBLE+"=1",null,CalendarContract.Instances.BEGIN+" ASC")){
 if(cur!=null)while(cur.moveToNext()){JSONObject e=new JSONObject();e.put("id",cur.getLong(0)+":"+cur.getLong(2));e.put("title",cur.isNull(1)?"Calendar event":cur.getString(1));e.put("time",cur.getInt(3)==1?"":clock.format(new Date(cur.getLong(2))));arr.put(e);}}
 out.put("events",arr);return out.toString();}catch(Exception ex){return "{\"granted\":false}";}}
 @JavascriptInterface public void usageSettings(){runOnUiThread(()->launch(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));}
 @JavascriptInterface public String usage(){
 JSONObject out=new JSONObject();try{
 AppOpsManager ops=(AppOpsManager)getSystemService(APP_OPS_SERVICE);
 boolean granted=ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),getPackageName())==AppOpsManager.MODE_ALLOWED;
 out.put("granted",granted);if(!granted)return out.toString();
 Calendar c=Calendar.getInstance();c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
 long start=c.getTimeInMillis(),end=System.currentTimeMillis();
 UsageStatsManager m=(UsageStatsManager)getSystemService(USAGE_STATS_SERVICE);
 UsageEvents events=m.queryEvents(start,end);UsageEvents.Event e=new UsageEvents.Event();
 Map<String,Long> active=new HashMap<>(),totals=new HashMap<>();Set<String> seen=new HashSet<>();
 while(events.hasNextEvent()){events.getNextEvent(e);String p=e.getPackageName();long time=e.getTimeStamp();int type=e.getEventType();
 if(type==1){active.putIfAbsent(p,time);seen.add(p);}else if(type==2){Long a=active.remove(p);if(a==null&&!seen.contains(p))a=start;seen.add(p);if(a!=null)totals.merge(p,Math.max(0,time-a),Long::sum);}}
 for(Map.Entry<String,Long> a:active.entrySet())totals.merge(a.getKey(),Math.max(0,end-a.getValue()),Long::sum);
 List<Map.Entry<String,Long>> rows=new ArrayList<>(totals.entrySet());rows.sort((a,b)->Long.compare(b.getValue(),a.getValue()));JSONArray arr=new JSONArray();long total=0;
 for(Map.Entry<String,Long> a:rows){long mins=a.getValue()/60000;if(mins==0)continue;String name=a.getKey();try{name=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(name,0)).toString();}catch(Exception ignored){}
 JSONObject j=new JSONObject();j.put("name",name);j.put("minutes",mins);arr.put(j);total+=mins;}
 out.put("total",total);out.put("apps",arr);
 }catch(Exception e){return "{\"granted\":false}";}return out.toString();}
 @JavascriptInterface public void voice(){runOnUiThread(()->{try{Intent i=new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,"Speak your task or note");startActivityForResult(i,102);}catch(Exception e){Toast.makeText(MainActivity.this,"Speech recognition unavailable",Toast.LENGTH_SHORT).show();}});}
 @JavascriptInterface public void chatGPT(){runOnUiThread(()->{Intent i=getPackageManager().getLaunchIntentForPackage("com.openai.chatgpt");if(i!=null)launch(i);else launch(new Intent(Intent.ACTION_VIEW,Uri.parse("https://chatgpt.com/")));});}
 @JavascriptInterface public void copyText(String text){runOnUiThread(()->{android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);c.setPrimaryClip(ClipData.newPlainText("Project 2027 plan",text));Toast.makeText(MainActivity.this,"Plan copied",Toast.LENGTH_SHORT).show();});}
 @JavascriptInterface public void takePhoto(){runOnUiThread(()->{try{startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE),101);}catch(Exception e){Toast.makeText(MainActivity.this,"Camera unavailable",Toast.LENGTH_SHORT).show();}});}
 @JavascriptInterface public void calendar(String title,String date,String time){runOnUiThread(()->{try{java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US);fmt.setLenient(false);Date d=fmt.parse(date+" "+time);long start=d.getTime();Calendar c=Calendar.getInstance();c.setTime(d);c.add(Calendar.MINUTE,30);Intent i=new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI);i.putExtra(CalendarContract.Events.TITLE,title);i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start);i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME,c.getTimeInMillis());i.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY,false);launch(i);}catch(Exception e){Toast.makeText(MainActivity.this,"Invalid date",Toast.LENGTH_SHORT).show();}});}
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==103)web.evaluateJavascript("window.calendarPermissionResult()",null);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==102&&result==RESULT_OK&&data!=null){ArrayList<String> words=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);if(words!=null&&!words.isEmpty())web.evaluateJavascript("window.receiveVoice("+JSONObject.quote(words.get(0))+")",null);return;}if(request==101&&result==RESULT_OK&&data!=null&&data.getExtras()!=null){Object obj=data.getExtras().get("data");if(obj instanceof Bitmap){ByteArrayOutputStream b=new ByteArrayOutputStream();((Bitmap)obj).compress(Bitmap.CompressFormat.JPEG,75,b);String uri="data:image/jpeg;base64,"+Base64.encodeToString(b.toByteArray(),Base64.NO_WRAP);web.evaluateJavascript("window.receivePhoto("+JSONObject.quote(uri)+")",null);}}}
}
