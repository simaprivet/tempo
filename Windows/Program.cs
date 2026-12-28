using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Input;
using Avalonia.Threading;
using Avalonia.Themes.Fluent;
using System.Globalization;


public class Program : Application
{
    static Mutex single;
    public static string Preview;
    [STAThread]
    public static int Main(string[] args)
    {
        CultureInfo.CurrentCulture=CultureInfo.CurrentUICulture=new CultureInfo("ru-RU");
        if(args.Contains("--test"))return Tests.Run(args[1]);
        if(args.Contains("--preview"))Preview=args[1];
        if(Preview==null){
            single=new Mutex(true,"Local\\PlannerDesktop01",out bool first);
            if(!first)return 1;
        }
        return AppBuilder.Configure<Program>().UsePlatformDetect().StartWithClassicDesktopLifetime(args);
    }

    public override void Initialize()=>Styles.Add(new FluentTheme());
    public override void OnFrameworkInitializationCompleted()
    {
        if(ApplicationLifetime is IClassicDesktopStyleApplicationLifetime life){
            var dir=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"LearningTracker");
            if(Preview==null)Directory.CreateDirectory(dir);
            var store=new Storage(Preview==null?Path.Combine(dir,"planner.db"):":memory:");
            var state=store.Load();
            if(Preview!=null)Tests.Sample(state);
            var window=new PlannerWindow(store,state);
            life.MainWindow=window;
            life.Exit+=(_,_)=>store.Dispose();
            if(Preview!=null){
                window.ShowInTaskbar=false;
                window.Position=new PixelPoint(-12000,-12000);
                window.WindowStartupLocation=WindowStartupLocation.Manual;
                window.Opened+=(_,_)=>DispatcherTimer.RunOnce(()=>{
                    try{
                        using var bitmap=new Avalonia.Media.Imaging.RenderTargetBitmap(new PixelSize((int)window.Bounds.Width,(int)window.Bounds.Height));
                        bitmap.Render((Control)window.Content);
                        bitmap.Save(Preview);
                    }finally{window.Close();}
                },TimeSpan.FromMilliseconds(650));
            }
        }
        base.OnFrameworkInitializationCompleted();
    }
}

public class Wallpaper(bool light) : Control
{
    static Geometry hill=Geometry.Parse("M0 400Q220 246 496 492T1060 433V720H0Z");
    static Geometry branch=Geometry.Parse("M415 20Q330 110 259 340");
    static Geometry leaves=Geometry.Parse("M361 89Q346 20 267 36Q295 96 361 89M331 140Q332 70 220 79Q244 149 331 140M318 171Q343 97 424 114Q391 176 318 171M294 226Q278 140 171 170Q216 245 294 226M277 277Q304 198 411 199Q387 274 277 277");
    public override void Render(DrawingContext c)
    {
        var sun=Brush.Parse(light?"#C39976":"#754B32");
        var twig=Brush.Parse(light?"#7C8868":"#697357");
        using var fit=c.PushTransform(Matrix.CreateScale(Bounds.Width/1024,Bounds.Height/670));
        c.DrawEllipse(sun,null,new Point(954,210),205,205);
        c.DrawGeometry(Brush.Parse(light?"#A0A98D":"#484D39"),null,hill);
        c.DrawEllipse(sun,null,new Point(92,684),222,222);
        using var stem=c.PushTransform(Matrix.CreateScale(1.46,1.46)*Matrix.CreateTranslation(435,-68));
        c.DrawGeometry(null,new Pen(twig,3),branch);
        c.DrawGeometry(twig,null,leaves);
    }
}
