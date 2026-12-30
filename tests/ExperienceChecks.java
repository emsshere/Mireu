package app.presence;
class ExperienceChecks {
    public static void main(String[] args){
        ExperienceEvents e=new ExperienceEvents();
        e.read("100.01 placeId=12\n101.2 universe_id:34",102000);
        assert e.place.equals("12") && e.universe.equals("34");
        e.read("103.5 placeId%3D13 universeId=34",104000);
        assert e.place.equals("13");
        e.read("104.5 onGameLeft placeId=13 universeId=34",105000);
        assert e.browsing && e.place.isEmpty();
        e.read("103.5 placeId=13 universeId=34",106000);
        assert e.browsing;
        e.read("106.5 placeId=14",107000);
        e.read("115.5 universeId=35",116000);
        assert e.place.isEmpty();
        e.read("116.5 leaveGame\n117.2 https://www.roblox.com/games/55\n118.2 universeId=45",119000);
        assert !e.browsing && e.place.equals("55") && e.universe.equals("45");
        e.reset();
        e.read("110.1 placeId=10 universeId=20\n120.0 placeId=0 universeId=2",121000);
        assert !e.browsing && e.place.isEmpty();
        // A foreground return has no fresh join when the same game is still running.
        e.read("122.1 placeId=12 universeId=34",123000);
        long first=e.generation;
        assert e.since(183000).equals("122.000");
        e.read("",183000);
        assert e.generation==first && e.place.equals("12") && e.universe.equals("34");
        // An exit while away must win even if it is more than eight seconds old.
        e.read("186.2 onGameLeft",240000);
        assert e.browsing && e.place.isEmpty() && e.generation!=first;
        e.read("241.4 placeId=12 universeId=34",242000);
        long again=e.generation;
        e.read("245.1 onGameLeft\n250.9 placeId=12 universeId=34",292000);
        assert e.generation!=again && e.place.equals("12");
        e.read("294.2 placeId=50 universeId=10",310000);
        assert e.universe.equals("10");
        e.read("",611000);
        assert e.place.isEmpty() && e.universe.isEmpty();
        e.read("612.4 placeId=12 universeId=34",613000);
        e.reset();
        assert e.place.isEmpty() && !e.browsing;
        for(String exit:new String[]{"leaveUGCGame","onGameExited","returnToLuaApp","destroyGameView","placeId=0 universeId=0"}){
            e.reset();
            e.read("701.0 placeId=12 universeId=34",702000);
            e.read("703.0 "+exit+"\n703.1 placeId=12 universeId=34",704000);
            assert e.browsing && e.place.isEmpty() && e.universe.isEmpty();
            e.read("704.5 joinGame placeId=12 universeId=34",705000);
            assert !e.browsing && e.place.equals("12");
            e.sample("",706000,true);
            assert e.browsing && e.place.isEmpty();
            e.sample("707.0 placeId=77 universeId=88",708000,true);
            assert !e.browsing && e.place.equals("77");
        }
    }
}
