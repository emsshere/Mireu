package app.presence;

public class StremioChecks {
    public static void main(String[] args){
        String show="The Simpsons", name="My Way or the Highway to Heaven";
        String sub="S30E03 - "+name, full=show+" - "+sub;
        String[][] cases={
            StremioEpisode.parse(full,name,""),
            StremioEpisode.parse(show,name,null,full),
            StremioEpisode.parse(show,name,null,null,null,"S30 E3"),
            StremioEpisode.parse(show,name,"tt0096697:30:3"),
            StremioEpisode.parse(show,"30x03 - "+name,""),
            StremioEpisode.parse(show+" - S30E03",name,""),
            StremioEpisode.parse(show,"Season 30 Episode 3: "+name,"")
        };
        for(String[] pair:cases){
            assert show.equals(pair[0]) && sub.equals(pair[1]):java.util.Arrays.toString(pair);
            assert !Policy.movie(pair[0],pair[1]);
            assert Policy.cardDetail(false,pair[0],pair[1]).equals(sub);
            String paused=Policy.cardDetail(true,pair[0],pair[1]);
            assert paused.equals("Paused • "+sub);
            RpcProfile profile=new RpcProfile();
            profile.fields[2]="{episode}";
            assert profile.render(1,show,paused,"",0,0,"","","",0,0).data[2].equals(sub);
        }
        assert StremioEpisode.parse("Dune","2021","tt1160419")[1].equals("2021");
        assert StremioEpisode.parse("10x10","2018","")[1].equals("2018");
        assert StremioEpisode.parse(show,name,"","Other - S10E04 - Nope")[1].equals(name);
        assert StremioEpisode.parse(show,name,"","https://bad.example/S30E03")[1].equals(name);
        StremioEpisode.Index guide=new StremioEpisode.Index();
        guide.add(name,30,3);
        assert guide.resolve(name).equals(sub);
        assert guide.resolve("Other").equals("Other");
        guide.add(name,31,7);
        assert guide.resolve(name).equals(name);
        System.out.println("Stremio split fields, pause, templates, movies and title fallback passed");
    }
}
