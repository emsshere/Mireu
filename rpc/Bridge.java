package app.presence;
import android.app.Activity;
import android.os.*;
import java.nio.charset.StandardCharsets;
import com.discord.socialsdk.DiscordSocialSdkInit;
final class Bridge {
    static final boolean available=true;
    private static final Handler handler=new Handler(Looper.getMainLooper());
    static boolean ready,busy,saved;
    static String connectionError="";
    private static SessionStore store;
    private static boolean running,storageError;
    private static int retries;
    private static native void restore(long app,long expected,byte[] token);
    private static native byte[] rotated();
    private static native long savedId();
    static String account="";
    private static long deadline;
    private static native void login(long app);
    private static native void logout();
    private static native String identity();
    static native String avatarUrl();
    private static native void publish(byte[][] data,int type,long start,long end);
    private static native int pump();
    private static native long takeWait(boolean limited);
    private static native void remove();
    private static native long authDelay();
    private static boolean visible,waiting;
    private static long retryAt,authUntil;
    private static final Runnable retry=Bridge::checkSaved;
    static void visible(boolean shown){
        visible=shown;
        if(shown && waiting)checkSaved();
    }
    private static void checkSaved(){
        handler.removeCallbacks(retry);
        if(!waiting || !running || !ready || !saved || storageError || !account.isEmpty())return;
        if(!visible && !Listener.enabled)return; // onResume rechecks the deadline
        long left=retryAt-SystemClock.elapsedRealtime();
        if(left>0){handler.postDelayed(retry,left);return;}
        startSaved();
    }
    private static void scheduleRecovery(long now,long requested){
        long delay=Policy.reconnectDelay(retries,requested);
        retries=Math.min(6,retries+1);
        authUntil=Math.max(authUntil,now+requested);
        retryAt=now+delay;
        busy=waiting=true;
        Listener.result="Discord offline • retrying automatically";
        checkSaved();
    }
    static String retryNote(){
        if(!waiting)return "";
        long seconds=Math.max(1,(retryAt-SystemClock.elapsedRealtime()+999)/1000);
        return "Next connection check in "+seconds+"s";
    }
    private static final Runnable callbacks=new Runnable(){
        public void run(){
            int status=pump();
            Listener.sdkWait(takeWait(true),takeWait(false));
            String who=identity();
            if("!".equals(who)){
                if(Listener.enabled)Listener.lastStop="Discord account mismatch";
                disconnect();
                Listener.result=connectionError="Account mismatch • sharing stopped";
                return;
            }
            byte[] updated=rotated();
            if(updated!=null){
                try{
                    store.save(savedId(),updated);
                    saved=true;storageError=false;
                }catch(Exception e){
                    storageError=true;
                }finally{java.util.Arrays.fill(updated,(byte)0);}
            }
            long now=SystemClock.elapsedRealtime();
            if(who==null || who.isEmpty()){
                if(!account.isEmpty()){
                    account="";busy=true;
                    Listener.suspendCard();
                    Listener.result="Connection lost • reconnecting…";
                    deadline=now+30000;
                }
                if(who==null || now>=deadline){
                    long requested=authDelay();
                    logout();
                    if(saved && !storageError && requested>=0){
                        scheduleRecovery(now,requested);
                    }else{
                        busy=false;
                        Listener.fail("Discord sign-in required");
                        Listener.result=connectionError=saved?"Saved session unavailable • forget the account and sign in again":"Sign-in failed • try again";
                    }
                    return;
                }
            }else if(busy){
                connectionError="";account=who;busy=false;retries=0;
                Listener.wake();
                Listener.result=Listener.enabled?"Reconnected • waiting for playback":"Connected • sharing off";
            }
            if(Listener.enabled && status!=0 && !busy){
                Listener.acknowledge(status);
            }
            handler.postDelayed(this,Listener.enabled || busy?150:500);
        }
    };
    private static long nextRecovery;
    static boolean recover(){
        long now=SystemClock.elapsedRealtime();
        if(!saved || storageError || busy || account.isEmpty() || now<nextRecovery) return false;
        nextRecovery=now+120000;
        handler.removeCallbacks(callbacks);
        Listener.suspendCard();
        account="";
        logout();
        retries=0;
        startSaved();
        return true;
    }
    static String note(){
        if(storageError) return " • saved login unavailable";
        if(!account.isEmpty()) return saved?" • saved":" • this session only";
        return "";
    }
    static void init(Activity activity){
        try {
            System.loadLibrary("discord_partner_sdk");
            System.loadLibrary("presence");
            DiscordSocialSdkInit.setEngineActivity(activity);
            ready=true;
            if(!running){
                running=true;
                store=new SessionStore(activity);
                retries=0;
                startSaved();
            }
        }catch(LinkageError|RuntimeException e){
            Listener.result="SDK initialization failed • "+e.getClass().getSimpleName();
        }
    }
    private static void startSaved(){
        handler.removeCallbacks(retry);
        waiting=false;
        long remaining=authUntil-SystemClock.elapsedRealtime();
        if(remaining>0 && saved && !storageError){
            busy=waiting=true;retryAt=authUntil;checkSaved();return;
        }
        connectionError="";
        SessionStore.Grant grant;
        try{grant=store.load();}
        catch(Exception e){
            saved=true;busy=false;storageError=true;
            Listener.fail("Saved Discord account unavailable");
            Listener.result=connectionError="Cannot unlock saved login • retry or forget account";
            return;
        }
        saved=grant!=null;
        if(!saved){
            busy=false;Listener.fail("No saved Discord account");return;
        }
        storageError=false;
        busy=true;
        Listener.result="Reconnecting to Discord…";
        deadline=SystemClock.elapsedRealtime()+45000;
        try{restore(Listener.id,grant.id,grant.token);}
        finally{java.util.Arrays.fill(grant.token,(byte)0);}
        handler.post(callbacks);
    }
    static void connect(){
        if(!ready || busy || !account.isEmpty()) return;
        connectionError="";
        running=true;
        retries=0;
        if(saved){startSaved();return;}
        busy=true;
        Listener.result="Authorize in Discord…";
        deadline=SystemClock.elapsedRealtime()+180000;
        login(Listener.id);
        handler.post(callbacks);
    }
    static void close(){
        Listener.stopSharing();
        handler.removeCallbacks(callbacks);
        handler.removeCallbacks(retry);
        waiting=false;retryAt=0;
        connectionError="";busy=false;account="";
        if(ready) logout();
        running=false;
    }
    static void disconnect(){
        close();
        running=true;
        storageError=saved=store!=null && !store.forget();
        Listener.result=saved?"Unable to forget login • try again":"Signed out • sharing off";
    }
    static void send(RpcProfile.Card card){
        if(account.isEmpty()) return;
        Listener.result="Sending update…";
        publish(card.payload(),card.type,card.start,card.end);
    }
    static void clear(){if(ready) remove();}
}
