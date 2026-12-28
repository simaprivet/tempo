package io.simaprivet.planner;
import android.graphics.Path;
import java.util.Scanner;
import java.util.Locale;

// Only the absolute drawing commands used by the bundled leaf and tab icons.
final class PathParser {
    static Path createPathFromPathData(String data){
        float x=0,y=0,cx=0,cy=0;
        Path p=new Path();
        try(Scanner s=new Scanner(data.replaceAll("([A-Z])"," $1 ")).useLocale(Locale.US)){
            while(s.hasNext()){
                switch(s.next()){
                    case "M": p.moveTo(x=s.nextFloat(),y=s.nextFloat());break;
                    case "L": p.lineTo(x=s.nextFloat(),y=s.nextFloat());break;
                    case "V": p.lineTo(x,y=s.nextFloat());break;
                    case "H": p.lineTo(x=s.nextFloat(),y);break;
                    case "Q": p.quadTo(cx=s.nextFloat(),cy=s.nextFloat(),x=s.nextFloat(),y=s.nextFloat());break;
                    case "T": p.quadTo(cx=2*x-cx,cy=2*y-cy,x=s.nextFloat(),y=s.nextFloat());break;
                    case "A": p.addCircle(12,7,4,Path.Direction.CW);for(int i=0;i<7;i++)s.next();break;
                    case "Z":p.close();break;
                    default:throw new IllegalArgumentException();
                }
            }
        }
        return p;
    }
}
