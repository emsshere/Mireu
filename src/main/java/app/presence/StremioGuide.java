package app.presence;

import android.os.SystemClock;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

// Only the show ID goes to TVmaze. Match names locally, retaining one series in memory.
final class StremioGuide {
    private static int show;
    private static StremioEpisode.Index index;
    private static Future<?> task;
    private static long retry;
    private static int generation;
    static void clear(){
        generation++;
        if(task!=null)task.cancel(true);
        task=null;show=0;index=null;retry=0;
    }
    static String resolve(int id,String name,ExecutorService worker,android.os.Handler main){
        if(id<=0 || name.isEmpty() || Policy.episode(name)!=null)return name;
        if(show!=id){clear();show=id;}
        if(index!=null)return index.resolve(name);
        if(task==null && SystemClock.elapsedRealtime()>=retry){
            int ticket=++generation;
            task=worker.submit(()->{
                try{
                    StremioEpisode.Index result=fetch(id);
                    main.post(()->{
                        if(ticket!=generation)return;
                        index=result;task=null;Listener.wake();
                    });
                }catch(Exception ignored){
                    main.post(()->{
                        if(ticket!=generation)return;
                        task=null;retry=SystemClock.elapsedRealtime()+60000;
                    });
                }
            });
        }
        return name;
    }
    private static StremioEpisode.Index fetch(int id)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.tvmaze.com/shows/"+id+"/episodes").openConnection();
        c.setRequestProperty("User-Agent","Mireu/0.9.3");
        c.setConnectTimeout(5000);c.setReadTimeout(8000);c.setInstanceFollowRedirects(false);
        try{
            if(c.getResponseCode()!=200)throw new IOException();
            try(JsonReader in=new JsonReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
                StremioEpisode.Index result=new StremioEpisode.Index();
                in.beginArray();
                int count=0;
                while(in.hasNext()){
                    if(Thread.currentThread().isInterrupted() || ++count>20000)throw new InterruptedIOException();
                    String name="";int season=-1,number=-1;
                    in.beginObject();
                    while(in.hasNext()){
                        String field=in.nextName();
                        if(in.peek()==JsonToken.NULL){in.skipValue();continue;}
                        switch(field){
                            case "name":name=in.nextString();break;
                            case "season":season=in.nextInt();break;
                            case "number":number=in.nextInt();break;
                            default:in.skipValue();
                        }
                    }
                    in.endObject();
                    result.add(name,season,number);
                }
                in.endArray();
                return result;
            }
        }finally{c.disconnect();}
    }
}
