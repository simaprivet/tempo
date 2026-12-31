package io.simaprivet.planner;

import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Tags {
    static String clean(String s){
        return s.trim().replaceFirst("^[#\\s]+","").replaceAll("\\s+"," ");
    }
    static Set<String> parse(String value){
        Set<String> result=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for(String part:value.split("[,;\\n]")){
            String name=clean(part);
            if(!name.isEmpty())result.add(name);
        }
        return result;
    }
    static String display(String value){
        Set<String> tags=parse(value);
        return tags.isEmpty()?"":"#"+String.join("   #",tags);
    }
    static Set<String> catalog(Main a){
        Set<String> all=parse(a.prefs.getString("tagLibrary",""));
        for(Task task:a.tasks)all.addAll(parse(task.tags));
        return all;
    }
    static void remember(Main a,Task task,Task previous){
        Set<String> used=parse(task.tags);
        if(used.isEmpty())return;
        Set<String> all=catalog(a);
        all.addAll(used);
        if(previous!=null)used.removeAll(parse(previous.tags));
        ArrayList<String> recent=new ArrayList<>(used);
        for(String name:a.prefs.getString("recentTags","").split(",")){
            if(!name.isEmpty()&&used.add(name))recent.add(name);
        }
        a.prefs.edit().putString("tagLibrary",String.join(",",all))
            .putString("recentTags",String.join(",",recent.subList(0,Math.min(6,recent.size())))).apply();
    }
    static void choose(Main a,Editor editor){
        new Tags(a,editor);
    }
    final Main a;
    final Editor editor;
    final Sheet sheet;
    final Set<String> all,selected;
    final EditText search;
    final LinearLayout list;
    final TextView apply;
    String tr(String ru,String en){return a.english?en:ru;}
    Tags(Main a,Editor editor){
        this.a=a;this.editor=editor;
        all=catalog(a);
        selected=parse(editor==null?a.tagFilter:editor.t.tags);
        all.addAll(selected);
        sheet=new Sheet(a,a.tr("Теги"));
        if(editor==null)sheet.explain(tr("Показать записи со всеми выбранными тегами.","Show entries with all selected tags."));
        search=Sheet.input(a,tr("Найти или создать тег","Find or create a tag"));
        search.setSingleLine(true);search.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        sheet.add(search);
        apply=a.button("",true,()->{
            String tags=String.join(", ",selected);
            sheet.dialog.dismiss();
            if(editor==null){a.tagFilter=tags;a.render(0,false);}
            else{editor.t.tags=tags;editor.refreshTags();}
        });
        LinearLayout actions=a.box(true);
        actions.addView(a.button(tr("Сбросить","Clear"),false,()->{selected.clear();draw();}));
        a.gap(actions,8);a.fill(actions,apply);sheet.add(actions);
        list=a.box(false);sheet.body.addView(list);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable s){draw();}
        });
        draw();sheet.show();
    }
    void item(String name){
        CheckBox b=new CheckBox(a);
        b.setText("  #"+name);b.setTextSize(15);b.setTextColor(a.ink);
        b.setMinHeight(a.dp(48));b.setChecked(selected.contains(name));
        b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.accent));
        b.setOnCheckedChangeListener((v,on)->{
            if(on)selected.add(name);else selected.remove(name);
            count();
        });
        list.addView(b);
    }
    void count(){
        apply.setText(a.tr("Применить")+(selected.isEmpty()?"":"  ·  "+selected.size()));
    }
    void draw(){
        list.removeAllViews();count();
        String q=clean(search.getText().toString());
        if(q.contains(",")||q.contains(";")){
            a.caption(list,tr("Введите один тег без запятых и точек с запятой","Enter one tag without commas or semicolons"));return;
        }
        if(!q.isEmpty()&&!all.contains(q)){
            list.addView(a.button(tr("Создать  #","Create  #")+q,false,()->{
                all.add(q);selected.add(q);
                a.prefs.edit().putString("tagLibrary",String.join(",",all)).apply();
                search.setText("");
            }));
            a.space(list,8);
        }
        Set<String> rest=parse("");
        rest.addAll(all);
        if(q.isEmpty()){
            boolean first=true;
            for(String name:a.prefs.getString("recentTags","").split(",")){
                if(!rest.remove(name))continue;
                if(first)a.caption(list,tr("Недавние","Recent"));
                first=false;item(name);
            }
            if(!rest.isEmpty())a.caption(list,tr("Все теги","All tags"));
            if(all.isEmpty())a.caption(list,tr("Введите название первого тега","Enter your first tag name"));
        }
        for(String name:rest)if(name.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT)))item(name);
    }
}
