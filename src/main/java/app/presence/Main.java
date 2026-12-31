package app.presence;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public class Main extends Activity {
    static final int BG=0xff0a0e19,PANEL=0xff151b2b,LINE=0xff293145,WHITE=0xfff4f6ff,
        SOFT=0xffb3bed4,MINT=0xff86f1d4,LILAC=0xffc1b6ff,ROSE=0xffffb1bd;
    private static final int POST_REQUEST=54;
    TextView selected,summary,presenceState,presenceHelp,detailsToggle;
    LinearLayout sourceIcon;
    int activityApp=-1;
    boolean detailsOpen;
    LinearLayout welcome,first,second,third,fourth,fifth;
    Button readerAccess,tryCover,gameAccess;
    private final LinearLayout[] groups=new LinearLayout[3];
    private final TextView[] categories=new TextView[3];
    private int category;
    private static final class AppTile extends LinearLayout {
        AppTile(Context context){
            super(context);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            setFocusable(true);
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            super.onMeasure(widthSpec,heightSpec);
            // Grow for large accessibility fonts instead of clipping the label.
            if(MeasureSpec.getMode(heightSpec)!=MeasureSpec.EXACTLY)
                setMeasuredDimension(getMeasuredWidth(),resolveSize(Math.max(getMeasuredWidth(),getMeasuredHeight()),heightSpec));
        }
    }
    WindowLayout layout;
    Updates updates;
    void apps(){
        welcome=pages[0];
        updates=new Updates(this,welcome);
        TextView heading=label(welcome,"Welcome",33,WHITE,true,16);
        heading.setLetterSpacing(-.035f);
        label(welcome,"Choose an app to share on Discord.",17,SOFT,false,7);
        if(layout.grid){
            LinearLayout[] tiles=new LinearLayout[5];
            for(int start=0;start<tiles.length;start+=layout.columns){
                LinearLayout row=box(true);add(welcome,row,start==0?24:12);
                row.setBaselineAligned(false);
                for(int slot=0;slot<layout.columns;slot++){
                    if(slot!=0)gap(row,12);
                    int n=start+slot;
                    if(n<tiles.length)tiles[n]=choice(row,n);
                    else put(row,new Space(this),0,1,1,0);
                }
            }
            first=tiles[0];second=tiles[1];third=tiles[2];fourth=tiles[3];fifth=tiles[4];
        }else{
        LinearLayout chooser=box(true);
        chooser.setBackground(shape(PANEL,18,0));pad(chooser,4,4);add(welcome,chooser,24);
        for(int i=0;i<3;i++){
            int category=i;
            TextView tab=categories[i]=text(i==0?"Streaming":i==1?"Reading":"Gaming",15,SOFT,true);
            tab.setGravity(Gravity.CENTER);tab.setMinHeight(dp(48));tab.setFocusable(true);
            put(chooser,tab,0,-2,1,0);
            tab.setOnClickListener(v->showCategory(category,true));
            groups[i]=box(i!=0);add(welcome,groups[i],16);
        }
        LinearLayout videos=box(true);add(groups[0],videos,0);
        first=choice(videos,0);
        gap(videos,12);
        second=choice(videos,1);
        LinearLayout extra=box(true);add(groups[0],extra,12);
        put(extra,new Space(this),0,1,.5f,0);gap(extra,3);
        fourth=choice(extra,3);
        gap(extra,3);put(extra,new Space(this),0,1,.5f,0);
        // Keep the single reader centered at the same width as each streaming tile.
        put(groups[1],new Space(this),0,1,.5f,0);gap(groups[1],3);
        third=choice(groups[1],2);
        gap(groups[1],3);put(groups[1],new Space(this),0,1,.5f,0);
        put(groups[2],new Space(this),0,1,.5f,0);
        fifth=choice(groups[2],4);
        put(groups[2],new Space(this),0,1,.5f,0);
        }
        summary=label(welcome,"",14,SOFT,false,16);
        summary.setGravity(Gravity.CENTER);summary.setMinHeight(dp(48));
        summary.setOnClickListener(v->{if(Listener.enabled)select(2,true);else finishSetup();});
    }
    private void showCategory(int selected,boolean transition){
        category=selected==2?2:selected==1?1:0;
        if(layout.grid)return;
        for(int i=0;i<groups.length;i++){
            boolean here=category==i;
            categories[i].setSelected(here);
            categories[i].setTextColor(here?MINT:SOFT);
            touch(categories[i],here?0xff1c3c39:0,14,0);
            groups[i].setVisibility(here?View.VISIBLE:View.GONE);
        }
        if(transition && animate())enter(groups[category],0,6);
    }
    private Toast lockToast;
    private final TextView[] choiceNotes=new TextView[5];
    private void updateChoice(LinearLayout tile,int stream,boolean live){
        boolean locked=Policy.locked(live,stream);
        boolean hidden=live && !locked && stream==2 && !Listener.privacyReason.isEmpty();
        int mode=!live?0:locked?1:hidden?3:2;
        if(Integer.valueOf(mode).equals(tile.getTag()))return;
        tile.setTag(mode);
        String note=locked?"Locked":hidden?"Hidden":live?"●  Sharing":stream==4?"Experiences":stream==3?"Videos & live":stream==2?"Manga":"Movies & series";
        if(stream==0 && !live && savedNuvio()!=null)
            note=Policy.nuvio==Policy.Nuvio.ENHANCED?"Enhanced":"Standard";
        choiceNotes[stream].setText(note);
        choiceNotes[stream].setTextColor(locked?SOFT:hidden?0xffffda86:live?MINT:SOFT);
        tile.setContentDescription(RpcProfile.APPS[stream]+", "+(locked?"locked while "+Policy.source()+" is sharing":note));
        for(int i=0;i<tile.getChildCount();i++)tile.getChildAt(i).setAlpha(locked?.65f:1f);
        touch(tile,locked?0xff121725:hidden?0xff332b22:live?0xff153934:PANEL,21,0);
    }
    ImageView appIcon(int stream,int size){
        int resource=stream==3?R.drawable.app_youtube:stream==0?R.drawable.app_nuvio:stream==1?R.drawable.app_stremio:R.drawable.app_mihon;
        ImageView mark=new ImageView(this);
        mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if(stream==4){
            try{mark.setImageDrawable(getPackageManager().getApplicationIcon(Roblox.PKG));}
            catch(Exception unavailable){mark.setImageResource(android.R.drawable.ic_media_play);}
            return mark;
        }
        if(stream==2){
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inSampleSize=4;
            mark.setImageBitmap(BitmapFactory.decodeResource(getResources(),resource,options));
        }else mark.setImageResource(resource);
        mark.setBackground(shape(stream==3?0xff24181f:stream==0?0xff0d101e:stream==2?0xfffafafa:0xff211f3a,size*3/10,0));
        mark.setClipToOutline(true);
        if(stream==1)pad(mark,size/10,size/10);
        return mark;
    }
    private static final String NUVIO_VERSION="nuvioPackage";
    private Policy.Nuvio savedNuvio(){
        return Policy.Nuvio.saved(getPreferences(MODE_PRIVATE).getString(NUVIO_VERSION,null));
    }
    private void pickNuvio(Runnable after){
        if(Listener.enabled){
            Toast.makeText(this,"Stop sharing before changing the Nuvio version.",Toast.LENGTH_SHORT).show();
            return;
        }
        Policy.Nuvio current=savedNuvio();
        LinearLayout panel=box(false);
        Dialog dialog=sheet(panel);
        label(panel,"Choose your Nuvio",23,WHITE,true,4);
        label(panel,"Mireu will remember which app to share.",14,SOFT,false,6);
        for(Policy.Nuvio version:Policy.Nuvio.values()){
            boolean chosen=current==version;
            LinearLayout item=box(true);add(panel,item,14);
            touch(item,chosen?0xff193936:0xff222b40,16,chosen?MINT:LINE);
            pad(item,14,16);item.setFocusable(true);
            put(item,appIcon(0,40),40,40,0,0);gap(item,12);
            LinearLayout copy=box(false);put(item,copy,0,-2,1,0);
            label(copy,version.label,16,WHITE,true,0);
            label(copy,version==Policy.Nuvio.MOBILE?"Original app":"Community edition",13,SOFT,false,4);
            if(chosen)put(item,text("✓",20,MINT,true),-2,-2,0,0);
            else glyph(item,Glyph.NEXT,18,LILAC);
            item.setSelected(chosen);
            item.setOnClickListener(v->{
                dialog.dismiss();
                if(Listener.enabled)return;
                getPreferences(MODE_PRIVATE).edit().putString(NUVIO_VERSION,version.pkg).apply();
                Listener.setNuvio(version);
                first.setTag(null);
                render();
                if(version==Policy.Nuvio.ENHANCED)
                    Toast.makeText(this,"If Enhanced’s Discord activity is on, turn it off to avoid duplicates.",Toast.LENGTH_LONG).show();
                if(after!=null)after.run();
            });
        }
        button(panel,"Cancel",PANEL,SOFT,10).setOnClickListener(v->dialog.dismiss());
        showSheet(dialog,panel);
    }
    private Dialog sheet(LinearLayout panel){
        Dialog dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(panel);panel.setBackground(shape(PANEL,24,LINE));pad(panel,20,20);
        dialog.setContentView(scroll);
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);w.setDimAmount(.62f);
        dialog.setCanceledOnTouchOutside(true);
        return dialog;
    }
    private void showSheet(Dialog dialog,LinearLayout panel){
        dialog.show();
        dialog.getWindow().setLayout(Math.min(dp(500),getResources().getDisplayMetrics().widthPixels-dp(20)),-2);
        if(animate())enter(panel,0,22);
    }
    private void creator(){
        LinearLayout panel=box(false);
        Dialog dialog=sheet(panel);
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.mireu);
        put(panel,mark,-1,76,0,0);
        label(panel,"MireuRPC",23,WHITE,true,5).setGravity(Gravity.CENTER);
        label(panel,"Created by emsshere",15,0xffffda8a,true,6).setGravity(Gravity.CENTER);
        LinearLayout repos=box(true);add(panel,repos,20);
        for(int i=0;i<2;i++){
            boolean tv=i==1;
            String name=tv?"MireuTV":"Mireu";
            if(tv)gap(repos,10);
            LinearLayout tile=box(false);put(repos,tile,0,-2,1,0);tile.setGravity(Gravity.CENTER);
            touch(tile,0xff252d44,16,LINE);pad(tile,6,14);tile.setFocusable(true);
            tile.setContentDescription("Open "+name+" on GitHub");
            ImageView icon=new ImageView(this);
            icon.setImageResource(R.drawable.mireu);put(tile,icon,38,38,0,0);
            label(tile,name+" ↗",16,WHITE,true,6).setGravity(Gravity.CENTER);
            label(tile,tv?"Android TV":"Android phone",12,SOFT,false,3).setGravity(Gravity.CENTER);
            tile.setOnClickListener(v->Studio.open(this,"https://github.com/emsshere/"+name));
        }
        button(panel,"GitHub  ·  emsshere ↗",0xff252d44,LILAC,12).setOnClickListener(v->Studio.open(this,"https://github.com/emsshere"));
        button(panel,"@imokosatou  ·  Copy Discord name",0xff252d44,MINT,8).setOnClickListener(v->{
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Discord","imokosatou"));
            if(Build.VERSION.SDK_INT<33)Toast.makeText(this,"Discord name copied",Toast.LENGTH_SHORT).show();
        });
        button(panel,"Join our Discord",0xff5865f2,WHITE,8).setOnClickListener(v->Studio.open(this,"https://discord.gg/YN63Vszd6J"));
        section(panel,"CREDITS");
        TextView info=label(panel,"Shizuku  ·  Discord Social SDK\nEpisode data from TVmaze (CC BY-SA)\nhttps://www.tvmaze.com\nArtwork and metadata from Cinemeta, MetaHub, IMDb, Apple, Jikan and AniList.",13,SOFT,false,7);
        info.setLinkTextColor(MINT);android.text.util.Linkify.addLinks(info,android.text.util.Linkify.WEB_URLS);
        button(panel,"Close",PANEL,WHITE,8).setOnClickListener(v->dialog.dismiss());
        showSheet(dialog,panel);
    }
    LinearLayout choice(LinearLayout row,int stream){
        LinearLayout tile=new AppTile(this);put(row,tile,0,-2,1,0);pad(tile,6,14);
        ImageView mark=appIcon(stream,68);
        put(tile,mark,68,68,0,0);
        label(tile,RpcProfile.APPS[stream],17,WHITE,true,12).setGravity(Gravity.CENTER);
        choiceNotes[stream]=label(tile,"",13,SOFT,false,4);
        choiceNotes[stream].setGravity(Gravity.CENTER);
        tile.setOnClickListener(v->{
            if(lockToast!=null)lockToast.cancel();
            if(Policy.locked(Listener.enabled,stream)){
                lockToast=Toast.makeText(this,Policy.lockMessage(),Toast.LENGTH_SHORT);
                lockToast.show();
                return;
            }
            if(stream==0 && !Listener.enabled){
                pickNuvio(()->{Listener.choose(0);select(2,true);});
                return;
            }
            Listener.choose(stream);
            select(2,true);
            if(stream==4 && !Listener.enabled && !PhoneDetection.enabled(this) &&
                    !getPreferences(MODE_PRIVATE).getBoolean("shizukuIntro",false)){
                getPreferences(MODE_PRIVATE).edit().putBoolean("shizukuIntro",true).apply();
                gameSetup();
            }
        });
        return tile;
    }
    Handler h=new Handler(Looper.getMainLooper());
    LinearLayout root,hero,share,head;
    LinearLayout[] pages=new LinearLayout[3],tabs=new LinearLayout[3];
    ScrollView[] scrolls=new ScrollView[3];
    TextView[] captions=new TextView[3];
    Glyph[] icons=new Glyph[3];
    TextView title,sub,state,result,access,identity,badge,elapsed,remaining;
    Button settings,toggle,notificationSettings,login,forget,step;
    Switch motion,browse;
    Button usage,browseLine,batterySettings,batteryFallback;
    TextView batteryStatus,batteryHelp;
    private static final String BATTERY_HELP="To share while using other apps, turn off battery optimization for Mireu. This may increase battery use.";
    private static final String BATTERY_STEPS="Tap Allow when Android asks. If no prompt appears, open Mireu app info and choose Battery → Unrestricted.";
    private void openBatterySettings(boolean appInfo){
        Intent details=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package",getPackageName(),null));
        if(!appInfo && Bridge.available && !Sharing.batteryExempt(this)){
            try{
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,details.getData()));
                return;
            }catch(ActivityNotFoundException | SecurityException ignored){}
        }
        try{startActivity(details);}
        catch(ActivityNotFoundException | SecurityException e){
            Toast.makeText(this,"Open Android Settings → Apps → Mireu → Battery",Toast.LENGTH_LONG).show();
        }
    }
    TextView browseInfo;
    ImageView cover;
    ProgressBar bar;
    ImageView logo;
    Dusk sky;
    Button[] colors=new Button[3];
    FrameLayout scene;
    int page;
    boolean connected,linked;
    Bitmap shown;
    int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    GradientDrawable shape(int color,int radius,int border){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));
        if(border!=0)g.setStroke(Math.max(1,dp(1)),border);
        return g;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    void touch(View v,int color,int r,int border){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3086f1d4),shape(color,r,border),shape(WHITE,r,0)));
    }
    LinearLayout box(boolean horizontal){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(horizontal)l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    void put(LinearLayout l,View v,int w,int height,float weight,int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(w>0?dp(w):w,height>0?dp(height):height,weight);
        lp.topMargin=dp(top);l.addView(v,lp);
    }
    void add(LinearLayout l,View v,int top){put(l,v,-1,-2,0,top);}
    void gap(LinearLayout l,int n){put(l,new Space(this),n,1,0,0);}
    TextView text(String s,int size,int tint,boolean bold){
        TextView t=new TextView(this);t.setTextSize(size);t.setTextColor(tint);t.setText(s);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(2),1);return t;
    }
    TextView label(LinearLayout l,String s,int size,int ink,boolean bold,int top){
        TextView t=text(s,size,ink,bold);add(l,t,top);return t;
    }
    void section(LinearLayout l,String name){
        TextView t=label(l,name,12,SOFT,true,23);t.setLetterSpacing(.12f);t.setAccessibilityHeading(true);
    }
    LinearLayout card(LinearLayout l,int top){
        LinearLayout v=box(false);v.setBackground(shape(PANEL,22,LINE));pad(v,17,17);add(l,v,top);return v;
    }
    Button button(LinearLayout l,String s,int bg,int ink,int top){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);
        b.setLetterSpacing(.005f);b.setTypeface(Typeface.DEFAULT_BOLD);b.setTextColor(ink);
        b.setStateListAnimator(null);touch(b,bg,15,0);pad(b,12,12);b.setMinHeight(dp(52));add(l,b,top);return b;
    }
    Glyph glyph(LinearLayout l,int kind,int size,int tint){
        Glyph g=new Glyph(this,kind,tint);put(l,g,size,size,0,0);return g;
    }
    LinearLayout row(LinearLayout l,int kind,String heading,int top){
        LinearLayout r=box(true);add(l,r,top);glyph(r,kind,21,LILAC);gap(r,12);
        put(r,text(heading,16,WHITE,true),0,-2,1,0);return r;
    }
    Switch option(LinearLayout l,int kind,String name,String desc,boolean selected){
        LinearLayout r=row(l,kind,name,0);r.setMinimumHeight(dp(48));
        Switch s=new Switch(this);s.setChecked(selected);s.setContentDescription(name);s.setShowText(false);
        int[][] states={{android.R.attr.state_checked},{}};
        s.setThumbTintList(new ColorStateList(states,new int[]{MINT,0xffc5cde0}));
        s.setTrackTintList(new ColorStateList(states,new int[]{0xff397469,0xff535f78}));
        s.setMinHeight(dp(48));put(r,s,-2,-2,0,0);
        r.setOnClickListener(v->{if(s.isEnabled())s.toggle();});
        label(l,desc,14,SOFT,false,2);return s;
    }
    void divider(LinearLayout l){View line=new View(this);line.setBackgroundColor(LINE);put(l,line,-1,1,0,15);}
    boolean animate(){return motion.isChecked() && android.animation.ValueAnimator.areAnimatorsEnabled();}
    void enter(View v,int delay,int lift){
        v.setTranslationY(dp(lift));v.setAlpha(0f);
        v.animate().translationY(0).alpha(1).setStartDelay(delay).setDuration(320)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    private final int[] navTints={MINT,LILAC,0xffffda86};
    private FrameLayout stage;
    int backdrop(){return getPreferences(MODE_PRIVATE).getBoolean("oled",false)?Color.BLACK:BG;}
    private void styleTab(int i){
        SharedPreferences p=getPreferences(MODE_PRIVATE);
        boolean active=i==page;
        int accent=navTints[p.getInt("navTint",0)];
        int fill=active?(accent&0xffffff)|0x2b000000:0;
        touch(tabs[i],fill,p.getBoolean("pill",true)?100:17,0);
        captions[i].setTextColor(active?accent:SOFT);
        icons[i].tint(active?accent:SOFT);
    }
    private void navSurface(int opacity){
        boolean pill=getPreferences(MODE_PRIVATE).getBoolean("pill",true);
        int rgb=backdrop()==Color.BLACK?0x171719:0x20283c;
        nav.setBackground(shape(rgb|(Math.round(255*opacity/100f)<<24),layout.split?22:pill?100:0,0));
    }
    @SuppressWarnings("deprecation")
    private void appearance(){
        SharedPreferences p=getPreferences(MODE_PRIVATE);
        boolean pill=p.getBoolean("pill",true);
        root.setBackgroundColor(backdrop());
        getWindow().setStatusBarColor(backdrop());getWindow().setNavigationBarColor(backdrop());
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)nav.getLayoutParams();
        int side=layout.split?dp(12):pill?dp(16):0;
        lp.setMargins(side,pill?dp(6):0,side,pill?dp(10):0);nav.setLayoutParams(lp);
        pad(nav,layout.split?5:pill?6:12,pill?5:8);
        navSurface(p.getInt("navAlpha",85));
        nav.setClipToOutline(pill);layoutNav();
        for(int i=0;i<3;i++){
            captions[i].setVisibility(p.getBoolean("navLabels",true)?View.VISIBLE:View.GONE);
            tabs[i].setMinimumHeight(dp(48));styleTab(i);
        }
    }
    private void visualSwitch(LinearLayout card,int glyph,String title,String detail,String key,boolean initial){
        SharedPreferences p=getPreferences(MODE_PRIVATE);
        Switch control=option(card,glyph,title,detail,p.getBoolean(key,initial));
        control.setOnCheckedChangeListener((v,on)->{
            p.edit().putBoolean(key,on).apply();appearance();
        });
    }
    private void navigationOptions(LinearLayout l){
        SharedPreferences p=getPreferences(MODE_PRIVATE);
        LinearLayout surface=card(l,12);
        visualSwitch(surface,Glyph.SPARK,"OLED black","Use pure black behind cards and editors.","oled",false);
        section(l,"NAVIGATION");
        LinearLayout barOptions=card(l,10);
        visualSwitch(barOptions,Glyph.MIX,"Pill shape","Switch off for the full-width bar.","pill",true);
        divider(barOptions);
        visualSwitch(barOptions,Glyph.TEXT,"Show labels","Keep app names below the icons.","navLabels",true);
        divider(barOptions);
        TextView amount=label(barOptions,"",15,WHITE,true,14);
        SeekBar slider=new SeekBar(this);
        slider.setContentDescription("Navigation background opacity");
        slider.setMax(100);slider.setProgress(p.getInt("navAlpha",85));
        slider.setProgressTintList(ColorStateList.valueOf(MINT));
        slider.setThumbTintList(ColorStateList.valueOf(MINT));
        amount.setText("Background opacity   "+slider.getProgress()+"%");
        put(barOptions,slider,-1,48,0,2);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int value,boolean user){
                amount.setText("Background opacity   "+value+"%");
                navSurface(value);
                if(user)p.edit().putInt("navAlpha",value).apply();
            }
        });
        label(barOptions,"Selected tab",15,WHITE,true,4);
        LinearLayout tints=box(true);add(barOptions,tints,10);
        String[] names={"Mint","Lilac","Gold"};
        TextView[] chips=new TextView[3];
        Runnable paint=()->{
            for(int i=0;i<3;i++){
                boolean on=p.getInt("navTint",0)==i;
                chips[i].setSelected(on);chips[i].setTextColor(on?BG:navTints[i]);
                touch(chips[i],on?navTints[i]:0xff222b40,15,0);
            }
        };
        for(int i=0;i<3;i++){
            int index=i;
            if(i>0)gap(tints,7);
            TextView chip=chips[i]=text(names[i],14,WHITE,true);
            chip.setGravity(Gravity.CENTER);chip.setMinHeight(dp(48));chip.setFocusable(true);
            put(tints,chip,0,-2,1,0);
            chip.setOnClickListener(v->{p.edit().putInt("navTint",index).apply();paint.run();appearance();});
        }
        paint.run();section(l,"DASHBOARD");
    }
    private void intro(){
        // Animate a copy of the mark toward its measured header position.
        // Leave the actual layout and connection state untouched.
        FrameLayout overlay=new FrameLayout(this);
        overlay.setClickable(true);overlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        View veil=new View(this);veil.setBackgroundColor(backdrop());overlay.addView(veil,-1,-1);
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.mireu);
        overlay.addView(mark,new FrameLayout.LayoutParams(dp(96),dp(96),Gravity.CENTER));
        stage.addView(overlay,-1,-1);
        logo.setAlpha(0f);mark.setAlpha(0f);
        overlay.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){
            public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){
                overlay.removeOnLayoutChangeListener(this);
                Rect target=new Rect(0,0,logo.getWidth(),logo.getHeight());
                stage.offsetDescendantRectToMyCoords(logo,target);
                float dx=target.exactCenterX()-mark.getX()-mark.getWidth()/2f;
                float dy=target.exactCenterY()-mark.getY()-mark.getHeight()/2f;
                float end=target.width()/(float)Math.max(1,mark.getWidth());
                android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofFloat(0,1);
                anim.setInterpolator(new android.view.animation.LinearInterpolator());
                anim.setDuration(650);
                anim.addUpdateListener(a->{
                    float f=(float)a.getAnimatedValue();
                    float rise=smooth(f/.33f),move=smooth((f-.28f)/.72f);
                    float scale=.82f+.18f*rise-(1-end)*move;
                    mark.setAlpha(rise);mark.setScaleX(scale);mark.setScaleY(scale);
                    mark.setTranslationX(dx*move);mark.setTranslationY(dy*move);
                    veil.setAlpha(1-smooth((f-.44f)/.56f));
                });
                anim.addListener(new android.animation.AnimatorListenerAdapter(){
                    public void onAnimationEnd(android.animation.Animator a){logo.setAlpha(1f);stage.removeView(overlay);}
                });
                anim.start();
            }
        });
    }
    private static float smooth(float f){
        f=Math.max(0f,Math.min(1f,f));return f*f*(3-2*f);
    }
    void select(int which,boolean transition){
        if(transition && which==1)settingsPage(MENU,false);
        if(transition && which==0 && page!=0 && Listener.enabled)showCategory(Policy.roblox?2:Policy.mihon?1:0,false);
        page=which;
        for(int i=0;i<3;i++){
            boolean here=i==page;
            scrolls[i].animate().cancel();
            scrolls[i].setAlpha(1);scrolls[i].setTranslationY(0);
            scrolls[i].setVisibility(here?View.VISIBLE:View.GONE);
            tabs[i].setSelected(here);
            styleTab(i);
        }
        if(transition){render();if(which==2 && animate())sky.launch();}
        if(transition && animate())enter(scrolls[which],0,6);
    }
    @Override public void onBackPressed(){
        if(curtain.getVisibility()==View.VISIBLE)super.onBackPressed();
        else if(page==1 && sectionIndex!=MENU)settingsPage(MENU,true);
        else if(page!=0)select(0,true);
        else super.onBackPressed();
    }
    @SuppressWarnings("deprecation")
    void shell(){
        root=box(false);root.setBackgroundColor(BG);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        root.setOnApplyWindowInsetsListener((v,in)->{
            int left=in.getSystemWindowInsetLeft(),right=in.getSystemWindowInsetRight();
            int extra=Math.max(0,(v.getWidth()-left-right-dp(layout.cap))/2);
            v.setPadding(left+extra,in.getSystemWindowInsetTop(),right+extra,in.getSystemWindowInsetBottom());
            return in;
        });
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)v.requestApplyInsets();});
        stage=new FrameLayout(this);stage.addView(root,-1,-1);setContentView(stage);
        head=box(true);pad(head,20,15);add(root,head,0);
        logo=new ImageView(this);
        logo.setImageResource(R.drawable.mireu);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        put(head,logo,40,40,0,0);gap(head,10);
        TextView name=text("Mireu",23,0xffffda86,true);name.setLetterSpacing(-.035f);put(head,name,0,-2,1,0);
        badge=text("",12,MINT,true);pad(badge,10,6);put(head,badge,-2,-2,0,0);
        gap(head,8);
        userButton=new FrameLayout(this);
        put(head,userButton,48,48,0,0);
        touch(userButton,0xff5865f2,24,0);userButton.setClipToOutline(true);
        initial=text("",19,WHITE,true);initial.setGravity(Gravity.CENTER);
        userButton.addView(initial,-1,-1);
        userIcon=new ImageView(this);userIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        userButton.addView(userIcon,-1,-1);
        userButton.setFocusable(true);
        userButton.setOnClickListener(v->{
            if(curtain.getVisibility()==View.VISIBLE){
                if(!Bridge.busy && Bridge.account.isEmpty() && login.isEnabled() && connected &&
                    Browsing.granted(this) && Sharing.batteryExempt(this) && !Sharing.notificationBlocked(this))
                    login.performClick();
                else curtain.scrollTo(0,0);
            }else openSettings(ACCOUNT);
        });
        host=new FrameLayout(this);put(root,host,-1,0,1,0);
        nav=box(!layout.split);nav.setClickable(true);
        String[] names={"Apps","Settings","Activity"};
        for(int i=0;i<3;i++){
            final int n=i;
            scrolls[i]=new ScrollView(this);scrolls[i].setVerticalScrollBarEnabled(false);
            pages[i]=box(false);pages[i].setPadding(dp(18),dp(5),dp(18),dp(28));
            scrolls[i].addView(pages[i]);host.addView(scrolls[i]);
            tabs[i]=box(false);tabs[i].setGravity(Gravity.CENTER);pad(tabs[i],2,8);put(nav,tabs[i],layout.split?-1:0,-2,layout.split?0:1,layout.split && i>0?8:0);
            icons[i]=glyph(tabs[i],i+1,23,SOFT);
            captions[i]=text(names[i],12,SOFT,true);captions[i].setGravity(Gravity.CENTER);add(tabs[i],captions[i],4);
            tabs[i].setContentDescription(names[i]);tabs[i].setOnClickListener(v->select(n,true));
        }
        host.addView(nav,layout.split?new FrameLayout.LayoutParams(dp(98),-2,Gravity.START|Gravity.TOP):
            new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        nav.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(b-t!=ob-ot)layoutNav();
        });
    }
    private void layoutNav(){
        boolean pill=getPreferences(MODE_PRIVATE).getBoolean("pill",true);
        int height=nav.getHeight();
        for(int i=0;i<scrolls.length;i++){
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)scrolls[i].getLayoutParams();
            if(layout.split){
                if(lp.getMarginStart()!=dp(layout.rail)){
                    lp.setMarginStart(dp(layout.rail));scrolls[i].setLayoutParams(lp);
                }
                continue;
            }
            int bottom=pill?0:height;
            if(lp.bottomMargin!=bottom){lp.bottomMargin=bottom;scrolls[i].setLayoutParams(lp);}
            pages[i].setPadding(dp(18),dp(5),dp(18),dp(28)+(pill?height+dp(10):0));
        }
    }
    LinearLayout nav,guide;
    FrameLayout host;
    ScrollView curtain;
    String lastPanel="";
    boolean opening=true,reviewedError;
    void setupPanel(){
        curtain=new ScrollView(this);
        curtain.setVisibility(View.GONE);
        put(root,curtain,-1,0,1,0);
        guide=box(false);
        guide.setPadding(dp(18),dp(26),dp(18),dp(24));
        curtain.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int inset=Math.max(dp(18),(r-l-dp(520))/2);
            guide.setPadding(inset,dp(26),inset,dp(24));
        });
        curtain.addView(guide);
    }
    private TextView retryLabel;
    void updatePanel(boolean battery){
        if(!Bridge.available)return;
        SharedPreferences p=getPreferences(MODE_PRIVATE);
        boolean done=p.getBoolean("setup096",false);
        boolean reader=MihonReader.connected() || p.getBoolean("readerLater",false) || Bridge.saved || linked;
        Policy.Panel panel=Policy.panel(done,connected,!Sharing.notificationBlocked(this),
                Browsing.granted(this),battery,reader,linked,Bridge.busy,Bridge.saved);
        if(Bridge.busy || linked)reviewedError=false;
        if(done && reviewedError && panel==Policy.Panel.LOGIN)panel=Policy.Panel.HOME;
        if(!done && panel==Policy.Panel.HOME)p.edit().putBoolean("setup096",true).apply();
        boolean home=panel==Policy.Panel.HOME;
        String key=panel.name()+Listener.enabled+Bridge.ready+Bridge.saved+Bridge.retryNote().isEmpty();
        if(retryLabel!=null)retryLabel.setText(Bridge.retryNote());
        if(panel==Policy.Panel.LOGIN)key+=Bridge.connectionError;
        if(key.equals(lastPanel))return;
        lastPanel=key;
        boolean returning=curtain.getVisibility()==View.VISIBLE;
        host.setVisibility(home?View.VISIBLE:View.GONE);
        nav.setVisibility(home?View.VISIBLE:View.GONE);
        curtain.setVisibility(home?View.GONE:View.VISIBLE);
        if(home){
            if((opening || returning) && animate()){
                if(page==0){
                    enter(welcome,0,8);
                    if(category==2)enter(fifth,70,10);else if(category==1)enter(third,70,10);
                    else{enter(first,70,10);enter(second,130,10);enter(fourth,180,10);}
                }else enter(scrolls[page],0,6);
            }
            opening=false;
            return;
        }
        guide.removeAllViews();retryLabel=null;
        curtain.scrollTo(0,0);
        boolean waiting=panel==Policy.Panel.CONNECT || panel==Policy.Panel.RECONNECT;
        String heading,body,action;
        Button target;
        switch(panel){
            case NOTICES:
                heading="Sharing notifications";
                body="Allow notifications so you can see when sharing is active and stop it from your notification shade. If already allowed, check the Discord sharing channel.";
                action="Allow notifications";target=notificationSettings;break;
            case PLAYBACK:
                heading="Playback access";
                body="Choose Mireu in Notification access. Android grants broad access. Mireu checks media sessions for the app you select and ignores notification text. If Android blocks access, review restricted settings in App info.";
                action="Open notification access";target=settings;break;
            case USAGE:
                heading="Usage access";
                body="Select Mireu and allow usage access. This lets Mireu check when your selected app is open. Your app history stays on this phone.";
                action="Open usage access";target=usage;break;
            case BATTERY:
                heading="Background battery access";
                body=BATTERY_HELP+"\n\n"+BATTERY_STEPS;
                action="Disable battery optimization";target=batterySettings;break;
            case READER:
                heading="Set up activity detection?";
                body="One accessibility service covers Mihon, YouTube and Roblox. While sharing, Mireu reads manga details or checks YouTube player controls. It skips search text. Turn on Mireu • Activity detection under Installed apps, or set it up later in Permissions.";
                action="Enable activity detection";target=readerAccess;break;
            case CONNECT: case RECONNECT:
                heading=panel==Policy.Panel.RECONNECT?"Reconnecting to Discord…":"Connecting to Discord…";
                body=Listener.enabled?"Mireu will resume updates when Discord connects.":Bridge.saved?"Restoring your saved account.":"Finish signing in through Discord, then return here.";
                action=Listener.enabled?"Cancel and stop sharing":"Cancel connection";target=login;break;
            default:
                heading=Bridge.saved?"Reconnect Discord":"Connect Discord";
                body="Sharing starts only when you choose it. Titles go to artwork providers for automatic covers. Discord receives your activity and a public image link.";
                action=Bridge.saved?"Retry connection":"Sign in with Discord";target=login;
        }
        TextView kicker=label(guide,waiting?"DISCORD":panel==Policy.Panel.READER?"OPTIONAL  •  ACTIVITY DETECTION":
                panel==Policy.Panel.LOGIN?(done?"DISCORD":"FINAL STEP"):"SET UP MIREU  •  "+(panel.ordinal()+1)+" OF 4",12,MINT,true,0);
        kicker.setLetterSpacing(.10f);
        TextView headline=label(guide,heading,29,WHITE,true,12);
        headline.setAccessibilityHeading(true);
        headline.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout c=card(guide,22);
        if(waiting){
            ProgressBar spinner=new ProgressBar(this);
            spinner.setIndeterminateTintList(ColorStateList.valueOf(MINT));
            put(c,spinner,-1,40,0,0);
        }
        label(c,body,16,SOFT,false,waiting?16:0);
        if(waiting && !Bridge.retryNote().isEmpty())
            retryLabel=label(c,Bridge.retryNote(),14,MINT,true,12);
        if(panel==Policy.Panel.LOGIN){
            if(!Bridge.ready)label(c,"Discord could not start. Close Mireu and reopen it.",14,ROSE,true,12);
            else if(!Bridge.connectionError.isEmpty())
                label(c,Bridge.connectionError,14,ROSE,true,12);
        }
        Button next=button(c,action,waiting?LINE:MINT,waiting?WHITE:BG,20);
        next.setEnabled(target!=login || Bridge.ready);
        next.setOnClickListener(v->{
            if(waiting!=Bridge.busy && target==login){render();return;}
            if(target==login && !Bridge.account.isEmpty()){render();return;}
            target.performClick();render();
        });
        if(panel==Policy.Panel.BATTERY)
            button(c,"Open Mireu app info",LINE,WHITE,10).setOnClickListener(v->openBatterySettings(true));
        if(Build.VERSION.SDK_INT>=33 && (panel==Policy.Panel.READER || panel==Policy.Panel.PLAYBACK)){
            button(c,"Open Mireu app info",LINE,WHITE,10).setOnClickListener(v->{
                try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package",getPackageName(),null)));}
                catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
            });
        }
        if(panel==Policy.Panel.READER){
            button(c,"Set up later",LINE,WHITE,10).setOnClickListener(v->{
                p.edit().putBoolean("readerLater",true).apply();render();
            });
            if(Build.VERSION.SDK_INT>=33)label(c,"Access blocked? Only if you trust this APK, open Mireu’s App info and choose Allow restricted settings in the menu.",13,SOFT,false,12);
        }
        if(panel==Policy.Panel.LOGIN && done && !Bridge.connectionError.isEmpty())
            button(c,"Go to Settings",LINE,WHITE,10).setOnClickListener(v->{
                reviewedError=true;openSettings(ACCOUNT);
            });
        if(panel==Policy.Panel.LOGIN && Bridge.saved)
            button(c,"Forget saved account",LINE,ROSE,10).setOnClickListener(v->forget.performClick());
        if(animate())enter(guide,0,6);
    }
    private LinearLayout liveCard,liveLinks;
    private TextView liveText;
    private RpcProfile.Card displayed;
    private void updateLiveCard(){
        if(liveCard==null)return;
        RpcProfile.Card card=Listener.enabled && Listener.accepted()?Listener.previewCard:null;
        liveCard.setVisibility(card==null?View.GONE:View.VISIBLE);
        if(displayed==card)return;
        displayed=card;liveLinks.removeAllViews();liveText.setText("");
        if(card==null)return;
        String[] data=card.data;
        String lines=RpcProfile.TYPES[card.type]+" "+data[0];
        for(int i=1;i<=2;i++)if(!data[i].isEmpty())lines+="\n"+data[i];
        liveText.setText(lines);
        for(int i=4;i<=6;i+=2){
            String url=data[i+1];
            if(data[i].isEmpty() || !RpcProfile.link(url))continue;
            if(liveLinks.getChildCount()>0)gap(liveLinks,8);
            TextView link=text(data[i],14,MINT,true);
            link.setGravity(Gravity.CENTER);link.setMinimumHeight(dp(48));touch(link,LINE,12,0);
            put(liveLinks,link,0,-2,1,0);link.setOnClickListener(v->Studio.open(this,url));
        }
        liveLinks.setVisibility(liveLinks.getChildCount()==0?View.GONE:View.VISIBLE);
    }
    void dashboard(){
        LinearLayout home=pages[2],introRow=box(true);
        add(home,introRow,8);introRow.setPadding(0,0,0,dp(14));
        sourceIcon=box(true);put(introRow,sourceIcon,42,42,0,0);gap(introRow,12);
        LinearLayout identityBox=box(false);put(introRow,identityBox,0,-2,1,0);
        selected=label(identityBox,"",22,WHITE,true,0);
        label(identityBox,"Activity overview",13,SOFT,false,1);
        scene=new FrameLayout(this);scene.setBackground(shape(PANEL,25,0));scene.setClipToOutline(true);
        LinearLayout controlHost=home;
        if(layout.split){
            LinearLayout panes=box(true);panes.setGravity(Gravity.TOP);panes.setBaselineAligned(false);
            add(home,panes,0);put(panes,scene,0,-2,1,0);gap(panes,18);
            controlHost=box(false);put(panes,controlHost,0,-2,1,0);
            liveCard=card(home,18);
            label(liveCard,"DISCORD PREVIEW",12,LILAC,true,0);
            liveText=label(liveCard,"",16,WHITE,true,8);
            liveLinks=box(true);add(liveCard,liveLinks,8);
        }else add(home,scene,0);
        sky=new Dusk(this);scene.addView(sky,new FrameLayout.LayoutParams(-1,-1));
        hero=box(false);pad(hero,18,17);scene.addView(hero,new FrameLayout.LayoutParams(-1,-2));
        state=text("",12,WHITE,true);state.setBackground(shape(0x990c1022,18,0));pad(state,11,7);put(hero,state,-2,-2,0,0);
        LinearLayout media=box(true);add(hero,media,72);
        cover=new ImageView(this);cover.setBackground(shape(PANEL,10,0));cover.setClipToOutline(true);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);put(media,cover,58,76,0,0);
        LinearLayout meta=box(false);put(media,meta,0,-2,1,0);
        title=label(meta,"",21,WHITE,true,0);title.setLetterSpacing(-.025f);title.setShadowLayer(dp(4),0,1,0xaa000000);
        sub=label(meta,"",14,0xffd5daf0,false,5);
        bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);bar.setProgressTintList(ColorStateList.valueOf(MINT));bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xff465068));put(hero,bar,-1,8,0,14);
        LinearLayout times=box(true);add(hero,times,4);
        elapsed=text("",12,WHITE,true);remaining=text("",12,SOFT,false);
        put(times,elapsed,0,-2,1,0);put(times,remaining,-2,-2,0,0);
        share=card(controlHost,layout.split?0:15);
        LinearLayout presence=row(share,Glyph.SIGNAL,"Discord presence",0);
        presenceState=text("",12,SOFT,true);pad(presenceState,9,5);
        put(presence,presenceState,-2,-2,0,0);
        presenceHelp=label(share,"",14,SOFT,false,9);
        gameAccess=button(share,"Roblox detection",0xff273449,MINT,10);
        gameAccess.setOnClickListener(v->gameSetup());
        step=button(share,"",LILAC,BG,14);
        step.setOnClickListener(v->finishSetup());
        toggle=button(share,"Start sharing",MINT,BG,14);
        toggle.setMinHeight(dp(48));pad(toggle,12,9);
        divider(share);
        LinearLayout edit=box(true);add(share,edit,6);edit.setMinimumHeight(dp(58));
        glyph(edit,Glyph.MIX,21,LILAC);gap(edit,12);
        LinearLayout copy=box(false);put(edit,copy,0,-2,1,0);
        label(copy,"Customize presence",15,WHITE,true,0);
        label(copy,"Edit text, artwork and buttons",13,SOFT,false,3);
        glyph(edit,Glyph.NEXT,18,SOFT);touch(edit,0,12,0);
        edit.setFocusable(true);edit.setOnClickListener(v->openEditor(Policy.index()));
        detailsToggle=label(share,"Show details  ▾",13,LILAC,true,3);
        detailsToggle.setMinHeight(dp(48));detailsToggle.setGravity(Gravity.CENTER_VERTICAL);
        detailsToggle.setFocusable(true);touch(detailsToggle,0,10,0);
        result=label(share,"",13,SOFT,false,0);
        detailsToggle.setOnClickListener(v->{detailsOpen=!detailsOpen;render();});
        tryCover=button(share,"Try another cover source",0xff273449,MINT,10);
        tryCover.setOnClickListener(v->{
            MangaCover.alternate();
            render();
        });
    }
    void chooseSky(int choice){
        sky.palette(choice);skyPreview.palette(choice);
        for(int i=0;i<3;i++){
            boolean active=choice==i;
            colors[i].setSelected(active);
            colors[i].setTextColor(active?BG:WHITE);
            touch(colors[i],active?new int[]{LILAC,MINT,0xffffbb9e}[i]:0xff20293d,13,0);
        }
    }
    void browseSettings(){
        if(browse==null)return;
        boolean on=browse.isChecked();
        boolean allowed=Browsing.granted(this);
        usage.setVisibility(View.VISIBLE);
        browseLine.setEnabled(on);
        browseLine.setAlpha(on?1f:.5f);
        browseInfo.setVisibility(View.VISIBLE);

        usage.setText(allowed?"Manage usage access":"Allow usage access");
        browseLine.setText(Browsing.LINES[Browsing.line(this)]+"  ▾");
        browseInfo.setText((allowed?"Usage access granted. ":"Select Mireu in Android’s Usage access settings. ")+
            "This permission can reveal app usage across your phone. While sharing, the app checks the selected app’s foreground status and interaction times when browsing is on. Android can miss or delay interactions. App history stays on your device.");
    }
    private boolean returningFromShizuku;
    void gameSetup(){
        if(Listener.enabled){
            Toast.makeText(this,"Stop sharing before changing detection.",Toast.LENGTH_SHORT).show();return;
        }
        final boolean manga=Policy.mihon;
        boolean running=PhoneDetection.available(),enabled=manga?MihonAssist.enabled(this):PhoneDetection.enabled(this);
        Intent open=getPackageManager().getLaunchIntentForPackage(PhoneDetection.MANAGER);
        boolean installed=open!=null;
        String action=!running?(installed?"Open Shizuku":"Get Shizuku"):
            !PhoneDetection.granted()?"Allow access":enabled?"Done":"Enable detection";
        LinearLayout form=box(false);pad(form,20,8);
        label(form,manga?MihonAssist.label(this):PhoneDetection.label(this),15,MINT,true,0);
        label(form,manga?"Optional enhanced detection uses Shizuku’s elevated access to check whether Mihon’s main screen is active when accessibility is unavailable. Only a yes or no answer leaves the helper. Standard detection continues without Shizuku. Hide NSFW disables this fallback.":"Shizuku grants elevated access. While sharing Roblox, Mireu checks Roblox game events on this phone. It sends game IDs to Roblox for artwork and titles. Raw logs stay on the phone and are never saved.",14,SOFT,false,8);
        if(!running)label(form,"Start Shizuku, then return here to allow Mireu. Without root or a computer, Shizuku needs wireless debugging to start, including after a reboot.",14,WHITE,false,12);
        else if(!PhoneDetection.granted())label(form,"Approve Mireu in the Shizuku prompt. If it doesn’t appear, open Shizuku → Authorized applications and allow Mireu.",14,WHITE,false,12);
        if(enabled)label(form,"Disable stops detection in Mireu. Revoke permission separately in Shizuku.",13,SOFT,false,10);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(manga?"Mihon detection":"Roblox detection").setView(scroll)
            .setNegativeButton("Cancel",null).setPositiveButton(action,(dialog,i)->{
                if(running){
                    if(manga){
                        if(PhoneDetection.granted())MihonAssist.enable(this,true);
                        else try{rikka.shizuku.Shizuku.requestPermission(MihonAssist.REQUEST);}
                        catch(RuntimeException e){Toast.makeText(this,"Check Shizuku access",Toast.LENGTH_SHORT).show();}
                    }else if(!enabled || !PhoneDetection.granted())PhoneDetection.authorize(this);
                }else try{
                    returningFromShizuku=true;
                    startActivity(installed?open:new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://shizuku.rikka.app/download/")));
                }catch(RuntimeException e){returningFromShizuku=false;Toast.makeText(this,"Open Shizuku to continue.",Toast.LENGTH_LONG).show();}
                render();
            });
        if(enabled)builder.setNeutralButton("Disable",(dialog,i)->{if(manga)MihonAssist.enable(this,false);else PhoneDetection.disable(this);render();});
        builder.show();
    }
    void openEditor(int index){
        new Studio(this,index);
    }
    void browseOptions(LinearLayout options){
        browse=option(options,Glyph.SIGNAL,"Browsing status",
            "Show browsing activity with a link to Mireu on GitHub.",Browsing.enabled(this));
        section(sections[ACCESS],"USAGE ACCESS");
        LinearLayout permission=card(sections[ACCESS],10);
        browseInfo=label(permission,"",13,SOFT,false,0);
        usage=button(permission,"Allow usage access",0xff273449,MINT,12);
        LinearLayout apps=box(true);add(options,apps,16);
        for(int i=0;i<RpcProfile.APPS.length;i++){
            LinearLayout item=box(false);item.setGravity(Gravity.CENTER_HORIZONTAL);
            put(apps,item,0,-2,1,0);
            put(item,appIcon(i,34),34,34,0,0);
            label(item,RpcProfile.APPS[i],12,SOFT,false,5).setGravity(Gravity.CENTER);
        }
        divider(options);
        label(options,"Nuvio & Stremio browsing message",13,SOFT,false,12);
        browseLine=button(options,"",0xff302b49,LILAC,9);
        label(options,"Playback, reading and games still show when browsing is off.",13,SOFT,false,10);
        browse.setOnCheckedChangeListener((v,on)->{
            Browsing.enable(this,on);browseSettings();Listener.wake();
        });
        usage.setOnClickListener(v->{
            try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
            catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
        });
        browseLine.setOnClickListener(v->new AlertDialog.Builder(this)
            .setTitle("Nuvio & Stremio browsing message")
            .setSingleChoiceItems(Browsing.LINES,Browsing.line(this),(d,i)->{
                Browsing.choose(this,i);browseSettings();Listener.wake();d.dismiss();
            }).setNegativeButton("Cancel",null).show());
        browseSettings();
    }
    private static final int MENU=0,ACCOUNT=1,PRESENCE=2,ACCESS=3,THEME=4,MISC=5;
    private final LinearLayout[] sections=new LinearLayout[6];
    private int sectionIndex;
    private Dusk skyPreview;

    private void settingsPage(int index,boolean transition){
        sectionIndex=index>=0 && index<sections.length?index:MENU;
        int visible=layout.split && sectionIndex==MENU?ACCOUNT:sectionIndex;
        for(int i=0;i<sections.length;i++)sections[i].setVisibility(i==visible || (layout.split && i==MENU)?View.VISIBLE:View.GONE);
        scrolls[1].scrollTo(0,0);
        if(transition && animate())enter(sections[visible],0,5);
    }
    private void openSettings(int index){
        select(1,true);
        settingsPage(index,false);
    }
    private void finishSetup(){
        if(Policy.needsDetection() && !MihonReader.connected()){
            openSettings(ACCESS);
            readerAccess.post(()->readerAccess.requestRectangleOnScreen(new Rect(0,-dp(200),readerAccess.getWidth(),readerAccess.getHeight()+dp(100))));
            return;
        }
        Policy.Panel missing=Policy.panel(false,Listener.active!=null,!Sharing.notificationBlocked(this),
                Browsing.granted(this),Sharing.batteryExempt(this),!Policy.needsDetection() || MihonReader.connected(),!Bridge.account.isEmpty(),Bridge.busy,Bridge.saved);
        switch(missing){
            case NOTICES: case USAGE: case PLAYBACK: case BATTERY: openSettings(ACCESS);break;
            case READER: openSettings(ACCESS);break;
            default: openSettings(ACCOUNT);
        }
    }
    private void menuEntry(int index,int icon,int accent,int background,String name,String description){
        LinearLayout entry=box(true);add(sections[MENU],entry,11);pad(entry,14,15);
        touch(entry,PANEL,18,0);
        Glyph mark=glyph(entry,icon,42,accent);pad(mark,10,10);mark.setBackground(shape(background,13,0));
        gap(entry,13);
        LinearLayout lines=box(false);put(entry,lines,0,-2,1,0);
        label(lines,name,17,WHITE,true,0);
        label(lines,description,13,SOFT,false,4);
        gap(entry,8);glyph(entry,Glyph.NEXT,19,SOFT);
        entry.setFocusable(true);entry.setContentDescription(name+", "+description);
        entry.setOnClickListener(v->settingsPage(index,true));
        LinearLayout detail=sections[index];
        TextView back=label(detail,"‹  Settings",16,MINT,true,0);
        back.setMinHeight(dp(48));back.setGravity(Gravity.CENTER_VERTICAL);back.setFocusable(true);
        if(layout.split)back.setVisibility(View.GONE);
        back.setContentDescription("Back to Settings");back.setOnClickListener(v->settingsPage(MENU,true));
        label(detail,name,28,WHITE,true,4).setAccessibilityHeading(true);
    }
    void preferences(){
        LinearLayout detailHost=pages[1];
        sections[MENU]=box(false);
        if(layout.split){
            LinearLayout panes=box(true);panes.setGravity(Gravity.TOP);panes.setBaselineAligned(false);
            add(pages[1],panes,0);
            put(panes,sections[MENU],0,-2,.42f,0);gap(panes,18);
            detailHost=box(false);put(panes,detailHost,0,-2,.58f,0);
        }else add(pages[1],sections[MENU],0);
        for(int i=1;i<sections.length;i++){
            sections[i]=box(false);add(detailHost,sections[i],0);
        }
        label(sections[MENU],"Settings",30,WHITE,true,12).setAccessibilityHeading(true);
        menuEntry(ACCOUNT,Glyph.USER,LILAC,0xff302a51,"Discord account","Sign-in and connection status");
        menuEntry(PRESENCE,Glyph.SIGNAL,MINT,0xff153934,"Rich Presence","App layouts and browsing status");
        menuEntry(ACCESS,Glyph.LOCK,0xffa4caff,0xff223253,"Permissions","Activity detection, battery and playback access");
        menuEntry(THEME,Glyph.SPARK,0xffffda86,0xff413226,"Theme","Dashboard sky and animations");
        menuEntry(MISC,Glyph.MIX,0xffffc497,0xff402a25,"Misc","Additional settings");
        button(sections[MENU],"Check for updates",0xff292333,0xffffda8a,11).setOnClickListener(v->updates.check(true));
        String version="Mireu";
        try{version+="   /   B-"+getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        button(sections[MENU],"Click me",0xff252d44,MINT,10).setOnClickListener(v->creator());
        label(sections[MENU],version,13,SOFT,false,16).setGravity(Gravity.CENTER);
        account();
        LinearLayout l=sections[PRESENCE];
        label(l,"Choose an app to edit its Discord card.",15,SOFT,false,8);
        LinearLayout editors=card(l,14);
        for(int i=0;i<RpcProfile.APPS.length;i++){
            int appIndex=i;
            LinearLayout editor=box(true);add(editors,editor,0);
            put(editor,appIcon(i,34),34,34,0,0);gap(editor,12);
            put(editor,text(RpcProfile.APPS[i],16,WHITE,true),0,-2,1,0);
            editor.setMinimumHeight(dp(52));glyph(editor,Glyph.NEXT,18,SOFT);
            editor.setFocusable(true);editor.setContentDescription("Customize "+RpcProfile.APPS[i]);
            touch(editor,PANEL,12,0);
            editor.setOnClickListener(v->openEditor(appIndex));
        }
        if(Bridge.available){
            section(l,"ALL APPS");
            browseOptions(card(l,10));
        }
        l=sections[THEME];
        navigationOptions(l);
        skyPreview=new Dusk(this);
        skyPreview.setBackground(shape(PANEL,20,0));skyPreview.setClipToOutline(true);
        put(l,skyPreview,-1,168,0,18);
        LinearLayout app=card(l,10);
        label(app,"Dashboard sky",16,WHITE,true,1);
        LinearLayout shades=box(true);add(app,shades,12);
        String[] skies={"Dusk","Aurora","Ember"};
        for(int i=0;i<3;i++){
            final int pick=i;
            if(i!=0)gap(shades,8);
            Button b=new Button(this);b.setText(skies[i]);b.setAllCaps(false);b.setTextSize(13);
            b.setLetterSpacing(0);b.setStateListAnimator(null);pad(b,2,6);b.setMinHeight(dp(48));
            b.setOnClickListener(v->{
                getPreferences(MODE_PRIVATE).edit().putInt("sky",pick).apply();chooseSky(pick);if(animate())skyPreview.launch();
            });
            put(shades,b,0,-2,1,0);colors[i]=b;
        }
        chooseSky(getPreferences(MODE_PRIVATE).getInt("sky",0));
        divider(app);
        motion=option(app,Glyph.SPARK,"Animations","Enable motion throughout Mireu.",getPreferences(MODE_PRIVATE).getBoolean("motion",true));
        motion.setOnCheckedChangeListener((v,on)->getPreferences(MODE_PRIVATE).edit().putBoolean("motion",on).apply());
        divider(app);
        visualSwitch(app,Glyph.SPARK,"Startup animation","Glide the dragon into the header on launch when animations are on.","intro",true);
    }
    private Button ytVariant;
    private LinearLayout detectionHelp;
    private void youtubeOptions(LinearLayout parent){
        section(parent,"YOUTUBE");
        LinearLayout panel=card(parent,10);
        label(panel,"While sharing, Mireu checks YouTube controls to identify the player, search and Shorts. Video details come from media sessions. Search terms stay private. Automatic matching sends the playing title and creator to YouTube when the ID is missing.",14,SOFT,false,0);
        button(panel,"Video lookup • optional API",0xff273449,MINT,10).setOnClickListener(v->videoLookup());
        button(panel,"Clear saved video links",0xff273449,WHITE,10).setOnClickListener(v->
            new AlertDialog.Builder(this).setTitle("Clear saved video links?")
                .setMessage("Remove all manually saved YouTube matches on this device.")
                .setNegativeButton("Cancel",null).setPositiveButton("Clear",(dialog,which)->{
                    VideoLink.removeSaved(this);Listener.wake();
                    Toast.makeText(this,"Saved links removed",Toast.LENGTH_SHORT).show();
                }).show());
        ytVariant=button(panel,"YouTube app",0xff273449,MINT,10);
        ytVariant.setOnClickListener(v->pickYoutube());
        button(panel,"YouTube presence",0xff31365c,WHITE,10).setOnClickListener(v->new Studio(this,3));
    }
    private void videoLookup(){
        EditText key=new EditText(this);
        key.setHint("YouTube Data API v3 key");
        key.setSingleLine(true);key.setSaveEnabled(false);
        key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Video lookup")
            .setMessage((AutoVideo.usesApi()?"Using YouTube Data API.":"Using public YouTube search.")+
                " If search fails, you can use your own YouTube Data API v3 key. This sends the playing title and creator to Google and uses your API quota. The key stays in memory until you remove it or Mireu exits.")
            .setView(key).setNegativeButton("Cancel",null)
            .setNeutralButton("Use public search",(d,w)->AutoVideo.configure(""))
            .setPositiveButton("Use API",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=key.getText().toString().trim();
            if(!value.matches("[A-Za-z0-9_-]{20,128}")){key.setError("Enter a valid API key");return;}
            AutoVideo.configure(value);dialog.dismiss();
        });
        dialog.setOnDismissListener(d->key.setText(""));
    }
    private void pickYoutube(){
        if(Listener.enabled && Policy.youtube){
            Toast.makeText(this,"Stop YouTube sharing before switching apps.",Toast.LENGTH_SHORT).show();return;
        }
        java.util.LinkedHashMap<String,String> apps=new java.util.LinkedHashMap<>();
        apps.put("","Automatic • YouTube, Morphe or ReVanced");
        String[] names={"YouTube","Morphe","ReVanced","RVX"};
        for(int i=0;i<names.length;i++)apps.put(YouTube.PACKAGES[i],names[i]+"\n"+YouTube.PACKAGES[i]);
        Intent view=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.youtube.com/watch?v=example"));
        java.util.HashSet<String> browsers=new java.util.HashSet<>();
        Intent generic=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://example.com/"));
        for(android.content.pm.ResolveInfo info:getPackageManager().queryIntentActivities(generic,0))
            browsers.add(info.activityInfo.packageName);
        for(android.content.pm.ResolveInfo info:getPackageManager().queryIntentActivities(view,0)){
            String pkg=info.activityInfo.packageName;
            if(!apps.containsKey(pkg) && !browsers.contains(pkg) && !pkg.equals(getPackageName()) && !pkg.contains("youtube.music"))
                apps.put(pkg,info.loadLabel(getPackageManager())+"\n"+pkg);
        }
        String[] keys=apps.keySet().toArray(new String[0]);
        String[] labels=apps.values().toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Choose your YouTube app")
            .setSingleChoiceItems(labels,java.util.Arrays.asList(keys).indexOf(YouTube.selected),(dialog,index)->{
                dialog.dismiss();
                if(Listener.enabled && Policy.youtube)return;
                Studio.prefs(this,3).edit().putString("package",keys[index]).apply();
                YouTubeScreen.configure(this);render();
            }).setNegativeButton("Cancel",null).show();
    }
    private FrameLayout userButton;
    private TextView initial;
    private ImageView userIcon,accountIcon;
    private Button profileLink,reconnect;
    private String avatarOwner=null;
    private int avatarTicket;
    private void updateUser(){
        String who=Bridge.account;
        if(who.equals(avatarOwner))return;
        avatarOwner=who;
        int ticket=++avatarTicket;
        userIcon.setImageDrawable(null);
        accountIcon.setImageDrawable(null);
        boolean signed=!who.isEmpty();
        String handle=who.split(" ",2)[0];
        userButton.setContentDescription(signed?"Discord account "+handle:"Discord sign-in");
        initial.setText(handle.length()>1?handle.substring(1,handle.offsetByCodePoints(1,1)).toUpperCase(Locale.ROOT):"");
        accountIcon.setVisibility(View.GONE);
        profileLink.setVisibility(View.GONE);
        reconnect.setVisibility(signed && Bridge.saved?View.VISIBLE:View.GONE);
        if(!signed){userIcon.setImageResource(R.drawable.discord_community);return;}
        int pos=who.lastIndexOf('(');
        if(pos>=0 && who.endsWith(")")){
            String id=who.substring(pos+1,who.length()-1);
            if(id.matches("[0-9]{1,20}")){
                profileLink.setVisibility(View.VISIBLE);
                profileLink.setOnClickListener(v->Studio.open(this,"https://discord.com/users/"+id));
            }
        }
        String url=Bridge.avatarUrl();
        if(url==null || !url.startsWith("https://cdn.discordapp.com/"))return;
        new Thread(()->{
            try{
                Bitmap picture=Studio.fetch(url);
                if(picture!=null)runOnUiThread(()->{
                    if(ticket!=avatarTicket || !who.equals(Bridge.account) || isDestroyed())return;
                    userIcon.setImageBitmap(picture);accountIcon.setImageBitmap(picture);
                    accountIcon.setVisibility(View.VISIBLE);
                });
            }catch(Exception unavailable){ /* Keep the account initial. */ }
        },"Mireu-avatar").start();
    }
    void account(){
        LinearLayout l=sections[ACCOUNT];
        LinearLayout c=card(l,10);
        LinearLayout person=box(true);add(c,person,0);
        accountIcon=new ImageView(this);accountIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        accountIcon.setBackground(shape(PANEL,30,0));accountIcon.setClipToOutline(true);
        put(person,accountIcon,56,56,0,0);
        identity=text("",16,WHITE,true);identity.setTextIsSelectable(true);
        identity.setPadding(dp(10),0,0,0);put(person,identity,0,-2,1,0);
        label(c,"Your saved sign-in is protected by Android Keystore. Switching accounts in Discord keeps sharing linked to the account shown here.",14,SOFT,false,10);
        login=button(c,"Sign in with Discord",LILAC,BG,14);
        profileLink=button(c,"View Discord profile  ↗",LINE,LILAC,12);
        reconnect=button(c,"Reconnect Discord",LINE,MINT,8);
        reconnect.setOnClickListener(v->{
            if(!Bridge.recover())Toast.makeText(this,"Reconnect unavailable. Try again shortly.",Toast.LENGTH_SHORT).show();
        });
        forget=button(c,"Sign out",0xff382333,ROSE,10);
        l=sections[ACCESS];
        section(l,"ACTIVITY DETECTION");
        LinearLayout detection=card(l,10);
        label(detection,"One accessibility service for Mihon, YouTube and Roblox. Only the selected app is checked while you share. Nuvio and Stremio do not need it.",14,SOFT,false,0);
        readerAccess=button(detection,"Enable activity detection",0xff273449,MINT,12);
        readerAccess.setOnClickListener(v->{
            try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}
            catch(ActivityNotFoundException | SecurityException e){Toast.makeText(this,"Open Android Settings → Accessibility",Toast.LENGTH_LONG).show();}
        });
        detectionHelp=box(false);add(detection,detectionHelp,0);
        label(detectionHelp,"In Installed apps, turn on Mireu • Activity detection.",14,WHITE,false,10);
        if(Build.VERSION.SDK_INT>=33){
            label(detectionHelp,"Blocked by Android? If you trust this build, open App info and tap ⋮ → Allow restricted settings. Then return to Accessibility.",13,SOFT,false,8);
            button(detectionHelp,"Open Mireu app info",LINE,WHITE,8).setOnClickListener(v->openBatterySettings(true));
        }
        section(l,"BACKGROUND BATTERY ACCESS");
        LinearLayout power=card(l,10);
        batteryStatus=label(power,"",16,WHITE,true,0);
        batteryHelp=label(power,"",14,SOFT,false,9);
        batterySettings=button(power,"Disable battery optimization",0xff273449,MINT,12);
        batterySettings.setOnClickListener(v->openBatterySettings(false));
        batteryFallback=button(power,"Open Mireu app info",LINE,WHITE,9);
        batteryFallback.setOnClickListener(v->openBatterySettings(true));
        if(Bridge.available)youtubeOptions(l);
        section(l,"PLAYBACK ACCESS");
        LinearLayout a=card(l,10);
        access=label(a,"",16,WHITE,true,0);
        label(a,"Android grants broad notification access. Mireu checks media sessions only for your selected app and ignores notification text.",14,SOFT,false,9);
        settings=button(a,"Manage notification access",0xff273449,MINT,14);
        section(l,"NOTIFICATIONS");
        LinearLayout alerts=card(l,10);
        label(alerts,"See when sharing is active and stop it from your notification shade.",14,SOFT,false,0);
        notificationSettings=button(alerts,"Allow sharing notifications",0xff273449,MINT,10);
        notificationSettings.setVisibility(Bridge.available?View.VISIBLE:View.GONE);
        l=sections[MISC];
        label(l,"No additional settings yet.",15,SOFT,false,12);
        if(!Bridge.available)c.setVisibility(View.GONE);
    }
    String clock(long ms){
        long s=ms/1000;
        return s<3600?String.format(Locale.ROOT,"%d:%02d",s/60,s%60):String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,s/60%60,s%60);
    }
    void render(){
        // Render without cancelling an in-progress Discord or listener reconnect.
        boolean live=Listener.enabled,playing=!Listener.title.isEmpty();
        linked=!Bridge.account.isEmpty();connected=Listener.active!=null;
        boolean battery=Sharing.batteryExempt(this);
        boolean ready=Sharing.ready(this,battery);
        batteryStatus.setText(battery?"Battery optimization off":"Required • Battery optimization on");
        batteryStatus.setTextColor(battery?MINT:0xffffc497);
        batteryHelp.setText(battery?"Background access granted. Turning optimization back on stops sharing.":BATTERY_HELP+"\n\n"+BATTERY_STEPS);
        batteryFallback.setVisibility(battery?View.GONE:View.VISIBLE);
        batterySettings.setText(battery?"Manage in app info":"Disable battery optimization");
        updateChoice(first,0,live);
        updateChoice(second,1,live);
        updateChoice(third,2,live);
        updateChoice(fourth,3,live);updateChoice(fifth,4,live);
        if(ytVariant!=null){
            ytVariant.setText(YouTube.selected.isEmpty()?"YouTube app • Automatic":YouTube.selected);
        }
        readerAccess.setText(MihonReader.connected()?"Activity detection enabled • Manage":"Enable activity detection");
        detectionHelp.setVisibility(MihonReader.connected()?View.GONE:View.VISIBLE);
        if(!live && lockToast!=null){lockToast.cancel();lockToast=null;}
        if(activityApp!=Policy.index()){
            activityApp=Policy.index();detailsOpen=false;
            sourceIcon.removeAllViews();put(sourceIcon,appIcon(activityApp,42),42,42,0,0);
        }
        selected.setText(Policy.source());
        int count=(battery?1:0)+(connected?1:0)+(linked?1:0)+(Browsing.granted(this)?1:0)+(Sharing.notificationBlocked(this)?0:1);
        summary.setClickable(live || !ready);summary.setFocusable(live || !ready);
        summary.setTextColor(live?MINT:SOFT);
        summary.setText(live?"Sharing "+Policy.source()+"  •  View activity  ›":ready?"":"Setup • "+count+" of 5 requirements complete");
        if(!linked && !Bridge.busy)summary.setText("Discord offline • sign in from Settings");
        else if(!live && !battery)summary.setText("Allow background battery access  ›");
        else if(Policy.needsDetection() && !MihonReader.connected())summary.setText("Enable activity detection in Permissions  ›");
        notificationSettings.setText(Sharing.notificationBlocked(this)?"Allow sharing notifications":"Notifications allowed • Manage");
        boolean restoring=live && (!connected || !linked || Bridge.busy);
        boolean hidden=live && Policy.mihon && !Listener.privacyReason.isEmpty();
        boolean showCover=live && playing && !hidden && !"Browsing".equals(Listener.status);
        if(hidden)summary.setText("Mihon • reading details hidden  ›");
        boolean failed=!Bridge.connectionError.isEmpty() || (live && Listener.retrying());
        String pause=Listener.deliveryNotice();
        String flag=!Bridge.available?"Local":hidden?"Hidden":Bridge.busy?"Connecting":
            failed?(live && linked?"Retrying":"Disconnected"):restoring?"Connecting":!live?"Private":
            !pause.isEmpty()?"Waiting":Listener.accepted()?"Sharing":"Waiting";
        int ink=flag.equals("Sharing")?MINT:(flag.equals("Disconnected") || flag.equals("Retrying"))?ROSE:
            flag.equals("Waiting")?0xffffda86:flag.equals("Connecting")?LILAC:SOFT;
        if(!("●  "+flag).contentEquals(badge.getText())){
            badge.setText("●  "+flag);badge.setTextColor(ink);
            badge.setBackground(shape(0xff202739,20,0));
            presenceState.setText(flag.equals("Private")?"Off":flag);
            presenceState.setTextColor(ink);
            presenceState.setBackground(shape((ink&0xffffff)|0x20000000,16,0));
        }
        if(toggle.isSelected()!=live || toggle.getTag()==null){
            boolean changed=toggle.getTag()!=null;toggle.setTag(Boolean.TRUE);toggle.setSelected(live);
            toggle.setText(live?"Stop sharing":"Start sharing");
            touch(toggle,live?0xff342333:MINT,15,0);toggle.setTextColor(live?ROSE:BG);
            if(changed && animate() && page==2)enter(share,0,4);
        }
        gameAccess.setVisibility(Policy.roblox || Policy.mihon?View.VISIBLE:View.GONE);
        if(Policy.mihon)gameAccess.setText(MihonAssist.label(this));
        if(Policy.roblox){
            gameAccess.setText(PhoneDetection.label(this));

        }
        String help;
        if(!Bridge.available)help="Preview only. Discord is unavailable in this build.";
        else if(hidden)help=Listener.privacyReason;
        else if(Bridge.busy)help="Connecting to Discord…";
        else if(failed)help=live?"Discord update failed. Retrying…":"Reconnect in Settings → Discord account.";
        else if(restoring)help="Restoring the connection…";
        else if(!live && !Listener.lastStop.isEmpty())help=Listener.lastStop;
        else if(!live && !ready)help="Finish setup to share your activity.";
        else if(Policy.roblox)help=live?(playing?"Open details for detection results.":"Open Roblox to share."):"Use Shizuku to detect the experience and its link automatically.";
        else if(!live)help=Policy.mihon?"Share what you’re reading on Discord.":Policy.youtube?
            "Share videos on Discord, including background playback.":"Share what you’re watching on Discord, even when paused.";
        else if(!pause.isEmpty())help="Waiting for Discord to accept updates.";
        else if(Listener.accepted())help="Your latest activity was sent to Discord.";
        else if(playing || "Browsing".equals(Listener.status) || "AFK".equals(Listener.status))help="Updating your Discord activity…";
        else if(Listener.status.equals("Mihon library hidden") || Listener.status.equals("YouTube browsing hidden"))help="Browsing is hidden. "+(Policy.mihon?"Open a chapter to share.":"Play a video to share.");
        else help=Policy.mihon?"Open a chapter in Mihon.":"Start watching in "+Policy.source()+".";
        if(!help.contentEquals(presenceHelp.getText()))presenceHelp.setText(help);
        if(live && !hidden)summary.setText(flag+"  •  "+Policy.source()+"  ›");
        summary.setVisibility(summary.length()==0?View.GONE:View.VISIBLE);
        boolean away="AFK".equals(Listener.status);
        boolean browsing=live && ("Browsing".equals(Listener.status) || away) && !playing;
        title.setText(playing?Listener.title:browsing?(Policy.index()<2?Policy.browsingTitle(Policy.index()):"Browsing "+Policy.source()):"Nothing playing");
        sub.setText(playing?Listener.subtitle:browsing?(away?"AFK":Browsing.LINES[Browsing.line(this)]):connected?"Start watching in "+Policy.source()+".":"Connect playback to see your titles here.");
        sub.setVisibility(playing && Listener.subtitle.isEmpty()?View.GONE:View.VISIBLE);
        state.setText(live && (playing || browsing)?Listener.status:"Activity preview");
        Bitmap visibleArt=Policy.mihon?(showCover?MangaCover.preview:null):Listener.art;
        if(shown!=visibleArt){
            shown=visibleArt;cover.setImageBitmap(shown);
        }
        cover.setVisibility(shown==null?View.GONE:View.VISIBLE);
        title.setPadding(shown==null?0:dp(12),0,0,0);sub.setPadding(shown==null?0:dp(12),0,0,0);
        long total=Listener.duration, pos=Listener.position;
        bar.setProgress(total>0?(int)(pos*1000/total):0);
        elapsed.setText(clock(pos));remaining.setText(total>0?"−"+clock(Math.max(0,total-pos)):"–:––");
        int timeline=playing && total>0 && !hidden?View.VISIBLE:View.GONE;
        bar.setVisibility(timeline);((View)elapsed.getParent()).setVisibility(timeline);
        String message=Listener.result;
        if(live && !pause.isEmpty())message=pause;
        if(!live)message=ready?"Share "+Policy.source()+" titles and progress, including when paused. Automatic artwork is on.":"Complete setup in Settings to share "+Policy.source()+".";
        if(Policy.mihon){
            title.setText(playing?Listener.title:"Mihon");
            sub.setVisibility(View.VISIBLE);
            sub.setText(playing?Listener.subtitle:"Open Mihon and reveal the reader toolbar");
            if(live && "Reading".equals(Listener.status))
                state.setText("Reading • "+clock(Listener.readingTime.millis(SystemClock.elapsedRealtime())));
            elapsed.setText(total>0?"Page "+pos:"");remaining.setText(total>0?"of "+total:"");
            if(!live)message=!MihonReader.connected()?"Enable activity detection in Settings → Permissions.":ready?"Share the manga title, chapter and page on Discord. Jikan or AniList receives titles for covers and author credits.":"Complete setup in Settings.";
        }
        if(Policy.youtube){
            title.setText(playing?Listener.title:"YouTube");
            sub.setText(browsing || playing?Listener.subtitle:live?Listener.status:"Open a regular YouTube video");
            if(!live)message=!MihonReader.connected()?"Enable activity detection in Settings → Permissions.":ready?"Sharing includes audio-only playback and background autoplay. Search text stays private.":"Complete setup in Settings.";
        }
        if(Policy.roblox){
            title.setText(live && playing?Listener.title:"Roblox");
            sub.setVisibility(View.VISIBLE);
            sub.setText(live?(playing?(Listener.subtitle.isEmpty()?(Roblox.name.isEmpty()?Roblox.MOBILE:"Playing on mobile"):Listener.subtitle):"Waiting for Roblox"):
                "Automatic detection");
            message=Roblox.diagnostic+(live?"\n"+Listener.result:"");
            if(live && !playing && PhoneDetection.suspended() && !Roblox.name.isEmpty()){
                title.setText(Roblox.name);state.setText("Last game");
                sub.setText("Sharing paused • return to Roblox");
            }
        }
        if(hidden){
            title.setText("Mihon");
            state.setText("Private");
            sub.setText(Listener.privacyReason);
            message="Reading details are hidden from Discord. Sharing resumes automatically for verified non-explicit titles.";
        }
        if(restoring)message=connected?"Reconnecting to Discord • sharing stays enabled":"Restoring playback access…";
        if(!live && !Listener.lastStop.isEmpty())message="Sharing stopped • "+Listener.lastStop+"\n"+message;
        if(Policy.mihon && live && playing && !Listener.lastReader.isEmpty())message+="\nLast check • "+Listener.lastReader;
        tryCover.setVisibility(Policy.mihon && showCover && !MangaCover.status.isEmpty()?View.VISIBLE:View.GONE);
        tryCover.setEnabled(!MangaCover.status.startsWith("Looking"));
        if(Policy.mihon && (showCover || !live || (!hidden && !MangaCover.status.isEmpty()))){
            String coverInfo=!live?"Enabled • start sharing":
                MangaCover.status.isEmpty()?"Enabled • waiting for a manga title":MangaCover.status;
            message+="\nCover • "+coverInfo;
            if(live && !MangaCover.delivery.isEmpty())message+="\n"+MangaCover.delivery;
        }
        RpcProfile profile=Studio.load(this,Policy.index());
        if(live && Policy.youtube){
            if(!Listener.thumbnailNote.isEmpty())message+="\nThumbnail • "+Listener.thumbnailNote;
            if(!Listener.buttonNote.isEmpty())message+="\nButtons • "+Listener.buttonNote;
        }
        for(int i=4;i<=6;i+=2){
            if(!profile.fields[i].isEmpty() && profile.fields[i+1].isEmpty()){
                message+="\nButton "+(i/2-1)+" needs a link. Tap Customize presence to add one or clear the label.";
                break;
            }
        }
        result.setText(message+(Policy.mihon || Artwork.status.isEmpty()?"":"\n"+Artwork.status));
        boolean hasDetails=live || failed || !Listener.lastStop.isEmpty();
        detailsToggle.setVisibility(hasDetails?View.VISIBLE:View.GONE);
        detailsToggle.setText(detailsOpen?"Hide details  ▴":"Show details  ▾");
        result.setVisibility(hasDetails && detailsOpen?View.VISIBLE:View.GONE);
        step.setVisibility(!live && !ready?View.VISIBLE:View.GONE);
        step.setText("Finish setup");
        toggle.setVisibility(Bridge.available && (live || ready)?View.VISIBLE:View.GONE);
        toggle.setEnabled(live || ready);
        toggle.setAlpha(toggle.isEnabled()?1f:.5f);
        access.setText(connected?"Playback detection ready":"Access needed");
        settings.setText(connected?"Manage notification access":"Open notification access");
        badge.setContentDescription("Discord presence, "+flag);
        identity.setText(!Bridge.ready?"Discord unavailable • reopen Mireu":!Bridge.connectionError.isEmpty()?Bridge.connectionError:(linked?Bridge.account:Bridge.busy?"Waiting for Discord…":Bridge.saved?"Saved account • disconnected":"No account connected")+Bridge.note());
        updateUser();updateLiveCard();
        forget.setVisibility(Bridge.saved || linked?View.VISIBLE:View.GONE);
        login.setVisibility(linked?View.GONE:View.VISIBLE);
        login.setText(Bridge.busy?"Cancel":Bridge.saved?"Reconnect":"Sign in with Discord");
        login.setEnabled(Bridge.ready);
        updatePanel(battery);
    }
    final Runnable refresh=new Runnable(){public void run(){render();h.postDelayed(this,750);}};
    public void onCreate(Bundle b){
        super.onCreate(b);
        android.content.res.Configuration config=getResources().getConfiguration();
        layout=new WindowLayout(config.screenWidthDp,config.screenHeightDp,config.fontScale);
        PhoneDetection.init(this);
        Policy.Nuvio version=savedNuvio();
        if(version!=null && !Listener.enabled)Listener.setNuvio(version);
        if(b!=null && !Listener.enabled)Listener.choose(b.getInt("source",0));
        YouTubeScreen.configure(this);
        shell();apps();dashboard();preferences();appearance();setupPanel();
        SharedPreferences prefs=getPreferences(MODE_PRIVATE);
        settings.setOnClickListener(v->{
            try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
            catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
        });
        if(Bridge.available){
            login.setOnClickListener(v->{
                if(Bridge.busy) Bridge.close();
                else Bridge.connect();
            });
            forget.setOnClickListener(v->new AlertDialog.Builder(this)
                .setTitle("Sign out of Discord?")
                .setMessage("Stops sharing and removes the saved sign-in from this phone.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Sign out",(dialog,which)->{
                    reviewedError=false;
                    Bridge.disconnect();
                    select(0,false);
                    render();
                }).show());
            Bridge.init(this);
            notificationSettings.setOnClickListener(v->{
                if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0 &&
                    (!getPreferences(MODE_PRIVATE).getBoolean("asked",false) || shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS))){
                    getPreferences(MODE_PRIVATE).edit().putBoolean("asked",true).apply();
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},POST_REQUEST);
                    return;
                }
                try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}
                catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_SETTINGS));}
            });
            toggle.setOnClickListener(v->{
                if(Listener.enabled){Listener.stopSharing();render();return;}
                if(!Sharing.ready(this)){finishSetup();return;}
                if(Policy.index()==0 && savedNuvio()==null){
                    pickNuvio(()->toggle.performClick());
                    return;
                }
                if(!Sharing.begin(this))return;
                Listener.lastStop=Listener.lastReader="";
                Listener.enabled=true;
                MihonReader.route();
                Listener.result="Sharing enabled • waiting for playback";
                Listener.active.check();render();
            });
        }
        showCategory(b==null?(Policy.roblox?2:Policy.mihon?1:0):b.getInt("category",0),false);
        settingsPage(b==null?MENU:b.getInt("section",MENU),false);
        select(b==null?0:b.getInt("page",0),false);
        render();
        if(b==null && animate() && prefs.getBoolean("intro",true))intro();
    }
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putInt("page",page);out.putInt("source",Policy.index());
        out.putInt("category",category);out.putInt("section",sectionIndex);
    }
    protected void onResume(){
        super.onResume();updates.resume();Bridge.visible(true);browseSettings();refresh.run();
        if(returningFromShizuku){
            returningFromShizuku=false;
            if(Policy.mihon && !Listener.enabled && PhoneDetection.available())gameSetup();
            else if(Policy.roblox && !Listener.enabled && PhoneDetection.available() &&
                (!PhoneDetection.enabled(this) || !PhoneDetection.granted()))gameSetup();
        }
    }
    protected void onPause(){updates.pause();Bridge.visible(false);h.removeCallbacks(refresh);super.onPause();}
    protected void onDestroy(){if(updates!=null)updates.close();if(isFinishing() && !Listener.enabled)Bridge.close();super.onDestroy();}
}
