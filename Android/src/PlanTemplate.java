package io.simaprivet.planner;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.json.*;

final class PlanTemplate {
    static final int TASK=0,DAY=1,WEEK=2,PROJECT=3;
    String name,root="";
    int kind;
    LocalDate anchor;
    List<Task> rows=new ArrayList<>();

    PlanTemplate(int type,String title,LocalDate start,List<Task> source){
        kind=type;name=title;anchor=start;rows.addAll(source);
    }

    // Always mint new IDs. A copied branch never points back to the source plan.
    List<Task> copy(List<Task> selected,LocalDate dest,String project,boolean portable){
        long shift=ChronoUnit.DAYS.between(anchor,dest);
        Map<String,Task> copies=new LinkedHashMap<>();
        for(Task x:selected){
            String date=x.date.isEmpty()?"":LocalDate.parse(x.date).plusDays(shift).toString();
            if(kind==TASK)date=dest.toString();
            Task t=x.copy(date);
            t.series="";
            if(portable)t.files="";
            if(kind==PROJECT)t.project=project+Projects.clean(t.project).substring(root.length());
            copies.put(x.id,t);
        }
        for(Task t:copies.values()){
            Task parent=copies.get(t.parentId);
            t.parentId=parent==null?"":parent.id;
        }
        return new ArrayList<>(copies.values());
    }

    JSONObject encode()throws JSONException{
        JSONArray list=new JSONArray();
        for(Task t:rows)list.put(new JSONObject(t.json()));
        return new JSONObject().put("kind",kind).put("name",name).put("start",anchor.toString())
            .put("root",root).put("items",list);
    }
    static List<PlanTemplate> decode(String raw)throws JSONException{
        JSONArray all=new JSONArray(raw);
        List<PlanTemplate> result=new ArrayList<>();
        for(int i=0;i<all.length();i++){
            JSONObject obj=all.getJSONObject(i);
            int kind=obj.getInt("kind");
            LocalDate start=LocalDate.parse(obj.getString("start"));
            PlanTemplate p=new PlanTemplate(kind,obj.getString("name"),start,Collections.emptyList());
            p.root=obj.getString("root");
            JSONArray list=obj.getJSONArray("items");
            if(kind<0||kind>PROJECT||p.name.trim().isEmpty()||list.length()==0||
                (kind==TASK&&list.length()!=1)||(kind==PROJECT&&p.root.isEmpty()))throw new JSONException("Invalid template");
            Set<String> ids=new HashSet<>();
            for(int j=0;j<list.length();j++){
                Task t=new Task(list.getJSONObject(j).toString());
                if(!ids.add(t.id)||t.id.isEmpty()||t.title.trim().isEmpty()||!t.files.isEmpty()||t.minutes<0||
                    t.minutes>1440||t.json().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>=1048576||
                    (kind==PROJECT&&!Projects.within(t.project,p.root)))throw new JSONException("Invalid task");
                if(!t.date.isEmpty()){
                    long offset=ChronoUnit.DAYS.between(start,LocalDate.parse(t.date));
                    if(Math.abs(offset)>3650000)throw new JSONException("Invalid offset");
                }
                if(!t.time.isEmpty())LocalTime.parse(t.time);
                t.at();
                p.rows.add(t);
            }
            for(Task t:p.rows)if(!t.parentId.isEmpty()&&(!ids.contains(t.parentId)||Projects.depth(p.rows,t)>10))
                throw new JSONException("Invalid branch");
            result.add(p);
        }
        return result;
    }

    static boolean duplicate(Task t,Task other){
        return !other.trash&&!other.status.equals(Main.status[4])&&t.date.equals(other.date)&&t.time.equals(other.time)
            &&t.title.trim().equalsIgnoreCase(other.title.trim())&&Projects.clean(t.project).equals(Projects.clean(other.project))
            &&t.kind.equals(other.kind);
    }
    static boolean conflict(Task t,Task other){
        if(t==other||other.trash||other.status.equals(Main.status[4])||t.time.isEmpty()||other.time.isEmpty()
            ||t.date.isEmpty()||other.date.isEmpty()||t.kind.equals(Main.kinds[3])||other.kind.equals(Main.kinds[3]))return false;
        long x=t.at(),y=other.at();
        return x<y+60000L*Math.max(1,other.minutes)&&y<x+60000L*Math.max(1,t.minutes);
    }
}
