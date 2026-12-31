package io.simaprivet.planner;

import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;
import java.time.*;

final class Quick {
    static final String[] priorities={"Обычный","Высокий","Низкий"};
    static String length(Main a,int m){
        String hours=m>=60?(m/60)+a.tr(" ч"):"";
        return hours+(m>=60&&m%60!=0?" ":"")+(m==0||m%60!=0?(m%60)+a.tr(" мин"):"");
    }
    static void duration(Main a,int value,IntConsumer accept){
        Sheet s=new Sheet(a,a.tr("Длительность"));
        LinearLayout row=a.box(true);
        EditText h=Sheet.number(a,value/60),m=Sheet.number(a,value%60);
        for(EditText v:new EditText[]{h,m}){
            LinearLayout col=a.box(false);
            String label=v==h?a.tr("Часы"):a.tr("Минуты");
            v.setContentDescription(label);
            col.addView(a.text(label,14,a.mut,true));a.space(col,6);col.addView(v);
            if(v==m)a.gap(row,10);a.fill(row,col);
        }
        s.add(row);
        LinearLayout preset=a.box(true);
        for(int n:new int[]{15,30,60,90}){
            if(n!=15)a.gap(preset,5);
            TextView b=a.button(length(a,n),value==n,()->{s.dialog.dismiss();accept.accept(n);});
            a.pad(b,2,6);b.setTextSize(13);a.fill(preset,b);
        }
        s.add(preset);
        s.done(a.tr("Применить"),()->{
            int hours=number(h),mins=number(m);
            if(mins>59||hours>24||hours*60+mins>1440){s.fail(a.tr("Не более 24 часов. Минуты от 0 до 59."));return;}
            s.dialog.dismiss();accept.accept(hours*60+mins);
        });
        s.show();
    }
    static int number(EditText v){return v.length()==0?0:Integer.parseInt(v.getText().toString());}
    static void settings(Main a,LinearLayout host){
        LinearLayout l=a.panel(host);
        a.caption(l,a.tr("Новое дело"));
        int mins=a.prefs.getInt("defaultMinutes",30);
        String p=a.prefs.getString("defaultPriority",priorities[0]);
        l.addView(a.button(a.tr("Длительность  ·  ")+length(a,mins),false,()->duration(a,mins,n->{
            a.prefs.edit().putInt("defaultMinutes",n).apply();a.render(0,true);
        })));
        a.space(l,8);
        l.addView(a.button(a.tr("Приоритет  ·  ")+a.tr(p),false,()->Sheet.select(a,a.tr("Приоритет"),a.translated(priorities),
            java.util.Arrays.asList(priorities).indexOf(p),i->{
                a.prefs.edit().putString("defaultPriority",priorities[i]).apply();a.render(0,true);
            })));
    }
}
