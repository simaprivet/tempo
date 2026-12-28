package io.simaprivet.planner;
import android.graphics.*;
import android.graphics.drawable.Drawable;

final class Glyph extends Drawable{
    final Path path;final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    Glyph(String data,int color){
        path=PathParser.createPathFromPathData(data);
        brush.setColor(color);brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(1.7f);
        brush.setStrokeCap(Paint.Cap.ROUND);brush.setStrokeJoin(Paint.Join.ROUND);
    }
    public void draw(Canvas c){c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);c.drawPath(path,brush);c.restore();}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    public void setAlpha(int a){brush.setAlpha(a);}
    public void setColorFilter(ColorFilter f){brush.setColorFilter(f);}
}
