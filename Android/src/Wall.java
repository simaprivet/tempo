package io.simaprivet.planner;
import android.content.*;
import android.graphics.*;
import android.view.*;

final class Wall extends View{
    final boolean light;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path hill=PathParser.createPathFromPathData("M0 390Q130 290 225 472T400 522V720H0Z");
    final Path branch=PathParser.createPathFromPathData("M415 20Q330 110 259 340");
    final Path leaves=PathParser.createPathFromPathData("M361 89Q346 20 267 36Q295 96 361 89M331 140Q332 70 220 79Q244 149 331 140M318 171Q343 97 424 114Q391 176 318 171M294 226Q278 140 171 170Q216 245 294 226M277 277Q304 198 411 199Q387 274 277 277");
    Wall(Context c,boolean light){super(c);this.light=light;}
    protected void onDraw(Canvas c){
        c.drawColor(light?0xffefe6d4:0xff291f19);
        c.scale(getWidth()/390f,getHeight()/710f);
        p.setColor(light?0xffc39976:0xff754b32);c.drawCircle(374,228,141,p);
        p.setColor(light?0xff9ca68a:0xff474d39);c.drawPath(hill,p);
        p.setColor(light?0xffbf9672:0xff71513d);c.drawCircle(16,657,136,p);
        p.setColor(light?0xff798666:0xff646e51);c.drawPath(leaves,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawPath(branch,p);p.setStyle(Paint.Style.FILL);
    }
}
