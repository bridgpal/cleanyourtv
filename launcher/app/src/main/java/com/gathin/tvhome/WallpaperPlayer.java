package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Displays and rotates a theme's local wallpaper images while Home is visible. */
final class WallpaperPlayer {
    private final FrameLayout root;
    private final ImageView image;
    final String choice;
    private final int boot;
    private boolean shufflePending;
    private DockBackdrop backdrop;

    void drawDockBackdrop(Canvas canvas, View grid, android.graphics.RectF bounds, android.graphics.Path shape) {
        if (android.os.Build.VERSION.SDK_INT < 31 || !canvas.isHardwareAccelerated() || current == null) return;
        if (backdrop == null) backdrop = new DockBackdrop(grid);
        backdrop.draw(canvas, image, bounds, shape);
    }

    private void resetBackdrop() {
        if (android.os.Build.VERSION.SDK_INT >= 31 && backdrop != null) {
            backdrop.node.discardDisplayList();
            backdrop.grid.invalidate();
            backdrop = null;
        }
    }

    // Record only a horizontal strip, with extra pixels for the blur kernel.
    // The changing dock ends clip the result without re-recording on focus changes.
    @androidx.annotation.RequiresApi(31)
    private static final class DockBackdrop {
        final android.graphics.RenderNode node = new android.graphics.RenderNode("Dock wallpaper");
        final View grid;
        final int[] origin = new int[2], offset = new int[2];
        int lastX, lastY, lastTop, lastHeight;
        DockBackdrop(View grid) { this.grid = grid; }

