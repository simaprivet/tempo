package io.simaprivet.planner;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.widget.LinearLayout;
import java.io.*;
import java.time.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

final class Backup {
    static final int CREATE=81,OPEN=82,MB=1024*1024;
    static final String[] FLAGS={"light","english","glass","alerts","twice","autocheck","pomo","manualFirst"};
    static final String[] NUMBERS={"accent","focus","rest","lead","defaultMinutes"};
    static final String[] TEXT={"profileName","defaultPriority","tagLibrary","recentTags","projects","templates"};
    final Main a;
    final File dir;
    final ArrayList<Task> tasks=new ArrayList<>();
    final JSONArray names=new JSONArray(),missing=new JSONArray();
    JSONObject options;
    Bitmap photo;
    String date;
    long remaining=256L*MB;
    Backup(Main a){
        this.a=a;
        dir=new File(a.getFilesDir(),"restore-"+UUID.randomUUID());
    }
    String tr(String ru,String en){return a.english?en:ru;}
    void settings(LinearLayout l){
        a.caption(l,tr("Резервная копия","Backup"));
        l.addView(a.text(tr("Дела, настройки, фото и доступные вложения. ZIP без пароля. Храните его в надёжном месте.",
            "Tasks, settings, photo and available attachments. Keep this unencrypted ZIP in a safe place."),14,a.mut,false));
        a.space(l,12);
        l.addView(a.button(tr("Создать копию","Create backup"),false,()->pick(true)));
        a.space(l,8);
        l.addView(a.button(tr("Восстановить из копии","Restore backup"),false,()->pick(false)));
    }
    void pick(boolean create){
        Intent i=new Intent(create?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(create?"application/zip":"*/*");
        if(create)i.putExtra(Intent.EXTRA_TITLE,"Tempo-"+LocalDate.now()+".zip");
        try{a.startActivityForResult(i,create?CREATE:OPEN);}
        catch(ActivityNotFoundException e){a.toast(tr("Нет приложения для выбора файла","No file picker installed"));}
    }
    static void check(boolean ok)throws IOException{if(!ok)throw new IOException();}
    void transfer(InputStream in,OutputStream out,long limit,ZipEntry entry)throws IOException{
        CRC32 crc=new CRC32();
        byte[] buffer=new byte[32768];
        long size=0;
        for(int n;(n=in.read(buffer))!=-1;){
            size+=n;remaining-=n;
            check(size<=limit&&remaining>=0);
            out.write(buffer,0,n);
            if(entry!=null)crc.update(buffer,0,n);
        }
        if(entry!=null)check(size==entry.getSize()&&crc.getValue()==entry.getCrc());
    }
    static String safeName(String name){
        String clean=name.replaceAll("[/\\\\\\p{Cntrl}]","_").trim();
        return clean.isEmpty()||clean.equals(".")||clean.equals("..")||clean.length()>255?"attachment":clean;
    }
    String name(Uri uri){
        try(Cursor c=a.getContentResolver().query(uri,new String[]{"_display_name"},null,null,null)){
            if(c!=null&&c.moveToFirst())return safeName(c.getString(0));
        }catch(Exception ignored){}
        return "attachment";
    }
    JSONObject settings()throws JSONException{
        Map<String,?> p=a.prefs.getAll();
        JSONObject values=new JSONObject();
        for(String[] group:new String[][]{FLAGS,NUMBERS,TEXT})
            for(String key:group)if(p.containsKey(key))values.put(key,p.get(key));
        return values;
    }
    void export(Uri target)throws Exception{
        Map<String,Integer> index=new HashMap<>();
        JSONArray rows=new JSONArray();
        date=LocalDate.now().toString();
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(a.getContentResolver().openOutputStream(target,"wt")))){
            for(Task task:tasks){
                if(task.start>0)task.stop(Main.status[2]);
                ArrayList<String> refs=new ArrayList<>();
                if(!task.files.isEmpty())for(String link:task.files.split("\n")){
                    Uri uri=Uri.parse(link);
                    if(!index.containsKey(link)){
                        InputStream stream;
                        try{stream=a.getContentResolver().openInputStream(uri);}
                        catch(FileNotFoundException|SecurityException e){stream=null;}
                        if(stream==null){missing.put(task.title+" · "+name(uri));continue;}
                        try(InputStream input=stream){
                            check(names.length()<2000);
                            index.put(link,names.length());
                            zip.putNextEntry(new ZipEntry("files/"+names.length()));
                            transfer(input,zip,256L*MB,null);
                            zip.closeEntry();
                            names.put(name(uri));
                        }
                    }
                    refs.add(index.get(link).toString());
                }
                task.files=String.join("\n",refs);
                rows.put(new JSONObject(task.json()));
            }
            if(Profile.avatar(a).exists()){
                zip.putNextEntry(new ZipEntry("profile.jpg"));
                try(InputStream in=new FileInputStream(Profile.avatar(a))){transfer(in,zip,4*MB,null);}
                zip.closeEntry();
            }
            JSONObject manifest=new JSONObject().put("tempo",1).put("date",date).put("tasks",rows)
                .put("settings",options).put("files",names).put("missing",missing).put("photo",Profile.avatar(a).exists());
            byte[] data=manifest.toString().getBytes("UTF-8");
            check(data.length<=8*MB&&data.length<=remaining);
            zip.putNextEntry(new ZipEntry("tempo.json"));
            zip.write(data);zip.closeEntry();
        }
    }
    void unpack(ZipFile zip,String path,OutputStream out,int limit)throws IOException{
        ZipEntry entry=zip.getEntry(path);
        check(entry!=null&&entry.getSize()<=limit);
        try(InputStream in=zip.getInputStream(entry)){transfer(in,out,limit,entry);}
    }
    void read(Uri source)throws Exception{
        File tmp=File.createTempFile("tempo-",".zip",a.getCacheDir());
        try{
            remaining=260L*MB;
            try(InputStream in=a.getContentResolver().openInputStream(source);OutputStream out=new FileOutputStream(tmp)){
                transfer(in,out,remaining,null);
            }
            remaining=256L*MB;
            try(ZipFile zip=new ZipFile(tmp)){
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                unpack(zip,"tempo.json",data,8*MB);
                JSONObject m=new JSONObject(data.toString("UTF-8"));
                check(m.getInt("tempo")==1);
                date=LocalDate.parse(m.getString("date")).toString();
                options=m.getJSONObject("settings");
                if(options.has("templates"))PlanTemplate.decode(options.getString("templates"));
                edit(options);
                JSONArray absent=m.getJSONArray("missing");
                for(int i=0;i<absent.length();i++)missing.put(absent.getString(i));
                JSONArray files=m.getJSONArray("files");
                check(files.length()<=2000&&zip.size()==files.length()+(m.getBoolean("photo")?2:1));
                if(m.getBoolean("photo")){
                    data.reset();unpack(zip,"profile.jpg",data,4*MB);
                    byte[] bytes=data.toByteArray();
                    BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                    BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
                    check(bounds.outWidth<=2048&&bounds.outHeight<=2048&&"image/jpeg".equals(bounds.outMimeType));
                    photo=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                    check(photo!=null);
                }
                if(files.length()>0)check(dir.mkdir());
                for(int i=0;i<files.length();i++){
                    names.put(safeName(files.getString(i)));
                    try(OutputStream out=new FileOutputStream(new File(dir,""+i))){
                        unpack(zip,"files/"+i,out,256*MB);
                    }
                }
                Set<String> ids=new HashSet<>();
                JSONArray rows=m.getJSONArray("tasks");
                for(int i=0;i<rows.length();i++){
                    JSONObject row=rows.getJSONObject(i);
                    check(row.has("id")&&row.has("title")&&row.has("status")&&row.has("files"));
                    Task t=new Task(row.toString());
                    check(!t.id.isEmpty()&&ids.add(t.id)&&t.start==0&&t.spent>=0&&t.minutes>=0&&t.minutes<=1440);
                    if(!t.date.isEmpty())LocalDate.parse(t.date);
                    if(!t.completedOn.isEmpty())LocalDate.parse(t.completedOn);
                    if(!t.time.isEmpty())LocalTime.parse(t.time);
                    t.at();
                    ArrayList<String> links=new ArrayList<>();
                    if(!t.files.isEmpty())for(String ref:t.files.split("\n")){
                        int n=Integer.parseInt(ref);
                        links.add(Attachment.uri(dir,n,names.getString(n)).toString());
                    }
                    t.files=String.join("\n",links);
                    check(t.json().getBytes("UTF-8").length<MB);
                    tasks.add(t);
                }
                for(Task t:tasks)if(!t.parentId.isEmpty())check(ids.contains(t.parentId)&&Projects.depth(tasks,t)<=10);
            }
        }finally{tmp.delete();}
    }
    SharedPreferences.Editor edit(JSONObject values)throws Exception{
        SharedPreferences.Editor e=a.prefs.edit();
        for(String key:FLAGS){
            if(values.has(key))e.putBoolean(key,(Boolean)values.get(key));else e.remove(key);
        }
        for(String key:NUMBERS){
            if(!values.has(key)){e.remove(key);continue;}
            int n=(Integer)values.get(key);
            check(key.equals("accent")?n>=0&&n<=2:n>=1&&n<=1440);
            e.putInt(key,n);
        }
        for(String key:TEXT){
            if(values.has(key))e.putString(key,(String)values.get(key));else e.remove(key);
        }
        return e;
    }
    void discard(){
        File[] children=dir.listFiles();
        if(children!=null)for(File f:children)f.delete();
        dir.delete();
    }
    void apply(){
        Bitmap previous=a.avatarPhoto;
        try{
            SharedPreferences.Editor rollback=edit(settings());
            try{
                check(edit(options).commit());
                check(Profile.store(a,photo));
                a.db.save(tasks);
            }catch(Exception failure){
                rollback.commit();Profile.store(a,previous);throw failure;
            }
        }catch(Exception failure){
            discard();a.toast(tr("Не удалось восстановить копию","Restore failed"));return;
        }
        a.tasks.clear();a.tasks.addAll(tasks);
        Alerts.schedule(a,a.tasks);AgendaWidget.refresh(a,a.tasks);
        a.toast(tr("Данные восстановлены","Backup restored"));
        a.recreate();
    }
    void preview(boolean create){
        Sheet s=new Sheet(a,create?tr("Копия создана","Backup created"):tr("Проверка копии","Review backup"));
        s.explain(date+tr("   ·   Записей — ","   ·   Entries — ")+tasks.size()+tr("   ·   Файлов — ","   ·   Files — ")+names.length());
        if(missing.length()>0){
            StringBuilder title=new StringBuilder(tr("В копию не вошли вложения — ","Unavailable attachments — ")+missing.length());
            for(int i=0;i<missing.length();i++)title.append("\n").append(missing.optString(i));
            s.explain(title.toString());
        }
        if(create)s.done(tr("Готово","Done"),s.dialog::dismiss);
        else{
            s.explain(tr("Копия заменит все записи, профиль и настройки на этом устройстве. Активные таймеры будут на паузе. Сначала сохраните текущие данные отдельно.",
                "This replaces all entries, your profile and settings on this device. Running timers will be paused. Back up your current data first."));
            s.dialog.setOnDismissListener(d->discard());
            s.add(a.button(tr("Отмена","Cancel"),false,s.dialog::dismiss));
            s.done(tr("Заменить данные","Replace data"),()->{
                s.dialog.setOnDismissListener(null);s.dialog.dismiss();apply();
            });
        }
        s.show();
    }
    void process(int request,Uri uri){
        boolean create=request==CREATE;
        if(!"content".equals(uri.getScheme())||uri.getAuthority()==null||uri.getAuthority().startsWith(a.getPackageName()))return;
        android.app.Dialog busy=new android.app.Dialog(a);
        busy.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout l=a.box(false);a.pad(l,24,20);l.setBackground(a.bg(a.base,20));
        l.addView(a.text(create?tr("Создаём копию…","Creating backup…"):tr("Проверяем копию…","Checking backup…"),16,a.ink,true));
        busy.setContentView(l);busy.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        busy.setCancelable(false);busy.show();
        new Thread(()->{
            try{
                if(create){tasks.addAll(a.db.load());options=settings();export(uri);}
                else read(uri);
                a.runOnUiThread(()->{
                    busy.dismiss();
                    if(a.isDestroyed()||a.isFinishing())discard();else preview(create);
                });
            }catch(Exception failure){
                discard();
                a.runOnUiThread(()->{
                    busy.dismiss();
                    if(!a.isDestroyed())a.toast(create?tr("Копия не создана. Проверьте место и размер файлов","Backup failed. Check storage and file sizes"):
                        tr("Не удалось прочитать копию. Данные не изменены","Cannot read backup. Data unchanged"));
                });
            }
        }).start();
    }
}
