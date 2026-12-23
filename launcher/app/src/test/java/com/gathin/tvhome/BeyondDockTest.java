package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertTrue;

public class BeyondDockTest {
    @Test public void streamingIncludesUnrecognizedMedia() {
        assertTrue(BeyondDock.rank("com.netflix.ninja", false) < BeyondDock.rank("other", true));
        assertTrue(BeyondDock.rank("other", true) < BeyondDock.rank(BeyondDock.PORTAL, false));
    }

    @Test public void rokuStreamsEvenWithoutVideoCategory() {
        assertTrue(BeyondDock.rank("com.roku.web.trc", false) < 100);
    }

    @Test public void browserLeadsUtilitiesEvenWithMediaClassification() {
        assertTrue(BeyondDock.rank(BeyondDock.PORTAL, true) < BeyondDock.rank("com.android.vending", false));
        assertTrue(BeyondDock.rank("com.android.tv.settings", false) < BeyondDock.rank("other", false));
    }
}
