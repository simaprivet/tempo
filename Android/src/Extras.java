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
        String[] names={"День","Неделя","Проект"};
        new AlertDialog.Builder(a,a.light?5:4).setTitle("Скопировать как шаблон").setItems(names,(d,i)->{
            if(i<2){
                LocalDate start=i==0?a.day:a.day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                List<Task> source=a.visible().stream().filter(t->!t.date.isEmpty()&&t.date.compareTo(start.toString())>=0&&t.date.compareTo(start.plusDays(i==0?1:7).toString())<0).collect(Collectors.toList());
                copy(a,source,start,null);
            }else{
                String[] projects=a.visible().stream().map(t->t.project).filter(s->!s.isEmpty()).distinct().toArray(String[]::new);
                if(projects.length==0){a.toast("Сначала укажите проект в карточке дела");return;}
                new AlertDialog.Builder(a,a.light?5:4).setTitle("Исходный проект").setItems(projects,(dd,k)->{
                    String name=projects[k];
                    List<Task> source=a.visible().stream().filter(t->t.project.equals(name)||t.project.startsWith(name+"/")).collect(Collectors.toList());
                    EditText input=new EditText(a);input.setHint("Название нового проекта");
                    new AlertDialog.Builder(a).setTitle("Копия проекта").setView(input).setPositiveButton("Далее",(dlg,b)->{
                        String fresh=input.getText().toString().trim();if(fresh.isEmpty()||fresh.contains("/")){a.toast("Введите название без /");return;}
                        LocalDate start=source.stream().filter(t->!t.date.isEmpty()).map(t->LocalDate.parse(t.date)).min(LocalDate::compareTo).orElse(a.day);
                        copy(a,source,start,new String[]{name,fresh});
                    }).show();
                }).show();
            }
        }).show();
    }
    static void copy(Main a,List<Task> source,LocalDate start,String[] rename){
        if(source.isEmpty()){a.toast("Здесь пока нет дел для копирования");return;}
        LocalDate next=a.day.plusDays(1);
        new DatePickerDialog(a,(v,y,m,n)->{
            LocalDate dest=LocalDate.of(y,m+1,n);long days=ChronoUnit.DAYS.between(start,dest);
            a.ask("Добавить дел: "+source.size()+"?","Начало копии · "+a.fmt(dest,"d MMMM yyyy")+". Существующие записи сохранятся, возможны пересечения.",()->{
                for(Task x:source){
                    Task t=x.copy(x.date.isEmpty()?"":LocalDate.parse(x.date).plusDays(days).toString());
                    if(rename!=null)t.project=rename[1]+x.project.substring(rename[0].length());
                    t.series="";a.tasks.add(t);
                }
                a.day=dest;a.tab=1;a.changed();
            });
        },next.getYear(),next.getMonthValue()-1,next.getDayOfMonth()).show();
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
    static void stats(Main a){
        LinearLayout l=a.panel(a.page);
        a.caption(l,"Активность за 12 недель");
        List<Task> list=a.visible();
        LocalDate first=LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(11);
        for(int i=0;i<7;i++){
            LinearLayout row=a.box(true);l.addView(row);
            row.addView(a.text("Пн Вт Ср Чт Пт Сб Вс".split(" ")[i],11,a.mut,false),a.dp(28),a.dp(20));
            for(int j=0;j<12;j++){
                LocalDate d=first.plusDays(i+7*j);
                long count=list.stream().filter(t->t.done()&&t.date.equals(d.toString())).count();
                View cell=new View(a);cell.setBackground(a.bg(count>0?a.accent:0x45978870,4));
                if(count>0)cell.setAlpha(Math.min(1f,.32f+count*.17f));
                if(d.isAfter(LocalDate.now()))cell.setAlpha(.15f);
                cell.setContentDescription(a.fmt(d,"d MMMM")+" · "+count);
                a.hit(cell,()->{a.day=d;a.tab=1;a.mode=0;a.render(1,false);});
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,a.dp(16),1);lp.setMargins(a.dp(2),a.dp(2),a.dp(2),a.dp(2));row.addView(cell,lp);
            }
        }
        a.space(l,10);l.addView(a.text("Яркость показывает число выполненных дел. Нажмите на день, чтобы открыть его.",13,a.mut,false));
        a.space(l,12);LocalDate month=LocalDate.now().withDayOfMonth(1);
        List<Task> period=list.stream().filter(t->t.date.compareTo(month.toString())>=0&&t.date.compareTo(a.today)<=0&&!t.status.equals(Main.status[4])).collect(Collectors.toList());
        long done=period.stream().filter(Task::done).count();
        a.caption(l,"С начала месяца");
        l.addView(a.text("Готово "+done+" из "+period.size()+(period.isEmpty()?"":"   ·   "+(100*done/period.size())+" %"),15,a.ink,true));
        a.space(l,6);
        l.addView(a.text("Факт / план    "+period.stream().mapToLong(Task::elapsed).sum()/60000+" / "+period.stream().mapToInt(t->t.minutes).sum()+" мин",14,a.mut,false));
    }
}
