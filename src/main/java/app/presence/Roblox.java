package app.presence;

import android.os.*;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.regex.*;
import java.util.concurrent.*;
import org.json.*;
import java.net.*;
import java.io.*;

final class Roblox {
    static final String MOBILE="On mobile";
    private static long homeAt=-1;
    static boolean homeVisible(long now){return homeAt>=0 && now>=homeAt && now-homeAt<1500;}
    static final String PKG="com.roblox.client";
    private static final Pattern PUBLIC=Pattern.compile("(?i)^(?:https://(?:www[.])?roblox[.]com/games/)?([1-9][0-9]{0,17})(?:/[a-z0-9_-]*)?/?$");
    static String place(String raw){
        Matcher m=PUBLIC.matcher(raw.trim());
        return m.matches()?m.group(1):"";
    }
    static String link(String id){
        return !id.isEmpty() && place(id).equals(id)?"https://www.roblox.com/games/"+id:"";
    }
    static String diagnostic="No Roblox screen sampled yet";
    static String id="",name="",kind="",image="";
    private static String candidate="",expected="",lookupUniverse="",root="";
    private static long expires;
    private static String session="";
    private static long started;
    // A teleport can change the place without changing the experience.
    static long sessionStart(String universe,String place,long foreground,long seconds){
        String key=!universe.isEmpty()?"u/"+universe:place.isEmpty()?"":"p/"+place;
        if(!key.equals(session) || started<=0){
            started=started==0 && key.isEmpty()?foreground:seconds;
            session=key;
        }
        return started;
    }
    static boolean signal(String place,String universe,long now){
        if(place==null || universe==null)return false;
        if(!("0".equals(place) && "0".equals(universe)) &&
           (!place.matches("[1-9][0-9]{0,17}") || !universe.matches("[1-9][0-9]{0,17}"))) return false;
        if(("0".equals(place) || now>=expires) && session.startsWith("u/")){
            session="";started=-1;
        }
        candidate="0".equals(place)?"":place;
        expected=candidate.isEmpty()?"":universe;
        expires=now+35000;
        return true;
    }
    // Only reuse the clock after the reader confirms an uninterrupted session.
    static boolean confirmed(String place,String universe,long now,boolean continuous){
        if(!continuous && !candidate.isEmpty())stop();
        if(continuous && !candidate.isEmpty() && expected.equals(universe))expires=now+35000;
        return signal(place,universe,now);
    }
    static String pending(long now){return now<expires?candidate:"";}
    static String destination(){return link(lookupUniverse.isEmpty()?id:root);}
    private static boolean inside;
    private static int version;
    private static Future<?> job;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    static void stop(){
        homeAt=-1;version++;
        if(job!=null)job.cancel(true);
        session="";started=0;
        candidate=expected=lookupUniverse=root="";expires=0;
        job=null;inside=false;id=name=kind=image="";
    }
    static void leave(){if(inside)stop();}
    private static class Scan {
        int count;
        boolean home,chat,more;
        void navigation(String key){
            switch(key){
                case "home":case "hometab":case "tabhome":case "navigationhome":home=true;break;
                case "chat":case "chattab":case "tabchat":case "navigationchat":chat=true;break;
                case "more":case "moretab":case "tabmore":case "navigationmore":more=true;break;
            }
        }
        String place="",title="",mode="";
        void visit(AccessibilityNodeInfo node,int depth){
            if(node==null || depth>16 || count>=180 || !PKG.contentEquals(String.valueOf(node.getPackageName())))return;
            count++;
            if(node.isPassword() || node.isEditable())return;
            String field=node.getViewIdResourceName();
            if(node.isVisibleToUser()){
                if(field!=null)navigation(field.substring(field.lastIndexOf('/')+1).replace("_","").toLowerCase(java.util.Locale.ROOT));
                if(node.isClickable() || node.isSelected()){
                    CharSequence desc=node.getContentDescription();
                    if(desc!=null && desc.length()<30)navigation(desc.toString().toLowerCase(java.util.Locale.ROOT).replaceFirst(",.*",""));
                    CharSequence text=node.getText();
                    if(text!=null && text.length()<10)navigation(text.toString().toLowerCase(java.util.Locale.ROOT));
                }
            }
            if(field!=null && field.startsWith(PKG+":id/") && node.isVisibleToUser()){
                field=field.substring(field.lastIndexOf('/')+1).replace("_","").toLowerCase(java.util.Locale.ROOT);
                switch(field){
                    case "currentplaceid":case "activeplaceid":case "ingameplaceid":
                        place=Roblox.place(String.valueOf(node.getText()));break;
                    case "currentexperiencename":case "ingamegametitle":
                        if(node.getText()!=null)title=Policy.clean(node.getText().toString());break;
                    case "currentgamemode":case "ingamegamemode":
                        if(node.getText()!=null)mode=Policy.clean(node.getText().toString());break;
                }
            }
            for(int i=0;i<Math.min(50,node.getChildCount()) && count<180;i++){
                AccessibilityNodeInfo child=node.getChild(i);
                if(child!=null)try{visit(child,depth+1);}finally{child.recycle();}
            }
        }
    }
    static long sample(Handler main,long foreground){
        inside=true;
        Scan s=new Scan();
        try{
            AccessibilityNodeInfo root=MihonReader.gameRoot();
            if(root!=null)try{s.visit(root,0);}finally{root.recycle();}
        }catch(RuntimeException ignored){s=new Scan();}
        if(s.count>0 || !diagnostic.startsWith("Last Roblox scan"))diagnostic="Last Roblox scan • "+s.count+" nodes • ID "+(!s.place.isEmpty()?"yes":"no")+" • title "+(!s.title.isEmpty()?"yes":"no")+" • mode "+(!s.mode.isEmpty()?"yes":"no");
        // Only a complete, visible navigation bar is positive evidence of the shell.
        // An empty tree (including an app switch) never proves that a game ended.
        homeAt=s.home && s.chat && s.more && s.place.isEmpty() && s.title.isEmpty()?SystemClock.elapsedRealtime():-1;
        if(PhoneDetection.browsing && s.place.isEmpty()){
            s.place=s.title=s.mode="";
        }
        String next=s.place;
        String signal=pending(SystemClock.elapsedRealtime());
        String universe="";
        if(next.isEmpty() && !signal.isEmpty()){
            next=signal;universe=expected;
            diagnostic="Shizuku • "+(root.isEmpty()?"Checking public game IDs":"Experience verified");
        }
        kind=s.mode;
        if(!id.equals(next) || !lookupUniverse.equals(universe)){
            version++;
            if(job!=null)job.cancel(true);
            id=next;lookupUniverse=universe;root=image=name="";
            if(!next.isEmpty()){
                int ticket=version;
                String target=next,check=universe;
                job=worker.submit(()->lookup(target,check,ticket,main));
            }
        }
        if(!s.title.isEmpty())name=s.title;
        else if(id.isEmpty())name="";
        return sessionStart(universe,next,foreground,System.currentTimeMillis()/1000);
    }
    private static JSONObject get(String address)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(4500);c.setReadTimeout(4500);c.setInstanceFollowRedirects(false);
        try(InputStream in=c.getInputStream()){
            ByteArrayOutputStream body=new ByteArrayOutputStream();
            byte[] buf=new byte[4096];
            for(int n;(n=in.read(buf))!=-1;){
                if(body.size()+n>100000 || Thread.currentThread().isInterrupted())throw new IOException();
                body.write(buf,0,n);
            }
            return new JSONObject(body.toString("UTF-8"));
        }finally{c.disconnect();}
    }
    private static void lookup(String place,String check,int ticket,Handler main){
        try{
            long universe=get("https://apis.roblox.com/universes/v1/places/"+place+"/universe").getLong("universeId");
            if(universe<=0 || (!check.isEmpty() && !Long.toString(universe).equals(check)))return;
            JSONObject game=get("https://games.roblox.com/v1/games?universeIds="+universe).getJSONArray("data").getJSONObject(0);
            if(game.getLong("id")!=universe)return;
            String start=game.optString("rootPlaceId","");
            if(!check.isEmpty() && link(start).isEmpty())return;
            String title=Policy.clean(game.getString("name"));
            if(!title.isEmpty())main.post(()->{if(ticket==version){name=title;root=start;Listener.wake();}});
            JSONObject art=get("https://thumbnails.roblox.com/v1/games/icons?universeIds="+universe+"&size=420x420&format=Png&isCircular=false").getJSONArray("data").getJSONObject(0);
            String url=art.getString("imageUrl");
            if(art.getLong("targetId")==universe && url.matches("https://[a-z0-9-]+[.]rbxcdn[.]com/[A-Za-z0-9_./-]+"))
                main.post(()->{if(ticket==version){image=url;Listener.wake();}});
        }catch(Exception unavailable){
            main.post(()->{if(ticket==version && root.isEmpty())diagnostic="Metadata unavailable • retry by rejoining";});
        }
    }
}
