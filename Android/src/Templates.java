package io.simaprivet.planner;

import android.widget.*;
import android.view.*;
import android.text.InputFilter;
import java.time.*;
import java.util.*;
import java.util.stream.*;
import org.json.*;
import static io.simaprivet.planner.PlanTemplate.*;

final class Templates {
    final Main a;
    final List<PlanTemplate> library;
    String tr(String ru,String en){return a.english?en:ru;}
    String type(int k){return new String[]{tr("Дело","Task"),a.tr("День"),a.tr("Неделя"),a.tr("Проект")}[k];}
    Templates(Main a){
        this.a=a;
        try{library=decode(a.prefs.getString("templates","[]"));}
        catch(Exception ex){throw new IllegalStateException(ex);}
    }
    boolean store(List<PlanTemplate> next){
        try{
            JSONArray list=new JSONArray();
            for(PlanTemplate p:next)list.put(p.encode());
            String raw=list.toString();
            if(raw.getBytes("UTF-8").length>2*1024*1024)throw new JSONException("Too large");
            decode(raw);
            a.prefs.edit().putString("templates",raw).apply();
            library.clear();library.addAll(next);
            return true;
        }catch(Exception e){a.toast(tr("Не удалось сохранить. Проверьте размер шаблонов.","Could not save. Check template size."));return false;}
    }
    void show(LinearLayout host,Sheet modal){
        Runnable close=()->{if(modal!=null)modal.dialog.dismiss();};
        host.addView(a.button(tr("＋  Создать шаблон","＋  Create template"),true,()->{close.run();create();}));
        a.space(host,12);
        if(library.isEmpty()){
            host.addView(a.text(tr("Сохраните дело или расписание, чтобы повторять их в другие дни.","Save a task or schedule to use on other days."),14,a.mut,false));
            a.space(host,14);
        }
        for(PlanTemplate p:library){
            LinearLayout card=a.panel(host),row=a.box(true);card.addView(row);
            LinearLayout info=a.box(false);a.fill(row,info);
            info.addView(a.text(p.name,17,a.ink,true));a.space(info,5);
            int minutes=p.rows.stream().mapToInt(t->t.minutes).sum();
            info.addView(a.text(type(p.kind)+"  ·  "+p.rows.size()+tr(" зап."," entries")+
                (minutes>0?"  ·  "+Quick.length(a,minutes):""),13,a.mut,false));
            TextView arrow=a.text("›",24,a.accent,true);row.addView(arrow);
            a.hit(card,()->{close.run();details(p);});
        }
        if(modal!=null)return;
        Map<String,Set<String>> days=new HashMap<>();
        Map<String,Task> latest=new HashMap<>();
        for(Task t:a.tasks){
            if(t.trash||t.date.isEmpty()||t.date.compareTo(a.today)>0||t.status.equals(Main.status[4])||t.kind.equals(Main.kinds[3]))continue;
            String key=t.title.trim().toLowerCase(Locale.ROOT);
            days.computeIfAbsent(key,k->new HashSet<>()).add(t.date);
            if(!latest.containsKey(key)||latest.get(key).date.compareTo(t.date)<0)latest.put(key,t);
        }
        for(PlanTemplate p:library)if(p.kind==TASK)latest.remove(p.rows.get(0).title.trim().toLowerCase(Locale.ROOT));
        List<String> frequent=latest.keySet().stream().filter(k->days.get(k).size()>=3)
            .sorted(Comparator.comparingInt((String k)->-days.get(k).size()).thenComparing(k->k)).limit(3).collect(Collectors.toList());
        if(!frequent.isEmpty())a.caption(host,tr("Частые занятия","Frequent activities"));
        for(String key:frequent){
            Task t=latest.get(key);
            host.addView(a.button("＋  "+t.title,false,()->single(t)));a.space(host,8);
        }
    }
    void open(){
        Sheet s=new Sheet(a,tr("Шаблоны","Templates"));
        show(s.body,s);s.show();
    }
    void details(PlanTemplate p){
        Sheet s=new Sheet(a,p.name);
        s.explain(type(p.kind)+tr("  ·  Записей — ","  ·  Entries — ")+p.rows.size());
        s.add(a.button(tr("Выбрать дату","Choose date"),true,()->{s.dialog.dismiss();use(p,a.day);}));
        s.add(a.button(tr("Изменить шаблон","Edit template"),false,()->{s.dialog.dismiss();review(p,true,p);}));
        TextView remove=a.button(tr("Удалить шаблон","Delete template"),false,()->a.ask(
            tr("Удалить шаблон?","Delete template?"),tr("Дела в календаре останутся.","Calendar entries will stay."),()->{
                List<PlanTemplate> next=new ArrayList<>(library);next.remove(p);
                if(store(next)){s.dialog.dismiss();a.render(0,true);}
            }));
        remove.setTextColor(a.clay);s.add(remove);s.show();
    }
    List<Task> available(){
        return a.tasks.stream().filter(t->!t.trash&&!t.status.equals(Main.status[4])).sorted(Task.ORDER).collect(Collectors.toList());
    }
    void single(Task task){
        LocalDate anchor=task.date.isEmpty()?a.day:LocalDate.parse(task.date);
        review(new PlanTemplate(TASK,task.title,anchor,Collections.singletonList(task)),true,null);
    }
    void create(){
        Sheet.select(a,tr("Источник шаблона","Template source"),new String[]{type(TASK),type(DAY),type(WEEK),type(PROJECT)},-1,k->{
            if(k==TASK){
                List<Task> items=available();Collections.reverse(items);
                if(items.isEmpty()){empty();return;}
                String[] choices=items.stream().map(t->t.title+"  ·  "+(t.date.isEmpty()?a.tr("Без даты"):t.date+" "+t.time)).toArray(String[]::new);
                Sheet.select(a,tr("Выберите дело","Select task"),choices,-1,i->single(items.get(i)));
            }else if(k==PROJECT){
                String[] paths=Projects.catalog(a).toArray(new String[0]);
                if(paths.length==0){empty();return;}
                Sheet.select(a,a.tr("Исходный проект"),paths,-1,i->{
                    String root=paths[i];
                    List<Task> items=available().stream().filter(t->Projects.within(Projects.clean(t.project),root)).collect(Collectors.toList());
                    if(items.isEmpty()){empty();return;}
                    LocalDate start=items.stream().filter(t->!t.date.isEmpty()).map(t->LocalDate.parse(t.date)).findFirst().orElse(a.day);
                    PlanTemplate p=new PlanTemplate(PROJECT,Projects.leaf(root),start,items);p.root=root;
                    review(p,true,null);
                });
            }else Sheet.date(a,a.day,date->{
                LocalDate start=k==DAY?date:date.with(DayOfWeek.MONDAY);
                String end=start.plusDays(k==DAY?1:7).toString();
                List<Task> items=available().stream().filter(t->t.date.compareTo(start.toString())>=0&&t.date.compareTo(end)<0).collect(Collectors.toList());
                if(items.isEmpty()){empty();return;}
                review(new PlanTemplate(k,type(k)+" · "+a.fmt(start,"d MMM"),start,items),true,null);
            });
        });
    }
    void empty(){a.toast(a.tr("Здесь пока нет дел для копирования"));}
    void use(PlanTemplate p,LocalDate initial){
        Sheet.date(a,initial,date->{
            if(p.kind==PROJECT){
                Sheet s=new Sheet(a,a.tr("Копия проекта"));
                EditText input=Sheet.input(a,a.tr("Название проекта"));input.setSingleLine(true);s.add(input);
                s.done(a.tr("Далее"),()->{
                    String project=input.getText().toString().trim();
                    if(project.isEmpty()||project.contains("/")){s.fail(a.tr("Введите название без /"));return;}
                    if(Projects.catalog(a).stream().anyMatch(x->x.equalsIgnoreCase(project))){
                        s.fail(tr("Такой проект уже есть","Project already exists"));return;
                    }
                    s.dialog.dismiss();draft(p,date,project);
                });s.show();
            }else draft(p,date,p.root);
        });
    }
    void draft(PlanTemplate p,LocalDate date,String project){
        PlanTemplate shifted=new PlanTemplate(p.kind,p.name,date,p.copy(p.rows,date,project,false));
        shifted.root=project;review(shifted,false,null);
    }
    void review(PlanTemplate p,boolean saving,PlanTemplate original){
        // Edit detached rows so closing the preview cannot modify a task or the library.
        List<Task> rows=p.copy(p.rows,p.anchor,p.root,false);
        Sheet s=new Sheet(a,saving?tr("Шаблон","Template"):tr("Предпросмотр","Preview"));
        EditText name=Sheet.input(a,tr("Название шаблона","Template name"));
        if(saving){
            name.setSingleLine(true);name.setText(p.name);s.add(name);
            if(rows.stream().anyMatch(t->!t.files.isEmpty()))
                s.explain(tr("Вложения останутся только в исходных делах.","Attachments stay with the original tasks."));
        }else s.explain(p.name+(p.kind==PROJECT?"  →  "+p.root:""));
        if(p.kind==WEEK)s.explain(tr("Первый день расписания — ","Schedule starts on ")+a.fmt(p.anchor,"EEE, d MMM yyyy"));
        if(!saving)s.explain(tr("Снимите отметки с лишних дел. Нажмите на время, чтобы изменить его.","Uncheck unwanted items. Tap a time to change it."));
        List<CheckBox> checks=new ArrayList<>();
        List<TextView> times=new ArrayList<>(),warnings=new ArrayList<>();
        TextView submit=a.button("",true,()->{});
        List<Task> selected=new ArrayList<>();
        Set<Task> overlaps=new HashSet<>();
        Runnable refresh=()->{
            selected.clear();overlaps.clear();
            for(int i=0;i<rows.size();i++)if(checks.get(i).isChecked())selected.add(rows.get(i));
            for(int i=0;i<rows.size();i++){
                Task t=rows.get(i);
                times.get(i).setText(t.time.isEmpty()?a.tr("Без времени"):t.time);
                String message="";
                if(!saving){
                    Task busy=null;
                    for(Task other:a.tasks){
                        if(duplicate(t,other)){message=tr("Уже есть в плане","Already scheduled");break;}
                        if(busy==null&&checks.get(i).isChecked()&&conflict(t,other))busy=other;
                    }
                    if(message.isEmpty()&&checks.get(i).isChecked()){
                        if(busy==null)for(Task other:selected)if(conflict(t,other)){busy=other;break;}
                        if(busy!=null)message=tr("Пересечение · ","Overlaps · ")+busy.title+"  "+busy.time;
                    }
                    if(!message.isEmpty()&&checks.get(i).isChecked())overlaps.add(t);
                }
                TextView warning=warnings.get(i);warning.setText(message);
                warning.setVisibility(message.isEmpty()?View.GONE:View.VISIBLE);
            }
            submit.setText((saving?a.tr("Сохранить"):tr("Добавить","Add"))+"  ·  "+selected.size());
            submit.setEnabled(!selected.isEmpty());submit.setAlpha(selected.isEmpty()?.4f:1f);
        };
        String last=null;
        List<Task> included=new ArrayList<>();
        for(Task t:rows){
            if(!t.date.equals(last)){
                last=t.date;a.caption(s.body,last.isEmpty()?a.tr("Без даты"):a.fmt(LocalDate.parse(last),"EEE, d MMM yyyy"));
            }
            LinearLayout row=a.box(true);
            CheckBox b=new CheckBox(a);b.setText(t.title);b.setTextColor(a.ink);b.setTextSize(15);b.setMinHeight(a.dp(48));
            b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.accent));
            b.setChecked(saving||(a.tasks.stream().noneMatch(o->duplicate(t,o))&&included.stream().noneMatch(o->duplicate(t,o))));
            if(b.isChecked())included.add(t);
            checks.add(b);a.fill(row,b);a.gap(row,6);
            TextView time=a.button("",false,()->Sheet.clock(a,t.time.isEmpty()?LocalTime.of(9,0):LocalTime.parse(t.time),
                value->{t.time=value.toString();b.setChecked(true);refresh.run();},
                ()->{t.time="";t.strict=false;b.setChecked(true);refresh.run();}));
            times.add(time);
            if(!t.date.isEmpty())row.addView(time);
            s.body.addView(row);
            String info=Stream.of(t.minutes>0?Quick.length(a,t.minutes):"",t.project,Tags.display(t.tags)).filter(x->!x.isEmpty()).collect(Collectors.joining(" · "));
            if(!info.isEmpty())s.body.addView(a.text(info,13,a.mut,false));
            TextView warning=a.text("",13,a.clay,true);warnings.add(warning);s.body.addView(warning);
            a.space(s.body,10);
            b.setOnCheckedChangeListener((v,on)->refresh.run());
        }
        refresh.run();
        s.body.addView(s.error);a.space(s.body,8);s.body.addView(submit);
        Runnable add=()->{
            if(!s.dialog.isShowing())return;
            List<Task> copies=p.copy(selected,p.anchor,p.root,false);
            List<Task> merged=new ArrayList<>(a.tasks);merged.addAll(copies);
            try{a.db.save(merged);}catch(RuntimeException failure){
                s.fail(tr("Не удалось добавить дела","Could not add entries"));return;
            }
            s.dialog.dismiss();a.tasks.addAll(copies);
            Alerts.schedule(a,a.tasks);AgendaWidget.refresh(a,a.tasks);
            a.filter="";a.tagFilter="";
            if(p.kind==PROJECT){
                a.scope="Проекты";a.tab=2;a.projects.path=p.root;
            }else{
                a.tab=1;a.day=copies.stream().filter(t->!t.date.isEmpty()).map(t->LocalDate.parse(t.date)).findFirst().orElse(p.anchor);
            }
            a.render(0,false);a.toast(tr("Добавлено · ","Added · ")+copies.size());
        };
        a.hit(submit,()->{
            if(selected.isEmpty())return;
            if(!saving){
                refresh.run();
                if(!overlaps.isEmpty())a.ask(tr("Добавить всё равно?","Add anyway?"),
                    tr("Совпадений или пересечений — ","Duplicates or overlaps — ")+overlaps.size()+tr(". Текущие дела останутся без изменений.",". Existing entries will stay unchanged."),add);
                else add.run();
                return;
            }
            String label=name.getText().toString().trim();
            if(label.isEmpty()){name.setError(tr("Введите название","Enter a name"));return;}
            if(library.stream().anyMatch(x->x!=original&&x.name.equalsIgnoreCase(label))){
                name.setError(tr("Такой шаблон уже есть","Template already exists"));return;
            }
            PlanTemplate saved=new PlanTemplate(p.kind,label,p.anchor,p.copy(selected,p.anchor,p.root,true));saved.root=p.root;
            List<PlanTemplate> next=new ArrayList<>(library);next.remove(original);next.add(0,saved);
            if(store(next)){
                s.dialog.dismiss();a.toast(tr("Шаблон сохранён","Template saved"));
                if(a.tab==2&&a.scope.equals("Шаблоны"))a.render(0,false);
            }
        });
        s.show();
    }
}
