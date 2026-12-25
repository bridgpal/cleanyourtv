package com.gathin.tvhome;

import java.util.Arrays;
import java.io.File;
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

    @Test public void sixFixedScenesReplacePhotoRotation() {
        assertEquals(6, MotionScene.NAMES.length);
        for (String name : MotionScene.NAMES) {
            assertTrue(DayNightWallpaper.animated(name));
            assertFalse(WallpaperRotation.randomChoice(name));
            assertTrue(WallpaperRotation.chosen(Collections.singletonList(new File("pic.jpg")), null, name).isEmpty());
            assertEquals(name, DayNightWallpaper.fixedChoice(name, 5));
            assertEquals(name, DayNightWallpaper.fixedChoice(name, 15));
            assertEquals(!MotionScene.matches(name), MotionScene.installed(null, name));
        }
    }

    @Test public void onlyLegacyAnimatedPairIsMigrated() {
        assertFalse(DayNightWallpaper.animated(DayNightWallpaper.CHOICE));
        for (int h = 0; h < 24; h++) {
            assertEquals(h < 6 || h >= 17 ? "Aurora" : "Liquid",
                    DayNightWallpaper.fixedChoice(DayNightWallpaper.CHOICE, h));
            assertEquals("none", DayNightWallpaper.fixedChoice("none", h));
            assertNull(DayNightWallpaper.fixedChoice(null, h));
        }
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
