package app.presence;
class RobloxChecks {
    public static void main(String[] args){
        assert Roblox.place("https://www.roblox.com/games/123456/Test-Game").equals("123456");
        assert Roblox.link("123456").equals("https://www.roblox.com/games/123456");
        for(String invalid:new String[]{"","0","123?privateServerLinkCode=x","https://www.roblox.com/share?code=secret","https://fake.roblox.com/games/123","https://roblox.com/games/123/test?code=private"})
            assert Roblox.place(invalid).isEmpty();
        Policy.roblox=true;
        assert Policy.index()==4 && Policy.source().equals("Roblox");
        assert Policy.allowed("com.roblox.client") && !Policy.allowed("com.roblox.client.fake");
        assert Policy.locked(true,0) && !Policy.locked(true,4);
        assert Roblox.signal("125668991074299","10776505075",10);
        assert Roblox.pending(11).equals("125668991074299");
        assert !Roblox.signal("123?code=x","10776505075",12);
        assert !Roblox.signal("123","-1",12);
        assert Roblox.pending(35010).isEmpty();
        assert Roblox.signal("123","456",40000);
        assert Roblox.signal("0","0",40001) && Roblox.pending(40002).isEmpty();
        assert Roblox.sessionStart("","",100,110)==100;
        assert Roblox.sessionStart("111","123",100,120)==120;
        assert Roblox.sessionStart("111","456",100,130)==120;
        assert Roblox.sessionStart("222","789",100,140)==140;
        assert Roblox.sessionStart("","",100,150)==150;
        assert Roblox.sessionStart("","",100,160)==150;
        assert Roblox.signal("789","222",50000);
        assert Roblox.sessionStart("222","789",100,170)==170;
        assert Roblox.signal("789","222",60000);
        assert Roblox.sessionStart("222","789",100,180)==170;
        assert Roblox.signal("0","0",61000);
        assert Roblox.sessionStart("","",100,190)==190;
        assert Roblox.sessionStart("222","789",100,200)==200;
        assert Roblox.signal("789","222",100000);
        assert Roblox.sessionStart("222","789",100,210)==210;
        Roblox.id="123456";Roblox.kind="Arena";Roblox.stop();
        assert Roblox.id.isEmpty() && Roblox.kind.isEmpty();
        assert Roblox.confirmed("100","200",1000,false);
        assert Roblox.sessionStart("200","100",100,110)==110;
        Roblox.name="Build an AI";Roblox.image="art";
        assert Roblox.confirmed("100","200",91000,true);
        assert Roblox.sessionStart("200","100",200,200)==110;
        assert Roblox.name.equals("Build an AI") && Roblox.image.equals("art");
        assert Roblox.confirmed("101","200",93000,true);
        assert Roblox.sessionStart("200","101",200,202)==110;
        assert Roblox.confirmed("101","200",95000,false);
        assert Roblox.name.isEmpty() && Roblox.image.isEmpty();
        assert Roblox.sessionStart("200","101",200,204)==204;
        assert Roblox.confirmed("0","0",97000,false);
        assert Roblox.pending(97001).isEmpty();
        assert Roblox.MOBILE.equals("On mobile");
        assert Roblox.confirmed("100","200",98000,false);
        Roblox.name="RoChess";Roblox.image="art";Roblox.kind="Chess";
        assert Roblox.confirmed("0","0",99000,false);
        assert Roblox.name.isEmpty() && Roblox.kind.isEmpty() && Roblox.image.isEmpty();
        assert Roblox.destination().isEmpty();
    }
}
