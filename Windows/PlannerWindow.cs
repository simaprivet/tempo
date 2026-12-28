using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Input;
using Avalonia.Threading;
using Avalonia.Themes.Fluent;
using System.Globalization;


public partial class PlannerWindow : Window
{
    readonly State state;
    readonly Storage db;
    DateTime day=DateTime.Today, month=DateTime.Today;
    int page;
    string filter;
    TextBlock notice;
    ScrollViewer feed;
    bool dragging;
    IBrush Clay=>C("#EBAB90","#93472E");
    IBrush C(string dark,string light)=>Brush.Parse(state.Light?light:dark);
    IBrush Ink=>C("#F7ECDC","#342B23");
    IBrush Muted=>C("#D4C4B4","#66594B");
    IBrush Accent=>C("#C3D2AE","#506044");
    IBrush PanelColor=>C("#E52F2721","#EBFFFAF1");
    IBrush Line=>C("#32FFE2BA","#33593B23");
    static readonly IBrush Clear=Brushes.Transparent;

    public PlannerWindow(Storage storage,State data)
    {
        db=storage;state=data;
        Title="Планировщик   ·   0.2";
        Width=1160;Height=800;MinWidth=990;MinHeight=730;
        WindowStartupLocation=WindowStartupLocation.CenterScreen;
        Build();
        var last=DateTime.Today;
        var lastCheck=DateTime.Now;
        var clock=new DispatcherTimer{Interval=TimeSpan.FromSeconds(30)};
        clock.Tick+=(_,_)=>{
            if(dragging)return;
            var now=DateTime.Now;
            bool rollover=last!=now.Date;
            bool refresh=page<2&&state.Items.Any(x=>!x.Done&&!x.Untimed&&x.At.Date==day&&
                x.At.AddMinutes(1)>lastCheck&&x.At.AddMinutes(1)<=now);
            if(rollover&&day==last)month=day=now.Date;
            last=now.Date;lastCheck=now;
            if(rollover||refresh)Build(true);
        };
        clock.Start();
        Closed+=(_,_)=>clock.Stop();
    }
    TextBlock Text(string text,double size=14,IBrush color=null,bool bold=false)=>new(){
        Text=text,FontSize=size,Foreground=color??Ink,VerticalAlignment=VerticalAlignment.Center,
        FontWeight=bold?FontWeight.SemiBold:FontWeight.Normal,TextTrimming=TextTrimming.CharacterEllipsis};
    Button Btn(string label,Action click,bool primary=false)
    {
        var b=new Button{Content=label,Foreground=primary?C("#29231D","#FFF9ED"):Ink,
            Background=primary?Accent:Clear,BorderThickness=new(0),CornerRadius=new(11),
            FontSize=14,Padding=new(10,7),MinHeight=32,Cursor=new Cursor(StandardCursorType.Hand),
            HorizontalContentAlignment=HorizontalAlignment.Center,VerticalContentAlignment=VerticalAlignment.Center};
        b.Click+=(_,_)=>click();
        return b;
    }
    static Grid Row(string widths,params Control[] children)
    {
        Grid row=new(){ColumnDefinitions=new(widths)};
        for(int i=0;i<children.Length;i++){Grid.SetColumn(children[i],i);row.Children.Add(children[i]);}
        return row;
    }
    void Save()
    {
        try{db.Save(state);}
        catch(Exception ex){notice.IsVisible=true;notice.Text="Не удалось сохранить данные. "+ex.Message;notice.Foreground=C("#FFBFA1","#943B24");}
    }

