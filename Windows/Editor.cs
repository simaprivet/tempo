using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Input;
using Avalonia.Threading;
using Avalonia.Themes.Fluent;
using System.Globalization;


public partial class PlannerWindow
{
    async void Edit(Entry old)
    {
        var dialog=new Window{Title=old==null?"Новое дело":"Изменить дело",Width=455,Height=484,
            CanResize=false,WindowStartupLocation=WindowStartupLocation.CenterOwner,Background=C("#302721","#FFF9EF"),RequestedThemeVariant=RequestedThemeVariant};
        var title=new TextBox{Text=old?.Title??"",Watermark="Например, тренировка",MaxLength=150};
        var date=new CalendarDatePicker{SelectedDate=old?.At.Date??day,HorizontalAlignment=HorizontalAlignment.Stretch};
        var time=new TextBox{Text=old?.At.ToString("HH:mm")??DateTime.Now.AddHours(1).ToString("HH:00")};
        var untimed=new CheckBox{Content="Без времени",IsChecked=old?.Untimed??false};
        time.IsEnabled=untimed.IsChecked!=true;
        untimed.IsCheckedChanged+=(_,_)=>time.IsEnabled=untimed.IsChecked!=true;
        var category=new ComboBox{ItemsSource=new[]{"Личное","Работа","Учёба","Спорт","Дом","Здоровье"},HorizontalAlignment=HorizontalAlignment.Stretch};
        category.SelectedItem=old?.Category??filter??"Личное";
        var error=Text("",13,C("#F5C1AD","#813E28"));
        var save=Btn("Сохранить",()=>{
            if(string.IsNullOrWhiteSpace(title.Text)){error.Text="Введите название дела";return;}
            TimeOnly t=default;
            if(date.SelectedDate==null||(time.IsEnabled&&!TimeOnly.TryParseExact(time.Text.Trim(),new[]{"H:mm","HH:mm"},CultureInfo.InvariantCulture,DateTimeStyles.None,out t))){
                error.Text="Укажите дату и время в формате 14:30";return;
            }
            var item=new Entry(old?.Id??Guid.NewGuid(),date.SelectedDate.Value.Date+t.ToTimeSpan(),title.Text.Trim(),(string)category.SelectedItem,old?.Done??false,!time.IsEnabled);
            if(old==null)state.Items.Add(item);else state.Items[state.Items.IndexOf(old)]=item;
            day=month=item.At.Date;
            if(filter!=item.Category)filter=null;
            page=day==DateTime.Today?0:1;
            dialog.Close();Build();Save();
        },true);
        bool ask=false;Button remove=null;
        remove=Btn("Удалить",()=>{
            if(!ask){ask=true;remove.Content="Подтвердить";return;}
            state.Items.Remove(old);dialog.Close();Build();Save();
        });
        remove.IsVisible=old!=null;
        var panel=new StackPanel{Spacing=10,Margin=new(24)};
        panel.Children.Add(Text(dialog.Title,23,Ink,true));
        panel.Children.Add(Text("Название"));panel.Children.Add(title);
        panel.Children.Add(Row("*,12,110",Text("Дата"),new Border(),Text("Время")));
        panel.Children.Add(Row("*,12,110",date,new Border(),time));
        panel.Children.Add(untimed);
        panel.Children.Add(Text("Сфера жизни"));panel.Children.Add(category);panel.Children.Add(error);
        panel.Children.Add(Row("Auto,*,Auto,Auto",remove,new Border(),Btn("Отмена",dialog.Close),save));
        dialog.Content=panel;
        dialog.Opened+=(_,_)=>title.Focus();
        dialog.KeyDown+=(_,e)=>{if(e.Key==Key.Escape)dialog.Close();};
        await dialog.ShowDialog(this);
    }
}
