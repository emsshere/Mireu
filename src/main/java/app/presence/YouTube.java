package app.presence;

import java.util.regex.*;

// No Android dependencies. Only fixed labels may leave the screen classifier.
final class YouTube {
    static final String[] PACKAGES={"com.google.android.youtube","app.morphe.android.youtube","app.revanced.android.youtube","app.rvx.android.youtube"};
    static volatile String selected="";
    static boolean accepts(String p){
        if(!selected.isEmpty())return selected.equals(p);
        for(String known:PACKAGES)if(known.equals(p))return true;
        return false;
    }
    static final String HOME="Browsing YouTube",SEARCH="Searching for content",SUBS="Browsing subscriptions",
        CHANNEL="Exploring a channel",LIST="Browsing playlists",SHORT="Shorts hidden",AD="Ad hidden",
        WATCH="Watch page",PLAYER="Video player",LIVE="Live player",UNKNOWN="Waiting for YouTube";
    static final class Screen {
        boolean regular,shorts,ad,player,live,search,home,subs,channel,list,mini;
        void see(String id,boolean selected){
            switch(id){
                case "reel_watch_player": case "reel_player_page_container": case "reel_watch_fragment":
                case "reel_player_overlay": case "reel_player": case "shorts_player": case "reel_watch_sequence":
                case "reel_player_page": case "shorts_container": case "reel_like_button": shorts=true;break;
                case "ad_overlay": case "ad_skip_button": case "skip_ad_button": case "ad_progress_text":
                case "ad_badge": case "player_ad_overlay": case "ad_countdown":ad=true;break;
                case "search_edit_text": case "search_box": case "search_results": case "search_results_fragment":
                case "search_suggestions":case "search_query":search=true;break;
                case "watch_player":case "watch_metadata":case "watch_metadata_panel":case "watch_metadata_layout":
                case "watch_next_continuation":regular=true;break;
                case "player_view":case "player_overlays":
                case "player_control_play_pause_replay_button":case "player_controls":case "player_control_time_bar":player=true;break;
                case "miniplayer":case "mini_player":case "miniplayer_container":mini=true;break;
                case "live_badge": case "live_chat": case "player_live_indicator": live=true;break;
                case "channel_header":case "channel_page":channel=true;break;
                case "playlist_header": case "playlist_panel": list=true;break;
                case "subscriptions_feed":subs=true;break;
                case "pivot_bar":case "home_feed":case "browse_fragment":home=true;break;
                case "shorts_tab":shorts|=selected;break;
                case "subscriptions_tab":subs|=selected;break;
                case "home_tab":home|=selected;break;
            }
        }
        void tab(String label){
            if(label.matches("(?iu)shorts"))shorts=true;
            if(label.matches("(?iu)subscriptions|abonnementen"))subs=true;
            if(label.matches("(?iu)home|start"))home=true;
        }
        String state(){
            if(shorts)return SHORT;
            if(ad)return AD;
            if(search)return SEARCH;
            if((player || regular) && !mini)return live?LIVE:regular?WATCH:PLAYER;
            if(channel)return CHANNEL;
            if(list)return LIST;
            if(subs)return SUBS;
            return home || mini?HOME:UNKNOWN;
        }
    }
    static boolean browse(String state){
        return HOME.equals(state)||SEARCH.equals(state)||CHANNEL.equals(state)||LIST.equals(state)||SUBS.equals(state);
    }
    // A lock screen cannot confirm new content. Only carry a previously
    // verified session through it, and bound unknown UI transitions on unlock.
    static final class Continuation {
        private long unknownSince=-1;
        void clear(){unknownSince=-1;}
        boolean background(boolean confirmed,boolean locked,boolean away,boolean fresh,String page,long now){
            if(!confirmed){clear();return false;}
            if(fresh && (SHORT.equals(page) || AD.equals(page) || SEARCH.equals(page))){clear();return false;}
            if(locked || (fresh && away)){clear();return true;}
            if(fresh && !UNKNOWN.equals(page)){clear();return false;}
            if(unknownSince<0)unknownSince=now;
            return now-unknownSince<2000;
        }
    }
    static boolean audioRoute(boolean fresh,String page){
        return !fresh || UNKNOWN.equals(page) || HOME.equals(page);
    }
    // A missing queue ID often fills in just after a track transition.
    static boolean reuseSource(String id,long elapsed){
        return elapsed>=0 && elapsed<(id.isEmpty()?300:4000);
    }
    static boolean prefetch(boolean playing,boolean live,String id,String by,long duration,RpcProfile opts){
        return playing && !live && id.isEmpty() && !by.isEmpty() && duration>0
            && opts.thumbnail && opts.fields[3].isEmpty();
    }
    static final class Thumbnail {
        private long detected=-1,ready=-1,sent=-1,deadline=-1;
        private String url="";
        void begin(long now){
            detected=now;ready=sent=deadline=-1;url="";
        }
        // Give a fast lookup one chance to share the initial send with the title.
        // Repeated callbacks must never push the deadline forward.
        long waitForArt(long now,boolean resolving,boolean firstPlaying){
            if(!resolving || !firstPlaying)return 0;
            if(deadline<0)deadline=now+350;
            return Math.max(0,deadline-now);
        }
        void resolved(String image,long now){
            if(!image.equals(url)){
                url=image;ready=image.isEmpty()?-1:now;sent=-1;
            }
        }
        void submitting(String image,long now){
            if(ready>=0 && sent<0 && url.equals(image))sent=now;
        }
        String timing(){
            if(detected<0 || ready<0)return "";
            return " • URL ready "+(ready-detected)+" ms"+
                (sent<0?" • waiting to send":" • sent to SDK "+(sent-detected)+" ms");
        }
    }
    // Background handoffs require a stable item inside the foreground-confirmed session.
    static final class Autoplay {
        private String pending="";
        private long since;
        void clear(){pending="";since=0;}
        boolean ready(String key,long now,boolean eligible){
            if(!eligible || key.isEmpty()){clear();return false;}
            if(!key.equals(pending)){pending=key;since=now;return false;}
            return remaining(now)==0;
        }
        long remaining(long now){return Math.max(0,since+700-now);}
        static boolean eligible(boolean trusted,boolean playing,long duration,String creator,String id){
            return trusted && playing && duration>180000 && (!creator.isEmpty() || !id.isEmpty());
        }
    }
    static boolean playable(String state,boolean background,boolean same,boolean paused,long duration,boolean live){
        if(background)return same && !paused;
        if(LIVE.equals(state))return true;
        return WATCH.equals(state)?duration>0:PLAYER.equals(state) && duration>180000;
    }
    private static final Pattern ID=Pattern.compile("[a-zA-Z0-9_-]{11}");
    private static final Pattern WRAPPED=Pattern.compile("(?i)(?:vnd\\.youtube:(?://)?|(?:youtube|yt|video|youtube:video|yt:video)[:/]+|video_id=)([a-z0-9_-]{11})(?:[?&#].*)?");
    private static final Pattern THUMB=Pattern.compile("(?i)(?:https?:)?//(?:i[1-4]?\\.ytimg\\.com|img\\.youtube\\.com|i\\.ytimg\\.com)/vi(?:_webp|_live)?/([a-z0-9_-]{11})/[^/]+");
    static String extract(String raw,boolean allowId){
        if(raw==null || raw.length()>4096)return "";
        String value=raw.trim();
        if(allowId && ID.matcher(value).matches())return value;
        Matcher wrapped=WRAPPED.matcher(value);
        if(allowId && wrapped.matches())return wrapped.group(1);
        Matcher art=THUMB.matcher(value);
        if(art.matches())return art.group(1);
        try{
            java.net.URI u=new java.net.URI(value);
            if(!("https".equalsIgnoreCase(u.getScheme()) || "http".equalsIgnoreCase(u.getScheme()))
                || u.getUserInfo()!=null || u.getPort()!=-1 || u.getHost()==null)return "";
            String host=u.getHost().toLowerCase(java.util.Locale.ROOT),path=u.getPath();
            if(host.equals("youtu.be"))return path.matches("/[a-zA-Z0-9_-]{11}")?path.substring(1):"";
            if(!host.matches("(?:(?:www|m|music)\\.)?youtube\\.com"))return "";
            if(path.matches("/(?:live|embed|v)/[a-zA-Z0-9_-]{11}"))return path.substring(path.lastIndexOf('/')+1);
            if(!path.equals("/watch") || u.getRawQuery()==null)return "";
            String id="";
            for(String part:u.getRawQuery().split("&")){
                if(!part.startsWith("v="))continue;
                if(!id.isEmpty() || !ID.matcher(part.substring(2)).matches())return "";
                id=part.substring(2);
            }
            return id;
        }catch(java.net.URISyntaxException bad){return "";}
    }
    static String id(String raw,String... urls){
        String found=extract(raw,true);
        for(String url:urls){
            String match=extract(url,false);
            if(match.isEmpty())continue;
            if(!found.isEmpty() && !found.equals(match))return "";
            found=match;
        }
        return found;
    }
    static String key(String value){
        return java.text.Normalizer.normalize(Policy.clean(value),java.text.Normalizer.Form.NFC)
            .toLowerCase(java.util.Locale.ROOT).replaceAll("[\\p{Z}\\s]+"," ").trim();
    }
    static String linkKey(String title,String creator){
        String name=key(title),by=key(creator);
        return name.isEmpty() || by.isEmpty()?"":name.length()+"."+name+by;
    }
    static boolean sameVideo(String title,String creator,String expected,String author){
        return !key(title).isEmpty() && key(title).equals(key(expected)) &&
            (key(creator).isEmpty() || key(creator).equals(key(author)));
    }
    static final String ICON="https://play-lh.googleusercontent.com/QNmuZQc9I6Zbe3mWnSr0hycnENqGFCI5p3yE29Hkxtf22T0IWS6zTrpxULLyyjWpB7ONAXDsDQXnXcVWokl3eg=w240-h480";
    static String artwork(String id,boolean showThumbnail){
        String url=showThumbnail?thumbnail(id):"";
        return url.isEmpty()?ICON:url;
    }
    static String thumbnail(String id){return ID.matcher(id).matches()?"https://i.ytimg.com/vi/"+id+"/hqdefault.jpg":"";}
    static String channel(String value){
        String key=value.replaceFirst("^https://(?:www\\.|m\\.)?youtube\\.com/","").replaceFirst("^channel/","");
        if(key.matches("user/[A-Za-z0-9_.-]{1,60}"))return "https://www.youtube.com/"+key;
        if(key.matches("UC[A-Za-z0-9_-]{22}"))return "https://www.youtube.com/channel/"+key;
        if(key.matches("@[A-Za-z0-9_.-]{3,30}"))return "https://www.youtube.com/"+key;
        return "";
    }
    private static String search(String text){
        try{
            String prefix="https://www.youtube.com/results?search_query=";
            while(!text.isEmpty()){
                String url=prefix+java.net.URLEncoder.encode(text,"UTF-8").replace("+","%20");
                if(RpcProfile.link(url))return url;
                text=text.substring(0,text.offsetByCodePoints(text.length(),-1));
            }
        }catch(java.io.UnsupportedEncodingException impossible){}
        return "";
    }
    static void buttons(RpcProfile p,RpcProfile.Card card,String id,String channel,String title,String creator){
        if(!p.findIt || p.customButtons())return;
        String link=channel(channel);
        boolean visible=p.creator && !creator.trim().isEmpty() &&
            (card.data[1].contains(creator) || card.data[2].contains(creator));
        boolean direct=ID.matcher(id).matches(),knownChannel=!link.isEmpty();
        String video=direct?"https://www.youtube.com/watch?v="+id:
            !title.trim().isEmpty() && card.data[1].contains(title)?
            search(title+(visible?" "+creator:"")):"";
        if(!knownChannel && visible)link=search(creator);
        if(video.isEmpty() || link.isEmpty())return;
        card.data[4]=direct?"Watch on YouTube":"Find video";
        card.data[5]=video;
        card.data[6]=knownChannel?"Visit channel":"Find channel";
        card.data[7]=link;
    }
}
