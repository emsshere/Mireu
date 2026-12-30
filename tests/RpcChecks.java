package app.presence;
import java.nio.charset.StandardCharsets;
public class RpcChecks {
    public static void main(String[] args){
        for(int source=0;source<5;source++)for(int type=0;type<4;type++){
            RpcProfile draft=new RpcProfile();
            draft.type=type;
            draft.fields[0]="My {app}";
            draft.fields[1]="Title {title}";
            draft.fields[2]="Info {subtitle}";
            RpcProfile.Card out=draft.render(source,"Example","Test","cover",1,2,"","","",0,0);
            boolean playing=type==1 && source<3;
            assert out.type==(source==3?0:type);
            assert new String(out.payload()[playing?2:0],StandardCharsets.UTF_8).equals("My "+RpcProfile.APPS[source]);
            assert out.data[playing?0:1].equals("Title Example");
            assert out.data[playing?1:2].equals("Info Test");
            draft.thumbnail=false;
            out=draft.render(source,"Example","Test","logo",1,2,"","","",0,0);
            assert out.data[3].equals(source==3?"logo":"");
            draft.fields[3]="https://example.com/custom.png";
            out=draft.render(source,"Example","Test","logo",1,2,"","","",0,0);
            assert out.data[3].equals(draft.fields[3]);
        }
        System.out.println("All app and type mappings, custom names, artwork and serialized Discord fields passed");
        RpcProfile normal=RpcProfile.defaults(4);
        for(String title:new String[]{"On mobile","Browsing Roblox","Build an AI"}){
            RpcProfile.Card c=normal.render(4,title,"","",42,0,"","","",0,0);
            assert c.type==1 && c.data[0].equals("Roblox") && c.data[1].equals(title);
            assert c.payload()[1].length>=2 && c.data[2].isEmpty() && c.start==42;
        }
        RpcProfile.Card original=normal.render(4,"Build an AI","","icon",42,0,"","","",0,0);
        normal.experienceButton(original,"https://www.roblox.com/games/123456");
        RpcProfile.Card mapped=RpcProfile.gameLayout(original);
        assert mapped.data[0].equals("Build an AI") && mapped.data[1].equals("Powered by MireuRPC");
        assert mapped.data[2].isEmpty() && mapped.data[3].equals("icon") && mapped.start==42;
        assert mapped.data[4].equals("View Experience") && original.data[1].equals("Build an AI");
        mapped=RpcProfile.gameLayout(normal.render(4,"Test","Arena","",1,0,"","","",0,0));
        assert mapped.data[1].equals("Arena") && mapped.data[2].equals("Powered by MireuRPC");
        RpcProfile customGame=RpcProfile.defaults(4);
        customGame.fields[0]="My games";
        assert RpcProfile.gameLayout(customGame.render(4,"Test","","",1,0,"","","",0,0)).data[1].equals("My games");
        RpcProfile.GameDelivery delivery=new RpcProfile.GameDelivery();
        RpcProfile.Card home=normal.render(4,"Browsing Roblox","","icon",12,0,"","","",0,0);
        RpcProfile.browsingButton(home);
        assert delivery.select("home",home)==home;
        delivery.sent("home");
        assert delivery.reject();
        RpcProfile.Card fallback=delivery.select("home",home);
        assert fallback.data[1].equals("Browsing Roblox") && fallback.start==0;
        for(int i=2;i<9;i++)assert fallback.data[i].isEmpty();
        delivery.sent("home");
        assert !delivery.reject() && delivery.select("home",home)==null;
        assert delivery.select("new game",home)==home;
        delivery.sent("new game");
        assert delivery.select("home",home)==home;
        delivery.clear();
        assert !delivery.reject();
        System.out.println("Roblox launch, empty mode, bounded fallback and recovery passed");
        RpcProfile game=new RpcProfile();
        game.type=1;game.time=false;game.fields[0]="My brand";
        RpcProfile.Card session=game.render(4,"My game","Hard mode","icon",99,0,"","","",0,0);
        game.experienceButton(session,"https://www.roblox.com/games/189707");
        assert session.start==0 && session.data[0].equals("My brand") && session.data[1].equals("My game") && session.data[2].equals("Hard mode");
        assert session.data[4].equals("View Experience");
        game.fields[4]="Custom";game.fields[5]="https://example.com";
        session=game.render(4,"Game","Mode","",0,0,"","","",0,0);
        game.experienceButton(session,"https://www.roblox.com/games/189707");
        assert session.data[4].equals("Custom");
        RpcProfile.browsingButton(session);
        assert session.data[5].equals(RpcProfile.REPO) && session.data[7].isEmpty();
        assert game.fields[4].equals("Custom");
        Policy.nuvio=Policy.Nuvio.ENHANCED;
        assert Policy.browsingTitle(0).equals("Browsing Nuvio Enhanced");
        Policy.nuvio=Policy.Nuvio.MOBILE;
        assert Policy.browsingTitle(0).equals("Browsing Nuvio");
        RpcProfile movie=new RpcProfile();
        for(int app=0;app<2;app++){
            RpcProfile.Card film=movie.render(app,"Dune","2021","",1,2,"","","",0,0,"Sci-Fi · Drama");
            assert film.data[1].equals("Dune (2021)") && film.data[2].equals("Sci-Fi · Drama");
            movie.addFindIt(film,true,false,"Dune","2021","");
            assert film.data[4].contains("FindIt");
            assert movie.render(app,"Dune","Paused • 2021","",0,0,"","","",0,0,"Drama").data[2].equals("Paused • 2021");
        }
        RpcProfile ytProfile=new RpcProfile();
        assert ytProfile.browseText(2,"Exploring manga").endsWith("Browsing Mihon\nExploring manga");
        assert ytProfile.browseText(3,"Searching for content").endsWith("YouTube\nSearching for content");
        ytProfile.findIt=false;
        assert ytProfile.needsVideoMatch();
        ytProfile.thumbnail=false;
        assert !ytProfile.needsVideoMatch();
        ytProfile.findIt=true;
        assert ytProfile.needsVideoMatch();
        ytProfile.fields[4]="Custom";ytProfile.fields[5]="https://example.com";
        assert !ytProfile.needsVideoMatch();
        for(int index=0;index<2;index++){
            RpcProfile preview=new RpcProfile();
            assert preview.browseText(index,"Just browsing").contains("Browsing "+RpcProfile.APPS[index]+"\nJust browsing");
            preview.fields[1]="Now in {app}";
            preview.fields[2]="";
            assert preview.browseText(index,"Just browsing").contains("Now in "+RpcProfile.APPS[index]);
            assert !preview.browseText(index,"Just browsing").contains("Just browsing");
        }
        assert Policy.libraryLine(false,false,"Liminal").equals("Exploring manga");
        for(String invalid:new String[]{"", "Bibliotheek","https://example.com","NSFW list","18+","11","a\nb"})
            assert Policy.libraryLine(true,true,invalid).equals("Exploring manga");
        for(String tab:new String[]{"Liminal","Cozy Read","Taste of Action","漫画"}){
            String line=Policy.libraryLine(true,true,tab);
            RpcProfile.Card libraryCard=new RpcProfile().render(2,"Browsing Mihon",line,"",0,0,"","","",0,0);
            assert libraryCard.data[2].equals("Exploring "+tab);
        }
        System.out.println("Mihon category privacy and RPC checks passed");
        for(int app=0;app<3;app++){
            RpcProfile profile=new RpcProfile();
            profile.type=1;
            String name=app==2?"Happy Sugar Life":"The Simpsons";
            String detail=app==2?"Chapter 1 • Page 9/72":"Paused • S30E03 - My Way";
            RpcProfile.Card playing=profile.render(app,name,detail,"poster",11,22,"","","",0,0);
            profile.addFindIt(playing,true,app==2,name,"","");
            assert playing.type==1 && playing.start==11 && playing.end==22;
            String[] expected={name,detail,"Powered by MireuRPC","poster","👀 FindIt"};
            byte[][] payload=playing.payload();
            for(int i=0;i<expected.length;i++)assert expected[i].equals(new String(payload[i],StandardCharsets.UTF_8));
            profile.fields[0]="Via {app}";
            profile.fields[1]="My {title}";
            profile.fields[4]="Live";profile.fields[5]="example.com";
            profile.fields[6]="Info";profile.fields[7]="example.org";
            String[] data=profile.render(app,name,detail,"",0,0,"","","",0,0).data;
            assert data[0].equals("My "+name) && data[1].equals(detail);
            assert data[2].equals("Via "+RpcProfile.APPS[app]) && data[7].equals("https://example.org");
            profile.fields[4]=profile.fields[5]="";
            data=profile.render(app,name,"","",0,0,"","","",0,0).data;
            assert data[1].isEmpty() && data[2].equals("Via "+RpcProfile.APPS[app]);
            for(int type:new int[]{0,2,3}){
                profile.type=type;
                data=profile.render(app,name,detail,"",0,0,"","","",0,0).data;
                assert data[0].equals("Via "+RpcProfile.APPS[app]) && data[1].equals("My "+name) && data[2].equals(detail);
            }
        }
        System.out.println("Playing layout checks passed");
        RpcProfile manga=new RpcProfile(),video=new RpcProfile();
        assert manga.error(2).isEmpty();
        RpcProfile.Card baseline=video.render(0,"Dune","2021","poster",45,65,"","","",0,0);
        assert baseline.data[0].equals("Powered by MireuRPC") && baseline.data[1].equals("Dune");
        assert baseline.data[2].equals("2021") && baseline.data[3].equals("poster");
        assert baseline.start==45 && baseline.end==65 && baseline.data[8].isEmpty();
        manga.fields[0]="My {app}";manga.type=2;
        manga.fields[1]="{book} — {author}";manga.fields[2]="{chapter} • {page}/{total}";
        manga.fields[3]="https://example.org/a.png";
        manga.fields[4]="Join";manga.fields[5]="https://discord.gg/YN63Vszd6J";
        manga.fields[6]="Info";manga.fields[7]="https://example.org/?q=a&b=c";
        manga.time=false;
        assert manga.error(2).isEmpty() && !manga.error(1).isEmpty();
        RpcProfile.Card card=manga.render(2,"A","B","poster",14,0,"Manga $1","Tom","Delivery 4",9,72);
        assert card.type==2 && card.data[0].equals("My Mihon") && card.data[1].equals("Manga $1 — Tom");
        assert card.data[2].equals("Delivery 4 • 9/72") && card.start==0;
        assert card.payload().length==9 && !card.data[8].isEmpty();
        for(int i=3;i<8;i++)assert new String(card.payload()[i],StandardCharsets.UTF_8).equals(manga.fields[i]);
        assert video.fields[0].equals("Powered by MireuRPC");
        video.fields[1]="{app} • {title}";video.fields[2]="{episode}";
        card=video.render(1,"Test","S01E02 • Test","poster",20,50,"","","",0,0);
        assert card.data[1].equals("Stremio • Test") && card.data[2].equals("S01E02 • Test") && card.data[3].equals("poster");
        video.fields[2]="{year}";
        assert video.render(0,"Dune","Paused • 2021","",0,0,"","","",0,0).data[2].equals("2021");
        assert !RpcProfile.link("javascript:alert(1)") && !RpcProfile.link("http://x.com") && !RpcProfile.link("https://a@b.com/");
        manga.fields[7]="";assert manga.error(2).startsWith("Button 2 needs a link");
        RpcProfile labels=new RpcProfile();
        labels.fields[4]="h";labels.fields[6]="y";
        assert labels.error(1).startsWith("Button 1 needs a link");
        RpcProfile.Card out94=labels.render(1,"The Simpsons","S30E03 - My Way","",0,0,"","","",0,0);
        labels.addFindIt(out94,true,false,"The Simpsons","","");
        assert out94.data[2].equals("S30E03 - My Way");
        assert out94.data[4].isEmpty() && out94.data[6].isEmpty();
        labels.fields[4]="";labels.fields[5]="https://youtube.com";
        assert labels.fieldError(1,4).contains("Button 1 has a link but no label");
        labels.fields[4]="Go";labels.fields[5]="youtube.com";labels.fields[7]="example.org";
        assert labels.error(1).isEmpty();
        out94=labels.render(1,"Title","Episode","",0,0,"","","",0,0);
        assert out94.data[5].equals("https://youtube.com") && out94.data[2].equals("Episode");
        labels.fields[7]="bad link";assert labels.error(1).startsWith("Button 2 link");
        labels.fields[7]="";labels.fields[6]="a".repeat(33);
        assert labels.error(1).startsWith("Button 2 label");
        labels.fields[6]="y";
        out94=labels.render(1,"Title","龍".repeat(50),"",0,0,"","","",0,0);
        assert RpcProfile.bytes(out94.data[2])<=128 && !out94.data[2].contains("[y]");
        labels.fields[0]="";assert labels.error(1).equals("Display name is empty. Enter text or use Powered by MireuRPC.");
        assert RpcProfile.destination("javascript:alert(1)").isEmpty();
        assert RpcProfile.bytes(video.render(0,"龍".repeat(90),"","",0,0,"","","",0,0).data[1])<=128;
        for(int app=0;app<3;app++){
            RpcProfile r=new RpcProfile();
            r.fields[1]="My custom title";
            boolean reading=app==2;
            String name=reading?"少女 & A":"Dune";
            String page=reading?RpcProfile.mangaPage(86770,true):RpcProfile.imdb("tt1160419");
            RpcProfile.Card out=r.render(app,name,"","",0,0,"","","",0,0);
            r.addFindIt(out,false,reading,name,"",page);
            assert out.data[4].isEmpty();
            r.addFindIt(out,true,reading,"","",page);
            assert out.data[4].isEmpty();
            r.addFindIt(out,true,reading,name,"2021","");
            assert out.data[4].equals("👀 FindIt") && out.data[6].isEmpty() && !r.customButtons();
            assert out.data[5].equals(reading?"https://anilist.co/search/manga?search=%E5%B0%91%E5%A5%B3%20%26%20A":"https://www.imdb.com/find/?s=tt&q=Dune%20%282021%29");
            out=r.render(app,name,"","",0,0,"","","",0,0);
            r.addFindIt(out,true,reading,name,"",page);
            assert out.data[5].equals(page) && out.data[1].equals("My custom title");
            r.findIt=false;
            out=r.render(app,name,"","",0,0,"","","",0,0);
            r.addFindIt(out,true,reading,name,"",page);
            assert out.data[4].isEmpty();
            r.findIt=true;
            for(int i=4;i<=6;i+=2){
                r.fields[i]="Custom";r.fields[i+1]="https://example.org";
                out=r.render(app,name,"","",0,0,"","","",0,0);
                r.addFindIt(out,true,reading,name,"",page);
                assert out.data[i].equals("Custom") && out.data[10-i].isEmpty();
                r.fields[i]=r.fields[i+1]="";
            }
        }
        assert RpcProfile.imdb("tt1/a").isEmpty();
        assert RpcProfile.mangaPage(7,false).equals("https://myanimelist.net/manga/7");
        System.out.println("FindIt checks passed");
        System.out.println("RPC templates, independent defaults, payload, links and toggles passed");
    }
}
