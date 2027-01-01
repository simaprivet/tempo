package io.simaprivet.planner;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

final class ChatPicker {
    static final int REQUEST=89;
    final Composer chat;
    final Main a;
    final Composer.State state;
    final TextView clip;
    final LinearLayout chip;
    final TextView title;
    String tr(String ru,String en){return a.english?en:ru;}
    ChatPicker(Composer owner){
        chat=owner;a=owner.a;state=owner.state;
        chip=a.box(true);
        clip=new TextView(a){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path=new Path();
            protected void onDraw(Canvas c){
                c.save();c.translate(getWidth()/2f,getHeight()/2f);
                float unit=getResources().getDisplayMetrics().density;c.scale(unit,unit);c.rotate(38);
                pen.setColor(a.mut);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(1.75f);pen.setStrokeCap(Paint.Cap.ROUND);
                path.reset();path.moveTo(6,-4);path.lineTo(6,5);path.cubicTo(6,13,-6,13,-6,5);
                path.lineTo(-6,-7);path.cubicTo(-6,-12.5f,2,-12.5f,2,-7);path.lineTo(2,5);
                path.cubicTo(2,8,-2,8,-2,5);path.lineTo(-2,-5);c.drawPath(path,pen);c.restore();
            }
        };
        clip.setContentDescription(tr("Прикрепить фото или документ","Attach image or document"));a.hit(clip,this::pick);
        title=a.text("",14,a.accent,true);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        a.pad(title,9,10);a.fill(chip,title);a.hit(title,()->{if(state.file!=null)preview(state.file);});
        TextView remove=a.text("×",21,a.mut,false);remove.setGravity(Gravity.CENTER);
        remove.setContentDescription(tr("Убрать вложение","Remove attachment"));chip.addView(remove,a.dp(44),a.dp(44));
        a.hit(remove,()->{state.file=null;chat.ready();});
    }
    void refresh(){
        boolean visible=new Qwen(a).enabled()&&!state.editing()&&state.pending==null;
        clip.setVisibility(visible?View.VISIBLE:View.GONE);clip.setEnabled(!state.loading);
        chip.setVisibility(visible&&(state.file!=null||state.loading)?View.VISIBLE:View.GONE);
        title.setText(state.loading?tr("Подготовка…","Preparing…"):state.file==null?"":state.file.name);
        chip.getChildAt(1).setVisibility(state.loading?View.GONE:View.VISIBLE);
        title.setEnabled(!state.loading);
    }
    void pick(){
        if(state.pending!=null||state.loading)return;
        chat.keyboard(false);
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{a.startActivityForResult(pick,REQUEST);}
        catch(ActivityNotFoundException e){a.toast(tr("Нет приложения для выбора файлов","No document picker installed"));}
    }
    void load(Uri uri,int[] pages){
        if(state.pending!=null||state.loading)return;
        state.loading=true;chat.ready();
        new Thread(()->{
            try{
                ChatFile file=ChatFile.load(a,uri,pages);
                a.runOnUiThread(()->{
                    state.loading=false;
                    if(!chat.dialog.isShowing()||a.isDestroyed())return;
                    chat.ready();
                    if(file.pages>1&&file.images.isEmpty())choosePages(uri,file.pages);
                    else preview(file);
                });
            }catch(Exception e){
                a.runOnUiThread(()->{
                    state.loading=false;
                    if(!chat.dialog.isShowing()||a.isDestroyed())return;
                    chat.ready();
                    a.toast(e instanceof ChatFile.Limit?
                        tr("До 12 МБ и 24 000 символов. Для PDF попробуйте меньше страниц.","Up to 12 MB and 24,000 characters. Try fewer PDF pages."):
                        tr("Не удалось прочитать файл. Выберите фото, PDF без пароля, DOCX или текст UTF-8.","Choose an image, unlocked PDF, DOCX or UTF-8 text file."));
                });
            }
        }).start();
    }
    void choosePages(Uri uri,int total){
        Sheet s=new Sheet(a,tr("Страницы PDF","PDF pages"));
        s.explain(tr("Всего страниц · ","Pages · ")+total+tr("\nВведите до четырёх номеров через запятую.","\nEnter up to four page numbers separated by commas."));
        EditText field=Sheet.input(a,"1, 2");field.setText("1");field.setSelectAllOnFocus(true);s.add(field);
        s.done(tr("Посмотреть","Preview"),()->{
            try{
                int[] selected=ChatFile.selection(field.getText().toString(),total);
                s.dialog.dismiss();load(uri,selected);
            }catch(IllegalArgumentException e){s.fail(tr("Проверьте номера страниц","Check page numbers"));}
        });s.show();
    }
    void preview(ChatFile file){
        Qwen q=new Qwen(a);
        if(!q.enabled()||state.editing())return;
        Sheet s=new Sheet(a,tr("Вложение","Attachment"));
        TextView name=a.text(file.name,14,a.accent,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.MIDDLE);s.add(name);
        String service=q.proxy?q.base:q.service();
        s.explain(tr("После нажатия стрелки "+service+" получит показанное ниже содержимое.",
            "When you tap Send, "+service+" will receive the content shown below."));
        EditText input=Sheet.input(a,"");
        if(file.images.isEmpty()){
            input.setMinLines(3);input.setMaxLines(9);input.setGravity(Gravity.TOP|Gravity.START);
            input.setTextSize(14);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(ChatFile.MAX_CHARS)});
            input.setText(file.text);input.setSaveEnabled(false);
            input.setOnTouchListener((v,e)->{if(input.canScrollVertically(-1)||input.canScrollVertically(1))v.getParent().requestDisallowInterceptTouchEvent(true);return false;});
            s.add(input);
        }else{
            int[] index={0};
            ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            s.body.addView(image,-1,Math.min(a.dp(270),a.getResources().getDisplayMetrics().heightPixels/3));
            TextView counter=a.text("",14,a.mut,true);counter.setGravity(Gravity.CENTER);
            Runnable display=()->{
                byte[] data=file.images.get(index[0]);
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=2;
                image.setImageBitmap(BitmapFactory.decodeByteArray(data,0,data.length,opts));
                if(file.pages>0)counter.setText(tr("Стр. ","Page ")+file.numbers.get(index[0])+" / "+file.pages);
            };
            display.run();
            if(file.images.size()>1){
                LinearLayout nav=a.box(true);
                nav.addView(a.button("‹",false,()->{index[0]=(index[0]+file.images.size()-1)%file.images.size();display.run();}),a.dp(54),a.dp(44));
                a.fill(nav,counter);
                nav.addView(a.button("›",false,()->{index[0]=(index[0]+1)%file.images.size();display.run();}),a.dp(54),a.dp(44));
                s.add(nav);
            }else a.space(s.body,12);
            if(q.proxy)s.explain(tr("Для фото и PDF модель должна поддерживать изображения.","Images and PDFs require a vision model."));
        }
        s.done(tr("Прикрепить","Attach")+(file.pages>0?" · "+file.images.size():""),()->{
            if(file.images.isEmpty()){
                String text=input.getText().toString().trim();
                if(text.isEmpty()){s.fail(tr("Документ пуст","Empty document"));return;}
                file.text=text;
            }
            file.bind(q);state.file=file;state.intent.clear();s.dialog.dismiss();chat.ready();
        });s.show();
    }
}
