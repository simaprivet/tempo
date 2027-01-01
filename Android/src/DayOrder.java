package io.simaprivet.planner;

import java.time.*;
import java.util.*;

final class DayOrder {
    final List<Task> order;
    final Map<Task,String> times=new HashMap<>();

    private DayOrder(List<Task> rows,int from,int to){
        order=new ArrayList<>(rows);
        order.add(to,order.remove(from));
    }
    static boolean fixed(Task t){
        return !t.open()||t.start>0||(!t.time.isEmpty()&&t.strict);
    }
    static int minute(Task t){return LocalTime.parse(t.time).toSecondOfDay()/60;}
    static int length(Task t){return Math.max(1,t.minutes);}

    // Breaks belong to the boundaries between slots. Durations travel with the tasks.
    static DayOrder preview(List<Task> rows,int from,int to){
        DayOrder result=new DayOrder(rows,from,to);
        if(from==to)return result;
        int first=Math.min(from,to),last=Math.max(from,to);
        Task head=rows.get(first);
        boolean timed=!head.time.isEmpty();
        int cursor=timed?minute(head):0;
        for(int i=first;i<=last;i++){
            Task old=rows.get(i),next=result.order.get(i);
            if(fixed(old)||!head.date.equals(old.date)||timed==old.time.isEmpty())return null;
            if(!timed)continue;
            if(cursor>=1440)return null;
            result.times.put(next,LocalTime.of(cursor/60,cursor%60).toString());
            cursor+=length(next);
            if(i<last){
                Task following=rows.get(i+1);
                if(following.time.isEmpty())return null;
                int gap=minute(following)-minute(old)-length(old);
                if(gap<0)return null;
                cursor+=gap;
            }
        }
        // Do not introduce a new overlap with an appointment outside the moved range.
        if(timed){
            if(first>0&&minute(rows.get(first-1))+length(rows.get(first-1))>minute(head))return null;
            if(last+1<rows.size()&&cursor>minute(rows.get(last+1)))return null;
        }
        return result;
    }
    void apply(List<Task> all){
        Set<Task> selected=new HashSet<>(order);
        if(!all.containsAll(selected))throw new IllegalStateException();
        if(times.isEmpty()){
            int pos=0;
            for(int i=0;i<all.size();i++)if(selected.contains(all.get(i)))all.set(i,order.get(pos++));
        }else times.forEach((task,time)->task.time=time);
    }
}
