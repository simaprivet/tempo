package io.simaprivet.planner;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.net.Uri;
import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;
import java.util.stream.*;
import static android.view.ViewGroup.LayoutParams.*;

final class Editor {
    final Main a;
    final Task old,t;
    final Dialog dialog;
    LinearLayout form;
    EditText title,minutes,note,project,tags,repeatCount,why;
    TextView date,time,files;
    CheckBox noDate,noTime,strict;
    Choice priority,state,kind,repeat;
    LocalDate d;
    LocalTime clock;
    boolean[] chosen=new boolean[Main.areas.length];
    Editor(Main activity,Task source){
        a=activity;old=source;t=source==null?new Task():new Task(source.json());
        if(source==null){
            t.date=a.day.toString();t.area=a.filter;
            if(a.tab==2){
                if(a.scope.equals("Входящие"))t.date="";
                if(a.scope.equals("Привычки"))t.kind="Привычка";
                if(a.scope.equals("Заметки")){t.kind="Заметка";t.date="";t.minutes=0;}
            }
        }
        d=t.date.isEmpty()?a.day:LocalDate.parse(t.date);
        clock=t.time.isEmpty()?LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0):LocalTime.parse(t.time);
        dialog=new Dialog(a,a.light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
    }
    void label(String s){TextView v=a.text(s,13,a.mut,true);v.setPadding(a.dp(2),a.dp(16),a.dp(2),a.dp(7));form.addView(v);}
    EditText field(String s,String hint,boolean multi){
        EditText v=new EditText(dialog.getContext());v.setText(s);v.setHint(hint);v.setHintTextColor(a.mut);v.setTextColor(a.ink);
        v.setTextSize(16);v.setSingleLine(!multi);v.setBackground(a.bg(a.pane,14));a.pad(v,12,12);
        v.setMinHeight(a.dp(multi?90:48));v.setGravity(Gravity.TOP|Gravity.START);
        form.addView(v);return v;
    }
    CheckBox check(String s,boolean b){
        CheckBox v=new CheckBox(dialog.getContext());v.setText(s);v.setChecked(b);v.setTextColor(a.ink);
        v.setButtonTintList(android.content.res.ColorStateList.valueOf(a.accent));v.setMinHeight(a.dp(44));form.addView(v);return v;
    }
    final class Choice{
        int pos;
        String[] items;
        Choice(String[] options,String value){
            items=options;pos=Math.max(0,Arrays.asList(options).indexOf(value));
            TextView control=a.button(items[pos]+"    ▾",false,()->{});
            a.hit(control,()->Sheet.select(a,"Выберите вариант",items,pos,n->{pos=n;control.setText(items[pos]+"    ▾");}));
            form.addView(control);
        }
        int getSelectedItemPosition(){return pos;}
        String getSelectedItem(){return items[pos];}
    }
    Choice spinner(String[] options,String value){return new Choice(options,value);}
    void show(){
        Window window=dialog.getWindow();
        window.setStatusBarColor(a.base);
        window.setNavigationBarColor(a.base);
        window.getDecorView().setSystemUiVisibility(a.light?
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        LinearLayout shell=a.box(false);shell.setBackgroundColor(a.base);
        shell.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(0,i.getSystemWindowInsetTop(),0,i.getSystemWindowInsetBottom());return i;});
        LinearLayout bar=a.box(true);a.pad(bar,10,9);
        bar.addView(a.button("Отмена",false,dialog::dismiss));
        TextView heading=a.text(old==null?"Новое дело":"Детали",17,a.ink,true);heading.setGravity(Gravity.CENTER);a.fill(bar,heading);
        bar.addView(a.button("Сохранить",true,this::submit));shell.addView(bar);
        ScrollView scroll=new ScrollView(a);shell.addView(scroll,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        form=a.box(false);a.pad(form,18,14);scroll.addView(form);
        title=field(t.title,"Название",false);
        if(t.trash){
            label("В корзине");form.addView(a.button("Восстановить",true,()->{old.trash=false;finish();}));
            a.space(form,10);form.addView(a.button("Удалить навсегда",false,()->a.ask("Удалить запись?","Восстановление будет невозможно.",()->{a.tasks.remove(old);finish();})));
            bar.getChildAt(2).setVisibility(View.GONE);
            dialog.setContentView(shell);dialog.show();return;
        }
        if(old!=null&&old.open()){
            a.space(form,10);
            form.addView(a.button((old.start>0?"Пауза  ·  ":"▷   Начать  ·  ")+a.duration(old.elapsed()),false,()->{dialog.dismiss();a.timerStart(old);}));
        }
        if(old!=null&&old.open()&&!old.date.isEmpty()){
            a.space(form,10);
            form.addView(a.button("Перенести дело",false,()->Sheet.move(a,Collections.singletonList(old),this)));
        }
        a.space(form,15);
        LinearLayout captions=a.box(true);form.addView(captions);
        a.fill(captions,a.text("Дата",13,a.mut,true));a.gap(captions,10);a.fill(captions,a.text("Начало",13,a.mut,true));a.space(form,7);
        LinearLayout r=a.box(true);form.addView(r);
        date=a.button("",false,()->Sheet.date(a,d,newDate->{d=newDate;noDate.setChecked(false);refresh();}));
        time=a.button("",false,()->Sheet.clock(a,clock,v->{clock=v;noDate.setChecked(false);noTime.setChecked(false);refresh();}));
        a.fill(r,date);a.gap(r,10);a.fill(r,time);
        noDate=check("Без даты · во входящие",t.date.isEmpty());
        noTime=check("Без времени",t.time.isEmpty());
        strict=check("Строгий интервал",t.strict);
        noDate.setOnCheckedChangeListener((b,v)->refresh());noTime.setOnCheckedChangeListener((b,v)->refresh());
        if(old!=null)why=field("","Причина переноса",false);
        refresh();
        label("Длительность, мин");minutes=field(""+t.minutes,"30",false);minutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        label("Приоритет");priority=spinner(new String[]{"Обычный","Высокий","Низкий"},t.priority);
        label("Сферы жизни");TextView areas=a.button(t.area.isEmpty()?"Выбрать":t.area,false,()->{});form.addView(areas);
        for(int i=0;i<chosen.length;i++)chosen[i]=t.belongs(Main.areas[i]);
        a.hit(areas,()->{
            boolean[] temp=chosen.clone();
            Sheet sheet=new Sheet(a,"Сферы жизни");
            for(int i=0;i<temp.length;i++){
                int n=i;CheckBox b=new CheckBox(dialog.getContext());b.setText(Main.areas[i]);b.setTextColor(a.ink);
                b.setMinHeight(a.dp(46));b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.accent));
                b.setChecked(temp[i]);b.setOnCheckedChangeListener((v,on)->temp[n]=on);sheet.body.addView(b);
            }
            sheet.done("Применить",()->{
                chosen=temp;ArrayList<String> l=new ArrayList<>();
                for(int i=0;i<chosen.length;i++)if(chosen[i])l.add(Main.areas[i]);
                t.area=String.join(", ",l);areas.setText(t.area.isEmpty()?"Выбрать":t.area);sheet.dialog.dismiss();
            });sheet.show();
        });
        label("Тип");kind=spinner(Main.kinds,t.kind);
        label("Статус");state=spinner(Main.status,t.status);
        label("Проект · до 10 уровней");project=field(t.project,"Учёба / Курс / Раздел",false);
        label("Теги");tags=field(t.tags,"Через запятую",false);
        if(old==null){
            label("Повторять");
            repeat=spinner(new String[]{"Один раз","Ежедневно","Через день","Еженедельно","Раз в 2 недели","Ежемесячно","Последний такой день недели месяца"},"");
            label("Всего вхождений, включая первое");
            repeatCount=field("7","От 2 до 365",false);repeatCount.setInputType(InputType.TYPE_CLASS_NUMBER);
        }else if(!t.series.isEmpty())label("Изменения затронут только это вхождение");
        label("Заметка · Markdown");note=field(t.note,"Текст, ссылка или [[Название дела]] на отдельной строке",true);
        a.space(form,10);form.addView(a.button("Предпросмотр",false,()->Notes.preview(a,value(note))));
        a.space(form,10);files=a.text("",14,a.mut,false);form.addView(files);refreshFiles();
        form.addView(a.button("Прикрепить файл",false,()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
            a.startActivityForResult(i,31);
        }));
        if(old!=null){
            if(!t.history.isEmpty())label("Переносы\n"+t.history);
            a.space(form,10);form.addView(a.button("Повторить как новое дело",false,()->{a.tasks.add(old.copy(a.day.toString()));finish();}));
            a.space(form,14);TextView trash=a.button("В корзину",false,()->{old.stop(old.start>0?Main.status[2]:old.status);old.trash=true;finish();});trash.setTextColor(a.clay);form.addView(trash);
        }
        a.space(form,32);dialog.setContentView(shell);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();shell.setTranslationY(a.dp(60));shell.setAlpha(.2f);shell.animate().translationY(0).alpha(1).setDuration(220).start();
    }
    void refreshFiles(){
        files.setVisibility(t.files.isEmpty()?View.GONE:View.VISIBLE);a.pad(files,4,14);files.setText(t.files.isEmpty()?"":"Открыть вложение ↗");
        a.hit(files,()->{
            if(t.files.isEmpty())return;
            String[] u=t.files.split("\n");
            Sheet.select(a,"Открыть файл",u,-1,i->{
                try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u[i])).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
                catch(Exception e){a.toast("Не удалось открыть файл");}
            });
        });
    }
    void attached(Uri u){
        if(u==null||!"content".equals(u.getScheme())||!dialog.isShowing())return;
        try{
            a.getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            t.files+=(t.files.isEmpty()?"":"\n")+u;refreshFiles();
        }catch(Exception e){a.toast("Нет постоянного доступа к файлу");}
    }
    String dateValue(){return noDate.isChecked()?"":d.toString();}
    String timeValue(){return noDate.isChecked()||noTime.isChecked()?"":clock.format(DateTimeFormatter.ofPattern("HH:mm",Locale.US));}
    boolean shifted(){return old!=null&&!old.date.isEmpty()&&(!old.date.equals(dateValue())||(!old.time.isEmpty()&&!old.time.equals(timeValue())));}
    void refresh(){
        date.setText(noDate.isChecked()?"Выбрать дату":a.fmt(d,"d MMM yyyy"));
        time.setText(timeValue().isEmpty()?"Указать время":timeValue());
        noTime.setEnabled(!noDate.isChecked());strict.setEnabled(!timeValue().isEmpty());
        if(why!=null)why.setVisibility(shifted()?View.VISIBLE:View.GONE);
    }
    String value(EditText v){return v.getText().toString().trim();}
    void submit(){
        if(value(title).isEmpty()){title.setError("Введите название");title.requestFocus();return;}
        int count=1,rule=repeat==null?0:repeat.getSelectedItemPosition();
        try{
            t.minutes=Integer.parseInt(value(minutes));
            if(t.minutes<0||t.minutes>1440)throw new NumberFormatException();
        }catch(Exception e){a.toast("Длительность от 0 до 1440 минут");return;}
        if(value(project).split("/").length>10){a.toast("В проекте допустимо до 10 уровней");return;}
        if(rule>0){
            if(dateValue().isEmpty()){a.toast("Для повторения нужна дата");return;}
            try{count=Integer.parseInt(value(repeatCount));}catch(Exception e){count=0;}
            if(count<2||count>365){a.toast("Укажите от 2 до 365 вхождений");return;}
            t.series=UUID.randomUUID().toString();
        }
        if(shifted()){
            if(value(why).isEmpty()){why.setError("Укажите причину");why.requestFocus();a.toast("Укажите причину переноса");return;}
            if(t.start>0){t.stop(Main.status[2]);state.pos=2;}
            t.move(dateValue(),timeValue(),value(why));
        }else{t.date=dateValue();t.time=timeValue();}
        t.title=value(title);t.note=value(note);t.tags=value(tags);t.project=value(project);t.strict=strict.isEnabled()&&strict.isChecked();
        t.priority=(String)priority.getSelectedItem();t.kind=(String)kind.getSelectedItem();t.status=(String)state.getSelectedItem();
        if(t.start>0&&!t.status.equals(Main.status[1]))t.stop(t.status);
        if(old!=null)a.tasks.set(a.tasks.indexOf(old),t);
        else{
            a.tasks.add(t);
            for(int i=1;i<count;i++)a.tasks.add(t.copy(Task.repeat(d,rule,i).toString()));
        }
        if(t.date.isEmpty()){a.tab=2;a.scope="Входящие";a.filter="";}
        else if(a.tab==1||!t.date.equals(a.today)){a.day=d;a.tab=1;a.filter="";}
        finish();
    }
    void finish(){dialog.dismiss();a.changed();}
}
