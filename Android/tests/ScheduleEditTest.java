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
        String raw="Задержался на два часа, перестрой оставшийся день, тренировку обязательно оставь";
        check(DayPlanner.replan(raw)&&DayPlanner.replan("Перепланируй остаток дня"));
        check(!DayPlanner.replan("Перенеси чтение на завтра")&&!DayPlanner.replan("Сдвинь чтение на день"));
        a.title="Тренировка";check(DayPlanner.keep(raw,a));
        b.title="Reading";check(!DayPlanner.keep(raw,b));
        b.date=a.date;b.strict=true;b.note="secret";b.time="11:15";
        Task run=new Task(a.json());run.id="run";run.start=1;
        Task done=new Task(a.json());done.id="done";done.status=Main.status[3];done.time="09:00";
        Task night=new Task(a.json());night.id="night";night.date=day.minusDays(1).toString();night.time="23:45";
        List<Task> all=Arrays.asList(a,b,run,done,night);
        check(DayPlanner.remaining(all,day).equals(Collections.singletonList(a)));
        JSONArray intervals=DayPlanner.busy(all,Collections.emptyList(),day,1);
        check(intervals.length()==2&&intervals.getString(1).endsWith("11:45")&&intervals.getString(0).endsWith("00:15"));
        check(DayPlanner.busy(Arrays.asList(a,b),Collections.singletonList(a),day,1).getString(0).contains("11:15"));
        request=Qwen.request("plan",day,day,Collections.emptyList(),Collections.emptyList(),0,false);
        DayPlanner.attach(request,intervals,day.atTime(10,0),true);
        check(!request.toString().contains("Reading")&&!request.toString().contains("secret")&&request.toString().contains("11:45"));
        Task patch=new Task(a.json());LocalDateTime now=day.atTime(12,0);
        check(!DayPlanner.valid(all,Arrays.asList(patch),now));
        patch.time="14:00";check(DayPlanner.valid(all,Arrays.asList(patch),now));
        patch.minutes--;check(!DayPlanner.valid(all,Arrays.asList(patch),now));
        patch.minutes++;patch.time="23:50";check(!DayPlanner.valid(all,Arrays.asList(patch),now));
        patch.time="14:00";patch.date=day.plusDays(1).toString();check(!DayPlanner.valid(all,Arrays.asList(patch),now));
        check(DayPlanner.target("на следующую неделю",day,day).equals(day.plusDays(3)));
        check(DayPlanner.target("в субботу",day,day).equals(day.plusDays(1)));
        check(DayPlanner.smallTalk("Привет!")&&!DayPlanner.smallTalk("Привет, составь план"));
        request=Qwen.request("после 17:00",day,day,Arrays.asList("Перестрой день","Когда ты освободишься?"),rows,0,false);
        ScheduleEdit.prepare(request,rows,"после 17:00",day,day,false);
        JSONArray chat=request.getJSONArray("messages");
        check(chat.length()==4&&chat.getJSONObject(2).getString("content").contains("освободишься")&&chat.getJSONObject(3).getString("content").contains("17:00"));
        System.out.println("Schedule edits OK");
    }
}
