package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import org.json.*;

final class Task {
    String id=UUID.randomUUID().toString(),title="",date="",time="",area="",note="",tags="",project="",history="",files="",series="",kind="Задача",priority="Обычный",status="Запланировано";
    String completedOn="";
    int minutes=30;
    boolean strict,trash;
    long spent,start;
    Task(){}
    Task(String raw){
        try {
            JSONObject j=new JSONObject(raw);
            for(java.lang.reflect.Field f:Task.class.getDeclaredFields()){
                if(java.lang.reflect.Modifier.isStatic(f.getModifiers())||!j.has(f.getName()))continue;
                if(f.getType()==long.class)f.setLong(this,j.getLong(f.getName()));
                else f.set(this,j.get(f.getName()));
            }
        } catch(Exception e){throw new IllegalArgumentException(e);}
    }
    String json(){
        JSONObject j=new JSONObject();
        try{
            for(java.lang.reflect.Field f:Task.class.getDeclaredFields())
                if(!java.lang.reflect.Modifier.isStatic(f.getModifiers()))j.put(f.getName(),f.get(this));
        }catch(Exception e){throw new IllegalStateException(e);}
        return j.toString();
    }
    boolean done(){return status.equals("Выполнено");}
    boolean open(){return !trash&&!done()&&!status.equals("Отменено");}
    boolean belongs(String a){return a.isEmpty()||Arrays.asList(area.split(", ")).contains(a);}
    long at(){return time.isEmpty()||date.isEmpty()?Long.MAX_VALUE:LocalDateTime.parse(date+"T"+time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();}
    long elapsed(){return spent+(start==0?0:Math.max(0,System.currentTimeMillis()-start));}
    void stop(String next){
        boolean wasDone=done();
        spent=elapsed();start=0;status=next;
        if(!done())completedOn="";
        else if(!wasDone)completedOn=LocalDate.now().toString();
    }
    void move(String d,String t,String why){
        history+=LocalDate.now()+"  ·  "+date+" "+time+" → "+d+" "+t+"  ·  "+why+"\n";
        date=d;time=t;
    }
    Task copy(String d){
        Task t=new Task(json());t.id=UUID.randomUUID().toString();t.date=d;t.history="";
        t.status="Запланировано";t.completedOn="";t.start=t.spent=0;t.trash=false;return t;
    }
    static final Comparator<Task> ORDER=Comparator.comparing((Task t)->t.date).thenComparing(t->t.time.isEmpty()?"99":t.time);
    static LocalDate repeat(LocalDate d,int rule,int i){
        switch(rule){
            case 1:return d.plusDays(i);
            case 2:return d.plusDays(i*2);
            case 3:return d.plusWeeks(i);
            case 4:return d.plusWeeks(i*2);
            case 5:return d.plusMonths(i);
            case 6:return d.plusMonths(i).with(java.time.temporal.TemporalAdjusters.lastInMonth(d.getDayOfWeek()));
            default:return d;
        }
    }
}
