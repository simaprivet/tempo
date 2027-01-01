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
        check(Qwen.endpoint("https://example.org/v1/chat/completions").equals("https://example.org/v1/"));
        check(Qwen.endpoint("https://name@example.org/v1/").isEmpty());
        check(Qwen.endpoint("https://example.org/v1?x=y").isEmpty());
        check(Qwen.endpoint("http://example.org/v1").isEmpty());
        check(Qwen.validToken("example-token")&&Qwen.validModel("example/name:version"));
        Qwen.Answer multi=Qwen.parse(plan.replace("\"time\":\"after\"","\"day\":\"after_tomorrow\",\"time\":\"00:30\""),now,now,25);
        check(multi.items.get(0).date.equals("2027-01-01")&&multi.items.get(1).date.equals("2027-01-02"));
        Task target=multi.items.get(1),occupied=new Task(),late=new Task();
        occupied.date=target.date;occupied.time="00:20";occupied.minutes=45;
        late.date=target.date;late.time="01:20";late.minutes=15;
        List<Task> saved=Arrays.asList(occupied),draft=Arrays.asList(late,target);
        check(Composer.alternative(target,saved,draft,Collections.emptySet(),0).equals("01:35"));
        check(Composer.alternative(target,saved,draft,Collections.singleton(late),0).equals("01:05"));
        occupied.date="2027-01-01";occupied.time="23:45";occupied.minutes=60;
        check(Composer.alternative(target,saved,draft,Collections.emptySet(),0).equals("00:45"));
        check(target.time.equals("00:30"));
        System.out.println("Qwen offline tests passed");
    }
}
