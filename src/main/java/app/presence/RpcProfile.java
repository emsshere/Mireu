package app.presence;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

final class RpcProfile {
    static final String[] APPS={"Nuvio","Stremio","Mihon","YouTube","Roblox"};
    static final String[] TYPES={"Watching","Playing","Listening to","Competing in"};
    static final String[] DEFAULTS={"Powered by MireuRPC","{title}","{subtitle}","","","","",""};
    static final int NAME=0,TITLE=1,STATE=2,IMAGE=3,BADGE=8,HOVER=9,FIELD_COUNT=10;
    final String[] fields=DEFAULTS.clone();
    int type;
    boolean creator=true,thumbnail=true;
    boolean time=true,badge=true,findIt=true;
    String badgeUrl="",badgeText="";
    static final String MIHON_ICON="https://avatars.githubusercontent.com/u/156513628?v=4";
    static final String ROBLOX_ICON="https://play-lh.googleusercontent.com/QqZj22aXblAyYDxLQw-Gg0ycW0QkKhrDnwqgERZU9BMRXZnMlgXfq-94sikG5mEpt_I0lzZxcUzfLblmQgwYzUE=w240-h480";
    static boolean badgeActive(int app,String key,boolean confirmedVideo,boolean experience){
        boolean playback=key.startsWith("Playing\n") || key.startsWith("Paused\n");
        if(app==3)return confirmedVideo && playback;
        if(app==4)return experience && key.startsWith("roblox/");
        if(app==2)return key.equals("mihon/read/") || key.equals("mihon/chapters/");
        return (app==0 || app==1) && playback;
    }
    static boolean validHover(String text){
        return text.isEmpty() || (bytes(text)>=2 && bytes(text)<=128 && text.codePoints().noneMatch(Character::isISOControl));
    }
    void applyBadge(Card card,int app,boolean active,String icon){
        applyBadge(card,app,active,icon,false);
    }
    void applyBadge(Card card,int app,boolean active,String icon,boolean previewCover){
        boolean visible=active && badge;
        card.data[BADGE]=visible?(link(badgeUrl)?badgeUrl:icon):"";
        card.data[HOVER]=visible?(validHover(badgeText) && !badgeText.isEmpty()?badgeText:APPS[app]):"";
        if(app==2 && badge && !previewCover && card.data[IMAGE].isEmpty()){
            // Preserve the original Mihon fallback when a book has no artwork.
            card.data[IMAGE]=MIHON_ICON;
            if(card.data[BADGE].equals(MIHON_ICON))card.data[BADGE]=card.data[HOVER]="";
        }
    }
    static RpcProfile defaults(int app){
        RpcProfile r=new RpcProfile();
        if(app==3 || app==4)r.fields[NAME]=APPS[app];
        if(app==4)r.type=1;
        return r;
    }
    // A Roblox session frequently has no mode. Keep the experience in Details
    // until gameLayout promotes a confirmed experience for the Playing card.
    static boolean promoteTitle(int app,int type){return app<3 && type==1;}
    boolean needsVideoMatch(){
        return (thumbnail && fields[IMAGE].isEmpty()) || (findIt && !customButtons());
    }
    boolean customButtons(){
        for(int i=4;i<8;i++)if(!fields[i].isEmpty())return true;
        return false;
    }
    // Add only to a freshly rendered card, never to the saved custom slots.
    void addFindIt(Card card,boolean active,boolean manga,String name,String year,String destination){
        if(!findIt || customButtons() || !active || name.trim().isEmpty())return;
        if(destination.isEmpty()){
            String query=name.trim();
            if(!manga && year.matches("(19|20)[0-9]{2}") && !query.endsWith("("+year+")"))query+=" ("+year+")";
            try{
                destination=(manga?"https://anilist.co/search/manga?search=":"https://www.imdb.com/find/?s=tt&q=")
                    +java.net.URLEncoder.encode(query,"UTF-8").replace("+","%20");
            }catch(java.io.UnsupportedEncodingException impossible){return;}
        }
        if(!link(destination))return;
        card.data[4]="👀 FindIt";
        card.data[5]=destination;
    }
    static final String REPO="https://github.com/emsshere/Mireu";
    // Transform only a confirmed game. Preserve nonempty Details when no mode exists.
    static Card gameLayout(Card original){
        if(original.type!=1)return original;
        String[] data=original.data.clone();
        String brand=APPS[4].equals(data[NAME])?DEFAULTS[NAME]:data[NAME],mode=data[STATE];
        data[NAME]=data[TITLE];
        data[TITLE]=mode.isEmpty()?brand:mode;
        data[STATE]=mode.isEmpty()?"":brand;
        return new Card(data,original.type,original.start,original.end);
    }
    static void browsingButton(Card card){
        card.data[4]="🐉 Get MireuRPC";
        card.data[5]=REPO;
        card.data[6]=card.data[7]="";
    }
    void experienceButton(Card card,String url){
        if(findIt && !customButtons() && link(url)){
            card.data[4]="View Experience";
            card.data[5]=url;
        }
    }
    static String imdb(String id){
        return id.matches("tt[0-9]{6,12}")?"https://www.imdb.com/title/"+id+"/":"";
    }
    static String mangaPage(int id,boolean ani){
        return id>0?(ani?"https://anilist.co/manga/":"https://myanimelist.net/manga/")+id:"";
    }
    static final Pattern TOKEN=Pattern.compile("\\{([a-z]+)\\}");
    static String tokens(int app){
        if(app==4)return "{app} {title} {subtitle}";
        if(app==3)return "{app} {title} {subtitle} {creator}";
        return "{app} {title} {subtitle} "+(app==2?"{book} {author} {chapter} {page} {total}":"{year} {episode}");
    }
    static boolean link(String value){
        try{
            URI u=new URI(value);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null && u.getHost().contains(".")
                && u.getRawUserInfo()==null && u.getPort()<=65535 && value.length()<=512 && value.length()>=5
                && value.equals(u.toASCIIString());
        }catch(Exception e){return false;}
    }
    static int bytes(String s){return s.getBytes(StandardCharsets.UTF_8).length;}
    static String destination(String input){
        String value=input.trim();
        if(value.isEmpty())return "";
        if(!value.contains("://"))value="https://"+value;
        return link(value)?value:"";
    }
    String fieldError(int app,int i){
        String value=fields[i];
        if(i<3){
            String field=i==0?"Display name":i==1?"Activity title":"Subtitle";
            if(value.isEmpty())return i==2?"":field+" is empty. Enter text or use "+DEFAULTS[i]+".";
            String rest=value;
            for(String token:tokens(app).split(" "))rest=rest.replace(token,"");
            if(rest.contains("{") || rest.contains("}"))return field+" has an unknown placeholder. Use a + button for "+APPS[app]+".";
            if(bytes(value)<2)return field+" is too short. Add another character.";
            if(bytes(value)>128)return field+" is too long. Shorten it by "+(bytes(value)-128)+" UTF-8 bytes.";
            return "";
        }
        if(i==IMAGE)return value.isEmpty() || link(value)?"":"Cover URL needs a direct HTTPS image link, or leave it blank.";
        String button=i<6?"Button 1":"Button 2";
        if(i%2==0){
            if(value.isEmpty() && !fields[i+1].isEmpty())return button+" has a link but no label. Enter a label or clear the link.";
            if(value.codePointCount(0,value.length())>32)return button+" label is too long. Use up to 32 characters.";
            return "";
        }
        if(value.isEmpty())return fields[i-1].isEmpty()?"":button+" needs a link. Enter a website or clear the label.";
        if(value.length()>512)return button+" link is too long. Use up to 512 characters.";
        if(destination(value).isEmpty())return button+" link is invalid. Enter a domain like youtube.com.";
        return "";
    }
    String error(int app){
        for(int i=0;i<fields.length;i++){
            String message=fieldError(app,i);
            if(!message.isEmpty())return message;
        }
        return "";
    }
    private void buttons(String[] data){
        for(int i=4;i<=6;i+=2){
            String url=destination(fields[i+1]);
            if(fields[i].isEmpty() || url.isEmpty())data[i]=data[i+1]="";
            else data[i+1]=url;
        }
    }
    private static String fill(String template,Map<String,String> values,String fallback){
        Matcher matcher=TOKEN.matcher(template);
        StringBuffer out=new StringBuffer();
        while(matcher.find())matcher.appendReplacement(out,Matcher.quoteReplacement(values.getOrDefault(matcher.group(1),"")));
        matcher.appendTail(out);
        String result=out.toString().replaceAll("[\\p{Cntrl} ]+"," ").trim();
        if(result.matches("[0-9]") && template.equals("{page}"))result="Page "+result;
        if(bytes(result)<2)result=fallback;
        while(bytes(result)>128)result=result.substring(0,result.offsetByCodePoints(result.length(),-1));
        return result;
    }
    static final class Card {
        final String[] data;
        final int type;
        final long start,end;
        Card(String[] data,int type,long start,long end){this.data=data;this.type=type;this.start=start;this.end=end;}
        byte[][] payload(){
            byte[][] b=new byte[data.length][];
            for(int i=0;i<b.length;i++)b[i]=data[i].getBytes(StandardCharsets.UTF_8);
            return b;
        }
    }
    // Only the most recently submitted card can be rejected by the native bridge.
    // Retry once without optional fields. A new game or edit gets the full card.
    static final class GameDelivery {
        private String submitted="",rejected="";
        private boolean simple,blocked;
        boolean textOnly(){return simple && !blocked;}
        void clear(){submitted=rejected="";simple=blocked=false;}
        void sent(String key){
            if(!key.equals(rejected))clear();
            submitted=key;
            simple=key.equals(rejected);
        }
        boolean reject(){
            if(submitted.isEmpty())return false;
            rejected=submitted;
            blocked=simple;
            return !blocked;
        }
        Card select(String key,Card full){
            if(!key.equals(rejected))return full;
            if(blocked)return null;
            String[] data=new String[FIELD_COUNT];
            Arrays.fill(data,"");
            data[NAME]="Roblox";data[TITLE]=full.data[TITLE];
            return new Card(data,1,0,0);
        }
    }
    String browseText(int app,String line){
        Card card=render(app,app==3?"YouTube":app<2?Policy.browsingTitle(app):"Browsing "+APPS[app],line,"",0,0,"","","",0,0);
        StringBuilder text=new StringBuilder(APPS[app]).append(" • Discord preview");
        text.append("\n").append(TYPES[card.type]).append(" ").append(card.data[0]);
        for(int i=1;i<=2;i++)if(!card.data[i].isEmpty())text.append("\n").append(card.data[i]);
        return text.toString();
    }
    Card render(int app,String title,String sub,String image,long start,long end,String book,String author,String chapter,int page,int total){
        return render(app,title,sub,image,start,end,book,author,chapter,page,total,"");
    }
    Card render(int app,String title,String sub,String image,long start,long end,String book,String author,String chapter,int page,int total,String genres){
        Map<String,String> v=new HashMap<>();
        v.put("app",APPS[app]);v.put("title",title);v.put("subtitle",sub);
        v.put("creator",creator?author:"");v.put("book",book);v.put("author",author);v.put("chapter",chapter);
        v.put("page",page>0?""+page:"");v.put("total",total>0?""+total:"");
        String media=sub.replaceFirst("^Paused • ","");
        boolean year=media.matches("(19|20)[0-9]{2}");
        v.put("year",year?media:"");v.put("episode",year || Policy.episode(media)==null?"":media);
        if(app<2 && !genres.isEmpty() && !sub.startsWith("Paused") && Policy.episode(sub)==null){
            if(year && !fields[TITLE].contains("{year}"))v.put("title",title+" ("+media+")");
            v.put("subtitle",genres);
        }
        String[] data=Arrays.copyOf(fields,FIELD_COUNT);
        data[NAME]=fill(fields[NAME],v,app==3 || app==4?APPS[app]:DEFAULTS[NAME]);
        data[TITLE]=fill(fields[TITLE],v,bytes(title)>=2?title:APPS[app]+" • "+title);
        data[STATE]=fill(fields[STATE],v,"");
        buttons(data);
        // Discord mobile promotes the activity name to the bold row for Playing.
        if(promoteTitle(app,type)){
            String branding=data[NAME];
            data[NAME]=data[TITLE];
            data[TITLE]=data[STATE];
            data[STATE]=branding;
        }
        boolean hideCover=app!=3 && !thumbnail && !title.equals("Browsing "+APPS[app]) && !(app==0 && title.equals("Browsing Nuvio Enhanced"));
        data[IMAGE]=!fields[IMAGE].isEmpty()?fields[IMAGE]:hideCover?"":image;
        data[BADGE]=data[HOVER]="";
        return new Card(data,app==3?0:type,time?start:0,time?end:0);
    }
}
