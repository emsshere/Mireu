package app.presence;
import java.io.*;
import org.json.*;
public final class UpdateChecks {
    public static void main(String[] args)throws Exception{
        String old="0.12.22",tag="v0.12.23";
        assert Release.newer("1.0.0","0.12.28");
        assert !Release.newer("1.0.0","1.0.0");
        assert !Release.newer("B-1.0.0","0.12.28");
        assert Release.newer("0.12.100","0.12.23");
        assert Release.newer("0.13.0","0.12.23");
        assert !Release.newer("0.12.23-beta",old);
        assert !Release.newer("0.7.9-tv.1",old);
        JSONObject asset=new JSONObject().put("name","Mireu.apk")
            .put("browser_download_url",Release.ROOT+tag+"/Mireu.apk")
            .put("size",3).put("digest","sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        JSONObject data=new JSONObject().put("assets",new JSONArray().put(asset))
            .put("draft",false).put("prerelease",false).put("tag_name",tag).put("body","## Fixes\n- Reconnect");
        Release r=Release.parse(data.toString(),old);
        assert r.notes.equals("Fixes\n• Reconnect");
        assert Release.parse(data.toString(),r.version)==null;
        assert Release.parse(data.toString(),"1.0.0")==null;
        for(String flag:new String[]{"draft","prerelease"}){
            assert Release.parse(data.put(flag,true).toString(),old)==null;
            data.put(flag,false);
        }
        File dest=File.createTempFile("update","apk");
        r.copy(new ByteArrayInputStream("abc".getBytes()),dest,p->{});
        assert dest.length()==3;
        for(String bad:new String[]{"xyz","ab","abcd"}){
            try{r.copy(new ByteArrayInputStream(bad.getBytes()),dest,p->{});throw new AssertionError();}
            catch(IOException expected){assert !dest.exists();}
        }
        for(String key:new String[]{"digest","browser_download_url","size","name"}){
            Object original=asset.get(key);
            asset.put(key,key.equals("size")?Release.LIMIT+1:"https://other.invalid/app.apk");
            try{Release.parse(data.toString(),old);throw new AssertionError();}catch(IOException expected){}
            asset.put(key,original);
        }
        for(String bad:new String[]{"http://github.com/x","https://github.com.other.invalid/x","https://github.com@other.invalid/x"}){
            try{Release.open(bad);throw new AssertionError();}catch(IOException expected){}
        }
    }
}
