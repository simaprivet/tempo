package io.simaprivet.planner;

import java.util.*;

public class DayOrderTest {
    static Task task(String time,int minutes){
        Task t=new Task();t.date="2027-01-05";t.time=time;t.minutes=minutes;return t;
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Task a=task("08:00",30),b=task("08:40",60),c=task("09:40",30),d=task("10:10",10);
        List<Task> rows=Arrays.asList(a,b,c,d);
        DayOrder order=DayOrder.preview(rows,0,2);
        check(order.order.equals(Arrays.asList(b,c,a,d))&&a.time.equals("08:00"));
        order.apply(rows);
        check(b.time.equals("08:00")&&c.time.equals("09:10")&&a.time.equals("09:40")&&d.time.equals("10:10"));
        DayOrder.preview(order.order,2,0).apply(rows);
        check(a.time.equals("08:00")&&b.time.equals("08:40")&&c.time.equals("09:40"));
        b.strict=true;check(DayOrder.preview(rows,0,2)==null);b.strict=false;
        b.start=123;check(DayOrder.preview(rows,0,1)==null);b.start=0;
        b.status="Выполнено";check(DayOrder.preview(rows,1,2)==null);b.status="Запланировано";
        b.time="08:10";check(DayOrder.preview(rows,0,1)==null);
        check(DayOrder.preview(Arrays.asList(task("23:00",30),task("23:30",90)),0,1)==null);
        Task x=task("",30),y=task("",15),z=task("",60);
        List<Task> all=Arrays.asList(x,a,y,b,z);
        DayOrder.preview(Arrays.asList(x,y,z),2,0).apply(all);
        check(all.equals(Arrays.asList(z,a,x,b,y))&&z.time.isEmpty());
        System.out.println("Day order tests OK");
    }
}
