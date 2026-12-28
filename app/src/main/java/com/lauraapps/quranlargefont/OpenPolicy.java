package com.lauraapps.quranlargefont;

/** Monotonic timestamps. App Open has a single opportunity per foreground transition. */
final class OpenPolicy {
    static final long START_MS=4000L, AWAY_MS=60000L, GAP_MS=120000L;
    static boolean spaced(long now,long previous){
        return previous<=0 || previous>now || now-previous>=GAP_MS;
    }
    static boolean returning(long now,long stopped,long previous,boolean eligible){
        return eligible && stopped>=0 && now-stopped>=AWAY_MS && spaced(now,previous);
    }
    static boolean startup(boolean launcher,boolean known,long now,long previous){
        return launcher && known && spaced(now,previous);
    }
}
