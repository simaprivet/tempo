package io.simaprivet.planner;

import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;
import static android.view.ViewGroup.LayoutParams.*;

final class Projects {
    static final String SEP=" / ";
    static String clean(String path){
        if(path.isEmpty())return "";
        ArrayList<String> parts=new ArrayList<>();
        for(String s:path.split("/"))if(!s.trim().isEmpty())parts.add(s.trim());
        return String.join(SEP,parts);
    }
    static String up(String path){
        int i=path.lastIndexOf(SEP);
        return i<0?"":path.substring(0,i);
    }
    static String leaf(String path){return path.substring(path.lastIndexOf('/')+1).trim();}
    static boolean within(String path,String root){
        return root.isEmpty()||path.equals(root)||path.startsWith(root+SEP);
    }
    static void include(Set<String> paths,String path){
        while(!path.isEmpty()&&paths.add(path))path=up(path);
    }
    static Set<String> catalog(Main a){
        Set<String> paths=new TreeSet<>();
        for(String path:a.prefs.getString("projects","").split("\n"))include(paths,clean(path));
        for(Task t:a.tasks)if(!t.trash)include(paths,clean(t.project));
        return paths;
    }
    static Set<String> descendants(List<Task> tasks,String id){
        Set<String> ids=new HashSet<>();ids.add(id);
        for(int i=0;i<10;i++){
            int size=ids.size();
            for(Task task:tasks)if(ids.contains(task.parentId))ids.add(task.id);
            if(size==ids.size())break;
        }
        return ids;
    }
    static int depth(List<Task> tasks,Task t){
        int depth=1;
        while(!t.parentId.isEmpty()&&depth<=10){
            Task next=null;
            for(Task p:tasks)if(p.id.equals(t.parentId)){next=p;break;}
            if(next==null)break;
            t=next;depth++;
        }
        return depth;
    }
    static void moveBranch(Main a,Task old,Task t){
        if(old==null||clean(old.project).equals(t.project))return;
        Set<String> branch=descendants(a.tasks,old.id);
        for(Task child:a.tasks)if(branch.contains(child.id)&&child!=old)child.project=t.project;
    }
    final Main a;
    String path="";
    final Set<String> collapsed=new HashSet<>();
    Projects(Main a){this.a=a;}
    String tr(String ru,String en){return a.english?en:ru;}
    boolean active(){return a.tab==2&&a.scope.equals("Проекты");}
    void open(String p){path=p;a.render(0,false);}
    void create(String base,Consumer<String> done){
        Sheet s=new Sheet(a,base.isEmpty()?tr("Новый проект","New project"):tr("Новый раздел","New section"));
        if(!base.isEmpty())s.explain(base);
        EditText name=Sheet.input(a,base.isEmpty()?a.tr("Название проекта"):tr("Название раздела","Section name"));
        name.setSingleLine(true);name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
        s.add(name);
        s.done(tr("Создать","Create"),()->{
            String value=name.getText().toString().trim();
            if(value.isEmpty()||value.contains("/")){s.fail(a.tr("Введите название без /"));return;}
            String next=base.isEmpty()?value:base+SEP+value;
            if(next.split("/").length>10){s.fail(a.tr("В проекте допустимо до 10 уровней"));return;}
            Set<String> paths=catalog(a);
            for(String p:paths)if(p.equalsIgnoreCase(next)){s.fail(tr("Такое название уже есть","Name already in use"));return;}
            include(paths,next);
            a.prefs.edit().putString("projects",String.join("\n",paths)).apply();
            s.dialog.dismiss();done.accept(next);
        });
        s.show();
    }
    void choose(Editor editor){
        Task t=editor.t;
        Sheet s=new Sheet(a,a.tr("Проект"));
        Consumer<String> pick=p->{
            if(!p.equals(t.project))t.parentId="";
            t.project=p;editor.refreshProject();s.dialog.dismiss();
        };
        if(!t.project.isEmpty()&&a.tasks.stream().anyMatch(x->x.parentId.equals(t.id)))
            s.explain(tr("При смене проекта подзадачи переместятся вместе с делом.","Subtasks will move with this task."));
        s.add(a.button(tr("Без проекта","No project"),t.project.isEmpty(),()->pick.accept("")));
        s.add(a.button(tr("＋  Новый проект","＋  New project"),false,()->create("",pick)));
        if(!t.project.isEmpty()&&t.project.split("/").length<10)
            s.add(a.button(tr("＋  Раздел в ","＋  Section in ")+leaf(t.project),false,()->create(t.project,pick)));
        for(String p:catalog(a))s.add(a.button(p,p.equals(t.project),()->pick.accept(p)));
        s.show();
    }
    void parent(Editor editor){
        Task t=editor.t;
        Sheet s=new Sheet(a,tr("Основное дело","Parent task"));
        Consumer<String> pick=id->{t.parentId=id;editor.refreshProject();s.dialog.dismiss();};
        s.add(a.button(tr("Самостоятельное дело","Standalone task"),t.parentId.isEmpty(),()->pick.accept("")));
        Set<String> branch=descendants(a.tasks,t.id);
        int height=1,baseDepth=depth(a.tasks,t);
        for(Task task:a.tasks)if(branch.contains(task.id))height=Math.max(height,depth(a.tasks,task)-baseDepth+1);
        for(Task p:a.tasks){
            if(p.trash||branch.contains(p.id)||!clean(p.project).equals(t.project)||depth(a.tasks,p)+height>10)continue;
            s.add(a.button(p.title+(p.date.isEmpty()?"":"  ·  "+p.date),p.id.equals(t.parentId),()->pick.accept(p.id)));
        }
        s.show();
    }
    void card(String name,int[] counts,boolean current){
        LinearLayout l=a.panel(a.page),row=a.box(true);
        a.fill(row,a.text(name,17,a.ink,true));
        int done=counts[0],total=counts[1];
        row.addView(a.text(done+a.tr(" из ")+total+(current?"":"    ›"),15,a.accent,true));
        l.addView(row);a.space(l,12);
        View track=new View(a){
            final android.graphics.Paint paint=new android.graphics.Paint(1);
            protected void onDraw(android.graphics.Canvas c){
                float r=getHeight()/2f;
                paint.setColor(a.withAlpha(a.accent,.18f));c.drawRoundRect(0,0,getWidth(),getHeight(),r,r,paint);
                if(done>0){paint.setColor(a.accent);c.drawRoundRect(0,0,getWidth()*(done/(float)total),getHeight(),r,r,paint);}
            }
        };
        l.addView(track,MATCH_PARENT,a.dp(5));
        if(!current)a.hit(l,()->open(path.isEmpty()?name:path+SEP+name));
    }
    boolean removable(){
        if(path.isEmpty())return false;
        for(Task task:a.tasks)if(within(clean(task.project),path))return false;
        for(String p:catalog(a))if(!p.equals(path)&&within(p,path))return false;
        return true;
    }
    void remove(){
        if(!removable())return;
        Set<String> paths=catalog(a);
        paths.remove(path);
        a.prefs.edit().putString("projects",String.join("\n",paths)).apply();
        open(up(path));
    }
    void show(List<Task> items){
        boolean filtered=!a.filter.isEmpty()||!a.tagFilter.isEmpty();
        Set<String> paths=filtered?new TreeSet<>():catalog(a);
        Map<String,int[]> progress=new HashMap<>();
        Map<String,Task> direct=new LinkedHashMap<>();
        for(Task t:items){
            String key=clean(t.project);
            if(key.isEmpty())continue;
            if(filtered)include(paths,key);
            if(key.equals(path))direct.put(t.id,t);
            if(t.status.equals(Main.status[4])||t.kind.equals(Main.kinds[3]))continue;
            while(!key.isEmpty()){
                int[] count=progress.computeIfAbsent(key,k->new int[2]);
                count[1]++;if(t.done())count[0]++;
                key=up(key);
            }
        }
        if(!path.isEmpty()){
            a.page.addView(a.button("‹   "+(up(path).isEmpty()?a.tr("Проекты"):leaf(up(path))),false,()->open(up(path))));
            a.space(a.page,10);
            card(path,progress.getOrDefault(path,new int[2]),true);
        }
        if(filtered)a.caption(a.page,tr("Прогресс по фильтру","Filtered progress"));
        LinearLayout tools=a.box(true);a.page.addView(tools);
        if(!path.isEmpty())a.fill(tools,a.button(tr("＋  Дело","＋  Task"),true,()->a.edit(null)));
        if(path.isEmpty()||path.split("/").length<10){
            if(!path.isEmpty())a.gap(tools,8);
            a.fill(tools,a.button(path.isEmpty()?tr("＋  Новый проект","＋  New project"):tr("＋  Раздел","＋  Section"),false,()->create(path,this::open)));
        }
        a.space(a.page,14);
        boolean empty=direct.isEmpty();
        for(String p:paths)if(up(p).equals(path)){
            card(leaf(p),progress.getOrDefault(p,new int[2]),false);empty=false;
        }
        if(empty)a.caption(a.page,filtered?tr("Нет совпадений","No matches"):path.isEmpty()?tr("Создайте первый проект","Create your first project"):a.tr("Пока пусто"));
        if(empty&&removable()){
            String label=up(path).isEmpty()?tr("Удалить пустой проект","Delete empty project"):tr("Удалить пустой раздел","Delete empty section");
            TextView delete=a.button(label,false,()->a.ask(label+"?",path,this::remove));
            delete.setTextColor(a.clay);a.page.addView(delete);
        }
        if(direct.isEmpty())return;
        Map<String,List<Task>> children=new HashMap<>();
        for(Task t:direct.values())children.computeIfAbsent(t.parentId,k->new ArrayList<>()).add(t);
        Set<String> seen=new HashSet<>();
        for(Task t:direct.values())if(!direct.containsKey(t.parentId))row(t,0,children,seen);
    }
    void row(Task t,int level,Map<String,List<Task>> children,Set<String> seen){
        if(level>=10||!seen.add(t.id))return;
        LinearLayout l=a.panel(a.page);
        int indent=a.dp(9*Math.min(6,level));
        ((LinearLayout.LayoutParams)l.getLayoutParams()).leftMargin=indent;
        a.pad(l,10,5);
        a.taskRow(l,t,false,false);
        List<Task> subs=children.getOrDefault(t.id,Collections.emptyList());
        boolean closed=collapsed.contains(t.id);
        LinearLayout tools=a.box(true);
        if(!subs.isEmpty()){
            a.fill(tools,a.button((closed?"▸  ":"▾  ")+tr("Подзадачи","Subtasks")+" · "+subs.size(),false,()->{
                if(closed)collapsed.remove(t.id);else collapsed.add(t.id);
                a.render(0,true);
            }));
            a.gap(tools,8);
        }
        if(depth(a.tasks,t)<10){
            TextView plus=a.button(subs.isEmpty()?tr("＋  Подзадача","＋  Subtask"):"＋",false,()->{
                collapsed.remove(t.id);
                Editor e=new Editor(a,null);a.editor=e;
                e.t.parentId=t.id;e.t.tags=t.tags;e.t.area=t.area;
                e.t.date=t.date;if(!t.date.isEmpty())e.d=java.time.LocalDate.parse(t.date);
                e.show();
            });
            plus.setContentDescription(tr("Добавить подзадачу","Add subtask"));
            if(subs.isEmpty())a.fill(tools,plus);else tools.addView(plus,a.dp(48),WRAP_CONTENT);
        }
        if(tools.getChildCount()>0){l.addView(tools);a.space(l,5);}
        if(!closed)for(Task child:subs)row(child,level+1,children,seen);
    }
}
