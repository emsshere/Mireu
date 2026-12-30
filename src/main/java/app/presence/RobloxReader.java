package app.presence;

import android.os.*;
import java.io.*;
import java.util.concurrent.*;

/** Non-daemon Shizuku UserService. No shell command, PID or path accepted over IPC. */
public final class RobloxReader extends Binder {
    static final String DESCRIPTOR="app.presence.RobloxReader";
    static final int SAMPLE=IBinder.FIRST_CALL_TRANSACTION;
    private static final int DESTROY=16777115;
    private final ExperienceEvents events=new ExperienceEvents();
    private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
    private String pid="";
    public RobloxReader(){attachInterface(null,DESCRIPTOR);}

    @Override protected synchronized boolean onTransact(int what,Parcel in,Parcel out,int flags)
            throws RemoteException {
        if(what==DESTROY){
            timer.shutdownNow();
            System.exit(0);
            return true;
        }
        if(what!=SAMPLE || out==null)return super.onTransact(what,in,out,flags);
        in.enforceInterface(DESCRIPTOR);
        boolean ok=true;
        try{
            boolean home=in.readInt()!=0;
            String next=read(true).trim();
            if(!next.matches("[1-9][0-9]{0,8}"))next="";
            if(!next.equals(pid)){events.reset();pid=next;}
            if(!pid.isEmpty()){
                events.sample(read(false),System.currentTimeMillis(),home);
            }
        }catch(Exception e){
            ok=false;
            pid="";events.reset();
        }
        out.writeNoException();
        out.writeInt(ok?1:0);
        out.writeString(events.place);
        out.writeString(events.universe);
        out.writeInt(events.browsing?1:0);
        out.writeLong(events.generation);
        return true;
    }

    private String read(boolean findPid)throws Exception{
        ProcessBuilder cmd=findPid?new ProcessBuilder("/system/bin/pidof","-s","com.roblox.client"):
            new ProcessBuilder("/system/bin/logcat","-b","main","-d","-v","epoch","--pid="+pid,
                "-t",events.since(System.currentTimeMillis()),"-e","([Pp]lace|[Uu]niverse|roblox[.]com/games/|[Ll]eav|[Ll]eft|[Dd]isconnected|[Rr]eturned to home|[Rr]eturning to app shell|[Gg]ame shutdown|[Ee]xit|[Dd]estroyGameView|[Rr]eturnTo|[Gg]ameShutdown|[Ee]xperience ended|[Jj]oin|[Ss]tartGame|[Gg]ameStarted)");
        java.lang.Process child=cmd.redirectErrorStream(true).start();
        ScheduledFuture<?> timeout=timer.schedule(()->child.destroyForcibly(),4,TimeUnit.SECONDS);
        try(InputStream input=child.getInputStream()){
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buf=new byte[4096];
            for(int n;(n=input.read(buf))!=-1;){
                if(data.size()+n>1048576)throw new IOException();
                data.write(buf,0,n);
            }
            int result=child.waitFor();
            if(findPid && result==1 && data.size()==0)return "";
            if(result!=0)throw new IOException();
            return data.toString("UTF-8");
        }finally{
            timeout.cancel(false);
            child.destroy();
        }
    }
}
