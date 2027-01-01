package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import org.json.*;

public class AssistantMemoryTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Task task(String title,LocalDate d){
        Task t=new Task();t.title=title;t.date=d.toString();t.time="09:00";
        t.note=t.files=t.tags=t.history=t.project="PRIVATE";return t;
    }
    public static void main(String[] args)throws Exception{
        LocalDate now=LocalDate.of(2026,12,31);
        String query="Составь на следующий день план на основе предыдущих расписаний";
        check(AssistantMemory.wantsHistory(query)&&AssistantMemory.singleTomorrow(query));
        check(AssistantMemory.target(query,now,now.minusDays(2)).equals(LocalDate.of(2027,1,1)));
        check(!AssistantMemory.wantsHistory("Добавь чтение на завтра"));
        check(!AssistantMemory.wantsHistory("Не учитывай предыдущие планы"));
        check(!AssistantMemory.wantsHistory("Перенеси вчерашние дела на завтра"));
        check(AssistantMemory.wantsHistory("Make a plan for tomorrow based on my previous schedules"));
        check(AssistantMemory.REMEMBER.matcher("Запомни, что я учусь после 16:00").matches());
        Task last=task("Чтение",now.minusDays(1));last.time="18:00";last.status="Выполнено";
        Task earlier=task("чтение",now.minusDays(3));
        List<Task> data=new ArrayList<>(Arrays.asList(earlier,last,task("Чтение",now.minusDays(3)),
            task("PRIVATE",now.minusDays(28)),task("PRIVATE",now.plusDays(2)),task("Спорт",now)));
        Task note=task("PRIVATE",now);note.kind="Заметка";data.add(note);
        Task cancelled=task("PRIVATE",now);cancelled.status="Отменено";data.add(cancelled);
        Task removed=task("PRIVATE",now);removed.trash=true;data.add(removed);
        Task fixed=task("PRIVATE",now);fixed.strict=true;data.add(fixed);
        List<AssistantMemory.Sample> samples=AssistantMemory.samples(data,now,now.plusDays(1));
        check(samples.size()==2&&samples.get(0).days.size()==2&&samples.get(0).time.equals("18:00"));
        JSONObject r=Qwen.request(query,now,now.plusDays(1),Collections.emptyList(),Collections.emptyList(),0,false);
        String before=r.toString();AssistantMemory.attach(r,"",Collections.emptyList(),now);
        check(before.equals(r.toString()));
        AssistantMemory.attach(r,"Evenings",samples.subList(0,1),now.plusDays(1));
        check(r.toString().contains("Чтение")&&r.toString().contains("Evenings")&&!r.toString().contains("PRIVATE")&&!r.toString().contains("Спорт"));
        System.out.println("Assistant memory tests OK");
    }
}