    void Navigate(int target,string category=null)
    {
        page=target;filter=category;
        if(page==0)month=day=DateTime.Today;
        Build();
    }
    Control Sidebar()
    {
        var nav=new DockPanel{Margin=new(12,26,12,16)};
        var top=new StackPanel{Spacing=4};
        var brand=Text("Планировщик",19,Ink,true);brand.Margin=new(10,0,0,24);
        top.Children.Add(brand);
        Button Link(string label,string symbol,Action click,bool active=false,IBrush color=null)
        {
            var b=Btn("",click);
            var icon=Text(symbol,17,color??(active?Accent:Ink));
            icon.FontFamily=new FontFamily("Segoe MDL2 Assets");
            b.Content=Row("31,*",icon,Text(label,15,active?Accent:Ink,active));
            b.HorizontalAlignment=HorizontalAlignment.Stretch;b.HorizontalContentAlignment=HorizontalAlignment.Stretch;
            b.Height=43;b.Padding=new(14,4);
            if(active)b.Background=C("#24C3D2AE","#20506044");
            return b;
        }
        top.Children.Add(Link("Сегодня","\uE80F",()=>Navigate(0),page==0));
        top.Children.Add(Link("Календарь","\uE787",()=>Navigate(1),page==1));
        top.Children.Add(Link("Все планы","\uE9D5",()=>Navigate(2),page==2));
        var caption=Text("СФЕРЫ ЖИЗНИ",11,Muted,true);caption.LetterSpacing=1.6;
        caption.Margin=new(14,24,0,9);top.Children.Add(caption);
        string[] names=["Личное","Работа","Учёба","Спорт","Дом","Здоровье"];
        IBrush[] colors=[Clay,Muted,Accent,C("#B3BD92","#637447"),C("#D4B07F","#89642E"),C("#C89F91","#904D3B")];
        for(int i=0;i<names.Length;i++){
            string cat=names[i];
            top.Children.Add(Link(cat,"\uEA3B",()=>Navigate(page==3?0:page,filter==cat?null:cat),filter==cat,colors[i]));
        }
        var footer=new StackPanel{Spacing=3};
        footer.Children.Add(Link(state.Light?"Тёмная тема":"Светлая тема","\uE706",ToggleTheme));
        footer.Children.Add(Link("Настройки","\uE713",()=>Navigate(3),page==3));
        DockPanel.SetDock(footer,Dock.Bottom);nav.Children.Add(footer);nav.Children.Add(new ScrollViewer{Content=top});
        return new Border{Child=nav,Background=C("#EF241E19","#F4F7F1E6"),BorderThickness=new(0,0,1,0),BorderBrush=Line};
    }
    void ToggleTheme(){state.Light=!state.Light;Build();Save();}
    Border Panel(Control child,IBrush background=null)=>new(){Child=child,Background=background??PanelColor,
        BorderBrush=Line,BorderThickness=new(1),CornerRadius=new(19),Padding=new(18,14)};
    string Caption(DateTime date){
        var s=date.ToString("dddd, d MMMM");
        return char.ToUpper(s[0])+s[1..];
    }
    void Build(bool keep=false)
    {
        var offset=feed?.Offset??default;
        RequestedThemeVariant=state.Light?Avalonia.Styling.ThemeVariant.Light:Avalonia.Styling.ThemeVariant.Dark;
        Background=C("#281F19","#EEE5D4");
        var list=state.On(day,filter);
        var heading=new StackPanel{Spacing=4};
        string title=page switch{0=>"Сегодня",1=>day.ToString("d MMMM"),2=>"Все планы",_=>"Настройки"};
        heading.Children.Add(Text(title,34,Ink,true));
        heading.Children.Add(Text((page<2?Caption(day):page==2?"По датам":"Оформление")+(filter==null?"":"   /   "+filter),15,Muted));
        var actions=new StackPanel{Orientation=Orientation.Horizontal,Spacing=14,VerticalAlignment=VerticalAlignment.Center};
        if(page<2&&list.Count>0){
            int done=list.Count(x=>x.Done);
            var count=Text($"{done} из {list.Count}"+(done==list.Count?"   ✓":""),16,done==list.Count?Accent:Ink,true);
            actions.Children.Add(new Border{Child=count,Padding=new(16,10),Background=PanelColor,CornerRadius=new(15)});
        }
        if(page!=3){
            var add=Btn("＋  Добавить",()=>Edit(null),true);add.Padding=new(17,12);
            actions.Children.Add(add);
        }
        var main=new Grid{RowDefinitions=new("Auto,Auto,*"),Margin=new(26,30,26,20)};
        var header=Row("*,Auto",heading,actions);header.Margin=new(0,0,0,24);main.Children.Add(header);
        notice=Text("",13,Clay);notice.IsVisible=false;Grid.SetRow(notice,1);main.Children.Add(notice);
        var content=new StackPanel{Spacing=15};
        var side=new StackPanel{Spacing=16};
        if(page==3){
            var appearance=new StackPanel{Spacing=14};
            appearance.Children.Add(Text("Тема приложения",18,Ink,true));
            appearance.Children.Add(Btn(state.Light?"Включить тёмную тему":"Включить светлую тему",ToggleTheme,true));
            appearance.Children.Add(Text("Версия 0.2   ·   Данные хранятся на этом устройстве",14,Muted));
            content.Children.Add(Panel(appearance));
        }else{
            if(page==2){
                foreach(var d in state.Items.Where(x=>filter==null||x.Category==filter).Select(x=>x.At.Date).Distinct().Order())
                    Section(content,d.ToString("d MMMM yyyy"),state.On(d,filter));
            }else{
                var next=list.FirstOrDefault(x=>!x.Done&&!x.Untimed&&x.At>DateTime.Now.AddMinutes(-1));
                if(next!=null){
                    var hero=new StackPanel{Spacing=8};
                    hero.Children.Add(Row("*,Auto",Text("БЛИЖАЙШЕЕ",12,Accent,true),Text(next.At.ToString("HH:mm"),16,Accent,true)));
                    hero.Children.Add(TaskRow(next,true));
                    content.Children.Add(Panel(hero,C("#E449392E","#ECF5ECD9")));
                }
                Section(content,"Расписание",list.Where(x=>!x.Untimed));
                Section(content,"Без времени",list.Where(x=>x.Untimed),manual:true);
            }
            if(content.Children.Count==0){
                var empty=new StackPanel{Spacing=10};
                empty.Children.Add(Text("Пока нет дел",20,Ink,true));
                empty.Children.Add(Text(page==2?"Добавьте первое дело или выберите другую сферу.":"На этот день можно добавить дело со временем или без него.",14,Muted));
                content.Children.Add(Panel(empty));
            }

            var cal=new StackPanel{Spacing=8};
            var m=month.ToString("MMMM yyyy");cal.Children.Add(Text(char.ToUpper(m[0])+m[1..],17,Ink,true));
            var dates=CalendarView();dates.Height=236;cal.Children.Add(dates);side.Children.Add(Panel(cal));
            if(page==0){
                Section(side,"Просроченные",state.Overdue(DateTime.Today,filter),late:true);
                Section(side,"Завтра",state.On(DateTime.Today.AddDays(1),filter));
            }
        }
        feed=new ScrollViewer{Content=content};
        Control body=page==3?feed:Row("*,18,300",feed,new Border(),new ScrollViewer{Content=side});
        Grid.SetRow(body,2);main.Children.Add(body);
        Content=new Grid{Background=Background,Children={new Wallpaper(state.Light){IsHitTestVisible=false},Row("209,*",Sidebar(),main)}};
        var current=feed;
        if(keep)Dispatcher.UIThread.Post(()=>current.Offset=offset,DispatcherPriority.Loaded);
    }
    Control CalendarView()
    {
        var grid=new Grid{ColumnDefinitions=new("*,*,*,*,*,*,*"),RowDefinitions=new("28,18,*,*,*,*,*,*")};
        void Put(Control c,int row,int col,int span=1){
            Grid.SetRow(c,row);Grid.SetColumn(c,col);Grid.SetColumnSpan(c,span);grid.Children.Add(c);
        }
        Button Small(string label,Action action,bool on=false){
            var b=Btn(label,action,on);b.Padding=new(0);b.MinHeight=0;b.FontSize=13;
            b.HorizontalAlignment=HorizontalAlignment.Stretch;b.VerticalAlignment=VerticalAlignment.Stretch;return b;
        }
        Put(Small("‹",()=>{if(month.Year>1||month.Month>1)month=month.AddMonths(-1);Build();}),0,0);
        Put(Small("Сегодня",()=>{Navigate(0,filter);}),0,1,5);
        Put(Small("›",()=>{if(month.Year<9999||month.Month<12)month=month.AddMonths(1);Build();}),0,6);
        for(int i=0;i<7;i++){
            var t=Text(new[]{"Пн","Вт","Ср","Чт","Пт","Сб","Вс"}[i],11,Muted);
            t.HorizontalAlignment=HorizontalAlignment.Center;Put(t,1,i);
        }
        var first=new DateTime(month.Year,month.Month,1);
        for(int i=0;i<DateTime.DaysInMonth(first.Year,first.Month);i++){
            var d=first.AddDays(i);int index=i+((int)first.DayOfWeek+6)%7;
            bool busy=state.Items.Any(x=>x.At.Date==d&&!x.Done&&(filter==null||filter==x.Category));
            var b=Small(d.Day+(busy?"·":""),()=>{day=d;Navigate(d==DateTime.Today?0:1,filter);},day==d);
            if(busy&&d!=day)b.Foreground=Accent;
            Put(b,index/7+2,index%7);
        }
        return grid;
    }

