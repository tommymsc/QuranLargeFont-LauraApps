package com.lauraapps.quranlargefont;

/** Monotonic timestamps. App Open has a single opportunity per foreground transition. */
final class OpenPolicy {
    static final long START_MS=12000L, AWAY_MS=5000L, GAP_MS=120000L;
    static final long MAX_START_MS=START_MS;
    static long requestDeadline(long start,long deadline,long now){
        return Math.min(deadline,start+MAX_START_MS);
    }
    static boolean fresh(long now,long sent){
        return now>=sent && now-sent<4*60*60*1000L;
    }
    static boolean spaced(long now,long previous){
        return previous<=0 || previous>now || now-previous>=GAP_MS;
    }
    static boolean returning(long now,long stopped,long previous,boolean eligible){
        return eligible && stopped>=0 && now-stopped>=AWAY_MS && spaced(now,previous);
    }
    static boolean startup(boolean launcher,long now,long previous){
        return launcher && spaced(now,previous);
    }
}
