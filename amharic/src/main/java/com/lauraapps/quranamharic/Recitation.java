package com.lauraapps.quranamharic;

import android.app.*;
import android.content.*;
import android.net.Uri;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public final class Recitation extends MediaSessionService {
    static final String CREDIT="Mishary Rashid Alafasy · Quran Foundation";
    static final long TTL=6L*86400000;
    static final ExecutorService io=Executors.newSingleThreadExecutor();
    private MediaSession session;
    @Override public void onCreate(){
        super.onCreate();
        ExoPlayer player=new ExoPlayer.Builder(this).setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),true)
            .setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_LOCAL).build();
        PendingIntent show=PendingIntent.getActivity(this,17,new Intent(this,Reader.class).setAction("audio").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE);
        session=new MediaSession.Builder(this,player).setSessionActivity(show).build();
    }
    @Override public MediaSession onGetSession(MediaSession.ControllerInfo info){return session;}
    @Override public void onDestroy(){
        if(session!=null){session.getPlayer().release();session.release();session=null;}
        super.onDestroy();
    }
    static String key(int s,int n){return String.format(Locale.US,"%03d%03d.mp3",s,n);}
    static String url(int s,int n){return "https://everyayah.com/data/Alafasy_128kbps/"+key(s,n);}
    static File dir(Context c){return new File(c.getNoBackupFilesDir(),"recitations");}
    static File file(Context c,int s,int n){return new File(dir(c),key(s,n));}
    static boolean valid(File f){long age=System.currentTimeMillis()-f.lastModified();return age>=0&&age<TTL&&f.length()>512;}
    static MediaItem item(Context c,Reader.Verse v,String chapter){
        File f=file(c,v.s,v.n);
        return new MediaItem.Builder().setMediaId(""+v.id).setUri(valid(f)?Uri.fromFile(f):Uri.parse(url(v.s,v.n)))
            .setMediaMetadata(new MediaMetadata.Builder().setTitle(chapter+"  "+v.ref()).setArtist(CREDIT).build()).build();
    }
    static void download(Context c,int s,int n)throws IOException{
        File f=file(c,s,n);if(valid(f))return;
        dir(c).mkdirs();File temp=new File(f+".part");
        HttpURLConnection h=(HttpURLConnection)new URL(url(s,n)).openConnection();
        h.setConnectTimeout(12000);h.setReadTimeout(15000);h.setRequestProperty("Accept-Encoding","identity");
        try{
            if(h.getResponseCode()!=200)throw new IOException("HTTP "+h.getResponseCode());
            int expected=h.getContentLength();int total=0;
            try(InputStream in=h.getInputStream();OutputStream out=new FileOutputStream(temp)){
                byte[] buffer=new byte[16384];int size;
                while((size=in.read(buffer))!=-1){
                    if(Thread.currentThread().isInterrupted()||(total+=size)>16000000)throw new IOException();
                    out.write(buffer,0,size);
                }
            }
            if(total<512||(expected>=0&&total!=expected))throw new IOException();
            android.media.MediaMetadataRetriever meta=new android.media.MediaMetadataRetriever();
            try{meta.setDataSource(temp.getPath());if(Long.parseLong(meta.extractMetadata(9))<=0)throw new IOException();}
            finally{meta.release();}
            if(!temp.renameTo(f))throw new IOException();
        }finally{temp.delete();h.disconnect();}
    }
    static void sweep(Context c){
        long next=Long.MAX_VALUE;File[] fs=dir(c).listFiles();
        if(fs!=null)for(File f:fs){
            if(!valid(f)||f.getName().endsWith(".part"))f.delete();
            else next=Math.min(next,f.lastModified()+TTL);
        }
        if(next!=Long.MAX_VALUE)c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,
            PendingIntent.getBroadcast(c,19,new Intent(c,Expiry.class),PendingIntent.FLAG_IMMUTABLE));
    }
    public static class Expiry extends BroadcastReceiver{
        @Override public void onReceive(Context c,Intent i){
            PendingResult r=goAsync();io.execute(()->{try{sweep(c);}finally{r.finish();}});
        }
    }
}
