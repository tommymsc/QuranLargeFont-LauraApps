package com.lauraapps.quranlargefont;

/** Lazos 2.3.18. Count deliberate section changes per activity, not taps or ad requests. */
final class CategoryAdGate {
    static final long EXPIRY=3300000L;
    private final long started;
    private int count, shown;
    private long last;
    CategoryAdGate(long started,long previous){
        this.started=started;
        last=previous>started?0:previous;
    }
    static long retryDelay(int failures){
        return Math.min(180000L,15000L << Math.min(4,Math.max(0,failures-1)));
    }
    void visit(){count=Math.min(2,count+1);}
    boolean shouldPreload(){return count>=1 && shown<3;}
    boolean eligible(long now){
        return shouldPreload() && count>=2 && now-started>=45000L
                && (last==0 || now-last>=75000L);
    }
    void fullscreen(long now){last=now;}
    void shown(long now){shown++;count=0;last=now;}
    int count(){return count;}
    long last(){return last;}
}
