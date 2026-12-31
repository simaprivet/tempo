package io.simaprivet.planner;

import android.text.InputFilter;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.util.AtomicFile;
import java.io.*;
import java.util.Set;
import java.util.function.Consumer;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import static android.view.ViewGroup.LayoutParams.*;

final class Profile {
    static String name(Main a){return a.prefs.getString("profileName","");}

    static void entry(Main a,LinearLayout host){
        String name=name(a);
        LinearLayout row=a.box(true);a.pad(row,3,5);
        ImageView icon=new ImageView(a);icon(a,icon,a.avatarPhoto);
        row.addView(icon,a.dp(48),a.dp(48));a.gap(row,12);
        LinearLayout info=a.box(false);
        info.addView(a.text(name.isEmpty()?a.tr("Мой профиль"):name,18,a.ink,true));a.space(info,3);
        info.addView(a.text(a.tr("Активность и статистика"),13,a.mut,false));a.fill(row,info);
        row.addView(a.text("›",24,a.accent,false));host.addView(row);
        a.hit(row,()->open(a));
        a.space(host,9);a.line(host);a.space(host,9);streaks(a,host);
    }

    static void streaks(Main a,LinearLayout host){
        LinearLayout row=a.box(true),info=a.box(false);
        ImageView flame=new ImageView(a);
        row.addView(flame,a.dp(39),a.dp(39));a.gap(row,10);
        TextView title=a.text("",16,a.ink,true),hint=a.text("",13,a.mut,false);
        info.addView(title);a.space(info,3);info.addView(hint);a.fill(row,info);
        host.addView(row);
        Runnable refresh=new Runnable(){
            public void run(){
                LocalDate now=LocalDate.now();
                Set<String> days=a.tasks.stream().filter(t->t.done()&&!t.trash&&!t.completedOn.isEmpty())
                    .map(t->t.completedOn).collect(Collectors.toSet());
                Streak value=Streak.at(days,now);
                int n=value.count,u=n%10;
                String unit=a.english?(n==1?"day":"days"):n%100>=11&&n%100<=14?"дней":u==1?"день":u>=2&&u<=4?"дня":"дней";
                title.setText(a.tr("Серия  ·  ")+n+" "+unit);
                int color;
                switch(value.state){
                    case AT_RISK:
                        color=a.light?0xff416798:0xff9cbde7;
                        hint.setText(a.tr("Завершите дело сегодня, чтобы сохранить серию."));break;
                    case RECOVERED:
                        color=a.light?0xffb4531b:0xfff3a268;
                        hint.setText(a.tr("Серия восстановлена. Счётчик сохранён."));break;
                    case EARNED:
                        color=a.light?0xffb4531b:0xfff3a268;
                        hint.setText(a.tr("Сегодня засчитано  ·  +1"));break;
                    default:
                        color=a.light?0xff737372:0xffbbb8b4;
                        hint.setText(a.tr("Завершите одно дело сегодня."));
                }
                flame.setBackground(a.bg(a.withAlpha(color,.14f),24));a.pad(flame,7,7);
                flame.setImageDrawable(new Glyph("M12 22 Q4 22 4 15 Q4 11 8 8 Q8 12 10 12 Q14 8 12 2 Q21 9 20 15 Q19 22 12 22 Z M12 22 Q7 19 13 14 Q17 19 12 22",color));
                if(row.isAttachedToWindow()){
                    long midnight=now.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
                    row.postDelayed(this,Math.max(1000,midnight-System.currentTimeMillis()));
                }
            }
        };
        row.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){refresh.run();}
            public void onViewDetachedFromWindow(View v){v.removeCallbacks(refresh);}
        });
        if(!row.isAttachedToWindow())refresh.run();
    }

    static File avatar(Main a){return new File(a.getFilesDir(),"profile.jpg");}
    static Bitmap read(Main a){
        return avatar(a).exists()?BitmapFactory.decodeFile(avatar(a).getPath()):null;
    }
    static void icon(Main a,ImageView view,Bitmap photo){
        view.setBackground(a.bg(a.pane,50));view.setClipToOutline(true);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if(photo==null){
            a.pad(view,10,10);
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            view.setImageDrawable(new Glyph("M12 3 A4 4 0 1 1 11.99 3 M4 21 Q4 14 12 14 Q20 14 20 21",a.accent));
        }else{a.pad(view,0,0);view.setImageBitmap(photo);}
    }
    static void load(Main a,Uri uri){
        Consumer<Bitmap> target=a.onPhoto;
        if(target==null||!"content".equals(uri.getScheme()))return;
        new Thread(()->{
            try{
                Bitmap image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(),uri),(decoder,info,src)->{
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                    float scale=Math.min(1f,1536f/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                a.runOnUiThread(()->{
                    if(a.onPhoto==target&&!a.isFinishing()&&!a.isDestroyed())
                        PhotoCrop.show(a,image,result->{if(a.onPhoto==target)target.accept(result);});
                });
            }catch(Exception e){a.runOnUiThread(()->a.toast(a.tr("Не удалось открыть фото")));}
        }).start();
    }
    static boolean store(Main a,Bitmap photo){
        if(a.avatarPhoto==photo)return true;
        AtomicFile file=new AtomicFile(avatar(a));
        FileOutputStream out=null;
        try{
            if(photo==null)file.delete();
            else{
                out=file.startWrite();
                if(!photo.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException();
                file.finishWrite(out);
            }
            a.avatarPhoto=photo;return true;
        }catch(IOException e){if(out!=null)file.failWrite(out);a.toast(a.tr("Не удалось сохранить фото"));return false;}
    }

    static void open(Main a){
        Sheet s=new Sheet(a,a.tr("Мой профиль"));
        LinearLayout row=a.box(true),actions=a.box(false);
        ImageView photo=new ImageView(a);row.addView(photo,a.dp(72),a.dp(72));a.gap(row,12);
        Bitmap[] draft={a.avatarPhoto};
        TextView pick=a.button(a.tr("Выбрать фото"),false,()->{
            try{a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),43);}
            catch(android.content.ActivityNotFoundException e){a.toast(a.tr("Нет приложения для выбора фото"));}
        });
        TextView remove=a.button(a.tr("Убрать фото"),false,()->a.onPhoto.accept(null));
        actions.addView(pick);actions.addView(remove);a.fill(row,actions);s.add(row);
        EditText field=Sheet.input(a,a.tr("Ваше имя"));field.setSingleLine(true);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(48)});
        final String original=name(a);
        field.setText(original);
        TextView save=a.button(a.tr("Сохранить"),true,()->{
            if(!store(a,draft[0]))return;
            a.prefs.edit().putString("profileName",field.getText().toString().trim()).apply();
            s.dialog.dismiss();a.render(0,true);
        });
        TextView hint=a.text(a.tr("Изменения не сохранены"),13,a.mut,false);
        hint.setGravity(Gravity.CENTER);
        Runnable refresh=()->{
            boolean dirty=draft[0]!=a.avatarPhoto||!original.equals(field.getText().toString().trim());
            save.setEnabled(dirty);
            save.setTextColor(dirty?a.on:(a.light?0xff696762:0xffbbb8b2));
            save.setBackground(a.bg(dirty?a.accent:(a.light?0xffe6e3dd:0xff443f3b),15));
            hint.setVisibility(dirty?View.VISIBLE:View.GONE);
        };
        field.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence v,int start,int count,int after){}
            public void onTextChanged(CharSequence v,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable v){refresh.run();}
        });
        a.onPhoto=image->{
            draft[0]=image;icon(a,photo,image);refresh.run();
            remove.setVisibility(image==null?View.GONE:View.VISIBLE);
            remove.setBackground(null);remove.setTextColor(a.clay);
            pick.setText(image==null?a.tr("Выбрать фото"):a.tr("Изменить фото"));
        };
        a.onPhoto.accept(draft[0]);s.dialog.setOnDismissListener(d->a.onPhoto=null);
        s.explain(a.tr("Имя на этом устройстве"));
        s.add(field);s.add(save);s.body.addView(hint);a.space(s.body,12);
        streaks(a,s.body);a.space(s.body,8);
        s.explain(a.tr("Один пропуск можно наверстать без прибавки. Два пропуска подряд обнуляют серию."));
        LinearLayout periods=a.box(true),report=a.box(false);
        s.add(periods);s.body.addView(report);
        show(a,periods,report,7);
        s.show();
    }

    static void show(Main a,LinearLayout periods,LinearLayout report,int days){
        periods.removeAllViews();report.removeAllViews();
        for(int d:new int[]{7,30,90}){
            if(d!=7)a.gap(periods,6);
            TextView choice=a.button(d+a.tr(" дней"),days==d,()->show(a,periods,report,d));
            a.pad(choice,2,7);a.fill(periods,choice);
        }
        LocalDate end=LocalDate.now(),start=end.minusDays(days-1);
        List<Task> entries=a.tasks.stream().filter(t->!t.trash&&!t.status.equals(Main.status[4])&&
            t.date.compareTo(start.toString())>=0&&t.date.compareTo(end.toString())<=0).collect(Collectors.toList());
        LinearLayout summary=a.panel(report);
        summary.addView(a.text(a.fmt(start,"d MMM")+" — "+a.fmt(end,"d MMM"),13,a.mut,false));a.space(summary,9);
        if(entries.isEmpty()){
            summary.addView(a.text(a.tr("За эти дни нет запланированных дел"),15,a.ink,false));return;
        }
        progress(a,summary,a.tr("Выполнено"),entries);
        long total=entries.stream().mapToLong(Task::elapsed).sum();
        summary.addView(a.text(a.tr("По таймеру   ")+a.duration(total),15,a.accent,true));a.space(summary,5);
        summary.addView(a.text(a.tr("В плане   ")+entries.stream().mapToLong(t->t.minutes).sum()+a.tr(" мин"),14,a.mut,false));
        long active=entries.stream().filter(Task::done).map(t->t.date).distinct().count();
        a.space(summary,6);summary.addView(a.text(a.tr("Дат плана с выполненными делами   ")+active,14,a.mut,false));
        a.caption(report,a.tr("По сферам жизни"));
        for(int i=0;i<=Main.areas.length;i++){
            boolean other=i==Main.areas.length;
            String category=other?a.tr("Без сферы"):Main.areas[i];
            List<Task> list=entries.stream().filter(t->other?t.area.isEmpty():t.belongs(category)).collect(Collectors.toList());
            if(!list.isEmpty())progress(a,report,a.tr(category),list);
        }
    }

    static void progress(Main a,LinearLayout host,String label,List<Task> entries){
        int count=(int)entries.stream().filter(Task::done).count();
        LinearLayout row=a.box(true);a.fill(row,a.text(label,15,a.ink,true));
        row.addView(a.text(count+a.tr(" из ")+entries.size()+"  ·  "+Math.round(count*100f/entries.size())+"%",14,a.accent,true));
        host.addView(row);a.space(host,7);
        LinearLayout bar=a.box(true);bar.setBackground(a.bg(a.withAlpha(a.mut,.15f),4));
        bar.setWeightSum(entries.size());View value=new View(a);value.setBackground(a.bg(a.accent,4));
        bar.addView(value,new LinearLayout.LayoutParams(0,MATCH_PARENT,count));
        host.addView(bar,MATCH_PARENT,a.dp(5));a.space(host,13);
    }
}
