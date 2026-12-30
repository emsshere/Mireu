package app.presence;

import android.app.*;
import android.content.*;
import android.os.*;

public final class Sharing extends Service {
    private static final String CHANNEL="sharing", STOP="app.presence.STOP";
    private static Sharing current;

    static boolean notificationBlocked(Context a){
        NotificationManager nm=a.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return !nm.areNotificationsEnabled() ||
            (channel!=null && channel.getImportance()==NotificationManager.IMPORTANCE_NONE);
    }
    static boolean batteryExempt(Context c){
        PowerManager power=c.getSystemService(PowerManager.class);
        return power!=null && power.isIgnoringBatteryOptimizations(c.getPackageName());
    }
    static boolean ready(Context c){return ready(c,batteryExempt(c));}
    static boolean ready(Context c,boolean battery){
        return (!Policy.needsDetection() || MihonReader.connected()) && Policy.ready(Listener.active!=null,!notificationBlocked(c),Browsing.granted(c),battery,!Bridge.account.isEmpty());
    }
    static String missing(Context c){
        if(notificationBlocked(c))return "Sharing notifications disabled";
        if(!Browsing.granted(c))return "Usage access unavailable";
        if(!batteryExempt(c))return "Battery optimization is on";
        if(Policy.needsDetection() && !MihonReader.connected())return "Activity detection disconnected";
        return "";
    }
    static boolean begin(Activity a){
        if(!ready(a)) return false;
        try{
            a.startForegroundService(new Intent(a,Sharing.class));
            return true;
        }catch(RuntimeException e){
            Listener.lastStop=Listener.result="Cannot start background sharing • "+e.getClass().getSimpleName();
            return false;
        }
    }
    static void end(){
        if(current!=null){
            current.stopForeground(STOP_FOREGROUND_REMOVE);
            current.stopSelf();
            current=null;
        }
    }
    public IBinder onBind(Intent intent){return null;}
    public int onStartCommand(Intent intent,int flags,int id){
        current=this;
        if(intent==null || STOP.equals(intent.getAction()) || !Listener.enabled){
            Listener.stopSharing();
            return START_NOT_STICKY;
        }
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Discord sharing",NotificationManager.IMPORTANCE_LOW));
            PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Main.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
            PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Sharing.class)
                .setAction(STOP),PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder builder=new Notification.Builder(this,CHANNEL)
                .setContentTitle(Policy.source()+" sharing is on")
                .setContentText("Sharing stays on after you close the app")
                .setSmallIcon(R.drawable.mireu).setContentIntent(open)
                .setOngoing(true).setShowWhen(false)
                .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"Stop sharing",stop).build());
            if(Build.VERSION.SDK_INT>=31)
                builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
            startForeground(52,builder.build());
        }catch(RuntimeException e){
            Listener.fail("Background sharing unavailable • "+e.getClass().getSimpleName());
        }
        return START_NOT_STICKY;
    }
    // Removing the UI task leaves this foreground service and the linked session running.
    public void onDestroy(){
        if(current==this){current=null;Listener.fail("Android ended the sharing service");}
        super.onDestroy();
    }
}
