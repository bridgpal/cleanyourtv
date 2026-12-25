package com.gathin.tvhome;

import static java.lang.Math.*;

/** A small, opaque texture. All drawing happens on the wallpaper decoder thread. */
final class DayNightWallpaper {
    static final String CHOICE = "liquid_aurora";
    static final String DUSK = "Dusk Dunes", GRAPHITE = "Graphite Dunes";
    static final String LIQUID = "Liquid", AURORA = "Aurora";

    static boolean dunes(String value) {
        return WallpaperRotation.CHOICE_NONE.equals(value) || DUSK.equals(value) || GRAPHITE.equals(value);
    }

    static boolean animated(String value) {
        return LIQUID.equals(value) || AURORA.equals(value) || MotionScene.matches(value);
    }

    static String fixedChoice(String value, int hour) {
        return CHOICE.equals(value) ? (evening(hour) ? AURORA : LIQUID) : value;
    }

    static boolean night(String value, int hour) {
        if (GRAPHITE.equals(value) || AURORA.equals(value) || MotionScene.matches(value)) return true;
        if (DUSK.equals(value) || LIQUID.equals(value)) return false;
        return evening(hour);
    }

    static final int W = 320, H = 180;
    final int[] pixels = new int[W * H];
    private final float[] glow = new float[1025];

    DayNightWallpaper() {
        for (int i = 0; i < glow.length; i++) glow[i] = (float) exp(-i / 128.0);
    }

    static android.graphics.Bitmap preview(boolean night) {
        DayNightWallpaper renderer = new DayNightWallpaper();
        renderer.draw(night, 0);
        android.graphics.Bitmap sample = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888);
        sample.setPixels(renderer.pixels, 0, W, 0, 0, W, H);
        if (night) SceneDetails.skyline(new android.graphics.Canvas(sample));
        return sample;
    }

    static boolean evening(int hour) { return hour < 6 || hour >= 17; }

    private double bell(double distance, int spread) {
        return glow[min(1024, (int) (distance * distance * spread * 128))];
    }

    private static int rgb(double r, double g, double b) {
        return 0xff000000 | min(255, (int) r) << 16 | min(255, (int) g) << 8 | min(255, (int) b);
    }

    void draw(boolean night, double seconds) {
        double phase = seconds * (night ? .812 : .52);
        if (Native.available && renderMotion(pixels, (float) (phase % (200 * PI)), night)) return;
        if (night) aurora(phase);
        else liquid(phase);
    }

    private void liquid(double t) {
        for (int i = 0; i < W; i++) {
            double x = i / (double) W;
            double u = .59 + .21*sin(x*5+t*.47) + .12*cos(x*7-t*.28);
            double v = .62 + .25*cos(x*4.5-t*.41) + .08*sin(10*x+t*.31);
            double m = .43 + .34*cos(3*x+t*.34);
            double mix = .5 + .5*sin(4*x+t*.28);
            for (int j = 0; j < H; j++) {
                double y = j / (double) H;
                double d = y-u+.09*sin(y*6+x*4+t*.5);
                double f = bell(d,12), g = bell(y-v,22), l = bell(d,200)*.6, r = bell(y-m,10)*x;
                double shade = min(1, .38 + y*1.95) * (1 - .26*y);
                pixels[j*W+i] = rgb((16+f*(70+105*mix)+g*58+r*92+l*61)*shade,
                        (19+f*38+g*41+r*85+l*70+20*y)*shade,
                        (58+f*(142-104*mix)+g*53+r*80+l*68+48*y)*shade);
            }
        }
    }

    private static double curtain(double d) {
        if (d < -4 || d > 74) return 0;
        double fade = 1 - max(0,d)/74;
        return min(1,(d+4)/6) * fade * fade;
    }

    private static native boolean renderMotion(int[] pixels, float phase, boolean night);

    private static final class Native {
        static final boolean available = load();
        private static boolean load() {
            try {
                System.loadLibrary("motion");
                return true;
            } catch (UnsatisfiedLinkError missing) {
                return false;
            }
        }
    }

    static boolean nativeMotion() { return Native.available; }

    private void aurora(double t) {
        for (int i = 0; i < W; i++) {
            double x = i / (double) W;
            double fold = 10*sin(13*x-.41*t)+2.7*cos(31*x+.5*t);
            double green = 82+22*sin(6*x+.33*t+1)+fold;
            double blue = 68+22*sin(6*x+.33*t)+fold;
            double rays = .55+.18*cos(x*13-t*.4)+.13*sin(x*47+t*.9)+.06*sin(i*2+t);
            for (int j = 0; j < H; j++) {
                int p = j*W+i;
                double a = curtain(green-j)*rays, b = curtain(blue-j)*rays, y = j/145.0;
                pixels[p] = rgb(4+34*y*y+52*a+103*b,7+56*y+255*a+92*b,
                        28+72*y+177*a+255*b);
            }
        }
    }
}
