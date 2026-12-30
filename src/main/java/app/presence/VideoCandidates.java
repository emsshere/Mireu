package app.presence;

import java.util.*;
import java.util.regex.*;

// Prefer matching title, creator and length. Reject known duration conflicts.
// Candidate IDs still require independent title and creator verification.
final class VideoCandidates {
    private static final Pattern ITEM=Pattern.compile("\"(?:videoRenderer|compactVideoRenderer|videoWithContextRenderer|lockupViewModel)\"\\s*:\\s*\\{");
    private static final Pattern ID=Pattern.compile("\"(?:videoId|contentId)\"\\s*:\\s*\"([a-zA-Z0-9_-]{11})\"");
    private static final Pattern TIME=Pattern.compile("\"(?:lengthText|thumbnailOverlayTimeStatusRenderer|thumbnailBadgeViewModel)\"\\s*:\\s*\\{.{0,1536}?\"(?:simpleText|text|content)\"\\s*:\\s*\"([0-9:]{4,10})\"",Pattern.DOTALL);
    private static final Pattern LABEL=Pattern.compile("\"(?:text|simpleText|content)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.){1,350}+)\"");
    private static final Pattern ESCAPE=Pattern.compile("\\\\u([a-fA-F0-9]{4})");
    private static String decode(String raw){
        Matcher m=ESCAPE.matcher(raw);
        StringBuffer out=new StringBuffer();
        while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(String.valueOf((char)Integer.parseInt(m.group(1),16))));
        return m.appendTail(out).toString().replace("\\\"","\"").replace("\\/","/").replace("&amp;","&");
    }
    // Stop at this object's closing brace. A Shorts shelf following the result
    // must not invalidate an ordinary video.
    private static int end(String page,int start){
        int depth=1,limit=Math.min(page.length(),start+131072);
        boolean quote=false;
        for(int i=start;i<limit;i++){
            char ch=page.charAt(i);
            if(quote && ch=='\\'){i++;continue;}
            if(ch=='"')quote=!quote;
            if(quote)continue;
            if(ch=='{')depth++;
            if(ch=='}' && --depth==0)return i;
        }
        return limit;
    }
    static boolean length(String clock,long ms){
        String[] parts=clock.split(":",-1);
        if(parts.length<2 || parts.length>3 || ms<=0)return false;
        long seconds=0;
        for(int i=0;i<parts.length;i++){
            if(!parts[i].matches(i==0?"[0-9]{1,4}":"[0-5][0-9]"))return false;
            seconds=seconds*60+Integer.parseInt(parts[i]);
        }
        return Math.abs(seconds*1000-ms)<=2000;
    }
    static List<String> find(String page,long ms){return find(page,ms,"","");}
    static List<String> find(String page,long ms,String title,String creator){
        String wanted=YouTube.key(title),author=YouTube.key(creator);
        Map<String,Integer> scores=new LinkedHashMap<>();
        Matcher m=ITEM.matcher(page);
        for(int i=0;i<50 && m.find();i++){
            String item=page.substring(m.end(),end(page,m.end()));
            if(item.contains("WEB_PAGE_TYPE_SHORTS") || item.contains("reelWatchEndpoint") ||
                item.contains("/shorts/") || item.contains("LOCKUP_CONTENT_TYPE_SHORTS"))continue;
            Matcher id=ID.matcher(item),time=TIME.matcher(item);
            if(!id.find())continue;
            boolean timed=time.find();
            if(timed && !length(time.group(1),ms))continue;
            boolean exact=false,by=false;
            Matcher labels=LABEL.matcher(item);
            while(labels.find()){
                String value=YouTube.key(decode(labels.group(1)));
                if(!wanted.isEmpty() && value.equals(wanted))exact=true;
                if(!author.isEmpty() && value.equals(author))by=true;
            }
            if(!timed && !(exact && by))continue;
            int score=(exact?4:0)+(by?2:0)+(timed?1:0);
            scores.put(id.group(1),Math.max(score,scores.getOrDefault(id.group(1),0)));
        }
        List<String> ids=new ArrayList<>(scores.keySet());
        ids.sort((a,b)->Integer.compare(scores.get(b),scores.get(a)));
        // Bound verification traffic without throwing away the best matches.
        return ids.subList(0,Math.min(ids.size(),3));
    }
    static boolean hasResults(String page){return ITEM.matcher(page).find();}
    // The Data API response is restricted to items(id(videoId)).
    static List<String> apiIds(String json){
        Set<String> result=new LinkedHashSet<>();
        Matcher matcher=ID.matcher(json);
        while(result.size()<5 && matcher.find())result.add(matcher.group(1));
        return new ArrayList<>(result);
    }
    static final class Batch {
        private final String title,creator;
        private int remaining;
        String id="",channel="";
        boolean ambiguous,unavailable;
        Batch(String title,String creator,int count){
            this.title=title;this.creator=creator;remaining=count;
        }
        boolean accept(String candidate,String name,String by,String url){
            if(name.isEmpty() && by.isEmpty())unavailable=true;
            else if(verified(title,creator,name,by)){
                if(!id.isEmpty() && !id.equals(candidate))ambiguous=true;
                id=candidate;channel=url;
            }
            if(--remaining>0)return false;
            if(ambiguous || unavailable)id=channel="";
            return true;
        }
    }
    static boolean verified(String title,String creator,String actual,String by){
        return !YouTube.key(creator).isEmpty() && YouTube.sameVideo(title,creator,actual,by);
    }
}
