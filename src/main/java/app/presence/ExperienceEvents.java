package app.presence;

import java.net.URLDecoder;
import java.util.regex.*;

// No raw text retained. Pair public IDs only within the same short join window.
final class ExperienceEvents {
    private static final Pattern EXIT=Pattern.compile("(?i)\\b(?:leaveGame|leaving game|game disconnected|onGameLeave|game left|onGameLeft|onGameDisconnected|leaveGameComplete|returned to home|returning to app shell|game shutdown complete|leaveUGCGame|onLeaveGame|onGameLeaveComplete|leaveGameInternal|leaveGameCompleted|leaveGameFinished|gameLeaveComplete|onGameExited|exitGameComplete|destroyGameView|returnToLuaApp|returnToAppShell|leavingGame|gameDisconnected|gameShutdownComplete|left game|game exited|leaving experience|experience ended)\\b");
    private static final Pattern JOIN=Pattern.compile("(?i)\\b(?:joinGame|joining game|joining place|joinUGCGame|game joined|onGameJoined|onGameStarted|startGame|joinGameInstance)\\b");
    private static final Pattern ZERO=Pattern.compile("(?i)\\bplace[_ ]?id[\"\\s:=']+0\\b.*\\buniverse[_ ]?id[\"\\s:=']+0\\b");
    private static final Pattern ID=Pattern.compile("(?i)\\b(place[_ ]?id|universe[_ ]?id)[\"\\s:=']+([1-9][0-9]{0,17})\\b");
    private static final Pattern URL=Pattern.compile("(?i)\\broblox\\.com/games/([1-9][0-9]{0,17})\\b");
    String place="",universe="";
    boolean browsing;
    private String p="",u="";
    private long pt,ut;
    private double cursor;
    private long checked;
    long generation;
    static final long RETURN_WINDOW=300000;
    String since(long now){
        long from=checked>0 && now>=checked && now-checked<=RETURN_WINDOW ?
            checked-1000:now-8000;
        return (from/1000)+".000";
    }
    private String previous="";
    private long leftAt;
    private void leave(long time){
        if(!universe.isEmpty())previous=universe;
        leftAt=time;
        if(!browsing)generation++;
        place=universe=p=u="";
        browsing=true;
    }
    void sample(String data,long now,boolean home){
        String before=place;
        long prior=generation;
        read(data,now);
        // A join observed during this poll is newer than the UI snapshot.
        if(home && prior==generation && !before.isEmpty() && before.equals(place))home(now);
    }
    void home(long now){
        if(!browsing)leave(now);
        else p=u="";
    }
    void reset(){previous="";leftAt=0;place=universe=p=u="";browsing=false;cursor=0;checked=0;generation++;}
    void read(String data,long now){
        if(checked>0 && (now<checked || now-checked>RETURN_WINDOW))reset();
        long from=checked==0?now-8000:checked-1000;
        checked=now;
        double latest=cursor;
        for(String row:data.split("\n")){
            row=row.trim();
            int split=row.indexOf(' ');
            if(split<1 || split>20)continue;
            double stamp;
            try{stamp=Double.parseDouble(row.substring(0,split));}catch(NumberFormatException e){continue;}
            if(!(stamp>cursor && stamp<=now/1000.0+1))continue;
            latest=Math.max(latest,stamp);
            long time=(long)(stamp*1000);
            if(time<from)continue;
            String line=row.substring(0,Math.min(row.length(),6000));
            try{line=URLDecoder.decode(line,"UTF-8");}catch(Exception ignored){}
            line=line.replace("\\","");
            if(EXIT.matcher(line).find() || ZERO.matcher(line).find()){
                leave(time);continue;
            }
            if(browsing && JOIN.matcher(line).find())previous="";
            Matcher m=ID.matcher(line);
            while(m.find()){
                if(m.group(1).regionMatches(true,0,"p",0,1)){p=m.group(2);pt=time;}
                else{u=m.group(2);ut=time;}
            }
            m=URL.matcher(line);
            if(m.find()){p=m.group(1);pt=time;}
            if(!p.isEmpty() && !u.isEmpty() && Math.abs(pt-ut)<=8000){
                // Closing telemetry often repeats both IDs after a confirmed leave.
                if(browsing && previous.equals(u) && time-leftAt<4000){
                    p=u="";continue;
                }
                place=p;universe=u;p=u="";browsing=false;
            }
        }
        cursor=latest;
    }
}
