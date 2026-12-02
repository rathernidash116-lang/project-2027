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
 private android.speech.tts.TextToSpeech speech; private boolean speechReady=false;
 private android.location.LocationManager gps; private boolean tracking=false; private android.location.Location lastFix; private double distance=0; private JSONArray route=new JSONArray(); private long started=0, ended=0, elapsed=0; private boolean paused=false;
 private final android.location.LocationListener listener=new android.location.LocationListener(){public void onLocationChanged(android.location.Location l){if(!tracking||!l.hasAccuracy()||l.getAccuracy()>40)return;if(lastFix!=null){float step=lastFix.distanceTo(l);if(step<3)return;if(step>200){lastFix=l;return;}distance+=step;}lastFix=l;JSONArray p=new JSONArray();p.put(l.getLatitude());p.put(l.getLongitude());if(route.length()<20000)route.put(p);} public void onProviderEnabled(String p){} public void onProviderDisabled(String p){} public void onStatusChanged(String p,int s,Bundle b){}};
 @Override public void onCreate(Bundle state) {
 super.onCreate(state); speech=new android.speech.tts.TextToSpeech(this,status->{if(status==android.speech.tts.TextToSpeech.SUCCESS){speechReady=true;speech.setLanguage(Locale.UK);}}); gps=(android.location.LocationManager)getSystemService(LOCATION_SERVICE);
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
 private void startRun(){if(tracking)return;if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},104);return;}try{if(!gps.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)){Toast.makeText(this,"Enable GPS in phone settings",Toast.LENGTH_LONG).show();return;}distance=0;route=new JSONArray();lastFix=null;started=System.currentTimeMillis();ended=0;elapsed=0;paused=false;gps.requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER,2000,3,listener);tracking=true;getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}catch(Exception e){tracking=false;Toast.makeText(this,"GPS unavailable",Toast.LENGTH_SHORT).show();}}
 private void stopRun(){if(tracking){ended=System.currentTimeMillis();elapsed+=ended-started;}tracking=false;paused=false;try{gps.removeUpdates(listener);}catch(Exception ignored){}getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 @Override protected void onStop(){super.onStop();if(tracking)stopRun();}
 @Override protected void onDestroy(){stopRun();if(speech!=null)speech.shutdown();super.onDestroy();}
 private class Bridge {
 @JavascriptInterface public void notificationPermission(){runOnUiThread(()->{if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},105);else Toast.makeText(MainActivity.this,"Notifications enabled",Toast.LENGTH_SHORT).show();});}
 @JavascriptInterface public String scheduleReminder(String key,String title,String date,String time){try{
 if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return "Enable notification permission first";
 java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US);fmt.setLenient(false);long when=fmt.parse(date+" "+time).getTime();if(when<=System.currentTimeMillis())return "Time already passed";
 int id=key.hashCode();Intent i=new Intent(MainActivity.this,ReminderReceiver.class);i.putExtra("title",title);i.putExtra("id",id);PendingIntent pi=PendingIntent.getBroadcast(MainActivity.this,id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);if(android.os.Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms()){am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);return "Reminder scheduled";}am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);return "Reminder scheduled (Android may delay it)";
 }catch(Exception e){return "Could not schedule reminder";}}
 @JavascriptInterface public void cancelReminder(String key){int id=key.hashCode();PendingIntent pi=PendingIntent.getBroadcast(MainActivity.this,id,new Intent(MainActivity.this,ReminderReceiver.class),PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);if(pi!=null){((AlarmManager)getSystemService(ALARM_SERVICE)).cancel(pi);pi.cancel();}}

 @JavascriptInterface public void speak(String t){runOnUiThread(()->{if(speechReady&&t!=null)speech.speak(t,android.speech.tts.TextToSpeech.QUEUE_FLUSH,null,"friday");});}
 @JavascriptInterface public void runStart(){runOnUiThread(()->startRun());}
 @JavascriptInterface public void runPause(){runOnUiThread(()->{if(tracking){stopRun();paused=true;}});}
 @JavascriptInterface public void runResume(){runOnUiThread(()->{if(!paused)return;try{lastFix=null;gps.requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER,2000,3,listener);started=System.currentTimeMillis();tracking=true;paused=false;}catch(Exception ignored){}});}
 @JavascriptInterface public void runStop(){runOnUiThread(()->stopRun());}
 @JavascriptInterface public String runData(){try{JSONObject o=new JSONObject();o.put("active",tracking);o.put("meters",distance);o.put("paused",paused);o.put("seconds",Math.max(0,(elapsed+(tracking?System.currentTimeMillis()-started:0))/1000));o.put("route",route);return o.toString();}catch(Exception e){return "{}";}}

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
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==104&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)startRun();if(request==103)web.evaluateJavascript("window.calendarPermissionResult()",null);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==102&&result==RESULT_OK&&data!=null){ArrayList<String> words=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);if(words!=null&&!words.isEmpty())web.evaluateJavascript("window.receiveVoice("+JSONObject.quote(words.get(0))+")",null);return;}if(request==101&&result==RESULT_OK&&data!=null&&data.getExtras()!=null){Object obj=data.getExtras().get("data");if(obj instanceof Bitmap){ByteArrayOutputStream b=new ByteArrayOutputStream();((Bitmap)obj).compress(Bitmap.CompressFormat.JPEG,75,b);String uri="data:image/jpeg;base64,"+Base64.encodeToString(b.toByteArray(),Base64.NO_WRAP);web.evaluateJavascript("window.receivePhoto("+JSONObject.quote(uri)+")",null);}}}
}
