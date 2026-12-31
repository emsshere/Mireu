package app.presence;

import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.Toast;
import java.util.concurrent.*;
import rikka.shizuku.Shizuku;

/** Shizuku authorization is separate from the user's choice to share Roblox. */
final class PhoneDetection implements ServiceConnection {
    static final String MANAGER="moe.shizuku.privileged.api";
    private static final int REQUEST=322;
    private static final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    private static PhoneDetection current;
    private static long retryAt;
    private static String last="";
    static boolean browsing;
    private static Context app;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("gameDetection",0);}
    static boolean enabled(Context c){return prefs(c).getBoolean("shizuku",false);}
    static void init(Context c){
        if(app!=null)return;
        app=c.getApplicationContext();
        Shizuku.addRequestPermissionResultListener((code,result)->{
            if(code==MihonAssist.REQUEST){
                if(result==PackageManager.PERMISSION_GRANTED)MihonAssist.enable(app,true);
                else toast("Mihon will use standard detection");
                return;
            }
            if(code!=REQUEST)return;
            if(result==PackageManager.PERMISSION_GRANTED)enable(app);
            else toast("Access denied • allow Mireu in Shizuku’s authorized apps");
        });
        Shizuku.addBinderDeadListener(()->{
            MihonAssist.stop();
            if(current!=null)current.lost("Start Shizuku to reconnect");
        });
        Shizuku.addBinderReceivedListener(()->{retryAt=0;last="";Listener.wake();});
        if(prefs(app).contains("port"))io.execute(()->{
            try{
                java.security.KeyStore store=java.security.KeyStore.getInstance("AndroidKeyStore");
                store.load(null);
                store.deleteEntry("wadb.MireuRoblox");
                prefs(app).edit().remove("port").apply();
            }catch(Exception ignored){}
        });
    }
    static boolean available(){
        try{return Shizuku.pingBinder() && !Shizuku.isPreV11() && Shizuku.getVersion()>=12;}
        catch(RuntimeException e){return false;}
    }
    static boolean granted(){
        try{return available() && Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED;}
        catch(RuntimeException e){return false;}
    }
    static String label(Context c){
        if(!enabled(c))return "Set up Shizuku";
        if(!available())return "Start Shizuku";
        if(!granted())return "Allow Mireu in Shizuku";
        return last.isEmpty()?"Shizuku • ready":last;
    }
    private static void toast(String message){Toast.makeText(app,message,Toast.LENGTH_LONG).show();}
    private static void enable(Context c){
        prefs(c).edit().putBoolean("shizuku",true).apply();
        last="";retryAt=0;
        toast("Shizuku enabled • join a game after starting sharing");
        Listener.wake();
    }
    static void authorize(Context c){
        init(c);
        try{
            if(granted())enable(c);
            else if(!available())toast("Start or update Shizuku first");
            else if(Shizuku.shouldShowRequestPermissionRationale())
                toast("In Shizuku, open Authorized applications and allow Mireu");
            else Shizuku.requestPermission(REQUEST);
        }catch(RuntimeException e){toast("Open Shizuku and check Mireu’s access");}
    }
    static void disable(Context c){
        prefs(c).edit().putBoolean("shizuku",false).apply();
        stop();last="";
    }

    private final Shizuku.UserServiceArgs args;
    private IBinder remote;
    private long away=-1,epoch=-1;
    private int sequence;
    private boolean checkingReturn;
    private final Runnable expire=()->{
        if(current==this && away>=0){stop();Roblox.leave();}
    };
    static void background(){
        PhoneDetection s=current;
        if(s==null || s.remote==null || s.epoch<0){
            stop();Roblox.leave();return;
        }
        if(s.away>=0)return;
        s.away=SystemClock.elapsedRealtime();
        s.sequence++;
        ui.removeCallbacks(s.poll);ui.removeCallbacks(s.timeout);
        ui.postDelayed(s.expire,ExperienceEvents.RETURN_WINDOW);
    }
    static boolean suspended(){return current!=null && current.away>=0;}
    static boolean recovering(){return current!=null && current.checkingReturn;}
    private final Runnable timeout=()->lost("Shizuku • connection timed out");
    private final Runnable poll=this::sample;
    private PhoneDetection(Context c){
        args=new Shizuku.UserServiceArgs(new ComponentName(c,RobloxReader.class))
            .daemon(false).processNameSuffix("roblox_reader").version(80).debuggable(false);
    }
    static void foreground(Context c){
        if(!enabled(c))return;
        init(c);
        PhoneDetection s=current;
        if(s!=null && s.away>=0){
            if(SystemClock.elapsedRealtime()-s.away>=ExperienceEvents.RETURN_WINDOW || !granted()){
                stop();Roblox.leave();
            }else{
                ui.removeCallbacks(s.expire);s.away=-1;
                s.checkingReturn=true;
                ui.post(s.poll);
                return;
            }
        }
        if(current!=null || SystemClock.elapsedRealtime()<retryAt || !granted())return;
        current=new PhoneDetection(c);
        last="Connecting to Shizuku…";
        ui.postDelayed(current.timeout,12000);
        try{Shizuku.bindUserService(current.args,current);}
        catch(RuntimeException e){if(current!=null)current.lost("Shizuku • retrying");}
    }
    static void stop(){
        PhoneDetection old=current;
        current=null;browsing=false;retryAt=0;
        if(old==null)return;
        ui.removeCallbacks(old.expire);ui.removeCallbacks(old.timeout);ui.removeCallbacks(old.poll);
        if(last.startsWith("Connecting"))last="";
        try{Shizuku.unbindUserService(old.args,old,true);}catch(RuntimeException ignored){}
    }
    private void lost(String message){
        if(current!=this)return;
        stop();last=message;retryAt=SystemClock.elapsedRealtime()+8000;
        Roblox.signal("0","0",SystemClock.elapsedRealtime());Listener.wake();
    }
    public void onServiceConnected(ComponentName name,IBinder service){
        if(current!=this || remote!=null)return;
        ui.removeCallbacks(timeout);remote=service;
        ui.post(poll);
    }
    public void onServiceDisconnected(ComponentName name){lost("Shizuku • reconnecting");}
    private void sample(){
        if(current!=this)return;
        if(!granted()){lost("Shizuku • check permission");return;}
        if(away>=0)return;
        boolean home=Roblox.homeVisible(SystemClock.elapsedRealtime());
        int ticket=++sequence;
        IBinder service=remote;
        ui.postDelayed(timeout,12000);
        io.execute(()->{
            Parcel input=Parcel.obtain(),out=Parcel.obtain();
            try{
                input.writeInterfaceToken(RobloxReader.DESCRIPTOR);
                input.writeInt(home?1:0);
                if(!service.transact(RobloxReader.SAMPLE,input,out,0))throw new RemoteException();
                out.readException();
                if(out.readInt()!=1)throw new RemoteException();
                String place=out.readString(),universe=out.readString();
                boolean left=out.readInt()==1;
                long observed=out.readLong();
                ui.post(()->{
                    if(current!=this || ticket!=sequence)return;
                    checkingReturn=false;
                    ui.removeCallbacks(timeout);
                    boolean empty="".equals(place) && "".equals(universe);
                    boolean continuous=epoch==observed;
                    epoch=observed;
                    if(!Roblox.confirmed(empty?"0":place,empty?"0":universe,SystemClock.elapsedRealtime(),continuous)){
                        lost("Invalid game information");return;
                    }
                    browsing=left && empty;
                    last=browsing?"Shizuku • on mobile":empty?"Shizuku • waiting for game":"Shizuku • game detected";
                    Listener.wake();ui.postDelayed(poll,2000);
                });
            }catch(Exception e){ui.post(()->{if(ticket==sequence)lost("Shizuku • unable to read game events");});}
            finally{input.recycle();out.recycle();}
        });
    }
}
