package io.simaprivet.planner;
import android.appwidget.*;
import android.content.*;
import android.widget.*;
import java.time.*;
import java.util.*;

public class AgendaWidget extends AppWidgetProvider {
    public void onUpdate(Context c,AppWidgetManager manager,int[] ids){
        try(Store store=new Store(c)){refresh(c,store.load());}
    }
    static void refresh(Context c,List<Task> tasks){
        RemoteViews view=new RemoteViews(c.getPackageName(),R.layout.agenda);
        StringBuilder text=new StringBuilder((c.getSharedPreferences("prefs",0).getBoolean("english",false)?"Today   ·   ":"Сегодня   ·   ")+LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM")));
        tasks.stream().filter(t->t.open()&&t.date.equals(LocalDate.now().toString())).sorted(Task.ORDER).limit(4)
            .forEach(t->text.append("\n").append(t.time.isEmpty()?"○":t.time).append("   ").append(t.title));
        view.setTextViewText(R.id.agenda,text.toString());
        view.setOnClickPendingIntent(R.id.agenda,Alerts.launch(c));
        AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c,AgendaWidget.class),view);
    }
}
