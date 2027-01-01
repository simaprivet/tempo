package io.simaprivet.planner;

import java.time.*;
import java.util.*;
import java.io.*;
import java.util.zip.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import org.json.*;

public class ChatFileTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        String path="/data/local/tmp/tempo710-";
        String sample="Reading 18:00 · Чтение";
        check(ChatFile.plain(sample.getBytes("UTF-8")).equals(sample));
        try{ChatFile.read(new ByteArrayInputStream(new byte[64]),32);throw new AssertionError();}catch(ChatFile.Limit expected){}
        for(String bad:new String[]{"0","4","1,1","2,-1","a","1,2,3,4,5"}){
            try{ChatFile.selection(bad,3);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
        check(Arrays.equals(ChatFile.selection("3, 1",3),new int[]{3,1}));
        File doc=new File(path+"plan.docx");
        try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(doc))){
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write(("<w:document xmlns:w=\"urn:word\"><w:body><w:p><w:r><w:t>"+sample+"</w:t></w:r></w:p></w:body></w:document>").getBytes("UTF-8"));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("word/comments.xml"));zip.write("PRIVATE".getBytes());zip.closeEntry();
        }
        check(ChatFile.docx(doc).equals(sample));
        LocalDate d=LocalDate.now();
        JSONObject request=Qwen.request("plan",d,d,Collections.emptyList(),Collections.emptyList(),0,false);
        ChatFile file=new ChatFile("PRIVATE");file.text=ChatFile.docx(doc);file.attach(request);
        check(!request.toString().contains("PRIVATE")&&request.toString().contains(sample));
        File pdf=new File(path+"plan.pdf");
        Paint paint=new Paint();paint.setColor(Color.BLACK);
        PdfDocument document=new PdfDocument();
        try(FileOutputStream stream=new FileOutputStream(pdf)){
            for(int i=1;i<=3;i++){
                PdfDocument.Page p=document.startPage(new PdfDocument.PageInfo.Builder(360,480,i).create());
                for(int j=0;j<i;j++)p.getCanvas().drawRect(24,40+j*50,320,65+j*50,paint);document.finishPage(p);
            }
            document.writeTo(stream);
        }finally{document.close();}
        ChatFile pages=new ChatFile("PRIVATE");
        pages.pdf(pdf,new int[]{3,1});
        check(pages.pages==3&&pages.images.size()==2&&pages.numbers.equals(Arrays.asList(3,1)));
        try(FileOutputStream s=new FileOutputStream(path+"photo.jpg")){s.write(pages.images.get(0));}
        request=Qwen.request("plan",d,d,Collections.emptyList(),Collections.emptyList(),0,false);
        pages.attach(request);
        JSONArray content=request.getJSONArray("messages").getJSONObject(1).getJSONArray("content");
        check(content.length()==3&&content.getJSONObject(1).getJSONObject("image_url").getString("url").startsWith("data:image/jpeg;base64,"));
        check(!request.toString().contains("PRIVATE"));
        System.out.println("Chat files OK");
    }
}
