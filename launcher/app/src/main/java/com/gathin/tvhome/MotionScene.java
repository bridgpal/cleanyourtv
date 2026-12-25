package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import java.io.File;
import java.util.Random;

/** Optional local artwork. Created and drawn only on the wallpaper worker. */
final class MotionScene {
    static final int WIDTH = 1280, HEIGHT = 720;
    static final String HARBOR = "Neon Harbor", REEF = "Marine Reef",
            TRAIN = "Night Train", SUNSET = "Afterglow";
    static final String[] NAMES = {DayNightWallpaper.LIQUID, DayNightWallpaper.AURORA,
            HARBOR, REEF, TRAIN, SUNSET};

    static boolean matches(String name) {
        return HARBOR.equals(name) || REEF.equals(name) || TRAIN.equals(name) || SUNSET.equals(name);
    }

    private static String asset(String name, boolean moving) {
        if (REEF.equals(name)) return moving ? "fish" : "reef";
        if (TRAIN.equals(name)) return moving ? "express" : "train";
        if (moving) return null;
        return HARBOR.equals(name) ? "harbor" : "sunset";
    }

    private static File file(File dir, String stem) {
        return new File(dir, "motion/" + stem + ".webp");
    }

    static boolean installed(File dir, String name) {
        if (!matches(name)) return true;
        String sheet = asset(name, true);
        return dir != null && file(dir, asset(name, false)).isFile()
                && (sheet == null || file(dir, sheet).isFile());
    }

    private static Bitmap read(File file, int width, int height, int sample) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        if (options.outWidth != width || options.outHeight != height) return null;
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    static MotionScene load(File dir, String name, boolean preview) {
        if (!matches(name) || !installed(dir, name)) return null;
        int sample = preview ? 4 : 1;
        Bitmap base = read(file(dir, asset(name, false)), WIDTH, HEIGHT, sample);
        if (base == null) return null;
        String sheet = asset(name, true);
        Bitmap sprites = null;
        if (sheet != null) {
            boolean fish = REEF.equals(name);
            sprites = read(file(dir, sheet), fish ? 1600 : 624, fish ? 560 : 42, preview ? 2 : 1);
            if (sprites == null) return null;
        }
        return new MotionScene(name, base, sprites);
    }

    private final Bitmap base, sprites;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect src = new Rect(), dest = new Rect();
    // Shared with scenes.rs. The last 1920 entries hold immutable particle seeds.
    private static final int SEED = 4096 - 1920;
    private final float[] frame = new float[4096];
    private final int scene;

    private MotionScene(String name, Bitmap base, Bitmap sprites) {
        this.base = base;
        this.sprites = sprites;
        scene = HARBOR.equals(name) ? 0 : REEF.equals(name) ? 1 : TRAIN.equals(name) ? 2 : 3;
        initialize(frame, name);
    }

    static void initialize(float[] frame, String name) {
        int count = REEF.equals(name) ? 0 : TRAIN.equals(name) ? 320 : 4 * 480;
        Random rng = new Random(731);
        for (int i = 0; i < count; i++) frame[SEED+i] = rng.nextFloat();
        if (SUNSET.equals(name)) {
            for (int i = 0; i < count; i += 4) {
                float z = frame[SEED+i] * frame[SEED+i];
                float x = 797 + (frame[SEED+i+1] + frame[SEED+i+2] + frame[SEED+i+3] - 1.5f) * (52 + 115 * z);
                frame[i+1] = frame[i+3] = 358 + z * 170;
                frame[SEED+i] = x;
                frame[SEED+i+1] = 1 + frame[SEED+i+1] * (5 + 9 * z);
                frame[SEED+i+2] = (float) Math.sin(i);
                frame[SEED+i+3] = (float) Math.cos(i);
            }
        }
    }

    void draw(Canvas canvas, double t) {
        if (BuildConfig.RUST_MOTION) DayNightWallpaper.renderScene(frame, scene, t);
        else portable(frame, scene, t);
        int save = canvas.save();
        canvas.scale(canvas.getWidth() / (float) WIDTH, canvas.getHeight() / (float) HEIGHT);
        dest.set(0, 0, WIDTH, HEIGHT);
        paint.setColor(0xffffffff);
        canvas.drawBitmap(base, null, dest, paint);
        if (scene == 0) harbor(canvas);
        else if (scene == 1) reef(canvas);
        else if (scene == 2) train(canvas);
        else sunset(canvas);
        canvas.restoreToCount(save);
    }

