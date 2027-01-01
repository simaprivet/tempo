package io.simaprivet.planner;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import static android.view.ViewGroup.LayoutParams.*;

final class Composer {
    static final class Entry {
        final String text;
        final boolean mine;
        Entry(String text,boolean mine){this.text=text;this.mine=mine;}
    }
    static final class State {
        LocalDate day;
        String input="";
        final List<Entry> turns=new ArrayList<>();
        final List<String> neural=new ArrayList<>(),proxy=new ArrayList<>();
        final List<Task> rows=new ArrayList<>();
        final EditIntent intent=new EditIntent();
        final ScheduleEdit edits=new ScheduleEdit();
        boolean editing(){return !edits.originals.isEmpty();}
        final Set<Task> off=new HashSet<>();
        Composer visible;
        Qwen pending;
        String pendingText;
        ChatFile file;
        boolean loading,replan,fromCard;
        Qwen.Answer deferred;
        List<String> context(boolean paid){return paid?proxy:neural;}
        void clearHistory(){file=null;intent.clear();turns.clear();neural.clear();proxy.clear();}
        void clear(){replan=fromCard=false;file=null;intent.clear();edits.originals.clear();day=null;input="";rows.clear();off.clear();}
        void complete(Qwen sender,String raw,Qwen.Answer answer,String error){
            if(sender!=pending)return;
            pending=null;pendingText=null;
            if(answer==null){
                input=raw;
                turns.add(new Entry(error,false));
            }else{
                String reply=answer.reply;
                if(answer.clarifyDay!=null&&rows.isEmpty())day=answer.clarifyDay;
                if(!answer.items.isEmpty()||!reply.contains("?"))file=null;
                turns.add(new Entry(reply,false));
                if(sender.connected()&&sender.generation==sender.prefs.getInt("generation",0)){
                    List<String> recent=context(sender.proxy);
                    recent.add(raw);recent.add(reply);
                    while(recent.size()>4)recent.remove(0);
                }
                deferred=answer;
            }
            if(visible!=null&&visible.dialog.isShowing())visible.resumeChat();
        }
    }
    final Main a;
    final Editor editor;
    final Dialog dialog;
    final State state;
    final LinearLayout chat,manual,body,bar,summary;
    final TextView first,last,send,apply,dayChip;
    final ScrollView scroller;
    final EditText message;
    final Pager pager;
    final ChatPicker picker;
    final View marker;
    boolean expanded;
    String tr(String ru,String en){return a.english?en:ru;}
    Composer(Editor e,LinearLayout form){
        a=e.a;editor=e;dialog=e.dialog;manual=form;state=a.draft;
        chat=a.box(false);bar=a.box(true);body=a.box(false);summary=a.box(true);
        scroller=new ScrollView(a){
            public boolean dispatchTouchEvent(MotionEvent event){return state.pending!=null||super.dispatchTouchEvent(event);}
        };pager=new Pager();
        first=tab(tr("Чат","Chat"),false);last=tab(tr("Дело","Task"),true);
        dayChip=a.button("",false,this::datePicker);
        dayChip.setTextSize(14);dayChip.setMinHeight(a.dp(40));dayChip.setBackground(a.bg(a.pane,19));
        a.pad(dayChip,16,6);
        marker=new View(a);marker.setBackground(a.bg(a.accent,18));
        picker=new ChatPicker(this);
        message=new EditText(a);send=new TextView(a){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            protected void onDraw(Canvas c){
                float x=getWidth()/2f,y=getHeight()/2f,h=a.dp(8),w=a.dp(7);
                pen.setColor(a.on);pen.setStrokeWidth(getResources().getDisplayMetrics().density*1.65f);pen.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(x,y+h,x,y-h,pen);
                c.drawLine(x-w,y-h+w,x,y-h,pen);c.drawLine(x+w,y-h+w,x,y-h,pen);
            }
        };
        a.hit(send,this::submit);
        apply=a.button("",true,this::save);
        expanded=state.rows.isEmpty()||!state.turns.isEmpty();
    }
    TextView tab(String name,boolean task){
        TextView v=a.text(name,15,a.ink,true);v.setGravity(Gravity.CENTER);a.hit(v,()->pager.settle(task));return v;
    }
    void keyboard(boolean show){
        InputMethodManager im=a.getSystemService(InputMethodManager.class);
        if(show){editor.title.requestFocus();im.showSoftInput(editor.title,0);}
        else im.hideSoftInputFromWindow(pager.getWindowToken(),0);
    }
    final class Pager extends FrameLayout{
        boolean task,drag;
        float startX,startY,pos;
        ValueAnimator animation;
        Pager(){super(Composer.this.a);task=!state.fromCard&&state.pending==null&&state.deferred==null&&a.prefs.getBoolean("manualFirst",false);pos=task?1:0;}
        void position(float x){
            pos=Math.max(0,Math.min(1,x));chat.setTranslationX(-getWidth()*pos);manual.setTranslationX(getWidth()*(1-pos));
            marker.setTranslationX(first.getWidth()*pos);
            first.setTextColor(pos<.5?a.on:a.ink);last.setTextColor(pos<.5?a.ink:a.on);
        }
        protected void onLayout(boolean change,int l,int t,int r,int b){super.onLayout(change,l,t,r,b);position(pos);}
        void settle(boolean next){
            if(state.pending!=null)return;
            if(animation!=null)animation.cancel();
            task=next;drag=false;
            first.setSelected(!task);last.setSelected(task);
            chat.setImportantForAccessibility(task?4:1);manual.setImportantForAccessibility(task?1:4);
            animation=ValueAnimator.ofFloat(pos,task?1:0);
            animation.setDuration(230);animation.addUpdateListener(v->position((float)v.getAnimatedValue()));animation.start();
            keyboard(task);
        }
        public boolean onInterceptTouchEvent(MotionEvent e){
            if(state.pending!=null)return false;
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                drag=false;startX=e.getX();startY=e.getY();
            }else if(e.getActionMasked()==MotionEvent.ACTION_MOVE){
                float dx=e.getX()-startX;
                if(Math.abs(dx)>a.dp(15)&&Math.abs(dx)>Math.abs(e.getY()-startY)*1.6f&&(task?dx>0:dx<0)){
                    if(animation!=null)animation.cancel();drag=true;return true;
                }
            }
            return false;
        }
        public boolean onTouchEvent(MotionEvent e){
            if(!drag)return super.onTouchEvent(e);
            float dx=(e.getX()-startX)/Math.max(1,getWidth());
            if(e.getActionMasked()==MotionEvent.ACTION_MOVE)position((task?1:0)+dx);
            else if(e.getActionMasked()==MotionEvent.ACTION_UP)settle(Math.abs(dx)>.22?dx<0:task);
            else if(e.getActionMasked()==MotionEvent.ACTION_CANCEL)settle(task);
            return true;
        }
    }
    void open(){
        FrameLayout root=new FrameLayout(a);
        root.addView(new View(a){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path leaves=PathParser.createPathFromPathData("M406 106 Q345 78 281 117 Q348 130 406 106 M392 112 Q321 119 304 178 Q356 168 392 112 M399 149 Q359 156 346 202 Q382 195 399 149 M395 100 Q353 62 291 80 Q341 107 395 100");
            final Path hills=PathParser.createPathFromPathData("M0 660 Q62 643 116 724 Q184 805 259 812 L0 812 Z");
            final Path clay=PathParser.createPathFromPathData("M0 760 Q50 667 144 739 Q231 799 353 812 L0 812 Z");
            protected void onDraw(Canvas c){
                c.drawColor(a.light?0xffefe6d4:0xff291f19);c.scale(getWidth()/390f,getHeight()/812f);
                paint.setColor(a.light?0xffc7c9af:0xff484834);c.drawPath(leaves,paint);c.drawPath(hills,paint);
                paint.setColor(a.light?0xffd5b79c:0xff6a4937);c.drawPath(clay,paint);
            }
        },MATCH_PARENT,MATCH_PARENT);
        LinearLayout shell=a.box(false);root.addView(shell,MATCH_PARENT,MATCH_PARENT);
        shell.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout head=a.box(true);a.pad(head,10,7);shell.addView(head);
        a.gap(head,44);FrameLayout tabs=new FrameLayout(a);tabs.setBackground(a.bg(a.pane,22));a.pad(tabs,3,3);
        LinearLayout labels=a.box(true);labels.addView(first,new LinearLayout.LayoutParams(0,a.dp(39),1));labels.addView(last,new LinearLayout.LayoutParams(0,a.dp(39),1));
        tabs.addView(marker,1,a.dp(39));tabs.addView(labels);a.fill(head,tabs);
        first.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol){marker.getLayoutParams().width=r-l;marker.requestLayout();pager.position(pager.pos);}
        });
        TextView close=a.text("×",23,a.ink,false);close.setGravity(Gravity.CENTER);close.setContentDescription(a.tr("Закрыть"));
        a.hit(close,dialog::dismiss);head.addView(close,a.dp(44),a.dp(44));
        shell.addView(pager,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        pager.addView(chat,MATCH_PARENT,MATCH_PARENT);pager.addView(manual,MATCH_PARENT,MATCH_PARENT);
        scroller.setVerticalScrollBarEnabled(false);scroller.addView(body);a.pad(body,16,6);
        LinearLayout.LayoutParams chip=new LinearLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT);
        chip.gravity=Gravity.CENTER_HORIZONTAL;chip.setMargins(a.dp(16),a.dp(3),a.dp(16),a.dp(6));
        chat.addView(dayChip,chip);
        chat.addView(scroller,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        LinearLayout footer=a.box(false);a.pad(footer,14,9);chat.addView(footer);
        footer.addView(summary);footer.addView(picker.chip);bar.addView(picker.clip,a.dp(38),a.dp(42));bar.setBackground(a.bg(a.pane,23));a.pad(bar,5,4);
        message.setTextSize(15);message.setTextColor(a.ink);message.setHintTextColor(a.mut);message.setBackground(null);
        message.setMaxLines(4);message.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        message.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2500)});a.pad(message,10,8);
        message.setText(state.input);message.setSelection(message.length());
        message.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable s){state.input=s.toString();ready();}
        });
        a.fill(bar,message);send.setBackground(a.bg(a.accent,22));a.pad(send,0,0);
        send.setContentDescription(tr("Отправить","Send"));bar.addView(send,a.dp(42),a.dp(42));
        footer.addView(bar);a.space(footer,8);footer.addView(apply);
        dialog.setContentView(root);dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        shell.setFocusableInTouchMode(true);shell.requestFocus();state.visible=this;
        dialog.setOnDismissListener(d->{if(state.visible==this)state.visible=null;});
        dialog.show();resumeChat();
        pager.settle(pager.task);
        root.setTranslationY(a.dp(32));root.setAlpha(.2f);root.animate().alpha(1).translationY(0).setDuration(210).start();
    }
    void ready(){
        picker.refresh();
        boolean typing=!state.loading&&state.pending==null&&(!state.input.trim().isEmpty()||state.file!=null);
        send.setEnabled(typing);send.setAlpha(typing?1:.45f);
        apply.setVisibility(typing||state.loading||state.rows.isEmpty()||state.fromCard&&state.rows.stream().noneMatch(t->!state.off.contains(t)&&state.edits.changed(t))?View.GONE:View.VISIBLE);
    }
    LocalDate day(){return state.day==null?(a.tab==1?a.day:LocalDate.now()):state.day;}
    boolean multi(){return state.rows.size()>1&&!state.rows.get(0).date.equals(state.rows.get(state.rows.size()-1).date);}
    void syncDay(){if(!state.rows.isEmpty())state.day=LocalDate.parse(state.rows.get(0).date);}
    String date(){
        if(multi())return a.fmt(day(),"d MMM")+" – "+a.fmt(LocalDate.parse(state.rows.get(state.rows.size()-1).date),"d MMM yyyy")+"  ⌄";
        LocalDate d=day();
        String when=d.equals(LocalDate.now())?a.tr("Сегодня"):d.equals(LocalDate.now().plusDays(1))?a.tr("Завтра"):a.fmt(d,"EEE");
        return when+", "+a.fmt(d,"d MMMM")+"  ⌄";
    }
    void datePicker(){
        Sheet.date(a,day(),d->{
            long shift=d.toEpochDay()-day().toEpochDay();
            Runnable change=()->{
                for(Task t:state.rows)t.date=LocalDate.parse(t.date).plusDays(shift).toString();
                state.day=d;draw();
            };
            if(multi()&&shift!=0)a.ask(tr("Сдвинуть весь план?","Shift the whole plan?"),tr("Первый день · ","First day · ")+a.fmt(d,"d MMMM yyyy"),change);
            else change.run();
        });
    }
    List<Task> unchanged(){
        if(!state.editing())return a.tasks;
        Set<String> editing=new HashSet<>();
        for(Task t:state.rows)if(!state.off.contains(t))editing.add(t.id);
        List<Task> saved=new ArrayList<>();
        for(Task t:a.tasks)if(!editing.contains(t.id))saved.add(t);
        return saved;
    }
    void draw(){
        body.removeAllViews();summary.removeAllViews();
        if(state.file!=null&&!state.file.matches(new Qwen(a))&&state.pending==null)state.file=null;
        ready();dayChip.setText(date());dayChip.setEnabled(state.pending==null);
        boolean empty=state.rows.isEmpty();
        scroller.setFillViewport(empty&&!state.turns.isEmpty());
        body.setGravity(empty&&!state.turns.isEmpty()?Gravity.BOTTOM:Gravity.TOP);
        Qwen q=new Qwen(a);
        boolean ai=q.enabled();
        TextView mode=a.text(ai?(q.proxy?"API  ⌄":"Qwen  ⌄"):tr("Локально  ⌄","Local  ⌄"),14,a.accent,true);
        mode.setMinHeight(a.dp(44));mode.setGravity(Gravity.CENTER_VERTICAL);a.pad(mode,7,0);
        a.hit(mode,()->{
            if(state.loading||state.file!=null){a.toast(tr("Сначала уберите вложение","Remove the attachment first"));return;}
            q.setup(this::draw);
        });summary.addView(mode);
        if(expanded||empty)for(int i=0;i<state.turns.size();i++){
            boolean mine=state.turns.get(i).mine;
            TextView line=a.text(state.turns.get(i).text,15,a.ink,false);
            line.setBackground(a.bg(mine?(a.light?0xffdce0ca:0xff44432f):a.pane,17));
            a.pad(line,14,10);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT);
            lp.gravity=mine?Gravity.END:Gravity.START;
            if(mine)lp.leftMargin=a.dp(28);else lp.rightMargin=a.dp(28);
            body.addView(line,lp);a.space(body,10);
        }
        message.setHint(ai?(q.proxy?tr("Сообщение","Message"):tr("Написать Qwen","Message Qwen")):empty?tr("Список дел","Task list"):tr("Добавить ещё","Add more"));
        if(state.editing())message.setHint(state.fromCard?tr("Вопрос или правка","Question or change"):tr("Что изменить?","What should change?"));
        if(empty&&(ai||!state.turns.isEmpty())){
            if(state.turns.isEmpty()){
                a.space(body,40);body.addView(a.text(tr("Что запланируем?","What’s the plan?"),19,a.ink,true));a.space(body,10);
                body.addView(a.text(tr("Опишите планы или напишите «Составь план на завтра по прошлым расписаниям».","Describe your plans or ask “Plan tomorrow based on my previous schedules”."),15,a.mut,false));
                a.space(body,16);
            }else{
                summary.addView(new Space(a),new LinearLayout.LayoutParams(0,0,1));
                TextView clear=a.button(tr("Очистить","Clear"),false,()->a.ask(tr("Очистить диалог?","Clear conversation?"),tr("Реплики удалятся с устройства.","Messages will be removed from this device."),()->{state.clearHistory();draw();}));
                clear.setBackground(null);a.pad(clear,4,0);summary.addView(clear);
            }
        }else if(empty){
            a.space(body,40);
            body.addView(a.text(tr("Что запланируем?","What’s the plan?"),20,a.ink,true));a.space(body,10);
            body.addView(a.text(tr("По одному делу в строке. Время и длительность можно пропустить.","One task per line. Time and duration are optional."),14,a.mut,false));
            a.space(body,18);
            String example=tr("17:00 Английский 1 ч\n18:30 Тренировка 45 мин\n20:00 Чтение 30 мин","17:00 English 1 h\n18:30 Workout 45 min\n20:00 Reading 30 min");
            LinearLayout panel=a.panel(body);
            panel.addView(a.text(tr("Пример","Example"),13,a.accent,true));a.space(panel,8);
            TextView sample=a.text(example,15,a.ink,false);sample.setLineSpacing(a.dp(5),1);panel.addView(sample);a.space(panel,12);
            panel.addView(a.button(tr("Вставить пример","Use example"),false,()->{
                if(!state.input.trim().isEmpty()){a.toast(tr("Сначала отправьте или уберите свой текст","Send or clear your text first"));return;}
                message.setText(example);message.setSelection(message.length());
            }));

        }else{
            int minutes=0,n=0;
            for(Task t:state.rows)if(!state.off.contains(t)){minutes+=t.minutes;n++;}
            body.addView(a.text((state.editing()?tr("Изменения","Changes"):tr("Черновик","Draft"))+"  ·  "+n+tr(" из "," of ")+state.rows.size()+"  ·  "+Quick.length(a,minutes),14,a.mut,false));
            a.space(body,18);
            Task prev=null;
            String group="";
            for(Task t:state.rows){
                if(!group.equals(t.date)){
                    group=t.date;prev=null;
                    if(multi()){
                        a.space(body,6);body.addView(a.text(a.fmt(LocalDate.parse(group),"EEE, d MMMM"),15,a.accent,true));a.space(body,10);
                    }
                }
                if(!state.off.contains(t)&&prev!=null&&!prev.time.isEmpty()&&!t.time.isEmpty()){
                    long gap=(t.at()-prev.at())/60000-prev.minutes;
                    long end=prev.at()+prev.minutes*60000L;
                    if(gap>0&&gap<=60&&a.tasks.stream().noneMatch(x->x.open()&&!x.time.isEmpty()&&!x.date.isEmpty()&&x.at()<t.at()&&x.at()+x.minutes*60000L>end)){
                        TextView rest=a.text(Quick.length(a,(int)gap)+tr(" между делами"," between tasks"),13,a.mut,false);
                        rest.setPadding(a.dp(76),0,0,a.dp(10));body.addView(rest);
                    }
                }
                row(t);if(!state.off.contains(t))prev=t;
            }
            TextView history=a.button((expanded?"⌃  ":"⌄  ")+tr("Диалог","Conversation"),false,()->{
                expanded=!expanded;draw();scroller.scrollTo(0,0);
                body.setAlpha(.45f);body.setTranslationY(a.dp(expanded?-8:8));body.animate().alpha(1).translationY(0).setDuration(180).start();
            });
            a.pad(history,2,0);history.setTextSize(14);history.setBackground(null);history.setTextColor(a.ink);a.fill(summary,history);
            TextView clear=a.button(tr("Очистить","Clear"),false,()->a.ask(tr("Очистить черновик?","Clear draft?"),tr("Сохранённые дела останутся.","Saved tasks will stay."),()->{
                state.clear();expanded=true;message.setText("");draw();reveal(false);
            }));
            clear.setBackground(null);a.pad(clear,5,0);clear.setTextSize(14);clear.setTextColor(a.clay);summary.addView(clear);
            int changed=state.editing()?(int)state.rows.stream().filter(t->!state.off.contains(t)&&state.edits.changed(t)).count():n;
            apply.setText((state.editing()?tr("Сохранить изменения","Save changes"):tr("Добавить","Add"))+"  ·  "+changed);
            if(state.fromCard&&changed==0)apply.setVisibility(View.GONE);
            apply.setEnabled(changed>0);apply.setAlpha(changed>0?1:.45f);
        }
    }
    void row(Task t){
        boolean selected=!state.off.contains(t);
        LinearLayout row=a.box(true);row.setTag(t);body.addView(row);a.space(body,11);
        TextView clock=a.text(t.time.isEmpty()?"– : –":t.time,15,a.ink,true);
        clock.setGravity(Gravity.CENTER_VERTICAL);row.addView(clock,a.dp(50),a.dp(52));
        a.hit(clock,()->Sheet.clock(a,t.time.isEmpty()?LocalTime.of(9,0):LocalTime.parse(t.time),
            v->{t.time=v.toString();sort();draw();},()->{t.time="";t.strict=false;sort();draw();}));
        View rail=new View(a){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            protected void onDraw(Canvas c){
                float x=getWidth()*.38f,y=getHeight()/2f,r=a.dp(4);
                pen.setColor(a.withAlpha(a.accent,.52f));pen.setStrokeWidth(a.dp(1));
                c.drawLine(x,0,x,y-r,pen);c.drawLine(x,y+r,x,getHeight(),pen);
                pen.setStyle(Paint.Style.STROKE);pen.setColor(a.accent);pen.setStrokeWidth(a.dp(2));
                c.drawCircle(x,y,r,pen);pen.setStyle(Paint.Style.FILL);
            }
        };
        row.addView(rail,a.dp(21),MATCH_PARENT);
        LinearLayout card=a.box(true);a.fill(row,card);card.setBackground(a.bg(a.pane,17));card.setMinimumHeight(a.dp(72));
        if(state.rows.size()>1){
            TextView grip=a.text("⠿",19,a.mut,false);grip.setGravity(Gravity.CENTER);
            card.addView(grip,a.dp(33),a.dp(60));grip.setContentDescription(tr("Поменять местами","Swap tasks"));
            grip.setOnTouchListener(new View.OnTouchListener(){
                float start;
                public boolean onTouch(View v,MotionEvent ev){
                    switch(ev.getActionMasked()){
                        case MotionEvent.ACTION_DOWN:
                            v.getParent().requestDisallowInterceptTouchEvent(true);start=ev.getRawY();
                            card.setElevation(a.dp(7));row.setTranslationZ(a.dp(8));return true;
                        case MotionEvent.ACTION_MOVE:card.setTranslationY(ev.getRawY()-start);return true;
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            card.setElevation(0);row.setTranslationZ(0);
                            float y=row.getTop()+row.getHeight()/2f+card.getTranslationY();card.setTranslationY(0);
                            if(ev.getActionMasked()==MotionEvent.ACTION_UP)for(int j=0;j<body.getChildCount();j++){
                                View target=body.getChildAt(j);
                                if(target.getTag() instanceof Task&&target!=row&&y>=target.getTop()&&y<=target.getBottom()){
                                    Task other=(Task)target.getTag();String time=t.time;t.time=other.time;other.time=time;
                                    String date=t.date;t.date=other.date;other.date=date;
                                    Collections.swap(state.rows,state.rows.indexOf(t),state.rows.indexOf(other));draw();break;
                                }
                            }
                            return true;
                    }
                    return true;
                }
            });
        }else a.gap(card,12);
        LinearLayout info=a.box(false);a.pad(info,0,12);a.fill(card,info);
        info.addView(a.text(t.title,15,a.ink,true));a.space(info,4);
        info.addView(a.text(Quick.length(a,t.minutes),13,a.mut,false));
        if(state.edits.changed(t)){
            Task old=state.edits.originals.get(t.id);
            String before=(old.title.equals(t.title)?"":old.title+" · ")+a.fmt(LocalDate.parse(old.date),"d MMM yyyy")+"  "+
                (old.time.isEmpty()?a.tr("Без времени"):old.time)+" · "+Quick.length(a,old.minutes);
            a.space(info,5);info.addView(a.text(tr("Было · ","Before · ")+before,13,a.mut,false));
        }
        a.hit(info,()->edit(t));
        Task conflict=selected?busy(t):null;
        if(conflict!=null){
            a.space(info,4);info.addView(a.text(tr("Совпадение · ","Overlap · ")+conflict.title,13,a.clay,false));
            if(!t.time.isEmpty()&&!PlanTemplate.duplicate(t,conflict)){
                String slot=alternative(t,unchanged(),state.rows,state.off,System.currentTimeMillis());
                if(!slot.isEmpty()){
                    a.space(info,6);
                    TextView suggest=a.button(tr("На ","Move to ")+slot,false,()->{t.time=slot;sort();draw();});
                    suggest.setTextColor(a.accent);info.addView(suggest);
                }else info.addView(a.text(tr("Позже нет места. Выберите другую дату.","No later slot. Choose another date."),13,a.mut,false));
            }
        }
        CheckBox b=new CheckBox(a);b.setChecked(selected);b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.accent));
        b.setContentDescription(t.title);card.addView(b,a.dp(42),a.dp(50));
        b.setOnCheckedChangeListener((v,on)->{if(on)state.off.remove(t);else state.off.add(t);draw();});
        info.setAlpha(selected?1:.5f);
    }
    static String alternative(Task task,List<Task> saved,List<Task> draft,Set<Task> off,long now){
        if(task.time.isEmpty())return "";
        ZoneId zone=ZoneId.systemDefault();
        long limit=LocalDate.parse(task.date).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long start=Math.max(task.at(),((now+59999)/60000)*60000);
        long length=60000L*Math.max(task.minutes,1);
        List<long[]> spans=new ArrayList<>();
        for(List<Task> list:Arrays.asList(saved,draft))for(Task x:list){
            if(x==task||off.contains(x)||x.trash||x.status.equals(Main.status[4])||x.kind.equals(Main.kinds[3])||
                x.time.isEmpty()||x.date.isEmpty()||x.date.compareTo(task.date)>0)continue;
            long from=x.at(),until=from+60000L*Math.max(1,x.minutes);
            if(until>start&&from<limit)spans.add(new long[]{from,until});
        }
        spans.sort(Comparator.comparingLong(x->x[0]));
        for(long[] span:spans){
            if(start+length<=span[0])break;
            start=Math.max(start,span[1]);
        }
        return start+length>limit?"":Instant.ofEpochMilli(start).atZone(zone).toLocalTime().toString();
    }
    void sort(){state.rows.sort(Task.ORDER);syncDay();}
    void edit(Task t){
        Sheet s=new Sheet(a,tr("Дело","Task"));EditText title=Sheet.input(a,a.tr("Название дела"));title.setText(t.title);s.add(title);
        LocalDate[] when={LocalDate.parse(t.date)};
        TextView date=a.button(a.fmt(when[0],"d MMMM yyyy"),false,()->{});
        a.hit(date,()->Sheet.date(a,when[0],d->{when[0]=d;date.setText(a.fmt(d,"d MMMM yyyy"));}));s.add(date);
        int[] minutes={t.minutes};
        TextView length=a.button(Quick.length(a,t.minutes),false,()->{});
        a.hit(length,()->Quick.duration(a,minutes[0],n->{minutes[0]=n;length.setText(Quick.length(a,n));}));s.add(length);
        s.add(a.button(tr("Убрать из плана","Remove from plan"),false,()->{
            s.dialog.dismiss();state.rows.remove(t);state.off.remove(t);state.edits.originals.remove(t.id);if(state.rows.isEmpty())state.replan=state.fromCard=false;syncDay();draw();
        }));
        s.done(a.tr("Применить"),()->{
            String name=title.getText().toString().trim();if(name.isEmpty()){title.setError(a.tr("Введите название"));return;}
            t.title=name;t.minutes=minutes[0];t.date=when[0].toString();sort();s.dialog.dismiss();draw();
        });s.show();
    }
    Task busy(Task t){
        for(Task x:unchanged())if(PlanTemplate.duplicate(t,x)||PlanTemplate.conflict(t,x))return x;
        for(Task x:state.rows)if(t!=x&&!state.off.contains(x)&&(PlanTemplate.duplicate(t,x)||PlanTemplate.conflict(t,x)))return x;
        return null;
    }
    static final Pattern START=Pattern.compile("^(\\d{1,2}):(\\d{2})\\s+");
    static final Pattern LENGTH=Pattern.compile("(?iu)\\s+(\\d{1,5})\\s*(мин(?:ут[ыа]?)?|min|ч(?:ас(?:а|ов)?)?|h)$");
    static Task parse(String line,int minutes){
        Task t=new Task();t.minutes=minutes;String title=line.trim();
        Matcher clock=START.matcher(title);
        if(clock.find()){
            t.time=LocalTime.of(Integer.parseInt(clock.group(1)),Integer.parseInt(clock.group(2))).toString();
            title=title.substring(clock.end()).trim();
        }
        Matcher length=LENGTH.matcher(title);
        if(length.find()){
            int n=Integer.parseInt(length.group(1))*(length.group(2).matches("(?iu)[чh].*")?60:1);
            if(n<1||n>1440)throw new IllegalArgumentException();
            t.minutes=n;title=title.substring(0,length.start()).trim();
        }
        if(title.isEmpty())throw new IllegalArgumentException();
        t.title=title;return t;
    }
    void reveal(boolean animate){
        if(state.turns.isEmpty())return;
        View last=body.getChildAt(state.turns.size()*2-2);
        if(last==null||!expanded)return;
        last.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){
                last.getViewTreeObserver().removeOnPreDrawListener(this);
                if(last.getParent()!=body)return true;
                int top=last.getTop();
                scroller.scrollTo(0,Math.max(0,top-Math.max(a.dp(12),scroller.getHeight()-last.getHeight()-a.dp(12))));
                if(animate&&last.getHeight()<scroller.getHeight()){
                    last.setPivotX(last.getWidth());last.setPivotY(last.getHeight());
                    last.setTranslationY(Math.min(a.dp(90),Math.max(a.dp(50),scroller.getHeight()-last.getBottom()+scroller.getScrollY())));
                    last.setScaleX(.88f);last.setScaleY(.88f);last.setAlpha(.2f);
                    last.animate().translationY(0).scaleX(1).scaleY(1).alpha(1)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).setDuration(235).start();
                }
                return true;
            }
        });
    }
    void waitFor(Qwen request,String raw){
        state.pending=request;state.pendingText=raw;state.turns.add(new Entry((state.file==null?"":state.file.name+"\n")+raw,true));
        expanded=true;message.setText("");message.clearFocus();draw();processing();reveal(true);
    }
    void processing(){
        Qwen request=state.pending;
        message.setEnabled(false);send.setEnabled(false);send.setAlpha(.45f);apply.setVisibility(View.GONE);
        summary.removeAllViews();
        TextView status=a.text(request.service()+"  ·  "+tr("Думаю…","Thinking…"),14,a.accent,false);
        a.pad(status,7,0);a.fill(summary,status);
        TextView cancel=a.button(a.tr("Отмена"),false,()->{
            request.cancel();
            state.complete(request,state.pendingText,null,tr("Остановлено","Stopped"));
        });
        cancel.setBackground(null);summary.addView(cancel);
    }
    void resumeChat(){
        message.setEnabled(true);
        if(!state.input.equals(message.getText().toString())){message.setText(state.input);message.setSelection(message.length());}
        draw();reveal(false);
        if(state.pending!=null){processing();return;}
        Qwen.Answer answer=state.deferred;state.deferred=null;
        if(answer!=null&&!answer.items.isEmpty())receive(answer);
    }
    void receive(Qwen.Answer answer){
        if(state.editing()){
            for(Task next:answer.items)for(Task row:state.rows)if(row.id.equals(next.id)){
                row.title=next.title;row.date=next.date;row.time=next.time;row.minutes=next.minutes;break;
            }
            sort();expanded=false;draw();scroller.scrollTo(0,0);return;
        }
        Runnable accept=()->{
            if(!dialog.isShowing())return;
            if(!answer.items.isEmpty()){
                state.rows.clear();state.off.clear();state.day=answer.day;
                for(Task t:answer.items){
                    t.priority=a.prefs.getString("defaultPriority",Quick.priorities[0]);
                    state.rows.add(t);
                }
                sort();
            }
            expanded=true;message.setText("");message.clearFocus();keyboard(false);draw();
            reveal(false);
        };
        if(!answer.items.isEmpty()&&!state.rows.isEmpty()){
            StringBuilder preview=new StringBuilder();
            String group="";
            for(Task t:answer.items){
                if(!t.date.equals(group)){
                    if(preview.length()>0)preview.append("\n");
                    group=t.date;preview.append(a.fmt(LocalDate.parse(group),"d MMMM yyyy"));
                }
                preview.append("\n").append(t.time).append("  ").append(t.title).append(" · ").append(Quick.length(a,t.minutes));
            }
            Sheet confirm=new Sheet(a,tr("Заменить черновик?","Replace draft?"));
            ScrollView list=new ScrollView(a);
            list.addView(a.text(preview.toString(),14,a.mut,false));
            confirm.body.addView(list,MATCH_PARENT,Math.min(a.dp(132),a.dp(25)*(1+answer.items.size())));
            a.space(confirm.body,10);
            confirm.done(tr("Заменить","Replace"),()->{confirm.dialog.dismiss();accept.run();});
            confirm.show();
        }else accept.run();
    }
    void localAnswer(String reply){
        if(!dialog.isShowing())return;
        state.turns.add(new Entry(state.input.trim(),true));state.turns.add(new Entry(reply,false));
        state.intent.clear();message.setText("");expanded=true;draw();reveal(true);
    }
    void submit(){
        if(state.pending!=null||state.loading)return;
        String raw=state.input.trim();
        Qwen q=new Qwen(a);
        if(state.file!=null){
            if(!q.enabled()||state.editing()||!state.file.matches(q)){
                a.toast(tr("Сервис изменился. Прикрепите файл заново.","Provider changed. Attach the file again."));state.file=null;ready();return;
            }
            if(raw.isEmpty())raw=tr("Составь расписание по вложению","Build a schedule from the attachment");
            keyboard(false);q.send(this,raw,raw);return;
        }
        if(raw.isEmpty())return;
        if(q.enabled()){
            keyboard(false);
            if(new AssistantMemory(a).handle(this,q,raw))return;
            String instruction=raw;
            if(state.rows.isEmpty()){
                if(DayPlanner.replan(raw)){DayPlanner.offer(this,q,raw);return;}
                EditIntent intent=state.intent;
                intent.resolve(raw,a.tasks,day(),LocalDate.now(),a.english);
                if(!intent.question.isEmpty()){
                    state.turns.add(new Entry(raw,true));state.turns.add(new Entry(intent.question,false));
                    message.setText("");expanded=true;draw();reveal(true);return;
                }
                instruction=intent.instruction;
                for(Task t:intent.targets)state.rows.add(state.edits.select(t));
                if(state.editing())sort();
                intent.clear();
            }
            q.send(this,raw,instruction);
            return;
        }
        if(state.editing()){a.toast(tr("Выберите помощника для правок","Select an assistant to edit"));return;}
        ArrayList<Task> items=new ArrayList<>();
        LocalDate date=day();
        try{
            for(String line:raw.split("\n")){
                if(line.trim().isEmpty())continue;
                Task t=parse(line,a.prefs.getInt("defaultMinutes",30));t.date=date.toString();
                t.priority=a.prefs.getString("defaultPriority",Quick.priorities[0]);
                if(a.tab==2){t.tags=a.tagFilter;t.area=a.filter;if(a.projects.active())t.project=a.projects.path;}
                items.add(t);
            }
        }catch(IllegalArgumentException|DateTimeException bad){
            message.setError(tr("Проверьте время и длительность","Check time and duration"));return;
        }
        if(items.size()+state.rows.size()>60){message.setError(tr("До 60 дел в черновике","Up to 60 tasks per draft"));return;}
        state.day=date;state.turns.add(new Entry(raw,true));state.rows.addAll(items);sort();expanded=false;
        message.setText("");message.clearFocus();keyboard(false);draw();scroller.scrollTo(0,0);
        body.setAlpha(.25f);body.setTranslationY(a.dp(10));body.animate().alpha(1).translationY(0).setDuration(200).start();
    }
    void save(){
        List<Task> chosen=new ArrayList<>();
        for(Task t:state.rows)if(!state.off.contains(t))chosen.add(t);
        boolean editing=state.editing();
        if(editing)chosen.removeIf(t->!state.edits.changed(t));
        if(chosen.isEmpty())return;
        Runnable commit=()->{
            if(!dialog.isShowing()||state.rows.isEmpty()||!state.input.trim().isEmpty())return;
            List<Task> merged;
            if(editing){
                try{merged=state.edits.merge(a.tasks,chosen);}
                catch(IllegalStateException|IllegalArgumentException stale){
                    a.toast(tr("Расписание изменилось. Очистите черновик и выберите дела заново.","Schedule changed. Clear the draft and select tasks again."));return;
                }
            }else{merged=new ArrayList<>(a.tasks);merged.addAll(chosen);}
            try{a.db.save(merged);}catch(RuntimeException failure){a.toast(tr("Не удалось сохранить","Could not save"));return;}
            a.tasks.clear();a.tasks.addAll(merged);dialog.dismiss();a.day=LocalDate.parse(chosen.get(0).date);state.clear();a.tab=a.day.equals(LocalDate.now())?0:1;a.filter="";
            Alerts.schedule(a,a.tasks);AgendaWidget.refresh(a,a.tasks);a.render(0,false);
        };
        if(state.replan&&chosen.stream().anyMatch(t->busy(t)!=null)){
            a.toast(tr("Устраните пересечения в черновике или снимите отметки","Resolve overlapping tasks or uncheck them"));return;
        }
        if(chosen.stream().anyMatch(t->busy(t)!=null))a.ask(editing?tr("Сохранить всё равно?","Save anyway?"):tr("Добавить всё равно?","Add anyway?"),tr("Есть совпадающие дела или пересечения по времени.","Some tasks overlap or already exist."),commit);
        else commit.run();
    }
}
