package app.presence;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.Rect;
import android.os.PowerManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.Comparator;

public final class MihonReader extends AccessibilityService {
    private static MihonReader service;
    private static final String PKG="app.mihon";
    private static boolean reader;
    private static String flaggedBook="";
    private static String book="",chapter="";
    private static int window=-1,previousTotal,previousPage;
    private static long pageAt;
    static final class Snapshot {
        String name="",chapter="",category="";
        boolean detail,reading;
        boolean localFlag;
        boolean flagged(){return localFlag || (!name.isEmpty() && name.equalsIgnoreCase(flaggedBook));}
        int page,total;
    }
    static AccessibilityNodeInfo gameRoot(){
        return service!=null && Listener.enabled && Policy.roblox?service.getRootInActiveWindow():null;
    }
    static boolean connected(){return service!=null;}
    private static String pendingTitle="";
    private static long pendingUntil,tappedUntil,awayUntil,openingUntil;
    private static int openingWindow=-1;
    private static long now(){return android.os.SystemClock.elapsedRealtime();}
    private static void rememberTitle(){
        if(book.isEmpty())return;
        pendingTitle=book;
        pendingUntil=now()+30000;
    }
    private static String tapped="",tappedBook="";
    private static void rememberTap(String name){
        if(name.isEmpty() || recentTitle().isEmpty())return;
        tappedBook=recentTitle();tapped=name;
        tappedUntil=android.os.SystemClock.elapsedRealtime()+12000;
    }
    private static void resetWindow(){reader=false;book=chapter="";window=-1;previousTotal=previousPage=0;}
    static void clear(){
        flaggedBook="";openingWindow=-1;openingUntil=awayUntil=0;
        tapped=tappedBook="";tappedUntil=0;resetWindow();pendingTitle="";pendingUntil=0;
    }
    private static void changeWindow(int id,boolean isReader){
        if(window!=id){
            if(reader && !book.isEmpty()){
                pendingTitle=book;
                pendingUntil=now()+3000;
            }
            resetWindow();
            window=id;
        }
        if(isReader)reader=true;
    }
    private static String recentTitle(){
        return android.os.SystemClock.elapsedRealtime()<pendingUntil?pendingTitle:"";
    }
    // Keep the original Android component so an existing Mihon grant can be reused.
    static void route(){
        clear();
        YouTubeScreen.stop();
        MihonReader owner=service;
        if(owner==null)return;
        boolean video=Listener.enabled && Policy.youtube;
        android.accessibilityservice.AccessibilityServiceInfo info=owner.getServiceInfo();
        if(info!=null){
            info.packageNames=Listener.enabled && Policy.roblox?new String[]{Roblox.PKG}:video?(YouTube.selected.isEmpty()?YouTube.PACKAGES.clone():new String[]{YouTube.selected}):new String[]{PKG};
            info.notificationTimeout=video?100:50;
            info.eventTypes=Listener.enabled && (Policy.mihon || video || Policy.roblox)?
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED |
                AccessibilityEvent.TYPE_VIEW_CLICKED | AccessibilityEvent.TYPE_VIEW_SELECTED |
                (video?0:AccessibilityEvent.TYPE_VIEW_SCROLLED):0;
            owner.setServiceInfo(info);
        }
        if(video)YouTubeScreen.start(owner);
    }
    @Override protected void onServiceConnected(){
        service=this;YouTubeScreen.configure(this);route();Listener.wake();
    }
    private void detachReader(){
        if(service==this){service=null;route();Listener.wake();}
    }
    @Override public boolean onUnbind(Intent i){
        detachReader();
        return super.onUnbind(i);
    }
    @Override public void onDestroy(){detachReader();super.onDestroy();}
    @Override public void onInterrupt(){clear();YouTubeScreen.clear();Listener.wake();}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){
        if(service!=this || !Listener.enabled)return;
        if(Policy.youtube){YouTubeScreen.event(e);return;}
        if(!Policy.mihon || !PKG.contentEquals(String.valueOf(e.getPackageName())))return;
        if(e.getEventType()==AccessibilityEvent.TYPE_VIEW_CLICKED && !reader && !recentTitle().isEmpty()){
            String value="";
            for(CharSequence cs:e.getText()){
                value=Policy.chapterTap(String.valueOf(cs));
                if(!value.isEmpty())break;
            }
            if(value.isEmpty()){
                AccessibilityNodeInfo row=e.getSource();
                if(row!=null){
                    try{
                        budget=18;scan(row,0);
                        for(Label label:labels){
                            value=Policy.chapterTap(label.text);
                            if(!value.isEmpty())break;
                        }
                    }finally{labels.clear();row.recycle();}
                }
            }
            rememberTap(value);
        }
        if(e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED){
            String cls=String.valueOf(e.getClassName());
            // The accessibility root may still be the list when ReaderActivity fires.
            // Wait for the new window before consuming the title or tapped chapter.
            if(cls.endsWith("ReaderActivity")){
                openingWindow=e.getWindowId();
                openingUntil=now()+5000;
            }else if(cls.endsWith("MainActivity") && (reader || openingWindow>=0)){
                openingWindow=-1;openingUntil=0;resetWindow();
                pendingTitle="";pendingUntil=0;
            }
            Listener.mihonWindow();
            return;
        }
        if(e.getEventType()==AccessibilityEvent.TYPE_VIEW_CLICKED ||
                e.getEventType()==AccessibilityEvent.TYPE_VIEW_SELECTED)Listener.mihonTap();
        else Listener.wake();
    }
    private static final class Label {
        final String text;
        final Rect bounds;
        boolean wrapped,action;
        Label(String value,Rect r){text=value;bounds=r;}
    }
    private final ArrayList<Label> labels=new ArrayList<>();
    private int budget;
    private Rect libraryScreen;
    private String selectedTab;
    private boolean libraryHeading,ambiguous;
    private void scan(AccessibilityNodeInfo node,int depth){scan(node,depth,false);}
    private void scan(AccessibilityNodeInfo node,int depth,boolean insideTab){
        if(depth>32 || --budget<0 || node.isEditable() || node.isPassword()
            || !PKG.equals(String.valueOf(node.getPackageName())))return;
        String cls=String.valueOf(node.getClassName());
        if(cls.contains("WebView"))return;
        if(node.isVisibleToUser()){
            CharSequence value=node.getText();
            CharSequence description=node.getContentDescription();
            // Only inspect selected controls in the library tab strip. Never infer
            // selection from a click, an arbitrary book label, or a previous window.
            if(libraryScreen!=null){
                Rect b=new Rect();node.getBoundsInScreen(b);
                float unit=getResources().getDisplayMetrics().density;
                float y=(b.centerY()-libraryScreen.top)/unit;
                String label=value!=null && value.length()>0?value.toString():
                    description==null?"":description.toString();
                if(y<104 && label.matches("(?iu)^(library|bibliotheek)$"))libraryHeading=true;
                if(node.isSelected() && b.height()>0 && b.height()<=80*unit
                        && y>=70 && y<=164 && y*unit<libraryScreen.height()*.48)insideTab=true;
                if(insideTab && !label.isEmpty() && !label.matches("[0-9]+")){
                    if(selectedTab!=null && !selectedTab.equals(label))ambiguous=true;
                    selectedTab=label;
                }
            }
            if(description!=null && description.length()<=160){
                String desc=description.toString();
                if(Policy.adultSource(desc) || Policy.explicitTag(desc)){
                    Rect bounds=new Rect();node.getBoundsInScreen(bounds);
                    labels.add(new Label(desc,bounds));
                }
            }
            if(value==null && node.getContentDescription()!=null &&
                (Policy.pages(node.getContentDescription().toString())!=null || Policy.chapterLabel(node.getContentDescription().toString())))value=node.getContentDescription();
            if(value!=null && value.length()<=512){
                Rect r=new Rect();node.getBoundsInScreen(r);
                String raw=value.toString();
                if(raw.indexOf('\n')>=0 && r.height()>=getResources().getDisplayMetrics().density*48
                        && !raw.matches("(?is).*(?:[•·]|\\d+ +(?:hoofdstuk(?:ken)?|chapters?)).*")){
                    String joined=Policy.mangaText(raw);
                    if(!joined.isEmpty()){
                        Label line=new Label(joined,r);line.wrapped=true;
                        line.action=node.isClickable() && node.isLongClickable();labels.add(line);
                    }
                }
                for(String part:raw.split("\n")){
                    String text=Policy.mangaText(part);
                    if(!text.isEmpty()){
                        Label line=new Label(text,r);
                        line.action=node.isClickable() && node.isLongClickable();labels.add(line);
                    }
                }
            }
        }
        for(int i=0;i<node.getChildCount() && budget>0;i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null){try{scan(child,depth+1,insideTab);}finally{child.recycle();}}
        }
    }
    private static boolean missingRoot;
    static boolean canConfirmLibrary(){
        return Policy.allowMihonFallback(missingRoot,service!=null && Listener.enabled && Policy.mihon,
            service!=null && Browsing.enabled(service),
            service==null || service.getSharedPreferences("mihonPrivacy",0).getBoolean("hideExplicit",false),
            reader || now()<openingUntil || !book.isEmpty(),true);
    }
    static Snapshot read(){
        missingRoot=false;
        MihonReader s=service;
        if(s==null || !Listener.enabled || !Policy.mihon)return null;
        if(!s.getSystemService(PowerManager.class).isInteractive() ||
            s.getSystemService(KeyguardManager.class).isKeyguardLocked()){clear();return null;}
        AccessibilityNodeInfo root=s.getRootInActiveWindow();
        if(root==null){missingRoot=true;return null;}
        try{
            // Stop sharing immediately off-app. Keep only a short in-memory
            // handoff so returning to a hidden toolbar can restore the same book.
            if(awayUntil!=0 && now()>=awayUntil)clear();
            if(!PKG.equals(String.valueOf(root.getPackageName()))){
                if(awayUntil==0)awayUntil=now()+30000;
                return null;
            }
            int id=root.getWindowId();
            if(awayUntil!=0 && id!=window && id!=openingWindow)clear();
            awayUntil=0;
            if(now()>=openingUntil)openingWindow=-1;
            boolean opening=openingWindow>=0 && id==openingWindow;
            changeWindow(id,opening);
            Rect screen=new Rect();root.getBoundsInScreen(screen);
            s.libraryScreen=Browsing.enabled(s) && s.getSharedPreferences("mihonPrivacy",MODE_PRIVATE).getBoolean("shareCategory",false)?screen:null;
            s.selectedTab=null;s.libraryHeading=s.ambiguous=false;
            s.budget=300;s.scan(root,0);
            return s.parse(screen);
        }finally{s.labels.clear();s.libraryScreen=null;s.selectedTab=null;root.recycle();}
    }
    private static boolean heading(Label l,Rect screen,float dp,Label old){
        Rect r=l.bounds;
        int top=r.top-screen.top;
        if(top>screen.height()*.33 || r.height()<dp*21)return false;
        if(!Policy.detailTitle(l.text,r.left-screen.left,top,r.width(),screen.width(),dp,l.action)
            || !Policy.mangaHeading(l.text,top,r.centerX()-screen.left,r.height(),screen.width(),screen.height(),dp))return false;
        return old==null || Policy.preferHeading(r.top,r.height(),old.bounds.top,old.bounds.height());
    }
    private Snapshot parse(Rect screen){
        Snapshot out=new Snapshot();
        labels.sort(Comparator.comparingInt((Label l)->l.bounds.top).thenComparingInt(l->l.bounds.left));
        int w=screen.width(),h=screen.height();
        float dp=getResources().getDisplayMetrics().density;
        ArrayList<String> header=new ArrayList<>(),numbers=new ArrayList<>();
        boolean list=false,chapterRow=false,library=false,skipNeighbor=false;
        boolean explicit=false,source=false;
        Label mainTitle=null;
        for(Label l:labels){
            String t=l.text;
            if(Policy.adultSource(t)){source=true;continue;}
            if(Policy.explicitTag(t)){explicit=true;continue;}
            Rect r=l.bounds;
            int x=r.centerX()-screen.left,y=r.centerY()-screen.top;
            if(l.wrapped){
                if(heading(l,screen,dp,mainTitle))mainTitle=l;
                continue;
            }
            if(Policy.chapterCount(t)){list=true;continue;}
            if(y>h*.75 && t.matches("(?iu)^(bibliotheek|library|bladeren|browse|geschiedenis|history)$"))library=true;
            int[] pair=Policy.pages(t);
            if(pair!=null){out.page=pair[0];out.total=pair[1];continue;}
            if(t.matches("[0-9]{1,5}") && (x>w*.81 || x<w*.19 || y>h*.76) && y>h*.18)
                numbers.add(t);
            if(Policy.navigation(t)){
                skipNeighbor=t.matches(".*[:：] *") || !t.matches(".*[:：].+");
                continue;
            }
            if(skipNeighbor){skipNeighbor=false;continue;}
            boolean chapterLine=Policy.chapterLabel(t);
            if(y<dp*126 && !Policy.creatorList(t) && (chapterLine || Policy.plausibleMangaTitle(t))
                    && !header.contains(t))header.add(t);
            if(chapterLine){chapterRow=true;continue;}
            if(heading(l,screen,dp,mainTitle))mainTitle=l;
        }
        out.localFlag=source || explicit;
        if(library){
            if(libraryHeading && !ambiguous && selectedTab!=null)out.category=selectedTab;
            clear();return out;
        }
        if(list || ((source || chapterRow) && mainTitle!=null && !reader && out.total==0
                && (source || mainTitle.action) && window!=openingWindow)){
            reader=false;chapter="";previousTotal=0;
            if(mainTitle!=null){
                String heading=mainTitle.text;
                if(!book.equalsIgnoreCase(heading)){tapped=tappedBook="";tappedUntil=0;}
                book=heading;
            }
            if(out.localFlag && !book.isEmpty())flaggedBook=book;
            rememberTitle();
            out.name=book;out.detail=true;
            out.page=out.total=0;return out;
        }
        if(out.total==0 && numbers.size()==2){
            int[] pair=Policy.pages(numbers.get(0)+"/"+numbers.get(1));
            if(pair!=null){out.page=pair[0];out.total=pair[1];}
        }
        // A scrolled list can lose its chapter-count heading. Keep the
        // existing selection until the reader actually takes over.
        if(!reader && chapterRow && out.total==0 && !book.isEmpty() && window!=openingWindow &&
                !(header.size()==2 && book.equalsIgnoreCase(header.get(0)) && Policy.chapterLabel(header.get(1)))){
            if(out.localFlag && !book.isEmpty())flaggedBook=book;
            rememberTitle();
            out.name=book;out.detail=true;return out;
        }
        if(!reader && out.total==0 && header.size()==2 && Policy.chapterLabel(header.get(1)))reader=true;
        if(!reader && out.total>0 && !recentTitle().isEmpty())reader=true;
        if(!reader && (out.total==0 || header.size()!=2)){
            book=chapter="";out.page=out.total=0;return out;
        }
        openingWindow=-1;openingUntil=0;
        reader=true;out.reading=true;
        if(book.isEmpty())book=recentTitle();
        pendingTitle="";pendingUntil=0;
        String beforeChapter=chapter;
        if(previousTotal>0 && out.total>0 && previousTotal!=out.total)chapter="";
        if(!book.isEmpty() && book.equals(tappedBook) && android.os.SystemClock.elapsedRealtime()<tappedUntil)
            chapter=tapped;
        tapped=tappedBook="";tappedUntil=0;
        int anchor=-1;
        for(int i=0;i<header.size();i++)if(book.equalsIgnoreCase(header.get(i)))anchor=i;
        if(anchor>=0 && anchor+1<header.size()){
            String next=header.get(anchor+1);
            if(header.size()==2 || Policy.chapterLabel(next))chapter=next;
        }else if(header.size()==1 && Policy.chapterLabel(header.get(0))){
            chapter=header.get(0);
        }else if(header.size()==2 && !Policy.chapterLabel(header.get(0))
                && Policy.plausibleMangaTitle(header.get(0))
                && (book.isEmpty() || Policy.chapterLabel(header.get(1)))){
            // A visible reader toolbar is stronger evidence than a carried list title.
            if(!book.equalsIgnoreCase(header.get(0)))previousTotal=previousPage=0;
            book=header.get(0);chapter=header.get(1);
        }else if(header.size()==2 && Policy.chapterLabel(header.get(1))){
            // A chapter-only overlay should not replace the series title.
            chapter=header.get(1);
        }
        if(out.total>0){
            previousTotal=out.total;previousPage=out.page;pageAt=now();
        }else if(previousTotal>0 && now()-pageAt<800 && chapter.equals(beforeChapter)){
            out.total=previousTotal;out.page=previousPage;
        }else previousPage=previousTotal=0;
        if(book.isEmpty())return out;
        if(out.localFlag)flaggedBook=book;
        out.name=book;out.chapter=chapter;
        return out;
    }
}
