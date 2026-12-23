package com.gathin.tvhome;

/** Sample the visible center crop once, before the wallpaper moves to GPU memory. */
final class WallpaperTone {
    interface Pixels { int at(int x, int y); }

    final boolean clock, date, weather, controls, dock;

    WallpaperTone(Pixels pixels, int width, int height, int screenWidth, int screenHeight) {
        double scale = Math.min((double) width / screenWidth, (double) height / screenHeight);
        double w = screenWidth * scale, h = screenHeight * scale;
        Pixels visible = (x, y) -> pixels.at((int) ((width - w) / 2 + x * w / 1920),
                (int) ((height - h) / 2 + y * h / 1080));
        clock = bright(visible, 110, 74, 435, 163);
        date = bright(visible, 480, 91, 955, 145);
        weather = bright(visible, 110, 185, 440, 225);
        controls = bright(visible, 1510, 70, 1815, 165);
        dock = bright(visible, 50, 785, 1870, 1013);
    }

    // Weight the majority of the region more than isolated highlights.
    private static boolean bright(Pixels pixels, int left, int top, int right, int bottom) {
        int score = 0;
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 24; col++) {
                int color = pixels.at(left + (2 * col + 1) * (right - left) / 48,
                        top + (2 * row + 1) * (bottom - top) / 16);
                double luminance = .2126 * linear(color >> 16 & 255)
                        + .7152 * linear(color >> 8 & 255) + .0722 * linear(color & 255);
                score += Math.max(-32, Math.min(32, (int) ((luminance - .20) * 320)));
            }
        }
        return score > 0;
    }

    private static double linear(int channel) {
        double v = channel / 255.0;
        return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4);
    }
}
