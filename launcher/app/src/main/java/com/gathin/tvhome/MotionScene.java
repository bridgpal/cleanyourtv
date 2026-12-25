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

    private final String name;
    private final Bitmap base, sprites;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect src = new Rect(), dest = new Rect();
    private final float[] lines, seeds;

    private MotionScene(String name, Bitmap base, Bitmap sprites) {
        this.name = name;
        this.base = base;
        this.sprites = sprites;
        // Precompute particle positions and phases once per scene.
        int count = REEF.equals(name) ? 0 : TRAIN.equals(name) ? 320 : 4 * 480;
        lines = new float[count];
        seeds = new float[count];
        Random rng = new Random(731);
        for (int i = 0; i < seeds.length; i++) seeds[i] = rng.nextFloat();
        if (SUNSET.equals(name)) {
            for (int i = 0; i < count; i += 4) {
                float z = seeds[i] * seeds[i];
                float x = 797 + (seeds[i+1] + seeds[i+2] + seeds[i+3] - 1.5f) * (52 + 115 * z);
                lines[i+1] = lines[i+3] = 358 + z * 170;
                seeds[i] = x;
                seeds[i+1] = 1 + seeds[i+1] * (5 + 9 * z);
                seeds[i+2] = (float) Math.sin(i);
                seeds[i+3] = (float) Math.cos(i);
            }
        }
    }

    void draw(Canvas canvas, double t) {
        int save = canvas.save();
        canvas.scale(canvas.getWidth() / (float) WIDTH, canvas.getHeight() / (float) HEIGHT);
        dest.set(0, 0, WIDTH, HEIGHT);
        paint.setColor(0xffffffff);
        canvas.drawBitmap(base, null, dest, paint);
        if (HARBOR.equals(name)) harbor(canvas, t);
        else if (TRAIN.equals(name)) train(canvas, t);
        else if (REEF.equals(name)) reef(canvas, t);
        else sunset(canvas, t);
        canvas.restoreToCount(save);
    }

    private void harbor(Canvas c, double t) {
        // Displace just the reflected strip. Each row reuses the same cached texture.
        int factor = WIDTH / base.getWidth();
        for (int y = 376; y < 548; y += 4) {
            int offset = (int) ((Math.sin(y * 13.7 + t * 1.8) + Math.sin(y * .42 - t)) * (y - 350) * .04);
            src.set(0, y / factor, base.getWidth(), (y + 4) / factor);
            dest.set(offset - 16, y, WIDTH + offset + 16, y + 4);
            c.drawBitmap(base, src, dest, paint);
        }
        for (int i = 0; i < 46; i++) {
            int side = i % 2 == 0 ? 1 : -1;
            float x = (float) ((seeds[i] * WIDTH + (t * (42 + i % 9)) * side % WIDTH + WIDTH) % WIDTH);
            float y = 313 + x * .0055f + side * 1.6f;
            paint.setColor(side > 0 ? 0x52ff3761 : 0x48fff1a1);
            c.drawCircle(x, y, 4, paint);
            paint.setColor(side > 0 ? 0xffff4871 : 0xfffff5c2);
            c.drawRect(x - 2, y - 1, x + 3, y + 1, paint);
        }
        for (int i = 0; i < lines.length; i += 4) {
            double v = t * (196 + seeds[i] * 260);
            float x = (float) ((seeds[i + 1] * 1300 + 1300 - v * .21 % 1300) % 1300);
            float y = (float) ((seeds[i + 2] * 764 + v) % 764 - 40);
            float len = 6 + seeds[i] * 22;
            lines[i] = x;
            lines[i+1] = y;
            lines[i+2] = x - len * .21f;
            lines[i+3] = y + len;
        }
        paint.setStrokeWidth(1);
        paint.setColor(0x438bdfff);
        c.drawLines(lines, paint);
    }

    private void train(Canvas c, double t) {
        int save = c.save();
        c.clipRect(62, 328, 1214, 372);
        c.translate((float) ((t * 40 + 1035) % 2030) - 683, 329);
        dest.set(0, 0, 624, 42);
        c.drawBitmap(sprites, null, dest, paint);
        c.restoreToCount(save);
        for (int i = 0; i < 320; i += 2) {
            lines[i] = (float) ((seeds[i] * WIDTH + t * 8 + 10 * Math.sin(i + t * .36) + WIDTH) % WIDTH);
            lines[i+1] = (float) ((seeds[i+1] * HEIGHT + t * (10 + i % 9)) % HEIGHT);
        }
        paint.setColor(0xaccde7ff);
        paint.setStrokeWidth(1.7f);
        c.drawPoints(lines, 0, 160, paint);
        paint.setStrokeWidth(2.7f);
        c.drawPoints(lines, 160, 160, paint);
    }

    // Species, horizontal centre, depth, range, starting angle, scale and orbit duration.
    private static final float[][] FISH = {
        {0,748,342,435,5.89f,.82f,68}, {3,750,169,487,2.81f,.65f,53},
        {3,781,203,498,2.68f,.55f,56}, {3,660,204,405,2.84f,.46f,54},
        {4,632,304,518,6.45f,1.12f,52}, {1,710,364,473,2.62f,1.24f,69},
        {0,660,201,525,3.37f,1.28f,77}, {2,541,429,438,6.2f,1.57f,71}
    };

    private void reef(Canvas c, double t) {
        int w = sprites.getWidth() / 10, h = sprites.getHeight() / 5;
        dest.set(-80, -56, 80, 56);
        for (int j = 0; j < FISH.length; j++) {
            float[] f = FISH[j];
            double a = f[4] + 2 * Math.PI * t / f[6] + .033 * Math.sin(.53 * t + j);
            double b = t * .32 + j * 4.1, d = Math.cos(a);
            float s = f[5] * (float) (1 - .085 * Math.sin(a));
            int frame = (int) (t * (f[0] == 3 ? 8 : 6) + j) % 10;
            int row = (int) f[0];
            src.set(frame * w, row * h, (frame + 1) * w, (row + 1) * h);
            int save = c.save();
            c.translate(f[1] + f[3] * (float) Math.sin(a),
                    f[2] + (float) (Math.sin(b) * 18 + Math.sin(.137 * t + j) * 22));
            c.rotate((float) (6 * Math.cos(b) * d));
            c.scale(s * (float) Math.copySign(Math.max(.18, Math.abs(d) / Math.sqrt(d*d + .04)), d), s);
            paint.setAlpha(j < 4 ? 189 : 255);
            c.drawBitmap(sprites, src, dest, paint);
            c.restoreToCount(save);
        }
    }

    private void sunset(Canvas c, double t) {
        float sin = (float) Math.sin(t * 1.7), cos = (float) Math.cos(t * 1.7);
        for (int i = 0; i < lines.length; i += 4) {
            float glint = cos * seeds[i+2] + sin * seeds[i+3];
            float w = (1 + glint) * seeds[i+1];
            float x = seeds[i] + glint * 6;
            lines[i] = x - w;
            lines[i+2] = x + w;
        }
        paint.setColor(0x6afff7bf);
        paint.setStrokeWidth(1.45f);
        c.drawLines(lines, paint);
        paint.setColor(0xff37223b);
        paint.setStrokeWidth(1.9f);
        for (int i = 0; i < 7; i++) {
            float x = (float) ((218 + i*27 + t*10) % 1520) - 120;
            float y = (float) (213 + Math.sin(i*2.3)*13 - i*3 + 6*Math.sin(.34*t+i*.9));
            float wing = (float) Math.sin(2.6*t+i)*3.5f;
            float s = 5+i%3*1.6f;
            c.drawLine(x-s,y+wing,x,y+2,paint);
            c.drawLine(x,y+2,x+s,y+wing,paint);
        }
    }
}
