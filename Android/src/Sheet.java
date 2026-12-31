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

import java.util.function.*;

final class Sheet {
    final Main a;
    final Dialog dialog;
    final LinearLayout body;
    final TextView error;
    Sheet(Main a,String heading){
        this.a=a;
        dialog=new Dialog(a,a.light?android.R.style.Theme_Material_Light_Dialog_NoActionBar:android.R.style.Theme_Material_Dialog_NoActionBar);
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.52f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        LinearLayout shell=a.box(false);shell.setBackground(a.bg(a.base,26));shell.setClipToOutline(true);
        ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);
        body=a.box(false);a.pad(body,19,19);
        LinearLayout header=a.box(true);
        a.fill(header,a.text(heading,21,a.ink,true));
        TextView close=a.button("×",false,dialog::dismiss);close.setBackground(null);close.setTextSize(21);a.pad(close,0,0);
        close.setContentDescription(a.tr("Закрыть"));header.addView(close,a.dp(46),a.dp(46));
        body.addView(header);a.space(body,12);
        error=a.text("",14,a.clay,false);error.setVisibility(View.GONE);
        scroll.addView(body);shell.addView(scroll);dialog.setContentView(shell);
    }
    void explain(String s){body.addView(a.text(s,14,a.mut,false));a.space(body,12);}
    void add(View v){body.addView(v);a.space(body,10);}
    void fail(String s){error.setText(s);error.setVisibility(View.VISIBLE);error.post(()->error.requestRectangleOnScreen(new Rect(0,0,error.getWidth(),error.getHeight())));}
    void done(String label,Runnable action){
        body.addView(error);a.space(body,6);body.addView(a.button(label,true,action));
    }
    void show(){
        dialog.show();
        Window w=dialog.getWindow();
        w.setLayout(Math.min(a.dp(464),a.getResources().getDisplayMetrics().widthPixels-a.dp(24)),WRAP_CONTENT);
        body.setTranslationY(a.dp(16));body.animate().translationY(0).setDuration(180).start();
    }
    static void select(Main a,String title,String[] options,int current,IntConsumer onSelect){
        Sheet s=new Sheet(a,title);
        for(int i=0;i<options.length;i++){
            int n=i;s.add(a.button(options[i],i==current,()->{s.dialog.dismiss();onSelect.accept(n);}));
        }
        s.show();
    }
    static void date(Main a,LocalDate value,Consumer<LocalDate> onSelect){
        Sheet s=new Sheet(a,a.tr("Выберите дату"));
        s.add(new Month(a,value,null,d->{s.dialog.dismiss();onSelect.accept(d);}));
        s.add(a.button(a.tr("Сегодня"),false,()->{s.dialog.dismiss();onSelect.accept(LocalDate.now());}));
        s.show();
    }
    static class Month extends LinearLayout{
        LocalDate view,chosen,min;
        Main a;
        Consumer<LocalDate> changed;
        Month(Main a,LocalDate date,LocalDate min,Consumer<LocalDate> changed){
            super(a);this.a=a;this.view=this.chosen=date;this.min=min;this.changed=changed;
            setOrientation(VERTICAL);drawMonth();
        }
        void drawMonth(){
            removeAllViews();
            LinearLayout bar=a.box(true);addView(bar);
            Main.monthBar(a,bar,a.fmt(view,"LLLL yyyy"),()->{view=view.minusMonths(1);drawMonth();},
                ()->{view=chosen;drawMonth();},()->{view=view.plusMonths(1);drawMonth();});
            a.space(this,12);LinearLayout row=a.box(true);addView(row);
            for(String label:a.tr("Пн Вт Ср Чт Пт Сб Вс").split(" ")){
                TextView v=a.text(label,12,a.mut,true);v.setGravity(Gravity.CENTER);a.fill(row,v);
            }
            a.space(this,5);
            LocalDate start=view.withDayOfMonth(1);int gap=start.getDayOfWeek().getValue()-1;
            int cells=((start.lengthOfMonth()+gap+6)/7)*7;
            for(int i=0;i<cells;i++){
                if(i%7==0){row=a.box(true);addView(row);}
                LocalDate d=start.plusDays(i-gap);
                boolean selected=d.equals(chosen);
                TextView b=a.button(""+d.getDayOfMonth(),selected,()->{
                    chosen=view=d;drawMonth();changed.accept(d);
                });
                b.setContentDescription(a.fmt(d,"d MMMM yyyy"));
                b.setMinHeight(a.dp(42));a.pad(b,0,0);
                b.setBackground(selected?a.bg(a.accent,14):null);
                if(!selected&&d.equals(LocalDate.now()))b.setTextColor(a.accent);
                if(min!=null&&d.isBefore(min)){b.setEnabled(false);b.setAlpha(.24f);}
                else if(d.getMonth()!=view.getMonth())b.setAlpha(.5f);
                a.fill(row,b);
            }
        }
    }
    static void clock(Main a,LocalTime value,Consumer<LocalTime> onSelect){
        clock(a,value,onSelect,null);
    }
    static void clock(Main a,LocalTime value,Consumer<LocalTime> onSelect,Runnable clear){
        Sheet s=new Sheet(a,a.tr("Время начала"));
        LinearLayout row=a.box(true);
        EditText hh=number(a,value.getHour()),mm=number(a,value.getMinute());
        a.fill(row,hh);TextView colon=a.text("  :  ",22,a.mut,true);row.addView(colon);a.fill(row,mm);
        hh.setContentDescription(a.tr("Часы"));mm.setContentDescription(a.tr("Минуты"));s.add(row);
        if(clear!=null)s.add(a.button(a.tr("Без времени"),false,()->{s.dialog.dismiss();clear.run();}));
        s.done(a.tr("Выбрать"),()->{
            try{
                LocalTime result=LocalTime.of(Integer.parseInt(hh.getText().toString()),Integer.parseInt(mm.getText().toString()));
                s.dialog.dismiss();onSelect.accept(result);
            }catch(RuntimeException e){s.fail(a.tr("Введите часы от 0 до 23 и минуты от 0 до 59"));}
        });
        s.show();
    }
    static EditText number(Main a,int value){
        EditText v=input(a,"");v.setText(String.format(Locale.US,"%02d",value));v.setInputType(InputType.TYPE_CLASS_NUMBER);
        v.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});v.setSelectAllOnFocus(true);v.setGravity(Gravity.CENTER);v.setTextSize(23);return v;
    }
    static EditText input(Main a,String hint){
        EditText v=new EditText(a);v.setTextColor(a.ink);v.setHintTextColor(a.mut);v.setHint(hint);v.setTextSize(16);
        v.setBackground(a.bg(a.pane,14));a.pad(v,13,13);v.setMinHeight(a.dp(50));return v;
    }
    static void move(Main a,List<Task> entries,Editor editor){
        boolean single=editor!=null;
        List<Task> open=entries.stream().filter(Task::open).collect(Collectors.toList());
        if(open.isEmpty())return;
        Task first=open.get(0);
        LocalDate source=LocalDate.parse(first.date);
        LocalDate tomorrow=source.plusDays(1);
        LocalDate initial=tomorrow.isBefore(LocalDate.now())?LocalDate.now():tomorrow;
        Sheet s=new Sheet(a,single?a.tr("Перенести дело"):a.tr("Перенести план дня"));
        s.explain(single?first.title+"  ·  "+a.fmt(source,"d MMMM")+" "+first.time:
            a.tr("Открытых дел: ")+open.size()+a.tr(". Время сохранится. Выполненные и отменённые останутся на месте."));
        LocalTime[] clock={single?editor.clock:null};
        boolean[] untimed={single&&editor.noTime};
        TextView apply=a.button("",true,()->{});
        Month calendar=new Month(a,initial,single?null:tomorrow,d->{s.error.setVisibility(View.GONE);apply.setText(a.tr("Перенести на ")+a.fmt(d,"d MMMM"));});
        s.add(calendar);
        if(single){
            LinearLayout row=a.box(true);a.fill(row,a.text(a.tr("Начало"),14,a.mut,true));
            TextView time=a.button(untimed[0]?a.tr("Без времени"):clock[0].toString(),false,()->{});
            a.hit(time,()->clock(a,clock[0],v->{s.error.setVisibility(View.GONE);clock[0]=v;untimed[0]=false;time.setText(v.toString());}));
            row.addView(time);s.add(row);
        }
        s.body.addView(a.text(a.tr("Причина переноса"),14,a.ink,true));a.space(s.body,7);
        EditText reason=input(a,a.tr("Что изменилось?"));reason.setMaxLines(4);reason.setMinLines(2);reason.setGravity(Gravity.TOP|Gravity.START);
        reason.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence v,int start,int count,int after){}
            public void onTextChanged(CharSequence v,int start,int before,int count){}
            public void afterTextChanged(Editable v){
                if(!v.toString().trim().isEmpty())s.error.setVisibility(View.GONE);
            }
        });
        s.add(reason);s.body.addView(s.error);a.space(s.body,4);
        apply.setText(a.tr("Перенести на ")+a.fmt(initial,"d MMMM"));
        a.hit(apply,()->{
            String why=reason.getText().toString().trim();
            if(why.isEmpty()){reason.requestFocus();s.fail(a.tr("Напишите причину переноса"));return;}
            LocalDate dest=calendar.chosen;
            if(single){
                String tm=untimed[0]?"":clock[0].format(DateTimeFormatter.ofPattern("HH:mm",Locale.US));
                if(dest.equals(source)&&tm.equals(first.time)){s.fail(a.tr("Измените дату или время"));return;}
                editor.d=dest;editor.clock=clock[0];editor.noTime=untimed[0];editor.noDate=false;
                editor.why.setText(why);editor.refresh();s.dialog.dismiss();editor.submit();
            }else{
                for(Task t:open){
                    if(t.start>0)t.stop(Main.status[2]);
                    t.move(dest.toString(),t.time,why);
                }
                s.dialog.dismiss();a.changed();
            }
        });
        s.body.addView(apply);s.show();
    }
}
