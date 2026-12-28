package com.lauraapps.quranlargefont;

/** Monotonic timestamps. App Open has a single opportunity per foreground transition. */
final class OpenPolicy {
    static final long START_MS=4000L, AWAY_MS=60000L, GAP_MS=120000L;
    static final long MAX_START_MS=8000L;
    // A request already in progress may use the remaining cold-start budget.
    // Never renew a deadline on a return, retry or a recreated screen.
    static long requestDeadline(long start,long deadline,long now){
        if(now<deadline && deadline==start+START_MS)return start+MAX_START_MS;
        return deadline;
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
    static boolean startup(boolean launcher,boolean known,long now,long previous){
        return launcher && known && spaced(now,previous);
    }
}
