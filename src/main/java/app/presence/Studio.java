package app.presence;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Studio {
    static void open(Main a,String link){
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE));}
        catch(RuntimeException e){Toast.makeText(a,"No app could open this link.",Toast.LENGTH_SHORT).show();}
    }
    static SharedPreferences prefs(Context c,int app){return c.getSharedPreferences("rpc."+RpcProfile.APPS[app],0);}
    static RpcProfile load(Context c,int app){
        SharedPreferences p=prefs(c,app);
        RpcProfile r=RpcProfile.defaults(app);
        for(int i=0;i<r.fields.length;i++)r.fields[i]=p.getString("f"+i,r.fields[i]);
        r.findIt=p.getBoolean("findIt",true);
        r.thumbnail=p.getBoolean("coverArt",true);
        r.type=app==3?0:p.getInt("type",app==4?1:0);
        if(app==3){
            r.fields[0]=p.getString("f0","YouTube");
            r.findIt=p.getBoolean("ytButtons",r.findIt && p.getBoolean("ytChannel",true));
            r.creator=p.getBoolean("ytCreator",true);
            r.thumbnail=p.getBoolean("ytThumbnail",true);
        }
        r.badgeUrl=p.getString("badgeUrl","");
        r.badgeText=p.getString("badgeText","");
        r.time=p.getBoolean("time",true);r.badge=p.getBoolean("badge",true);
        return r;
    }
    static void choose(Main a){
        new AlertDialog.Builder(a).setTitle("Customize Discord activity")
            .setItems(RpcProfile.APPS,(dialog,i)->new Studio(a,i)).setNegativeButton("Cancel",null).show();
    }
    final Main a;
    final int app;
    final Dialog dialog;
    private LinearLayout form;
    final LinearLayout[] panels=new LinearLayout[5];
    final Switch hideExplicit,shareCategory;
    final SharedPreferences privacy;
    final Button editMode,viewMode;
    final TextView hint,addButton;
    final TypeIcon typeEye;
    final LinearLayout settingsPanel;
    private ScrollView sideSettings,previewPane;
    boolean editing=true;
    Sheet sheet;
    void focusError(int i){edit(Policy.studioSection(i),i);}
    final EditText[] fields=new EditText[8];
    final Button[] actions=new Button[2];

    final CheckBox time,badge;
    CheckBox ytCreator,ytThumb;
    final Switch findIt;
    final TextView findStatus;
    final TextView[] errors=new TextView[8];
    final String[] targets={"",""};
    final TextView heading,title,sub,branding,clock,warning,caption;
    final ImageView cover;
    final FrameLayout artBox;
    final ImageView badgePreview;
    final TouchDelegate badgeTouch;
    final LinearLayout stamps;
    final TextView elapsed,totalTime;
    String badgeUrl="",badgeText="",requestedBadge="";
    int badgeRequest;
    final ProgressBar progress;
    final Button save;
    final String[] examples;
    int type,example;
    Bitmap custom;
    String loaded="";
    boolean ready;
    static final class TypeIcon extends View {
        int kind;
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        TypeIcon(Main a){
            super(a);pen.setColor(Main.LILAC);pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.8f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
            a.touch(this,0xff343242,14,0);
        }
        protected void onDraw(Canvas c){
            super.onDraw(c);c.save();c.scale(getWidth()/44f,getHeight()/44f);c.translate(10,10);
            Path path=new Path();
            if(kind==0){
                path.moveTo(1,12);path.cubicTo(6,2,18,2,23,12);path.cubicTo(18,22,6,22,1,12);
                c.drawPath(path,pen);c.drawCircle(12,12,3,pen);
            }else if(kind==1){
                path.moveTo(7,6);path.lineTo(17,6);path.quadTo(21,6,22,17);
                path.quadTo(22,22,16,16);path.lineTo(8,16);path.quadTo(2,22,2,17);
                path.quadTo(3,6,7,6);c.drawPath(path,pen);
                c.drawLine(6,11,10,11,pen);c.drawLine(8,9,8,13,pen);
                c.drawPoint(15,12,pen);c.drawPoint(18,10,pen);
            }else if(kind==2){
                c.drawArc(3,3,21,21,180,180,false,pen);
                c.drawRoundRect(3,12,7,20,2,2,pen);c.drawRoundRect(17,12,21,20,2,2,pen);
            }else{
                path.moveTo(6,3);path.lineTo(18,3);path.quadTo(18,15,12,15);
                path.quadTo(6,15,6,3);c.drawPath(path,pen);
                c.drawArc(2,5,12,12,90,180,false,pen);c.drawArc(12,5,22,12,-90,180,false,pen);
                c.drawLine(12,15,12,21,pen);c.drawLine(8,21,16,21,pen);
            }
            c.restore();
        }
    }
    // A single transition for every editor, including Back and outside taps.
    final class Sheet extends Dialog {
        final FrameLayout overlay;
        final LinearLayout panel;
        boolean closing,finished;
        float startY;
        Sheet(){
            super(Studio.this.a,android.R.style.Theme_Material_NoActionBar);
            overlay=new FrameLayout(a);
            overlay.setBackgroundColor(0x80000000);
            overlay.setOnClickListener(v->cancel());
            panel=a.box(false);panel.setClickable(true);
            panel.setPadding(a.dp(16),0,a.dp(16),a.dp(12));
            android.graphics.drawable.GradientDrawable surface=a.shape(
                a.backdrop()==Color.BLACK?Color.BLACK:Main.PANEL,22,Main.LINE);
            float radius=a.dp(22);
            surface.setCornerRadii(new float[]{radius,radius,radius,radius,0,0,0,0});
            panel.setBackground(surface);
            overlay.addView(panel,a.layout.split?
                new FrameLayout.LayoutParams(a.dp(Math.min(530,a.getResources().getConfiguration().screenWidthDp/2-24)),-2,Gravity.BOTTOM|Gravity.END):
                new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
            FrameLayout grip=new FrameLayout(a);a.put(panel,grip,-1,28,0,0);
            View line=new View(a);line.setBackground(a.shape(0xff62697b,3,0));
            grip.addView(line,new FrameLayout.LayoutParams(a.dp(38),a.dp(4),Gravity.CENTER));
            grip.setOnTouchListener((v,e)->{
                if(closing)return true;
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        panel.animate().cancel();startY=e.getRawY()-panel.getTranslationY();return true;
                    case MotionEvent.ACTION_MOVE:
                        panel.setTranslationY(Math.max(0,e.getRawY()-startY));return true;
                    case MotionEvent.ACTION_UP:
                        if(panel.getTranslationY()>Math.min(panel.getHeight()*.25f,a.dp(96))){cancel();return true;}
                        break;
                    case MotionEvent.ACTION_CANCEL:break;
                    default:return true;
                }
                if(a.animate())panel.animate().translationY(0).setDuration(180).start();
                else panel.setTranslationY(0);
                return true;
            });
            setContentView(overlay);
            Window w=getWindow();
            w.setWindowAnimations(0);w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            insets(w,overlay,0);
        }
        void present(){
            sheet=this;
            boolean motion=a.animate();
            if(motion)overlay.setAlpha(0f);
            if(motion)panel.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){
                @Override public void onLayoutChange(View view,int l,int t,int r,int b,int oldL,int oldT,int oldR,int oldB){
                    if(b<=t)return;
                    view.removeOnLayoutChangeListener(this);
                    if(closing || !isShowing())return;
                    panel.setTranslationY(b-t+overlay.getPaddingBottom());
                    overlay.animate().alpha(1f).setDuration(210).start();
                    panel.animate().translationY(0).setDuration(280)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f)).start();
                }
            });
            show();getWindow().setLayout(-1,-1);
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event){
            return closing || super.dispatchTouchEvent(event);
        }
        @Override public void cancel(){closeSheet(true);}
        @Override public void dismiss(){
            if(finished){super.dismiss();return;}
            closeSheet(false);
        }
        void finishSheet(boolean discard){
            if(finished)return;
            finished=true;
            if(discard)super.cancel();else super.dismiss();
        }
        void closeSheet(boolean discard){
            if(closing)return;
            closing=true;
            if(!a.animate() || !dialog.isShowing() || !isShowing() || !panel.isLaidOut()){
                finishSheet(discard);return;
            }
            overlay.animate().cancel();panel.animate().cancel();
            overlay.animate().alpha(0f).setDuration(240).start();
            panel.animate().translationY(panel.getHeight()+overlay.getPaddingBottom())
                .setDuration(250).setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(()->finishSheet(discard)).start();
        }
    }
    void picker(boolean activity){
        if(sheet!=null)return;
        Sheet popup=new Sheet();
        LinearLayout row=a.box(true);a.add(popup.panel,row,0);
        a.put(row,a.text(activity?"Activity type":"Preview activity",18,Main.WHITE,true),0,-2,1,0);
        TextView cancel=a.text("Cancel",14,Main.LILAC,true);
        cancel.setGravity(Gravity.CENTER);a.put(row,cancel,60,48,0,0);
        cancel.setOnClickListener(v->popup.cancel());
        ScrollView list=new ScrollView(a);a.add(popup.panel,list,4);
        LinearLayout choices=a.box(false);list.addView(choices);
        String[] options=activity?RpcProfile.TYPES:examples;
        for(int i=0;i<options.length;i++){
            int n=i;boolean selected=(activity?type:example)==i;
            LinearLayout item=a.box(true);a.add(choices,item,4);a.pad(item,10,5);
            item.setMinimumHeight(a.dp(52));item.setFocusable(true);item.setSelected(selected);
            a.touch(item,selected?0xff193936:0,14,selected?0xff36766a:0);
            if(activity){
                TypeIcon mark=new TypeIcon(a);mark.kind=n;a.put(item,mark,36,36,0,0);a.gap(item,10);
            }
            a.put(item,a.text(options[i],15,selected?Main.MINT:Main.WHITE,true),0,-2,1,0);
            if(selected)a.put(item,a.text("✓",18,Main.MINT,true),-2,-2,0,0);
            item.setOnClickListener(v->{if(activity)type=n;else example=n;refresh();popup.dismiss();});
        }
        popup.setOnDismissListener(x->sheet=null);
        popup.present();
    }
    void chooseType(){
        if(!editing)return;
        if(app==3){Toast.makeText(a,"YouTube always uses Watching.",Toast.LENGTH_SHORT).show();return;}
        picker(true);
    }
    void revealEditor(EditText field){
        if(!field.isShown() || !field.hasFocus())return;
        field.requestRectangleOnScreen(new Rect(0,0,field.getWidth(),field.getHeight()+a.dp(52)),true);
    }
    void edit(int section,int focus){
        if(!editing || sheet!=null)return;
        String[] names={"Display name","Activity title","Subtitle","Artwork","Custom buttons"};
        int last=section==4?7:section;
        String[] before=new String[8];
        for(int i=section;i<=last;i++)before[i]=fields[i].getText().toString();
        Sheet popup=new Sheet();
        LinearLayout panel=popup.panel;
        LinearLayout head=a.box(true);a.add(panel,head,0);
        TextView cancel=a.text("Cancel",14,Main.SOFT,false);
        cancel.setGravity(Gravity.CENTER_VERTICAL);a.put(head,cancel,60,48,0,0);
        cancel.setOnClickListener(v->popup.cancel());
        TextView name=a.text(names[section],16,Main.WHITE,true);name.setGravity(Gravity.CENTER);
        a.put(head,name,0,-2,1,0);
        Button done=chip(head,"Done",62);a.touch(done,0xff28534c,12,0);
        ScrollView scroll=new ScrollView(a);a.add(panel,scroll,6);scroll.setSmoothScrollingEnabled(false);
        scroll.setFocusableInTouchMode(true);scroll.addView(panels[section]);
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(b-t!=ob-ot)v.post(()->{View current=popup.getCurrentFocus();if(current instanceof EditText)revealEditor((EditText)current);});
        });
        done.setOnClickListener(v->{
            RpcProfile profile=draft();
            for(int i=section;i<=last;i++)if(!profile.fieldError(app,i).isEmpty()){
                EditText bad=fields[i];bad.requestFocus();bad.post(()->revealEditor(bad));return;
            }
            popup.dismiss();
        });
        Bitmap previousImage=custom;String previousUrl=loaded;
        popup.setOnCancelListener(x->{
            if(section==3){custom=previousImage;loaded=previousUrl;}
            for(int i=section;i<=last;i++)fields[i].setText(before[i]);
        });
        popup.setOnDismissListener(x->{scroll.removeAllViews();sheet=null;refresh();});
        popup.present();
        if(focus>=0){
            EditText input=fields[focus];input.requestFocus();input.selectAll();
            input.post(()->{
                if(!popup.isShowing() || popup.closing)return;
                android.view.inputmethod.InputMethodManager ime=a.getSystemService(android.view.inputmethod.InputMethodManager.class);
                if(ime!=null)ime.showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                revealEditor(input);
            });
        }
    }
    void insets(Window w,View root,int margin){
        if(android.os.Build.VERSION.SDK_INT>=30)w.setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v,in)->{
            int cap=a.layout.split?1100:640;
            int x=a.dp(margin+Math.max(0,(a.getResources().getConfiguration().screenWidthDp-cap)/2)),y=a.dp(6);
            if(android.os.Build.VERSION.SDK_INT>=30){
                android.graphics.Insets edges=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(x+edges.left,y+edges.top,x+edges.right,y+edges.bottom);
            }else v.setPadding(x+in.getSystemWindowInsetLeft(),y+in.getSystemWindowInsetTop(),
                x+in.getSystemWindowInsetRight(),y+in.getSystemWindowInsetBottom());
            return in;
        });
    }
    Studio(Main owner,int appIndex){
        a=owner;app=appIndex;
        dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        LinearLayout root=a.box(false);root.setBackgroundColor(a.backdrop());
        dialog.setContentView(root);insets(dialog.getWindow(),root,16);
        LinearLayout top=a.box(true);a.add(root,top,0);
        TextView cancel=a.text("Cancel",15,Main.SOFT,false);cancel.setGravity(Gravity.CENTER_VERTICAL);
        a.put(top,cancel,66,48,0,0);cancel.setOnClickListener(v->dialog.dismiss());
        LinearLayout appTitle=a.box(true);appTitle.setGravity(Gravity.CENTER);
        a.put(top,appTitle,0,-2,1,0);
        a.put(appTitle,a.appIcon(app,25),25,25,0,0);a.gap(appTitle,7);
        TextView name=a.text(RpcProfile.APPS[app],17,Main.WHITE,true);
        a.put(appTitle,name,-2,-2,0,0);
        save=chip(top,"Save",66);save.setTextSize(13);save.setOnClickListener(v->save());
        examples=app==4?new String[]{"Experience","On mobile","Browsing"}:app==3?new String[]{"Video","Live","Search"}:app==2?new String[]{"Reading","Chapters","Browsing"}:new String[]{"Series","Movie","Browsing"};
        LinearLayout modes=a.box(true);a.add(root,modes,8);a.pad(modes,3,3);modes.setBaselineAligned(false);
        modes.setBackground(a.shape(Main.PANEL,16,Main.LINE));
        editMode=chip(modes,"Edit presence",0);viewMode=chip(modes,"View preview",0);
        editMode.setOnClickListener(v->{editing=true;example=0;refresh();});
        viewMode.setOnClickListener(v->{editing=false;refresh();});
        ScrollView scroll=new ScrollView(a);
        if(a.layout.split){
            LinearLayout panes=a.box(true);panes.setBaselineAligned(false);
            a.put(root,panes,-1,0,1,0);
            previewPane=scroll;
            a.put(panes,scroll,0,-1,1,0);
            sideSettings=new ScrollView(a);
            sideSettings.setPadding(a.dp(18),0,0,0);
            a.put(panes,sideSettings,0,-1,1,0);
        }else a.put(root,scroll,-1,0,1,0);
        LinearLayout content=a.box(false);scroll.addView(content);a.pad(content,0,9);
        LinearLayout card=a.box(false);a.add(content,card,0);a.pad(card,14,13);
        card.setBackground(a.shape(0xff1e1f22,17,0xff34353a));
        LinearLayout header=a.box(true);a.add(card,header,0);
        typeEye=new TypeIcon(a);a.touch(typeEye,0,16,0);
        typeEye.setFocusable(true);
        typeEye.setOnClickListener(v->chooseType());
        a.put(header,typeEye,36,36,0,0);
        heading=a.text("",13,0xffeeeeef,false);a.put(header,heading,0,-2,1,0);shorten(heading,2);
        heading.setOnClickListener(v->{if(RpcProfile.promoteTitle(app,type) || (app==4 && type==1 && example==0))chooseType();else edit(0,0);});
        LinearLayout body=a.box(true);a.add(card,body,10);
        cover=new ImageView(a);cover.setBackground(a.shape(0xff101523,10,0));cover.setClipToOutline(true);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artBox=new FrameLayout(a);a.put(body,artBox,68,68,0,0);
        artBox.addView(cover,new FrameLayout.LayoutParams(a.dp(64),a.dp(64)));
        badgePreview=a.appIcon(app,24);
        badgePreview.setBackground(a.shape(0xff1e1f22,14,0));
        badgePreview.setClipToOutline(true);
        badgePreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        a.pad(badgePreview,2,2);
        badgePreview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        badgePreview.setOnClickListener(v->editBadge());
        artBox.addView(badgePreview,new FrameLayout.LayoutParams(a.dp(24),a.dp(24),Gravity.END|Gravity.BOTTOM));
        // A larger touch target keeps the badge tappable while leaving cover editing available.
        boolean rtl=a.getResources().getConfiguration().getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        badgeTouch=new TouchDelegate(new Rect(rtl?0:a.dp(28),a.dp(28),rtl?a.dp(40):a.dp(68),a.dp(68)),badgePreview);
        LinearLayout meta=a.box(false);a.put(body,meta,0,-2,1,0);

        title=a.label(meta,"",15,0xfff2f3f5,true,0);shorten(title,2);
        sub=a.label(meta,"",13,0xffdbdee1,false,3);shorten(sub,2);
        branding=a.label(meta,"",13,0xffdbdee1,false,3);shorten(branding,2);
        clock=a.label(meta,"",13,0xff64d58c,true,4);
        progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff7983ff));
        a.put(card,progress,-1,6,0,9);
        stamps=a.box(true);a.add(card,stamps,2);
        elapsed=a.text("",12,0xffb5bac1,false);totalTime=a.text("",12,0xffb5bac1,false);
        a.put(stamps,elapsed,0,-2,1,0);a.put(stamps,totalTime,-2,-2,0,0);
        LinearLayout buttons=a.box(false);a.add(card,buttons,0);
        for(int i=0;i<2;i++){
            int n=i;
            actions[i]=chip(buttons,"",-1);
            actions[i].setOnClickListener(v->{
                if(editing){edit(4,-1);return;}
                String url=targets[n];
                if(RpcProfile.link(url))open(a,url);
            });
        }
        addButton=a.label(buttons,"＋",22,Main.LILAC,true,4);
        addButton.setContentDescription("Add custom buttons");
        addButton.setGravity(Gravity.CENTER);addButton.setMinHeight(a.dp(44));
        addButton.setFocusable(true);addButton.setOnClickListener(v->edit(4,-1));
        warning=a.label(content,"",13,0xffffabb6,false,6);
        warning.setOnClickListener(v->{
            for(int i=0;i<8;i++)if(errors[i].getVisibility()==View.VISIBLE){
                focusError(i);break;
            }
        });
        title.setOnClickListener(v->edit(1,1));sub.setOnClickListener(v->edit(2,2));
        branding.setOnClickListener(v->edit(0,0));artBox.setOnClickListener(v->edit(3,-1));
        hint=a.label(content,"",13,Main.SOFT,false,10);hint.setGravity(Gravity.CENTER);
        caption=a.label(content,"",13,Main.LILAC,true,6);
        caption.setGravity(Gravity.CENTER);caption.setMinHeight(a.dp(48));caption.setFocusable(true);
        a.touch(caption,0,12,0);caption.setOnClickListener(v->picker(false));
        settingsPanel=a.box(false);
        if(sideSettings!=null)sideSettings.addView(settingsPanel);
        else a.add(content,settingsPanel,0);
        a.section(settingsPanel,"ACTIVITY SETTINGS");
        LinearLayout box=a.card(settingsPanel,9);
        form=box;
        time=toggle("Show time and progress");
        if(app==3)ytCreator=toggle("Show creator name");
        ytThumb=toggle(app==4?"Show experience artwork":app==3?"Show video thumbnail":"Show cover artwork");
        badge=toggle(app==3?"Show badge during YouTube playback":"Show "+RpcProfile.APPS[app]+" badge");
        for(int i=0;i<5;i++){panels[i]=a.box(false);a.pad(panels[i],0,6);}
        String[] labels={"Display name","Activity title","Subtitle"};
        for(int i=0;i<3;i++){
            form=panels[i];
            field(i,labels[i],i==0?RpcProfile.APPS[app]:i==1?"{title}":"Leave blank to hide");
            a.label(form,"Tap + for live details. Swipe for more options.",13,Main.SOFT,false,8);
            int index=i;
            a.button(form,"Reset "+labels[i].toLowerCase(Locale.ROOT),Main.PANEL,Main.LILAC,12)
                .setOnClickListener(v->fields[index].setText(RpcProfile.defaults(app).fields[index]));
        }
        form=panels[3];
        LinearLayout automatic=a.card(form,0);
        a.row(automatic,Glyph.IMAGE,"Automatic artwork",0);
        a.label(automatic,app==4?"Mireu uses the detected experience artwork when available. The preview uses the Roblox icon.":app==3?"When the player omits the video ID, automatic matching sends the video title and creator to YouTube to find the thumbnail and links. Your typed searches stay private.":app==2?"Mireu looks for a matching cover on AniList or MyAnimeList. The preview uses the dragon when no image is available.":"Mireu looks for a poster or episode still. The preview uses the dragon when no image is available.",14,Main.SOFT,false,8);
        field(3,"Custom artwork","HTTPS image link (optional)");
        a.label(form,"A public HTTPS image replaces automatic artwork. Testing it contacts the image host. Only share public links.",13,Main.SOFT,false,6);
        a.button(form,"Test image in preview",0xff273449,Main.MINT,8).setOnClickListener(v->testImage());
        form=panels[4];
        a.divider(box);
        findIt=new Switch(a);
        findIt.setText(app==4?"View Experience":app==3?"YouTube buttons":"👀 FindIt");findIt.setTextSize(17);findIt.setTextColor(Main.WHITE);
        findIt.setMinHeight(a.dp(48));a.add(box,findIt,0);
        findIt.setOnCheckedChangeListener((v,on)->refresh());
        findStatus=a.label(box,"",14,Main.MINT,true,6);
        if(app==3){
            a.label(form,"Both buttons appear together. Missing direct links are replaced with Find video or Find channel searches using visible playback details. Links can identify the video or creator even with custom text.",13,Main.SOFT,false,7);
        }else if(app==4){
            a.label(form,"View Experience links to the detected game on Roblox. The link can reveal the original experience even with custom text.",13,Main.SOFT,false,7);
        }else a.label(form,(app==2?"While reading, viewers can open the manga on AniList or MyAnimeList.":"Viewers can open the movie or series on IMDb and save it to their watchlist.")+
            " Without a match, the button searches by title. The link can reveal the original title even if you customize the text.",13,Main.SOFT,false,7);
        a.label(form,app==4?"Custom buttons replace View Experience.":app==3?"Custom buttons replace both YouTube links.":"Custom buttons replace FindIt. Add a label and website, or clear both fields to remove a button.",14,Main.SOFT,false,14);
        for(int i=4;i<=6;i+=2){
            a.section(form,"BUTTON "+(i/2-1)+"  •  OPTIONAL");
            field(i,"Label","Enter a label");
            field(i+1,"Website link","example.com");
        }
        a.label(box,"Links can reveal the original title or creator, even with custom text.",13,Main.SOFT,false,6);
        form=settingsPanel;
        privacy=a.getSharedPreferences("mihonPrivacy",0);
        if(app==2){
            a.section(form,"PRIVACY");
            LinearLayout safety=a.card(form,9);
            hideExplicit=a.option(safety,Glyph.LOCK,"Hide NSFW manga",
                "Hide explicit and unverified titles on Discord. Jikan or AniList may receive titles for lookup.",
                privacy.getBoolean("hideExplicit",false));
            a.divider(safety);
            shareCategory=a.option(safety,Glyph.SIGNAL,"Share library category",
                "Show the selected tab while browsing. Custom names may reveal private details.",
                privacy.getBoolean("shareCategory",false));
        }else hideExplicit=shareCategory=null;
        a.button(form,"Restore defaults",0xff273449,Main.WHITE,14).setOnClickListener(v->{
            RpcProfile defaults=RpcProfile.defaults(app);
            populate(defaults);scroll.scrollTo(0,0);
        });
        populate(load(a,app));
        dialog.setOnDismissListener(x->{if(sheet!=null)sheet.dismiss();});
        dialog.show();
    }
    void shorten(TextView v,int max){v.setMaxLines(max);v.setEllipsize(TextUtils.TruncateAt.END);}
    Button chip(LinearLayout parent,String text,int width){
        Button b=new Button(a);b.setAllCaps(false);b.setText(text);b.setTextSize(14);b.setTextColor(Main.WHITE);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setStateListAnimator(null);a.pad(b,5,4);
        a.touch(b,0xff383a40,9,0);shorten(b,1);
        b.setGravity(Gravity.CENTER);b.setIncludeFontPadding(false);b.setMinHeight(0);b.setMinimumHeight(0);
        b.setAutoSizeTextTypeUniformWithConfiguration(11,width>0?13:14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        a.put(parent,b,width,width<0?40:48,width==0?1:0,width<0?8:0);
        return b;
    }
    CheckBox toggle(String text){
        CheckBox b=new CheckBox(a);b.setText(text);b.setTextColor(Main.WHITE);b.setMinHeight(a.dp(46));
        b.setOnCheckedChangeListener((v,on)->refresh());a.add(form,b,4);return b;
    }
    private void liveFields(EditText field,String target){
        HorizontalScrollView rail=new HorizontalScrollView(a);
        rail.setHorizontalScrollBarEnabled(false);
        LinearLayout chips=a.box(true);rail.addView(chips);a.add(form,rail,3);
        for(String token:RpcProfile.tokens(app).split(" ")){
            String word=token.substring(1,token.length()-1);
            String human=word.equals("book")?"Manga title":word.equals("total")?"Total pages":
                word.equals("app")?"App name":Character.toUpperCase(word.charAt(0))+word.substring(1);
            TextView chip=a.text("+ "+human,13,Main.MINT,true);
            chip.setGravity(Gravity.CENTER);a.pad(chip,11,0);a.touch(chip,0xff193936,15,0);
            chip.setContentDescription("Insert "+human+" into "+target);
            chip.setFocusable(true);a.put(chips,chip,-2,40,0,0);a.gap(chips,6);
            chip.setOnClickListener(v->{
                int start=field.getSelectionStart(),end=field.getSelectionEnd();
                if(start<0 || end<0)start=end=field.length();
                int left=Math.min(start,end),right=Math.max(start,end);
                if(field.length()-(right-left)+token.length()>600){
                    Toast.makeText(a,"Shorten the text first.",Toast.LENGTH_SHORT).show();return;
                }
                field.requestFocus();
                field.getText().replace(left,right,token);
                field.setSelection(left+token.length());
            });
        }
    }
    void field(int i,String label,String hint){
        a.label(form,label,14,Main.WHITE,true,14);
        EditText e=fields[i]=new EditText(a);e.setHint(hint);e.setContentDescription(label);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(600)});e.setSingleLine(true);e.setTextSize(15);e.setTextColor(Main.WHITE);e.setHintTextColor(Main.SOFT);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|
            (i==3||i==5||i==7?InputType.TYPE_TEXT_VARIATION_URI:0));
        e.setBackground(a.shape(Main.PANEL,12,Main.LINE));a.pad(e,12,12);e.setMinHeight(a.dp(48));a.add(form,e,6);
        errors[i]=a.label(form,"",13,0xffffabb6,false,4);
        errors[i].setVisibility(View.GONE);
        if(i<3)liveFields(e,label);
        e.setOnFocusChangeListener((v,focused)->{
            if(focused)e.post(()->revealEditor(e));
            int border=errors[i].getVisibility()==View.VISIBLE?Main.ROSE:focused?Main.MINT:Main.LINE;
            e.setBackground(a.shape(Main.PANEL,12,border));
        });
        e.addTextChangedListener(new TextWatcher(){
            public void afterTextChanged(Editable s){refresh();}
            public void beforeTextChanged(CharSequence s,int p,int c,int n){}
            public void onTextChanged(CharSequence s,int p,int b,int c){}
        });
    }
    void populate(RpcProfile r){
        ready=false;type=app==3?0:r.type;
        badgeUrl=r.badgeUrl;badgeText=r.badgeText;
        if(app==3){
            ytCreator.setChecked(r.creator);
        }
        ytThumb.setChecked(r.thumbnail);
        for(int i=0;i<8;i++)fields[i].setText(r.fields[i]);
        findIt.setChecked(r.findIt);time.setChecked(r.time);badge.setChecked(r.badge);ready=true;refresh();
    }
    RpcProfile draft(){
        RpcProfile r=new RpcProfile();r.type=type;
        r.badgeUrl=badgeUrl;r.badgeText=badgeText;
        for(int i=0;i<8;i++)r.fields[i]=fields[i].getText().toString().trim();
        if(app==3){
            r.creator=ytCreator.isChecked();
        }
        r.thumbnail=ytThumb.isChecked();
        r.findIt=findIt.isChecked();r.time=time.isChecked();r.badge=badge.isChecked();return r;
    }
    void refresh(){
        if(!ready)return;
        RpcProfile r=draft();String err=r.error(app);
        for(int i=0;i<8;i++){
            String msg=r.fieldError(app,i);
            errors[i].setText(msg);
            errors[i].setVisibility(msg.isEmpty()?View.GONE:View.VISIBLE);
            fields[i].setBackground(a.shape(Main.PANEL,12,msg.isEmpty()?(fields[i].hasFocus()?Main.MINT:Main.LINE):Main.ROSE));
        }
        if(!err.isEmpty())editing=true;
        settingsPanel.setVisibility(editing?View.VISIBLE:View.GONE);
        if(sideSettings!=null){
            sideSettings.setVisibility(editing?View.VISIBLE:View.GONE);
            int inset=editing?0:a.dp((Math.min(1100,a.getResources().getConfiguration().screenWidthDp)-600)/2);
            previewPane.setPadding(inset,0,inset,0);
        }
        a.touch(editMode,editing?0xff193936:0,13,editing?0xff36766a:0);
        a.touch(viewMode,!editing?0xff193936:0,13,!editing?0xff36766a:0);
        editMode.setTextColor(editing?Main.MINT:Main.SOFT);viewMode.setTextColor(!editing?Main.MINT:Main.SOFT);
        editMode.setSelected(editing);viewMode.setSelected(!editing);
        for(View item:new View[]{heading,title,sub,branding,artBox}){
            item.setClickable(editing);item.setFocusable(editing);
        }
        for(TextView line:new TextView[]{heading,title,sub,branding}){
            line.setMinHeight(editing?a.dp(21):0);
            line.setGravity(Gravity.CENTER_VERTICAL);
        }
        artBox.setContentDescription(editing?"Edit artwork":"Artwork");
        warning.setText(err+"  ›");warning.setVisibility(err.isEmpty()?View.GONE:View.VISIBLE);
        if(save.getTag()==null || save.isEnabled()!=err.isEmpty()){
            save.setEnabled(err.isEmpty());save.setTag(Boolean.TRUE);
            a.touch(save,err.isEmpty()?0xff5865f2:Main.LINE,11,0);
            save.setBackground(new android.graphics.drawable.InsetDrawable(save.getBackground(),0,a.dp(5),0,a.dp(5)));
            save.setPadding(a.dp(4),0,a.dp(4),0);
        }

        boolean manga=app==2,browse=example==2,read=manga && example==0;
        String book=manga&&!browse?"Happy Sugar Life":"",author=book.isEmpty()?"":"Tomiyaki Kagisora";
        String t=browse?"Browsing "+RpcProfile.APPS[app]:manga?book+" — "+author:example==1?"Dune":"Magical Girl Site";
        String s=browse?(manga?"Exploring manga":Browsing.LINES[Browsing.line(a)]):manga?(read?"Vol.01 Ch.001 • Page 9/72":"Viewing chapters"):example==1?"2021":"S01E03 • The Magic Gun";
        if(app<2 && browse)t=Policy.browsingTitle(app);
        if(app==4){
            t=browse || example==1?Roblox.MOBILE:"Natural Disaster Survival";
            s=browse?"":example==1?"":"Survival";
        }
        String[] now=app==3 && !browse?Listener.previewVideo(example==1):null;
        boolean sampleVideo=app==3 && example==0 && now==null;
        if(app==3){
            t=browse?"YouTube":now!=null?now[0]:sampleVideo?"Me at the zoo":"Night sky • Live";
            author=browse?"":now!=null?now[1]:sampleVideo?"jawed":"Atlas Studio";
            s=browse?YouTube.SEARCH:example==1?(r.creator?"LIVE • "+author:"LIVE"):r.creator?author:"";
        }
        RpcProfile.Card card=r.render(app,t,s,"",1,2,book,author,read?"Vol.01 Ch.001":"",read?9:0,read?72:0,
            app<2 && example==1?"Adventure · Drama · Sci-Fi":"");
        // Preview the selected example even when the editor has no live media session.
        boolean activeExample=app==4 ? example==0 : !browse;
        boolean sampleCover=manga && !browse && r.thumbnail;
        r.applyBadge(card,app,activeExample,badgeIcon(app),sampleCover);
        if(browse)RpcProfile.browsingButton(card);
        else if(app==4){
            if(example==0)r.experienceButton(card,"https://www.roblox.com/games/189707");
        }else if(app==3){
            if(!browse && !r.customButtons()){
                YouTube.buttons(r,card,now!=null?now[2]:sampleVideo?"jNQXAC9IVRw":"",
                    now!=null?now[3]:sampleVideo?"@jawed":"",t,author);
            }
        }else r.addFindIt(card,manga?read:!browse,manga,manga?book:t,example==1?"2021":"","");
        findIt.setEnabled(!r.customButtons());
        findStatus.setText(browse?"Browsing links to Mireu on GitHub":app==4?(r.customButtons()?"Custom links selected":r.findIt?"On when a game is detected":"Off"):app==3?(r.customButtons()?"Custom links selected":r.findIt?"Watch on YouTube and Visit channel":"Off"):r.customButtons()?"Custom buttons replace FindIt":!r.findIt?"Off for "+RpcProfile.APPS[app]:
            (manga?"On while reading":"On for movies and series"));
        boolean game=app==4 && type==1 && example==0;
        boolean playing=game || RpcProfile.promoteTitle(app,type);
        if(game)card=RpcProfile.gameLayout(card);

        String[] data=card.data;
        caption.setVisibility(editing?View.GONE:View.VISIBLE);
        caption.setText("Preview  •  "+examples[example]+"  ▾");
        hint.setText(editing?"Tap the text, artwork, badge or buttons to edit.":
            (now==null?"Example":"Current video")+(!data[4].isEmpty() || !data[6].isEmpty()?" · Tap a button to open its link.":""));
        typeEye.setVisibility(editing && app!=3?View.VISIBLE:View.GONE);
        typeEye.setContentDescription("Change activity type, "+RpcProfile.TYPES[type]);
        addButton.setVisibility(editing && data[4].isEmpty() && data[6].isEmpty()?View.VISIBLE:View.GONE);
        heading.setContentDescription(editing?(playing?"Change activity type":"Edit display name, "+data[0]):null);
        title.setContentDescription(editing?"Edit activity title, "+(playing?data[0]:data[1]):null);
        sub.setContentDescription(editing?"Edit subtitle, "+(playing?data[1]:data[2]):null);
        branding.setContentDescription(editing?"Edit display name, "+data[2]:null);
        heading.setText(playing?RpcProfile.TYPES[type]:RpcProfile.TYPES[type]+" "+data[0]);
        title.setText(playing?data[0]:data[1]);
        String second=playing?data[1]:data[2];
        sub.setText(editing && second.isEmpty()?"+ Add subtitle":second);
        sub.setVisibility(!editing && second.isEmpty()?View.GONE:View.VISIBLE);
        branding.setText(playing?data[2]:"");
        branding.setVisibility(playing && !data[2].isEmpty()?View.VISIBLE:View.GONE);
        boolean timed=r.time && !((manga || app==3) && example==1);
        long current=now!=null?Listener.position:sampleVideo?6000:example==1?728000:435000;
        long duration=now!=null?Listener.duration:sampleVideo?19000:example==1?9300000:1469000;
        boolean timeline=timed && app!=4 && !playing && !browse && !manga && duration>0;
        progress.setVisibility(timeline?View.VISIBLE:View.GONE);
        stamps.setVisibility(timeline?View.VISIBLE:View.GONE);
        if(timeline){
            progress.setProgress((int)Math.min(100,100L*Math.max(0,current)/duration));
            elapsed.setText(previewClock(current));
            totalTime.setText(previewClock(duration));
        }
        clock.setVisibility(timed && !timeline?View.VISIBLE:View.GONE);
        clock.setText(now!=null?previewClock(current):browse?"◷  02:15":"◷  04:32");
        showBadge(data[RpcProfile.BADGE],data[RpcProfile.HOVER]);
        artBox.setVisibility(editing || browse || r.thumbnail || !data[3].isEmpty() ||
            !data[RpcProfile.BADGE].isEmpty()?View.VISIBLE:View.GONE);
        ((View)title.getParent()).setPadding(artBox.getVisibility()==View.GONE?0:a.dp(12),0,0,0);
        if(custom!=null && loaded.equals(data[3]))cover.setImageBitmap(custom);
        else if(r.thumbnail && data[3].isEmpty() && app==Policy.index() && Listener.enabled && !browse
                && t.equals(Listener.title) && (manga?MangaCover.preview:Listener.art)!=null)
            cover.setImageBitmap(manga?MangaCover.preview:Listener.art);
        else if(app==4)cover.setImageDrawable(a.appIcon(4,66).getDrawable());
        else cover.setImageResource(app==3?R.drawable.app_youtube:browse && app==0?R.drawable.app_nuvio:
            browse && app==1?R.drawable.app_stremio:browse && manga && r.badge?R.drawable.app_mihon:R.drawable.mireu);
        if(RpcProfile.MIHON_ICON.equals(data[3]))cover.setImageResource(R.drawable.app_mihon);
        for(TextView target:new TextView[]{heading,title,sub,branding}){
            if(Boolean.valueOf(editing).equals(target.getTag()))continue;
            target.setTag(editing);
            target.setCompoundDrawablesWithIntrinsicBounds(0,0,editing?android.R.drawable.ic_menu_edit:0,0);
            target.setCompoundDrawablePadding(a.dp(5));
            if(editing && target.getCompoundDrawables()[2]!=null){
                android.graphics.drawable.Drawable pencil=target.getCompoundDrawables()[2].mutate();
                pencil.setTint(Main.LILAC);pencil.setBounds(0,0,a.dp(14),a.dp(14));
                target.setCompoundDrawables(null,null,pencil,null);
            }
        }
        for(int i=0;i<2;i++){
            targets[i]=data[5+i*2];
            actions[i].setClickable(editing || RpcProfile.link(targets[i]));
            String label=data[4+i*2];actions[i].setText(label);
            actions[i].setVisibility(label.isEmpty()?View.GONE:View.VISIBLE);
        }
    }
    static String previewClock(long ms){
        long secs=Math.max(0,ms/1000);
        return (secs>=3600?secs/3600+":":"")+String.format(Locale.ROOT,"%02d:%02d",(secs/60)%60,secs%60);
    }
    void save(){
        RpcProfile r=draft();if(!r.error(app).isEmpty())return;
        SharedPreferences.Editor e=prefs(a,app).edit();
        for(int i=0;i<8;i++)e.putString("f"+i,r.fields[i]);
        if(app==3)e.putBoolean("ytButtons",r.findIt).putBoolean("ytCreator",r.creator).putBoolean("ytThumbnail",r.thumbnail);
        if(app!=3)e.putBoolean("coverArt",r.thumbnail);
        e.putString("badgeUrl",r.badgeUrl).putString("badgeText",r.badgeText);
        e.putBoolean("findIt",r.findIt).putBoolean("time",r.time).putBoolean("badge",r.badge).putInt("type",type).apply();
        if(hideExplicit!=null && (hideExplicit.isChecked()!=privacy.getBoolean("hideExplicit",false)
                || shareCategory.isChecked()!=privacy.getBoolean("shareCategory",false))){
            privacy.edit().putBoolean("hideExplicit",hideExplicit.isChecked())
                .putBoolean("shareCategory",shareCategory.isChecked()).apply();
            Listener.privacyChanged();
        }
        dialog.dismiss();a.browseSettings();Listener.wake();
        Toast.makeText(a,RpcProfile.APPS[app]+" activity saved",Toast.LENGTH_SHORT).show();
    }
    void testImage(){
        Dialog requestSheet=sheet;
        String link=draft().fields[3];
        if(!RpcProfile.link(link)){fields[3].setError("Enter an HTTPS image link");return;}
        new Thread(()->{
            Bitmap bitmap=null;
            try{bitmap=fetch(link);}catch(Exception ignored){}
            Bitmap result=bitmap;
            a.runOnUiThread(()->{
                if(!dialog.isShowing() || sheet==null || sheet.closing || sheet!=requestSheet || !draft().fields[3].equals(link))return;
                if(result==null)fields[3].setError("Could not load preview. Use a direct image under 4 MB.");
                else{custom=result;loaded=link;refresh();if(sheet!=null)sheet.dismiss();}
            });
        }).start();
    }
    static String badgeIcon(int app){
        switch(app){
            case 0:return Browsing.ICON;
            case 1:return Browsing.STREMIO;
            case 2:return RpcProfile.MIHON_ICON;
            case 3:return YouTube.ICON;
            case 4:return RpcProfile.ROBLOX_ICON;
            default:return "";
        }
    }
    void showBadge(String icon,String label){
        badgePreview.setVisibility(icon.isEmpty()?View.GONE:View.VISIBLE);
        artBox.setTouchDelegate(icon.isEmpty()?null:badgeTouch);
        badgePreview.setContentDescription("Edit small badge • "+label);
        String link=app!=4 && icon.equals(badgeIcon(app))?"":icon;
        if(requestedBadge.equals(link))return;
        int request=++badgeRequest;
        requestedBadge=link;
        badgePreview.setImageDrawable(a.appIcon(app,24).getDrawable());
        if(link.isEmpty())return;
        new Thread(()->{
            Bitmap result=null;
            try{result=fetch(link);}catch(Exception ignored){}
            Bitmap bitmap=result;
            a.runOnUiThread(()->{
                if(!dialog.isShowing() || request!=badgeRequest)return;
                if(bitmap!=null)badgePreview.setImageBitmap(bitmap);
                else{
                    Toast.makeText(a,"Badge preview unavailable. Check the direct image link.",Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }
    void editBadge(){
        if(sheet!=null)return;
        LinearLayout form=a.box(false);a.pad(form,20,10);
        TextView note=new TextView(a);
        note.setText("Leave blank for the app icon and name. Previewing a custom image contacts its host. Use a public link.");
        a.add(form,note,0);
        EditText url=new EditText(a),label=new EditText(a);
        url.setSingleLine(true);url.setHint("HTTPS image URL");url.setText(badgeUrl);
        url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        label.setSingleLine(true);label.setHint("Hover text • "+RpcProfile.APPS[app]);label.setText(badgeText);
        a.add(form,url,8);a.add(form,label,6);
        ScrollView scroll=new ScrollView(a);scroll.addView(form);
        AlertDialog popup=new AlertDialog.Builder(a).setTitle(RpcProfile.APPS[app]+" badge")
            .setView(scroll).setNegativeButton("Cancel",null)
            .setNeutralButton("Reset",(d,i)->setBadge("",""))
            .setPositiveButton("Apply",null).show();
        popup.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String link=url.getText().toString().trim(),text=label.getText().toString().trim();
            if(!link.isEmpty() && !RpcProfile.link(link)){url.setError("Use a direct HTTPS image URL");return;}
            if(!RpcProfile.validHover(text)){
                label.setError("Enter 2–128 UTF-8 bytes or leave blank");return;
            }
            setBadge(link,text);popup.dismiss();
        });
    }
    void setBadge(String link,String text){
        if(!link.isEmpty() && badgeUrl.equals(link))requestedBadge="";
        badgeUrl=link;badgeText=text;editing=true;
        if(!badge.isChecked())badge.setChecked(true);else refresh();
    }
    static Bitmap fetch(String link)throws Exception{
        java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(link).openConnection();
        c.setConnectTimeout(5000);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);
        try{
            if(c.getResponseCode()!=200)return null;
            try(java.io.InputStream in=c.getInputStream();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){if(n+out.size()>4194304)return null;out.write(buf,0,n);}
                byte[] data=out.toByteArray();
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(data,0,data.length,opts);
                int max=Math.max(opts.outWidth,opts.outHeight);
                if(max<=0||max>12000)return null;
                opts.inJustDecodeBounds=false;opts.inSampleSize=1;
                while(max/opts.inSampleSize>512)opts.inSampleSize*=2;
                return BitmapFactory.decodeByteArray(data,0,data.length,opts);
            }
        }finally{c.disconnect();}
    }
}
