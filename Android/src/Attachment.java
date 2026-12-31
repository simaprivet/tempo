package io.simaprivet.planner;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.util.*;

public final class Attachment extends ContentProvider {
    static Uri uri(File dir,int index,String name){
        return Uri.parse("content://io.simaprivet.planner.files").buildUpon()
            .appendPath(dir.getName()).appendPath(""+index).appendPath(name).build();
    }
    File file(Uri u){
        List<String> p=u.getPathSegments();
        if(p.size()!=3||!p.get(0).matches("restore-[a-f0-9-]{36}")||!p.get(1).matches("[0-9]+"))
            throw new IllegalArgumentException();
        return new File(new File(getContext().getFilesDir(),p.get(0)),p.get(1));
    }
    public boolean onCreate(){return true;}
    public String getType(Uri u){
        String name=u.getLastPathSegment();
        String type=MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT));
        return type==null?"application/octet-stream":type;
    }
    public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri u,String[] p,String w,String[] args,String order){
        MatrixCursor c=new MatrixCursor(p==null?new String[]{"_display_name","_size"}:p);
        MatrixCursor.RowBuilder row=c.newRow();
        for(String key:c.getColumnNames()){
            if(key.equals("_display_name"))row.add(u.getLastPathSegment());
            else if(key.equals("_size"))row.add(file(u).length());
            else row.add(null);
        }
        return c;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
