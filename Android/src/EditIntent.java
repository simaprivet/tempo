package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import java.util.regex.*;

final class EditIntent {
    static final Pattern CHANGE=Pattern.compile("(?iu)\\b(?:перенес|перенос|перетащ|передвин|сдви|измени|поменя|изменя|замени|перестав|перепланир|отлож|отодвин|перепиши|отклады|сократ|увелич|продл|уменьш|переимен|обнови|отредакт|поправ|подвин|поставь вместо|reschedule|move|swap|shift|rename|change|update|postpone|extend|shorten|edit)[а-яёa-z]*\\b");
    static final Pattern CREATE=Pattern.compile("(?iu)\\b(?:добав|созда|созд[а]?й|запланир|новое дело|add|create|new task)[а-яёa-z]*\\b");
    static String words(String text){
        return text.toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
    }
    static String stem(String word){
        return word.length()<5?word:word.replaceFirst("(?:иями|ами|ями|ую|ая|ой|ые|ом|ов|ия|ие|ию|а|у|е|ы|и|я|ю|ь)$","");
    }
    static boolean mentions(String title,String query){
        String name=words(title);
        if(name.isEmpty())return false;
        if((" "+query+" ").contains(" "+name+" "))return true;
        Set<String> tokens=new HashSet<>();
        for(String word:query.split(" "))tokens.add(stem(word));
        boolean found=false;
        for(String word:name.split(" ")){
            if(word.length()<3)continue;
            if(!tokens.contains(stem(word)))return false;
            found=true;
        }
        return found;
    }
    String pending="";
    final List<String> options=new ArrayList<>();
    final List<Task> targets=new ArrayList<>();
    String question="",instruction="";
    void clear(){pending="";options.clear();targets.clear();question=instruction="";}
    static boolean change(String text){
        return CHANGE.matcher(text).find()||text.matches("(?isu).*(?:раньше|позже|вместо|пораньше|попозже|длительность|later|earlier|instead).*");
    }
    void resolve(String input,List<Task> all,LocalDate selected,LocalDate now,boolean en){
        targets.clear();question="";instruction=input;
        String q=words(input);
        if(q.matches("отмена|отмени|не надо|cancel")){
            if(!pending.isEmpty()){clear();question=en?"Cancelled":"Отменено";}
            return;
        }
        if(!pending.isEmpty()&&!change(input)&&!CREATE.matcher(input).find()){
            if(!options.isEmpty()&&q.matches("[0-9]{1,2}|перв(ое|ый|ую)|втор(ое|ой|ую)|трет(ье|ий|ью)")){
                int n=q.startsWith("перв")?1:q.startsWith("втор")?2:q.startsWith("трет")?3:Integer.parseInt(q);
                if(n>0&&n<=options.size()){
                    String id=options.get(n-1);
                    for(Task t:all)if(t.id.equals(id)&&ScheduleEdit.eligible(t))targets.add(t);
                    if(!targets.isEmpty()){instruction=pending;pending="";options.clear();return;}
                }
                question=en?"Which number?":"Укажи номер из списка.";return;
            }
            instruction=pending+"\n"+input;
        }else{
            options.clear();pending="";
            if(!change(input)){
                if(CREATE.matcher(input).find()||!input.matches("(?isu).*\\b(?:давай|лучше|поставь|пусть будет)\\b.*"))return;
                boolean known=false;
                for(Task t:all)if(ScheduleEdit.eligible(t)&&mentions(t.title,q)){known=true;break;}
                if(!known)return;
            }
        }
        String text=instruction.toLowerCase(Locale.ROOT).replace('ё','е');
        LocalDate source=selected;
        String scope=text.replaceAll("(?iu)\\b(?:на|до|to|until|for)\\s+(?:сегодня|послезавтра|завтра|today|tomorrow)\\b","");
        boolean scoped=scope.matches("(?s).*\\b(сегодня\\w*|завтра\\w*|послезавтра|вчера\\w*|today|tomorrow|yesterday)\\b.*");
        if(scope.contains("послезавтра"))source=now.plusDays(2);
        else if(scope.contains("завтра")||scope.contains("tomorrow"))source=now.plusDays(1);
        else if(scope.contains("вчера")||scope.contains("yesterday"))source=now.minusDays(1);
        else if(scope.contains("сегодня")||scope.contains("today"))source=now;
        boolean whole=text.matches("(?isu).*\\b(?:все (?:(?:мои|сегодняшние|завтрашние) )?(?:дела|задачи|планы|занятия)|весь (?:план|день)|все на сегодня|все на завтра|all tasks|everything)\\b.*");
        String query=words(pending.isEmpty()?instruction:input);
        List<Task> candidates=new ArrayList<>();
        Matcher clock=Pattern.compile("(?iu)\\b(?:с|from|дело в|задачу в)\\s+(\\d{1,2}):(\\d{2})\\b").matcher(text);
        String time=clock.find()?String.format(Locale.ROOT,"%02d:%s",Integer.parseInt(clock.group(1)),clock.group(2)):"";
        List<Task> timed=new ArrayList<>();
        for(Task task:all){
            if(!ScheduleEdit.eligible(task))continue;
            boolean same=task.date.equals(source.toString());
            if((whole||scoped||!time.isEmpty())&&!same)continue;
            if(whole||mentions(task.title,query))candidates.add(task);
            if(!time.isEmpty()&&time.equals(task.time))timed.add(task);
        }
        if(!whole&&!time.isEmpty()){
            if(candidates.isEmpty()&&text.matches("(?isu).*\\b(?:дело|задачу|встречу|событие|task|event)\\b.*"))candidates.addAll(timed);
            else if(candidates.size()>1)candidates.retainAll(timed);
        }
        candidates.sort(Task.ORDER);
        boolean multiple=text.matches("(?isu).*\\b(?:местами|оба|обе|и|and|swap|both)\\b.*");
        Set<String> names=new HashSet<>();
        for(Task t:candidates)names.add(words(t.title));
        if(!candidates.isEmpty()&&candidates.size()<=60&&(whole||candidates.size()==1||multiple&&names.size()==candidates.size())){
            targets.addAll(candidates);pending="";options.clear();return;
        }
        if(pending.isEmpty())pending=input;
        options.clear();
        if(candidates.isEmpty()||candidates.size()>60){
            question=en?"Which saved task? Type its title or cancel. Fixed and running tasks are locked.":"Какое дело изменить? Напиши точное название или «отмена». Строгие и запущенные дела закреплены.";
            return;
        }
        StringBuilder list=new StringBuilder(en?"Which task? Reply with its number.":"Какое дело? Ответь номером.");
        for(Task t:candidates){
            if(options.size()>=60)break;
            options.add(t.id);
            list.append("\n").append(options.size()).append(". ").append(t.title).append(" · ").append(t.date).append(" ").append(t.time);
        }
        question=list.toString();
    }
}
