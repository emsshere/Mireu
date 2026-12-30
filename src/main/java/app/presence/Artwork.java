package app.presence;

import android.os.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import org.json.*;

final class Artwork {
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final ExecutorService worker=Executors.newFixedThreadPool(2);
    private static Future<?> job;
    private static int version;
    private static String key="", url="";
    private static long retry;
    static String status="", year="", author="", page="";
    private static final android.util.LruCache<String,String> pages=new android.util.LruCache<>(12);
    private static final android.util.LruCache<String,String> authors=new android.util.LruCache<>(12);
    private static final android.util.LruCache<String,String> years=new android.util.LruCache<>(12);

    private static final android.util.LruCache<String,String> recent=new android.util.LruCache<>(12);
    private static final android.util.LruCache<String,Integer> showIds=new android.util.LruCache<>(12);
    private static int showId;
    static String stremioSubtitle(String name){
        return StremioGuide.resolve(showId,name,worker,main);
    }
    // Resolve only the matched film ID. Never hold up the poster or playback.
    private static final android.util.LruCache<String,String> genres=new android.util.LruCache<>(24);
    private static String pendingGenre="";
    static String movieGenres(){
        if(!page.matches("https://www[.]imdb[.]com/title/tt[0-9]{6,12}/"))return "";
        String link=page;
        String cached=genres.get(link);
        if(cached!=null)return cached;
        if(link.equals(pendingGenre))return "";
        pendingGenre=link;
        int ticket=version;
        String id=link.substring(link.lastIndexOf("/tt")+1,link.length()-1);
        worker.execute(()->{
            java.util.Set<String> names=new java.util.LinkedHashSet<>();
            try{
                JSONObject meta=new JSONObject(read("https://v3-cinemeta.strem.io/meta/movie/"+id+".json")).getJSONObject("meta");
                if(id.equals(meta.optString("id",meta.optString("imdb_id","")))){
                    JSONArray tags=meta.optJSONArray("genres");
                    if(tags==null)tags=meta.optJSONArray("genre");
                    if(tags!=null)for(int i=0;i<tags.length() && names.size()<3;i++){
                        if(!(tags.opt(i) instanceof String))continue;
                        String value=Policy.clean(tags.optString(i));
                        if(!value.isEmpty() && value.length()<=32)names.add(value);
                    }
                }
            }catch(Exception unavailable){ /* Keep the existing year. */ }
            String line=Policy.clean(String.join(" · ",names));
            main.post(()->{
                if(ticket!=version)return;
                pendingGenre="";
                genres.put(link,line);
                if(page.equals(link) && !line.isEmpty())Listener.wake();
            });
        });
        return "";
    }
    static void forget(){genres.evictAll();showIds.evictAll();StremioGuide.clear();MangaCover.clear();reset();recent.evictAll();years.evictAll();authors.evictAll();pages.evictAll();}
    static void reset(){
        version++;pendingGenre="";
        if(job!=null) job.cancel(true);
        job=null;
        showId=0;
        key=url=status=year=author=page="";
        retry=0;
    }
    static String get(String title,String subtitle){
        String next=title+"\n"+subtitle;
        if(next.equals(key) && SystemClock.elapsedRealtime()<retry) return url;
        reset();
        key=next;
        String cached=recent.get(key);
        if(cached!=null){
            status="Artwork found";retry=Long.MAX_VALUE;
            Integer id=showIds.get(next);showId=id==null?0:id;
            String link=pages.get(next);page=link==null?"":link;
            String by=authors.get(next);author=by==null?"":by;
            String y=years.get(next);year=y==null?"":y;url=cached;return url;
        }
        int ticket=version;
        retry=Long.MAX_VALUE;
        status="Looking for artwork…";
        job=worker.submit(()->{
            String[] release={"","","",""}; String found="",error="";
            try {found=lookup(title,subtitle,release);}
            catch(HttpError e){error="Artwork service • HTTP "+e.code;}
            catch(IOException e){error="Artwork network error";}
            catch(Exception e){error="Artwork response unreadable";}
            final String failure=error;
            final String image=found;
            main.post(()->{
                if(ticket!=version) return;
                if(!release[3].isEmpty()){
                    showId=Integer.parseInt(release[3]);
                    showIds.put(next,showId);
                    if(image.isEmpty() && Policy.stremio)Listener.wake();
                }
                url=image;year=release[0];author=release[1];page=release[2];
                if(image.isEmpty() && (!year.isEmpty() || !author.isEmpty() || !page.isEmpty())) Listener.wake();
                if(!image.isEmpty()){
                    pages.put(next,page);recent.put(next,image);years.put(next,year);authors.put(next,author);
                    Listener.wake();
                }
                if(subtitle.isEmpty() && !image.isEmpty()){
                    status="Poster link: "+android.net.Uri.parse(image).getHost()+(year.isEmpty()?"":" • "+year);
                }else status=!failure.isEmpty()?failure+" • retrying in 1 min":image.isEmpty()?"No artwork match • sharing text only":"Artwork found";
                if(image.isEmpty()) retry=SystemClock.elapsedRealtime()+(failure.isEmpty()?300000:60000);
            });
        });
        return "";
    }
    static final class HttpError extends IOException {
        private static final long serialVersionUID=1L;
        final int code;
        HttpError(int code){this.code=code;}
    }
    private static String read(String endpoint) throws Exception {return read(endpoint,null);}
    private static String read(String endpoint,String post) throws Exception {
        if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();
        c.setConnectTimeout(5000);c.setReadTimeout(6000);c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent","Mireu/0.12.3");
        try {
            if(post!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json");
                c.setRequestProperty("Accept","application/json");
                try(OutputStream stream=c.getOutputStream()){stream.write(post.getBytes("UTF-8"));}
            }
            int code=c.getResponseCode();
            if(code==404 && endpoint.contains("/episodebynumber?")) return "";
            if(code!=200) throw new HttpError(code);
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(data.size()+n>1000000 || Thread.currentThread().isInterrupted()) throw new IOException();
                    data.write(buf,0,n);
                }
                return data.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    private static String lookup(String raw,String subtitle,String[] release) throws Exception {
        String title=raw.replaceFirst("\\s*\\((?:19|20)\\d{2}\\)$","").trim();
        if(title.isEmpty()) return "";
        String query=URLEncoder.encode(title,"UTF-8").replace("+","%20");
        if(!subtitle.isEmpty()){
            String year=raw.equals(title)?"":raw.substring(raw.length()-5,raw.length()-1);
            return SeriesArt.lookup(title,year,subtitle,Artwork::read,release);
        }
        String wanted=raw.equals(title)?"":Policy.movieYear(raw);
        String key=Policy.filmKey(title);
        if(key.isEmpty()) return "";
        boolean known=Policy.egg1985(title,wanted,0);
        if(known){release[0]="1985";release[2]=RpcProfile.imdb("tt0208502");}
        // Try the exact title, including apostrophes.
        String first=key.substring(0,1).toLowerCase(java.util.Locale.ROOT);
        if(first.matches("[a-z0-9]")){
            try {
                String q=URLEncoder.encode(title.replace("’","'"),"UTF-8").replace("+","%20");
                JSONArray hits=new JSONObject(read("https://v3.sg.media-imdb.com/suggestion/"+first+"/"+q+".json")).getJSONArray("d");
                for(int n=0;n<hits.length();n++){
                    JSONObject hit=hits.optJSONObject(n);
                    if(hit==null || !key.equalsIgnoreCase(Policy.filmKey(hit.optString("l","")))) continue;
                    if(!Policy.videoRelease(hit.optString("qid"),hit.optString("q"))) continue;
                    String y=hit.optString("y","");
                    if(!y.matches("(19|20)[0-9]{2}") || (!wanted.isEmpty() && !wanted.equals(y))) continue;
                    release[0]=y;
                    release[2]=RpcProfile.imdb(hit.optString("id",""));
                    JSONObject pic=hit.optJSONObject("i");
                    String src=pic==null?"":pic.optString("imageUrl","");
                    if(src.startsWith("https://m.media-amazon.com/images/M/") && src.matches("https://[a-z.-]+/[A-Za-z0-9_./@-]+[.]jpg")){
                        release[0]=y;
                        return src.replace("._V1_.jpg","._V1_QL85_UX500_.jpg");
                    }
                }
            } catch(Exception ignored){
                if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            }
        }
        if(known){
            // Exact IMDb ID avoids alternate-language search results.
            try{
                JSONObject meta=new JSONObject(read("https://v3-cinemeta.strem.io/meta/movie/tt0208502.json")).getJSONObject("meta");
                String pic=meta.optString("poster","");
                if(pic.matches("https://(image[.]tmdb[.]org|m[.]media-amazon[.]com|images[.]metahub[.]space)/[A-Za-z0-9_./@-]+")) return pic;
            }catch(Exception e){
                if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            }
            return "https://images.metahub.space/poster/medium/tt0208502/img";
        }
        // Independent movie catalogue if IMDb didn't supply a usable image.
        try{
            JSONArray results=new JSONObject(read("https://itunes.apple.com/search?media=movie&entity=movie&limit=15&term="+query)).getJSONArray("results");
            for(int i=0;i<results.length();i++){
                JSONObject item=results.getJSONObject(i);
                if(!key.equalsIgnoreCase(Policy.filmKey(item.optString("trackName","")))) continue;
                String date=item.optString("releaseDate","");
                if(!date.matches("(19|20)[0-9]{2}-.*")) continue;
                String y=date.substring(0,4);
                if(!wanted.isEmpty() && !wanted.equals(y)) continue;
                if(!release[0].isEmpty() && !release[0].equals(y)) continue;
                release[0]=y;
                String poster=item.optString("artworkUrl100","");
                if(poster.matches("https://is[0-9]+[.]mzstatic[.]com/image/thumb/[A-Za-z0-9_./@-]+100x100bb[.]jpg"))
                    return poster.replace("100x100bb.jpg","600x600bb.jpg");
            }
        }catch(Exception e){
            if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        }
        JSONArray list=new JSONObject(read("https://v3-cinemeta.strem.io/catalog/movie/top/search="+query+".json")).getJSONArray("metas");
        for(int i=0;i<list.length();i++){
            JSONObject film=list.getJSONObject(i);
            if(!key.equalsIgnoreCase(Policy.filmKey(film.optString("name","")))) continue;
            String y=film.optString("year","");
            if(!y.matches("(19|20)[0-9]{2}")) y=film.optString("releaseInfo","").replaceFirst("^([0-9]{4}).*","$1");
            if(!y.matches("(19|20)[0-9]{2}")) y="";
            if(!title.equals(raw) && !raw.endsWith("("+y+")")) continue;
            if(!y.isEmpty()) release[0]=y;
            release[2]=RpcProfile.imdb(film.optString("id",""));
            String poster=film.optString("poster","");
            if(poster.matches("https://(images\\.metahub\\.space|image\\.tmdb\\.org|m\\.media-amazon\\.com)/[A-Za-z0-9_./@-]+")) return poster;
            String id=film.optString("id","");
            if(id.matches("tt[0-9]{6,12}")) return "https://images.metahub.space/poster/medium/"+id+"/img";
            return "";
        }
        return "";
    }

    static String aniCover(String raw,String key,int catalog,String[] info) throws Exception {
        boolean known=catalog>0;
        String fields="id isAdult genres title{english romaji native} synonyms staff(perPage:5){edges{role node{name{full}}}} coverImage{extraLarge large medium}";
        String query=known?"{Media(id:"+catalog+",type:MANGA){"+fields+"}}":
            "query($q:String!){Page(page:1,perPage:8){media(type:MANGA,search:$q){"+fields+"}}}";
        JSONObject req=new JSONObject().put("query",query);
        if(!known)req.put("variables",new JSONObject().put("q",Policy.catalogQuery(raw)));
        JSONObject data=new JSONObject(read("https://graphql.anilist.co",req.toString())).getJSONObject("data");
        JSONArray hits=known?new JSONArray().put(data.getJSONObject("Media")):
            data.getJSONObject("Page").getJSONArray("media");
        for(int i=0;i<hits.length();i++){
            JSONObject item=hits.getJSONObject(i);
            boolean match=known && item.optInt("id")==catalog;
            JSONObject names=item.getJSONObject("title");
            for(String field:new String[]{"english","romaji","native"})
                if(!names.isNull(field) && key.equals(SeriesArt.key(names.optString(field))))match=true;
            JSONArray alt=item.optJSONArray("synonyms");
            if(alt!=null)for(int j=0;j<alt.length();j++)
                if(key.equals(SeriesArt.key(alt.optString(j))))match=true;
            if(!match)continue;
            if(info.length>2){
                if(key.isEmpty())return "";
                if(item.optBoolean("isAdult",false) || explicitGenre(item.optJSONArray("genres"))){
                    info[2]="explicit";return "";
                }
                if(Boolean.FALSE.equals(item.opt("isAdult")))info[2]="general";
                else return "";
            }
            info[0]=RpcProfile.mangaPage(item.optInt("id"),true);
            JSONObject staff=item.optJSONObject("staff");
            JSONArray people=staff==null?null:staff.optJSONArray("edges");
            java.util.Set<String> authors=new java.util.LinkedHashSet<>();
            if(people!=null)for(int j=0;j<people.length();j++){
                JSONObject edge=people.optJSONObject(j);
                if(edge==null || !edge.optString("role").matches("(?i)(original )?(story|art|story & art)"))continue;
                JSONObject person=edge.optJSONObject("node");
                JSONObject label=person==null?null:person.optJSONObject("name");
                if(label!=null && !label.isNull("full"))authors.add(Policy.clean(label.optString("full")));
            }
            if(!authors.isEmpty())info[1]=String.join(", ",authors);
            JSONObject pics=item.getJSONObject("coverImage");
            for(String size:new String[]{"large","extraLarge","medium"}){
                String url=pics.optString(size,"").split("[?#]",2)[0];
                if(url.matches("https://(s4[.]anilist[.]co|s[.]anilist[.]co)/file/anilistcdn/media/manga/cover/[A-Za-z0-9_./-]+[.](jpg|jpeg|png|webp)"))return url;
            }
        }
        return "";
    }
    private static boolean explicitGenre(JSONArray tags){
        if(tags==null)return false;
        for(int i=0;i<tags.length();i++){
            JSONObject tag=tags.optJSONObject(i);
            if(Policy.explicitTag(tag==null?tags.optString(i,""):tag.optString("name","")))return true;
        }
        return false;
    }
    static String jikan(String raw,String[] release) throws Exception {
            String q=URLEncoder.encode(Policy.catalogQuery(raw),"UTF-8");
            JSONArray hits=new JSONObject(read("https://api.jikan.moe/v4/manga?limit=8&q="+q)).getJSONArray("data");
            String key=SeriesArt.key(raw);
            if(key.isEmpty())return "";
            for(int i=0;i<hits.length();i++){
                JSONObject hit=hits.getJSONObject(i);
                boolean same=key.equals(SeriesArt.key(hit.optString("title","")));
                JSONArray names=hit.optJSONArray("titles");
                if(names!=null)for(int j=0;j<names.length();j++)
                    if(key.equals(SeriesArt.key(names.getJSONObject(j).optString("title",""))))same=true;
                JSONArray synonyms=hit.optJSONArray("title_synonyms");
                if(synonyms!=null)for(int j=0;j<synonyms.length();j++)
                    if(key.equals(SeriesArt.key(synonyms.optString(j,""))))same=true;
                if(!same)continue;
                if(Policy.blameSeries(raw) && hit.optInt("mal_id")!=149)continue;
                if(release.length>2){
                    JSONArray genres=hit.optJSONArray("genres");
                    if(explicitGenre(genres) || explicitGenre(hit.optJSONArray("explicit_genres"))){
                        release[2]="explicit";return "";
                    }
                    if(genres==null || genres.length()==0 || hit.optJSONArray("explicit_genres")==null)return "";
                    release[2]="general";
                }
                release[0]=RpcProfile.mangaPage(hit.optInt("mal_id"),false);
                java.util.LinkedHashSet<String> namesBy=new java.util.LinkedHashSet<>();
                JSONArray credits=hit.optJSONArray("authors");
                if(credits!=null)for(int j=0;j<credits.length();j++){
                    JSONObject person=credits.optJSONObject(j);
                    if(person==null)continue;
                    String full=Policy.clean(person.optString("name",""));
                    if(full.isEmpty() || full.equalsIgnoreCase("null"))continue;
                    String[] pieces=full.split(", ",-1);
                    namesBy.add(pieces.length==2?pieces[1]+" "+pieces[0]:full);
                }
                release[1]=String.join(", ",namesBy);
                JSONObject jpg=hit.getJSONObject("images").getJSONObject("jpg");
                for(String size:new String[]{"image_url","large_image_url","small_image_url"}){
                    String cover=jpg.optString(size,"").split("[?#]",2)[0];
                    if(cover.matches("https://cdn[.]myanimelist[.]net/images/manga/[0-9]+/[0-9]+[.](jpg|jpeg|webp|png)"))return cover;
                }
                return "";
            }
            return "";
    }
}
