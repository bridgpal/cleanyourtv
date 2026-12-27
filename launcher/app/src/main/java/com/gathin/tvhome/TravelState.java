package com.gathin.tvhome;

/** Main-thread state for the travel line. All deadlines use elapsed time, even before clock sync. */
final class TravelState {
    enum Link { OFFLINE, PORTAL, ONLINE }

    static final long FRESH = 30 * 60_000L;
    private static final long[] RETRIES = {15_000, 30_000, 60_000, 120_000, 300_000};

    private long network;
    private Link link;
    private int generation;
    private int failures;
    // The network worker checks this token between the two HTTP requests.
    private volatile int inFlight;
    private boolean zoneConfirmed;
    private long next;
    private String conditions = "";

    static Link classify(boolean validated, boolean portal) {
        if (portal) return Link.PORTAL;
        return validated ? Link.ONLINE : Link.OFFLINE;
    }

    boolean observe(long handle, Link connection, long now) {
        if (network == handle && link == connection) return false;
        cancel();
        network = handle;
        link = connection;
        conditions = "";
        zoneConfirmed = false;
        failures = 0;
        // Allow Wi-Fi a moment to validate on wake. A confirmed portal should show immediately.
        next = link == Link.OFFLINE ? now + 3_000 : 0;
        return true;
    }

    void restore(String line, long until) {
        if (link == Link.ONLINE && !line.isEmpty()) {
            zoneConfirmed = true;
            conditions = line;
            next = until;
        }
    }

    void cancel() {
        inFlight = 0;
    }

    void clockChanged() {
        // The first TLS request can fail while Android still has the firmware build date.
        if (failures > 0) next = 0;
    }

    long waitMillis(long now) {
        if (inFlight != 0 || link == Link.PORTAL) return -1;
        if (next > now) return next - now;
        return link == Link.ONLINE ? 0 : -1;
    }

    int begin() {
        inFlight = ++generation;
        return inFlight;
    }

    boolean pending(int request) {
        return inFlight == request;
    }

    void confirmZone() {
        zoneConfirmed = true;
    }

    long finish(String line, long now) {
        inFlight = 0;
        conditions = line;
        if (line.isEmpty()) {
            next = now + RETRIES[failures];
            if (failures < RETRIES.length - 1) failures++;
        } else {
            next = now + FRESH;
            failures = 0;
        }
        return next;
    }

    String line(long now, boolean clockSynced, String zone) {
        String hint = clockSynced ? zone + " (last known)" : "Time unverified";
        if (link == Link.PORTAL) return "Sign in to hotel Wi-Fi  ·  " + hint;
        if (link == Link.OFFLINE) return now < next ? "" : "Offline  ·  " + hint;
        if (!zoneConfirmed) return hint;
        if (failures > 0) return clockSynced ? "Weather unavailable" : hint;
        if (conditions.isEmpty() || now >= next) return clockSynced ? "" : hint;
        return clockSynced ? conditions : conditions + "  ·  " + hint;
    }
}
