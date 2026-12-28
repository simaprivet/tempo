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

final class Notes {
    static void preview(Main a,String source){
        LinearLayout l=a.box(false);a.pad(l,19,16);l.setBackgroundColor(a.base);
        ScrollView scroll=new ScrollView(a);scroll.addView(l);
        AlertDialog dialog=new AlertDialog.Builder(a,a.light?5:4).setTitle("Заметка").setView(scroll).setPositiveButton("Закрыть",null).create();
        boolean code=false;StringBuilder table=new StringBuilder();
        for(String raw:(source+"\n ").split("\n")){
            if(!code&&raw.startsWith("|")){table.append(raw).append("\n");continue;}
            if(table.length()>0){
                HorizontalScrollView h=new HorizontalScrollView(a);TableLayout grid=new TableLayout(a);
                for(String row:table.toString().split("\n")){
                    if(row.matches("[| :\\-]+"))continue;
                    TableRow tr=new TableRow(a);
                    for(String cell:row.substring(1).split("\\|")){
                        TextView v=a.text(cell.trim(),14,a.ink,false);a.pad(v,9,7);v.setBackground(a.bg(0x288e8272,2));tr.addView(v);
                    }
                    grid.addView(tr);
                }
                h.addView(grid);l.addView(h);table.setLength(0);
            }
            if(raw.startsWith("```")){code=!code;continue;}
            boolean heading=!code&&raw.startsWith("#");
            TextView line=a.text(raw,heading?20:15,heading?a.accent:a.ink,heading);
            a.pad(line,4,3);
            if(code){line.setTypeface(Typeface.MONOSPACE);line.setBackgroundColor(0x30828667);}
            else{
                String safe=TextUtils.htmlEncode(raw.replaceFirst("^#+ +","").replaceFirst("^- ","• "));
                safe=safe.replaceAll("\\*\\*([^*]+)\\*\\*","<b>$1</b>").replaceAll("`([^`]+)`","<tt>$1</tt>");
                line.setText(Html.fromHtml(safe,Html.FROM_HTML_MODE_COMPACT));
                line.setLinkTextColor(a.accent);android.text.util.Linkify.addLinks(line,android.text.util.Linkify.WEB_URLS);
                if(raw.startsWith("[[")&&raw.endsWith("]]")){
                    String id=raw.substring(2,raw.length()-2);
                    line.setTextColor(a.accent);
                    a.hit(line,()->{
                        for(Task t:a.tasks)if(!t.trash&&t.title.equals(id)){dialog.dismiss();new Editor(a,t).show();return;}
                        a.toast("Запись не найдена");
                    });
                }
            }
            l.addView(line);
        }
        dialog.show();
    }
}
