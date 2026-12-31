package app.presence;

import android.content.ComponentName;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.service.notification.NotificationListenerService;

public class Listener extends NotificationListenerService {
    static Listener active;
    static RpcProfile.Card previewCard;
    static String buttonNote="",thumbnailNote="";
    static String privacyReason="";
    static String lastStop="",lastReader="";
    static void fail(String reason){
        if(enabled)lastStop=reason;
        stopSharing();result=reason;
    }
    static final Policy.ReadingTime readingTime=new Policy.ReadingTime();
    static String title="", subtitle="", status="Waiting for notification access", result="Private • sharing off";
    static long position, duration;
    static final long id=1586730535936589877L;
    static boolean enabled;
    static android.graphics.Bitmap art;
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean published,browseCard;
    private final Browsing browsing=new Browsing();
    private boolean canBrowse;
    private long idleAt=-1;
    private MediaSession.Token lastSession;
    private static final Delivery delivery=new Delivery();
    private static final RpcProfile.GameDelivery gameDelivery=new RpcProfile.GameDelivery();
    private MediaController watching;
    private long transientSince=-1;
    private static final Handler lifecycle=new Handler(Looper.getMainLooper());
    private static final Runnable expire=()->{
        if(active==null && enabled){fail("Playback access did not reconnect within 20 seconds");}
    };
    private final Runnable tick=new Runnable(){
        public void run(){
            if(active!=Listener.this) return;
            check();
            main.postDelayed(this,enabled?(Policy.mihon?(published?350:850):watching!=null?600:1000):4000);
        }
    };
    private boolean queued;
    private final Runnable event=()->{queued=false;if(active==this) check();};
    private final Runnable due=()->{if(active==this && enabled) check();};
    private final Runnable recheckMihon=()->{
        if(active==this && enabled && Policy.mihon)check();
    };
    static void mihonWindow(){
        Listener l=active;
        if(l==null || !enabled || !Policy.mihon)return;
        // A window event can precede the accessibility root. Bound retries to
        // this transition and query the current root and privacy state each time.
        l.main.removeCallbacks(l.recheckMihon);
        l.main.removeCallbacks(l.event);
        l.queued=true;
        l.main.post(l.event);
        l.main.postDelayed(l.recheckMihon,160);
        l.main.postDelayed(l.recheckMihon,480);
        l.main.postDelayed(l.recheckMihon,900);
    }
    static void mihonTap(){
        wake();
        Listener l=active;
        if(l==null || !enabled || !Policy.mihon)return;
        // Compose often replaces a screen within the same activity.
        l.main.removeCallbacks(l.recheckMihon);
        l.main.postDelayed(l.recheckMihon,180);
        l.main.postDelayed(l.recheckMihon,420);
    }
    static void wake(){
        Listener l=active;
        if(l!=null && !l.queued){l.queued=true;l.main.postDelayed(l.event,Policy.mihon?25:60);}
    }
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions=list->wake();
    private final MediaController.Callback changes=new MediaController.Callback(){
        public void onPlaybackStateChanged(PlaybackState p){
            if(active!=Listener.this || Policy.mihon)return;
            // Re-read the current session on the next looper turn so callbacks
            // from a replaced controller cannot publish a stale state.
            main.removeCallbacks(event);queued=true;main.post(event);
        }
        private void sourceChanged(){
            if(active==Listener.this && enabled && Policy.youtube){
                tube.source.clear();
                wake();
            }
        }
        public void onExtrasChanged(Bundle b){sourceChanged();}
        public void onQueueChanged(java.util.List<MediaSession.QueueItem> queue){sourceChanged();}
        public void onMetadataChanged(MediaMetadata m){
            if(Policy.youtube)sourceChanged();else wake();
        }
        public void onSessionDestroyed(){watch(null);wake();}
    };
    private void watch(MediaController next){
        if(watching!=null && next!=null && watching.getSessionToken().equals(next.getSessionToken())) return;
        if(watching!=null){
            try{watching.unregisterCallback(changes);}catch(RuntimeException ignored){}
            watching=null;
        }
        if(next!=null){
            try{next.registerCallback(changes,main);watching=next;}catch(RuntimeException ignored){}
        }
    }
    public void onListenerConnected(){
        lifecycle.removeCallbacks(expire);
        active=this;
        try{
            MediaSessionManager m=getSystemService(MediaSessionManager.class);
            m.removeOnActiveSessionsChangedListener(sessions);
            m.addOnActiveSessionsChangedListener(sessions,new ComponentName(this,Listener.class),main);
        }catch(RuntimeException ignored){} // The periodic check still covers missed callbacks.
        main.removeCallbacks(tick);
        tick.run();
    }
    public void onListenerDisconnected(){ close(); }
    public void onDestroy(){ close(); super.onDestroy(); }
    private void close(){
        main.removeCallbacksAndMessages(null);queued=false;
        watch(null);
        try{getSystemService(MediaSessionManager.class).removeOnActiveSessionsChangedListener(sessions);}
        catch(RuntimeException ignored){}
        if(active!=this) return;
        browsing.reset();
        if(Policy.roblox){PhoneDetection.stop();Roblox.leave();}
        if(Policy.youtube)tube.forget();
        MihonAssist.stop();
        active=null;
        reset("Playback listener disconnected");
        ComponentName name=new ComponentName(this,Listener.class);
        try{
            if(getSystemService(android.app.NotificationManager.class).isNotificationListenerAccessGranted(name)){
                if(enabled){
                    lifecycle.postDelayed(expire,20000);
                    result="Restoring playback access…";
                }
                requestRebind(name);
                return;
            }
        }catch(RuntimeException ignored){}
        fail("Playback access disconnected");
    }
    static void suspendCard(){
        if(active!=null){active.browsing.reset();active.clearCard();}
    }
    static void sdkWait(long limited,long requested){
        if(limited>0 || requested>0){
            delivery.sdkWait(SystemClock.elapsedRealtime(),limited,requested);
            if(enabled)wake();
        }
    }
    static String deliveryNotice(){return delivery.notice(SystemClock.elapsedRealtime());}
    private static long submittedAt;
    private static String submittedState="";
    static boolean accepted(){return active!=null && active.published && delivery.accepted();}
    static boolean retrying(){return active!=null && delivery.retrying();}
    static void acknowledge(int outcome){
        if(active==null)return;
        if(Policy.mihon)MangaCover.ack(outcome==1);
        if(outcome==-4){
            fail("Discord denied access • check your linked account and activity permissions");
            return;
        }
        if(outcome==-2 && Policy.roblox && enabled && active.published){
            boolean retry=gameDelivery.reject();
            delivery.clear();
            Bridge.clear();
            active.published=false;
            result=retry?"Discord rejected the Roblox card • trying text only":
                "Discord rejected Roblox text • waiting for a different activity";
            if(retry)wake();
            return;
        }
        if(outcome==-2){
            fail("Discord rejected the update • check your activity settings and permissions");
            return;
        }
        if(outcome==-3)delivery.limited();
        else delivery.acknowledge(outcome==1,SystemClock.elapsedRealtime());
        result=outcome==1?"Discord SDK accepted • "+submittedState+(Policy.roblox && gameDelivery.textOnly()?" • text only":"")+" • "+
            Math.max(0,SystemClock.elapsedRealtime()-submittedAt)+" ms":outcome==-3?"Waiting for Discord":"Temporary Discord error • retrying…";
        if(outcome!=1 || (Policy.youtube && active.tube.waitingArt))wake();
    }
    static void privacyChanged(){
        if(!Policy.mihon)return;
        privacyReason=lastReader="";
        MangaCover.clear();
        if(active!=null && enabled)active.reset("Checking privacy");
        wake();
    }
    static void setNuvio(Policy.Nuvio version){
        if(enabled || version==Policy.nuvio)return;
        Policy.nuvio=version;
        if(Policy.index()!=0)return;
        if(active!=null){
            active.watch(null);
            active.browsing.reset();
            active.reset("Waiting for playback");
        }
        Artwork.forget();
        wake();
    }
    static void choose(int target){
        if(enabled || Policy.index()==target)return;
        MihonReader.clear();
        Roblox.stop();
        Policy.roblox=target==4;
        Policy.youtube=target==3;
        YouTubeScreen.clear();
        if(active!=null)active.tube.forget();
        Policy.mihon=target==2;
        Policy.stremio=target==1;
        if(active!=null){
            active.watch(null);active.browsing.reset();active.reset("Waiting for playback");
        }
        Artwork.forget();wake();
    }
    static void stopSharing() {
        Roblox.stop();
        PhoneDetection.stop();MihonAssist.stop();
        enabled=false;privacyReason="";readingTime.clear();
        MihonReader.route();
        if(Policy.youtube){
            AutoVideo.clear();VideoLink.clear();buttonNote=thumbnailNote="";
            if(active!=null){active.tube.source.clear();active.tube.forget();active.watch(null);}
            art=null;
        }
        if(Policy.roblox || Policy.mihon || Policy.youtube){title=subtitle="";duration=position=0;status="Private";}
        lifecycle.removeCallbacks(expire);
        if(active!=null){active.browsing.reset();active.clearCard();}
        Sharing.end();
        Artwork.forget();
        result="Private • sharing off";
    }
    private void clearCard(){
        previewCard=null;
        gameDelivery.clear();
        readingTime.clear();
        main.removeCallbacks(due);
        transientSince=-1;
        Artwork.reset();
        if(published) Bridge.clear();
        published=browseCard=false;lastSession=null;idleAt=-1;
        browsing.state.playback();
        delivery.clear();
        if(enabled && !Bridge.account.isEmpty()) result="Sharing enabled • waiting for playback";
    }
    private void waiting(String message){
        status=message;
        long now=SystemClock.elapsedRealtime();
        if(transientSince<0) transientSince=now;
        if(now-transientSince>=4000) reset(message);
    }
    private void reset(String message) {
        title=subtitle="";
        art=null;
        position=duration=0;
        status=message;
        clearCard();
    }
    private static String field(MediaMetadata m,String field,String fallback) {
        String s=m.getString(field);
        return Policy.clean(s==null || s.trim().isEmpty()?m.getString(fallback):s);
    }
    private void idle(String reason){
        title=subtitle="";
        art=null;position=duration=0;status=reason;transientSince=-1;
        if(!canBrowse || !enabled || Bridge.account.isEmpty()){
            clearCard();return;
        }
        long now=SystemClock.elapsedRealtime();
        if(idleAt<0)idleAt=now;
        long start=browsing.state.since(canBrowse,true,System.currentTimeMillis()/1000,now);
        if(start==0){clearCard();return;}
        if(!published && now-idleAt<900){
            main.removeCallbacks(due);
            main.postDelayed(due,900-(now-idleAt));return;
        }
        if(!browseCard){
            Artwork.reset();delivery.clear();lastSession=null;browseCard=true;
        }
        boolean away=browsing.state.afk(now);
        status=away?"AFK":"Browsing";
        String line=away?"AFK":Browsing.LINES[Browsing.line(this)];
        dispatch("browse/"+line,Policy.browsingTitle(Policy.index()),line,Policy.stremio?Browsing.STREMIO:Browsing.ICON,start,0,now);
        long threshold=browsing.state.untilAfk(now);
        if(threshold>0 && threshold<1000)main.postDelayed(due,threshold);
    }
    private String movieGenres="";
    private void dispatch(String key,String name,String detail,String image,long start,long end,long now){
        dispatch(key,name,detail,image,start,end,now,null);
    }
    private void dispatch(String key,String name,String detail,String image,long start,long end,long now,MihonReader.Snapshot snap){
        main.removeCallbacks(due);
        int app=Policy.index();
        RpcProfile r=Studio.load(this,app);
        RpcProfile.Card card=r.render(app,name,detail,image,start,end,
            snap==null?"":snap.name,Policy.youtube?tube.creator:snap==null || snap.name.isEmpty()?"":MangaCover.author,
            snap==null?"":snap.chapter,snap==null?0:snap.page,snap==null?0:snap.total,app<2 && key.startsWith("Playing\n")?movieGenres:"");
        boolean browsingNow=key.startsWith("browse/") ||
            (snap!=null && snap.name.isEmpty() && !snap.reading && !snap.detail) ||
            (Policy.roblox && PhoneDetection.browsing && Roblox.name.isEmpty());
        // Decide from the detected session before custom labels or game layout change the card.
        boolean badgeActive=!browsingNow && RpcProfile.badgeActive(app,key,tube.confirmed,!Roblox.name.isEmpty());
        r.applyBadge(card,app,badgeActive,Studio.badgeIcon(app));
        if(browsingNow){
            RpcProfile.browsingButton(card);
            buttonNote=card.data[4];
        }else if(Policy.roblox){
            r.experienceButton(card,Roblox.destination());
        }else if(Policy.youtube){
            YouTube.buttons(r,card,tube.video,tube.channel,name,tube.creator);
            buttonNote=card.data[4].isEmpty()?"":r.customButtons()?"Custom links":
                card.data[4]+(card.data[6].isEmpty()?"":" • "+card.data[6]);
        }else if(snap!=null){
            r.addFindIt(card,snap.reading && !snap.detail,true,snap.name,"",MangaCover.page);
        }else{
            r.addFindIt(card,true,false,name,subtitle,Artwork.page);
        }
        if(snap!=null && snap.reading)
            lastReader+=card.data[3].isEmpty()?" • no cover URL":" • cover URL included";
        key+="\n"+card.type+"|"+java.util.Arrays.toString(card.data)+"|"+r.time;
        String gameKey=key;
        if(Policy.roblox){
            RpcProfile.Card chosen=gameDelivery.select(gameKey,card);
            if(chosen==null)return;
            if(chosen!=card)key+="\ntext-only";
            else if(!Roblox.name.isEmpty())chosen=RpcProfile.gameLayout(chosen);
            card=chosen;
        }
        String chapter=snap!=null && snap.reading && !snap.detail ? "reader\n"+snap.name+"\n"+snap.chapter : "";
        long wait=snap==null?delivery.delay(key,card.start,now,
            Policy.youtube && card.data[3].startsWith("https://i.ytimg.com/vi/")):
            delivery.readingDelay(key,card.start,now,chapter,snap.page);
        if(delivery.hold(now)==0 && delivery.stalled() && Bridge.recover()) return;
        if(Policy.youtube){
            tube.waitingArt=wait>0 && card.data[3].startsWith("https://i.ytimg.com/vi/");
            if(wait==0 && !browsingNow)tube.thumb.submitting(card.data[3],SystemClock.elapsedRealtime());
            if(!browsingNow)thumbnailNote+=tube.thumb.timing();
        }
        if(wait>0){
            if(delivery.hold(now)==0 && wait>1500)result="Update queued • retrying shortly";
            main.postDelayed(due,wait);
        }else if(wait==0){
            if(Policy.mihon)MangaCover.sending(card.data[3].equals(image)?image:"");
            submittedState=status;
            submittedAt=SystemClock.elapsedRealtime();
            if(Policy.roblox)gameDelivery.sent(gameKey);
            previewCard=card;
            Bridge.send(card);
            if(snap==null)delivery.record(key,card.start,now);
            else delivery.markSent(key,card.start,now);
            published=true;
        }else if(result.startsWith("Update queued")){
            result="Activity unchanged • no update queued";
        }
    }
    // Take all link fields from one confirmed session on the UI thread.
    static String[] previewVideo(boolean live){
        if(!enabled || !Policy.youtube || active==null || title.isEmpty())return null;
        TubePlayer player=active.tube;
        if(!player.confirmed || live!=player.wasLive || !title.equals(player.lastName))return null;
        return new String[]{title,player.creator,player.video,player.channel};
    }
    private final TubePlayer tube=new TubePlayer();
    private final class TubePlayer {
        final VideoSource source=new VideoSource();
        final YouTube.Thumbnail thumb=new YouTube.Thumbnail();
        boolean waitingArt;
        String nextItem="";
        void observe(String signature,long now){
            if(!signature.equals(nextItem)){
                nextItem=signature;thumb.begin(now);waitingArt=false;
            }
        }
        // Only called after package, playback, screen and advertisement checks.
        void prepare(String name,String by,long len,String vid,boolean paused,boolean live){
            if(paused || live || !vid.isEmpty() || by.isEmpty() || len<=0){
                AutoVideo.cancel();return;
            }
            RpcProfile opts=Studio.load(Listener.this,3);
            if(YouTube.prefetch(!paused,live,vid,by,len,opts)
                && VideoLink.match(name,by).isEmpty() && VideoLink.saved(Listener.this,name,by).isEmpty())
                AutoVideo.match(name,by,len);
            else AutoVideo.cancel();
        }
        final YouTube.Continuation continuity=new YouTube.Continuation();
        final YouTube.Autoplay autoplay=new YouTube.Autoplay();
        MediaSession.Token confirmedSession,pendingSession;
        long confirmedLength,missingSince=-1;
        String confirmedBy="";
        boolean bridging(long now){
            if(missingSince<0)missingSince=now;
            return now-missingSince<2000;
        }
        String video="",channel="",creator="",lastName="",lastPkg="",lastId="",candidate="",line="";
        long candidateAt,browseStart;
        boolean confirmed,wasLive;
        void forget(){
            waitingArt=false;nextItem="";thumb.begin(-1);
            autoplay.clear();continuity.clear();pendingSession=confirmedSession=null;confirmedLength=0;confirmedBy="";missingSince=-1;
            AutoVideo.cancel();YouTubeInfo.clear();buttonNote=thumbnailNote="";
            video=channel=creator=lastName=lastPkg=lastId=candidate=line="";
            confirmed=wasLive=false;candidateAt=browseStart=0;
        }
        void between(String why){
            // Keep the session anchor while removing the previous item's details and pending lookups.
            if(published || !status.equals(why)){
                AutoVideo.cancel();YouTubeInfo.clear();buttonNote=thumbnailNote="";
                waitingArt=false;
                video=channel=creator="";
                reset(why);result=why;
            }
        }
        void hide(String why){
            forget();reset(why);
            result=why;
        }
        void browse(String page,long now){
            if(!Browsing.enabled(Listener.this)){
                hide("YouTube browsing hidden");return;
            }
            if(!line.equals(page)){
                forget();reset("Browsing");line=page;
                browseStart=System.currentTimeMillis()/1000;
            }
            title="";subtitle=page;art=null;position=duration=0;status="Browsing";
            dispatch("browse/"+page,"YouTube",page,YouTube.ICON,browseStart,0,now);
        }
        boolean playingNow(MediaController controller){
            PlaybackState state=controller==null?null:controller.getPlaybackState();
            return state!=null && state.getState()==PlaybackState.STATE_PLAYING;
        }
        void check(){
            if(!enabled || Bridge.account.isEmpty())return;
            boolean locked=!getSystemService(PowerManager.class).isInteractive()
                || getSystemService(android.app.KeyguardManager.class).isKeyguardLocked();
            if(!locked)YouTubeScreen.poll();
            String page=YouTubeScreen.state,pkg=YouTubeScreen.pkg;
            long now=SystemClock.elapsedRealtime();
            boolean fresh=YouTubeScreen.checked>0 && now-YouTubeScreen.checked<=2400;
            boolean bg=continuity.background(confirmed,locked,YouTubeScreen.background,fresh,page,now);
            boolean audio=YouTube.audioRoute(fresh,page);
            boolean normal=!bg && !locked && fresh && !YouTubeScreen.background && YouTube.accepts(pkg);
            MediaController media=null,other=null;
            boolean ambiguous=false;
            for(MediaController c:getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(Listener.this,Listener.class))){
                String app=c.getPackageName();
                if(!YouTube.accepts(app))continue;
                if(normal && !pkg.equals(app))continue;
                if(!normal && confirmed && !lastPkg.equals(app))continue;
                PlaybackState ps=c.getPlaybackState();
                if(ps==null)continue;
                boolean anchored=confirmed && c.getSessionToken().equals(confirmedSession) && app.equals(lastPkg);
                if(ps.getState()==PlaybackState.STATE_PLAYING){
                    if(anchored){media=c;break;}
                    if(other!=null && !other.getSessionToken().equals(c.getSessionToken()))ambiguous=true;
                    other=c;
                }else if(anchored || (normal && ps.getState()==PlaybackState.STATE_PAUSED && media==null))media=c;
            }
            boolean player=normal && (page.equals(YouTube.WATCH)||page.equals(YouTube.PLAYER)||page.equals(YouTube.LIVE));
            if(player && other!=null && (media==null || !playingNow(media)))media=other;
            if(!player && audio && !ambiguous && other!=null && (media==null || !playingNow(media)))media=other;
            boolean audioActive=!player && audio && playingNow(media);
            if(audioActive){
                bg=true;pkg=media.getPackageName();
            }else if(bg){
                pkg=lastPkg;
            }else if(normal && YouTube.browse(page)){
                watch(null);
                if(now-YouTubeScreen.changed<300){hide("Checking YouTube screen");main.postDelayed(due,320);return;}
                browse(page,now);return;
            }else if(!player){
                watch(null);hide(normal?page:"Waiting for YouTube playback");return;
            }
            watch(media);
            MediaMetadata m=media==null?null:media.getMetadata();
            PlaybackState p=media==null?null:media.getPlaybackState();
            if(bg && (m==null || p==null || p.getState()==PlaybackState.STATE_BUFFERING ||
                    p.getState()==PlaybackState.STATE_CONNECTING || p.getState()==PlaybackState.STATE_SKIPPING_TO_NEXT ||
                    p.getState()==PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM || p.getState()==PlaybackState.STATE_SKIPPING_TO_PREVIOUS ||
                    p.getState()==PlaybackState.STATE_STOPPED)){
                autoplay.clear();
                if(bridging(now) && (p==null || p.getState()!=PlaybackState.STATE_STOPPED))return;
                between("Waiting for the next video");
                if(now-missingSince>=15000)hide("Waiting for playback");
                return;
            }
            if(m==null || p==null){hide("Waiting for video metadata");return;}
            boolean paused=p.getState()==PlaybackState.STATE_PAUSED;
            if(!paused && p.getState()!=PlaybackState.STATE_PLAYING){hide("Waiting for playback");return;}
            String name=field(m,MediaMetadata.METADATA_KEY_TITLE,MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            String by=field(m,MediaMetadata.METADATA_KEY_ARTIST,MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
            long len=Math.max(0,m.getLong(MediaMetadata.METADATA_KEY_DURATION));
            String vid=source.read(media,p,m,name,by,len,now);
            missingSince=-1;
            if(name.isEmpty() || vid.equals("SHORTS")
                    || name.toLowerCase(java.util.Locale.ROOT).contains("#shorts")
                    || m.getLong("android.media.metadata.ADVERTISEMENT")!=0
                    || name.matches("(?iu)^(ad|advertisement|advertentie|sponsored)( .*|$)")){
                autoplay.clear();
                if(bg)between("Video excluded");else hide("Video excluded");
                return;
            }
            boolean same=confirmed && media.getSessionToken().equals(confirmedSession) && name.equals(lastName)
                && pkg.equals(lastPkg) && vid.equals(lastId) && len==confirmedLength
                && (by.isEmpty() || confirmedBy.isEmpty() || by.equals(confirmedBy));
            String signature=pkg+"\n"+name+"\n"+vid+"\n"+len;
            boolean live=bg?same && wasLive:page.equals(YouTube.LIVE);
            if(bg && !same){
                boolean trusted=audioActive || confirmed && pkg.equals(lastPkg) && media.getSessionToken().equals(confirmedSession)
                    && (locked || (fresh && YouTubeScreen.background));
                boolean staleId=!vid.isEmpty() && vid.equals(lastId) && !name.equals(lastName);
                boolean eligible=!staleId && YouTube.Autoplay.eligible(trusted,!paused,len,by,vid);
                if(!media.getSessionToken().equals(pendingSession)){
                    autoplay.clear();pendingSession=media.getSessionToken();
                }
                if(eligible)observe(signature,now);
                if(!autoplay.ready(signature+"\n"+by,now,eligible)){
                    between(paused?"Background playback paused":eligible?"Checking next video":"Waiting for a regular video");
                    if(eligible){
                        prepare(name,by,len,vid,paused,live);
                        main.removeCallbacks(due);
                        main.postDelayed(due,autoplay.remaining(now));
                    }
                    return;
                }
                candidate=signature;candidateAt=now;confirmedBy="";
                source.clear();
            }else{
                if(bg && paused){
                    autoplay.clear();between("Background playback paused");return;
                }
                if(!YouTube.playable(page,bg,same,paused,len,live)){
                    hide("Waiting for a regular video");return;
                }
                if(!signature.equals(candidate) || (confirmed && !same)){
                    forget();reset("Checking video");candidate=signature;candidateAt=now;
                }
                observe(signature,now);
                if(!same && (now-candidateAt<360 || YouTubeScreen.checked<=candidateAt)){
                    prepare(name,by,len,vid,paused,live);
                    main.removeCallbacks(due);main.postDelayed(due,Math.max(80,candidateAt+360-now));return;
                }
            }
            autoplay.clear();
            confirmedSession=media.getSessionToken();confirmedLength=len;
            if(!by.isEmpty())confirmedBy=by;
            lastName=name;lastPkg=pkg;lastId=video=vid;confirmed=true;wasLive=live;
            String manual=VideoLink.match(name,by);
            if(!manual.isEmpty() && vid.isEmpty())video=vid=manual;
            String saved=vid.isEmpty()?VideoLink.saved(Listener.this,name,by):"";
            if(!saved.isEmpty())video=vid=saved;
            if(by.isEmpty() && same)by=confirmedBy;
            creator=by;channel=YouTube.channel(by);
            if(channel.isEmpty())channel=YouTube.channel(field(m,MediaMetadata.METADATA_KEY_ALBUM_ARTIST,MediaMetadata.METADATA_KEY_AUTHOR));
            RpcProfile opts=Studio.load(Listener.this,3);
            boolean auto=vid.isEmpty() && !by.isEmpty() && len>0 && !live &&
                opts.needsVideoMatch();
            if(auto){
                AutoVideo.match(name,by,len);
                video=vid=AutoVideo.id;
                if(!AutoVideo.channel.isEmpty())channel=AutoVideo.channel;
            }else AutoVideo.cancel();
            if(((opts.findIt && channel.isEmpty() && !opts.customButtons()) || (opts.creator && by.isEmpty())) && !vid.isEmpty()){
                YouTubeInfo.resolve(vid,name);
                if(by.isEmpty())by=creator=YouTubeInfo.creator;
                if(!YouTubeInfo.channel.isEmpty())channel=YouTubeInfo.channel;
            }else YouTubeInfo.clear();
            title=name;duration=len;position=Math.max(0,p.getPosition());
            float rate=p.getPlaybackSpeed();
            if(!(rate>=0.1f && rate<=8))rate=1;
            if(!paused && p.getLastPositionUpdateTime()>0 && p.getPosition()>=0)
                position+=(long)(Math.max(0,now-p.getLastPositionUpdateTime())*rate);
            if(len>0)position=Math.min(position,len);
            String flag=paused?"Paused":live?"LIVE":"";
            subtitle=opts.creator && !by.isEmpty()?(flag.isEmpty()?"":flag+" • ")+by:flag;
            status=paused?"Paused":live?"Live":"Watching";
            art=opts.thumbnail?m.getBitmap(MediaMetadata.METADATA_KEY_ART):null;
            if(art==null && opts.thumbnail)art=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if(art==null && opts.thumbnail)art=m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            thumbnailNote=!opts.fields[3].isEmpty()?"Custom image selected":!opts.thumbnail?"Disabled in YouTube artwork settings":
                !saved.isEmpty()?"Saved verified link":!manual.isEmpty() && manual.equals(vid)?"YouTube URL from verified link":auto?AutoVideo.message():!vid.isEmpty()?"YouTube URL from player":
                art!=null?"Local image only • video ID missing":"No video ID supplied";
            boolean wantsArt=opts.thumbnail && opts.fields[3].isEmpty();
            thumb.resolved(wantsArt?YouTube.thumbnail(vid):"",SystemClock.elapsedRealtime());
            long grace=thumb.waitForArt(now,wantsArt && auto && AutoVideo.resolving(),!published && !paused);
            if(grace>0){
                main.removeCallbacks(due);main.postDelayed(due,grace);return;
            }
            long[] times=Policy.times(paused || live || p.getPosition()<0,System.currentTimeMillis(),position,len,rate);
            dispatch((paused?"Paused":"Playing")+"\n"+name+"\n"+signature+"/"+status+"/"+rate,name,subtitle,YouTube.artwork(vid,opts.thumbnail),times[0],times[1],now);
        }
    }
    void check(){
        try{
            if(enabled){
                String missing=Sharing.missing(this);
                Policy.Connection action=Policy.connection(missing.isEmpty(),active==this,!Bridge.account.isEmpty(),Bridge.busy);
                if(action==Policy.Connection.STOP){
                    fail(missing.isEmpty()?"Discord disconnected":missing);
                    return;
                }
                if(action==Policy.Connection.WAIT){MihonAssist.stop();if(Policy.roblox)PhoneDetection.background();return;}
            }
            if(Policy.roblox){
                if(!enabled)return;
                long now=SystemClock.elapsedRealtime();
                long start=browsing.state.since(browsing.poll(this),true,System.currentTimeMillis()/1000,now);
                if(start==0){
                    PhoneDetection.background();reset("Waiting for Roblox");result="Open Roblox to share";return;
                }
                PhoneDetection.foreground(this);
                if(PhoneDetection.recovering()){result="Checking Roblox session";return;}
                start=Roblox.sample(main,start);
                art=null;position=duration=0;
                if(PhoneDetection.browsing && Roblox.name.isEmpty() && !Browsing.enabled(this)){
                    reset("Roblox browsing hidden");return;
                }
                status="Playing";
                title=Roblox.name.isEmpty()?"Roblox":Roblox.name;
                subtitle=Roblox.kind;
                dispatch("roblox/"+Roblox.id,Roblox.name.isEmpty()?Roblox.MOBILE:title,subtitle,Roblox.image,start,0,now);
                return;
            }
            if(Policy.youtube){tube.check();return;}
            if(Policy.mihon){
                if(!enabled)return;
                MihonReader.Snapshot snap=MihonReader.read();
                boolean fallback=false;
                boolean libraryVisible=snap!=null && snap.name.isEmpty() && !snap.reading && !snap.detail;
                boolean missing=snap==null && MihonReader.canConfirmLibrary();
                // Warm usage evidence during browsing. Never hold a title on a missing root.
                if(missing || libraryVisible)browsing.poll(this);
                else browsing.reset();
                if(missing){
                    if(browsing.recentMain() || MihonAssist.check(this)){
                        snap=new MihonReader.Snapshot();
                        fallback=true;
                    }
                }else MihonAssist.stop();
                if(snap==null || !snap.detail || snap.name.isEmpty())MangaCover.leaveChapters();
                if(snap==null){reset("Open Mihon");result="Open Mihon to share • tap the reader for chapter details";return;}
                art=null;
                boolean library=snap.name.isEmpty() && !snap.reading && !snap.detail;
                if(library && !Browsing.enabled(this)){
                    privacyReason=lastReader="";
                    reset("Mihon library hidden");result="Library browsing hidden";return;
                }
                boolean filter=getSharedPreferences("mihonPrivacy",MODE_PRIVATE).getBoolean("hideExplicit",false);
                boolean flagged=filter && snap.flagged();
                if(flagged)MangaCover.clear();
                String image=snap.name.isEmpty() || flagged?"":MangaCover.get(snap.name,filter,snap.detail);
                String rating=MangaCover.ratingFor(snap.name);
                if(Policy.privateManga(filter,library,flagged,rating)){
                    reset("Private");
                    privacyReason=Policy.privacyReason(flagged,rating,snap.name.isEmpty(),MangaCover.status.startsWith("Looking"));
                    lastReader="";
                    result="Reading details withheld from Discord";
                    return;
                }
                privacyReason="";
                lastReader=fallback?"Mihon foreground confirmed • browsing only":library?"Mihon detected • library or hidden reader controls":
                    snap.detail?"Chapter list detected":("Reader detected • "+(snap.name.isEmpty()?"title hidden":"title found")
                        +" • "+(snap.chapter.isEmpty()?"chapter hidden":"chapter found")
                        +" • "+(snap.total>0?"page counter found":"page counter hidden"));
                title=library?"Browsing Mihon":snap.name.isEmpty()?"Reading in Mihon":snap.name;
                subtitle=library?Policy.libraryLine(getSharedPreferences("mihonPrivacy",MODE_PRIVATE)
                    .getBoolean("shareCategory",false),filter,snap.category):snap.detail?"Viewing chapters":Policy.reading(snap.chapter,snap.page,snap.total);
                if(snap.name.isEmpty() && !library && snap.total==0 && snap.chapter.isEmpty())subtitle="Reading manga";
                duration=snap.total;position=snap.page;
                status=library?"Browsing":snap.detail?"Manga":"Reading";
                long stamp=SystemClock.elapsedRealtime();
                long since=readingTime.update(snap.name,!library && !snap.detail,stamp,System.currentTimeMillis());
                if(!snap.name.isEmpty())title=Policy.credit(snap.name,MangaCover.author);
                // Only rendered fields and the visible timer count as changes.
                dispatch(snap.reading && !snap.detail && !snap.name.isEmpty()?"mihon/read/":snap.detail && !snap.name.isEmpty()?"mihon/chapters/":"mihon/",
                    title,subtitle,image,since,0,stamp,snap);
                return;
            }
            canBrowse=false;
            if(enabled && !Bridge.account.isEmpty()){
                try{canBrowse=browsing.poll(this);}catch(RuntimeException ignored){browsing.reset();}
            }
            MediaSessionManager manager=getSystemService(MediaSessionManager.class);
            MediaController chosen=null;
            for(MediaController c:manager.getActiveSessions(new ComponentName(this,Listener.class))){
                if(!Policy.allowed(c.getPackageName())) continue;
                if(chosen==null) chosen=c;
                PlaybackState p=c.getPlaybackState();
                if(p!=null && p.getState()==PlaybackState.STATE_PAUSED) chosen=c;
                if(p!=null && p.getState()==PlaybackState.STATE_PLAYING){chosen=c;break;}
            }
            watch(chosen);
            if(chosen==null){idle("No active "+Policy.source()+" session");return;}
            MediaMetadata m=chosen.getMetadata();
            PlaybackState p=chosen.getPlaybackState();
            if(p==null || p.getState()==PlaybackState.STATE_NONE || p.getState()==PlaybackState.STATE_STOPPED ||
                p.getState()==PlaybackState.STATE_ERROR){idle("Stopped");return;}
            // Navigation can create and destroy empty media sessions.
            // Only a valid playing/paused title can replace an active browsing card.
            boolean playable=p.getState()==PlaybackState.STATE_PLAYING || p.getState()==PlaybackState.STATE_PAUSED;
            if((browseCard || (canBrowse && !published)) && (!playable || m==null ||
                    field(m,MediaMetadata.METADATA_KEY_DISPLAY_TITLE,MediaMetadata.METADATA_KEY_TITLE).isEmpty())){
                idle("Waiting for player metadata");return;
            }
            if(browseCard){
                // Replace in one SDK update rather than clearing between cards.
                browseCard=false;
                lastSession=null;
                delivery.clear();
            }
            idleAt=-1;browsing.state.playback();
            if(m==null){waiting("Waiting for player metadata");return;}
            title=field(m,MediaMetadata.METADATA_KEY_DISPLAY_TITLE,MediaMetadata.METADATA_KEY_TITLE);
            subtitle=field(m,MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,MediaMetadata.METADATA_KEY_ARTIST);
            if(Policy.stremio){
                String[] parts=StremioEpisode.parse(title,subtitle,
                    m.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),
                    m.getString(MediaMetadata.METADATA_KEY_TITLE),
                    m.getString(MediaMetadata.METADATA_KEY_ARTIST),
                    m.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION),
                    m.getString(MediaMetadata.METADATA_KEY_ALBUM));
                title=parts[0];subtitle=parts[1];
            }
            art=m.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if(art==null) art=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if(art==null) art=m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            duration=Math.max(0,m.getLong(MediaMetadata.METADATA_KEY_DURATION));
            position=Math.max(0,p.getPosition());
            if(title.isEmpty()){reset("Title missing or filtered for privacy");return;}
            boolean paused=p.getState()==PlaybackState.STATE_PAUSED;
            if(!paused && p.getState()!=PlaybackState.STATE_PLAYING){
                if(p.getState()==PlaybackState.STATE_BUFFERING || p.getState()==PlaybackState.STATE_CONNECTING){
                    waiting("Buffering");return;
                }
                status="Stopped";
                clearCard();return;
            }
            transientSince=-1;
            status=paused?"Paused":"Playing";
            long now=SystemClock.elapsedRealtime();
            float speed=p.getPlaybackSpeed();
            if(!(speed>=0.1f && speed<=8)) speed=1;
            if(!paused && p.getLastPositionUpdateTime()>0 && p.getPosition()>=0)
                position+=(long)(Math.max(0,now-p.getLastPositionUpdateTime())*speed);
            if(duration>0) position=Math.min(position,duration);
            if(!enabled || Bridge.account.isEmpty()) return;
            boolean film=Policy.movie(title,subtitle);
            String year="";
            if(film){
                String base=Policy.movieBase(title);
                if(!base.equals(title)) year=Policy.movieYear(title);
                if(year.isEmpty() && !subtitle.equalsIgnoreCase(base)) year=Policy.movieYear(subtitle);
                long y=m.getLong(MediaMetadata.METADATA_KEY_YEAR);
                if(year.isEmpty() && y>=1900 && y<=2099) year=Long.toString(y);
                String date=field(m,MediaMetadata.METADATA_KEY_DATE,MediaMetadata.METADATA_KEY_DATE);
                if(year.isEmpty() && date.matches("(19|20)[0-9]{2}([- /].*)?")) year=date.substring(0,4);
                if(Policy.egg1985(base,year,duration)) year="1985";
                title=base;
                subtitle="";
            }
            String search=year.isEmpty()?title:title+" ("+year+")";
            String image=Artwork.get(search,subtitle);
            if(film){
                subtitle=year.isEmpty()?Artwork.year:year;
                if(!subtitle.matches("(19|20)[0-9]{2}")) subtitle="";
            }
            // Keep the original subtitle as the artwork cache key across async updates.
            if(Policy.stremio && !film && Policy.episode(subtitle)==null)
                subtitle=Artwork.stremioSubtitle(subtitle);
            movieGenres=film && !paused?Artwork.movieGenres():"";
            String detail=Policy.cardDetail(paused,title,subtitle);
            long[] times=Policy.times(paused,System.currentTimeMillis(),position,duration,speed);
            long start=times[0],end=times[1];
            String key=status+"\n"+title+"\n"+detail+"\n"+image+"\n"+duration+"@"+speed;
            if(!chosen.getSessionToken().equals(lastSession)){
                lastSession=chosen.getSessionToken();
                delivery.clear();
            }
            dispatch(key,title,detail,image,start,end,now);
        } catch(RuntimeException e){if(Policy.youtube)tube.forget();reset("Session unavailable • "+e.getClass().getSimpleName());}
    }
}
