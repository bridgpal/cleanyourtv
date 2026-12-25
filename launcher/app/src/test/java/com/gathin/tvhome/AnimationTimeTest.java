package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class AnimationTimeTest {
    @Test public void ignoresTimeBehindMenusAndStreamingApps() {
        AnimationTime clock = new AnimationTime();
        clock.advance(1000);
        clock.advance(1017);
        clock.pause();
        clock.pause(); // window focus and activity pause may arrive in either order
        clock.advance(7_201_017);
        assertEquals(17, clock.elapsed);
        clock.advance(7_201_034);
        assertEquals(34, clock.elapsed);
    }

    @Test public void savedFrameSurvivesAColdReturn() {
        AnimationTime restored = new AnimationTime();
        restored.elapsed = 2200;
        restored.advance(9_000_000);
        assertEquals(2200, restored.elapsed);
        restored.advance(9_000_016);
        assertEquals(2216, restored.elapsed);
    }
}
