package com.lauraapps.quranlargefont;

import android.graphics.Color;
import android.net.NetworkCapabilities;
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
    private final android.graphics.Rect visibleArea=new android.graphics.Rect();
    private boolean nativeVisible(){
        return nativeSlot!=null&&nativeSlot.isShown()&&nativeSlot.isAttachedToWindow()
                &&nativeSlot.getGlobalVisibleRect(visibleArea)&&visibleArea.height()>=a.dp(3);
    }
    private final ViewTreeObserver.OnScrollChangedListener scrollListener=()->loadNative();
    private long openSent,fullLoaded,nativeLoaded,openRetry,fullRetry,nativeRetry,bannerRetry,backgroundAt=-1;
    private int fullFailures,openFailures,nativeFailures,bannerFailures;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    private long now(){return SystemClock.elapsedRealtime();}
    private final Runnable retryNative=this::loadNative;
    private final Runnable retryFull=this::preload;
    private final Runnable retryOpen=this::preloadOpen;
    private final android.content.SharedPreferences availability;
    private boolean nativeDeferred;
    // Only inventory state is persisted. Never record country, identity or reading activity.
    private long nativeWait(){
        long remaining=availability.getLong("until",0)-System.currentTimeMillis();
        return remaining>0&&remaining<=3600000L?remaining:0;
    }
    private void noInventory(){
        int misses=Math.min(4,availability.getInt("misses",0)+1);
        long delay=Math.min(3600000L,600000L<<(misses-1));
        availability.edit().putInt("misses",misses)
                .putLong("until",System.currentTimeMillis()+delay).apply();
        handler.removeCallbacks(retryNative);
        nativeFailures=0;
        log("native","failed no_fill wait_ms="+delay);
        deferNative();
    }
    private void deferNative(){
        if(nativeDeferred)return;
        nativeDeferred=true;
        // The existing footer is the only banner. No second view or replacement request.
        if(nativeSlot!=null&&nativeSlot.getChildCount()==0)nativeSlot.setVisibility(View.GONE);
        log("native","deferred");
    }
    private long failure(String format,LoadAdError error,int failures,Runnable retry){
        handler.removeCallbacks(retry);
        String reason;
        long base;
        switch(error.getCode()){
            case AdRequest.ERROR_CODE_INVALID_REQUEST: reason="invalid";base=0;break;
            case AdRequest.ERROR_CODE_NETWORK_ERROR: reason="network";base=15000;break;
            case AdRequest.ERROR_CODE_NO_FILL:
            case AdRequest.ERROR_CODE_MEDIATION_NO_FILL: reason="no_fill";base=120000;break;
            case AdRequest.ERROR_CODE_INTERNAL_ERROR: reason="internal";base=30000;break;
            default: reason="other";base=60000;
        }
        long delay=Math.min(600000L,base<<Math.min(5,failures-1));
        log(format,"failed "+error.getCode()+" "+reason+" retry_ms="+delay);
        if(BuildConfig.DEBUG)android.util.Log.d("QuranAds",error.toString());
        if(delay==0)return Long.MAX_VALUE;
        long deadline=now()+delay;
        handler.postDelayed(retry,delay);
        return deadline;
    }
    private android.net.ConnectivityManager connectivity;
    private boolean registered;
    private static boolean validated(NetworkCapabilities caps){
        return caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                &&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
    private boolean online(){
        return connectivity!=null&&validated(connectivity.getNetworkCapabilities(connectivity.getActiveNetwork()));
    }
    private final android.net.ConnectivityManager.NetworkCallback network=new android.net.ConnectivityManager.NetworkCallback(){
        @Override public void onCapabilitiesChanged(android.net.Network network,NetworkCapabilities caps){
            if(!validated(caps))return;
            handler.post(()->{
                if(dead||!foreground||!online())return;
                requestConsent();
                preloadOpen();
                if(!startupPending){preload();loadBanner();loadNative();}
            });
        }
    };
    private boolean canLoad(){return ready&&!dead&&foreground&&online()&&(BuildConfig.DEBUG||(consent!=null&&consent.canRequestAds()&&!consentBusy));}
    // Local session counters. No reading activity, identifiers or network analytics.
    private final java.util.Map<String,int[]> counts=new java.util.LinkedHashMap<>();
    private void log(String format,String event){
        if(!BuildConfig.DEBUG)return;
        int[] row=counts.computeIfAbsent(format,key->new int[4]);
        if(event.equals("requesting"))row[0]++;
        else if(event.equals("loaded"))row[1]++;
        else if(event.equals("impression"))row[2]++;
        else if(event.startsWith("failed"))row[3]++;
        states.put(format,event);
        android.util.Log.d("QuranAds",format+" "+event);
    }
    String diagnostics(){
        StringBuilder summary=new StringBuilder("Session · Requests / Loads / Impressions / Errors");
        for(String format:new String[]{"banner","native","interstitial","app_open"}){
            summary.append("\n\n").append(format).append(" · ").append(states.getOrDefault(format,"pending"));
            int[] c=counts.getOrDefault(format,new int[4]);
            summary.append("\n").append(c[0]).append(" / ").append(c[1]).append(" / ").append(c[2]).append(" / ").append(c[3]);
        }
        return summary.toString();
    }
    private boolean ready,dead,loading,showing,initialized,consentStarted,consentBusy;
    private ConsentInformation consent;
    private int consentEpoch,transitions;
    private long lastShow=-10000L;
    private static final long TEST_GAP=10000L;
    private static final long INTERSTITIAL_GAP=60000L;
    private static final int INTERSTITIAL_TRANSITIONS=3;
    private long lastInterstitial=-60000L;
    private boolean startupPending,leaving;
    private long focusDeadline;
    private long lastFullscreen(){return a.prefs.getLong("openLastFull",0);}
    private void fullscreen(){a.prefs.edit().putLong("openLastFull",now()).apply();}
    boolean launchAllowed(){
        return OpenPolicy.startup(android.content.Intent.ACTION_MAIN.equals(a.getIntent().getAction()),
                now(),lastFullscreen());
    }
    private long startupStart,startupDeadline;
    private final Runnable startupTimeout=()->{
        if(startupPending&&!showing){
            log("app_open","startup timeout");
            finishStartup();
        }
    };
    private Runnable startupDone;
    private final java.util.Map<String,String> states=new java.util.LinkedHashMap<>();
    private AdView banner;
    private NativeAd nativeAd;
    private InterstitialAd full;
    private FrameLayout bannerSlot,nativeSlot;
    TestAds(MainActivity activity){
        a=activity;
        availability=a.getSharedPreferences("native_availability",0);
        connectivity=a.getSystemService(android.net.ConnectivityManager.class);
        if(connectivity!=null){
            try{connectivity.registerDefaultNetworkCallback(network);registered=true;}
            catch(RuntimeException unavailable){registered=false;}
        }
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
        if(BuildConfig.DEBUG||consentStarted||dead||!foreground||!online())return;
        consentStarted=true;consentBusy=true;
        // Prepare the SDK during the update, but wait for consentFinished before requesting ads.
        if(consent.canRequestAds())initAds();
        consent.requestConsentInfoUpdate(a,new ConsentRequestParameters.Builder().build(),()->{
            if(dead)return;
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(a,error->consentFinished());
        },error->consentFinished());
    }
    private void consentFinished(){
        if(dead)return;consentBusy=false;
        if(consent.canRequestAds()){initAds();preloadOpen();preload();loadBanner();loadNative();}
        else {consentStarted=false;finishStartup();}
    }
    boolean privacyRequired(){return consent!=null&&consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;}
    void privacyOptions(){
        if(consent==null||dead)return;
        consentBusy=true;consentEpoch++;
        clearScreen();disposeBanner();disposeNative();full=null;openAd=null;
        loading=false;openLoading=false;nativeLoading=false;
        UserMessagingPlatform.showPrivacyOptionsForm(a,error->{if(dead)return;consentFinished();a.refresh();});
    
    }
    private long bannerLoaded;
    private int bannerWidth;
    private boolean bannerActive;
    private final Runnable retryBanner=this::loadBanner;
    private void disposeBanner(){
        AdView old=banner;
        banner=null;bannerLoaded=0;bannerWidth=0;
        if(old!=null){
            if(old.getParent() instanceof ViewGroup)((ViewGroup)old.getParent()).removeView(old);
            old.destroy();
        }
    }
    private void disposeNative(){
        if(nativeAd!=null)nativeAd.destroy();
        nativeAd=null;nativeImpressed=false;
    }
    void clearScreen(){
        // A single adaptive view follows eligible sections within this activity.
        bannerActive=false;
        if(banner!=null)banner.pause();
        if(bannerSlot!=null&&bannerSlot.getParent() instanceof ViewGroup)
            ((ViewGroup)bannerSlot.getParent()).removeView(bannerSlot);
        if(nativeSlot!=null){
            ViewTreeObserver observer=nativeSlot.getViewTreeObserver();
            if(observer.isAlive())observer.removeOnScrollChangedListener(scrollListener);
            nativeSlot.removeAllViews();
        }
        if(nativeImpressed)disposeNative();
        nativeSlot=null;
        if("home".equals(a.screen))preloadOpen();
        if(BuildConfig.DEBUG)android.util.Log.d("QuranAds","section "+a.screen);
    }
    void attachBanner(LinearLayout parent){
        if(bannerSlot==null){
            bannerSlot=new FrameLayout(a);
            bannerSlot.setPadding(0,a.dp(16),0,0);
            bannerSlot.setVisibility(View.GONE);
            bannerSlot.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                if(r-l!=or-ol)loadBanner();
            });
        }
        bannerActive=true;
        parent.addView(bannerSlot,new LinearLayout.LayoutParams(-1,-2));
        parent.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(bannerSlot!=null&&bannerSlot.getParent()==v)loadBanner();
        });
        if(banner!=null&&foreground)banner.resume();
        parent.post(this::loadBanner);
    }
    private void loadBanner(){
        if(startupPending||!bannerActive||bannerSlot==null||!canLoad()||showing)return;
        if(!(bannerSlot.getParent() instanceof ViewGroup))return;
        ViewGroup parent=(ViewGroup)bannerSlot.getParent();
        int pixels=parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight();
        int width=(int)(pixels/a.getResources().getDisplayMetrics().density);
        if(width<1)return;
        if(banner!=null){
            if(bannerWidth==width&&(bannerLoaded==0||now()-bannerLoaded<3600000L))return;
            disposeBanner();
        }
        if(now()<bannerRetry)return;
        bannerSlot.setVisibility(View.GONE);
        AdView view=new AdView(a);banner=view;bannerWidth=width;
        view.setAdUnitId(BANNER);
        view.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a,width));
        bannerSlot.addView(view,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        view.setAdListener(new AdListener(){
            @Override public void onAdLoaded(){
                if(dead||view!=banner)return;
                bannerLoaded=now();bannerRetry=0;bannerFailures=0;
                bannerSlot.setVisibility(View.VISIBLE);
                log("banner","loaded");
            }
            @Override public void onAdImpression(){if(view==banner)log("banner","impression");}
            @Override public void onAdFailedToLoad(LoadAdError error){
                if(dead||view!=banner)return;
                bannerSlot.setVisibility(View.GONE);
                disposeBanner();
                bannerRetry=failure("banner",error,++bannerFailures,retryBanner);
            }
        });
        log("banner","requesting");view.loadAd(new AdRequest.Builder().build());
    }
    void attachNative(LinearLayout parent){
        nativeDeferred=false;
        nativeSlot=new FrameLayout(a);nativeSlot.setMinimumHeight(a.dp(4));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,a.dp(3),0,a.dp(3));
        parent.addView(nativeSlot,lp);nativeSlot.getViewTreeObserver().addOnScrollChangedListener(scrollListener);nativeSlot.post(()->loadNative());nativeSlot.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->loadNative());
    }
    void retryVisible(){if(dead||!BuildConfig.DEBUG)return;nativeRetry=0;openRetry=0;fullRetry=0;bannerRetry=0;loadBanner();loadNative();preloadOpen();preload();}
    private void loadNative(){
        if(nativeSlot==null||nativeSlot.getChildCount()>0||nativeLoading||showing)return;
        if(nativeDeferred)return;
        if(nativeWait()>0){deferNative();return;}
        if(startupPending||!nativeVisible()||!canLoad())return;
        if(nativeAd!=null&&now()-nativeLoaded<3600000L){renderNative(nativeAd);return;}
        if(nativeAd!=null){nativeAd.destroy();nativeAd=null;}
        if(now()<nativeRetry)return;
        final int epoch=consentEpoch;
        if(BuildConfig.DEBUG&&a.getIntent().getBooleanExtra("qa_no_fill",false)){
            log("native","simulated");
            noInventory();
            return;
        }
        nativeLoading=true;
        log("native","requesting");
        new AdLoader.Builder(a,NATIVE).forNativeAd(ad->{
            if(dead||epoch!=consentEpoch){ad.destroy();return;}nativeLoading=false;
            availability.edit().clear().apply();
            if(nativeAd!=null)nativeAd.destroy();nativeAd=ad;nativeImpressed=false;nativeLoaded=now();nativeFailures=0;log("native","loaded");
            if(nativeVisible()&&canLoad()&&!showing)renderNative(ad);
        }).withAdListener(new AdListener(){
            @Override public void onAdImpression(){if(dead||epoch!=consentEpoch)return;nativeImpressed=true;log("native","impression");}
            @Override public void onAdFailedToLoad(LoadAdError e){
                if(dead||epoch!=consentEpoch)return;
                nativeLoading=false;
                if(e.getCode()==AdRequest.ERROR_CODE_NO_FILL||
                        e.getCode()==AdRequest.ERROR_CODE_MEDIATION_NO_FILL){
                    noInventory();
                    return;
                }
                nativeRetry=failure("native",e,++nativeFailures,retryNative);
            }
        }).withNativeAdOptions(new NativeAdOptions.Builder().build()).build().loadAd(new AdRequest.Builder().build());
    }
    private void renderNative(NativeAd ad){
            FrameLayout slot=nativeSlot;if(slot==null||slot.getChildCount()>0)return;
            NativeAdView view=new NativeAdView(a);view.setLayoutParams(new FrameLayout.LayoutParams(-1,-2));
            LinearLayout box=a.vertical();box.setPadding(a.dp(12),a.dp(10),a.dp(12),a.dp(10));box.setBackground(a.outlined(a.card,a.border(),16));
            TextView attribution=a.label(a.tr("Advertisement","إعلان"),13,a.muted);
            box.addView(attribution);
            LinearLayout header=a.horizontal();
            if(ad.getIcon()!=null&&ad.getIcon().getDrawable()!=null){
                ImageView icon=new ImageView(a);
                icon.setImageDrawable(ad.getIcon().getDrawable());
                header.addView(icon,new LinearLayout.LayoutParams(a.dp(48),a.dp(48)));
                view.setIconView(icon);
            }
            TextView title=a.heading(ad.getHeadline()==null?"":ad.getHeadline(),18);
            header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            box.addView(header);view.setHeadlineView(title);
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
        if(startupPending||showing)return;
        if(!canLoad()||loading||full!=null||now()<fullRetry)return;
        long lead=lastInterstitial+INTERSTITIAL_GAP-30000L-now();
        if(lead>0){
            handler.removeCallbacks(retryFull);
            handler.postDelayed(retryFull,lead);
            return;
        }
        loading=true;log("interstitial","requesting");
        final int epoch=consentEpoch;
        InterstitialAd.load(a,INTERSTITIAL,new AdRequest.Builder().build(),new InterstitialAdLoadCallback(){
            @Override public void onAdLoaded(InterstitialAd ad){if(dead||epoch!=consentEpoch)return;loading=false;if(!dead){full=ad;fullLoaded=now();handler.removeCallbacks(retryFull);handler.postDelayed(retryFull,3600000L);fullFailures=0;log("interstitial","loaded");}}
            @Override public void onAdFailedToLoad(LoadAdError e){
                if(dead||epoch!=consentEpoch)return;
                loading=false;full=null;
                fullRetry=failure("interstitial",e,++fullFailures,retryFull);
            }
        });
    }
    // Only explicit navigation between non-reader sections; never delay reading.
    void transition(Runnable action){
        transitions=Math.min(INTERSTITIAL_TRANSITIONS,transitions+1);
        if(full!=null&&now()-fullLoaded>=3600000L)full=null;
        if(dead||!canLoad()||showing||startupPending||!a.hasWindowFocus()||full==null||transitions<INTERSTITIAL_TRANSITIONS||now()-lastShow<TEST_GAP||now()-lastInterstitial<INTERSTITIAL_GAP){action.run();preload();loadBanner();return;}
        InterstitialAd ad=full;full=null;showing=true;transitions=0;lastShow=SystemClock.elapsedRealtime();lastInterstitial=lastShow;
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
            private boolean done;
            private void finish(){if(done)return;done=true;showing=false;if(!dead&&!a.isFinishing()){action.run();preload();loadBanner();}}
            @Override public void onAdShowedFullScreenContent(){fullscreen();}
            @Override public void onAdImpression(){lastInterstitial=now();log("interstitial","impression");}
            @Override public void onAdDismissedFullScreenContent(){finish();}
            @Override public void onAdFailedToShowFullScreenContent(AdError e){log("interstitial","failed show "+e.getCode());finish();}
        });
        try{ad.show(a);}catch(RuntimeException e){showing=false;action.run();preload();loadBanner();}
    }
    private void preloadOpen(){
        if(startupPending || "home".equals(a.screen))requestOpen();
    }
    // Android signals a deliberate departure before onPause. Never wait on return.
    void leavingHome(){
        leaving=!startupPending&&!showing&&!consentBusy&&"home".equals(a.screen)&&!a.isFinishing();
        if(leaving)requestOpen();
    }
    void stopped(){
        backgroundAt=leaving&&!a.isChangingConfigurations()&&!a.isFinishing()&&!showing?now():-1;
        leaving=false;
        focusDeadline=0;
    }
    void cancelReturn(){leaving=false;backgroundAt=-1;focusDeadline=0;}
    void windowReady(){
        if(startupPending || now()<focusDeadline)showOpen();
    }
    private void requestOpen(){
        if(openAd!=null&&!OpenPolicy.fresh(now(),openSent))openAd=null;
        if(showing)return;
        if(!canLoad()||openLoading||openAd!=null||now()<openRetry)return;
        openSent=now();
        if(startupPending){
            if(openSent>=startupDeadline){finishStartup();return;}
            startupDeadline=OpenPolicy.requestDeadline(startupStart,startupDeadline,openSent);
            handler.removeCallbacks(startupTimeout);
            handler.postDelayed(startupTimeout,startupDeadline-openSent);
        }
        openLoading=true;log("app_open","requesting");
        final int epoch=consentEpoch;
        try{AppOpenAd.load(a,APP_OPEN,new AdRequest.Builder().build(),new AppOpenAd.AppOpenAdLoadCallback(){
            @Override public void onAdLoaded(AppOpenAd ad){
                if(dead||epoch!=consentEpoch)return;
                openLoading=false;
                if(!OpenPolicy.fresh(now(),openSent)){finishStartup();return;}
                openAd=ad;
                openFailures=0;
                log("app_open","loaded");
                log("app_open","latency_ms="+(now()-openSent));
                if(startupPending&&foreground)showOpen();
            }
            @Override public void onAdFailedToLoad(LoadAdError e){
                if(dead||epoch!=consentEpoch)return;
                openLoading=false;
                openRetry=failure("app_open",e,++openFailures,retryOpen);
                if(startupPending)finishStartup();
            }
        });}catch(RuntimeException error){
            openLoading=false;
            openRetry=now()+60000L;
            log("app_open","failed to request");
            finishStartup();
        }
    }
    private void showOpen(){
        if(openAd!=null&&!OpenPolicy.fresh(now(),openSent))openAd=null;
        if(startupPending&&now()>=startupDeadline){if(!showing)finishStartup();return;}
        if(dead||!canLoad()||!foreground||showing||openAd==null||!a.hasWindowFocus()||a.isFinishing())return;
        if(!startupPending && (now()>=focusDeadline || !"home".equals(a.screen)))return;
        focusDeadline=0;
        AppOpenAd ad=openAd;openAd=null;showing=true;lastShow=now();transitions=0;
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
            private boolean done;
            private void finish(){if(done)return;done=true;showing=false;finishStartup();preloadOpen();preload();loadBanner();loadNative();}
            @Override public void onAdShowedFullScreenContent(){fullscreen();}
            @Override public void onAdImpression(){log("app_open","impression");}
            @Override public void onAdDismissedFullScreenContent(){finish();}
            @Override public void onAdFailedToShowFullScreenContent(AdError e){log("app_open","failed show "+e.getCode());finish();}
        });
        try{ad.show(a);}catch(RuntimeException e){showing=false;finishStartup();preloadOpen();preload();loadBanner();loadNative();}
    }
    void startCold(Runnable done){
        startupPending=true;
        startupDone=done;
        startupStart=now();
        startupDeadline=startupStart+OpenPolicy.START_MS;
        log("app_open","startup waiting");
        handler.postDelayed(startupTimeout,OpenPolicy.START_MS);
        if(openAd!=null&&foreground)showOpen();else preloadOpen();
    }
    private void finishStartup(){if(!startupPending)return;handler.removeCallbacks(startupTimeout);startupPending=false;Runnable done=startupDone;startupDone=null;if(!dead&&done!=null)done.run();if(!dead){preload();loadBanner();loadNative();}}
    boolean isShowing(){return showing;}
    boolean isStarting(){return startupPending;}
    void pause(){foreground=false;focusDeadline=0;if(banner!=null)banner.pause();}
    void resume(){
        foreground=true;requestConsent();if(bannerActive&&banner!=null)banner.resume();
        boolean returning=OpenPolicy.returning(now(),backgroundAt,lastFullscreen(),
                !showing&&!startupPending&&"home".equals(a.screen)&&canLoad()&&openAd!=null);
        cancelReturn();
        if(returning)focusDeadline=now()+500;
        windowReady();
        if(startupPending&&!online()){finishStartup();return;}
        preloadOpen();if(!startupPending){preload();loadBanner();loadNative();}
    }
    void destroy(){
        dead=true;
        if(registered)connectivity.unregisterNetworkCallback(network);
        handler.removeCallbacksAndMessages(null);
        clearScreen();disposeBanner();disposeNative();bannerSlot=null;full=null;openAd=null;
    }
}
