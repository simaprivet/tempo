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

final class Extras {
    static void template(Main a){
        String[] names={a.tr("День"),a.tr("Неделя"),a.tr("Проект")};
        Sheet.select(a,a.tr("Скопировать как шаблон"),names,-1,i->{
            if(i<2){
                LocalDate start=i==0?a.day:a.day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                List<Task> source=a.visible().stream().filter(t->!t.date.isEmpty()&&t.date.compareTo(start.toString())>=0&&t.date.compareTo(start.plusDays(i==0?1:7).toString())<0).collect(Collectors.toList());
                copy(a,source,start,null);
            }else{
                String[] projects=a.visible().stream().map(t->t.project).filter(s->!s.isEmpty()).distinct().toArray(String[]::new);
                if(projects.length==0){a.toast(a.tr("Сначала укажите проект в карточке дела"));return;}
                Sheet.select(a,a.tr("Исходный проект"),projects,-1,k->{
                    String name=projects[k];
                    List<Task> source=a.visible().stream().filter(t->t.project.equals(name)||t.project.startsWith(name+"/")).collect(Collectors.toList());
                    Sheet s=new Sheet(a,a.tr("Копия проекта"));EditText input=Sheet.input(a,a.tr("Название проекта"));
                    s.add(input);
                    s.done(a.tr("Далее"),()->{
                        String fresh=input.getText().toString().trim();if(fresh.isEmpty()||fresh.contains("/")){a.toast(a.tr("Введите название без /"));return;}
                        LocalDate start=source.stream().filter(t->!t.date.isEmpty()).map(t->LocalDate.parse(t.date)).min(LocalDate::compareTo).orElse(a.day);
                        s.dialog.dismiss();copy(a,source,start,new String[]{name,fresh});
                    });s.show();
                });
            }
        });
    }
    static void copy(Main a,List<Task> source,LocalDate start,String[] rename){
        if(source.isEmpty()){a.toast(a.tr("Здесь пока нет дел для копирования"));return;}
        LocalDate next=a.day.plusDays(1);
        Sheet.date(a,next,dest->{
            long days=ChronoUnit.DAYS.between(start,dest);
            a.ask(a.tr("Добавить дел: ")+source.size()+"?",a.tr("Начало копии · ")+a.fmt(dest,"d MMMM yyyy")+a.tr(". Существующие записи сохранятся, возможны пересечения."),()->{
                for(Task x:source){
                    Task t=x.copy(x.date.isEmpty()?"":LocalDate.parse(x.date).plusDays(days).toString());
                    if(rename!=null)t.project=rename[1]+x.project.substring(rename[0].length());
                    t.series="";a.tasks.add(t);
                }
                a.day=dest;a.tab=1;a.changed();
            });
        });
    }
    static int streak(Main a,Task habit){
        int count=0;
        List<Task> list=a.visible().stream().filter(x->x.kind.equals("Привычка")&&x.title.equals(habit.title)&&!x.date.isEmpty()&&x.date.compareTo(a.today)<=0).collect(Collectors.toList());
        Collections.reverse(list);
        Set<String> seen=new HashSet<>();
        for(Task x:list){
            if(!x.done()&&x.date.equals(a.today))continue;
            if(!seen.add(x.date))continue;
            if(!x.done())break;
            count++;
        }
        return count;
    }
    static void stats(Main a,Dialog profile){
        LinearLayout l=a.panel(a.page);
        a.caption(l,a.tr("Активность за 12 недель"));
        List<Task> list=a.visible();
        LocalDate first=LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(11);
        for(int i=0;i<7;i++){
            LinearLayout row=a.box(true);l.addView(row);
            row.addView(a.text(a.tr("Пн Вт Ср Чт Пт Сб Вс").split(" ")[i],11,a.mut,false),a.dp(28),a.dp(20));
            for(int j=0;j<12;j++){
                LocalDate d=first.plusDays(i+7*j);
                long count=list.stream().filter(t->t.done()&&t.date.equals(d.toString())).count();
                View cell=new View(a);cell.setBackground(a.bg(count>0?a.accent:0x45978870,4));
                if(count>0)cell.setAlpha(Math.min(1f,.32f+count*.17f));
                if(d.isAfter(LocalDate.now()))cell.setAlpha(.15f);
                cell.setContentDescription(a.fmt(d,"d MMMM")+" · "+count);
                a.hit(cell,()->{profile.dismiss();a.day=d;a.tab=1;a.mode=2;a.render(1,false);});
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,a.dp(16),1);lp.setMargins(a.dp(2),a.dp(2),a.dp(2),a.dp(2));row.addView(cell,lp);
            }
        }
        a.space(l,10);l.addView(a.text(a.tr("Яркость показывает число выполненных дел. Нажмите на день, чтобы открыть его."),13,a.mut,false));
        a.space(l,12);LocalDate month=LocalDate.now().withDayOfMonth(1);
        List<Task> period=list.stream().filter(t->t.date.compareTo(month.toString())>=0&&t.date.compareTo(a.today)<=0&&!t.status.equals(Main.status[4])).collect(Collectors.toList());
        long done=period.stream().filter(Task::done).count();
        a.caption(l,a.tr("С начала месяца"));
        l.addView(a.text(a.tr("Готово ")+done+a.tr(" из ")+period.size()+(period.isEmpty()?"":"   ·   "+(100*done/period.size())+" %"),15,a.ink,true));
        a.space(l,6);
        l.addView(a.text(a.tr("Факт / план    ")+period.stream().mapToLong(Task::elapsed).sum()/60000+" / "+period.stream().mapToInt(t->t.minutes).sum()+a.tr(" мин"),14,a.mut,false));
    }
}
