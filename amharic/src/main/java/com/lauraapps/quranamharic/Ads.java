package com.lauraapps.quranamharic;

import android.os.*;
import android.net.*;
import android.view.*;
import android.widget.*;
import com.google.android.gms.ads.*;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.interstitial.*;
import com.google.android.ump.*;

final class Ads {
    final Reader a;
    final Handler h=new Handler(Looper.getMainLooper());
    final ConsentInformation consent;
    final long start=now();
    long background=-1,last,openAt,fullAt;
    int visits,shown,epoch;
    boolean foreground,dead,form,checked,ready,initializing,showing,opening,filling,loading,demo;
    FrameLayout slot;
    AdView banner;
    AppOpenAd open;
    InterstitialAd full;
    long now(){return SystemClock.elapsedRealtime();}
    Ads(Reader a){
        this.a=a;
        demo=BuildConfig.DEBUG&&a.prefs.getBoolean("demoAds",false);
        consent=BuildConfig.DEBUG?null:UserMessagingPlatform.getConsentInformation(a);
        last=a.prefs.getLong("lastFull",0);if(last>now())last=0;
    }
    void log(String s){if(BuildConfig.DEBUG)android.util.Log.i("ReaderAds",s);}
    boolean online(){
        ConnectivityManager cm=a.getSystemService(ConnectivityManager.class);
        NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());
        return n!=null&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
    boolean allowed(){return !dead&&!form&&(BuildConfig.DEBUG?demo:checked&&consent.canRequestAds());}
    boolean safe(){return foreground&&!dead&&!showing&&!a.isFinishing()&&a.loaded&&!a.reading&&!a.daily&&a.active()<0&&a.audio!=null&&a.query.isEmpty()&&!a.jumpAudio;}
    void resume(){
        foreground=true;
        long away=background<0?0:now()-background;background=-1;
        if(away>=60000&&safe()&&allowed()&&online()&&open!=null&&now()-openAt<14400000L&&gap()){
            AppOpenAd ad=open;open=null;showing=true;
            ad.setFullScreenContentCallback(callback(false));ad.show(a);return;
        }
        if(banner!=null)banner.resume();
        wake();
    }
    void pause(){foreground=false;background=now();if(banner!=null)banner.pause();h.removeCallbacks(later);}
    void destroy(){dead=true;h.removeCallbacksAndMessages(null);clear();}
    void clear(){
        epoch++;open=null;full=null;opening=filling=loading=false;
        if(banner!=null){if(banner.getParent() instanceof ViewGroup)((ViewGroup)banner.getParent()).removeView(banner);banner.destroy();banner=null;}
        if(slot!=null)slot.setVisibility(View.GONE);
    }
    void privacy(){
        if(BuildConfig.DEBUG){
            a.popup().setTitle(a.tr("የሙከራ ማስታወቂያ","Test ads"))
                .setMessage(a.tr("የGoogle የሙከራ ማስታወቂያዎች","Only Google demo units. Enabling this connects to Google Ads. Reading history is not sent as ad targeting."))
                .setPositiveButton(demo?a.tr("አጥፋ","Disable"):a.tr("አብራ","Enable"),(d,i)->{
                    demo=!demo;a.prefs.edit().putBoolean("demoAds",demo).apply();clear();wake();
                }).setNegativeButton(android.R.string.cancel,null).show();
        }else if(!form&&consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED){
            form=true;clear();UserMessagingPlatform.showPrivacyOptionsForm(a,e->finishConsent());
        }else{
            checked=false;wake();
            Toast.makeText(a,a.tr("የግላዊነት አማራጮች","Checking privacy options"),Toast.LENGTH_SHORT).show();
        }
    }
    void finishConsent(){
        if(dead)return;form=false;checked=true;
        if(consent.canRequestAds())wake();else{clear();h.postDelayed(()->{checked=false;wake();},60000);}
    }
    final Runnable later=this::wake;
    void wake(){
        h.removeCallbacks(later);
        if(slot!=null&&(!safe()||!allowed()))slot.setVisibility(View.GONE);
        if(!safe()||form||BuildConfig.DEBUG&&!demo)return;
        h.postDelayed(later,30000);
        if(!online())return;
        if(!BuildConfig.DEBUG&&!checked){
            if(!a.hasWindowFocus())return;
            form=true;
            consent.requestConsentInfoUpdate(a,new ConsentRequestParameters.Builder().build(),()->{
                if(dead)return;
                if(!safe()||!a.hasWindowFocus()){form=false;return;}
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(a,error->finishConsent());
            },error->finishConsent());
            return;
        }
        if(!allowed())return;
        if(!ready){
            if(!initializing){initializing=true;MobileAds.initialize(a,status->h.post(()->{ready=true;wake();}));}
            return;
        }
        int gen=epoch;
        if(slot!=null&&a.root.getWidth()>0&&a.root.getHeight()>a.dp(565)){
            if(banner==null&&!loading){
                int w=(int)((a.root.getWidth()-a.root.getPaddingLeft()-a.root.getPaddingRight())/a.getResources().getDisplayMetrics().density);
                if(w>=300){
                    loading=true;AdView v=new AdView(a);banner=v;v.setAdUnitId(BuildConfig.BANNER);
                    v.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a,w));
                    v.setAdListener(new AdListener(){
                        public void onAdLoaded(){if(gen==epoch){loading=false;log("banner loaded");attach();}}
                        public void onAdFailedToLoad(LoadAdError e){if(gen==epoch){loading=false;log("banner error "+e.getCode());v.destroy();banner=null;}}
                    });
                    v.loadAd(new AdRequest.Builder().build());
                }
            }else attach();
        }
        if(open!=null&&now()-openAt>=14400000L)open=null;
        if(full!=null&&now()-fullAt>=3300000L)full=null;
        if(open==null&&!opening){
            opening=true;AppOpenAd.load(a,BuildConfig.OPEN,new AdRequest.Builder().build(),new AppOpenAd.AppOpenAdLoadCallback(){
                public void onAdLoaded(AppOpenAd ad){if(gen==epoch){open=ad;openAt=now();opening=false;log("open loaded");}}
                public void onAdFailedToLoad(LoadAdError e){if(gen==epoch){opening=false;log("open error "+e.getCode());}}
            });
        }
        if(full==null&&!filling&&shown<3&&visits>0){
            filling=true;InterstitialAd.load(a,BuildConfig.FULL,new AdRequest.Builder().build(),new InterstitialAdLoadCallback(){
                public void onAdLoaded(InterstitialAd ad){if(gen==epoch){full=ad;fullAt=now();filling=false;log("interstitial loaded");}}
                public void onAdFailedToLoad(LoadAdError e){if(gen==epoch){filling=false;log("interstitial error "+e.getCode());}}
            });
        }
    }
    void detach(){
        if(slot!=null){slot.removeAllViews();slot=null;}
    }
    void home(){
        slot=new FrameLayout(a);slot.setPadding(0,a.dp(12),0,0);
        a.root.addView(slot,-1,-2);
        slot.post(this::wake);
    }
    void attach(){
        if(slot==null||banner==null||loading||!safe()||!allowed()||a.root.getHeight()<=a.dp(565))return;
        if(banner.getParent()==null)slot.addView(banner,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_HORIZONTAL));
        slot.setVisibility(View.VISIBLE);
    }
    boolean gap(){return last==0||now()-last>=75000;}
    void transition(Runnable next){
        visits++;
        if(safe()&&allowed()&&a.hasWindowFocus()&&online()&&full!=null&&now()-fullAt<3300000L&&visits>=2&&now()-start>=45000&&gap()&&shown<3){
            InterstitialAd ad=full;full=null;showing=true;
            ad.setFullScreenContentCallback(callback(true));ad.show(a);
        }
        next.run();
    }
    FullScreenContentCallback callback(boolean inter){
        return new FullScreenContentCallback(){
            public void onAdShowedFullScreenContent(){
                last=now();a.prefs.edit().putLong("lastFull",last).apply();
                if(inter){visits=0;shown++;}log(inter?"interstitial shown":"open shown");
            }
            public void onAdDismissedFullScreenContent(){showing=false;wake();}
            public void onAdFailedToShowFullScreenContent(AdError error){showing=false;wake();}
        };
    }
}
