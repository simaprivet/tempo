using Microsoft.Data.Sqlite;
using System.Text.Json;

public record Entry(Guid Id,DateTime At,string Title,string Category,bool Done=false,bool Untimed=false);

public class State
{
    public List<Entry> Items {get;set;} = new();
    public int[] Positions {get;set;} = [0,3,2,8,-1,-1,-1];
    public bool Locked {get;set;}
    public bool Light {get;set;}

    // List order is the persistent order for untimed entries.
    public List<Entry> On(DateTime date,string category=null)=>Items
        .Where(x=>x.At.Date==date.Date&&(category==null||x.Category==category))
        .OrderBy(x=>x.Untimed).ThenBy(x=>x.Untimed?TimeSpan.Zero:x.At.TimeOfDay).ToList();

    public IEnumerable<Entry> Overdue(DateTime today,string category=null)=>Items
        .Where(x=>!x.Done&&x.At.Date<today.Date&&(category==null||x.Category==category))
        .OrderBy(x=>x.At);

    public void Move(Entry from,Entry to)
    {
        if(!from.Untimed||!to.Untimed||from.At.Date!=to.At.Date)return;
        int target=Items.IndexOf(to);
        if(target>=0&&Items.Remove(from))Items.Insert(target,from);
    }
}

public sealed class Storage : IDisposable
{
    readonly SqliteConnection connection;
    public Storage(string path)
    {
        connection=new(new SqliteConnectionStringBuilder{DataSource=path,Pooling=false}.ToString());
        connection.Open();
        Query("CREATE TABLE IF NOT EXISTS planner (id INTEGER PRIMARY KEY, data TEXT NOT NULL)");
    }

    object Query(string sql,string value=null)
    {
        using var cmd=connection.CreateCommand();
        cmd.CommandText=sql;
        if(value!=null) cmd.Parameters.AddWithValue("$data",value);
        return cmd.ExecuteScalar();
    }

    public State Load()=>Query("SELECT data FROM planner WHERE id=1") is string json
        ? JsonSerializer.Deserialize<State>(json) : new State();

    public void Save(State state)=>Query("INSERT OR REPLACE INTO planner VALUES(1,$data)",JsonSerializer.Serialize(state));
    public void Dispose()=>connection.Dispose();
}
