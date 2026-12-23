package com.gathin.tvhome;

import static org.junit.Assert.*;
import org.junit.Test;

public class WallpaperToneTest {
    @Test public void lightSkyAndDarkGround() {
        WallpaperTone t = new WallpaperTone((x,y) -> y < 175 ? 0xffeeeeee : 0xff111111, 1920,1080,1920,1080);
        assertTrue(t.clock && t.date && t.controls);
        assertFalse(t.weather || t.dock);
    }

    @Test public void oppositeCornersAndBrightGround() {
        WallpaperTone t = new WallpaperTone((x,y) -> x > 1400 || y > 700 ? -1 : 0, 1920,1080,1920,1080);
        assertTrue(t.controls && t.dock);
        assertFalse(t.clock || t.date || t.weather);
    }

    @Test public void ignoresCroppedSkyAndIsolatedStars() {
        WallpaperTone t = new WallpaperTone((x,y) -> y < 700 || x % 19 == 0 ? -1 : 0, 1920,2600,1920,1080);
        assertFalse(t.clock || t.date || t.weather || t.controls || t.dock);
    }

    @Test public void saturatedGreenIsBrighterThanBlue() {
        WallpaperTone t = new WallpaperTone((x,y) -> x < 460 ? 0xff00ff00 : 0xff0000ff,1920,1080,1920,1080);
        assertTrue(t.clock);
        assertFalse(t.date);
    }
}
