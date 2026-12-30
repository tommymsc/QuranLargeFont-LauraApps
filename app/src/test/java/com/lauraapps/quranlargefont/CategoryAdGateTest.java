package com.lauraapps.quranlargefont;

import org.junit.Test;
import static org.junit.Assert.*;
public class CategoryAdGateTest {
    @Test public void retryBackoff(){
        assertEquals(15000L,CategoryAdGate.retryDelay(1));
        assertEquals(30000L,CategoryAdGate.retryDelay(2));
        assertEquals(180000L,CategoryAdGate.retryDelay(9));
    }
    @Test public void firstVisitPreloadsSecondCanShow(){
        CategoryAdGate g=new CategoryAdGate(100,0);
        assertFalse(g.shouldPreload());
        g.visit();assertTrue(g.shouldPreload());assertFalse(g.eligible(45100));
        g.visit();assertFalse(g.eligible(45099));assertTrue(g.eligible(45100));
        g.visit();assertEquals(2,g.count());
    }
    @Test public void gapFromCloseAndThreePerSession(){
        CategoryAdGate g=new CategoryAdGate(0,0);
        g.fullscreen(10000);
        for(int i=0;i<3;i++){
            long next=g.last()+75000;
            g.visit();g.visit();assertFalse(g.eligible(next-1));assertTrue(g.eligible(next));
            g.shown(next);g.fullscreen(next+3000);assertEquals(0,g.count());
        }
        g.visit();g.visit();assertFalse(g.shouldPreload());assertFalse(g.eligible(900000));
    }
}
