package app.presence;

import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import java.util.regex.*;

// Only explicitly saved links survive the sharing session.
public final class VideoLink extends Activity {
    private static String id="",title="",author="";
    static String notice="";
    private static int generation;
    static void clear(){generation++;id=title=author=notice="";}
    static String match(String name,String by){
        if(!id.isEmpty() && YouTube.sameVideo(name,by,title,author))return id;
        return "";
    }
    private static SharedPreferences links(Context c){
        return c.getSharedPreferences("verified.youtube.links",MODE_PRIVATE);
    }
    static void removeSaved(Context c){links(c).edit().clear().apply();}
    static String saved(Context c,String name,String by){
        String key=YouTube.linkKey(name,by);
        return key.isEmpty()?"":YouTube.extract(links(c).getString(key,""),true);
    }
    private static boolean available(){
        return Policy.youtube && Listener.enabled;
    }
    private static void verify(Context c,String raw,boolean remember){
        if(!available())return;
        String link=raw.trim();
        String candidate=YouTube.extract(link,false);
        if(candidate.isEmpty()){
            Toast.makeText(c,"Use a regular YouTube video link.",Toast.LENGTH_LONG).show();return;
        }
        clear();
        int request=generation;
        notice="Checking video link…";
        Context app=c.getApplicationContext();
        YouTubeInfo.lookup(candidate,(name,creator,channel)->{
            if(request!=generation || !available())return;
            if(!name.isEmpty() && !creator.isEmpty()){
                id=candidate;title=name;author=creator;
                String key=YouTube.linkKey(name,creator);
                if(remember && !key.isEmpty()){
                    links(app).edit().putString(key,candidate).apply();
                    notice="Verified link saved on this device";
                }else notice="Link verified • waiting for matching playback";
            }else notice="Could not verify link with YouTube";
            Toast.makeText(app,notice,Toast.LENGTH_SHORT).show();
            Listener.wake();
        });
    }
    static void prompt(Activity activity,String link,boolean finish){
        if(!available()){
            Toast.makeText(activity,"Start YouTube sharing in Mireu first.",Toast.LENGTH_SHORT).show();
            if(finish)activity.finish();return;
        }
        EditText input=new EditText(activity);
        input.setSingleLine(true);input.setHint("https://youtu.be/…");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        input.setText(link);
        LinearLayout form=new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);form.addView(input);
        CheckBox remember=new CheckBox(activity);
        remember.setText("Remember this title, creator and link on this device");
        form.addView(remember);
        new AlertDialog.Builder(activity).setTitle("Match YouTube link")
            .setMessage("Mireu checks this video ID with YouTube for the thumbnail and direct links. Unsaved links clear when sharing stops. Remove saved links in YouTube settings.")
            .setView(form).setNegativeButton("Cancel",null)
            .setPositiveButton("Check link",(d,w)->verify(activity,input.getText().toString(),remember.isChecked()))
            .setOnDismissListener(d->{if(finish)activity.finish();}).show();
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        Intent intent=getIntent();
        if(!Intent.ACTION_SEND.equals(intent.getAction())){finish();return;}
        CharSequence text=intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if(text==null || text.length()>4096){finish();return;}
        Matcher urls=Pattern.compile("https?://\\S+").matcher(text);
        if(!urls.find()){finish();return;}
        String link=urls.group();
        if(YouTube.extract(link,false).isEmpty() || urls.find()){
            Toast.makeText(this,"Share one regular YouTube video.",Toast.LENGTH_SHORT).show();finish();return;
        }
        prompt(this,link,true);
    }
}
