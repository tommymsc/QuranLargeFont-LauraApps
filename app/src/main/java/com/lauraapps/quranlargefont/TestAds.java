package com.lauraapps.quranlargefont;

import android.graphics.Color;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import com.google.android.gms.ads.*;
import com.google.android.ump.*;
import com.google.android.gms.ads.interstitial.*;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.nativead.*;

final class TestAds {
    private static final String BANNER=BuildConfig.DEBUG?"ca-app-pub-3940256099942544/9214589741":"ca-app-pub-2506564165861733/3502133751";
    private static final String INTERSTITIAL=BuildConfig.DEBUG?"ca-app-pub-3940256099942544/1033173712":"ca-app-pub-2506564165861733/3507158130";
    private static final String NATIVE=BuildConfig.DEBUG?"ca-app-pub-3940256099942544/2247696110":"ca-app-pub-2506564165861733/1071411538";
    private static final String APP_OPEN=BuildConfig.DEBUG?"ca-app-pub-3940256099942544/9257395921":"ca-app-pub-2506564165861733/1734911467";
    private final MainActivity a;
    private AppOpenAd openAd;
    private boolean openLoading,nativeLoading,foreground,nativeImpressed;
    private boolean nativeNear(){return nativeSlot!=null;}
    private final int[] nativeLocation=new int[2];
    private final ViewTreeObserver.OnScrollChangedListener scrollListener=()->loadNative();
    private long openLoaded,fullLoaded,nativeLoaded,openRetry,fullRetry,nativeRetry,bannerRetry,backgroundAt;
    private int fullFailures,openFailures,nativeFailures;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    private long now(){return SystemClock.elapsedRealtime();}
    private long retry(int failures){return Math.min(300000L,30000L*(1L<<Math.min(4,Math.max(0,failures-1))));}
    private boolean online(){android.net.ConnectivityManager cm=(android.net.ConnectivityManager)a.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);return cm!=null&&cm.getActiveNetwork()!=null;}
    private boolean canLoad(){return ready&&!dead&&foreground&&online()&&(BuildConfig.DEBUG||(consent!=null&&consent.canRequestAds()&&!consentBusy));}
    private void log(String format,String event){states.put(format,event);android.util.Log.d("QuranAds",format+" "+event);}
    String diagnostics(){return "Banner: "+states.getOrDefault("banner","pending")+"\nInterstitial: "+states.getOrDefault("interstitial","pending")+"\nNative: "+states.getOrDefault("native","pending")+"\nApp Open: "+states.getOrDefault("app_open","pending");}
    private boolean ready,dead,loading,showing,initialized,consentStarted,consentBusy;
    private ConsentInformation consent;
    private int generation,transitions;
    private long lastShow=-10000L;
    private static final long TEST_GAP=10000L;
    private static final long INTERSTITIAL_GAP=60000L;
    private static final int INTERSTITIAL_TRANSITIONS=3;
    private long lastInterstitial=-60000L;
    private boolean startupPending,firstResume=true;
    private long startupDeadline;
    private Runnable startupDone;
    private final java.util.Map<String,String> states=new java.util.LinkedHashMap<>();
    private AdView banner;
    private NativeAd nativeAd;
    private InterstitialAd full;
    private FrameLayout bannerSlot,nativeSlot;
    TestAds(MainActivity activity){
        a=activity;
        if(BuildConfig.DEBUG)initAds();
        else consent=UserMessagingPlatform.getConsentInformation(a);
    }
    private void initAds(){
        if(initialized||dead)return;
        initialized=true;
        MobileAds.initialize(a,status->a.runOnUiThread(()->{
            if(dead)return;ready=true;preloadOpen();if(!startupPending){preload();loadBanner();loadNative();}
        }));
    }
    private void requestConsent(){
        if(BuildConfig.DEBUG||consentStarted||dead||!foreground)return;
        consentStarted=true;consentBusy=true;
        consent.requestConsentInfoUpdate(a,new ConsentRequestParameters.Builder().build(),()->{
            if(dead)return;
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(a,error->consentFinished());
        },error->consentFinished());
    }
    private void consentFinished(){
        if(dead)return;consentBusy=false;
        if(consent.canRequestAds()){initAds();preloadOpen();preload();loadBanner();loadNative();}
        else finishStartup();
    }
    boolean privacyRequired(){return consent!=null&&consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;}
    void privacyOptions(){
        if(consent==null||dead)return;
        consentBusy=true;clearScreen();full=null;openAd=null;
        UserMessagingPlatform.showPrivacyOptionsForm(a,error->{if(dead)return;consentFinished();a.refresh();});
    
    }
    void clearScreen(){
        generation++;
        if(banner!=null){banner.destroy();banner=null;}
        // Keep one native object for its next eligible placement, up to one hour.
        if(nativeSlot!=null){if(nativeSlot.getViewTreeObserver().isAlive())nativeSlot.getViewTreeObserver().removeOnScrollChangedListener(scrollListener);nativeSlot.removeAllViews();}
        if(nativeImpressed&&nativeAd!=null){nativeAd.destroy();nativeAd=null;nativeImpressed=false;}
        bannerSlot=null;nativeSlot=null;
    }
    void attachBanner(LinearLayout parent){
        bannerSlot=new FrameLayout(a);bannerSlot.setVisibility(View.GONE);
        parent.addView(bannerSlot,new LinearLayout.LayoutParams(-1,-2));loadBanner();
    }
    private void loadBanner(){
        if(!canLoad()||bannerSlot==null||banner!=null||now()<bannerRetry)return;
        final FrameLayout slot=bannerSlot;final int g=generation;
        // Reserve the actual adaptive size only when an ad is available.
        int width=Math.max(1,(int)(a.getResources().getDisplayMetrics().widthPixels/a.getResources().getDisplayMetrics().density)-40);
        AdView view=new AdView(a);banner=view;view.setAdUnitId(BANNER);
        view.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a,width));
        slot.addView(view,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        view.setAdListener(new AdListener(){
            @Override public void onAdLoaded(){if(!dead&&g==generation&&slot==bannerSlot)slot.setVisibility(View.VISIBLE);log("banner","loaded");}
            @Override public void onAdImpression(){log("banner","impression");}
            @Override public void onAdFailedToLoad(LoadAdError error){if(g==generation&&slot==bannerSlot){slot.setVisibility(View.GONE);bannerRetry=now()+60000;view.destroy();banner=null;slot.removeAllViews();handler.postDelayed(()->{if(g==generation)loadBanner();},60000);}log("banner","failed "+error.getCode());}
        });
        log("banner","requesting");view.loadAd(new AdRequest.Builder().build());
    }
    void attachNative(LinearLayout parent){
        nativeSlot=new FrameLayout(a);nativeSlot.setMinimumHeight(a.dp(48));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,a.dp(12),0,a.dp(12));
        parent.addView(nativeSlot,lp);nativeSlot.getViewTreeObserver().addOnScrollChangedListener(scrollListener);nativeSlot.post(()->loadNative());nativeSlot.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->loadNative());
    }
    void retryVisible(){if(dead||!BuildConfig.DEBUG)return;nativeRetry=0;openRetry=0;fullRetry=0;loadNative();preloadOpen();preload();}
    private void loadNative(){
        if(!canLoad()||nativeSlot==null)return;
        if(nativeAd!=null&&nativeSlot.getChildCount()>0)return;
        if(nativeAd!=null&&now()-nativeLoaded<3600000L){renderNative(nativeAd);return;}
        if(nativeAd!=null){nativeAd.destroy();nativeAd=null;}
        if(nativeLoading||now()<nativeRetry)return;nativeLoading=true;log("native","requesting");
        new AdLoader.Builder(a,NATIVE).forNativeAd(ad->{
            nativeLoading=false;if(dead){ad.destroy();return;}
            if(nativeAd!=null)nativeAd.destroy();nativeAd=ad;nativeImpressed=false;nativeLoaded=now();nativeFailures=0;log("native","loaded");
            if(nativeSlot!=null)renderNative(ad);
        }).withAdListener(new AdListener(){
            @Override public void onAdImpression(){nativeImpressed=true;log("native","impression");}
            @Override public void onAdFailedToLoad(LoadAdError e){nativeLoading=false;nativeRetry=now()+retry(++nativeFailures);log("native","failed "+e.getCode()+" "+e.getMessage());handler.postDelayed(()->loadNative(),Math.max(0,nativeRetry-now()));}
        }).withNativeAdOptions(new NativeAdOptions.Builder().build()).build().loadAd(new AdRequest.Builder().build());
    }
    private void renderNative(NativeAd ad){
            FrameLayout slot=nativeSlot;if(slot==null||slot.getChildCount()>0)return;
            NativeAdView view=new NativeAdView(a);view.setLayoutParams(new FrameLayout.LayoutParams(-1,-2));
            LinearLayout box=a.vertical();box.setPadding(a.dp(12),a.dp(10),a.dp(12),a.dp(10));box.setBackground(a.outlined(a.card,a.border(),16));
            TextView attribution=a.label(a.tr("Advertisement","إعلان"),13,a.muted);
            box.addView(attribution);
            TextView title=a.heading(ad.getHeadline()==null?"":ad.getHeadline(),18);box.addView(title);view.setHeadlineView(title);
            MediaView media=new MediaView(a);box.addView(media,new LinearLayout.LayoutParams(-1,a.dp(120)));view.setMediaView(media);
            if(ad.getMediaContent()!=null)media.setMediaContent(ad.getMediaContent());else media.setVisibility(View.GONE);
            TextView body=a.label(ad.getBody()==null?"":ad.getBody(),16,a.fg);box.addView(body);view.setBodyView(body);if(ad.getBody()==null)body.setVisibility(View.GONE);
            TextView advertiser=a.label(ad.getAdvertiser()==null?"":ad.getAdvertiser(),13,a.muted);box.addView(advertiser);view.setAdvertiserView(advertiser);if(ad.getAdvertiser()==null)advertiser.setVisibility(View.GONE);
            Button cta=new Button(a);cta.setText(ad.getCallToAction()==null?"":ad.getCallToAction());cta.setTextSize(17);box.addView(cta);view.setCallToActionView(cta);if(ad.getCallToAction()==null)cta.setVisibility(View.GONE);
            view.addView(box,new FrameLayout.LayoutParams(-1,-2));
            AdChoicesView choices=new AdChoicesView(a);FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);view.addView(choices,cp);view.setAdChoicesView(choices);
            slot.removeAllViews();slot.addView(view,new FrameLayout.LayoutParams(-1,-2));slot.setVisibility(View.VISIBLE);view.setNativeAd(ad);slot.requestLayout();log("native","rendered");

    }
    private void preload(){
        if(full!=null&&now()-fullLoaded>=3600000L)full=null;
        if(!canLoad()||loading||full!=null||now()<fullRetry)return;loading=true;log("interstitial","requesting");
        InterstitialAd.load(a,INTERSTITIAL,new AdRequest.Builder().build(),new InterstitialAdLoadCallback(){
            @Override public void onAdLoaded(InterstitialAd ad){loading=false;if(!dead){full=ad;fullLoaded=now();fullFailures=0;log("interstitial","loaded");}}
            @Override public void onAdFailedToLoad(LoadAdError e){loading=false;full=null;fullRetry=now()+retry(++fullFailures);log("interstitial","failed "+e.getCode()+" "+e.getMessage());handler.postDelayed(()->preload(),Math.max(0,fullRetry-now()));}
        });
    }
    // Only explicit navigation between non-reader sections; never delay reading.
    void transition(Runnable action){
        transitions=Math.min(INTERSTITIAL_TRANSITIONS,transitions+1);
        if(full!=null&&now()-fullLoaded>=3600000L)full=null;
        if(dead||!canLoad()||showing||full==null||transitions<INTERSTITIAL_TRANSITIONS||now()-lastShow<TEST_GAP||now()-lastInterstitial<INTERSTITIAL_GAP){action.run();preload();return;}
        InterstitialAd ad=full;full=null;showing=true;transitions=0;lastShow=SystemClock.elapsedRealtime();lastInterstitial=lastShow;
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
            private boolean done;
            private void finish(){if(done)return;done=true;showing=false;if(!dead&&!a.isFinishing()){action.run();preload();}}
            @Override public void onAdImpression(){lastInterstitial=now();log("interstitial","impression");}
            @Override public void onAdDismissedFullScreenContent(){finish();}
            @Override public void onAdFailedToShowFullScreenContent(AdError e){finish();}
        });
        try{ad.show(a);}catch(RuntimeException e){showing=false;action.run();preload();}
    }
    private void preloadOpen(){
        if(openAd!=null&&now()-openLoaded>=14400000L)openAd=null;
        if(!canLoad()||openLoading||openAd!=null||now()<openRetry)return;
        openLoading=true;log("app_open","requesting");
        AppOpenAd.load(a,APP_OPEN,new AdRequest.Builder().build(),new AppOpenAd.AppOpenAdLoadCallback(){
            @Override public void onAdLoaded(AppOpenAd ad){openLoading=false;if(!dead){openAd=ad;openLoaded=now();openFailures=0;log("app_open","loaded");if(startupPending&&foreground&&now()<=startupDeadline)showOpen();}}
            @Override public void onAdFailedToLoad(LoadAdError e){openLoading=false;openRetry=now()+retry(++openFailures);log("app_open","failed "+e.getCode()+" "+e.getMessage());if(startupPending)finishStartup();handler.postDelayed(()->preloadOpen(),Math.max(0,openRetry-now()));}
        });
    }
    private void showOpen(){
        if(openAd!=null&&now()-openLoaded>=14400000L)openAd=null;
        if(dead||!canLoad()||!foreground||showing||openAd==null||(!startupPending&&!"home".equals(a.screen))||(!startupPending&&now()-lastShow<TEST_GAP))return;
        AppOpenAd ad=openAd;openAd=null;showing=true;lastShow=now();transitions=0;
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
            private boolean done;
            private void finish(){if(done)return;done=true;showing=false;finishStartup();preloadOpen();}
            @Override public void onAdImpression(){log("app_open","impression");}
            @Override public void onAdDismissedFullScreenContent(){finish();}
            @Override public void onAdFailedToShowFullScreenContent(AdError e){finish();}
        });
        try{ad.show(a);}catch(RuntimeException e){showing=false;finishStartup();preloadOpen();}
    }
    void startCold(Runnable done){startupPending=true;startupDone=done;startupDeadline=now()+8000;log("app_open","startup waiting");handler.postDelayed(()->{if(startupPending&&!showing){log("app_open","startup timeout");finishStartup();}},8000);if(openAd!=null&&foreground)showOpen();else preloadOpen();}
    private void finishStartup(){if(!startupPending)return;startupPending=false;Runnable done=startupDone;startupDone=null;if(!dead&&done!=null)done.run();if(!dead){preload();loadBanner();loadNative();}}
    boolean isShowing(){return showing;}
    boolean isStarting(){return startupPending;}
    void pause(){foreground=false;backgroundAt=now();if(banner!=null)banner.pause();}
    void resume(){
        foreground=true;requestConsent();if(banner!=null)banner.resume();
        boolean returning=!firstResume&&backgroundAt>0&&now()-backgroundAt>=1000;
        firstResume=false;backgroundAt=0;if((returning||startupPending)&&!showing)showOpen();
        if(startupPending&&!online()){finishStartup();return;}
        preloadOpen();if(!startupPending){preload();loadBanner();loadNative();}
    }
    void destroy(){dead=true;handler.removeCallbacksAndMessages(null);clearScreen();if(nativeAd!=null){nativeAd.destroy();nativeAd=null;}full=null;openAd=null;}
}
