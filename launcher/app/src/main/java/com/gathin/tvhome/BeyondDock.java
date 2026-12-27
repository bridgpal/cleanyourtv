package com.gathin.tvhome;

import java.util.Arrays;
import java.util.List;

/** These are ordering hints, never an allow-list. */
final class BeyondDock {
    static final String PORTAL = "com.tcl.browser";
    static final String PIPES = "io.github.thewombraider.pipestv";
    static final String SPOTIFY = "com.spotify.tv.android";
    private static final List<String> STREAMING = Arrays.asList(
            "com.netflix.ninja", SPOTIFY, "tv.pluto.android", "com.kanopy.tvapp",
            "com.stremio.one", "com.roku.web.trc", "com.apple.atve.androidtv.appletv", "com.google.android.youtube.tv",
            "com.amazon.amazonvideo.livingroom", "com.hulu.livingroomplus", "com.wbd.stream", "com.tubitv");
    private static final List<String> UTILITIES = Arrays.asList(
            PORTAL, "org.localsend.localsend_app", "com.android.vending", "flar2.homebutton",
            "com.spocky.projengmenu", "com.android.tv.settings");

    static int rank(String pkg, boolean media) {
        int index = STREAMING.indexOf(pkg);
        if (index >= 0) return index;
        index = UTILITIES.indexOf(pkg);
        if (index >= 0) return 100 + index;
        return media ? 99 : 199;
    }
}
