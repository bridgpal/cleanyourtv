package com.gathin.tvhome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class TravelHeaderTest {
    @Test public void cachedConditionsAreScopedToBootAndNetwork() {
        assertTrue(TravelHeader.fresh(2, 2, 31, 31, 90, 100));
        assertFalse(TravelHeader.fresh(2, 2, 31, 31, 100, 100));
        assertFalse(TravelHeader.fresh(2, 2, 31, 31, 101, 100));
        assertFalse(TravelHeader.fresh(3, 2, 31, 31, 10, 100));
        assertFalse(TravelHeader.fresh(-1, -1, 31, 31, 10, 100));
        assertFalse(TravelHeader.fresh(2, 2, 32, 31, 10, 100));
    }
}