    void Section(StackPanel parent,string title,IEnumerable<Entry> entries,bool manual=false,bool late=false)
    {
        var items=entries.ToList();
        if(items.Count==0)return;
        var block=new StackPanel{Spacing=5};
        block.Children.Add(Text(title,17,late?Clay:Ink,true));
        var rows=new StackPanel();
        foreach(var x in items){
            Control line=TaskRow(x,false,late);
            if(manual&&items.Count>1){
                var grip=new Border{Background=Clear,Cursor=new Cursor(StandardCursorType.SizeAll),
                    Child=Text("⠿",20,Muted),Width=28};
                ToolTip.SetTip(grip,"Перетащите для изменения порядка");
                int target=-1;
                void ClearTarget(){
                    if(target>=0)((Border)rows.Children[target]).Background=Clear;
                    target=-1;
                }
                grip.PointerPressed+=(_,e)=>{
                    if(!e.GetCurrentPoint(grip).Properties.IsLeftButtonPressed)return;
                    dragging=true;e.Pointer.Capture(grip);e.Handled=true;
                };
                grip.PointerMoved+=(_,e)=>{
                    if(e.Pointer.Captured!=grip)return;
                    double y=e.GetPosition(rows).Y;
                    ClearTarget();
                    target=Math.Clamp((int)(y*items.Count/rows.Bounds.Height),0,items.Count-1);
                    ((Border)rows.Children[target]).Background=C("#24C3D2AE","#20506044");
                };
                grip.PointerCaptureLost+=(_,_)=>{dragging=false;ClearTarget();};
                grip.PointerReleased+=(_,e)=>{
                    if(e.Pointer.Captured!=grip)return;
                    int dest=target;e.Pointer.Capture(null);
                    if(dest<0||items[dest]==x)return;
                    state.Move(x,items[dest]);Build(true);Save();
                };
                line=Row("28,*",grip,line);
            }
            rows.Children.Add(new Border{Child=line,BorderBrush=Line,BorderThickness=new(0,rows.Children.Count==0?0:1,0,0)});
        }
        block.Children.Add(rows);parent.Children.Add(Panel(block));
    }
    Control TaskRow(Entry x,bool hero=false,bool late=false)
    {
        var text=new StackPanel{Spacing=3};
        var name=Text(x.Title,hero?22:15,x.Done?Muted:Ink,true);
        if(x.Done)name.TextDecorations=TextDecorations.Strikethrough;
        text.Children.Add(name);text.Children.Add(Text(x.Category,13,Muted));
        var edit=Btn("",()=>Edit(x));edit.Content=text;edit.HorizontalAlignment=HorizontalAlignment.Stretch;
        edit.HorizontalContentAlignment=HorizontalAlignment.Stretch;edit.Padding=new(3,10);ToolTip.SetTip(edit,x.Title);
        var check=Btn(x.Done?"✓":"○",()=>{
            int i=state.Items.IndexOf(x);state.Items[i]=x with{Done=!x.Done};Build(true);Save();
        });
        check.FontSize=22;check.Foreground=Accent;ToolTip.SetTip(check,x.Done?"Вернуть в планы":"Выполнить");
        if(late){text.Children.RemoveAt(1);text.Children.Add(Text(x.At.ToString(x.Untimed?"dd.MM.yyyy":"dd.MM.yyyy  ·  HH:mm")+"   "+x.Category,12,Clay));}
        if(hero||late||x.Untimed)return Row("*,Auto",edit,check);
        string label=x.At.ToString("HH:mm");
        return Row("55,*,Auto",Text(label,14,Muted),edit,check);
    }
}
