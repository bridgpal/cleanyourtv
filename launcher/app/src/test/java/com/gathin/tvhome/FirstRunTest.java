package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class FirstRunTest {
    @Test public void newInstallKeepsPresetAcrossRestarts() {
        assertTrue(Config.useBundledPreset(false, true, false));
        assertTrue(Config.useBundledPreset(false, false, true));
        assertTrue(BuildConfig.CHROMECAST_PRESET.contains("\"wallpaper_choice\":\"Aurora\""));
        assertTrue(BuildConfig.CHROMECAST_PRESET.contains("\"columns\":6"));
        assertTrue(BuildConfig.CHROMECAST_PRESET.contains("\"launcher_settings_button\":false"));
    }

    @Test public void existingInstallationOrExplicitConfigWins() {
        assertFalse(Config.useBundledPreset(false, false, false));
        assertFalse(Config.useBundledPreset(true, false, true));
        assertFalse(Config.useBundledPreset(true, true, false));
    }
}
