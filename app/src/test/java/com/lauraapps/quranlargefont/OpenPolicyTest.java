package com.lauraapps.quranlargefont;

import org.junit.Test;
import static org.junit.Assert.*;

public class OpenPolicyTest {
    @Test public void launchRequiresReturningUserAndLauncher(){
        assertFalse(OpenPolicy.startup(true,false,200000,0));
        assertFalse(OpenPolicy.startup(false,true,200000,0));
        assertTrue(OpenPolicy.startup(true,true,200000,0));
    }
    @Test public void fullscreenGapAppliesAcrossLaunches(){
        assertFalse(OpenPolicy.startup(true,true,219999,100000));
        assertTrue(OpenPolicy.startup(true,true,220000,100000));
        assertTrue(OpenPolicy.startup(true,true,100,300000)); // clock reset at reboot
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
