package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import org.json.*;

public class ScheduleEditTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        LocalDate day=LocalDate.of(2027,1,1);
        Task a=new Task();a.date=day.toString();a.time="11:00";a.title="A";a.note="PRIVATE";a.spent=800;
        Task b=new Task(a.json());b.id="B";
        ScheduleEdit edit=new ScheduleEdit();
        List<Task> saved=Arrays.asList(a,b),rows=Arrays.asList(edit.select(a),edit.select(b));
        JSONObject request=Qwen.request("move",day,day,Collections.emptyList(),rows,0,false);
        ScheduleEdit.prepare(request,rows,"move",day,day,false);
        check(!request.toString().contains("PRIVATE")&&!request.toString().contains(a.id));
        Qwen.Answer answer=ScheduleEdit.parse(new JSONObject("{reply:OK,tasks:[{ref:2,day:tomorrow,time:'13:10',minutes:60}]}"),rows,day,day);
        b.note="updated";List<Task> after=edit.merge(saved,answer.items);
        Task moved=after.get(1);
        check(after.size()==2&&after.get(0)==a&&moved.id.equals(b.id)&&b.time.equals("11:00"));
        check(moved.date.equals("2027-01-02")&&moved.time.equals("13:10")&&moved.minutes==60);
        check(moved.note.equals("updated")&&moved.spent==800&&moved.previous().time.equals("11:00"));
        for(String bad:new String[]{"{ref:3}","{ref:1},{ref:1}","{title:Unknown}","{ref:1,time:'24:00'}"}){
            try{ScheduleEdit.parse(new JSONObject("{reply:OK,tasks:["+bad+"]}"),rows,day,day);throw new AssertionError();}catch(Exception expected){}
        }
        b.time="17:00";
        try{edit.merge(saved,answer.items);throw new AssertionError();}catch(IllegalStateException expected){}
        b.strict=true;check(!ScheduleEdit.eligible(b));
        EditIntent intent=new EditIntent();
        a.title="Чтение";b.title="Чтение";b.strict=false;b.date=day.plusDays(1).toString();
        intent.resolve("Перенеси чтение на завтра в 18:00",saved,day,day,false);
        check(intent.targets.isEmpty()&&intent.options.size()==2);
        intent.resolve("2",saved,day,day,false);
        check(intent.targets.equals(Collections.singletonList(b))&&intent.instruction.contains("18:00"));
        intent.resolve("Сдвинь сегодняшнее чтение на час",saved,day,day,false);
        check(intent.targets.equals(Collections.singletonList(a)));
        b.title="Прогулка";
        intent.resolve("Перенеси прогулку на завтра",saved,day,day,false);
        check(intent.targets.equals(Collections.singletonList(b)));
        intent.resolve("Поменяй местами прогулку и чтение",saved,day,day,false);
        check(intent.targets.size()==2);
        intent.resolve("Добавь чтение на пятницу",saved,day,day,false);
        check(intent.targets.isEmpty()&&intent.question.isEmpty());
        intent.resolve("Перенеси на вечер",saved,day,day,false);
        check(!intent.question.isEmpty());
        intent.resolve("Чтение",saved,day,day,false);
        check(intent.targets.size()==1&&intent.instruction.contains("вечер"));
        System.out.println("Schedule edits OK");
    }
}
