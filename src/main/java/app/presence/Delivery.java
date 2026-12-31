package app.presence;

import java.util.ArrayDeque;

// Confined to the main looper. A newer send supersedes earlier native callbacks.
final class Delivery {
    private final ArrayDeque<Long> attempts=new ArrayDeque<>();
    private String previous="";
    private long sent=-100000, start, retryAt;
    private boolean pending,accepted;
    boolean accepted(){return accepted;}
    boolean retrying(){return failures>0;}
    // Keep SDK deadlines even across local card clears and listener rebinds.
    private long limitedUntil,requestedUntil;
    private String reader="",observed="";
    private int page;
    private long settleAt,burstDeadline;
    // The first two lines in a video key are playback state and cleaned title.
    // Artwork and subtitle changes should never make a pause wait behind them.
    private static String transport(String key){
        if(!key.startsWith("Playing\n") && !key.startsWith("Paused\n"))return "";
        int end=key.indexOf('\n',key.indexOf('\n')+1);
        return end<0?key:key.substring(0,end);
    }
    private boolean playbackChange(String key,long from){
        String current=transport(key);
        return !current.isEmpty() && (!current.equals(transport(previous)) || Math.abs(from-start)>=2);
    }
    void sdkWait(long now,long limited,long requested){
        if(limited>0)limitedUntil=Math.max(limitedUntil,now+limited);
        if(requested>0)requestedUntil=Math.max(requestedUntil,now+requested);
    }
    long hold(long now){return Math.max(0,Math.max(limitedUntil,requestedUntil)-now);}
    String notice(long now){
        long left=hold(now);
        if(left==0)return "";
        return (limitedUntil>now?"Discord rate limit":"Discord requested a pause")+" • retry in "+((left+999)/1000)+"s";
    }
    void limited(){
        accepted=false;pending=false;failures=0;retryAt=0;previous="";
    }
    // A changed page within the same chapter waits for a short quiet period.
    // Re-reading the same snapshot must never move the deadline.
    long readingDelay(String key,long from,long now,String chapter,int current){
        if(chapter.isEmpty() || !chapter.equals(reader) || current<=0 || page<=0){
            settleAt=burstDeadline=0;
        }else if(current!=page && !key.equals(observed)){
            if(burstDeadline==0)burstDeadline=now+600;
            settleAt=Math.min(now+140,burstDeadline);
        }
        reader=chapter;page=current;observed=key;
        long wait=mihonDelay(key,from,now);
        if(wait<0){settleAt=burstDeadline=0;return wait;}
        return Math.max(wait,settleAt-now);
    }
    private int failures;
    void clear(){
        previous=reader=observed="";page=0;settleAt=burstDeadline=0;
        accepted=false;pending=false;failures=0;retryAt=0;
    }
    void acknowledge(boolean ok,long now){
        if(!pending) return;
        pending=false;
        accepted=ok;
        if(ok){failures=0;retryAt=0;}
        else{
            failures++;
            retryAt=now+Math.min(30000L,2000L << Math.min(4,failures-1));
        }
    }
    boolean stalled(){return failures>=3;}
    // -1 means no change. Positive delays are revisited against fresh player state.
    long delay(String key,long from,long now){
        return delay(key,from,now,false);
    }
    long delay(String key,long from,long now,boolean thumbnail){
        return schedule(key,from,now,false,thumbnail);
    }
    private long schedule(String key,long from,long now,boolean mihon,boolean thumbnail){
        if(hold(now)>0)return hold(now);
        if(pending && now-sent>=10000) acknowledge(false,now);
        boolean priority=!mihon && playbackChange(key,from);
        boolean changed=priority || Policy.changed(key,previous,from,start,now,sent)
            || (key.startsWith("browse/") && now-sent>=10000)
            || (mihon && accepted && now-sent>=20000);
        if(!changed && (pending || failures==0)) return -1;
        // SDK holds above and failure backoff still apply to every priority update.
        if(mihon || priority)return Math.max(0,retryAt-now);
        while(!attempts.isEmpty() && now-attempts.peekFirst()>=20000) attempts.removeFirst();
        long due=sent+(thumbnail && changed && !pending && failures==0?250:900);
        if(!changed) due=Math.max(due,retryAt);
        if(attempts.size()>=5) due=Math.max(due,attempts.peekFirst()+20000);
        return Math.max(0,due-now);
    }
    long mihonDelay(String key,long from,long now){
        return schedule(key,from,now,true,false);
    }
    void record(String key,long from,long now){
        // Only retain the last five attempts, including priority changes.
        if(attempts.size()==5)attempts.removeFirst();
        attempts.addLast(now);
        markSent(key,from,now);
    }
    void markSent(String key,long from,long now){
        settleAt=burstDeadline=0;
        sent=now;start=from;previous=key;pending=true;accepted=false;
    }
}
