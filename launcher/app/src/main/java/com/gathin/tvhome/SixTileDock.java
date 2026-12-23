package com.gathin.tvhome;

/** Dimensions measured relative to the visible 16:9 screen in the tvOS 27 Home reference.
 * Keep the same proportions at any output resolution, independently of Android density. */
final class SixTileDock {
    private SixTileDock() {}
    static boolean enabled(Config cfg) {
        return cfg.columns == 6 && cfg.dockRow && !cfg.singleRow && cfg.rowsBelowDock == 0
                && !cfg.alwaysShowNames && !cfg.cinematicHome && !cfg.dockTitle;
    }

    static int inset(int screenWidth) { return Math.round(screenWidth * (66f / 1920)); }
    static int width(int innerWidth) { return Math.round(innerWidth * (250f / 1788)); }
    static int height(int tileWidth) { return Math.round(tileWidth * 0.60f); }
    static int centerFromBottom(int screenHeight) { return Math.round(screenHeight * (181f / 1080)); }
    static final float ZOOM = 1.22f;
}
