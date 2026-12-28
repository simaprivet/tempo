public static class Tests
{
    public static void Sample(State s)
    {
        void Add(int h,string title,string category,int day=0,bool done=false)=>s.Items.Add(new(Guid.NewGuid(),DateTime.Today.AddDays(day).AddHours(Math.Max(h,0)),title,category,done,h<0));
        Add(9,"Повторить слова","Учёба",0,true);Add(14,"Обсудить проект","Работа");
        Add(23,"Прогулка","Спорт");Add(-1,"Забрать заказ","Личное");Add(-1,"Полить растения","Дом");
        Add(10,"Лекция","Учёба",1);Add(16,"Вернуть книги","Личное",-1);
    }
    public static int Run(string log)
    {
        void Require(bool ok){if(!ok)throw new Exception("Test failed");}
        var s=new State();Sample(s);
        var day=DateTime.Today;
        var a=s.On(day);
        Require(a.Count==5&&s.Overdue(day).Count()==1&&s.On(day,"Учёба").Count==1);
        s.Move(a[4],a[3]);s.Move(a[1],a[0]);
        Require(s.On(day).SequenceEqual(new[]{a[0],a[1],a[2],a[4],a[3]}));
        foreach(var item in a)s.Items[s.Items.IndexOf(item)]=item with{Done=true};
        Require(s.On(day).All(x=>x.Done)&&s.On(day)[1].Id==a[1].Id);
        using(var db=new Storage(log+".db"))db.Save(s);
        using(var db=new Storage(log+".db"))Require(db.Load().On(day).SequenceEqual(s.On(day)));
        var legacy=System.Text.Json.JsonSerializer.Deserialize<Entry>("""{"Title":"Test","At":"2025-01-02T00:00:00","Done":true}""");
        Require(legacy.Done&&!legacy.Untimed);
        File.WriteAllText(log,"OK: filtering, overdue, reorder, done, SQLite, legacy");
        return 0;
    }
}
