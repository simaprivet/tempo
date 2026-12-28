package io.simaprivet.planner;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import java.util.*;

final class Store extends SQLiteOpenHelper {
    Store(Context c){super(c,"planner.db",null,1);}
    public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE tasks(id TEXT PRIMARY KEY,seq INTEGER,body TEXT)");}
    public void onUpgrade(SQLiteDatabase db,int before,int after){}
    ArrayList<Task> load(){
        ArrayList<Task> rows=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT body FROM tasks ORDER BY seq",null)){
            while(c.moveToNext())rows.add(new Task(c.getString(0)));
        }
        return rows;
    }
    void save(List<Task> tasks){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            db.delete("tasks",null,null);
            int i=0;
            for(Task t:tasks)db.execSQL("INSERT INTO tasks VALUES(?,?,?)",new Object[]{t.id,i++,t.json()});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
}
