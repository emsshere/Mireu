package app.presence;
import java.nio.charset.StandardCharsets;

final class Policy {
    // Preserve the initial recovery sequence, then check gently during outages.
    static long reconnectDelay(int attempts,long requested){
        long local=attempts<3 ? 3000L << (2*attempts)
                : Math.min(300000L,60000L << Math.min(3,attempts-3));
        return Math.max(local,requested);
    }
    enum Panel { NOTICES, PLAYBACK, USAGE, BATTERY, READER, LOGIN, CONNECT, RECONNECT, HOME }
    static Panel panel(boolean done,boolean playback,boolean notices,boolean usage,boolean battery,
                       boolean reader,boolean linked,boolean busy,boolean saved){
        if(!done){
            if(!notices)return Panel.NOTICES;
            if(!playback)return Panel.PLAYBACK;
            if(!usage)return Panel.USAGE;
            if(!battery)return Panel.BATTERY;
            if(!reader)return Panel.READER;
        }
        if(busy)return saved?Panel.RECONNECT:Panel.CONNECT;
        return linked?Panel.HOME:Panel.LOGIN;
    }
    // Match source metadata, never a substring of a manga title.
    private static final java.util.regex.Pattern PRIVATE_SOURCE=java.util.regex.Pattern.compile(
        "(?iu)^(?:[^•·]{1,48}[•·] *)?(?:hitomi(?:[.]la)?|akuma(?:[.]moe)?) *[(](?:[a-z]{2,3}(?:[-_][a-z]{2,4})?)[)]$");
    static boolean adultSource(String label){
        return PRIVATE_SOURCE.matcher(label.replaceAll("[\\p{Cf}\\p{So}]","").replaceAll("[\\s\\p{Zs}]+"," ").trim()).matches();
    }
    private static final java.util.regex.Pattern PRIVATE_TAG=java.util.regex.Pattern.compile(
        "(?iu)^(?:hentai|pornographic|pornography|pornografisch|explicit sex|sexually explicit|nsfw|lolicon|shotacon|blowjob|footjob|threesome|ffm threesome|defloration|18[+])$");
    static boolean explicitTag(String tag){
        String label=tag.replaceAll("[♀♂︎️]","").trim();
        return PRIVATE_TAG.matcher(label).matches();
    }
    static String libraryLine(boolean share,boolean filter,String category){
        String fallback="Exploring manga";
        if(!share || category==null || category.length()>96 || category.matches("(?s).*\\p{Cntrl}.*"))return fallback;
        String t=category.trim();
        if(t.isEmpty() || !clean(t).equals(t) || t.matches("(?iu)^(library|bibliotheek|browse|bladeren|history|geschiedenis|updates|more|meer|[0-9]+)$")
                || t.matches("(?is).*(?:www\\.|@|[/?#=]|[\\u202a-\\u202e\\u2066-\\u2069]).*"))return fallback;
        if(filter && (explicitTag(t) || adultSource(t) || t.matches("(?iu).*(nsfw|18\\+|hentai|explicit|adult|porn|hitomi|akuma|r-?18|xxx).*")))return fallback;
        return clean("Exploring "+t);
    }
    static boolean privateManga(boolean enabled,boolean library,boolean flagged,String rating){
        return enabled && (flagged || (!library && !"general".equals(rating)));
    }
    static String privacyReason(boolean flagged,String rating,boolean unnamed,boolean checking){
        if(flagged || "explicit".equals(rating))return "Hidden by NSFW filter";
        if(unnamed)return "Open the chapter list to verify this title";
        return checking?"Checking manga rating…":"Unverified title • kept private";
    }
    static volatile boolean stremio,youtube,roblox;
    static volatile boolean mihon;
    static boolean needsDetection(){return mihon || youtube;}
    static int index(){return roblox?4:youtube?3:mihon?2:stremio?1:0;}
    static String source(){return roblox?"Roblox":youtube?"YouTube":mihon?"Mihon":stremio?"Stremio":"Nuvio";}
    static boolean locked(boolean sharing,boolean target){
        return locked(sharing,target?1:0);
    }
    static boolean locked(boolean sharing,int target){return sharing && index()!=target;}
    static boolean navigation(String s){
        return s.trim().matches("(?iu)^(?:vorige|volgende|previous|next|prev[.]?)(?: +(?:hoofdstuk|chapter))? *(?:[:：].*)?$");
    }
    static int studioSection(int field){return Math.min(field,4);}
    static boolean chapterCount(String s){
        return s.trim().matches("(?iu)^[0-9.,]+[\\s\\p{Zs}]+(?:hoofdstuk(?:ken)?|chapters?)$");
    }
    // A wrapped creator list below a one-line heading can be much taller.
    static boolean preferHeading(int top,int height,int oldTop,int oldHeight){
        return top<oldTop || (top==oldTop && height>oldHeight);
    }
    static boolean creatorList(String value){
        String[] parts=value.split("[,、，] *",-1);
        if(parts.length<5)return false;
        for(String part:parts)if(part.isEmpty() || part.length()>36 || part.trim().split(" +").length>4)return false;
        return true;
    }
    static boolean blameSeries(String title){
        return "BLAME!".equalsIgnoreCase(java.text.Normalizer.normalize(title,java.text.Normalizer.Form.NFKC).trim());
    }
    // Exclude prose and UI labels even if scrolling moves them into the title area.
    static boolean plausibleMangaTitle(String text){
        String s=text.trim();
        if(s.isEmpty() || s.endsWith("…") || s.endsWith("...") || s.length()>240)return false;
        if(s.length()>=65 && (s.endsWith(".") || s.contains(". ") || s.contains("。")))return false;
        return !s.matches("(?iu)^(?:in library|not in library|add to library|in bibliotheek|webview|tracker|n/a|description|synopsis|unknown author|onbekende auteur|[0-9.,]+(?: trackers?)?)$")
            && !s.matches("(?iu)^(?:[0-9]+[- ]year[- ]old|[0-9]+ years (?:ago|old)) .{38,}")
            && !s.matches(".*[★☆•].*") && !s.matches("(?iu).*[(][a-z]{2}(?:-[a-z]{2})?[)]$");
    }
    static boolean detailTitle(String text,int left,int top,int width,int screenWidth,float dp,boolean action){
        // Mihon phone layout places title to the right of the cover. The
        // collapsed toolbar can move to the left but stays above the list.
        if(!plausibleMangaTitle(text) || top<0 || width<=0)return false;
        return left>=screenWidth*.22 || (top<=dp*88 && width<screenWidth*.84 && left>=dp*30)
            || (action && top<dp*160 && width<screenWidth*.87 && left>=dp*16);
    }
    static String mangaLookup(String raw){
        return raw.trim().equalsIgnoreCase("CigaCherry")?"Cigarette & Cherry":raw;
    }
    static int mangaCatalog(String key){
        if(key.equals("hirayasumi"))return 132288;
        if(key.equals("cigarettecherry") || key.equals("cigaretteandcherry"))return 102215;
        return 0;
    }
    static final String GIE_WEB="https://webtoon-phinf.pstatic.net/20260103_141/1767441438022F7syO_JPEG/fd3c4825-8ed2-4eaf-acf1-38c5f8efd1c14930480110809535341.jpg";
    static final String GIE_GLOBAL="https://globalcomix.com/img/processed/comic-cover/49b7002f09e3756bf592b85eaaee3f9e/164043_c328a43c619594045b4ce6090d9f450d_large.webp";
    static boolean publisherCover(String key,boolean filtered,String rating){
        return "giegie".equals(key) && (!filtered || "general".equals(rating));
    }
    static boolean retryChapterCover(boolean entering,boolean missing,boolean pending,long elapsed){
        return entering && missing && !pending && elapsed>=10000;
    }
    static long coverBackoff(int failures,boolean temporary){
        if(!temporary)return 30000;
        return Math.min(60000L,4000L<<Math.min(4,Math.max(0,failures-1)));
    }
    static boolean mangaHeading(String s,int top,int centerX,int height,int w,int h,float dp){
        if(top>h*.33 || centerX<w*.26 || height<dp*21 || height>h*.32)return false;
        if(height>dp*82 && (top>h*.22 || centerX<w*.45))return false;
        return plausibleMangaTitle(s) && !creatorList(s) && !chapterCount(s) && !navigation(s) && !chapterLabel(s)
            && !s.matches("(?iu)^(?:[0-9]+|tracker|bibliotheek|library|webview|in bibliotheek|chapter|hoofdstuk|ongoing|completed|voltooid|lopend|[0-9]+ trackers?)$")
            && !s.matches("(?iu)^(?:voltooid|ongoing|completed|lopend|hiatus|unknown|onbekend|cancelled|geannuleerd) *[•·].*")
            && !s.matches("[0-9]{1,4}[-/][0-9]{1,2}[-/].*");
    }
    static String catalogQuery(String title){
        String s=title.replaceAll("[–—]", "-").replaceAll("[\\s\\p{Zs}]+"," ").trim();
        if(s.codePointCount(0,s.length())<=70)return s;
        int end=s.offsetByCodePoints(0,58);
        int space=s.lastIndexOf(' ',end);
        return s.substring(0,space>=32?space:end);
    }
    static boolean chapterLabel(String s){
        return s.matches("(?iu)^(?:(?:vol(?:ume)?|deel)[. ]*[0-9]+[ .,:–-]*)?(?:ch(?:apter)?|cpt|cap|ep(?:isode)?|delivery|hoofdstuk|part|deel|vol(?:ume)?)[. #:-]*[0-9].*")
            || s.matches("(?iu)^(?:extra|bonus|prologue|epilogue|special|oneshot|one-shot)(?:[ :.-].*)?$");
    }
    static String chapterTap(String text){
        for(String line:text.split("[\r\n]+")){
            String s=clean(line);
            if(navigation(s))return "";
            if(chapterLabel(s))return s;
        }
        return "";
    }
    static int[] pages(String text){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)^(?:(?:page|pagina) *)?([0-9]{1,5}) *(?:/|of|van) *([0-9]{1,5})(?: *[•·●])?$").matcher(text.trim());
        if(!m.matches())return null;
        int now=Integer.parseInt(m.group(1)),max=Integer.parseInt(m.group(2));
        return now>0 && now<=max?new int[]{now,max}:null;
    }
    static String reading(String chapter,int page,int total){
        String suffix=page>0 && page<=total?"Page "+page+"/"+total:"";
        String name=clean(chapter);
        if(name.isEmpty())return suffix.isEmpty()?"Reading in Mihon":suffix;
        if(suffix.isEmpty())return name;
        suffix=" • "+suffix;
        while((name+suffix).getBytes(StandardCharsets.UTF_8).length>125)
            name=name.substring(0,name.offsetByCodePoints(name.length(),-1));
        return name+suffix;
    }
    static String credit(String title,String author){
        String by=clean(author);
        if(by.isEmpty())return title;
        String line=title+" — "+by;
        return clean(line).equals(line)?line:title;
    }
    static final class ReadingTime {
        private String title="";
        private long elapsed,started=-1,epoch;
        void clear(){title="";elapsed=epoch=0;started=-1;}
        long update(String book,boolean reading,long now,long wall){
            if(book.isEmpty()){clear();return 0;}
            if(!title.equals(book)){clear();title=book;}
            if(!reading){
                if(started>=0)elapsed+=Math.max(0,now-started);
                started=-1;epoch=0;
            }else if(started<0){
                started=now;epoch=(wall-elapsed)/1000;
            }
            return epoch;
        }
        long millis(long now){return elapsed+(started<0?0:Math.max(0,now-started));}
    }
    static String lockMessage(){return "Please disable "+source()+" first.";}
    enum Nuvio {
        MOBILE("Nuvio Standard","com.nuvio.app"),
        ENHANCED("Nuvio Enhanced","com.nuvio.media");
        final String label,pkg;
        Nuvio(String label,String pkg){this.label=label;this.pkg=pkg;}
        static Nuvio saved(String pkg){
            for(Nuvio version:values())if(version.pkg.equals(pkg))return version;
            return null;
        }
    }
    static volatile Nuvio nuvio=Nuvio.MOBILE;
    static String browsingTitle(int app){
        return app==0 && nuvio==Nuvio.ENHANCED?"Browsing Nuvio Enhanced":
            app==0?"Browsing Nuvio":"Browsing Stremio";
    }
    static boolean mihonMain(String pkg,String cls){
        return "app.mihon".equals(pkg) && "eu.kanade.tachiyomi.ui.main.MainActivity".equals(cls);
    }
    // Unknown output or conflicting resumed activities never establish foreground.
    static int mihonResumed(String line){
        String s=line.trim();
        if(!(s.startsWith("topResumedActivity=") || s.startsWith("mResumedActivity:")
                || s.startsWith("ResumedActivity:")))return 0;
        return s.matches(".*ActivityRecord[^ ]* +u[0-9]+ +app[.]mihon/eu[.]kanade[.]tachiyomi[.]ui[.]main[.]MainActivity[ }].*")?1:-1;
    }
    static boolean allowMihonFallback(boolean missingRoot,boolean safe,boolean browsing,
            boolean filter,boolean reader,boolean confirmed){
        return missingRoot && safe && browsing && !filter && !reader && confirmed;
    }
    static boolean allowed(String pkg){return roblox?"com.roblox.client".equals(pkg):!youtube && (mihon?"app.mihon":stremio?"com.stremio.one":nuvio.pkg).equals(pkg);}
    enum Connection { PUBLISH, WAIT, STOP }
    static Connection connection(boolean permitted,boolean bound,boolean linked,boolean reconnecting){
        if(!permitted || (!linked && !reconnecting))return Connection.STOP;
        if(!bound || !linked || reconnecting)return Connection.WAIT;
        return Connection.PUBLISH;
    }
    static boolean ready(boolean playback,boolean notices,boolean usage,boolean battery,boolean discord){
        return playback && notices && usage && battery && discord;
    }
    static String[] stream(String title,String sub){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "(?iu)^(.+?)\\s*(?:[-–—•|:]\\s*|\\s+)(S[0-9]{1,4} *E[0-9]{1,5}\\b.*)$").matcher(title);
        if(m.matches()) return new String[]{m.group(1).trim(),m.group(2)};
        if(episode(sub)==null && sub.matches("(?i)[0-9]{1,4}x[0-9]{1,5}\\b.*"))
            sub="S"+sub.replaceFirst("(?i)x","E");
        return new String[]{title,sub};
    }
    static String mangaText(String s){
        if(s==null || s.length()>512)return "";
        String text=s.replaceAll("[\\p{Cntrl}\\p{Zs}]+"," ").trim();
        return clean(text).isEmpty()?"":text;
    }
    static String clean(String s) {
        if (s == null) return "";
        s = s.replaceAll("\\p{Cntrl}", " ").trim();
        if (s.matches("(?i).*(://|magnet:|www\\.|/storage/|token=|signature=).*")) return "";
        StringBuilder out = new StringBuilder();
        int bytes = 0;
        for(int i=0; i<s.length();) {
            int cp = s.codePointAt(i);
            String c = new String(Character.toChars(cp));
            bytes += c.getBytes(StandardCharsets.UTF_8).length;
            if(bytes > 125) break;
            out.append(c);
            i += Character.charCount(cp);
        }
        return out.toString().trim();
    }
    static int[] episode(String text){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "(?iu)^(?:[SMT]|Сезон|第) *([0-9]{1,4}) *(?:[EBT]|еп[.]?|季 *第) *([0-9]{1,5})(?![0-9])").matcher(text);
        if(!m.find()) return null;
        return new int[]{Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2))};
    }
    static String movieBase(String s){
        return s.trim().replaceFirst("\\s+\\((?:19|20)[0-9]{2}\\)$","").trim();
    }
    static String movieYear(String s){
        s=s.trim();
        if(s.matches("\\(?(19|20)[0-9]{2}\\)?")) return s.replace("(","").replace(")","");
        return movieBase(s).equals(s)?"":s.substring(s.length()-5,s.length()-1);
    }
    static String filmKey(String text){
        return java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC)
            .replaceAll("[\\p{Cf}’‘ʼ'`´]","").replaceAll("[\\p{Z}\\s]+"," ").trim();
    }
    static boolean videoRelease(String type,String label){
        return "movie".equalsIgnoreCase(type) || "video".equalsIgnoreCase(type)
            || "tvMovie".equalsIgnoreCase(type) || "feature".equalsIgnoreCase(label)
            || "video".equalsIgnoreCase(label) || "TV movie".equalsIgnoreCase(label);
    }
    // Known alternate titles for the 1985 OVA. Never override an explicit different year.
    static boolean egg1985(String name,String year,long duration){
        String k=filmKey(name);
        return (k.equalsIgnoreCase("Angels Egg") || k.equalsIgnoreCase("Tenshi no Tamago") || k.equals("天使のたまご"))
            && (year.equals("1985") || (year.isEmpty() && duration>=68*60000L && duration<=75*60000L));
    }
    static boolean movie(String name,String sub){
        return sub.isEmpty() || (episode(sub)==null &&
            (filmKey(movieBase(name)).equalsIgnoreCase(filmKey(movieBase(sub))) || sub.matches("\\(?(19|20)[0-9]{2}\\)?")));
    }
    static String cardDetail(boolean paused,String title,String value){
        if(value.trim().isEmpty() || filmKey(title).equalsIgnoreCase(filmKey(value)))
            return paused?"Paused":"Playing on "+source();
        return detail(paused,value);
    }
    static String detail(boolean paused,String subtitle){
        return paused?clean(subtitle.isEmpty()?"Paused":"Paused • "+subtitle):subtitle;
    }
    static long[] times(boolean paused,long nowMs,long position,long duration,float speed){
        if(paused) return new long[]{0,0};
        // Round once after subtracting elapsed playback. Separate truncations
        // can shift the anchor by a second even during uninterrupted playback.
        double rate=speed>=0.1f && speed<=8f?speed:1.0;
        long start=Math.round((nowMs-position/rate)/1000.0);
        long end=duration>0?Math.round((nowMs+Math.max(0,duration-position)/rate)/1000.0):0;
        return new long[]{start,duration>0?Math.max(start+1,end):0};
    }
    static boolean changed(String key, String previous, long start, long last, long now, long sent) {
        return !key.equals(previous) || Math.abs(start-last)>4 || now-sent>=60000;
    }
}
