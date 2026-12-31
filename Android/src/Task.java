package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import org.json.*;

final class Task {
    String id=UUID.randomUUID().toString(),title="",date="",time="",area="",note="",tags="",project="",history="",files="",series="",kind="Задача",priority="Обычный",status="Запланировано";
    String completedOn="",previousSlots="";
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
            if(!j.has("previousSlots"))importOldMoves();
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
    // The audit log is readable text. Store undo positions separately, newest first.
    static final class Slot {
        final LocalDate day;
        final String time;
        final boolean strict;
        Slot(String date,String time,boolean strict){
            day=LocalDate.parse(date);
            this.time=time.isEmpty()?"":LocalTime.parse(time).toString();
            this.strict=strict&&!time.isEmpty();
        }
    }
    void remember(String date,String time,boolean strict){
        if(!date.isEmpty())previousSlots=date+"|"+time+"|"+strict+"\n"+previousSlots;
    }
    void importOldMoves(){
        // Up to 0.6.0 moves were stored only as ISO dates/times followed by a free-form reason.
        java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "(?m)^\\d{4}-\\d{2}-\\d{2}  ·  (\\d{4}-\\d{2}-\\d{2}) ((?:\\d{2}:\\d{2})?) → ").matcher(history);
        while(m.find()){
            try{
                Slot old=new Slot(m.group(1),m.group(2),strict);
                remember(old.day.toString(),old.time,old.strict);
            }catch(DateTimeException ignored){}
        }
    }
    Slot previous(){
        if(previousSlots.isEmpty())return null;
        String[] parts=previousSlots.split("\n",2)[0].split("\\|",-1);
        if(parts.length!=3)return null;
        try{return new Slot(parts[0],parts[1],Boolean.parseBoolean(parts[2]));}
        catch(DateTimeException invalid){return null;}
    }
    void undoMove(Slot slot){
        int end=previousSlots.indexOf('\n');
        previousSlots=end<0?"":previousSlots.substring(end+1);
        history+=LocalDate.now()+"  ·  ↶ "+date+" "+time+" → "+slot.day+" "+slot.time+"\n";
        date=slot.day.toString();time=slot.time;strict=slot.strict;
    }
    void move(String d,String t,String why){
        remember(date,time,strict);
        history+=LocalDate.now()+"  ·  "+date+" "+time+" → "+d+" "+t+"  ·  "+why+"\n";
        date=d;time=t;
    }
    Task copy(String d){
        Task t=new Task(json());t.id=UUID.randomUUID().toString();t.date=d;t.history="";t.previousSlots="";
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
