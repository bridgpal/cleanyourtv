package com.gathin.tvhome;

import static com.gathin.tvhome.TravelState.Link.OFFLINE;
import static com.gathin.tvhome.TravelState.Link.ONLINE;
import static com.gathin.tvhome.TravelState.Link.PORTAL;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TravelStateTest {
    private final TravelState state = new TravelState();
    private static final String WEATHER = "72°F  ·  Clear";

    @Test public void noInternetIsNotEvidenceOfAPortal() {
        assertEquals(OFFLINE, TravelState.classify(false, false));
        assertEquals(ONLINE, TravelState.classify(true, false));
        assertEquals(PORTAL, TravelState.classify(false, true));
        assertEquals(PORTAL, TravelState.classify(true, true));
    }

    @Test public void bootOfflineShowsFallbackAfterGracePeriodWithoutFetching() {
        state.observe(0, OFFLINE, 100);
        assertEquals("", state.line(101, false, "EST"));
        assertEquals(2_999, state.waitMillis(101));
        assertFalse(state.observe(0, OFFLINE, 500));
        assertEquals("Offline  ·  Time unverified", state.line(3_100, false, "EST"));
        assertEquals("Offline  ·  EST (last known)", state.line(3_100, true, "EST"));
        assertEquals(-1, state.waitMillis(3_100));
    }

    @Test public void hotelLoginBeforeDefaultRouteThenImmediateFetch() {
        state.observe(0, PORTAL, 5);
        state.restore(WEATHER, 30_000);
        assertEquals("Sign in to hotel Wi-Fi  ·  Time unverified", state.line(5, false, "EST"));
        assertEquals(-1, state.waitMillis(5));
        state.observe(10, ONLINE, 6);
        assertEquals(0, state.waitMillis(6));
        assertEquals("EST (last known)", state.line(6, true, "EST"));
        state.begin();
        state.confirmZone();
        state.finish(WEATHER, 8);
        assertEquals(WEATHER, state.line(8, true, "PST"));
        assertEquals(TravelState.FRESH, state.waitMillis(8));
    }

    @Test public void hotelSessionExpiresWithFreshWeatherAndSameHandle() {
        state.observe(7, ONLINE, 10);
        state.restore(WEATHER, 100_000);
        assertEquals(WEATHER, state.line(11, true, "PST"));
        assertFalse(state.observe(7, ONLINE, 12));
        assertEquals(99_988, state.waitMillis(12));
        state.observe(7, PORTAL, 13);
        assertEquals("Sign in to hotel Wi-Fi  ·  PST (last known)", state.line(13, true, "PST"));
        assertEquals(-1, state.waitMillis(14));
        state.observe(7, ONLINE, 15);
        assertEquals(0, state.waitMillis(15));
        assertFalse(state.line(15, true, "PST").contains(WEATHER));
    }

    @Test public void lateResultsCannotReplacePortalOrNewLocation() {
        state.observe(7, ONLINE, 1);
        int first = state.begin();
        assertEquals(-1, state.waitMillis(2));
        state.observe(7, PORTAL, 3);
        assertFalse(state.pending(first));
        state.observe(7, ONLINE, 4);
        int second = state.begin();
        state.observe(8, ONLINE, 5);
        assertFalse(state.pending(second));
        assertEquals(0, state.waitMillis(5));
        int third = state.begin();
        assertTrue(state.pending(third));
        state.cancel();
        assertFalse(state.pending(third));
        assertEquals(0, state.waitMillis(6));
    }

    @Test public void returningAfterExpiryNeverShowsOldWeatherWhileRefreshing() {
        state.observe(7, ONLINE, 10);
        state.restore(WEATHER, 100);
        state.cancel();
        assertFalse(state.observe(7, ONLINE, 150));
        assertEquals(0, state.waitMillis(150));
        assertEquals("", state.line(150, true, "PST"));
    }

    @Test public void retryIsBoundedAndReconnectBypassesBackoff() {
        state.observe(7, ONLINE, 0);
        long now = 0;
        for (int seconds : new int[]{15, 30, 60, 120, 300, 300}) {
            assertEquals(0, state.waitMillis(now));
            state.begin();
            state.finish("", now);
            assertEquals(seconds * 1_000L, state.waitMillis(now));
            now += seconds * 1_000L;
        }
        state.observe(7, OFFLINE, now - 200);
        state.observe(7, ONLINE, now - 100);
        assertEquals(0, state.waitMillis(now - 100));
        state.begin();
        state.finish("", now);
        assertEquals(15_000, state.waitMillis(now));
    }

    @Test public void clockCorrectionRetriesFailedRequestsButPreservesFreshWeather() {
        state.observe(7, ONLINE, 1);
        state.begin();
        state.confirmZone();
        state.finish("", 10);
        assertEquals("Weather unavailable", state.line(10, true, "PST"));
        state.clockChanged();
        assertEquals(0, state.waitMillis(11));
        state.begin();
        state.finish(WEATHER, 12);
        state.clockChanged();
        assertEquals(TravelState.FRESH - 1, state.waitMillis(13));
        assertEquals(WEATHER + "  ·  Time unverified", state.line(13, false, "PST"));
        assertEquals(WEATHER, state.line(13, true, "PST"));
    }
}
