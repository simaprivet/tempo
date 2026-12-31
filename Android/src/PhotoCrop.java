package io.simaprivet.planner;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;

/** Both preview and saved avatar use the same square in source pixels. */
final class PhotoCrop extends View {
    final Bitmap source;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Matrix matrix=new Matrix();
    final Path mask=new Path();
    final ScaleGestureDetector pinch;
    final int accent;
    float cx,cy,zoom=1,lastX,lastY;
    int pointer=-1;

    static void show(Main a,Bitmap source,Consumer<Bitmap> accept){
        Sheet dialog=new Sheet(a,a.tr("Фото профиля"));
        PhotoCrop crop=new PhotoCrop(a,source);
        dialog.explain(a.tr("Передвиньте фото и измените масштаб двумя пальцами или кнопками."));
        dialog.add(crop);
        LinearLayout tools=a.box(true);
        TextView minus=a.button("−",false,()->crop.zoomBy(.8f));
        TextView plus=a.button("+",false,()->crop.zoomBy(1.25f));
        minus.setContentDescription(a.tr("Уменьшить"));plus.setContentDescription(a.tr("Увеличить"));
        minus.setTextSize(20);plus.setTextSize(20);
        tools.addView(minus,a.dp(50),a.dp(48));a.gap(tools,8);
        a.fill(tools,a.button(a.tr("Сбросить"),false,crop::reset));a.gap(tools,8);
        tools.addView(plus,a.dp(50),a.dp(48));dialog.add(tools);
        LinearLayout buttons=a.box(true);
        a.fill(buttons,a.button(a.tr("Отмена"),false,dialog.dialog::dismiss));a.gap(buttons,8);
        a.fill(buttons,a.button(a.tr("Применить"),true,()->{
            Bitmap result=crop.result();
            dialog.dialog.dismiss();accept.accept(result);
        }));
        dialog.body.addView(buttons);dialog.show();
    }

    PhotoCrop(Main a,Bitmap image){
        super(a);source=image;accent=a.accent;reset();
        setContentDescription(a.tr("Круглый предпросмотр фотографии"));
        pinch=new ScaleGestureDetector(a,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){
                float old=side();
                zoom=Math.max(1,Math.min(5,zoom*d.getScaleFactor()));
                float scale=(old-side())/getWidth();
                cx+=(d.getFocusX()-getWidth()/2f)*scale;
                cy+=(d.getFocusY()-getHeight()/2f)*scale;
                constrain();return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
    }
    void reset(){zoom=1;cx=source.getWidth()/2f;cy=source.getHeight()/2f;invalidate();}
    float side(){return Math.min(source.getWidth(),source.getHeight())/zoom;}
    void zoomBy(float k){zoom=Math.max(1,Math.min(5,zoom*k));constrain();}
    void constrain(){
        float r=side()/2;
        cx=Math.max(r,Math.min(source.getWidth()-r,cx));
        cy=Math.max(r,Math.min(source.getHeight()-r,cy));
        invalidate();
    }
    @Override protected void onMeasure(int w,int h){
        int size=MeasureSpec.getSize(w);setMeasuredDimension(size,size);
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        mask.reset();mask.addCircle(w/2f,h/2f,w/2f,Path.Direction.CW);
    }
    void drawPhoto(Canvas canvas,int size){
        float factor=size/side();
        matrix.setScale(factor,factor);
        matrix.postTranslate(size/2f-cx*factor,size/2f-cy*factor);
        canvas.drawColor(Color.BLACK);
        canvas.drawBitmap(source,matrix,paint);
    }
    @Override protected void onDraw(Canvas canvas){
        canvas.save();canvas.clipPath(mask);drawPhoto(canvas,getWidth());canvas.restore();
        float radius=getWidth()/2f;
        paint.setStyle(Paint.Style.STROKE);paint.setColor(accent);
        float stroke=getResources().getDisplayMetrics().density*1.5f;
        paint.setStrokeWidth(stroke);canvas.drawCircle(radius,radius,radius-stroke/2,paint);
    }
    Bitmap result(){
        int size=Math.min(512,Math.max(1,Math.round(side())));
        Bitmap photo=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        drawPhoto(new Canvas(photo),size);return photo;
    }
    void startDrag(MotionEvent event,int i){
        pointer=event.getPointerId(i);lastX=event.getX(i);lastY=event.getY(i);
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        pinch.onTouchEvent(event);
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);startDrag(event,0);break;
            case MotionEvent.ACTION_POINTER_UP:
                startDrag(event,event.getActionIndex()==0?1:0);break;
            case MotionEvent.ACTION_MOVE:
                int i=event.findPointerIndex(pointer);
                if(i>=0&&event.getPointerCount()==1){
                    float ratio=side()/getWidth();
                    cx+=(lastX-event.getX(i))*ratio;cy+=(lastY-event.getY(i))*ratio;
                    startDrag(event,i);constrain();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                pointer=-1;getParent().requestDisallowInterceptTouchEvent(false);break;
        }
        return true;
    }
}
