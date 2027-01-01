package io.simaprivet.planner;

import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.*;

final class DayDrag implements View.OnTouchListener {
    final Main a;
    final LinearLayout panel;
    final List<Task> tasks;
    final List<View> rows=new ArrayList<>();
    final ScrollView scroll;
    final int[] location=new int[2];
    final int slop;
    final Runnable pickup=this::lift;
    final Runnable frame=this::autoScroll;
    final Runnable settle=this::finish;
    int from,to,startScroll;
    float startX,startY,y;
    boolean armed,dragging,dropping,blocked;
    View held;
    DayOrder plan;

    DayDrag(Main a,LinearLayout panel,List<Task> entries){
        this.a=a;this.panel=panel;tasks=entries;scroll=a.scroll;
        panel.setClipToPadding(false);
        slop=ViewConfiguration.get(a).getScaledTouchSlop();
        for(int i=0;i<entries.size();i++){
            LinearLayout row=(LinearLayout)panel.getChildAt(i*2);
            rows.add(row);

            row.setOnTouchListener(this);
            for(int j=0;j<row.getChildCount()-1;j++){
                View part=row.getChildAt(j);
                part.setOnLongClickListener(null);part.setLongClickable(false);
                part.setOnTouchListener(this);
            }
        }
        panel.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){cancel();}
        });
    }
    public boolean onTouch(View v,MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            if(a.moving||a.settling||a.swiping)return true;
            held=rows.contains(v)?v:(View)v.getParent();
            from=to=rows.indexOf(held);
            startX=event.getRawX();startY=y=event.getRawY();
            armed=true;blocked=false;
            a.loop.postDelayed(pickup,ViewConfiguration.getLongPressTimeout());
            return true;
        }
        if(dropping)return true;
        if(action==MotionEvent.ACTION_CANCEL||event.getPointerCount()>1){
            cancel();return true;
        }
        y=event.getRawY();
        if(!dragging&&armed&&Math.hypot(event.getRawX()-startX,y-startY)>slop){
            armed=false;a.loop.removeCallbacks(pickup);
        }
        if(action==MotionEvent.ACTION_MOVE&&dragging)move();
        if(action==MotionEvent.ACTION_UP){
            a.loop.removeCallbacks(pickup);
            boolean click=armed;armed=false;
            if(dragging){move();drop();}
            else if(click)v.performClick();
        }
        return true;
    }
    void lift(){
        if(!armed||!panel.isAttachedToWindow()||a.tab!=0||a.swiping||a.settling||a.moving)return;
        armed=false;
        if(DayOrder.fixed(tasks.get(from))){
            a.toast(a.english?"This task is fixed":"Это дело закреплено");return;
        }
        dragging=true;a.moving=true;a.dayDrag=this;a.scrolling=true;
        startScroll=scroll.getScrollY();
        panel.requestDisallowInterceptTouchEvent(true);
        plan=DayOrder.preview(tasks,from,from);
        held.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        held.setBackground(a.bg(a.base,16));held.setTranslationZ(a.dp(5));
        held.animate().scaleX(1.035f).scaleY(1.035f).setDuration(150).start();
        scroll.postOnAnimation(frame);
    }
    void autoScroll(){
        if(!dragging)return;
        scroll.getLocationOnScreen(location);
        int edge=a.dp(62);
        float relative=y-location[1];
        float dy=relative<edge?relative-edge:Math.max(0,relative-scroll.getHeight()+edge);
        if(!blocked&&(dy>0?y-startY>slop&&to<rows.size()-1:dy<0&&startY-y>slop&&to>0)){
            int old=scroll.getScrollY();
            scroll.scrollBy(0,Math.round(a.dp(8)*Math.max(-1f,Math.min(1f,dy/edge))));
            if(scroll.getScrollY()!=old)move();
        }
        scroll.postOnAnimation(frame);
    }
    int destination(int index){
        return index<=from?rows.get(index).getTop():rows.get(index).getBottom()-held.getHeight();
    }
    void move(){
        float desired=held.getTop()+y-startY+scroll.getScrollY()-startScroll;
        int target=to;
        while(target+1<rows.size()&&desired>(destination(target)+destination(target+1))*.5f+a.dp(3))target++;
        while(target>0&&desired<(destination(target)+destination(target-1))*.5f-a.dp(3))target--;
        blocked=false;
        if(target!=to){
            int dir=Integer.signum(target-to);
            int previous=to;
            while(to!=target){
                DayOrder candidate=DayOrder.preview(tasks,from,to+dir);
                if(candidate==null){blocked=true;break;}
                plan=candidate;to+=dir;
            }
            if(previous!=to)position(false);
        }
        float low=rows.get(0).getTop(),high=rows.get(rows.size()-1).getBottom()-held.getHeight();
        if(blocked)desired=destination(to);
        held.setTranslationY(Math.max(low,Math.min(high,desired))-held.getTop());
    }
    void position(boolean release){
        int pos=rows.get(0).getTop();
        for(int i=0;i<plan.order.size();i++){
            Task task=plan.order.get(i);
            LinearLayout row=(LinearLayout)rows.get(tasks.indexOf(task));
            if(!task.time.isEmpty())((TextView)row.getChildAt(0)).setText(plan.times.getOrDefault(task,task.time));
            if(row!=held||release)slide(row,pos-row.getTop());
            pos+=row.getHeight();
            if(i+1<rows.size()){
                View line=panel.getChildAt(i*2+1);
                slide(line,pos-line.getTop());pos+=line.getHeight();
            }
        }
    }
    void slide(View v,float offset){
        v.animate().translationY(offset).setDuration(165).setInterpolator(new DecelerateInterpolator()).start();
    }
    void drop(){
        dragging=false;dropping=true;scroll.removeCallbacks(frame);
        panel.requestDisallowInterceptTouchEvent(false);
        position(true);
        held.animate().scaleX(1).scaleY(1).setDuration(165).start();
        if(from!=to){
            try{
                plan.apply(a.tasks);a.save();
            }catch(RuntimeException error){
                a.tasks=a.db.load();a.toast(a.english?"Could not save order":"Не удалось сохранить порядок");
            }
        }else if(blocked)a.toast(a.english?"Fixed or overlapping time":"Время закреплено или дела пересекаются");
        a.loop.postDelayed(settle,175);
    }
    void finish(){
        if(a.dayDrag!=this)return;
        dropping=false;a.dayDrag=null;a.moving=false;
        if(from==to){
            held.setTranslationZ(0);held.setBackground(null);
        }else if(panel.isAttachedToWindow())a.render(0,true);
    }
    void cancel(){
        armed=false;a.loop.removeCallbacks(pickup);
        if(a.dayDrag!=this)return;
        scroll.removeCallbacks(frame);a.loop.removeCallbacks(settle);
        dragging=dropping=false;a.moving=false;a.dayDrag=null;
        panel.requestDisallowInterceptTouchEvent(false);
        for(int i=0;i<panel.getChildCount();i++){
            View child=panel.getChildAt(i);
            child.animate().cancel();child.setTranslationY(0);
        }
        held.setScaleX(1);held.setScaleY(1);held.setTranslationZ(0);held.setBackground(null);
        for(int i=0;i<tasks.size();i++)if(!tasks.get(i).time.isEmpty())
            ((TextView)((LinearLayout)rows.get(i)).getChildAt(0)).setText(tasks.get(i).time);
    }
}
