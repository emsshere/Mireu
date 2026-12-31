package app.presence;

import android.os.*;
import java.io.*;
import java.util.concurrent.*;

/** Fixed, read-only query. No app names, activity text or logs returned to Mireu. */
public final class MihonProbe extends Binder {
    static final String TOKEN="app.presence.MihonProbe";
    public MihonProbe(){attachInterface(null,TOKEN);}
    @Override protected boolean onTransact(int code,Parcel in,Parcel out,int flags) throws RemoteException {
        if(code==16777115){System.exit(0);return true;}
        if(code!=FIRST_CALL_TRANSACTION || out==null)return super.onTransact(code,in,out,flags);
        in.enforceInterface(TOKEN);
        boolean main=false;
        try{main=foreground();}catch(Exception ignored){}
        out.writeNoException();
        out.writeInt(main?1:0);
        return true;
    }
    private static boolean foreground() throws Exception {
        java.lang.Process p=new ProcessBuilder("/system/bin/dumpsys","-t","1","activity","activities")
            .redirectErrorStream(true).start();
        try(BufferedReader lines=new BufferedReader(new InputStreamReader(p.getInputStream()))){
            String line;
            boolean found=false;
            while((line=lines.readLine())!=null){
                int signal=Policy.mihonResumed(line);
                if(signal<0)return false;
                if(signal>0)found=true;
            }
            return p.waitFor(200,TimeUnit.MILLISECONDS) && p.exitValue()==0 && found;
        }finally{p.destroyForcibly();}
    }
}
