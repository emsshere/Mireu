package app.presence;

import android.content.*;
import android.os.*;
import java.util.concurrent.*;
import rikka.shizuku.Shizuku;

/** Started only during a missing accessibility root, while Mihon sharing is enabled. */
final class MihonAssist implements ServiceConnection {
    static final int REQUEST=323;
    private static final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    private static MihonAssist current;
    private static long retry;
    private final Shizuku.UserServiceArgs args;
    private IBinder binder;
    private long confirmed=-1,next;
    private boolean pending;
    private final Runnable timeout=()->lost();
    private final Runnable release=()->{if(current==this)stop();};
    static boolean enabled(Context c){return c.getSharedPreferences("mihonPrivacy",0).getBoolean("assist",false);}
    static void enable(Context c,boolean value){
        c.getSharedPreferences("mihonPrivacy",0).edit().putBoolean("assist",value).apply();
        stop();retry=0;Listener.wake();
    }
    static String label(Context c){
        if(!enabled(c))return "Mihon detection • Standard";
        if(!PhoneDetection.granted())return "Mihon • Standard fallback (check Shizuku)";
        return SystemClock.elapsedRealtime()<retry?"Mihon • Standard fallback":"Mihon • Shizuku ready";
    }
    private MihonAssist(Context c){
        args=new Shizuku.UserServiceArgs(new ComponentName(c,MihonProbe.class))
            .daemon(false).processNameSuffix("mihon_probe").version(85).debuggable(false);
    }
    static boolean check(Context c){
        long now=SystemClock.elapsedRealtime();
        if(!enabled(c) || now<retry || !PhoneDetection.granted()){stop();return false;}
        if(current==null){
            current=new MihonAssist(c);
            ui.postDelayed(current.timeout,5000);
            try{Shizuku.bindUserService(current.args,current);}
            catch(RuntimeException e){if(current!=null)current.lost();}
            return false;
        }
        MihonAssist s=current;
        if(s.binder!=null && !s.pending && now>=s.next)s.sample();
        return s.confirmed>=0 && now-s.confirmed<1300;
    }
    static void stop(){
        MihonAssist s=current;current=null;
        if(s==null)return;
        ui.removeCallbacks(s.timeout);ui.removeCallbacks(s.release);
        try{Shizuku.unbindUserService(s.args,s,true);}catch(RuntimeException ignored){}
    }
    private void lost(){
        if(current!=this)return;
        stop();retry=SystemClock.elapsedRealtime()+10000;Listener.wake();
    }
    public void onServiceDisconnected(ComponentName name){lost();}
    public void onServiceConnected(ComponentName name,IBinder remote){
        if(current!=this || binder!=null)return;
        binder=remote;ui.removeCallbacks(timeout);Listener.wake();
        ui.postDelayed(release,4000);
    }
    private void sample(){
        pending=true;
        long started=SystemClock.elapsedRealtime();
        next=started+900;
        ui.removeCallbacks(release);ui.postDelayed(release,4000);
        ui.postDelayed(timeout,2500);
        io.execute(()->{
            Parcel in=Parcel.obtain(),out=Parcel.obtain();
            try{
                in.writeInterfaceToken(MihonProbe.TOKEN);
                if(!binder.transact(IBinder.FIRST_CALL_TRANSACTION,in,out,0))throw new RemoteException();
                out.readException();boolean main=out.readInt()==1;
                ui.post(()->{
                    if(current!=this)return;
                    pending=false;ui.removeCallbacks(timeout);
                    confirmed=main?started:-1;
                    if(!main)next=SystemClock.elapsedRealtime()+4000;
                    Listener.wake();
                });
            }catch(Exception e){ui.post(this::lost);}
            finally{in.recycle();out.recycle();}
        });
    }
}
