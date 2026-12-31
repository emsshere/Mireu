package app.presence;

import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.Bundle;
import java.util.*;

// Inspect only player identifiers and artwork locations, never arbitrary extras.
final class VideoSource {
    private static final String[] KEYS={"videoId","video_id","VIDEO_ID","youtubeVideoId",
        "com.google.android.youtube.video_id","android.media.metadata.MEDIA_ID",
        "android.media.metadata.MEDIA_URI","mediaId","mediaUri","thumbnailUrl","thumbnail_url",
        "videoUrl","video_url","watchUrl","watch_url","youtubeUrl","youtube_url",
        "android.media.metadata.ALBUM_ART_URI","android.media.metadata.DISPLAY_ICON_URI",
        "androidx.media3.metadata.MEDIA_URI","androidx.media3.metadata.ARTWORK_URI",
        "artworkUri","android.media.metadata.ART_URI"};
    private final Set<String> ids=new HashSet<>();
    private boolean shorts;
    private void add(Object value,boolean allowId){
        if(!(value instanceof CharSequence || value instanceof android.net.Uri))return;
        String s=value.toString();
        if(s.contains("/shorts/"))shorts=true;
        String id=YouTube.extract(s,allowId);
        if(!id.isEmpty())ids.add(id);
    }
    @SuppressWarnings("deprecation")
    private void extras(Bundle b){
        if(b==null)return;
        for(String key:KEYS)try{add(b.get(key),key.toLowerCase(Locale.ROOT).endsWith("id"));}catch(RuntimeException ignored){}
    }
    private void description(MediaDescription desc){
        if(desc==null)return;
        add(desc.getMediaId(),true);add(desc.getMediaUri(),false);add(desc.getIconUri(),false);extras(desc.getExtras());
    }
    private String cacheName="",cacheId="";
    private MediaSession.Token token;
    private long checked;
    void clear(){token=null;ids.clear();cacheName=cacheId="";checked=0;}
    String read(MediaController media,PlaybackState playback,MediaMetadata data,String name,String by,long duration,long now){
        ids.clear();shorts=false;
        add(data.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),true);
        add(data.getString(MediaMetadata.METADATA_KEY_MEDIA_URI),false);
        add(data.getString(MediaMetadata.METADATA_KEY_ART_URI),false);
        add(data.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI),false);
        add(data.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI),false);
        // Some players publish links in their own media fields rather than the standard URI.
        for(String field:KEYS)try{
            if(data.containsKey(field))add(data.getString(field),field.toLowerCase(Locale.ROOT).endsWith("id"));
        }catch(RuntimeException ignored){}
        if(!ids.isEmpty() || shorts){clearCached();return result();}
        String key=name+"\n"+by+"\n"+duration+"\n"+playback.getActiveQueueItemId();
        if(key.equals(cacheName) && media.getSessionToken().equals(token) && YouTube.reuseSource(cacheId,now-checked))return cacheId;
        try{
            description(data.getDescription());
            extras(playback.getExtras());
        }catch(RuntimeException ignored){}
        try{extras(media.getExtras());}catch(RuntimeException ignored){}
        long active=playback.getActiveQueueItemId();
        if(active!=MediaSession.QueueItem.UNKNOWN_ID)try{
            List<MediaSession.QueueItem> queue=media.getQueue();
            if(queue!=null)for(MediaSession.QueueItem item:queue){
                if(item==null || item.getQueueId()!=active)continue;
                MediaDescription desc=item.getDescription();
                if(desc!=null && desc.getTitle()!=null && YouTube.key(desc.getTitle().toString()).equals(YouTube.key(name)))description(desc);
                break;
            }
        }catch(RuntimeException ignored){}
        token=media.getSessionToken();checked=now;cacheName=key;
        return cacheId=result();
    }
    private void clearCached(){token=null;cacheName=cacheId="";}
    private String result(){return shorts?"SHORTS":ids.size()==1?ids.iterator().next():"";}
}