        void draw(Canvas canvas, ImageView image, android.graphics.RectF bounds, android.graphics.Path shape) {
            grid.getLocationInWindow(origin);
            image.getLocationInWindow(offset);
            int x = origin[0] - offset[0], y = origin[1] - offset[1];
            int width = grid.getWidth();
            float radius = width / 160f;
            int margin = Math.round(3 * radius);
            int top = (int) bounds.top - margin;
            int height = (int) Math.ceil(bounds.bottom) + margin - top;
            if (!node.hasDisplayList() || x != lastX || y != lastY || top != lastTop
                    || height != lastHeight || width != node.getWidth()) {
                lastX = x;
                lastY = y;
                lastTop = top;
                lastHeight = height;
                node.setPosition(0, top, width, top + height);
                node.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                        radius, radius, android.graphics.Shader.TileMode.CLAMP));
                Canvas strip = node.beginRecording();
                strip.translate(-x, -y - top);
                strip.concat(image.getImageMatrix());
                image.getDrawable().draw(strip);
                node.endRecording();
            }
            int save = canvas.save();
            canvas.clipPath(shape);
            canvas.drawRenderNode(node);
            canvas.restoreToCount(save);
        }
    }
    private final int backgroundColor;
    private final List<File> files;
    private final long interval;
    private final String order;
    private final SharedPreferences preferences;
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private final Random random = new Random();
    private final int width;
    /** config wallpaper_true_color: ARGB_8888 instead of RGB_565. */
    private final Bitmap.Config bitmapConfig;
    private final int height;
    /** wallpaper_dim as an ARGB black, painted into each picture once instead of a full-screen shade view. */
    private final int dimColor;
    /** The picture on screen, released once the next one has been drawn. */
    private Bitmap current;
    private final DayNightWallpaper motion;
    private final Bitmap texture;
    private final android.view.SurfaceView surface;
    private final android.view.SurfaceHolder lightLayer;
    private final boolean animate;
    private final SceneDetails details;
    private final Runnable changeDunes = this::updateDunes;

    private void updateDunes() {
        root.removeCallbacks(changeDunes);
        if (!active || closed) return;
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now(zone);
        boolean night = DayNightWallpaper.night(choice, now.getHour());
        details.setNight(night);
        if (!WallpaperRotation.CHOICE_NONE.equals(choice)) return;
        java.time.ZonedDateTime next = now.toLocalDate().plusDays(now.getHour() >= 17 ? 1 : 0)
                .atTime(night ? 6 : 17, 0).atZone(zone);
        root.postDelayed(changeDunes, Math.max(1, java.time.Duration.between(now, next).toMillis()));
    }
    private ZoneId zone = ZoneId.systemDefault();
    private final Runnable nextFrame = this::renderFrame;

    void setZone(ZoneId zone) {
        if (this.zone.equals(zone)) return;
        this.zone = zone;
        if (active) update();
    }

    // One frame in flight. The worker owns all decoded artwork and drawing state.
    private final boolean scenic;
    private final File sceneDir;
    private MotionScene scene;
    private Bitmap stillFrame;
    private long frameTime;
    private final AnimationTime time = new AnimationTime();
    private double seconds;
    private boolean covered;
    private WallpaperPlayer outgoing;

    // Use elapsed visible time for all six scenes. A popup takes focus without
    // pausing the Activity, so leave the last buffer on screen until it closes.
    void cover(boolean value) {
        covered = value;
        if (value) {
            time.pause();
            root.removeCallbacks(nextFrame);
        } else if (lightLayer != null && active) {
            renderFrame();
        }
    }
    private final Runnable drawFrame = this::paintFrame;
    private final Runnable finishFrame = this::presentFrame;

    private void renderFrame() {
        root.removeCallbacks(nextFrame);
        if (!active || closed || loading || covered) return;
        if (stillFrame != null) return;
        if (lightLayer != null && !lightLayer.getSurface().isValid()) {
            root.postOnAnimation(nextFrame);
            return;
        }
        loading = true;
        frameTime = android.os.SystemClock.uptimeMillis();
        time.advance(frameTime);
        seconds = time.elapsed / 1000.0;
        decoder.execute(drawFrame);
    }

    private void paintFrame() {
        if (scenic) {
            if (scene == null) scene = MotionScene.load(sceneDir, choice, false);
            if (scene == null) {
                stillFrame = DayNightWallpaper.preview(true);
                root.post(finishFrame);
                return;
            }
        } else {
            motion.draw(DayNightWallpaper.AURORA.equals(choice), animate ? seconds : 0);
            texture.setPixels(motion.pixels, 0, DayNightWallpaper.W, 0, 0, DayNightWallpaper.W, DayNightWallpaper.H);
        }
        if (lightLayer == null) {
            stillFrame = texture;
            if (scenic) {
                stillFrame = Bitmap.createBitmap(MotionScene.WIDTH, MotionScene.HEIGHT, Bitmap.Config.ARGB_8888);
                scene.draw(new Canvas(stillFrame), 0);
                scene = null;
            }
        } else if (lightLayer.getSurface().isValid()) {
            // Each surface uses only one canvas type for its entire lifetime.
            Canvas canvas = scenic ? lightLayer.lockHardwareCanvas() : lightLayer.lockCanvas();
            if (canvas != null) {
                try {
                    if (scenic) scene.draw(canvas, seconds);
                    else canvas.drawBitmap(texture, 0, 0, null);
                } finally {
                    lightLayer.unlockCanvasAndPost(canvas);
                }
            }
        }
        root.post(finishFrame);
    }

    private void presentFrame() {
        loading = false;
        if (closed) return;
        if (stillFrame != null || (lightLayer != null && lightLayer.getSurface().isValid())) retirePrevious();
        if (stillFrame != null) {
            image.setImageBitmap(stillFrame);
            if (lightLayer != null) {
                root.removeView(surface);
                root.addView(image, 0, new FrameLayout.LayoutParams(-1, -1));
            }
            return;
        }
        if (!active || covered) return;
        if (scenic || DayNightWallpaper.nativeMotion()) root.postOnAnimation(nextFrame);
        else root.postDelayed(nextFrame, Math.max(1, frameTime + 50 - android.os.SystemClock.uptimeMillis()));
    }

    private WallpaperTone tone;
    private java.util.function.Consumer<WallpaperTone> onTone;

    void observeTone(java.util.function.Consumer<WallpaperTone> listener) {
        onTone = listener;
        if (tone != null) listener.accept(tone);
    }

    boolean lightDock() { return tone != null && tone.dock; }

    private static final class Picture {
        final Bitmap bitmap;
        final WallpaperTone tone;
        Picture(Bitmap bitmap, WallpaperTone tone) {
            this.bitmap = bitmap;
            this.tone = tone;
        }
    }
    private boolean active;
    private boolean closed;
    private boolean loading;
    private String displayed = "";
    /** wallpaper_captions: the shown picture's name from wallpapers/captions.txt; null when off or there are none. */
    private final TextView caption;
    private final Map<String, String> names;
    /** The grid is scrolled away from the dock, so the caption is faded out (scrolledAway). */
    private boolean captionAway;
    /** wallpaper_moods: the collection's groups by time of day; empty rotates through all of it. */
    private final Map<String, Set<String>> moods;
    /** config.xml latitude and longitude for the sun's times, and today's {sunrise, sunset} once worked out. */
    private final String latitude, longitude;
    private LocalDate sunDay;
    private int[] sun;

    WallpaperPlayer(Context context, FrameLayout root, Config config) {
        this.root = root;
        backgroundColor = config.backgroundColor;
        files = new ArrayList<>(config.wallpapers);
        choice = context.getSharedPreferences(Config.SETTINGS_NAME, 0).getString(Config.WALLPAPER_CHOICE_KEY, null);
        boolean shuffle = WallpaperRotation.randomChoice(choice);
        boot = shuffle ? android.provider.Settings.Global.getInt(context.getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT, -1) : -1;
        interval = shuffle ? 0 : config.wallpaperRotationMinutes * 60_000L;
        bitmapConfig = config.wallpaperTrueColor ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
        // The dim is painted into the picture (decode), so no full-screen shade layer is drawn on every frame.
        dimColor = config.wallpaperDim > 0 ? (config.wallpaperDim * 255 / 100) << 24 : 0;
        order = config.wallpaperOrder;
        preferences = context.getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE);
        moods = shuffle ? Collections.emptyMap() : config.wallpaperMoods;
        if (shuffle) {
            boolean newBoot = preferences.getInt("boot", -2) != boot;
            shufflePending = WallpaperRotation.shuffleNow(choice, newBoot, preferences.getBoolean("away", false));
            preferences.edit().putInt("boot", boot).remove("away").apply();
        }
        latitude = moods.isEmpty() ? "" : context.getString(R.string.latitude);
        longitude = moods.isEmpty() ? "" : context.getString(R.string.longitude);
        // Playback state belongs to one collection. Changing the collection starts from its first
        // picture instead of resuming a filename that belonged to the previous one.
        String collection = collectionKey(files);
        if (!collection.equals(preferences.getString("collection", ""))) {
            SharedPreferences.Editor editor = preferences.edit().putString("collection", collection);
            if (shuffle) shufflePending = true;
            else editor.remove("image").remove("changed");
            editor.apply();
        }
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        width = metrics.widthPixels;
        height = metrics.heightPixels;
        image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        names = config.wallpaperCaptions && config.wallpaperEnabled && !files.isEmpty()
                ? WallpaperCaptions.read(files.get(0).getParentFile()) : Collections.emptyMap();
        caption = names.isEmpty() ? null : makeCaption(context, root);
        animate = config.animations && !config.reducedMotion;
        scenic = MotionScene.matches(choice);
        sceneDir = scenic ? Config.dir(context) : null;
        boolean animated = DayNightWallpaper.animated(choice);
        motion = animated && !scenic ? new DayNightWallpaper() : null;
        texture = motion == null ? null : Bitmap.createBitmap(DayNightWallpaper.W, DayNightWallpaper.H,
                Bitmap.Config.ARGB_8888);
        details = !scenic && (animated || DayNightWallpaper.dunes(choice))
                ? new SceneDetails(context, animated) : null;
        surface = animated && animate ? new android.view.SurfaceView(context) : null;
        lightLayer = surface == null ? null : surface.getHolder();
        if (lightLayer != null) {
            lightLayer.setFormat(android.graphics.PixelFormat.RGBA_8888);
            lightLayer.setFixedSize(scenic ? MotionScene.WIDTH : DayNightWallpaper.W,
                    scenic ? MotionScene.HEIGHT : DayNightWallpaper.H);
        }
        if (details != null || scenic) {
            if (texture != null) texture.setDensity(Bitmap.DENSITY_NONE);
            if (details != null) {
                details.setNight(DayNightWallpaper.AURORA.equals(choice));
                root.addView(details, 0, new FrameLayout.LayoutParams(-1, -1));
            }
            if (animated) root.addView(surface == null ? image : surface, 0, new FrameLayout.LayoutParams(-1, -1));
            tone = new WallpaperTone((x,y) -> 0xff101426, width, height, width, height);
        } else if (config.wallpaperEnabled && !files.isEmpty()) {
            root.addView(image, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            showFirst();
        }
    }

    /**
     * The picture Home opens with is decoded right here, on the main thread, as the single wallpaper always was:
     * Home's first frame already has it instead of drawing the plain colour and the picture popping in later.
     * Only the later changes of a rotation decode in the background.
     */
    private void showFirst() {
        String previous = preferences.getString("image", "");
        List<File> playable = playable();
        File first = shufflePending ? WallpaperRotation.pick(playable, previous, random)
                : WallpaperRotation.find(playable, previous);
        shufflePending = false;
        if (first == null) first = WallpaperRotation.pick(playable, previous, order, random);
        while (first != null) {
            Picture picture = decode(first);
            if (picture != null) {
                show(picture);
                // The picture covers the whole screen: the root's plain colour under it is overdraw.
                root.setBackground(null);
                displayed = first.getName();
                showCaption(false);
                if (!displayed.equals(previous)) {
                    preferences.edit().putString("image", displayed)
                            .putLong("changed", System.currentTimeMillis()).apply();
                }
                return;
            }
            files.remove(first);   // unreadable or over 4K: try another, or keep the plain colour
            playable = playable();
            first = WallpaperRotation.pick(playable, previous, order, random);
        }
    }

    // A stopped Home was covered by another activity. A dialog or another
    // press of Home while already here must not advance the wallpaper.
    void markAway(boolean away) {
        if (WallpaperRotation.shuffleNow(choice, false, true))
            preferences.edit().putBoolean("away", away).apply();
    }

    void start() {
        // Android may return through a different Home task. A per-scene
        // checkpoint survives both that transition and process eviction.
        if (lightLayer != null && !active)
            time.elapsed = preferences.getLong("motion:" + choice, 0);
        if (WallpaperRotation.shuffleNow(choice, false, preferences.getBoolean("away", false))) {
            shufflePending = true;
            markAway(false);
        }
        active = true;
        update();
    }

    void stop() {
        if (lightLayer != null && active)
            preferences.edit().putLong("motion:" + choice, time.elapsed).apply();
        active = false;
        time.pause();
        root.removeCallbacks(changeDunes);
        root.removeCallbacks(nextFrame);
    }

    /** Drops the wallpaper texture when Home is hidden and Android asks the process to free memory. */
    void releaseForMemoryPressure() {
        // Serialize the release with any frame still drawing. Resume decodes the scene again.
        if (scenic && !active && !closed) decoder.execute(() -> scene = null);
        if (current == null) return;
        resetBackdrop();
        image.setImageDrawable(null);
        // The renderer may still have a queued frame that references this hardware bitmap. Drop our references and
        // let Android reclaim its native buffer after rendering releases it instead of recycling it mid-frame.
        current = null;
        displayed = "";
        root.setBackgroundColor(backgroundColor);
    }

    /** The pictures the rotation picks from now: wallpaper_moods' group for the time of day, or the whole collection. */
    private List<File> playable() {
        if (moods.isEmpty()) return files;
        LocalDateTime now = LocalDateTime.now();
        if (!now.toLocalDate().equals(sunDay)) {
            sunDay = now.toLocalDate();
            sun = WallpaperMood.sun(sunDay, latitude, longitude, ZoneId.systemDefault());
        }
        return WallpaperMood.select(files, moods, WallpaperMood.timeOfDay(now.getHour() * 60 + now.getMinute(), sun[0], sun[1]));
    }

    // Keep the last wallpaper underneath Home until its replacement posts a
    // frame. Never rebuild the dock, clock or remote listeners for this swap.
    void replace(WallpaperPlayer old) {
        old.close();
        outgoing = old;
        zone = old.zone;
        if (old.onTone != null) observeTone(old.onTone);
        if (current == null) root.setBackgroundColor(backgroundColor);
        if (motion == null && !scenic) retirePrevious();
    }

    private void retirePrevious() {
        WallpaperPlayer old = outgoing;
        if (old == null) return;
        outgoing = null;
        if (old.surface != null) root.removeView(old.surface);
        if (old.details != null) root.removeView(old.details);
        root.removeView(old.image);
        if (old.caption != null) root.removeView((View) old.caption.getParent());
    }

    void close() {
        retirePrevious();
        stop();
        closed = true;
        resetBackdrop();
        decoder.shutdownNow();
    }

    void update() {
        if (DayNightWallpaper.dunes(choice)) {
            updateDunes();
            return;
        }
        if (motion != null || scenic) {
            renderFrame();
            return;
        }
        if (!active || closed || loading || files.isEmpty()) return;
        String previous = preferences.getString("image", "");
        // A picture outside the time of day's group (the group changed) is replaced at once, not after the interval.
        List<File> playable = playable();
        File selected = WallpaperRotation.find(playable, previous);
        long changed = preferences.getLong("changed", 0);
        if (shufflePending) {
            selected = WallpaperRotation.pick(playable, previous, random);
            shufflePending = false;
        } else if (selected == null || WallpaperRotation.due(changed, System.currentTimeMillis(), interval)) {
            selected = WallpaperRotation.pick(playable, previous, order, random);
        }
        if (selected == null || selected.getName().equals(displayed)) return;
        File next = selected;
        loading = true;
        decoder.execute(() -> {
            Picture picture = decode(next);
            root.post(() -> {
                loading = false;
                if (closed || !active) {
                    if (picture != null) picture.bitmap.recycle();
                    return;
                }
                if (picture == null) {
                    files.remove(next);
                    shufflePending = WallpaperRotation.randomChoice(choice);
                    Log.w("TvHome.Wallpaper", "Skipping unreadable image: " + next.getName());
                    update();
                    return;
                }
                show(picture);
                displayed = next.getName();
                showCaption(true);
                if (!displayed.equals(previous) || changed == 0) {
                    preferences.edit().putString("image", displayed)
                            .putLong("changed", System.currentTimeMillis()).apply();
                }
            });
        });
    }

    /**
     * Small light text under the top-right buttons, above everything else and never focusable. It sits a gap
     * below the buttons' row rather than flush against it; the offset is fixed, so a taller top bar (font scale,
     * an extra date line) eats into that gap — and it has to stay clear of the clock block and of the tiles.
     */
    private static TextView makeCaption(Context context, FrameLayout root) {
        float dp = context.getResources().getDisplayMetrics().density;
        TextView text = new TextView(context);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        text.setTextColor(0xD9FFFFFF);
        text.setShadowLayer(6 * dp, 0, dp, 0xCC000000);
        // Room for the shadow (6 dp of blur, 1 dp down) inside the view: Home's root, and the layer a fade draws
        // through, cut everything at the view's edges, which left a hard-edged dark box around the text. The
        // margins below take the padding back, so the text stays where it was.
        int pad = Math.round(8 * dp);
        text.setPadding(pad, pad, pad, pad);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setMaxWidth(Math.round(520 * dp) + 2 * pad);
        text.setFocusable(false);
        text.setAlpha(0f);
        try {
            text.setTypeface(UiFont.get(context, R.string.font_regular));
        } catch (Exception ignored) {
            // the system font is fine
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        params.topMargin = Math.round(137 * dp) - pad;
        params.setMarginEnd(Math.round(62 * dp) - pad);
        // In a holder of its own, so scrolling can fade it (scrolledAway) without fighting the picture-change fade.
        FrameLayout holder = new FrameLayout(context);
        holder.addView(text, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(holder, params);
        return text;
    }

    /**
     * Home scrolled away from the dock (true) or back to it (false). The caption sits on the screen, not in the
     * grid, so rows scrolled up under it would put the text over the tiles: it fades out while the grid is scrolled.
     */
    void scrolledAway(boolean away) {
        if (caption == null || away == captionAway) return;
        captionAway = away;
        View holder = (View) caption.getParent();
        holder.animate().cancel();
        holder.animate().alpha(away ? 0f : 1f).setDuration(away ? 150 : 300).start();
    }

    /** The displayed picture's name, faded across a change; a picture without a name hides the caption. */
    private void showCaption(boolean fade) {
        if (caption == null) return;
        String name = names.get(displayed);
        caption.animate().cancel();
        if (name == null) {
            caption.setAlpha(0f);
            return;
        }
        caption.setContentDescription(name);
        if (!fade || caption.getAlpha() == 0f) {
            caption.setText(name);
            caption.setAlpha(1f);
            return;
        }
        caption.animate().alpha(0f).setDuration(250).withEndAction(() -> {
            caption.setText(name);
            caption.animate().alpha(1f).setDuration(350).start();
        }).start();
    }

    /** Names plus sizes: enough to notice a different collection without hashing every image. */
    private static String collectionKey(List<File> images) {
        StringBuilder key = new StringBuilder();
        for (File file : images) key.append(file.getName()).append(':').append(file.length()).append(';');
        return key.toString();
    }

    /** Puts a picture on screen and releases the previous one after a frame has drawn the new one. */
    private void show(Picture picture) {
        Bitmap bitmap = picture.bitmap;
        tone = picture.tone;
        if (onTone != null) onTone.accept(tone);
        Bitmap old = current;
        current = bitmap;
        // The wallpaper covers the whole root; avoid drawing the fallback colour under it.
        root.setBackground(null);
        resetBackdrop();
        image.setImageBitmap(bitmap);
        if (old != null && old != bitmap) image.postDelayed(old::recycle, 500);
    }

    private Picture decode(File file) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            int width = options.outWidth, height = options.outHeight;
            if (width <= 0 || height <= 0) return null;
            int sample = WallpaperSize.sampleSize(width, height, this.width, this.height);
            if (!WallpaperSize.accepted(width / sample, height / sample)) {
                if (android.os.Build.VERSION.SDK_INT < 28 || !WallpaperSize.accepted(this.width, this.height))
                    return null;
                return prepare(decodeLarge(file));
            }
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            int[] scale = WallpaperSize.coverScale(width / sample, height / sample, this.width, this.height);
            if (scale != null) {
                options.inScaled = true;
                options.inDensity = scale[0];
                options.inTargetDensity = scale[1];
            }
            options.inPreferredConfig = bitmapConfig;
            // Into sRGB once, here. A photo with an Adobe RGB or Display P3 profile otherwise keeps that colour space
            // and the GPU converts the full-screen picture on every frame: ~90% late frames on a MiTV-MOOQ1 (Mali,
            // Android 10) against 0% for the same picture without the profile.
            options.inPreferredColorSpace = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB);
            options.inMutable = dimColor != 0;
            Bitmap decoded = BitmapFactory.decodeFile(file.getPath(), options);
            return prepare(decoded);
        } catch (Exception | OutOfMemoryError failure) {
            return null;
        }
    }
    /** Decode the visible region at screen resolution when power-of-two sampling would exceed the budget. */
    private Picture prepare(Bitmap decoded) {
        if (decoded == null) return null;
        if (dimColor != 0) new Canvas(decoded).drawColor(dimColor);
        WallpaperTone sample = new WallpaperTone(decoded::getPixel, decoded.getWidth(), decoded.getHeight(), width, height);
        Bitmap gpu = decoded.copy(Bitmap.Config.HARDWARE, false);
        if (gpu == null) return new Picture(decoded, sample);
        decoded.recycle();
        return new Picture(gpu, sample);
    }

    @androidx.annotation.RequiresApi(28)
    private Bitmap decodeLarge(File file) throws java.io.IOException {
        android.graphics.ImageDecoder.Source src = android.graphics.ImageDecoder.createSource(file);
        Bitmap result = android.graphics.ImageDecoder.decodeBitmap(src, (decoder, info, source) -> {
            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
            double scale = Math.max((double) width / w, (double) height / h);
            int scaledW = Math.max(width, (int) Math.round(w * scale));
            int scaledH = Math.max(height, (int) Math.round(h * scale));
            int x = (scaledW - width) / 2, y = (scaledH - height) / 2;
            decoder.setTargetSize(scaledW, scaledH);
            decoder.setCrop(new android.graphics.Rect(x, y, x + width, y + height));
            decoder.setTargetColorSpace(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB));
            decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
            if (dimColor != 0) decoder.setMutableRequired(true);
        });

        return result;
    }
}
