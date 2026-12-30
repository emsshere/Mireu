package app.presence;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.util.Arrays;
import java.util.concurrent.Future;

final class Updates {
    private final Main a;
    private final LinearLayout banner,controls;
    private final TextView message;
    private final Button update,dismiss;
    private static final int GOLD=0xffffda8a;
    private boolean foreground,busy,checking,permission,closed;
    private Release offer;
    private Future<?> task;
    private final Runnable periodic=()->check(false);

    Updates(Main activity,LinearLayout column){
        a=activity;
        banner=a.box(false);a.add(column,banner,6);
        banner.setBackground(a.shape(0xff292333,18,0xff806438));a.pad(banner,12,12);
        message=a.label(banner,"",16,GOLD,true,1);
        controls=a.box(true);a.add(banner,controls,10);
        action("Info",false).setOnClickListener(v->info());
        update=action("Update",true);update.setOnClickListener(v->begin());
        dismiss=action("Later",false);dismiss.setOnClickListener(v->{
            a.getPreferences(0).edit().putString("later",offer.tag).apply();
            banner.setVisibility(View.GONE);
        });
        banner.setVisibility(View.GONE);
        UpdateJob.schedule(a);
    }
    private Button action(String title,boolean primary){
        if(controls.getChildCount()>0)a.gap(controls,6);
        Button b=new Button(a);b.setText(title);b.setAllCaps(false);b.setTextSize(14);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setTextColor(primary?Main.PANEL:Main.WHITE);
        a.touch(b,primary?GOLD:0xff40374e,13,0);a.pad(b,3,6);b.setMinimumHeight(a.dp(48));a.put(controls,b,0,-2,1,0);
        return b;
    }
    void resume(){
        foreground=true;
        if(permission){
            permission=false;
            if(a.getPackageManager().canRequestPackageInstalls()){begin();return;}
            toast("Installation access is off. Choose Update to try again.");
        }
        check(false);
    }
    void pause(){foreground=false;a.h.removeCallbacks(periodic);}
    void close(){closed=true;pause();if(task!=null)task.cancel(true);}
    void check(boolean force){
        if(closed || busy || checking){if(force)toast("Update check or download already in progress");return;}
        checking=true;
        if(force)toast("Checking GitHub for updates…");
        task=UpdateJob.worker.submit(()->{
            try{
                Release release=UpdateJob.check(a,force);
                a.h.post(()->{
                    checking=false;
                    if(closed || busy)return;
                    offer=release;
                    boolean show=offer!=null && (force || !offer.tag.equals(a.getPreferences(0).getString("later","")));
                    banner.setVisibility(show?View.VISIBLE:View.GONE);
                    if(show){
                        message.setText("Mireu "+offer.version+" available");
                        if(force && foreground){a.select(0,true);a.scrolls[0].scrollTo(0,0);}
                    }else if(force && foreground)toast("Mireu is up to date");
                    schedule();
                });
            }catch(Exception e){a.h.post(()->{
                checking=false;
                if(force && foreground)toast(e instanceof FileNotFoundException?
                    "No public Mireu release is available yet.":"Couldn’t check GitHub. Try again later.");
                schedule();
            });}
        });
    }
    private void schedule(){
        a.h.removeCallbacks(periodic);
        if(foreground)a.h.postDelayed(periodic,3600000);
    }
    private void toast(String msg){Toast.makeText(a,msg,Toast.LENGTH_LONG).show();}
    private void info(){
        if(offer!=null)new AlertDialog.Builder(a).setTitle("Mireu "+offer.version)
            .setMessage(offer.notes).setPositiveButton("Close",null).show();
    }
    private void begin(){
        if(offer==null || busy || closed)return;
        if(checking){toast("Finishing update check…");return;}
        if(!a.getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(a).setTitle("Allow updates from Mireu")
                .setMessage("Allow Mireu to install apps, then press Back. Android will ask you to confirm the update.")
                .setNegativeButton("Cancel",null).setPositiveButton("Open settings",(d,i)->{
                    try{
                        permission=true;
                        a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));
                    }catch(RuntimeException e){permission=false;toast("Enable Install unknown apps for Mireu in Settings.");}
                }).show();
            return;
        }
        busy=true;dismiss.setEnabled(false);message.setText("Downloading Mireu…");
        Release selected=offer;
        task=UpdateJob.worker.submit(()->{
            File dir=new File(a.getCacheDir(),"updates"),file=new File(dir,"Mireu.apk");
            try{
                if(!dir.isDirectory() && !dir.mkdirs())throw new IOException();
                selected.copy(UpdateJob.download(a,selected),file,percent->a.h.post(()->{
                    if(!closed)message.setText(percent==100?"Verifying update…":"Downloading • "+percent+"%");
                }));
                verify(file,selected);
                a.h.post(()->finish(file));
            }catch(Exception e){file.delete();a.h.post(()->finish(null));}
        });
    }
    private void verify(File file,Release release)throws Exception{
        PackageManager pm=a.getPackageManager();
        PackageInfo here=pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo next=pm.getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(next==null || !here.packageName.equals(next.packageName) ||
           !release.version.equals(next.versionName) || next.getLongVersionCode()<=here.getLongVersionCode() ||
           here.signingInfo==null || next.signingInfo==null)throw new IOException();
        Signature[] trusted=here.signingInfo.getApkContentsSigners();
        if(trusted==null || trusted.length==0 || !Arrays.equals(trusted,next.signingInfo.getApkContentsSigners()))
            throw new IOException();
    }
    private void finish(File file){
        if(closed)return;
        busy=false;dismiss.setEnabled(true);schedule();
        message.setText("Mireu "+offer.version+" available");
        if(!foreground)return;
        if(file==null){toast("Download or verification failed. Nothing installed.");return;}
        try{
            Uri uri=FileProvider.getUriForFile(a,a.getPackageName()+".updates",file);
            a.startActivity(new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(RuntimeException e){toast("Android couldn’t open the installer. Check installation access.");}
    }
}
