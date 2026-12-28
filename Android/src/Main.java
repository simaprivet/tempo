package io.simaprivet.planner;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.net.Uri;
import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;
import java.util.stream.*;
import static android.view.ViewGroup.LayoutParams.*;

public class Main extends Activity {
    SharedPreferences prefs;
    Store db;
    ArrayList<Task> tasks;
    int tab,mode=2,ink,mut,accent,pane,base,on,clay;
    boolean light;
    long lastMinute;
    String filter="",scope="Все",today;
    LocalDate day=LocalDate.now();
    LinearLayout page;
    ScrollView scroll;
    FrameLayout root;
    TextView timer;
    Task active;
    Update update;
    Editor editor;
    Handler loop=new Handler(Looper.getMainLooper());
    static final String[] areas={"Личное","Работа","Учёба","Спорт","Дом","Здоровье"};
    static final String[] status={"Запланировано","В процессе","На паузе","Выполнено","Отменено"};
    static final String[] kinds={"Задача","Событие","Привычка","Заметка","Напоминание"};
    static final Locale RU=new Locale("ru");
    int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    String fmt(LocalDate d,String pattern){String s=d.format(DateTimeFormatter.ofPattern(pattern,RU));return Character.toUpperCase(s.charAt(0))+s.substring(1);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void ask(String title,String message,Runnable action){
        new AlertDialog.Builder(this,light?5:4).setTitle(title).setMessage(message).setNegativeButton("Отмена",null)
            .setPositiveButton("Продолжить",(d,w)->action.run()).show();
    }
    void palette(){
        light=prefs.getBoolean("light",false);
        int a=prefs.getInt("accent",0);
        ink=light?0xff372d24:0xfff7ecdc;mut=light?0xff685947:0xffd5c6b6;
        clay=light?0xff934b35:0xffefb096;
        accent=(light?new int[]{0xff516044,0xff79533a,clay}:new int[]{0xffc7d6b3,0xffe6c19e,clay})[a];
        base=light?0xfffaf4e9:0xff2e251f;on=light?0xfffffaf1:0xff28221d;
        pane=prefs.getBoolean("glass",true)?(light?0xeafffbf2:0xe32e2620):base;
    }
    GradientDrawable bg(int color,int r){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));
        if(color==pane)g.setStroke(dp(1),light?0x185f4024:0x21ffefd7);
        return g;
    }
    LinearLayout box(boolean row){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);l.setGravity(row?Gravity.CENTER_VERTICAL:Gravity.START);return l;
    }
    void fill(LinearLayout l,View child){l.addView(child,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));}
    void space(LinearLayout l,int n){l.addView(new Space(this),MATCH_PARENT,dp(n));}
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    TextView text(String str,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(str);v.setTextColor(color);v.setTextSize(size);v.setIncludeFontPadding(false);
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",0));return v;
    }
    void hit(View v,Runnable r){
        v.setClickable(true);v.setFocusable(true);
        v.setOnClickListener(x->{x.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);r.run();});
    }
    TextView button(String s,boolean selected,Runnable run){
        TextView v=text(s,14,selected?on:ink,true);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(46));pad(v,12,8);
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x337F795C),bg(selected?accent:0x127e735e,15),null));
        hit(v,run);return v;
    }
    LinearLayout panel(LinearLayout host){
        LinearLayout l=box(false);l.setBackground(bg(pane,24));pad(l,16,12);host.addView(l);space(host,14);return l;
    }
    void caption(LinearLayout l,String s){
        TextView t=text(s,16,ink,true);pad(t,5,8);l.addView(t);
    }
    void line(LinearLayout l){View v=new View(this);v.setBackgroundColor(light?0x245d4432:0x24f6dcb8);l.addView(v,MATCH_PARENT,dp(1));}
    void pref(String key,boolean val){prefs.edit().putBoolean(key,val).apply();render(0,true);}
    void save(){
        db.save(tasks);Alerts.schedule(this,tasks);AgendaWidget.refresh(this,tasks);
    }
    void changed(){save();render(0,true);}
    void timerStart(Task t){
        if(t.start>0)t.stop(status[2]);
        else{
            for(Task other:tasks)if(other.start!=0)other.stop(status[2]);
            t.start=System.currentTimeMillis();t.status=status[1];
        }
        changed();
    }
    String duration(long ms){long s=ms/1000;return String.format(Locale.US,"%02d:%02d:%02d",s/3600,s/60%60,s%60);}
    final Runnable tick=new Runnable(){public void run(){
        if(timer!=null&&active!=null)timer.setText(timerText());
        long minute=System.currentTimeMillis()/60000;
        if(!moving&&minute!=lastMinute){
            lastMinute=minute;
            if(!LocalDate.now().toString().equals(today)||tab==0||tab==1)render(0,true);
        }
        loop.postDelayed(this,1000);
    }};
    protected void onCreate(Bundle b){
        super.onCreate(b);prefs=getSharedPreferences("prefs",0);db=new Store(this);tasks=db.load();update=new Update(this);
        if(b!=null){tab=b.getInt("tab");day=LocalDate.parse(b.getString("day"));mode=b.getInt("mode");}
        lastMinute=System.currentTimeMillis()/60000;render(0,false);loop.post(tick);
        if(b==null&&prefs.getBoolean("autocheck",true)&&System.currentTimeMillis()-prefs.getLong("checked",0)>21600000)update.check(false);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0&&!prefs.contains("asked")){
            prefs.edit().putBoolean("asked",true).apply();requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);
        }
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("tab",tab);b.putInt("mode",mode);b.putString("day",day.toString());}
    protected void onDestroy(){loop.removeCallbacksAndMessages(null);db.close();super.onDestroy();}
    protected void onResume(){super.onResume();if(update!=null)update.resume();}
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==31&&result==RESULT_OK&&editor!=null&&data!=null)editor.attached(data.getData());
    }
    public void onBackPressed(){if(tab!=0)go(0);else super.onBackPressed();}
    void go(int n){
        int old=tab;tab=n;filter="";
        if(n==0||n==1)day=LocalDate.now();
        render(Integer.compare(n,old),false);
    }
    float downX,downY;
    boolean scrolling,swiping;
    public boolean dispatchTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY(),dx=x-downX,dy=y-downY;
        if(e.getActionMasked()==0){
            downX=x;downY=y;scrolling=false;swiping=false;
            if(x<dp(28)||x>root.getWidth()-dp(28))scrolling=true;
        }else if(e.getActionMasked()==2&&tab<2&&!scrolling&&!moving){
            if(Math.abs(dy)>dp(12)&&!swiping)scrolling=true;
            if(!scrolling&&Math.abs(dx)>dp(22)&&Math.abs(dx)>2*Math.abs(dy)&&(tab==0?dx>0:dx<0)){
                if(!swiping){
                    MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(3);super.dispatchTouchEvent(cancel);cancel.recycle();swiping=true;
                }
                scroll.setTranslationX(dx*.45f);scroll.setAlpha(Math.max(.45f,1-Math.abs(dx)/root.getWidth()));return true;
            }
        }
        if(swiping&&(e.getActionMasked()==1||e.getActionMasked()==3)){
            swiping=false;
            if(e.getActionMasked()==1&&Math.abs(dx)>dp(72))go(1-tab);
            else scroll.animate().translationX(0).alpha(1).setDuration(180).start();
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    void render(int direction,boolean keep){
        int offset=keep&&scroll!=null?scroll.getScrollY():0;
        palette();today=LocalDate.now().toString();active=null;timer=null;
        if(tab==0)day=LocalDate.now();
        root=new FrameLayout(this);root.addView(new Wall(this,light),MATCH_PARENT,MATCH_PARENT);
        root.setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        LinearLayout body=box(false);body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(0,i.getSystemWindowInsetTop(),0,i.getSystemWindowInsetBottom());return i;});
        root.addView(body,MATCH_PARENT,MATCH_PARENT);
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        page=box(false);pad(page,16,16);scroll.addView(page,new ScrollView.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
        int width=Math.min(getResources().getDisplayMetrics().widthPixels,dp(700));
        body.addView(scroll,new LinearLayout.LayoutParams(width,0,1));
        if(tab==0)agenda();if(tab==1)calendar();if(tab==2)plans();if(tab==3)settings();
        LinearLayout nav=box(true);nav.setBackground(bg(pane,34));pad(nav,6,6);
        for(int i=0;i<5;i++){
            int n=i<2?i:i-1;
            if(i==2){TextView plus=button("＋",true,()->edit(null));plus.setTextSize(25);plus.setBackground(bg(accent,28));pad(plus,0,0);
                plus.setContentDescription("Добавить");nav.addView(plus,dp(50),dp(50));continue;}
            LinearLayout chip=box(false);chip.setGravity(Gravity.CENTER);chip.setMinimumHeight(dp(53));
            String label=new String[]{"Сегодня","Календарь","Планы","Профиль"}[n];
            int tint=n==tab?accent:mut;
            ImageView image=new ImageView(this);
            String p=new String[]{"M3 10 L12 3 L21 10 V21 H15 V14 H9 V21 H3 Z","M3 6 Q3 4 5 4 H19 Q21 4 21 6 V19 Q21 21 19 21 H5 Q3 21 3 19 Z M3 9 H21 M8 2 V6 M16 2 V6","M3 6 L5 8 L9 4 M12 6 H21 M3 16 L5 18 L9 14 M12 16 H21","M12 3 A4 4 0 1 1 11.99 3 M4 21 Q4 14 12 14 Q20 14 20 21"}[n];
            image.setImageDrawable(new Glyph(p,tint));chip.addView(image,dp(22),dp(22));space(chip,3);
            TextView navLabel=text(label,11,tint,n==tab);navLabel.setGravity(Gravity.CENTER);
            navLabel.setMaxLines(1);navLabel.setAutoSizeTextTypeUniformWithConfiguration(9,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            chip.addView(navLabel,MATCH_PARENT,dp(16));if(n==tab)chip.setBackground(bg(light?0x12516743:0x16c7d6b3,24));
            hit(chip,()->go(n));fill(nav,chip);
            if(n==tab&&direction!=0){image.setScaleX(.7f);image.setScaleY(.7f);image.animate().scaleX(1).scaleY(1).setDuration(250).setInterpolator(new android.view.animation.OvershootInterpolator()).start();}
        }
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(width-dp(22),WRAP_CONTENT);np.setMargins(0,dp(4),0,dp(10));body.addView(nav,np);
        setContentView(root);root.requestApplyInsets();
        ScrollView view=scroll;view.post(()->view.scrollTo(0,offset));
        if(direction!=0){
            scroll.setTranslationX(-direction*dp(52));scroll.setAlpha(.25f);
            scroll.animate().translationX(0).alpha(1).setDuration(245).setInterpolator(new android.view.animation.PathInterpolator(.2f,.75f,.15f,1)).start();
        }
    }
    void edit(Task t){editor=new Editor(this,t);editor.show();}
    void heading(String title,String sub){
        space(page,12);page.addView(text(title,33,ink,true));space(page,5);page.addView(text(sub,14,ink,false));space(page,20);
    }
    List<Task> visible(){return tasks.stream().filter(t->!t.trash&&t.belongs(filter)).sorted(Task.ORDER).collect(Collectors.toList());}
    boolean moving;

    void agenda(){
        List<Task> list=visible(),current=list.stream().filter(t->t.date.equals(today)&&!t.status.equals(status[4])).collect(Collectors.toList());
        long count=current.stream().filter(Task::done).count();
        space(page,14);
        LinearLayout head=box(true);fill(head,text("Сегодня",34,ink,true));
        TextView progress=text(current.isEmpty()?"Tempo":count+" из "+current.size()+(count==current.size()?" ✓":""),14,accent,true);
        progress.setBackground(bg(pane,20));pad(progress,14,9);head.addView(progress);
        page.addView(head);space(page,4);page.addView(text(fmt(day,"EEEE, d MMMM"),15,ink,false));space(page,22);
        if(update.available())page.addView(button("Обновить Tempo  ↑",true,()->update.offer()));
        for(Task t:list)if(t.start>0){active=t;break;}
        if(active!=null){
            LinearLayout l=panel(page);l.addView(text("СЕЙЧАС",12,accent,true));space(l,6);
            l.addView(text(active.title,19,ink,true));timer=text(timerText(),25,accent,true);l.addView(timer);
            LinearLayout r=box(true);fill(r,button("Пауза",false,()->timerStart(active)));fill(r,button("Готово",true,()->{active.stop(status[3]);changed();}));l.addView(r);
        }
        Task next=current.stream().filter(t->t.open()&&t!=active&&t.at()!=Long.MAX_VALUE&&t.at()+60000L>System.currentTimeMillis()).findFirst().orElse(null);
        if(next!=null){
            LinearLayout l=panel(page),r=box(true);fill(r,text("Б Л И Ж А Й Ш Е Е",11,accent,true));r.addView(text(next.time,16,accent,true));l.addView(r);
            taskRow(l,next,true,false);l.addView(button("▷   Начать",false,()->timerStart(next)));
        }
        if(current.isEmpty()){
            LinearLayout l=panel(page);space(l,7);l.addView(text("День свободен",22,ink,true));space(l,7);
            l.addView(text("Добавьте дело на точное время или оставьте его без времени.",15,mut,false));space(l,18);
            l.addView(button("＋   Добавить дело",true,()->edit(null)));space(l,5);
        }
        section("Расписание",current.stream().filter(t->!t.time.isEmpty()).collect(Collectors.toList()),false);
        section("Без времени",current.stream().filter(t->t.time.isEmpty()).collect(Collectors.toList()),true);
        List<Task> late=list.stream().filter(t->t.open()&&!t.date.isEmpty()&&(t.date.compareTo(today)<0||(t.strict&&t.date.equals(today)&&!t.time.isEmpty()&&t.at()+60000L*t.minutes<System.currentTimeMillis()))).collect(Collectors.toList());
        section("Просроченные",late,false);
        section("Завтра",list.stream().filter(t->t.open()&&t.date.equals(day.plusDays(1).toString())).collect(Collectors.toList()),false);
        if(current.stream().anyMatch(Task::open)){
            page.addView(button("Перенести план дня",false,()->shift(current)));
        }
    }
    void shift(List<Task> selected){
        LocalDate d=day.plusDays(1);
        new DatePickerDialog(this,(v,y,m,n)->{
            LocalDate dest=LocalDate.of(y,m+1,n);
            if(!dest.isAfter(day)){toast("Выберите более позднюю дату");return;}
            EditText why=new EditText(this);why.setHint("Причина переноса");
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Перенести открытые дела на "+fmt(dest,"d MMMM")+"?").setView(why)
                .setPositiveButton("Перенести",null).setNegativeButton("Отмена",null).show();
            dialog.getButton(-1).setOnClickListener(vv->{
                String reason=why.getText().toString().trim();if(reason.isEmpty()){why.setError("Укажите причину");return;}
                for(Task t:selected)if(t.open()){if(t.start>0)t.stop(status[2]);t.move(dest.toString(),t.time,reason);}
                dialog.dismiss();changed();
            });
        },d.getYear(),d.getMonthValue()-1,d.getDayOfMonth()).show();
    }
    void section(String title,List<Task> entries,boolean manual){
        if(entries.isEmpty())return;
        if(!title.isEmpty()){TextView h=text(title,17,title.equals("Просроченные")?clay:ink,true);pad(h,6,9);page.addView(h);}
        LinearLayout l=panel(page);
        for(Task t:entries){
            if(l.getChildCount()>0)line(l);
            taskRow(l,t,false,manual&&entries.size()>1);
        }
    }
    void taskRow(LinearLayout parent,Task t,boolean big,boolean manual){
        LinearLayout r=box(true),title=box(false);r.setMinimumHeight(dp(70));pad(title,1,10);
        if(manual){
            TextView grip=text("⠿",21,mut,false);grip.setGravity(Gravity.CENTER_VERTICAL);r.addView(grip,dp(34),dp(56));
            grip.setOnTouchListener((v,e)->{
                if(e.getActionMasked()==0){moving=true;v.getParent().requestDisallowInterceptTouchEvent(true);r.setElevation(dp(6));r.setBackground(bg(base,14));}
                if(e.getActionMasked()==2)r.setTranslationY(r.getTranslationY()+e.getY()-v.getHeight()/2f);
                if(e.getActionMasked()==1||e.getActionMasked()==3){
                    moving=false;float center=r.getY()+r.getHeight()/2f;
                    if(e.getActionMasked()==1)for(int j=0;j<parent.getChildCount();j++){
                        View other=parent.getChildAt(j);
                        if(other.getTag() instanceof Task&&center>=other.getTop()&&center<=other.getBottom()){
                            int to=tasks.indexOf(other.getTag());tasks.remove(t);tasks.add(to,t);break;
                        }
                    }
                    if(e.getActionMasked()==MotionEvent.ACTION_UP)loop.post(this::changed);
                    else {r.setTranslationY(0);r.setElevation(0);r.setBackground(null);}
                }return true;
            });
        }
        if(!big&&!t.time.isEmpty()){
            TextView clock=text(t.time,14,mut,true);r.addView(clock,dp(54),WRAP_CONTENT);
        }
        TextView name=text(t.title,big?21:16,t.done()?mut:ink,true);
        if(t.done())name.setPaintFlags(name.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);
        title.addView(name);space(title,5);
        String detail=Stream.of(t.area,t.minutes>0?t.minutes+" мин":"",t.strict?"строго":"",t.priority.equals("Высокий")?"важно":"",t.status.equals(status[0])?"":t.status,
            !t.date.isEmpty()&&!t.date.equals(today)?fmt(LocalDate.parse(t.date),"d MMM"):"",t.kind.equals("Задача")?"":t.kind,t.project,t.tags)
            .filter(s->!s.isEmpty()).collect(Collectors.joining(" · "));
        if(t.kind.equals("Привычка"))detail+=" · Серия "+Extras.streak(this,t);
        title.addView(text(detail,12,t.priority.equals("Высокий")?clay:mut,false));fill(r,title);
        hit(title,()->edit(t));
        title.setOnLongClickListener(v->{if(t.open())timerStart(t);return true;});
        TextView check=text(t.trash?"↶":t.done()?"✓":"○",t.done()?20:27,accent,true);
        check.setContentDescription(t.trash?"Восстановить":t.done()?"Вернуть в планы":"Выполнить");
        check.setGravity(Gravity.CENTER);r.addView(check,dp(46),dp(52));
        hit(check,()->{
            if(t.trash)t.trash=false;else t.stop(t.done()?status[0]:status[3]);
            check.setText(t.done()?"✓":"○");name.setPaintFlags(t.done()?name.getPaintFlags()|16:name.getPaintFlags()&~16);
            save();check.animate().scaleX(1.25f).scaleY(1.25f).setDuration(100).withEndAction(()->render(0,true)).start();
        });
        r.setTag(t);parent.addView(r);
    }
    void strip(LinearLayout host,String[] labels,int selected,java.util.function.IntConsumer click){
        HorizontalScrollView h=new HorizontalScrollView(this);h.setHorizontalScrollBarEnabled(false);
        LinearLayout row=box(true);
        for(int i=0;i<labels.length;i++){
            int n=i;TextView v=button(labels[i],i==selected,()->click.accept(n));
            if(i!=selected)v.setBackground(bg(pane,16));row.addView(v);row.addView(new Space(this),dp(6),1);
            if(n==selected)h.post(()->h.scrollTo(Math.max(0,v.getLeft()-dp(20)),0));
        }
        h.addView(row);host.addView(h);space(host,12);
        h.setOnTouchListener((v,e)->{scrolling=true;return false;});
    }
    void calendar(){
        heading("Календарь",fmt(day,"EEEE, d MMMM yyyy"));
        strip(page,new String[]{"День","Неделя","Месяц","Год"},mode,n->{mode=n;render(0,false);});
        LinearLayout card=panel(page),bar=box(true);
        bar.addView(button("‹",false,()->step(-1)));
        fill(bar,button(mode==3?""+day.getYear():fmt(day,"LLLL yyyy"),false,()->{day=LocalDate.now();render(0,false);}));
        bar.addView(button("›",false,()->step(1)));card.addView(bar);space(card,9);
        List<Task> all=visible();
        if(mode==3){
            for(int i=0;i<4;i++){LinearLayout row=box(true);card.addView(row);
                for(int j=0;j<3;j++){
                    LocalDate d=day.withDayOfMonth(1).withMonth(i*3+j+1);
                    long amount=all.stream().filter(t->t.date.startsWith(d.toString().substring(0,7))).count();
                    fill(row,button(fmt(d,"LLL")+" · "+amount,d.getMonth()==day.getMonth(),()->{day=d;mode=2;render(0,false);}));
                }}
        }else if(mode>0){
            LocalDate first=mode==1?day:day.withDayOfMonth(1);
            LocalDate start=first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            LinearLayout row=box(true);card.addView(row);
            for(String s:"Пн Вт Ср Чт Пт Сб Вс".split(" ")){TextView h=text(s,12,mut,false);h.setGravity(Gravity.CENTER);fill(row,h);}
            int cells=mode==1?7:((first.lengthOfMonth()+first.getDayOfWeek().getValue()-1+6)/7)*7;
            for(int i=0;i<cells;i++){
                if(i%7==0){row=box(true);card.addView(row);}
                LocalDate d=start.plusDays(i);boolean busy=all.stream().anyMatch(t->t.date.equals(d.toString())&&t.open());
                TextView v=button(d.getDayOfMonth()+(busy?"·":""),day.equals(d),()->{day=d;render(0,true);});
                pad(v,0,2);if(!day.equals(d))v.setBackground(null);
                if(mode==2&&day.getMonth()!=d.getMonth())v.setAlpha(.42f);fill(row,v);
            }
        }else{
            card.addView(button(fmt(day,"d MMMM")+"   ▾",false,()->new DatePickerDialog(this,(v,y,m,n)->{day=LocalDate.of(y,m+1,n);render(0,false);},day.getYear(),day.getMonthValue()-1,day.getDayOfMonth()).show()));
        }
        if(mode==1){
            LocalDate start=day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            for(int j=0;j<7;j++){LocalDate d=start.plusDays(j);section(fmt(d,"EEE, d MMMM"),all.stream().filter(t->t.date.equals(d.toString())).collect(Collectors.toList()),false);}
        }else{
            List<Task> items=all.stream().filter(t->t.date.equals(day.toString())).collect(Collectors.toList());
            if(day.equals(LocalDate.now()))caption(page,"Сейчас   ·   "+LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
            section(fmt(day,"d MMMM"),items,false);
            if(items.isEmpty())caption(page,"Нет дел на выбранную дату");
        }
        page.addView(button("＋   Добавить на "+fmt(day,"d MMMM"),true,()->edit(null)));
        space(page,10);page.addView(button("Копировать по шаблону",false,()->Extras.template(this)));
    }
    void step(int n){
        day=mode==0?day.plusDays(n):mode==1?day.plusWeeks(n):mode==2?day.plusMonths(n):day.plusYears(n);
        render(n,false);
    }

    void plans(){
        heading("Планы","Все записи на устройстве");
        String[] scopes={"Все","Входящие","Проекты","Привычки","Заметки","Корзина"};
        strip(page,scopes,Arrays.asList(scopes).indexOf(scope),i->{scope=scopes[i];render(0,false);});
        String[] groups={"Все сферы","Личное","Работа","Учёба","Спорт","Дом","Здоровье"};
        strip(page,groups,filter.isEmpty()?0:Arrays.asList(groups).indexOf(filter),i->{filter=i==0?"":groups[i];render(0,false);});
        List<Task> items=tasks.stream().filter(t->t.trash==scope.equals("Корзина")&&t.belongs(filter))
            .filter(t->scope.equals("Входящие")?t.date.isEmpty():scope.equals("Проекты")?!t.project.isEmpty():scope.equals("Привычки")?t.kind.equals("Привычка"):scope.equals("Заметки")?t.kind.equals("Заметка"):true)
            .sorted(Task.ORDER).collect(Collectors.toList());
        if(items.isEmpty())panel(page).addView(text("Пока пусто",16,mut,false));
        Map<String,List<Task>> groupsMap=new LinkedHashMap<>();
        for(Task t:items){
            String key=scope.equals("Проекты")?t.project:t.date.isEmpty()?"Без даты":fmt(LocalDate.parse(t.date),"d MMMM yyyy");
            groupsMap.computeIfAbsent(key,k->new ArrayList<>()).add(t);
        }
        groupsMap.forEach((key,l)->section(key+(scope.equals("Проекты")?"   "+l.stream().filter(Task::done).count()+" из "+l.size():""),l,false));
    }
    void toggle(LinearLayout l,String label,String key,boolean fallback){
        Switch sw=new Switch(this);sw.setText(label);sw.setTextColor(ink);sw.setTextSize(15);sw.setChecked(prefs.getBoolean(key,fallback));
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
        sw.setTrackTintList(android.content.res.ColorStateList.valueOf(sw.isChecked()?0x995d8050:0x557f786b));sw.setMinimumHeight(dp(52));l.addView(sw);
        sw.setOnCheckedChangeListener((b,v)->{pref(key,v);Alerts.schedule(this,tasks);});
    }
    void settings(){
        heading("Профиль","Tempo  ·  "+Update.VERSION);
        LinearLayout l=panel(page);
        caption(l,"Обновления");update.attach(l);
        toggle(l,"Проверять при запуске","autocheck",true);
        l=panel(page);caption(l,"Оформление");toggle(l,"Светлая тема","light",false);toggle(l,"Прозрачные панели","glass",true);
        strip(l,new String[]{"Шалфей","Кофе","Глина"},prefs.getInt("accent",0),n->{prefs.edit().putInt("accent",n).apply();render(0,true);});
        l=panel(page);caption(l,"Напоминания");toggle(l,"До начала дела","alerts",true);
        int[] values={5,10,15,30,60};int idx=0;for(int i=0;i<5;i++)if(values[i]==prefs.getInt("lead",10))idx=i;
        strip(l,new String[]{"5 мин","10 мин","15 мин","30 мин","1 ч"},idx,n->{prefs.edit().putInt("lead",values[n]).apply();Alerts.schedule(this,tasks);render(0,true);});
        toggle(l,"Повторить в момент начала","twice",false);
        if(!getSystemService(NotificationManager.class).areNotificationsEnabled())
            l.addView(button("Настроить уведомления",false,()->startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()))));
        if(Build.VERSION.SDK_INT>=31&&!getSystemService(AlarmManager.class).canScheduleExactAlarms()){
            l.addView(text("Без разрешения на точные напоминания возможны задержки.",13,mut,false));
            l.addView(button("Точные напоминания",false,()->{
                try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Откройте настройки системы");}
            }));
        }
        l=panel(page);caption(l,"За последние 7 дней");
        List<Task> a=visible().stream().filter(t->t.date.compareTo(LocalDate.now().minusDays(6).toString())>=0&&t.date.compareTo(today)<=0&&!t.status.equals(status[4])).collect(Collectors.toList());
        l.addView(text("Выполнено "+a.stream().filter(Task::done).count()+" из "+a.size()+"  ·  "+a.stream().mapToInt(t->t.minutes).sum()+" мин в плане",15,ink,true));
        space(l,8);l.addView(text("По таймеру   "+duration(a.stream().mapToLong(Task::elapsed).sum()),15,accent,true));
        for(String cat:areas){
            List<Task> by=a.stream().filter(t->t.belongs(cat)).collect(Collectors.toList());
            if(!by.isEmpty()){space(l,8);l.addView(text(cat+"  ·  "+by.stream().filter(Task::done).count()+" из "+by.size(),14,mut,false));}
        }
        Extras.stats(this);
        l=panel(page);caption(l,"Таймер");
        toggle(l,"Интервалы Pomodoro","pomo",false);
        if(prefs.getBoolean("pomo",false)){
            labelInterval(l,"Фокус","focus",new int[]{15,25,40,50},25);
            labelInterval(l,"Отдых","rest",new int[]{5,10,15},5);
        }
        caption(page,"Данные хранятся на этом устройстве");
    }
    void labelInterval(LinearLayout l,String title,String key,int[] values,int defaultValue){
        caption(l,title);
        String[] labels=new String[values.length];int chosen=0;
        for(int i=0;i<values.length;i++){
            labels[i]=values[i]+" мин";
            if(prefs.getInt(key,defaultValue)==values[i])chosen=i;
        }
        strip(l,labels,chosen,i->{prefs.edit().putInt(key,values[i]).apply();render(0,true);});
    }
    String timerText(){
        if(!prefs.getBoolean("pomo",false))return duration(active.elapsed());
        long focus=60000L*prefs.getInt("focus",25),period=focus+60000L*prefs.getInt("rest",5);
        long offset=active.elapsed()%period;
        return (offset<focus?"Фокус   ":"Отдых   ")+duration((offset<focus?focus:period)-offset);
    }
}
