package io.simaprivet.planner;

import java.time.LocalDate;
import java.util.*;
import static io.simaprivet.planner.Streak.State.*;

public class StreakTest {
    public static void main(String[] args){
        // Compare every two-week calendar to an independent, day-by-day counter.
        LocalDate first=LocalDate.of(2024,2,24);
        for(int mask=0;mask<16384;mask++){
            Set<String> dates=new HashSet<>();
            int count=0,misses=0;
            Streak.State expected=WAITING;
            for(int i=0;i<14;i++){
                if((mask&(1<<i))!=0){
                    dates.add(first.plusDays(i).toString());
                    if(misses==1&&count>0)expected=RECOVERED;
                    else {count++;expected=EARNED;}
                    misses=0;
                }else if(i==13){
                    expected=misses==1&&count>0?AT_RISK:WAITING;
                }else{
                    misses++;
                    if(misses>1)count=0;
                    expected=WAITING;
                }
            }
            LocalDate today=first.plusDays(13);
            Streak actual=Streak.at(dates,today);
            if(actual.count!=count||actual.state!=expected)
                throw new AssertionError(mask+" "+actual.state+" "+actual.count);
        }
        System.out.println("16384 calendars passed");
    }
}
