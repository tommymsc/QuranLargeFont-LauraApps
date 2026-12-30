package com.lauraapps.quranlargefont;

import android.net.NetworkCapabilities;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import com.google.android.gms.ads.*;
import com.google.android.ump.*;
import com.google.android.gms.ads.interstitial.*;
import com.google.android.gms.ads.appopen.AppOpenAd;

final class TestAds {
    private static final String BANNER=BuildConfig.DEBUG?"ca-app-pub-3940256099942544/9214589741":"ca-app-pub-2506564165861733/3502133751";
    private static final String INTERSTITIAL=BuildConfig.DEBUG?"ca-app-pub-3940256099942544/1033173712":"ca-app-pub-2506564165861733/3507158130";
    private static final String APP_OPEN=BuildConfig.DEBUG?"ca-app-pub-3940256099942544/9257395921":"ca-app-pub-2506564165861733/1734911467";
    private final MainActivity a;
    private AppOpenAd openAd;
    private boolean openLoading,foreground;
    private long openSent,fullLoaded,openRetry,fullRetry,bannerRetry,backgroundAt=-1;
    private int fullFailures;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    private long now(){return SystemClock.elapsedRealtime();}
    private final Runnable retryFull=this::preload;
    private long failure(String format,LoadAdError error,int failures,Runnable retry){
        handler.removeCallbacks(retry);
        long delay=CategoryAdGate.retryDelay(failures);
        log(format,"failed "+error.getCode()+" retry_ms="+delay);
        if(error.getCode()==AdRequest.ERROR_CODE_INVALID_REQUEST)return Long.MAX_VALUE;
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
                if(!startupPending){preload();loadBanner();}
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
        for(String format:new String[]{"banner","interstitial","app_open"}){
            summary.append("\n\n").append(format).append(" · ").append(states.getOrDefault(format,"pending"));
            int[] c=counts.getOrDefault(format,new int[4]);
            summary.append("\n").append(c[0]).append(" / ").append(c[1]).append(" / ").append(c[2]).append(" / ").append(c[3]);
        }
        return summary.toString();
    }
    private boolean ready,dead,loading,showing,initialized,consentStarted,consentBusy;
    private ConsentInformation consent;
    private int consentEpoch;
    private final CategoryAdGate gate;
    private boolean startupPending,leaving;
    private long focusDeadline;
    private long lastFullscreen(){return a.prefs.getLong("openLastFull",0);}
    private void fullscreen(){gate.fullscreen(now());a.prefs.edit().putLong("openLastFull",now()).apply();}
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
    private InterstitialAd full;
    private FrameLayout bannerSlot;
    TestAds(MainActivity activity){
        a=activity;
        gate=new CategoryAdGate(now(),lastFullscreen());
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
            if(dead)return;ready=true;preloadOpen();if(!startupPending){preload();loadBanner();}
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
        if(consent.canRequestAds()){initAds();preloadOpen();preload();loadBanner();}
        else {consentStarted=false;finishStartup();}
    }
    boolean privacyRequired(){return consent!=null&&consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;}
    void privacyOptions(){
        if(consent==null||dead)return;
        consentBusy=true;consentEpoch++;
        clearScreen();disposeBanner();full=null;openAd=null;
        loading=false;openLoading=false;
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
    void clearScreen(){
        // A single adaptive view follows eligible sections within this activity.
        bannerActive=false;
        if(banner!=null)banner.pause();
        if(bannerSlot!=null&&bannerSlot.getParent() instanceof ViewGroup)
            ((ViewGroup)bannerSlot.getParent()).removeView(bannerSlot);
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
                bannerLoaded=now();bannerRetry=0;
                bannerSlot.setVisibility(View.VISIBLE);
                log("banner","loaded");
            }
            @Override public void onAdImpression(){if(view==banner)log("banner","impression");}
            @Override public void onAdFailedToLoad(LoadAdError error){
                if(dead||view!=banner)return;
                bannerSlot.setVisibility(View.GONE);
                disposeBanner();
                bannerRetry=now()+60000L;log("banner","failed "+error.getCode());
                handler.removeCallbacks(retryBanner);handler.postDelayed(retryBanner,60000L);
            }
        });
        log("banner","requesting");view.loadAd(new AdRequest.Builder().build());
    }
    void retryVisible(){if(dead||!BuildConfig.DEBUG)return;openRetry=0;fullRetry=0;bannerRetry=0;loadBanner();preloadOpen();preload();}
    private void preload(){
        if(full!=null&&now()-fullLoaded>=CategoryAdGate.EXPIRY)full=null;
        if(startupPending||showing)return;
        if(!gate.shouldPreload()||!canLoad()||loading||full!=null||now()<fullRetry)return;
        loading=true;log("interstitial","requesting");
        final int epoch=consentEpoch;
        InterstitialAd.load(a,INTERSTITIAL,new AdRequest.Builder().build(),new InterstitialAdLoadCallback(){
            @Override public void onAdLoaded(InterstitialAd ad){if(dead||epoch!=consentEpoch)return;loading=false;if(!dead){full=ad;fullLoaded=now();handler.removeCallbacks(retryFull);handler.postDelayed(retryFull,CategoryAdGate.EXPIRY);fullFailures=0;log("interstitial","loaded");}}
            @Override public void onAdFailedToLoad(LoadAdError e){
                if(dead||epoch!=consentEpoch)return;
                loading=false;full=null;
                fullRetry=failure("interstitial",e,++fullFailures,retryFull);
            }
        });
    }
    // Only explicit navigation between non-reader sections; never delay reading.
    void transition(Runnable action){
        gate.visit();preloadOpen();
        if(full!=null&&now()-fullLoaded>=CategoryAdGate.EXPIRY)full=null;
        if(dead||!canLoad()||showing||startupPending||!a.hasWindowFocus()||full==null||!gate.eligible(now())){action.run();preload();loadBanner();return;}
        InterstitialAd ad=full;full=null;showing=true;
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
            private boolean done;
            private void finish(){if(done)return;done=true;showing=false;if(!dead&&!a.isFinishing()){action.run();preload();loadBanner();}}
            @Override public void onAdShowedFullScreenContent(){gate.shown(now());fullscreen();}
            @Override public void onAdImpression(){log("interstitial","impression");}
            @Override public void onAdDismissedFullScreenContent(){if(!done)fullscreen();finish();}
            @Override public void onAdFailedToShowFullScreenContent(AdError e){log("interstitial","failed show "+e.getCode());finish();}
        });
        try{ad.show(a);}catch(RuntimeException e){showing=false;action.run();preload();loadBanner();}
    }
    private void preloadOpen(){
        if(startupPending || gate.count()>0)requestOpen();
    }
    // Android signals a deliberate departure before onPause. Never wait on return.
    void leavingHome(){
        leaving=!startupPending&&!showing&&!consentBusy&&!"reader".equals(a.screen)&&!a.isFinishing();
        if(leaving)preloadOpen();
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
                openRetry=0;
                log("app_open","loaded");
                log("app_open","latency_ms="+(now()-openSent));
                if(startupPending&&foreground)showOpen();
            }
            @Override public void onAdFailedToLoad(LoadAdError e){
                if(dead||epoch!=consentEpoch)return;
                openLoading=false;
                openRetry=now()+60000L;log("app_open","failed "+e.getCode());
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
        if(!startupPending && (now()>=focusDeadline || "reader".equals(a.screen)))return;
        focusDeadline=0;
        AppOpenAd ad=openAd;openAd=null;showing=true;
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
            private boolean done;
            private void finish(){if(done)return;done=true;showing=false;finishStartup();preloadOpen();preload();loadBanner();}
            @Override public void onAdShowedFullScreenContent(){fullscreen();}
            @Override public void onAdImpression(){log("app_open","impression");}
            @Override public void onAdDismissedFullScreenContent(){if(!done)fullscreen();finish();}
            @Override public void onAdFailedToShowFullScreenContent(AdError e){log("app_open","failed show "+e.getCode());finish();}
        });
        try{ad.show(a);}catch(RuntimeException e){showing=false;finishStartup();preloadOpen();preload();loadBanner();}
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
    private void finishStartup(){if(!startupPending)return;handler.removeCallbacks(startupTimeout);startupPending=false;Runnable done=startupDone;startupDone=null;if(!dead&&done!=null)done.run();if(!dead){preload();loadBanner();}}
    boolean isShowing(){return showing;}
    boolean isStarting(){return startupPending;}
    void pause(){foreground=false;focusDeadline=0;if(banner!=null)banner.pause();}
    void resume(){
        foreground=true;requestConsent();if(bannerActive&&banner!=null)banner.resume();
        boolean returning=OpenPolicy.returning(now(),backgroundAt,lastFullscreen(),
                !showing&&!startupPending&&!"reader".equals(a.screen)&&canLoad()&&openAd!=null);
        cancelReturn();
        if(returning)focusDeadline=now()+500;
        windowReady();
        if(startupPending&&!online()){finishStartup();return;}
        preloadOpen();if(!startupPending){preload();loadBanner();}
    }
    void destroy(){
        dead=true;
        if(registered)connectivity.unregisterNetworkCallback(network);
        handler.removeCallbacksAndMessages(null);
        clearScreen();disposeBanner();bannerSlot=null;full=null;openAd=null;
    }
}
