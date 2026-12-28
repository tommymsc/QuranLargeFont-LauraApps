package com.lauraapps.quranlargefont;

import org.junit.Test;
import static org.junit.Assert.*;

public class OpenPolicyTest {
    @Test public void firstLaunchStillRespectsConsentWindowTimeout(){
        assertTrue(OpenPolicy.startup(true,50,0));
        long deadline=50+OpenPolicy.START_MS;
        assertEquals(deadline,OpenPolicy.requestDeadline(50,deadline,deadline+1));
        assertFalse(OpenPolicy.startup(true,100,50));
    }
    @Test public void moreTimeOnlyForRequestsBeforeCutoff(){
        assertEquals(8100,OpenPolicy.requestDeadline(100,4100,4099));
        assertEquals(4100,OpenPolicy.requestDeadline(100,4100,4100));
        assertEquals(8100,OpenPolicy.requestDeadline(100,8100,7000));
        assertEquals(600,OpenPolicy.requestDeadline(100,600,101));
    }
    @Test public void neverReuseExpiredOrInvalidCache(){
        assertTrue(OpenPolicy.fresh(14400099,100));
        assertFalse(OpenPolicy.fresh(14400100,100));
        assertFalse(OpenPolicy.fresh(99,100));
    }
    @Test public void firstLauncherStartIsEligible(){
        assertTrue(OpenPolicy.startup(true,100,0));
        assertFalse(OpenPolicy.startup(false,200000,0));
        assertTrue(OpenPolicy.startup(true,200000,0));
    }
    @Test public void fullscreenGapAppliesAcrossLaunches(){
        assertFalse(OpenPolicy.startup(true,219999,100000));
        assertTrue(OpenPolicy.startup(true,220000,100000));
        assertTrue(OpenPolicy.startup(true,100,300000)); // clock reset at reboot
    }
    @Test public void genuineReturnWithReadyCacheOnly(){
        assertFalse(OpenPolicy.returning(200000,-1,0,true));
        assertFalse(OpenPolicy.returning(200000,100000,0,false));
        assertFalse(OpenPolicy.returning(200000,140001,0,true));
        assertTrue(OpenPolicy.returning(200000,140000,0,true));
        assertFalse(OpenPolicy.returning(200000,140000,80001,true));
        assertTrue(OpenPolicy.returning(200000,140000,80000,true));
    }
}
