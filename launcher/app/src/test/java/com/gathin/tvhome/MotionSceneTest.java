package com.gathin.tvhome;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class MotionSceneTest {
    @Test public void matchesPortableFramesAndPreservesSeeds() {
        String[] scenes = {"Neon Harbor", "Marine Reef", "Night Train", "Afterglow"};
        for (int id = 0; id < scenes.length; id++) {
            float[] reference = new float[4096];
            MotionScene.initialize(reference, scenes[id]);
            float[] frame = reference.clone();
            float[] initial = reference.clone();
            for (double time : new double[]{0, 0.125, 3.75, 900.125, 604800.5}) {
                MotionScene.portable(reference, id, time);
                if (BuildConfig.RUST_MOTION) assertTrue(DayNightWallpaper.renderScene(frame, id, time));
                else MotionScene.portable(frame, id, time);
                assertArrayEquals(scenes[id] + " at " + time, reference, frame, 0.02f);
                assertFalse(Arrays.equals(initial, frame));
                for (int j = 4096-1920; j < frame.length; j++) assertEquals(initial[j], frame[j], 0);
            }
        }
    }

    @Test public void rejectsInvalidNativeInput() {
        if (!BuildConfig.RUST_MOTION) return;
        assertFalse(DayNightWallpaper.renderScene(new float[4095], 0, 0));
        assertFalse(DayNightWallpaper.renderScene(new float[4096], 4, 0));
        assertFalse(DayNightWallpaper.renderScene(new float[4096], 1, Double.NaN));
    }
}
