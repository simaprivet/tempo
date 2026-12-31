package io.simaprivet.planner;

import android.app.*;
import android.widget.*;
import android.net.Uri;
import android.content.*;
import android.content.pm.*;
import android.provider.Settings;
import java.io.*;
import java.util.*;
import java.net.*;
import java.security.*;
import org.json.*;

final class Update {
    static final String VERSION="0.6.0";
    static final int CODE=600;
    static final String BASE="https://raw.githubusercontent.com/simaprivet/tempo/";
    final Main a;
    TextView label,action;
    JSONObject meta;
    String status="";
    boolean busy,waiting;
    Update(Main activity){a=activity;}
    boolean available(){return meta!=null&&meta.optInt("code")>CODE;}
    void attach(LinearLayout l){
        label=a.text("",14,a.mut,false);l.addView(label);a.space(l,12);
        action=a.button("",true,()->{if(available())offer();else check(true);});l.addView(action);
        paint();
    }
    void paint(){
        if(label==null)return;
        long checked=a.prefs.getLong("checked",0);
        label.setText(a.tr("Установлена ")+VERSION+(checked==0?"":a.tr("\nПроверено ")+new java.text.SimpleDateFormat(a.tr("dd.MM в HH:mm"),a.english?Locale.ENGLISH:Main.RU).format(new Date(checked)))+
            (status.isEmpty()?"":"\n"+status));
        action.setEnabled(!busy);
        action.setText(busy?a.tr("Подождите…"):available()?a.tr("Обновить до ")+meta.optString("version"):a.tr("Проверить обновления"));
    }
    byte[] get(String path,int limit,boolean progress)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
        try{
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream s=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[32768];int n,prev=-1;
                while((n=s.read(b))!=-1){
                    if(n+out.size()>limit)throw new IOException();
                    out.write(b,0,n);
                    int pct=out.size()*100/limit;
                    if(progress&&pct/5!=prev){prev=pct/5;a.runOnUiThread(()->{status=a.tr("Загрузка · ")+pct+" %";paint();});}
                }return out.toByteArray();
            }
        }finally{c.disconnect();}
    }
    void fail(String message){a.runOnUiThread(()->{busy=false;status=message;paint();if(a.tab!=3)a.toast(message);});}
    void check(boolean manual){
        if(busy)return;
        busy=true;status=a.tr("Проверяем…");paint();
        new Thread(()->{
            try{
                JSONObject r=new JSONObject(new String(get("main/android.json"+(manual?"?check="+System.currentTimeMillis()/60000:""),16384,false),"UTF-8"));
                if(!r.getString("version").matches("[0-9]+[.][0-9]+[.][0-9]+")||r.getInt("code")<1||r.getInt("size")<1||r.getInt("size")>20000000||!r.getString("sha256").matches("[a-f0-9]{64}"))throw new IOException();
                a.runOnUiThread(()->{
                    if(a.isDestroyed())return;
                    meta=r;busy=false;a.prefs.edit().putLong("checked",System.currentTimeMillis()).apply();
                    status=available()?a.tr("Доступна новая версия"):a.tr("Установлена последняя версия");paint();
                    if(available()){if(manual)offer();else if(a.tab==0)a.render(0,true);}
                });
            }catch(Exception e){a.runOnUiThread(()->{status=a.tr("Не удалось проверить. Повторите позже.");busy=false;paint();});}
        }).start();
    }
    void offer(){
        if(!available()||busy)return;
        Sheet sheet=new Sheet(a,"Tempo "+meta.optString("version"));
        sheet.explain(a.english?meta.optString("notes_en","A new version of Tempo is available."):meta.optString("notes"));
        sheet.explain((meta.optInt("size")/1024+1)+a.tr(" КБ · Android запросит подтверждение."));
        sheet.done(a.tr("Скачать и установить"),()->{sheet.dialog.dismiss();download();});
        sheet.show();
    }
    void download(){
        if(busy)return;
        if(a.tab!=3)a.go(3);
        busy=true;status=a.tr("Загрузка…");paint();
        new Thread(()->{
            try{
                byte[] bytes=get("v"+meta.getString("version")+"/Tempo.apk",meta.getInt("size"),true);
                StringBuilder hash=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))hash.append(String.format(Locale.US,"%02x",b));
                if(bytes.length!=meta.getInt("size")||!hash.toString().equals(meta.getString("sha256")))throw new SecurityException();
                File file=new File(a.getCacheDir(),"update.apk");
                try(FileOutputStream s=new FileOutputStream(file)){s.write(bytes);}
                PackageManager pm=a.getPackageManager();
                PackageInfo newer=pm.getPackageArchiveInfo(file.getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
                PackageInfo old=pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
                if(newer==null||!old.packageName.equals(newer.packageName)||newer.getLongVersionCode()!=meta.getInt("code")||
                    newer.getLongVersionCode()<=old.getLongVersionCode()||!Arrays.equals(old.signingInfo.getApkContentsSigners(),newer.signingInfo.getApkContentsSigners()))throw new SecurityException();
                a.runOnUiThread(()->{busy=false;if(!a.isDestroyed())install();});
            }catch(Exception e){fail(a.tr("Не удалось загрузить или проверить APK. Текущая версия сохранена."));}
        }).start();
    }
    void resume(){
        if(waiting){waiting=false;if(a.getPackageManager().canRequestPackageInstalls())install();else fail(a.tr("Установка не разрешена"));}
    }
    void install(){
        try{
            if(!a.getPackageManager().canRequestPackageInstalls()){
                waiting=true;status=a.tr("Разрешите установку обновления для Tempo");paint();
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));return;
            }
            status=a.tr("Пакет проверен");paint();
            a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(Apk.URI,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(Exception e){fail(a.tr("Системный установщик недоступен"));}
    }
}
