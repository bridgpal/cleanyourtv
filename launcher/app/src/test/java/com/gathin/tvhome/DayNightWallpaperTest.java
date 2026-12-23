package com.gathin.tvhome;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class DayNightWallpaperTest {
    @Test public void switchesAtLocalSixAndSeventeen() {
        for (int hour = 0; hour < 24; hour++)
            assertEquals(hour < 6 || hour >= 17, DayNightWallpaper.evening(hour));
    }

    @Test public void fixedScenesIgnoreLocalTimeAndReplacePictures() {
        for (String scene : Arrays.asList("Liquid", "Aurora", "Dusk Dunes", "Graphite Dunes")) {
            assertTrue(WallpaperRotation.chosen(Collections.emptyList(), null, scene).isEmpty());
            for (int h = 0; h < 24; h++) {
                assertEquals(scene.equals("Aurora") || scene.equals("Graphite Dunes"),
                        DayNightWallpaper.night(scene, h));
                assertEquals(DayNightWallpaper.evening(h), DayNightWallpaper.night("none", h));
                assertEquals(DayNightWallpaper.evening(h), DayNightWallpaper.night("liquid_aurora", h));
            }
        }
    }

    @Test public void replacesPhotoRotation() {
        assertTrue(WallpaperRotation.chosen(Collections.emptyList(), null, DayNightWallpaper.CHOICE).isEmpty());
        assertFalse(WallpaperRotation.randomChoice(DayNightWallpaper.CHOICE));
    }

    @Test public void bothScenesMoveAndCoverTheScreen() {
        DayNightWallpaper renderer = new DayNightWallpaper();
        renderer.draw(false, 0);
        int[] day = renderer.pixels.clone();
        renderer.draw(false, 2);
        assertFalse(Arrays.equals(day, renderer.pixels));
        renderer.draw(true, 0);
        int[] night = renderer.pixels.clone();
        assertFalse(Arrays.equals(day, night));
        renderer.draw(true, 2);
        assertFalse(Arrays.equals(night, renderer.pixels));
        for (int p : day) assertEquals(255, p >>> 24);
        for (int p : night) assertEquals(255, p >>> 24);
    }
}
