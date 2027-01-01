package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import java.util.regex.*;
import android.widget.*;
import org.json.*;

final class DayPlanner {
    static boolean replan(String text){
        String s=EditIntent.words(text);
        return s.matches(".*\\b(перестро[а-я]*|перепланир[а-я]*|перераспредел[а-я]*|переделай|реорганизуй|сдвинь|перенеси|replan|rebuild|reschedule|shift|rearrange)\\b.*")
            &&s.matches(".*\\b(мой день|весь день|мне день|перестрой день|перепланируй день|сегодняшний день|завтрашний день|расписание|план|остаток|оставш[а-я]*|остальные|все дела|day|schedule|remaining|rest)\\b.*")
            &&!s.matches(".*\\b(на завтра|на послезавтра|to tomorrow)\\b.*");
    }
    static boolean keep(String text,Task t){
        String s=EditIntent.words(text);
        for(String part:s.split(" (?:а|но|и|and|but) ")){
            if(part.matches(".*\\b(оставь|сохрани|не трогай|не двигай|не меняй|не переноси|кроме|keep|except|leave)\\b.*")
                &&EditIntent.mentions(t.title,part))return true;
        }
        return false;
    }
    static List<Task> remaining(List<Task> all,LocalDate date){
        List<Task> list=new ArrayList<>();
        for(Task t:all)if(ScheduleEdit.eligible(t)&&date.toString().equals(t.date))list.add(t);
        list.sort(Task.ORDER);return list;
    }
    static void offer(Composer c,Qwen q,String raw){
        Main a=c.a;
        LocalDate date=target(raw,LocalDate.now(),c.day());
        List<Task> list=remaining(a.tasks,date);
        if(list.isEmpty()||list.size()>60||date.isBefore(LocalDate.now())){
            c.localAnswer(q.tr("Выбери текущий или будущий день, где есть от 1 до 60 незавершённых дел с гибким временем. Строгие и запущенные дела закреплены.",
                "Choose today or a future date with 1–60 open flexible tasks. Fixed and running tasks stay in place."));return;
        }
        Sheet s=new Sheet(a,q.tr("Что можно сдвинуть?","What can move?"));
        s.explain(a.fmt(date,"d MMMM")+" · "+(q.proxy?q.base:q.service())+q.tr(" получит названия, даты, время и длительность отмеченных дел. Снимите отметку, чтобы оставить дело на месте.",
            " will receive checked titles, dates, times and durations. Uncheck tasks to keep them in place."));
        LinearLayout rows=a.box(false);ScrollView scroll=new ScrollView(a);scroll.addView(rows);
        s.body.addView(scroll,-1,Math.min(a.dp(260),a.dp(54)*list.size()));
        Set<Task> chosen=new HashSet<>();
        for(Task t:list){
            CheckBox b=new CheckBox(a);
            b.setText((t.time.isEmpty()?a.tr("Без времени"):t.time)+"   "+t.title+" · "+Quick.length(a,t.minutes));
            b.setTextColor(a.ink);b.setTextSize(15);b.setMinHeight(a.dp(50));
            b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.accent));
            b.setOnCheckedChangeListener((v,on)->{if(on)chosen.add(t);else chosen.remove(t);});
            b.setChecked(!keep(raw,t));rows.addView(b);
        }
        a.space(s.body,12);
        s.done(q.tr("Предложить план","Suggest plan"),()->{
            if(chosen.isEmpty()){s.fail(q.tr("Отметьте хотя бы одно дело","Select at least one task"));return;}
            s.dialog.dismiss();c.state.intent.clear();
            for(Task t:list)if(chosen.contains(t))c.state.rows.add(c.state.edits.select(t));
            c.state.replan=true;c.sort();c.draw();q.send(c,raw,raw);
        });s.show();
    }

    static boolean smallTalk(String text){
        return EditIntent.words(text).matches("привет|приветик|здравствуй|здравствуйте|добрый день|спасибо|как дела|пока|hello|hi|thanks|thank you");
    }
    static LocalDate target(String text,LocalDate now,LocalDate selected){
        Matcher iso=Pattern.compile("\\b\\d{4}-\\d{2}-\\d{2}\\b").matcher(text);
        if(iso.find())try{return LocalDate.parse(iso.group());}catch(DateTimeException ignored){}
        String words=EditIntent.words(text);
        if(words.matches(".*\\b(?:следующую неделю|следующей неделе|next week)\\b.*"))
            return now.with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY));
        String[] names={"понедельник|monday","вторник|tuesday","среду|среда|wednesday","четверг|thursday","пятницу|пятница|friday","субботу|суббота|saturday","воскресенье|sunday"};
        for(int i=0;i<names.length;i++)if(words.matches(".*\\b(?:"+names[i]+")\\b.*"))
            return now.with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.of(i+1)));
        return AssistantMemory.target(text,now,selected);
    }
    // Merge overlaps and clip overnight events before serializing. No names or IDs.
    static JSONArray busy(List<Task> all,List<Task> editing,LocalDate first,int days){
        Set<String> excluded=new HashSet<>();
        for(Task t:editing)excluded.add(t.id);
        LocalDateTime start=first.atStartOfDay(),end=start.plusDays(days);
        TreeMap<LocalDateTime,LocalDateTime> slots=new TreeMap<>();
        for(Task t:all){
            if(!t.open()||t.kind.equals(Main.kinds[3])||t.time.isEmpty()||t.date.isEmpty()||excluded.contains(t.id))continue;
            try{
                LocalDateTime x=LocalDateTime.parse(t.date+"T"+t.time),y=x.plusMinutes(Math.max(t.minutes,1));
                if(!x.isBefore(end)||!y.isAfter(start))continue;
                slots.merge(x.isBefore(start)?start:x,y.isAfter(end)?end:y,(i,j)->i.isAfter(j)?i:j);
            }catch(DateTimeException ignored){}
        }
        JSONArray result=new JSONArray();LocalDateTime from=null,to=null;
        for(Map.Entry<LocalDateTime,LocalDateTime> slot:slots.entrySet()){
            if(to==null||slot.getKey().isAfter(to)){
                if(to!=null)result.put(from+"/"+to);
                from=slot.getKey();to=slot.getValue();
            }else if(slot.getValue().isAfter(to))to=slot.getValue();
        }
        if(to!=null)result.put(from+"/"+to);
        return result;
    }
    static void attach(JSONObject request,JSONArray slots,LocalDateTime now,boolean replan)throws JSONException{
        JSONObject system=request.getJSONArray("messages").getJSONObject(0);
        String rule=" Сейчас "+now.withSecond(0).withNano(0)+". Учитывай дорогу и отдых из предпочтений и запроса. Не ставь новые дела в прошлое. "+
            "Если неизвестно, когда человек освободится, или всё не помещается, задай один конкретный вопрос, tasks: []. Учитывай предыдущий ответ, не спрашивай повторно. ";
        if(slots!=null)rule+="Занятые интервалы, исключая выбранные для правки дела (начало/конец): "+slots+". Обходи их, не создавай из них дела. ";
        if(replan)rule+="Перестрой остаток выбранного дня. Меняй только время, верни ref и time. Сохрани день, длительности и названия. Просроченные незавершённые дела тоже распредели. Не сдвигай дела за полночь. ";
        system.put("content",system.getString("content")+rule);
    }
    static boolean valid(List<Task> selected,List<Task> patches,LocalDateTime now){
        for(Task t:patches){
            Task original=null;
            for(Task old:selected)if(old.id.equals(t.id))original=old;
            if(original==null||!original.date.equals(t.date)||t.time.isEmpty()||!original.title.equals(t.title)||original.minutes!=t.minutes)return false;
            LocalDateTime start=LocalDateTime.parse(t.date+"T"+t.time);
            if(start.isBefore(now.withSecond(0).withNano(0))||start.plusMinutes(t.minutes).isAfter(start.toLocalDate().plusDays(1).atStartOfDay()))return false;
        }
        return true;
    }
}
