package io.simaprivet.planner;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;

public class Alerts extends BroadcastReceiver {
    static PendingIntent launch(Context c){
        return PendingIntent.getActivity(c,0,new Intent(c,Main.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static void schedule(Context c,List<Task> tasks){
        SharedPreferences p=c.getSharedPreferences("prefs",0);
        AlarmManager a=c.getSystemService(AlarmManager.class);
        long now=System.currentTimeMillis(),next=Long.MAX_VALUE;
        String id="";
        if(p.getBoolean("alerts",true)){
            for(Task task:tasks){
                if(!task.open()||task.at()==Long.MAX_VALUE||task.start!=0)continue;
                for(int offset:new int[]{p.getInt("lead",10),p.getBoolean("twice",false)?0:-1}){
                    long when=task.at()-offset*60000L;
                    if(offset>=0&&when>now&&when<next){next=when;id=task.id;}
                }
            }
        }
        Intent i=new Intent(c,Alerts.class).setAction("io.simaprivet.ALERT").putExtra("id",id).putExtra("when",next);
        PendingIntent pi=PendingIntent.getBroadcast(c,1,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        a.cancel(pi);
        if(next==Long.MAX_VALUE)return;
        try{
            if(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms()){
                a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pi);return;
            }
        }catch(SecurityException ignored){}
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pi);
    }
    public void onReceive(Context c,Intent intent){
        try(Store db=new Store(c)){
            List<Task> tasks=db.load();
            SharedPreferences p=c.getSharedPreferences("prefs",0);
            long now=System.currentTimeMillis();
            long fired=intent.getLongExtra("when",0);
            if(fired>0&&now>=fired&&now-fired<3600000&&p.getBoolean("alerts",true)){
                NotificationManager nm=c.getSystemService(NotificationManager.class);
                nm.createNotificationChannel(new NotificationChannel("tasks",p.getBoolean("english",false)?"Reminders":"Напоминания",NotificationManager.IMPORTANCE_HIGH));
                for(Task t:tasks){
                    if(!t.open()||t.at()==Long.MAX_VALUE||t.start!=0)continue;
                    long first=t.at()-60000L*p.getInt("lead",10);
                    if((first>=fired&&first<=now)||(p.getBoolean("twice",false)&&t.at()>=fired&&t.at()<=now)){
                        Notification n=new Notification.Builder(c,"tasks").setContentTitle(t.title).setContentText(t.time+" · "+(p.getBoolean("english",false)?Lang.areas(t.area):t.area))
                            .setSmallIcon(R.drawable.leaf).setContentIntent(launch(c)).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
                        try{nm.notify(t.id.hashCode(),n);}catch(SecurityException ignored){}
                    }
                }
            }
            schedule(c,tasks);AgendaWidget.refresh(c,tasks);
        }
    }
}
