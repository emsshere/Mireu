package app.presence;

import android.os.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

// All mutable state belongs to the main looper. No persistent viewing history.
final class AutoVideo {
    private static final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService pool=Executors.newFixedThreadPool(2);
    private static final LinkedHashMap<String,String[]> cache=new LinkedHashMap<>(32,.75f,true);
    private static int generation;
    private static Future<?> task;
    private static final List<Future<?>> checks=new ArrayList<>();
    private static int failures;
    private static List<String> retryIds;
    private static void cancelChecks(){
        for(Future<?> check:checks)check.cancel(true);
        checks.clear();
    }
    private static String key="";
    static String id="",channel="",status="";
    private static long retry,backoff;
    private static String lastFailure="";
    static boolean resolving(){return !key.isEmpty() && id.isEmpty() && (task!=null || !checks.isEmpty());}
    static String message(){
        long left=retry-SystemClock.elapsedRealtime();
        return retry!=Long.MAX_VALUE && left>0?status+" • retry in "+((left+999)/1000)+"s":status;
    }
    private static String apiKey="";
    static boolean usesApi(){return !apiKey.isEmpty();}
    static void configure(String value){
        cancel();apiKey=value;backoff=0;failures=0;Listener.wake();
    }
    static void cancel(){
        generation++;cancelChecks();
        if(task!=null)task.cancel(true);
        task=null;retryIds=null;key=id=channel=status="";retry=0;
    }
    static void clear(){cancel();cache.clear();}
    static void match(String title,String by,long ms){
        String k=YouTube.linkKey(title,by)+"\n"+ms;
        long now=SystemClock.elapsedRealtime();
        if(k.equals(key) && now<retry)return;
        List<String> candidates=k.equals(key)?retryIds:null;
        cancel();key=k;retry=Long.MAX_VALUE;
        String[] hit=cache.get(k);
        if(hit!=null){id=hit[0];channel=hit[1];status="Verified session cache";return;}
        if(now<backoff){retry=backoff;status=lastFailure;return;}
        int ticket=generation;
        String api=apiKey;
        status="Matching video…";
        if(candidates!=null){
            verify(ticket,title,by,candidates);
            return;
        }
        task=pool.submit(()->{
            try{
                if(Thread.currentThread().isInterrupted())return;
                List<String> ids=search(title,by,ms,api);
                ui.post(()->verify(ticket,title,by,ids));
            }catch(Exception e){
                ui.post(()->{
                    if(!active(ticket))return;
                    task=null;
                    boolean temporary=!(e instanceof Problem) || e.getMessage().contains("HTTP 5");
                    backoff=SystemClock.elapsedRealtime()+(temporary?retryDelay():60000L);
                    retry=backoff;
                    status=e instanceof Problem?e.getMessage():e instanceof SocketTimeoutException?"Search timed out":
                        e instanceof UnknownHostException?"Search host unreachable":"Lookup failed • "+e.getClass().getSimpleName();
                    lastFailure=status;Listener.wake();
                });
            }
        });
    }
    private static boolean active(int ticket){
        return ticket==generation && Policy.youtube && Listener.enabled;
    }
    private static long retryDelay(){
        return Math.min(60000L,3000L << Math.min(5,failures++));
    }
    // Callbacks run on the main looper. Commit only a unique verified result
    // from the active video, regardless of response order.
    private static void verify(int ticket,String title,String by,List<String> ids){
        if(!active(ticket))return;
        task=null;
        if(ids.isEmpty()){
            status="No matching search results";retry=SystemClock.elapsedRealtime()+300000;
            Listener.wake();return;
        }
        VideoCandidates.Batch batch=new VideoCandidates.Batch(title,by,ids.size());
        for(String candidate:ids){
            checks.add(YouTubeInfo.lookup(candidate,(name,creator,url)->{
                if(!active(ticket) || !batch.accept(candidate,name,creator,url))return;
                checks.clear();
                if(batch.ambiguous){
                    status="Multiple matches • share the video to Mireu";
                }else if(batch.unavailable){
                    retryIds=ids;status="Verification unavailable";retry=SystemClock.elapsedRealtime()+retryDelay();
                }else if(batch.id.isEmpty()){
                    status="No verified match • "+ids.size()+" checked";retry=SystemClock.elapsedRealtime()+300000;
                }else{
                    failures=0;backoff=0;
                    id=batch.id;channel=batch.channel;status="Matched automatically";
                    if(cache.size()>=24)cache.remove(cache.keySet().iterator().next());
                    cache.put(key,new String[]{id,channel});
                }
                Listener.wake();
            }));
        }
    }
    private static final class Problem extends IOException {
        Problem(String reason){super(reason);}
    }
    private static List<String> search(String title,String by,long ms,String api)throws Exception{
        String q=URLEncoder.encode(title+" "+by,"UTF-8");
        boolean official=!api.isEmpty();
        URL url=new URL(official?"https://youtube.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=5&fields=items(id(videoId))&q="+q:
            "https://www.youtube.com/results?hl=en&search_query="+q);
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        c.setConnectTimeout(6000);c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setRequestProperty("Accept-Language","en");
        c.setRequestProperty("User-Agent","Mireu/0.12.13");
        if(official)c.setRequestProperty("X-Goog-Api-Key",api);
        try{
            int code=c.getResponseCode();
            if(code>=300 && code<400){
                String target=c.getHeaderField("Location");
                if(target!=null && target.contains("consent."))throw new Problem("YouTube consent required");
                throw new Problem("Search redirected • HTTP "+code);
            }
            if(code!=200)throw new Problem((official?"Data API":"YouTube search")+" • HTTP "+code);
            StringBuilder page=new StringBuilder();
            boolean capped=false;
            try(Reader in=new InputStreamReader(c.getInputStream(),"UTF-8")){
                char[] buf=new char[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    page.append(buf,0,n);
                    if(page.length()>4194304){capped=true;break;}
                }
            }
            String body=page.toString();
            if(official)return VideoCandidates.apiIds(body);
            if(!VideoCandidates.hasResults(body)){
                if(body.contains("consent.youtube.com") || body.contains("consent.google.com"))
                    throw new Problem("YouTube consent required");
                throw new Problem(capped?"Large page • no results found":"No video results on search page");
            }
            return VideoCandidates.find(body,ms,title,by);
        }finally{c.disconnect();}
    }
}
