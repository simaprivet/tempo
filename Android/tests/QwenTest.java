package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import org.json.*;

public class QwenTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        LocalDate now=LocalDate.of(2026,12,31);
        String plan="{\"day\":\"tomorrow\",\"reply\":\"OK\",\"tasks\":[{\"title\":\"A\",\"time\":\"00:00\",\"minutes\":45},{\"title\":\"B\",\"time\":\"after\",\"minutes\":null}]}";
        Qwen.Answer answer=Qwen.parse(plan,now,now,25);
        check(answer.day.equals(now.plusDays(1)));
        check(answer.items.get(1).time.equals("00:45")&&answer.items.get(1).minutes==25);
        check(Qwen.parse("{\"reply\":\"When?\",\"tasks\":[]}",now,now,30).items.isEmpty());
        for(String bad:new String[]{"oops",plan.replace("00:00","24:00"),plan.replace("00:00","23:45"),plan.replace("45","-1")}){
            try{Qwen.parse(bad,now,now,30);throw new AssertionError();}catch(Exception expected){}
        }
        Task t=answer.items.get(0);t.note=t.files=t.tags="PRIVATE";
        JSONObject request=Qwen.request("test",now,now,Arrays.asList("PRIVATE","PRIVATE","a","b","c","d"),answer.items,0,false);
        check(!request.toString().contains("PRIVATE")&&request.getJSONArray("messages").length()==6);
        check(!Qwen.fast(0,"Завтра",false)&&Qwen.fast(0,"14:00 Test",false));
        System.out.println("Qwen offline tests passed");
    }
}
