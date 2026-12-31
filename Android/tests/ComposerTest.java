package io.simaprivet.planner;

public class ComposerTest {
    static void check(String line,String title,String time,int minutes){
        Task t=Composer.parse(line,35);
        if(!title.equals(t.title)||!time.equals(t.time)||minutes!=t.minutes)throw new AssertionError(line);
    }
    public static void main(String[] args){
        check("17:00 Английский 1 ч","Английский","17:00",60);
        check("  9:05 Чтение 20 минут  ","Чтение","09:05",20);
        check("Занятие 12","Занятие 12","",35);
        check("Training 45 min","Training","",45);
        check("23:45 Звонок","Звонок","23:45",35);
        for(String invalid:new String[]{"25:00 Дело","9:60 Дело","Дело 0 мин","Дело 25 ч"}){
            try{Composer.parse(invalid,30);throw new AssertionError(invalid);}
            catch(IllegalArgumentException|java.time.DateTimeException expected){}
        }
        System.out.println("Composer tests OK");
    }
}
