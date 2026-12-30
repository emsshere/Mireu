package app.presence;

import android.content.Context;
import android.os.*;
import android.view.accessibility.*;

// Do not inspect event text, editable values, search results or video labels.
final class YouTubeScreen {
    private final MihonReader owner;
    private YouTubeScreen(MihonReader owner){
        this.owner=owner;
        thread.start();worker=new Handler(thread.getLooper());
    }
    private static YouTubeScreen service;
    private static final Handler ui=new Handler(Looper.getMainLooper());
    private final HandlerThread thread=new HandlerThread("Mireu-YouTube");
    private final Handler worker;
    private boolean pending;
    private volatile int generation;
    static String pkg="",state=YouTube.UNKNOWN;
    static long changed,checked;
    static boolean background;
    static void configure(Context c){
        YouTube.selected=Studio.prefs(c,3).getString("package","");
    }
    static void start(MihonReader owner){
        stop();
        service=new YouTubeScreen(owner);
    }
    static void stop(){
        clear();
        YouTubeScreen old=service;
        service=null;
        if(old!=null)old.thread.quitSafely();
    }
    static void clear(){
        if(service!=null){service.generation++;service.pending=false;}
        pkg="";state=YouTube.UNKNOWN;changed=checked=0;background=false;
    }
    static void event(AccessibilityEvent e){
        YouTubeScreen s=service;
        if(s==null)return;
        if(!Policy.youtube || !Listener.enabled || e.getPackageName()==null ||
                !YouTube.accepts(e.getPackageName().toString()))return;
        if(e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED){
            s.generation++;s.pending=false;
            state=YouTube.UNKNOWN;checked=0;background=false;
        }
        poll();
    }
    static void poll(){
        YouTubeScreen s=service;
        if(s==null || s.pending || !Policy.youtube || !Listener.enabled)return;
        s.pending=true;
        int ticket=s.generation;
        long delay=Math.max(0,checked+240-SystemClock.elapsedRealtime());
        s.worker.postDelayed(()->{
            if(ticket!=s.generation || !Listener.enabled || !Policy.youtube)return;
            String name="",page=YouTube.UNKNOWN;
            boolean away=false;
            try{
                AccessibilityNodeInfo root=s.owner.getRootInActiveWindow();
                if(root!=null){
                    String active=String.valueOf(root.getPackageName());
                    if(YouTube.accepts(active)){
                        name=active;
                        YouTube.Screen scan=new YouTube.Screen();
                        if(visit(root,active,scan,0,new int[]{220},false))page=scan.state();
                    }else away=true;
                }else away=!s.owner.getSystemService(PowerManager.class).isInteractive();
            }catch(RuntimeException ignored){}
            final String app=name,result=page;
            final boolean outside=away;
            ui.post(()->{
                if(service!=s || ticket!=s.generation)return;
                s.pending=false;
                if(!Listener.enabled || !Policy.youtube)return;
                checked=SystemClock.elapsedRealtime();
                if(!pkg.equals(app)||!state.equals(result)||background!=outside){
                    pkg=app;state=result;background=outside;changed=checked;
                    Listener.wake();
                }
            });
        },delay);
    }
    private static boolean visit(AccessibilityNodeInfo node,String app,YouTube.Screen scan,int depth,int[] budget,boolean nav){
        if(depth>32 || --budget[0]<0)return false;
        if(!app.equals(String.valueOf(node.getPackageName())))return true;
        if(node.isEditable() || node.isPassword()){
            if(node.isEditable() && node.isVisibleToUser())scan.search=true;
            return true;
        }
        String id=node.getViewIdResourceName();
        id=id==null?"":id.substring(id.lastIndexOf('/')+1);
        nav|=id.equals("pivot_bar");
        if(node.isVisibleToUser()){
            scan.see(id,node.isSelected());
            if(nav && node.isSelected() && node.getContentDescription()!=null)
                scan.tab(node.getContentDescription().toString());
        }
        if(scan.shorts || scan.ad)return true;
        int count=node.getChildCount();
        for(int i=0;i<count;i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null && !visit(child,app,scan,depth+1,budget,nav))return false;
        }
        return true;
    }
}
