package com.lauraapps.quranlargefont;

import android.graphics.Color;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import com.google.android.gms.ads.*;
import com.google.android.gms.ads.interstitial.*;
import com.google.android.gms.ads.nativead.*;

final class TestAds {
    private static final String BANNER="ca-app-pub-3940256099942544/9214589741";
    private static final String INTERSTITIAL="ca-app-pub-3940256099942544/1033173712";
    private static final String NATIVE="ca-app-pub-3940256099942544/2247696110";
    private final MainActivity a;
    private boolean ready,dead,loading,showing;
    private int generation,transitions;
    private long lastShow=SystemClock.elapsedRealtime();
    private AdView banner;
    private NativeAd nativeAd;
    private InterstitialAd full;
    private FrameLayout bannerSlot,nativeSlot;
    TestAds(MainActivity activity){
        a=activity;
        MobileAds.initialize(a,status->a.runOnUiThread(()->{
            if(dead)return;ready=true;preload();loadBanner();loadNative();
        }));
    }
    void clearScreen(){
        generation++;
        if(banner!=null){banner.destroy();banner=null;}
        if(nativeAd!=null){nativeAd.destroy();nativeAd=null;}
        bannerSlot=null;nativeSlot=null;
    }
    void attachBanner(LinearLayout parent){
        bannerSlot=new FrameLayout(a);bannerSlot.setVisibility(View.GONE);
        parent.addView(bannerSlot,new LinearLayout.LayoutParams(-1,-2));loadBanner();
    }
    private void loadBanner(){
        if(!ready||dead||bannerSlot==null||banner!=null)return;
        final FrameLayout slot=bannerSlot;final int g=generation;
        // Reserve the actual adaptive size only when an ad is available.
        int width=Math.max(1,(int)(a.getResources().getDisplayMetrics().widthPixels/a.getResources().getDisplayMetrics().density)-40);
        AdView view=new AdView(a);banner=view;view.setAdUnitId(BANNER);
        view.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a,width));
        slot.addView(view,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        view.setAdListener(new AdListener(){
            @Override public void onAdLoaded(){if(!dead&&g==generation&&slot==bannerSlot)slot.setVisibility(View.VISIBLE);}
            @Override public void onAdFailedToLoad(LoadAdError error){if(g==generation&&slot==bannerSlot)slot.setVisibility(View.GONE);}
        });
        view.loadAd(new AdRequest.Builder().build());
    }
    void attachNative(LinearLayout parent){
        nativeSlot=new FrameLayout(a);nativeSlot.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,a.dp(12),0,a.dp(12));
        parent.addView(nativeSlot,lp);loadNative();
    }
    private void loadNative(){
        if(!ready||dead||nativeSlot==null||nativeAd!=null)return;
        final FrameLayout slot=nativeSlot;final int g=generation;
        new AdLoader.Builder(a,NATIVE).forNativeAd(ad->{
            if(dead||g!=generation||slot!=nativeSlot){ad.destroy();return;}
            if(nativeAd!=null)nativeAd.destroy();nativeAd=ad;
            NativeAdView view=new NativeAdView(a);
            LinearLayout box=a.vertical();box.setPadding(a.dp(14),a.dp(12),a.dp(14),a.dp(12));box.setBackground(a.outlined(a.card,a.border(),16));
            TextView attribution=a.label(a.tr("Advertisement","إعلان"),13,a.muted);
            box.addView(attribution);
            TextView title=a.heading(ad.getHeadline()==null?"":ad.getHeadline(),18);box.addView(title);view.setHeadlineView(title);
            MediaView media=new MediaView(a);box.addView(media,new LinearLayout.LayoutParams(-1,a.dp(180)));view.setMediaView(media);
            if(ad.getMediaContent()!=null)media.setMediaContent(ad.getMediaContent());else media.setVisibility(View.GONE);
            TextView body=a.label(ad.getBody()==null?"":ad.getBody(),16,a.fg);box.addView(body);view.setBodyView(body);if(ad.getBody()==null)body.setVisibility(View.GONE);
            TextView advertiser=a.label(ad.getAdvertiser()==null?"":ad.getAdvertiser(),13,a.muted);box.addView(advertiser);view.setAdvertiserView(advertiser);if(ad.getAdvertiser()==null)advertiser.setVisibility(View.GONE);
            Button cta=new Button(a);cta.setText(ad.getCallToAction()==null?"":ad.getCallToAction());cta.setTextSize(17);box.addView(cta);view.setCallToActionView(cta);if(ad.getCallToAction()==null)cta.setVisibility(View.GONE);
            view.addView(box,new FrameLayout.LayoutParams(-1,-2));
            AdChoicesView choices=new AdChoicesView(a);FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);view.addView(choices,cp);view.setAdChoicesView(choices);
            view.setNativeAd(ad);slot.removeAllViews();slot.addView(view,new FrameLayout.LayoutParams(-1,-2));slot.setVisibility(View.VISIBLE);
        }).withAdListener(new AdListener(){@Override public void onAdFailedToLoad(LoadAdError e){if(g==generation&&slot==nativeSlot)slot.setVisibility(View.GONE);}})
        .withNativeAdOptions(new NativeAdOptions.Builder().build()).build().loadAd(new AdRequest.Builder().build());
    }
    private void preload(){
        if(!ready||dead||loading||full!=null)return;loading=true;
        InterstitialAd.load(a,INTERSTITIAL,new AdRequest.Builder().build(),new InterstitialAdLoadCallback(){
            @Override public void onAdLoaded(InterstitialAd ad){loading=false;if(!dead)full=ad;}
            @Override public void onAdFailedToLoad(LoadAdError e){loading=false;full=null;}
        });
    }
    // Only explicit navigation between non-reader sections; never delay reading.
    void transition(Runnable action){
        transitions++;
        if(dead||showing||full==null||transitions<6||SystemClock.elapsedRealtime()-lastShow<90000){action.run();preload();return;}
        InterstitialAd ad=full;full=null;showing=true;transitions=0;lastShow=SystemClock.elapsedRealtime();
        ad.setFullScreenContentCallback(new FullScreenContentCallback(){
            private boolean done;
            private void finish(){if(done)return;done=true;showing=false;if(!dead&&!a.isFinishing()){action.run();preload();}}
            @Override public void onAdDismissedFullScreenContent(){finish();}
            @Override public void onAdFailedToShowFullScreenContent(AdError e){finish();}
        });
        try{ad.show(a);}catch(RuntimeException e){showing=false;action.run();preload();}
    }
    boolean isShowing(){return showing;}
    void pause(){if(banner!=null)banner.pause();}
    void resume(){if(banner!=null)banner.resume();preload();}
    void destroy(){dead=true;clearScreen();full=null;}
}
