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
        JSONObject msg=new JSONObject().put("content","What time?");
        JSONObject choice=new JSONObject().put("message",msg);
        JSONObject out=new JSONObject().put("choices",new JSONArray().put(choice));
        check(Qwen.decode(out,now,now,30,true).reply.equals("What time?"));
        msg.put("content",new JSONArray().put(new JSONObject().put("text","Plan: "+plan)));
        check(Qwen.decode(out,now,now,30,true).items.size()==2);
        choice.put("finish_reason","length");
        check(Qwen.decode(out,now,now,30,true).items.isEmpty());
        Composer.State session=new Composer.State();
        session.turns.add(new Composer.Entry("hello",true));
        session.context(true).add("private");
        session.rows.add(t);session.clear();
        check(session.rows.isEmpty()&&session.turns.size()==1&&session.context(false).isEmpty());
        session.clearHistory();
        check(session.turns.isEmpty()&&session.context(true).isEmpty());
        String sample="sk-"+"xxxxxxxxxxxxxxxx";
        check(Qwen.tokenText("  Authorization: Bearer "+sample+"  ").equals(sample));
        check(Qwen.validToken(sample)&&!Qwen.validToken(sample+"***"));
        for(String reason:new String[]{"Invalid API Key","User is banned","IP address not allowed","Model not allowed"}){
            String body=new JSONObject().put("error",reason).put("secret",sample).toString();
            check(Qwen.reason(new java.io.ByteArrayInputStream(body.getBytes())).equals(reason.toLowerCase(Locale.ROOT)));
        }
        check(Qwen.reason(new java.io.ByteArrayInputStream(sample.getBytes())).isEmpty());
        System.out.println("Qwen offline tests passed");
    }
}
