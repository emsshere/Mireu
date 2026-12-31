package app.presence;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.*;

// A reader window change may clear Discord, but should not cancel a book lookup.
final class MangaCover {
    private static final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService pool=Executors.newFixedThreadPool(2);
    private static Future<?> task;
    private static int generation;
    private static String current="",image="",sent="";
    static String author="",status="",delivery="",page="";
    static Bitmap preview;
    private static boolean filtering;
    private static String rating="";
    static String ratingFor(String name){
        return filtering && !name.isEmpty() && name.equals(current)?rating:"";
    }
    private static long retry;
    private static int failures;
    private static long attempted;
    private static boolean onChapters;
    static void leaveChapters(){onChapters=false;}
    private static boolean reverse;
    static boolean otherSide(String key){
        return key.matches("thegirlfromtheotherside(siuilarun)?|totsukuninoshoujo|totsukuninoshojo|とつくにの少女");
    }
    private static final class Saved {
        final String url=image,by=author,link=page,classification=rating;
        final Bitmap bitmap=preview;
    }
    private static final android.util.LruCache<String,Saved> cache=new android.util.LruCache<>(6);
    static void clear(){
        cache.evictAll();
        resetCurrent();
    }
    private static void resetCurrent(){
        generation++;
        if(task!=null)task.cancel(true);
        task=null;preview=null;retry=0;failures=0;reverse=false;
        rating="";current=image=sent=author=status=delivery=page="";
    }
    static void sending(String link){
        sent=link;
        delivery=link.isEmpty()?"":"Sending cover to Discord…";
    }
    static void ack(boolean ok){
        if(!sent.isEmpty() && sent.equals(image))
            delivery=ok?"Last cover URL accepted by Discord":"Last update with cover failed";
    }
    static String get(String name,boolean filter,boolean detail){
        if(filtering!=filter){clear();filtering=filter;}
        if(!name.equals(current)){
            resetCurrent();
            current=name;
            Saved book=cache.get(name);
            if(book!=null && (!filter || "general".equals(book.classification))){
                image=book.url;author=book.by;page=book.link;rating=book.classification;preview=book.bitmap;
                status="Cover restored from this session";retry=Long.MAX_VALUE;
            }
        }
        long now=SystemClock.elapsedRealtime();
        boolean reopen=Policy.retryChapterCover(detail && !onChapters,preview==null && retry!=Long.MAX_VALUE,
            task!=null,now-attempted);
        onChapters=detail;
        if(now>=retry || reopen)load(name,"");
        return image;
    }
    static void alternate(){
        if(!current.isEmpty() && task==null)load(current,image);
    }
    private static void load(String name,String skip){
        if(!name.equals(current))resetCurrent();
        current=name;
        final boolean check=filtering;
        if(check){rating="";delivery="";}
        attempted=SystemClock.elapsedRealtime();
        boolean jikanFirst=reverse;
        reverse=!reverse;
        int ticket=++generation;
        retry=Long.MAX_VALUE;
        status="Looking up cover…";
        task=pool.submit(()->{
            String lookup=Policy.mangaLookup(name);
            String key=SeriesArt.key(lookup);
            boolean girl=otherSide(key),blame=Policy.blameSeries(name);
            int exact=Policy.mangaCatalog(key);
            boolean known=exact!=0 || blame || girl || key.matches("cruel{1,2}erthandead|thegoodstudent|joeunhaksaeng");
            String[] info=check?new String[]{"","",""}:new String[]{"",""};
            int catalog=exact!=0?exact:!known?0:blame?30149:girl?86770:key.startsWith("cruel")?105299:188373;
            if(known)info[0]=RpcProfile.mangaPage(catalog,true);
            Set<String> tried=new HashSet<>();
            tried.add(skip);tried.add("");
            List<String> issues=new ArrayList<>();
            boolean transientError=false;
            List<String> sources=new ArrayList<>();
            if(Policy.publisherCover(key,check,"")){
                sources.add("WEBTOON");sources.add("GlobalComix");
            }
            if(girl && !check)sources.add("Direct");
            sources.add(jikanFirst?"Jikan":"AniList");
            sources.add(jikanFirst?"AniList":"Jikan");
            if(check && key.equals("giegie")){
                sources.add("WEBTOON");sources.add("GlobalComix");
            }
            if(blame || (girl && check))sources.add("Direct");
            if(key.startsWith("cruel") && known)sources.add("Publisher");
            for(String source:sources){
                if(check && "explicit".equals(info[2]))break;
                boolean fetching=false;
                if(Thread.currentThread().isInterrupted())return;
                try{
                    String link;
                    boolean publisher=source.equals("WEBTOON") || source.equals("GlobalComix");
                    if(publisher){
                        if(!Policy.publisherCover(key,check,check?info[2]:""))continue;
                        boolean web=source.equals("WEBTOON");
                        link=web?Policy.GIE_WEB:Policy.GIE_GLOBAL;
                        info[0]=web?"https://www.webtoons.com/en/canvas/giegie/list?title_no=1112203":"https://globalcomix.com/c/giegie";
                        info[1]="YobynnoS";
                    }else if(source.equals("Direct"))link=girl?
                        "https://images.penguinrandomhouse.com/cover/9781626924673":"https://images.penguinrandomhouse.com/cover/9781942993773";
                    else if(source.equals("AniList"))link=Artwork.aniCover(lookup,key,catalog,info);
                    else if(source.equals("Jikan"))link=Artwork.jikan(lookup,info);
                    else if(key.startsWith("cruel"))link="https://d28hgpri8am2if.cloudfront.net/book_images/onix/cvr9781950912414/crueler-than-dead-vol-1-9781950912414_hr.jpg";
                    else continue;
                    if(check && !"general".equals(info[2]))continue;
                    if(known && exact==0 && info[1].isEmpty())info[1]=blame?"Tsutomu Nihei":girl?"Nagabe":key.startsWith("cruel")?"Tsukasa Saimura, Kozo Takahashi":"Han sol LEE";
                    if(!link.startsWith("https://")){
                        issues.add(source+" • no matching cover");
                        continue;
                    }
                    if(!tried.add(link))continue;
                    fetching=true;
                    // A matching catalog can supply a Discord URL before local decoding finishes.
                    // Publish only after rating checks. Never replace a known cover on an alternate attempt until decoded.
                    final String destination=info[0],by=info[1],classification=check?info[2]:"";
                    if(!check && skip.isEmpty() && !source.equals("Direct") && !source.equals("Publisher")){
                        ui.post(()->{
                            if(ticket!=generation || !image.isEmpty())return;
                            image=link;page=destination;author=by;rating=classification;
                            status="Catalog URL ready • loading preview";delivery="Waiting to send";
                            Listener.wake();
                        });
                    }
                    Bitmap bitmap=download(link);
                    String host=new URL(link).getHost();
                    ui.post(()->{
                        if(ticket!=generation)return;
                        if(check)rating=info[2];
                        image=link;page=info[0];author=info[1];preview=bitmap;task=null;
                        status="Decoded cover • "+host;failures=0;
                        cache.put(name,new Saved());
                        if(!sent.equals(image))delivery="Waiting to send";
                        Listener.wake();
                    });
                    return;
                }catch(Exception e){
                    if(e instanceof IOException && (!(e instanceof Artwork.HttpError) || ((Artwork.HttpError)e).code>=500))transientError=true;
                    String why=e instanceof Artwork.HttpError?"HTTP "+((Artwork.HttpError)e).code:
                        e instanceof InvalidCover?e.getMessage():e.getClass().getSimpleName();
                    if(e instanceof SocketTimeoutException)why="timed out";
                    issues.add(source+(fetching?" image":" search")+" • "+why);
                }
            }
            String error=String.join("\n",issues);
            boolean temporary=transientError;
            ui.post(()->{
                if(ticket!=generation)return;
                task=null;
                long delay=Policy.coverBackoff(++failures,temporary);
                String retryNote=" • retry in "+(delay/1000)+"s";
                if(check){
                    rating=info[2];
                    if(!"general".equals(rating)){
                        cache.remove(name);image=sent=page=delivery=author="";preview=null;
                        status=rating.isEmpty()?"Rating unavailable"+retryNote:"Hidden by NSFW filter";
                        if(rating.isEmpty())retry=SystemClock.elapsedRealtime()+delay;
                        Listener.wake();return;
                    }
                }
                if(page.isEmpty())page=info[0];
                if(!info[1].isEmpty())author=info[1];
                // A provisional URL can exist even though neither catalog image decoded.
                // Keep it for Discord but retry with the other provider first.
                if(preview==null)retry=SystemClock.elapsedRealtime()+delay;
                status=preview!=null?"No alternate cover • keeping previous image":
                    (!image.isEmpty()?"Catalog URL available • preview unavailable":
                    error.isEmpty()?"No matching cover":error)+retryNote;
                Listener.wake();
            });
        });
    }
    private static class InvalidCover extends IOException {
        InvalidCover(String why){super(why);}
    }
    private static Bitmap download(String link)throws Exception{
        return download(new URL(link),0);
    }
    private static Bitmap download(URL u,int redirects)throws Exception{
        if(!"https".equals(u.getProtocol()) || u.getUserInfo()!=null || (u.getPort()!=-1 && u.getPort()!=443))
            throw new InvalidCover("Unexpected image URL");
        if(!u.toString().equals(Policy.GIE_WEB) && !u.toString().equals(Policy.GIE_GLOBAL)
                && !u.getHost().matches("images[.]penguinrandomhouse[.]com|s4?[.]anilist[.]co|cdn[.]myanimelist[.]net|d28hgpri8am2if[.]cloudfront[.]net"))
            throw new InvalidCover("Unexpected image host");
        HttpURLConnection c=(HttpURLConnection)u.openConnection();
        c.setConnectTimeout(4000);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept","image/jpeg,image/png,image/webp");
        try{
            int code=c.getResponseCode();
            if(code>=301 && code<=308 && code!=304 && redirects<2 && c.getHeaderField("Location")!=null){
                URL next=new URL(u,c.getHeaderField("Location"));
                c.disconnect();
                return download(next,redirects+1);
            }
            if(code!=200)throw new InvalidCover("Image HTTP "+code);
            byte[] data;
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if(out.size()+n>4194304)throw new InvalidCover("Image too large");
                    out.write(buf,0,n);
                }
                data=out.toByteArray();
            }
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(data,0,data.length,opts);
            int edge=Math.max(opts.outWidth,opts.outHeight);
            if(Math.min(opts.outWidth,opts.outHeight)<32 || edge>10000)throw new InvalidCover("Invalid image dimensions");
            opts.inJustDecodeBounds=false;opts.inSampleSize=1;
            while(edge/opts.inSampleSize>384)opts.inSampleSize*=2;
            Bitmap result=BitmapFactory.decodeByteArray(data,0,data.length,opts);
            if(result==null)throw new InvalidCover("Image decode failed");
            return result;
        }finally{c.disconnect();}
    }
}
