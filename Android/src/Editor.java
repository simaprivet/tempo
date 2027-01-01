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
    EditText title,note,repeatCount;
    TextView project,parentTask;
    TextView tags;
    void refreshTags(){tags.setText(t.tags.isEmpty()?"＋  "+a.tr("Теги"):Tags.display(t.tags));}
    TextView date,time,files;
    LinearLayout shortcuts,lengths,extra,repeatOptions;
    Runnable updateRepeat;
    CheckBox strict;
    boolean noDate,noTime;
    Choice priority,state,kind,repeat;
    LocalDate d;
    LocalTime clock;
    boolean[] chosen=new boolean[Main.areas.length];
    Editor(Main activity,Task source){
        a=activity;old=source;t=source==null?new Task():new Task(source.json());
        if(source==null){
            t.date=(a.tab==1?a.day:LocalDate.now()).toString();t.area=a.filter;
            t.minutes=a.prefs.getInt("defaultMinutes",30);
            t.priority=a.prefs.getString("defaultPriority",Quick.priorities[0]);
            if(a.tab==2){
                t.tags=a.tagFilter;
                if(a.scope.equals("Входящие"))t.date="";
                if(a.scope.equals("Привычки"))t.kind="Привычка";
                if(a.scope.equals("Заметки")){t.kind="Заметка";t.date="";t.minutes=0;}
            }
        }
        t.project=source==null&&a.projects.active()?a.projects.path:Projects.clean(t.project);
        d=t.date.isEmpty()?a.day:LocalDate.parse(t.date);
        clock=t.time.isEmpty()?LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0):LocalTime.parse(t.time);
        dialog=new Dialog(a,a.light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
    }
    void refreshProject(){
        project.setText(t.project.isEmpty()?"＋  "+a.tr("Проект"):t.project);
        parentTask.setVisibility(t.project.isEmpty()?View.GONE:View.VISIBLE);
        parentTask.setText(a.english?"Choose parent task":"Выбрать основное дело");
        for(Task p:a.tasks)if(p.id.equals(t.parentId))parentTask.setText("↳   "+p.title);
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
            TextView control=a.button(a.tr(items[pos])+"   ▾",false,()->{});
            a.hit(control,()->Sheet.select(a,a.tr("Выберите вариант"),a.translated(items),pos,n->{pos=n;control.setText(a.tr(items[pos])+"   ▾");if(this==repeat)updateRepeat.run();}));
            form.addView(control);
        }
        int getSelectedItemPosition(){return pos;}
        String getSelectedItem(){return items[pos];}
    }
    Choice spinner(String[] options,String value){return new Choice(options,value);}
    LinearLayout card(LinearLayout parent){
        LinearLayout l=a.panel(parent);
        l.setBackground(a.bg(a.light?0xfffffbf4:0xff392f28,23));
        a.pad(l,15,15);return l;
    }
    void fold(LinearLayout parent,String text,boolean expanded){
        LinearLayout box=card(parent),row=a.box(true);box.addView(row);
        a.fill(row,a.text(text,16,a.ink,true));TextView arrow=a.text("",18,a.accent,true);row.addView(arrow);
        row.setMinimumHeight(a.dp(34));
        LinearLayout content=a.box(false);box.addView(content);form=content;
        Runnable paint=()->arrow.setText(content.getVisibility()==View.VISIBLE?"−":"＋");
        content.setVisibility(expanded?View.VISIBLE:View.GONE);paint.run();
        a.hit(row,()->{
            content.setVisibility(content.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);
            paint.run();
        });
    }
    void dates(){
        shortcuts.removeAllViews();
        LocalDate now=LocalDate.now();
        for(int i=0;i<3;i++){
            int n=i;boolean selected=n==2?noDate:!noDate&&d.equals(now.plusDays(n));
            TextView v=a.button(new String[]{a.tr("Сегодня"),a.tr("Завтра"),a.tr("Входящие")}[i],selected,()->{
                if(n<2)d=now.plusDays(n);
                if(n==2)noTime=true;
                noDate=n==2;refresh();
            });
            v.setTextSize(13);a.pad(v,2,7);if(i>0)a.gap(shortcuts,6);a.fill(shortcuts,v);
        }
    }
    void lengths(){
        lengths.removeAllViews();
        for(int n:new int[]{15,30,60,-1}){
            boolean custom=t.minutes!=15&&t.minutes!=30&&t.minutes!=60;
            String name=n>0?Quick.length(a,n):custom?Quick.length(a,t.minutes):a.tr("Другое");
            TextView v=a.button(name,n==t.minutes||n<0&&custom,()->{
                if(n<0)Quick.duration(a,t.minutes,m->{t.minutes=m;lengths();});
                else{t.minutes=n;lengths();}
            });
            a.pad(v,2,6);v.setTextSize(13);
            if(n!=15)a.gap(lengths,5);
            lengths.addView(v,new LinearLayout.LayoutParams(0,WRAP_CONTENT,n<0?1.38f:1f));
        }
    }
    void show(){show(false);}
    void show(boolean compose){
        a.edgeToEdge(dialog.getWindow());
        LinearLayout shell=a.box(false);shell.setBackgroundColor(a.base);
        shell.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout bar=a.box(true);a.pad(bar,10,9);
        bar.addView(a.button(a.tr("Отмена"),false,dialog::dismiss));
        TextView heading=a.text(old==null?a.tr("Новое дело"):a.tr("Детали"),19,a.ink,true);heading.setMaxLines(1);heading.setAutoSizeTextTypeUniformWithConfiguration(13,19,1,android.util.TypedValue.COMPLEX_UNIT_SP);heading.setGravity(Gravity.CENTER);a.fill(bar,heading);
        TextView save=a.button(a.tr("Сохранить"),true,this::submit);bar.addView(save);shell.addView(bar);
        ScrollView scroll=new ScrollView(a);shell.addView(scroll,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        LinearLayout root=a.box(false);a.pad(root,15,9);scroll.addView(root);
        form=card(root);
        title=field(t.title,a.tr("Название дела"),false);
        title.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);title.setBackground(null);title.setTextSize(compose?17:21);title.setTypeface(Typeface.DEFAULT_BOLD);
        a.pad(title,3,6);
        if(old==null){
            title.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            title.setOnEditorActionListener((v,id,e)->{
                if(id!=android.view.inputmethod.EditorInfo.IME_ACTION_DONE)return false;
                submit();return true;
            });
            title.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){}
                public void afterTextChanged(Editable s){
                    boolean ready=!value(title).isEmpty();
                    save.setEnabled(ready);save.setTextColor(ready?a.on:a.mut);
                    save.setBackground(a.bg(ready?a.accent:(a.light?0xffe6e3dd:0xff443f3b),16));
                }
            });
            title.setText("");
        }
        if(t.trash){
            label(a.tr("В корзине"));form.addView(a.button(a.tr("Восстановить"),true,()->{old.trash=false;finish();}));
            a.space(form,10);form.addView(a.button(a.tr("Удалить навсегда"),false,()->a.ask(a.tr("Удалить запись?"),a.tr("Восстановление будет невозможно."),()->{for(Task child:a.tasks)if(child.parentId.equals(old.id))child.parentId="";a.tasks.remove(old);finish();})));
            bar.getChildAt(2).setVisibility(View.GONE);
            dialog.setContentView(shell);dialog.show();return;
        }
        if(old!=null&&old.open()){
            a.space(form,10);
            form.addView(a.button((old.start>0?a.tr("Пауза  ·  "):a.tr("▷   Начать  ·  "))+a.duration(old.elapsed()),false,()->{dialog.dismiss();a.timerStart(old);}));
        }
        if(old!=null&&old.open()&&!old.date.isEmpty()){
            a.space(form,10);
            form.addView(a.button(a.tr("Перенести дело"),false,()->Sheet.move(a,Collections.singletonList(old),this)));
        }
        if(old!=null&&ScheduleEdit.eligible(old)){
            a.space(form,10);
            form.addView(a.button(a.english?"Ask assistant":"Спросить помощника",false,()->{
                Composer.State draft=a.draft;
                if(draft.pending!=null||draft.deferred!=null||draft.loading||draft.file!=null||!draft.rows.isEmpty()||!draft.input.trim().isEmpty()){
                    a.toast(a.english?"Finish the current chat draft first":"Сначала завершите текущий черновик в чате");return;
                }
                Qwen q=new Qwen(a);
                if(!q.enabled()){q.setup(()->{});return;}
                a.ask(a.english?"Open chat?":"Открыть чат?",a.english?
                    "Uses the saved task. Unsaved edits will be lost. Sending shares its title, date, time and duration.":
                    "В чат попадёт сохранённое дело. Несохранённые правки потеряются. При отправке сервис получит название, дату, время и длительность.",()->{
                    draft.intent.clear();draft.fromCard=true;draft.replan=false;
                    draft.rows.add(draft.edits.select(old));draft.day=LocalDate.parse(old.date);
                    dialog.dismiss();a.compose();
                });
            }));
        }
        Task.Slot previous=t.previous();
        if(old!=null&&previous!=null){
            a.space(form,10);
            String when=a.fmt(previous.day,"d MMM yyyy")+"  ·  "+(previous.time.isEmpty()?a.tr("Без времени"):previous.time);
            TextView back=a.button(a.tr("Вернуть на ")+when,false,()->submit(previous));
            back.setTextColor(a.accent);form.addView(back);
        }
        a.space(form,6);a.line(form);a.space(form,14);
        shortcuts=a.box(true);form.addView(shortcuts);a.space(form,14);
        LinearLayout captions=a.box(true);form.addView(captions);
        a.fill(captions,a.text(a.tr("Дата"),13,a.mut,true));a.gap(captions,10);a.fill(captions,a.text(a.tr("Начало"),13,a.mut,true));a.space(form,7);
        LinearLayout r=a.box(true);form.addView(r);
        date=a.button("",false,()->Sheet.date(a,d,newDate->{d=newDate;noDate=false;refresh();}));
        time=a.button("",false,()->Sheet.clock(a,clock,v->{clock=v;noDate=false;noTime=false;refresh();},()->{noTime=true;refresh();}));
        a.fill(r,date);a.gap(r,10);a.fill(r,time);
        noDate=t.date.isEmpty();noTime=t.time.isEmpty();
        strict=check(a.tr("Строгий интервал"),t.strict);
        refresh();
        label(a.tr("Длительность"));a.space(form,7);lengths=a.box(true);form.addView(lengths);lengths();
        LinearLayout twoParent=form;
        LinearLayout two=a.box(true);two.setGravity(Gravity.TOP);form.addView(two);
        LinearLayout left=a.box(false),right=a.box(false);a.fill(two,left);a.gap(two,10);a.fill(two,right);
        form=left;label(a.tr("Приоритет"));priority=spinner(Quick.priorities,t.priority);
        form=right;label(a.tr("Сферы жизни"));TextView areas=a.button(t.area.isEmpty()?a.tr("Выбрать"):a.areaText(t.area),false,()->{});form.addView(areas);
        for(int i=0;i<chosen.length;i++)chosen[i]=t.belongs(Main.areas[i]);
        a.hit(areas,()->{
            boolean[] temp=chosen.clone();
            Sheet sheet=new Sheet(a,a.tr("Сферы жизни"));
            for(int i=0;i<temp.length;i++){
                int n=i;CheckBox b=new CheckBox(dialog.getContext());b.setText(a.tr(Main.areas[i]));b.setTextColor(a.ink);
                b.setMinHeight(a.dp(46));b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.accent));
                b.setChecked(temp[i]);b.setOnCheckedChangeListener((v,on)->temp[n]=on);sheet.body.addView(b);
            }
            sheet.done(a.tr("Применить"),()->{
                chosen=temp;ArrayList<String> l=new ArrayList<>();
                for(int i=0;i<chosen.length;i++)if(chosen[i])l.add(Main.areas[i]);
                t.area=String.join(", ",l);areas.setText(t.area.isEmpty()?a.tr("Выбрать"):a.areaText(t.area));sheet.dialog.dismiss();
            });sheet.show();
        });
        a.space(twoParent,12);
        tags=a.button("",false,()->Tags.choose(a,this));refreshTags();twoParent.addView(tags);
        a.space(twoParent,10);
        project=a.button("",false,()->a.projects.choose(this));twoParent.addView(project);
        parentTask=a.button("",false,()->a.projects.parent(this));parentTask.setBackground(null);parentTask.setTextColor(a.accent);
        twoParent.addView(parentTask);refreshProject();
        fold(root,a.tr("Ещё параметры"),old!=null||!t.kind.equals(Main.kinds[0]));
        extra=form;
        label(a.tr("Тип"));kind=spinner(Main.kinds,t.kind);
        label(a.tr("Статус"));state=spinner(Main.status,t.status);
        if(old==null){
            label(a.tr("Повторять"));
            repeat=spinner(new String[]{a.tr("Один раз"),a.tr("Ежедневно"),a.tr("Через день"),a.tr("Еженедельно"),a.tr("Раз в 2 недели"),a.tr("Ежемесячно"),a.tr("Последний такой день недели месяца")},"");
            repeatOptions=a.box(false);form.addView(repeatOptions);form=repeatOptions;
            updateRepeat=()->repeatOptions.setVisibility(repeat.pos==0?View.GONE:View.VISIBLE);
            updateRepeat.run();label(a.tr("Всего вхождений, включая первое"));
            repeatCount=field("7",a.tr("От 2 до 365"),false);repeatCount.setInputType(InputType.TYPE_CLASS_NUMBER);
        }else if(!t.series.isEmpty())label(a.tr("Изменения затронут только это вхождение"));
        fold(root,a.tr("Заметка и файлы"),!t.note.isEmpty()||!t.files.isEmpty()||t.kind.equals(Main.kinds[3]));
        label(a.tr("Заметка · Markdown"));note=field(t.note,a.tr("Текст, ссылка или [[Название дела]] на отдельной строке"),true);
        a.space(form,10);form.addView(a.button(a.tr("Предпросмотр"),false,()->Notes.preview(a,value(note))));
        a.space(form,10);files=a.text("",14,a.mut,false);form.addView(files);refreshFiles();
        form.addView(a.button(a.tr("Прикрепить файл"),false,()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
            a.startActivityForResult(i,31);
        }));
        form=root;
        if(old!=null){
            if(!t.history.isEmpty())label(a.tr("Переносы\n")+t.history);
            a.space(form,10);form.addView(a.button(a.english?"Create template from saved task":"Шаблон из сохранённого дела",false,()->new Templates(a).single(old)));
            a.space(form,10);form.addView(a.button(a.tr("Повторить как новое дело"),false,()->{a.tasks.add(old.copy(a.day.toString()));finish();}));
            a.space(form,14);TextView trash=a.button(a.tr("В корзину"),false,()->{old.stop(old.start>0?Main.status[2]:old.status);old.trash=true;finish();});trash.setTextColor(a.clay);form.addView(trash);
        }
        a.space(form,32);
        if(compose){
            shell.removeView(bar);bar.removeView(save);
            shell.setOnApplyWindowInsetsListener(null);shell.setBackground(null);
            save.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
            LinearLayout bottom=a.box(false);a.pad(bottom,15,9);bottom.addView(save);shell.addView(bottom);
            new Composer(this,shell).open();return;
        }
        dialog.setContentView(shell);
        if(old==null)title.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|
            (old==null?WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE:WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN));
        dialog.show();shell.setTranslationY(a.dp(60));shell.setAlpha(.2f);shell.animate().translationY(0).alpha(1).setDuration(220).start();
    }
    void refreshFiles(){
        files.setVisibility(t.files.isEmpty()?View.GONE:View.VISIBLE);a.pad(files,4,14);files.setText(t.files.isEmpty()?"":a.tr("Открыть вложение ↗"));
        a.hit(files,()->{
            if(t.files.isEmpty())return;
            String[] u=t.files.split("\n");
            Sheet.select(a,a.tr("Открыть файл"),u,-1,i->{
                try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u[i])).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
                catch(Exception e){a.toast(a.tr("Не удалось открыть файл"));}
            });
        });
    }
    void attached(Uri u){
        if(u==null||!"content".equals(u.getScheme())||!dialog.isShowing())return;
        try{
            a.getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            t.files+=(t.files.isEmpty()?"":"\n")+u;refreshFiles();
        }catch(Exception e){a.toast(a.tr("Нет постоянного доступа к файлу"));}
    }
    String dateValue(){return noDate?"":d.toString();}
    String timeValue(){return noDate||noTime?"":clock.format(DateTimeFormatter.ofPattern("HH:mm",Locale.US));}
    boolean shifted(){return old!=null&&!old.date.isEmpty()&&(!old.date.equals(dateValue())||(!old.time.isEmpty()&&!old.time.equals(timeValue())));}
    void refresh(){
        dates();
        date.setText(noDate?a.tr("Выбрать дату"):a.fmt(d,"d MMM yyyy"));
        time.setText(timeValue().isEmpty()?a.tr("Без времени"):timeValue());
        time.setEnabled(!noDate);time.setAlpha(time.isEnabled()?1f:.5f);
        strict.setVisibility(timeValue().isEmpty()?View.GONE:View.VISIBLE);
        strict.setEnabled(!timeValue().isEmpty());
    }
    String value(EditText v){return v.getText().toString().trim();}
    void submit(){submit(null);}
    void submit(Task.Slot restore){
        if(value(title).isEmpty()){title.setError(a.tr("Введите название"));title.requestFocus();return;}
        int count=1,rule=repeat==null?0:repeat.getSelectedItemPosition();
        if(rule>0){
            if(dateValue().isEmpty()){a.toast(a.tr("Для повторения нужна дата"));return;}
            try{count=Integer.parseInt(value(repeatCount));}catch(Exception e){count=0;}
            if(count<2||count>365){if(extra.getVisibility()!=View.VISIBLE)((ViewGroup)extra.getParent()).getChildAt(0).performClick();repeatCount.requestFocus();a.toast(a.tr("Укажите от 2 до 365 вхождений"));return;}
            t.series=UUID.randomUUID().toString();
        }
        if(restore!=null){
            t.undoMove(restore);
            d=restore.day;
        }else if(shifted()){
            if(t.start>0){t.stop(Main.status[2]);state.pos=2;}
            t.move(dateValue(),timeValue());
        }else{t.date=dateValue();t.time=timeValue();}
        t.title=value(title);t.note=value(note);Projects.moveBranch(a,old,t);if(restore==null)t.strict=strict.isEnabled()&&strict.isChecked();
        t.priority=(String)priority.getSelectedItem();t.kind=(String)kind.getSelectedItem();t.status=(String)state.getSelectedItem();
        if(t.start>0&&!t.status.equals(Main.status[1]))t.stop(t.status);
        if(!t.done())t.completedOn="";
        else if(old==null||!old.done())t.completedOn=LocalDate.now().toString();
        Tags.remember(a,t,old);
        if(old!=null)a.tasks.set(a.tasks.indexOf(old),t);
        else{
            a.tasks.add(t);
            for(int i=1;i<count;i++)a.tasks.add(t.copy(Task.repeat(d,rule,i).toString()));
        }
        if(a.tab==2&&a.scope.equals("Шаблоны")){a.scope="Все";a.filter="";a.tagFilter="";}
        if(a.projects.active()&&!t.project.isEmpty()){a.projects.path=t.project;a.projects.collapsed.remove(t.parentId);}
        else if(t.date.isEmpty()){a.tab=2;a.scope="Входящие";a.filter="";}
        else if(restore!=null||a.tab==1||!t.date.equals(a.today)){a.day=d;a.tab=1;a.filter="";}
        finish();
    }
    void finish(){dialog.dismiss();a.changed();}
}
