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
    Bitmap avatarPhoto;
    java.util.function.Consumer<Bitmap> onPhoto;
    Handler loop=new Handler(Looper.getMainLooper());
    static final String[] areas={"Личное","Работа","Учёба","Спорт","Дом","Здоровье"};
    static final String[] status={"Запланировано","В процессе","На паузе","Выполнено","Отменено"};
    static final String[] kinds={"Задача","Событие","Привычка","Заметка","Напоминание"};
    boolean english;
    String tr(String key){return english?Lang.en(key):key;}
    String[] translated(String[] options){return Arrays.stream(options).map(this::tr).toArray(String[]::new);}
    String areaText(String value){return english?Lang.areas(value):value;}
    static final Locale RU=new Locale("ru");
    int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    String fmt(LocalDate d,String pattern){String s=d.format(DateTimeFormatter.ofPattern(pattern,english?Locale.ENGLISH:RU));return Character.toUpperCase(s.charAt(0))+s.substring(1);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void ask(String title,String message,Runnable action){
        Sheet s=new Sheet(this,title);s.explain(message);s.done(tr("Продолжить"),()->{s.dialog.dismiss();action.run();});s.show();
    }
    static class Palette {
        final int ink,mut,clay,accent,base,on,pane;
        Palette(boolean light,boolean glass,int a){
            ink=light?0xff372d24:0xfff7ecdc;mut=light?0xff685947:0xffd5c6b6;
            clay=light?0xff934b35:0xffefb096;
            accent=(light?new int[]{0xff516044,0xff79533a,clay}:new int[]{0xffc7d6b3,0xffe6c19e,clay})[a];
            base=light?0xfffaf4e9:0xff2e251f;on=light?0xfffffaf1:0xff28221d;
            pane=glass?(light?0xeafffbf2:0xe32e2620):base;
        }
    }
    void palette(){
        light=prefs.getBoolean("light",false);
        Palette p=new Palette(light,prefs.getBoolean("glass",true),prefs.getInt("accent",0));
        ink=p.ink;mut=p.mut;clay=p.clay;accent=p.accent;base=p.base;on=p.on;pane=p.pane;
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
    void pref(String key,boolean val){prefs.edit().putBoolean(key,val).apply();}
    void restoreScroll(ScrollView view,int offset){
        if(offset<=0)return;
        view.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){
                view.getViewTreeObserver().removeOnPreDrawListener(this);
                view.scrollTo(0,offset);return true;
            }
        });
    }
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
        if(tracker==null&&!moving&&!swiping&&!settling&&minute!=lastMinute){
            lastMinute=minute;
            if(!LocalDate.now().toString().equals(today)||tab==0||tab==1)render(0,true);
        }
        loop.postDelayed(this,1000);
    }};
    Sheet welcome;
    EditText routine;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        if(getLastNonConfigurationInstance() instanceof Composer.State)draft=(Composer.State)getLastNonConfigurationInstance();
        prefs=getSharedPreferences("prefs",0);english=prefs.getBoolean("english",false);boolean fresh=!getDatabasePath("planner.db").exists()&&prefs.getAll().isEmpty();
        db=new Store(this);tasks=db.load();update=new Update(this);avatarPhoto=Profile.read(this);
        if(b!=null){tab=b.getInt("tab");day=LocalDate.parse(b.getString("day"));mode=b.getInt("mode")==1?1:2;}
        lastMinute=System.currentTimeMillis()/60000;render(0,false);loop.post(tick);
        if(!prefs.contains("welcomePending"))pref("welcomePending",fresh);
        if(prefs.getBoolean("welcomePending",false)&&new AssistantMemory(this).notes().isEmpty()){
            new AssistantMemory(this).welcome(b==null?"":b.getString("routine",""));
        }else afterWelcome(b==null);
    }
    void afterWelcome(boolean check){
        if(check&&prefs.getBoolean("autocheck",true)&&System.currentTimeMillis()-prefs.getLong("checked",0)>21600000)update.check(false);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0&&!prefs.contains("asked")){
            prefs.edit().putBoolean("asked",true).apply();requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);
        }
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(routine!=null)b.putString("routine",routine.getText().toString());b.putInt("tab",tab);b.putInt("mode",mode);b.putString("day",day.toString());}
    protected void onDestroy(){if(welcome!=null){welcome.dialog.setOnDismissListener(null);welcome.dialog.dismiss();}if(draft.visible!=null&&draft.visible.a==this)draft.visible=null;
        if(isFinishing()&&draft.pending!=null)draft.pending.cancel();
        if(slide!=null)slide.end();if(tracker!=null){tracker.recycle();tracker=null;}loop.removeCallbacksAndMessages(null);db.close();super.onDestroy();}
    protected void onResume(){
        super.onResume();
        if(!LocalDate.now().toString().equals(today))render(0,true);
        if(update!=null)update.resume();
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==ChatPicker.REQUEST&&result==RESULT_OK&&data!=null&&data.getData()!=null&&draft.visible!=null)
            draft.visible.picker.load(data.getData(),null);
        if((request==Backup.CREATE||request==Backup.OPEN)&&result==RESULT_OK&&data!=null&&data.getData()!=null)
            new Backup(this).process(request,data.getData());
        if(request==43&&result==RESULT_OK&&data!=null&&data.getData()!=null)Profile.load(this,data.getData());
        if(request==31&&result==RESULT_OK&&editor!=null&&data!=null)editor.attached(data.getData());
    }
    public void onBackPressed(){if(projects.active()&&!projects.path.isEmpty())projects.open(Projects.up(projects.path));else if(tab!=0)go(0);else super.onBackPressed();}
    final int[] offsets=new int[4];
    LocalDate calendarDay=LocalDate.now();
    FrameLayout viewport;
    LinearLayout navigation;
    float navProgress;
    final android.animation.ArgbEvaluator colors=new android.animation.ArgbEvaluator();
    final View[] chips=new View[4];
    boolean scrolling,swiping,settling;
    float downX,downY;
    boolean blockedTap;
    int dest,sign;
    ScrollView incoming;
    android.animation.ValueAnimator slide;
    VelocityTracker tracker;
    void go(int n){
        if(settling||swiping)return;
        if(n==tab){scroll.smoothScrollTo(0,0);return;}
        prepare(n);settle(true,0,0);
    }
    ScrollView buildPage(){
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        page=box(false);pad(page,16,16);scroll.addView(page,new ScrollView.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
        if(tab==0)agenda();if(tab==1)calendar();if(tab==2)plans();if(tab==3)settings();
        return scroll;
    }
    void prepare(int n){
        dest=n;sign=Integer.compare(n,tab);
        int original=tab;LocalDate originalDay=day;String originalFilter=filter;
        ScrollView outgoing=scroll;LinearLayout oldPage=page;
        offsets[tab]=scroll.getScrollY();
        if(tab==1)calendarDay=day;
        tab=dest;day=dest==1?calendarDay:LocalDate.now();if(dest!=2)filter="";
        incoming=buildPage();
        tab=original;day=originalDay;filter=originalFilter;page=oldPage;scroll=outgoing;
        viewport.addView(incoming,MATCH_PARENT,MATCH_PARENT);
        ScrollView next=incoming;
        restoreScroll(next,offsets[n]);
        place(0);
    }
    void place(float fraction){
        float width=viewport.getWidth();
        scroll.setTranslationX(-sign*width*fraction);
        incoming.setTranslationX(sign*width*(1-fraction));
        navProgress=fraction;
        navigation.invalidate();
        tintChip(tab,1-fraction);tintChip(dest,fraction);
    }
    void tintChip(int i,float amount){
        LinearLayout chip=(LinearLayout)chips[i];
        int color=(int)colors.evaluate(amount,mut,accent);
        ((TextView)chip.getChildAt(2)).setTextColor(color);
        ((ImageView)chip.getChildAt(0)).setColorFilter(color);
    }
    int withAlpha(int color,float f){return (color&0xffffff)|(Math.round(Color.alpha(color)*f)<<24);}
    void settle(boolean commit,float at,float speed){
        settling=true;swiping=false;
        slide=android.animation.ValueAnimator.ofFloat(at,commit?1:0);
        float remaining=commit?1-at:at;
        float duration=Math.min(340,135+220*remaining);
        float velocity=speed/Math.max(1,viewport.getWidth());
        if(velocity>0)duration=Math.max(145,Math.min(duration,2200*remaining/velocity));
        float slope=velocity*duration/(1000*Math.max(.01f,remaining));
        slide.setDuration((long)duration);
        slide.setInterpolator(new android.view.animation.PathInterpolator(.27f,
            Math.min(.76f,.27f*slope),.36f,1));
        slide.addUpdateListener(v->place((float)v.getAnimatedValue()));
        slide.addListener(new android.animation.AnimatorListenerAdapter(){
            public void onAnimationEnd(android.animation.Animator ignored){
                settling=false;slide=null;
                if(commit){
                    tab=dest;day=tab==1?calendarDay:LocalDate.now();if(tab!=2)filter="";
                    viewport.removeView(scroll);scroll=incoming;page=(LinearLayout)scroll.getChildAt(0);
                    refreshNav();
                }else{viewport.removeView(incoming);refreshNav();}
                incoming=null;
            }
        });
        slide.start();
    }
    void refreshNav(){
        navProgress=0;
        navigation.invalidate();
        for(int i=0;i<4;i++){
            chips[i].setSelected(i==tab);
            tintChip(i,i==tab?1:0);
        }
    }
    public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        float x=e.getX(),y=e.getY();
        if(dayDrag!=null&&dayDrag.dropping)return true;
        if(action==MotionEvent.ACTION_DOWN){
            if(swiping)settle(false,Math.abs(scroll.getTranslationX())/Math.max(1,viewport.getWidth()),0);
            boolean onNav=y>=viewport.getBottom();
            if(settling&&onNav)slide.end();
            blockedTap=settling;
            downX=x;downY=y;scrolling=x<dp(24)||x>root.getWidth()-dp(24)||y>viewport.getBottom()+dp(8);
            if(tracker!=null)tracker.recycle();
            tracker=VelocityTracker.obtain();
        }
        // A gesture belongs to this pager only if it received its DOWN.
        if(tracker==null)return super.dispatchTouchEvent(e);
        tracker.addMovement(e);
        if(e.getPointerCount()>1)scrolling=true;
        float dx=x-downX,dy=y-downY;
        if(action==2&&!swiping&&!moving&&!scrolling){
            if(Math.abs(dy)>dp(10)&&Math.abs(dy)>Math.abs(dx))scrolling=true;
            else if(Math.abs(dx)>dp(12)&&Math.abs(dx)>Math.abs(dy)*1.5){
                if(settling)slide.end();
                int n=tab+(dx<0?1:-1);
                if(n>=0&&n<4){
                    MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(3);super.dispatchTouchEvent(cancel);cancel.recycle();
                    swiping=true;prepare(n);
                    downX+=Math.copySign(dp(10),dx);dx=x-downX;
                }else scrolling=true;
            }
        }
        if(swiping){
            float f=Math.max(0,Math.min(1,-sign*dx/Math.max(1,viewport.getWidth())));
            place(f);
            if(action==1||action==3||action==5){
                tracker.computeCurrentVelocity(1000);
                float speed=-sign*tracker.getXVelocity();
                boolean commit=action==1&&(speed>dp(650)&&f>.065f||f>.34f&&speed>-dp(550));
                settle(commit,f,Math.max(0,commit?speed:-speed));tracker.recycle();tracker=null;
            }
            return true;
        }
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            tracker.recycle();tracker=null;
        }
        return blockedTap||super.dispatchTouchEvent(e);
    }
    void edgeToEdge(Window w){
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.setNavigationBarDividerColor(Color.TRANSPARENT);
        w.setStatusBarContrastEnforced(false);
        w.setNavigationBarContrastEnforced(false);
        WindowManager.LayoutParams params=w.getAttributes();
        params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        w.setAttributes(params);
        if(Build.VERSION.SDK_INT>=30)w.setDecorFitsSystemWindows(false);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|
            (light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
    }
    void render(int direction,boolean keep){
        if(settling||swiping||moving)return;
        if(tab==1)calendarDay=day;
        int offset=keep&&scroll!=null?scroll.getScrollY():0;
        palette();today=LocalDate.now().toString();active=null;timer=null;
        if(tab==0)day=LocalDate.now();
        root=new FrameLayout(this);root.addView(new Wall(this,light),MATCH_PARENT,MATCH_PARENT);
        edgeToEdge(getWindow());
        LinearLayout body=box(false);body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        root.addView(body,MATCH_PARENT,MATCH_PARENT);
        int width=Math.min(getResources().getDisplayMetrics().widthPixels,dp(700));
        viewport=new FrameLayout(this);
        body.addView(viewport,new LinearLayout.LayoutParams(width,0,1));
        viewport.addView(buildPage(),MATCH_PARENT,MATCH_PARENT);
        LinearLayout nav=navigation=new LinearLayout(this){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void dispatchDraw(Canvas canvas){
                View a=chips[tab],b=chips[dest];
                float f=navProgress;
                float left=a.getLeft()+(b.getLeft()-a.getLeft())*f;
                float right=a.getRight()+(b.getRight()-a.getRight())*f;
                float top=a.getTop(),bottom=a.getBottom(),radius=(bottom-top)/2f;
                paint.setColor(light?0x24516743:0x2bc7d6b3);
                canvas.drawRoundRect(left,top,right,bottom,radius,radius,paint);
                super.dispatchDraw(canvas);
            }
        };
        nav.setGravity(Gravity.CENTER_VERTICAL);nav.setBackground(bg(pane,34));pad(nav,6,6);
        for(int i=0;i<5;i++){
            int n=i<2?i:i-1;
            if(i==2){TextView plus=button("＋",true,this::compose);plus.setTextSize(25);plus.setBackground(bg(accent,28));pad(plus,0,0);
                plus.setContentDescription(tr("Добавить"));gap(nav,7);nav.addView(plus,dp(48),dp(48));gap(nav,7);continue;}
            LinearLayout chip=box(false);chips[n]=chip;chip.setGravity(Gravity.CENTER);chip.setMinimumHeight(dp(53));
            String label=new String[]{tr("Сегодня"),tr("Календарь"),tr("Планы"),tr("Настройки")}[n];
            int tint=n==tab?accent:mut;
            ImageView image=new ImageView(this);
            String p=new String[]{"M3 10 L12 3 L21 10 V21 H15 V14 H9 V21 H3 Z","M3 6 Q3 4 5 4 H19 Q21 4 21 6 V19 Q21 21 19 21 H5 Q3 21 3 19 Z M3 9 H21 M8 2 V6 M16 2 V6","M3 6 L5 8 L9 4 M12 6 H21 M3 16 L5 18 L9 14 M12 16 H21","M3 6 H8 M13 6 H21 M3 17 H13 M18 17 H21 M8 4 H13 V9 H8 Z M13 15 H18 V20 H13 Z"}[n];
            image.setImageDrawable(new Glyph(p,tint));chip.addView(image,dp(22),dp(22));space(chip,3);
            TextView navLabel=text(label,11,tint,false);navLabel.setGravity(Gravity.CENTER);
            navLabel.setMaxLines(1);navLabel.setAutoSizeTextTypeUniformWithConfiguration(9,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            chip.addView(navLabel,MATCH_PARENT,dp(16));
            hit(chip,()->go(n));fill(nav,chip);if(i==0||i==3)gap(nav,2);
        }
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(width-dp(22),WRAP_CONTENT);np.setMargins(0,dp(4),0,dp(10));body.addView(nav,np);
        refreshNav();setContentView(root);root.requestApplyInsets();
        restoreScroll(scroll,offset);
    }
    void gap(LinearLayout l,int n){l.addView(new Space(this),dp(n),1);}
    static void monthBar(Main a,LinearLayout bar,String title,Runnable prev,Runnable center,Runnable next){
        TextView back=a.button("‹",false,prev),forward=a.button("›",false,next);
        back.setContentDescription(a.tr("Назад"));forward.setContentDescription(a.tr("Вперёд"));
        for(TextView v:new TextView[]{back,forward}){v.setTextSize(25);a.pad(v,0,0);}
        bar.addView(back,a.dp(46),a.dp(46));a.gap(bar,10);
        TextView label=a.button(title,false,center);label.setBackground(null);a.pad(label,0,0);label.setTextSize(16);
        a.fill(bar,label);a.gap(bar,10);bar.addView(forward,a.dp(46),a.dp(46));
    }
    Composer.State draft=new Composer.State();
    public Object onRetainNonConfigurationInstance(){return draft;}
    void compose(){editor=new Editor(this,null);editor.show(true);}
    void edit(Task t){editor=new Editor(this,t);editor.show();}
    void heading(String title,String sub){
        space(page,12);page.addView(text(title,33,ink,true));space(page,5);page.addView(text(sub,14,ink,false));space(page,20);
    }
    List<Task> visible(){return tasks.stream().filter(t->!t.trash&&t.belongs(filter)).sorted(Task.ORDER).collect(Collectors.toList());}
    boolean moving;
    DayDrag dayDrag;
    protected void onPause(){
        if(dayDrag!=null){if(dayDrag.dropping)dayDrag.finish();else dayDrag.cancel();}
        super.onPause();
    }

    void agenda(){
        List<Task> list=visible(),current=list.stream().filter(t->t.date.equals(today)&&!t.status.equals(status[4])).collect(Collectors.toList());
        long count=current.stream().filter(Task::done).count();
        space(page,14);
        LinearLayout head=box(true);
        ImageView avatar=new ImageView(this);
        Profile.icon(this,avatar,avatarPhoto);avatar.setContentDescription(tr("Профиль"));
        TextView title=text(tr("Сегодня"),32,ink,true);title.setMaxLines(1);title.setAutoSizeTextTypeUniformWithConfiguration(21,32,1,android.util.TypedValue.COMPLEX_UNIT_SP);fill(head,title);
        TextView progress=text(current.isEmpty()?"Tempo":count+tr(" из ")+current.size()+(count==current.size()?" ✓":""),14,accent,true);
        progress.setBackground(bg(pane,20));pad(progress,14,9);head.addView(progress);
        gap(head,10);head.addView(avatar,dp(46),dp(46));hit(avatar,this::profile);
        page.addView(head);space(page,4);page.addView(text(fmt(day,"EEEE, d MMMM"),15,ink,false));space(page,22);
        if(update.available()){page.addView(button(tr("Обновить Tempo  ↑"),true,()->update.offer()));space(page,14);}
        for(Task t:list)if(t.start>0){active=t;break;}
        if(active!=null){
            LinearLayout l=panel(page);l.addView(text(tr("СЕЙЧАС"),12,accent,true));space(l,6);
            l.addView(text(active.title,19,ink,true));space(l,9);
            timer=text(timerText(),16,accent,true);timer.setFontFeatureSettings("tnum");l.addView(timer);
            if(active.minutes>0){space(l,4);l.addView(text(tr("План  ·  ")+Quick.length(this,active.minutes),13,mut,false));}
            space(l,14);
            LinearLayout r=box(true);fill(r,button(tr("Пауза"),false,()->timerStart(active)));gap(r,10);fill(r,button(tr("Готово"),true,()->{active.stop(status[3]);changed();}));l.addView(r);
        }
        Task next=current.stream().filter(t->t.open()&&t!=active&&t.at()!=Long.MAX_VALUE&&t.at()+60000L>System.currentTimeMillis()).findFirst().orElse(null);
        Task paused=active==null?current.stream().filter(t->t.status.equals(status[2])&&t.elapsed()>0&&t.at()<=System.currentTimeMillis()).findFirst().orElse(null):null;
        Task suggested=paused==null?next:paused;
        if(suggested!=null){
            LinearLayout l=panel(page),r=box(true);fill(r,text(paused==null?tr("Б Л И Ж А Й Ш Е Е"):tr("Н А   П А У З Е"),11,accent,true));r.addView(text(suggested.time,16,accent,true));l.addView(r);
            taskRow(l,suggested,true,false);l.addView(button(suggested.status.equals(status[2])?tr("▷   Продолжить"):tr("▷   Начать"),false,()->timerStart(suggested)));
        }
        if(current.isEmpty()){
            LinearLayout l=panel(page);space(l,7);l.addView(text(tr("День свободен"),22,ink,true));space(l,7);
            l.addView(text(tr("Добавьте дело на точное время или оставьте его без времени."),15,mut,false));space(l,18);
            l.addView(button(tr("＋   Добавить дело"),true,()->edit(null)));space(l,5);
        }
        section(tr("Расписание"),current.stream().filter(t->!t.time.isEmpty()).collect(Collectors.toList()),false,true);
        section(tr("Без времени"),current.stream().filter(t->t.time.isEmpty()).collect(Collectors.toList()),true,true);
        List<Task> late=list.stream().filter(t->t.open()&&!t.date.isEmpty()&&(t.date.compareTo(today)<0||(t.strict&&t.date.equals(today)&&!t.time.isEmpty()&&t.at()+60000L*t.minutes<System.currentTimeMillis()))).collect(Collectors.toList());
        section(tr("Просроченные"),late,false);
        section(tr("Завтра"),list.stream().filter(t->t.open()&&t.date.equals(day.plusDays(1).toString())).collect(Collectors.toList()),false);
        if(current.stream().anyMatch(Task::open)){
            page.addView(button(tr("Перенести план дня"),false,()->shift(current)));
        }
    }
    void shift(List<Task> selected){Sheet.move(this,selected,null);}
    void section(String title,List<Task> entries,boolean manual){section(title,entries,manual,false);}
    void section(String title,List<Task> entries,boolean manual,boolean sortable){
        if(entries.isEmpty())return;
        if(!title.isEmpty()){TextView h=text(title,17,title.equals(tr("Просроченные"))?clay:ink,true);pad(h,6,9);page.addView(h);}
        LinearLayout l=panel(page);
        for(Task t:entries){
            if(l.getChildCount()>0)line(l);
            taskRow(l,t,false,manual&&entries.size()>1);
        }
        if(sortable&&entries.size()>1)new DayDrag(this,l,entries);
    }
    void taskRow(LinearLayout parent,Task t,boolean big,boolean manual){
        LinearLayout r=box(true),title=box(false);r.setMinimumHeight(dp(70));pad(title,1,10);
        if(manual){
            TextView grip=text("⠿",21,mut,false);grip.setGravity(Gravity.CENTER_VERTICAL);r.addView(grip,dp(34),dp(56));
        }
        if(!big&&!t.time.isEmpty()){
            TextView clock=text(t.time,14,mut,true);r.addView(clock,dp(54),WRAP_CONTENT);
        }
        TextView name=text(t.title,big?21:16,t.done()?mut:ink,true);
        if(t.done())name.setPaintFlags(name.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);
        title.addView(name);space(title,5);
        String detail=Stream.of(areaText(t.area),t.minutes>0?(t.status.equals(status[2])?tr("план "):"")+Quick.length(this,t.minutes):"",t.strict?tr("строго"):"",t.priority.equals("Высокий")?tr("важно"):"",t.status.equals(status[0])?"":tr(t.status),
            !t.date.isEmpty()&&!t.date.equals(today)?fmt(LocalDate.parse(t.date),"d MMM"):"",t.kind.equals("Задача")?"":tr(t.kind),projects.active()?"":t.project,Tags.display(t.tags))
            .filter(s->!s.isEmpty()).collect(Collectors.joining(" · "));
        title.addView(text(detail,12,t.priority.equals("Высокий")?clay:mut,false));
        if(t.status.equals(status[2])&&!t.trash){
            space(title,4);title.addView(text(tr("Прошло   ")+duration(t.elapsed()),13,accent,true));
        }
        fill(r,title);
        hit(title,()->edit(t));
        title.setOnLongClickListener(v->{if(t.open())timerStart(t);return true;});
        TextView check=text(t.trash?"↶":t.done()?"✓":"○",t.done()?20:27,accent,true);
        check.setContentDescription(t.trash?tr("Восстановить"):t.done()?tr("Вернуть в планы"):tr("Выполнить"));
        check.setGravity(Gravity.CENTER);r.addView(check,dp(46),dp(52));
        hit(check,()->{
            if(t.trash)t.trash=false;else t.stop(t.done()?status[0]:status[3]);
            check.setText(t.done()?"✓":"○");name.setPaintFlags(t.done()?name.getPaintFlags()|16:name.getPaintFlags()&~16);
            save();check.animate().scaleX(1.25f).scaleY(1.25f).setDuration(100).withEndAction(()->render(0,true)).start();
        });
        r.setTag(t);parent.addView(r);
    }
    void preferenceStrip(LinearLayout host,String[] labels,int selected,java.util.function.IntConsumer click){
        LinearLayout box=box(false);host.addView(box);
        bindStrip(box,labels,selected,click);
    }
    void bindStrip(LinearLayout box,String[] labels,int selected,java.util.function.IntConsumer click){
        box.removeAllViews();
        strip(box,labels,selected,n->{
            if(n!=selected){click.accept(n);bindStrip(box,labels,n,click);}
        });
    }
    void strip(LinearLayout host,String[] labels,int selected,java.util.function.IntConsumer click){
        HorizontalScrollView h=new HorizontalScrollView(this){
            @Override public boolean dispatchTouchEvent(MotionEvent event){
                if(event.getActionMasked()==MotionEvent.ACTION_DOWN &&
                   (canScrollHorizontally(1)||canScrollHorizontally(-1)))scrolling=true;
                return super.dispatchTouchEvent(event);
            }
        };
        h.setHorizontalScrollBarEnabled(false);
        h.setHorizontalFadingEdgeEnabled(true);
        h.setFadingEdgeLength(dp(38));
        h.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout row=box(true);
        for(int i=0;i<labels.length;i++){
            int n=i;TextView v=button(labels[i],i==selected,()->click.accept(n));
            if(i!=selected)v.setBackground(bg(pane,16));row.addView(v);if(i+1<labels.length)gap(row,6);
            if(n==selected)h.post(()->{
                int margin=dp(38);
                int x=v.getRight()<=h.getWidth()-margin?0:v.getLeft()-margin;
                h.scrollTo(Math.max(0,x),0);
            });
        }
        h.addView(row);host.addView(h);
        View track=new View(this){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                super.onMeasure(widthSpec,heightSpec);
                if(row.getMeasuredWidth()<=h.getMeasuredWidth())setMeasuredDimension(getMeasuredWidth(),0);
            }
            int range(){return Math.max(0,row.getWidth()-h.getWidth());}
            float thumb(){return Math.max(dp(32),getWidth()*h.getWidth()/(float)Math.max(1,row.getWidth()));}
            @Override protected void onDraw(Canvas c){
                float y=getHeight()/2f,r=dp(1),w=thumb();
                float x=(getWidth()-w)*h.getScrollX()/Math.max(1,range());
                p.setColor(withAlpha(mut,.13f));c.drawRoundRect(0,y-r,getWidth(),y+r,r,r,p);
                p.setColor(withAlpha(accent,.68f));c.drawRoundRect(x,y-r,x+w,y+r,r,r,p);
            }
            float grab;
            @Override public boolean onTouchEvent(MotionEvent e){
                float w=thumb(),travel=Math.max(1,getWidth()-w);
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        scrolling=true;getParent().requestDisallowInterceptTouchEvent(true);
                        grab=e.getX()-travel*h.getScrollX()/Math.max(1,range());
                        if(grab<0||grab>w)grab=w/2;
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        getParent().requestDisallowInterceptTouchEvent(false);return true;
                }
                h.scrollTo(Math.round(range()*(e.getX()-grab)/travel),0);return true;
            }
        };
        host.addView(track,MATCH_PARENT,dp(18));
        h.setOnScrollChangeListener((v,x,y,oldX,oldY)->track.invalidate());
        space(host,6);
    }
    void calendar(){
        heading(tr("Календарь"),fmt(day,"EEEE, d MMMM yyyy"));
        strip(page,new String[]{tr("Неделя"),tr("Месяц")},mode-1,n->{mode=n+1;render(0,false);});
        LinearLayout card=panel(page),bar=box(true);
        monthBar(this,bar,fmt(day,"LLLL yyyy"),()->step(-1),()->{day=LocalDate.now();render(0,false);},()->step(1));
        card.addView(bar);space(card,14);
        List<Task> all=visible();
        {
            LocalDate first=mode==1?day:day.withDayOfMonth(1);
            LocalDate start=first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            LinearLayout row=box(true);card.addView(row);
            for(String s:tr("Пн Вт Ср Чт Пт Сб Вс").split(" ")){TextView h=text(s,12,mut,false);h.setGravity(Gravity.CENTER);fill(row,h);}
            space(card,6);
            int cells=mode==1?7:((first.lengthOfMonth()+first.getDayOfWeek().getValue()-1+6)/7)*7;
            for(int i=0;i<cells;i++){
                if(i%7==0){row=box(true);card.addView(row);}
                LocalDate d=start.plusDays(i);boolean busy=all.stream().anyMatch(t->t.date.equals(d.toString())&&t.open());
                TextView v=button(d.getDayOfMonth()+(busy?"·":""),day.equals(d),()->{day=d;render(0,true);});
                pad(v,0,2);if(!day.equals(d))v.setBackground(null);
                if(mode==2&&day.getMonth()!=d.getMonth())v.setAlpha(.42f);fill(row,v);
            }
        }
        if(mode==1){
            LocalDate start=day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            for(int j=0;j<7;j++){LocalDate d=start.plusDays(j);section(fmt(d,"EEE, d MMMM"),all.stream().filter(t->t.date.equals(d.toString())).collect(Collectors.toList()),false);}
        }else{
            List<Task> items=all.stream().filter(t->t.date.equals(day.toString())).collect(Collectors.toList());
            if(day.equals(LocalDate.now()))caption(page,tr("Сейчас   ·   ")+LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
            section(fmt(day,"d MMMM"),items,false);
            if(items.isEmpty())caption(page,tr("Нет дел на выбранную дату"));
        }
        page.addView(button(tr("＋   Добавить на ")+fmt(day,"d MMMM"),true,()->edit(null)));
        space(page,10);page.addView(button(tr("Шаблоны"),false,()->new Templates(this).open()));
        space(page,10);page.addView(button(tr("Копировать по шаблону"),false,()->Extras.template(this)));
    }
    void step(int n){
        day=mode==1?day.plusWeeks(n):day.plusMonths(n);
        render(n,false);
    }

    final Projects projects=new Projects(this);
    String tagFilter="";
    void plans(){
        space(page,12);LinearLayout header=box(true);page.addView(header);
        fill(header,text(tr("Планы"),33,ink,true));
        boolean templates=scope.equals("Шаблоны");
        if(!templates)header.addView(button("#  "+tr("Теги"),!tagFilter.isEmpty(),()->Tags.choose(this,null)));
        space(page,5);
        if(templates)page.addView(text(english?"Saved tasks and schedules":"Сохранённые дела и расписания",14,ink,false));
        else if(tagFilter.isEmpty())page.addView(text(tr("Все записи на устройстве"),14,ink,false));
        else page.addView(button(Tags.display(tagFilter)+"    ×",false,()->{tagFilter="";render(0,false);}));
        space(page,20);
        String[] scopes={"Все","Входящие","Проекты","Шаблоны","Привычки","Заметки","Корзина"};
        strip(page,translated(scopes),Arrays.asList(scopes).indexOf(scope),i->{scope=scopes[i];projects.path="";render(0,false);});
        if(templates){new Templates(this).show(page,null);return;}
        String[] groups={"Все сферы","Личное","Работа","Учёба","Спорт","Дом","Здоровье"};
        strip(page,translated(groups),filter.isEmpty()?0:Arrays.asList(groups).indexOf(filter),i->{filter=i==0?"":groups[i];render(0,false);});
        Set<String> required=Tags.parse(tagFilter);
        List<Task> items=tasks.stream().filter(t->required.isEmpty()||Tags.parse(t.tags).containsAll(required)).filter(t->t.trash==scope.equals("Корзина")&&t.belongs(filter))
            .filter(t->scope.equals("Входящие")?t.date.isEmpty():scope.equals("Проекты")?!t.project.isEmpty():scope.equals("Привычки")?t.kind.equals("Привычка"):scope.equals("Заметки")?t.kind.equals("Заметка"):true)
            .sorted(Task.ORDER).collect(Collectors.toList());
        if(projects.active()){projects.show(items);return;}
        if(items.isEmpty())panel(page).addView(text(tr("Пока пусто"),16,mut,false));
        Map<String,List<Task>> groupsMap=new LinkedHashMap<>();
        for(Task t:items){
            String key=t.date.isEmpty()?tr("Без даты"):fmt(LocalDate.parse(t.date),"d MMMM yyyy");
            groupsMap.computeIfAbsent(key,k->new ArrayList<>()).add(t);
        }
        groupsMap.forEach((key,l)->section(key,l,false));
    }
    Switch switchControl(LinearLayout l,String label,boolean checked){
        Switch sw=new Switch(this);sw.setText(label);sw.setTextColor(ink);sw.setTextSize(15);sw.setChecked(checked);
        sw.setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_DOWN)scrolling=true;return false;});
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
        sw.setTrackTintList(android.content.res.ColorStateList.valueOf(sw.isChecked()?0x995d8050:0x557f786b));sw.setMinimumHeight(dp(52));l.addView(sw);
        return sw;
    }
    void toggle(LinearLayout l,String label,String key,boolean fallback){
        Switch sw=switchControl(l,label,prefs.getBoolean(key,fallback));
        sw.setOnCheckedChangeListener((b,v)->{
            pref(key,v);
            sw.setTrackTintList(android.content.res.ColorStateList.valueOf(v?0x995d8050:0x557f786b));
            if(key.equals("alerts")||key.equals("twice"))Alerts.schedule(this,tasks);
        });
    }
    void profile(){
        Sheet sheet=new Sheet(this,tr("Профиль"));
        Profile.streaks(this,sheet.body);space(sheet.body,15);
        LinearLayout original=page;
        page=sheet.body;
        LinearLayout l=panel(page);caption(l,tr("За последние 7 дней"));
        List<Task> a=visible().stream().filter(t->t.date.compareTo(LocalDate.now().minusDays(6).toString())>=0&&t.date.compareTo(today)<=0&&!t.status.equals(status[4])).collect(Collectors.toList());
        l.addView(text(tr("Выполнено ")+a.stream().filter(Task::done).count()+tr(" из ")+a.size()+"  ·  "+a.stream().mapToInt(t->t.minutes).sum()+tr(" мин в плане"),15,ink,true));
        space(l,8);l.addView(text(tr("По таймеру   ")+duration(a.stream().mapToLong(Task::elapsed).sum()),15,accent,true));
        for(String cat:areas){
            List<Task> by=a.stream().filter(t->t.belongs(cat)).collect(Collectors.toList());
            if(!by.isEmpty()){space(l,8);l.addView(text(tr(cat)+"  ·  "+by.stream().filter(Task::done).count()+tr(" из ")+by.size(),14,mut,false));}
        }
        Extras.stats(this,sheet.dialog);

        page=original;
        sheet.done(tr("Настройки"),()->{sheet.dialog.dismiss();go(3);});sheet.show();
    }
    final class Appearance {
        boolean light=Main.this.light,glass=prefs.getBoolean("glass",true);
        int color=prefs.getInt("accent",0);
        final LinearLayout preview=box(false),colors=box(false);
        final TextView apply=button(tr("Применить"),true,()->{
            prefs.edit().putBoolean("light",light).putBoolean("glass",glass).putInt("accent",color).apply();
            render(0,true);
        });
        Appearance(LinearLayout l){
            l.addView(preview);
            option(l,tr("Светлая тема"),light,v->light=v);
            option(l,tr("Прозрачные панели"),glass,v->glass=v);
            l.addView(colors);space(l,6);l.addView(apply);
            draw();
        }
        void option(LinearLayout l,String label,boolean checked,java.util.function.Consumer<Boolean> action){
            Switch sw=switchControl(l,label,checked);
            sw.setOnCheckedChangeListener((b,v)->{
                sw.setTrackTintList(android.content.res.ColorStateList.valueOf(v?0x995d8050:0x557f786b));
                action.accept(v);draw();
            });
        }
        void draw(){
            boolean changed=light!=Main.this.light||glass!=prefs.getBoolean("glass",true)||color!=prefs.getInt("accent",0);
            apply.setEnabled(changed);apply.setAlpha(changed?1f:.42f);
            colors.removeAllViews();
            strip(colors,new String[]{tr("Шалфей"),tr("Кофе"),tr("Глина")},color,n->{color=n;draw();});
            preview.removeAllViews();
            Palette p=new Palette(light,glass,color);
            FrameLayout demo=new FrameLayout(Main.this);
            demo.setBackground(bg(p.base,17));demo.setClipToOutline(true);
            Wall sample=new Wall(Main.this,light);
            sample.setTranslationY(-dp(55));
            demo.addView(sample,MATCH_PARENT,dp(355));
            LinearLayout example=box(true);example.setBackground(bg(p.pane,14));pad(example,13,14);
            LinearLayout content=box(false);
            content.addView(text(tr("Чтение"),16,p.ink,true));space(content,4);
            content.addView(text(tr("14:30  ·  30 мин"),13,p.mut,false));fill(example,content);
            TextView mark=text("✓",18,p.on,true);mark.setGravity(Gravity.CENTER);mark.setBackground(bg(p.accent,22));
            example.addView(mark,dp(36),dp(36));
            FrameLayout.LayoutParams inset=new FrameLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT,Gravity.CENTER);
            inset.setMargins(dp(12),dp(18),dp(12),dp(18));demo.addView(example,inset);
            preview.addView(demo,MATCH_PARENT,dp(116));space(preview,6);
        }
    }
    void settings(){
        heading(tr("Настройки"),"Tempo  ·  "+Update.VERSION);
        LinearLayout l=panel(page);
        Profile.entry(this,l);
        l=panel(page);
        LinearLayout lang=box(true);l.addView(lang);fill(lang,text(tr("Язык"),16,ink,true));
        lang.addView(button((english?"English":"Русский")+"   ▾",false,()->Sheet.select(this,tr("Язык"),new String[]{"Русский","English"},english?1:0,n->{
            english=n==1;
            if(!update.busy)update.status="";
            prefs.edit().putBoolean("english",english).apply();
            AgendaWidget.refresh(this,tasks);
            render(0,true);
        })));
        Quick.settings(this,page);
        new Qwen(this).settings(page);
        l=panel(page);caption(l,english?"Open with +":"При нажатии «＋»");
        preferenceStrip(l,english?new String[]{"Chat","Task"}:new String[]{"Чат","Дело"},prefs.getBoolean("manualFirst",false)?1:0,n->pref("manualFirst",n==1));
        l=panel(page);caption(l,tr("Оформление"));
        new Appearance(l);
        l=panel(page);caption(l,tr("Напоминания"));toggle(l,tr("До начала дела"),"alerts",true);
        int[] values={5,10,15,30,60};int idx=0;for(int i=0;i<5;i++)if(values[i]==prefs.getInt("lead",10))idx=i;
        preferenceStrip(l,new String[]{tr("5 мин"),tr("10 мин"),tr("15 мин"),tr("30 мин"),tr("1 ч")},idx,n->{prefs.edit().putInt("lead",values[n]).apply();Alerts.schedule(this,tasks);});
        toggle(l,tr("Повторить в момент начала"),"twice",false);
        if(!getSystemService(NotificationManager.class).areNotificationsEnabled())
            l.addView(button(tr("Настроить уведомления"),false,()->startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()))));
        if(Build.VERSION.SDK_INT>=31&&!getSystemService(AlarmManager.class).canScheduleExactAlarms()){
            l.addView(text(tr("Без разрешения на точные напоминания возможны задержки."),13,mut,false));
            l.addView(button(tr("Точные напоминания"),false,()->{
                try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast(tr("Откройте настройки системы"));}
            }));
        }
        l=panel(page);caption(l,tr("Таймер"));
        toggle(l,tr("Интервалы Pomodoro"),"pomo",false);
        labelInterval(l,tr("Фокус"),"focus",new int[]{15,25,40,50},25);
        labelInterval(l,tr("Отдых"),"rest",new int[]{5,10,15},5);
        new Backup(this).settings(panel(page));
        caption(page,tr("Данные хранятся на этом устройстве"));
        l=panel(page);caption(l,tr("Обновления"));update.attach(l);
        toggle(l,tr("Проверять при запуске"),"autocheck",true);
    }
    void labelInterval(LinearLayout l,String title,String key,int[] values,int defaultValue){
        caption(l,title);
        String[] labels=new String[values.length];int chosen=0;
        for(int i=0;i<values.length;i++){
            labels[i]=values[i]+tr(" мин");
            if(prefs.getInt(key,defaultValue)==values[i])chosen=i;
        }
        preferenceStrip(l,labels,chosen,i->prefs.edit().putInt(key,values[i]).apply());
    }
    String timerText(){
        if(!prefs.getBoolean("pomo",false))return tr("Прошло   ")+duration(active.elapsed());
        long focus=60000L*prefs.getInt("focus",25),period=focus+60000L*prefs.getInt("rest",5);
        long offset=active.elapsed()%period;
        return (offset<focus?tr("Фокус   "):tr("Отдых   "))+duration((offset<focus?focus:period)-offset);
    }
}
