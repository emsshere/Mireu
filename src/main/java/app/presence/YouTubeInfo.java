package app.presence;

import android.os.*;
import java.util.concurrent.*;
import java.io.*;
import java.net.*;
import org.json.JSONObject;

// Resolve public channel details by video ID only. No account, title or search strings.
final class YouTubeInfo {
    private static final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService executor=Executors.newFixedThreadPool(5);
    private static Future<?> task;
    private static String current="";
    private static int generation;
    static String creator="",channel="";
    static void clear(){
        generation++;
        if(task!=null)task.cancel(true);
        task=null;current=creator=channel="";
    }
    static void resolve(String id,String expected){
        if(!id.matches("[A-Za-z0-9_-]{11}")){clear();return;}
        String key=id+"\n"+expected;
        if(current.equals(key))return;
        clear();current=key;
        int ticket=generation;
        task=lookup(id,(name,by,link)->{
            if(ticket!=generation || !Listener.enabled || !Policy.youtube || !expected.equalsIgnoreCase(name))return;
            creator=by;channel=link;Listener.wake();
        });
    }
    interface Answer {void done(String name,String by,String link);}
    static Future<?> lookup(String id,Answer answer){
        return executor.submit(()->{
            HttpURLConnection conn=null;
            try{
                URL url=new URL("https://www.youtube.com/oembed?format=json&url=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3D"+id);
                conn=(HttpURLConnection)url.openConnection();
                conn.setConnectTimeout(3500);conn.setReadTimeout(3500);
                conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
                if(conn.getResponseCode()!=200)throw new IOException();
                ByteArrayOutputStream body=new ByteArrayOutputStream();
                try(InputStream in=conn.getInputStream()){
                    byte[] buf=new byte[2048];
                    for(int n;(n=in.read(buf))!=-1;){
                        if(body.size()+n>32768 || Thread.currentThread().isInterrupted())throw new IOException();
                        body.write(buf,0,n);
                    }
                }
                JSONObject json=new JSONObject(body.toString("UTF-8"));
                String name=Policy.clean(json.optString("title"));
                String by=Policy.clean(json.optString("author_name"));
                String link=YouTube.channel(json.optString("author_url"));
                ui.post(()->answer.done(name,by,link));
            }catch(Exception ignored){ui.post(()->answer.done("","",""));}
            finally{if(conn!=null)conn.disconnect();}
        });
    }
}