    private void harbor(Canvas c) {
        int factor = WIDTH / base.getWidth();
        for (int i = 0; i < 43; i++) {
            int y = 376 + 4*i, offset = (int) frame[1920+i];
            src.set(0, y / factor, base.getWidth(), (y + 4) / factor);
            dest.set(offset - 16, y, WIDTH + offset + 16, y + 4);
            c.drawBitmap(base, src, dest, paint);
        }
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int lane = 0; lane < 2; lane++) {
            int offset = 1963 + lane*46;
            paint.setColor(lane == 0 ? 0x52ff3761 : 0x48fff1a1);
            paint.setStrokeWidth(8);
            c.drawPoints(frame, offset, 46, paint);
            paint.setColor(lane == 0 ? 0xffff4871 : 0xfffff5c2);
            paint.setStrokeWidth(3);
            c.drawPoints(frame, offset, 46, paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeWidth(1);
        paint.setColor(0x438bdfff);
        c.drawLines(frame, 0, 1920, paint);
    }

    private void train(Canvas c) {
        int save = c.save();
        c.clipRect(62, 328, 1214, 372);
        c.translate(frame[320], 329);
        dest.set(0, 0, 624, 42);
        c.drawBitmap(sprites, null, dest, paint);
        c.restoreToCount(save);
        paint.setColor(0xaccde7ff);
        paint.setStrokeWidth(1.7f);
        c.drawPoints(frame, 0, 160, paint);
        paint.setStrokeWidth(2.7f);
        c.drawPoints(frame, 160, 160, paint);
    }

    private void reef(Canvas c) {
        int w = sprites.getWidth() / 10, h = sprites.getHeight() / 5;
        dest.set(-80, -56, 80, 56);
        for (int i = 0; i < 56; i += 7) {
            int row = (int) frame[i], col = (int) frame[i+1];
            src.set(col*w, row*h, (col+1)*w, (row+1)*h);
            int save = c.save();
            c.translate(frame[i+2], frame[i+3]);
            c.rotate(frame[i+4]);
            c.scale(frame[i+5], frame[i+6]);
            paint.setAlpha(i < 28 ? 189 : 255);
            c.drawBitmap(sprites, src, dest, paint);
            c.restoreToCount(save);
        }
    }

    private void sunset(Canvas c) {
        paint.setColor(0x6afff7bf);
        paint.setStrokeWidth(1.45f);
        c.drawLines(frame, 0, 1920, paint);
        paint.setColor(0xff37223b);
        paint.setStrokeWidth(1.9f);
        c.drawLines(frame, 1920, 56, paint);
    }

    // Compiled out of the Rust APK by R8. The same canvas code consumes both layouts.
    static void portable(float[] frame, int scene, double t) {
        if (scene == 0) {
            for (int i = 0; i < 43; i++) {
                int y = 376 + i*4;
                frame[1920+i] = (float) ((Math.sin(y * 13.7 + t * 1.8) + Math.sin(y * .42 - t)) * (y - 350) * .04);
            }
            for (int i = 0; i < 46; i++) {
                int side = i%2 == 0 ? 1 : -1;
                float x = (float) ((frame[SEED+i] * WIDTH + (t * (42 + i%9)) * side % WIDTH + WIDTH) % WIDTH);
                int offset = 1963 + (i%2)*46 + (i/2)*2;
                frame[offset] = x;
                frame[offset+1] = 313 + x * .0055f + side * 1.6f;
            }
            for (int i = 0; i < 1920; i += 4) {
                double v = t * (196 + frame[SEED+i] * 260);
                float x = (float) ((frame[SEED+i+1] * 1300 + 1300 - v * .21 % 1300) % 1300);
                float y = (float) ((frame[SEED+i+2] * 764 + v) % 764 - 40);
                float len = 6 + frame[SEED+i] * 22;
                frame[i] = x;
                frame[i+1] = y;
                frame[i+2] = x - len * .21f;
                frame[i+3] = y + len;
            }
        } else if (scene == 2) {
            frame[320] = (float) ((t * 40 + 1035) % 2030) - 683;
            for (int i = 0; i < 320; i += 2) {
                frame[i] = (float) ((frame[SEED+i] * WIDTH + t * 8 + 10 * Math.sin(i + t * .36) + WIDTH) % WIDTH);
                frame[i+1] = (float) ((frame[SEED+i+1] * HEIGHT + t * (10 + i%9)) % HEIGHT);
            }
        } else if (scene == 1) {
            for (int j = 0; j < PortableFish.DATA.length; j++) {
                float[] f = PortableFish.DATA[j];
                double a = f[4] + 2 * Math.PI * t / f[6] + .033 * Math.sin(.53 * t + j);
                double b = t * .32 + j * 4.1, d = Math.cos(a);
                float s = f[5] * (float) (1 - .085 * Math.sin(a));
                int i = j*7;
                frame[i] = f[0];
                frame[i+1] = (int) ((t * (f[0] == 3 ? 8 : 6) + j) % 10);
                frame[i+2] = f[1] + f[3] * (float) Math.sin(a);
                frame[i+3] = f[2] + (float) (Math.sin(b) * 18 + Math.sin(.137 * t + j) * 22);
                frame[i+4] = (float) (6 * Math.cos(b) * d);
                frame[i+5] = s * (float) Math.copySign(Math.max(.18, Math.abs(d) / Math.sqrt(d*d + .04)), d);
                frame[i+6] = s;
            }
        } else {
            float sin = (float) Math.sin(t * 1.7), cos = (float) Math.cos(t * 1.7);
            for (int i = 0; i < 1920; i += 4) {
                float glint = cos * frame[SEED+i+2] + sin * frame[SEED+i+3];
                float w = (1 + glint) * frame[SEED+i+1];
                float x = frame[SEED+i] + glint * 6;
                frame[i] = x - w;
                frame[i+2] = x + w;
            }
            for (int i = 0; i < 7; i++) {
                float x = (float) ((218 + i*27 + t*10) % 1520) - 120;
                float y = (float) (213 + Math.sin(i*2.3)*13 - i*3 + 6*Math.sin(.34*t+i*.9));
                float wing = (float) Math.sin(2.6*t+i)*3.5f;
                float span = 5+i%3*1.6f;
                int k = 1920 + 8*i;
                frame[k] = x-span;
                frame[k+1] = frame[k+7] = y+wing;
                frame[k+2] = frame[k+4] = x;
                frame[k+3] = frame[k+5] = y+2;
                frame[k+6] = x+span;
            }
        }
    }

    private static final class PortableFish {
        static final float[][] DATA = {
            {0,748,342,435,5.89f,.82f,68}, {3,750,169,487,2.81f,.65f,53},
            {3,781,203,498,2.68f,.55f,56}, {3,660,204,405,2.84f,.46f,54},
            {4,632,304,518,6.45f,1.12f,52}, {1,710,364,473,2.62f,1.24f,69},
            {0,660,201,525,3.37f,1.28f,77}, {2,541,429,438,6.2f,1.57f,71}
        };
    }
}
