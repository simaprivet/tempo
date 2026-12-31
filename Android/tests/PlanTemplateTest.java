package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import org.json.*;

public class PlanTemplateTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Task t=new Task();
        t.title="Example";t.note="test";t.tags="read";t.minutes=45;
        t.project="A / B";t.date="2026-12-31";t.time="23:45";t.files="content://example";
        t.status=Main.status[3];t.completedOn=t.date;t.spent=800;t.history="old";t.series="old";
        Task child=t.copy("2027-01-01");child.title="Next";child.parentId=t.id;child.time="00:00";
        check(PlanTemplate.conflict(t,child));
        child.time="00:30";check(!PlanTemplate.conflict(t,child));
        Task inbox=new Task();inbox.title="Later";inbox.project="A";
        PlanTemplate p=new PlanTemplate(PlanTemplate.PROJECT,"Test",LocalDate.parse(t.date),Arrays.asList(child,t,inbox));
        p.root="A";p.rows=p.copy(p.rows,p.anchor,p.root,true);
        PlanTemplate saved=PlanTemplate.decode(new JSONArray().put(p.encode()).toString()).get(0);
        LocalDate start=LocalDate.of(2028,2,28);
        List<Task> first=saved.copy(saved.rows,start,"Copy",false);
        List<Task> second=saved.copy(saved.rows,start,"Copy",false);
        Task x=first.get(1);
        check(x.project.equals("Copy / B")&&x.tags.equals("read")&&x.note.equals("test"));
        check(x.open()&&x.spent==0&&x.completedOn.isEmpty()&&x.history.isEmpty()&&x.files.isEmpty()&&x.series.isEmpty());
        check(first.get(0).parentId.equals(x.id)&&first.get(0).date.equals("2028-02-29"));
        check(first.get(2).date.isEmpty()&&x.date.equals("2028-02-28"));
        check(!second.get(1).id.equals(x.id)&&PlanTemplate.duplicate(x,second.get(1)));
        check(saved.copy(Collections.singletonList(first.get(0)),start,"A",false).get(0).parentId.isEmpty());
        check(t.done()&&t.spent==800&&!t.files.isEmpty());
        System.out.println("Template tests OK");
    }
}
