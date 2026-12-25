package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Only the visible thumbnails are decoded. Focus previews without changing the saved choice. */
final class WallpaperGallery extends Dialog {
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private final float density;
    private final GridView grid;
    private int initial = -1;
    private List<File> images;
    private String fixed;

    static void open(Activity owner, Runnable onApplied) {
        android.content.SharedPreferences choices = owner.getSharedPreferences(Config.SETTINGS_NAME, 0);
        new WallpaperGallery(owner, choices.getString(Config.WALLPAPER_CHOICE_KEY, null), name -> {
            choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, name).apply();
            android.widget.Toast.makeText(owner, R.string.wallpaper_applied,
                    android.widget.Toast.LENGTH_SHORT).show();
            onApplied.run();
        }).show();
    }

    private WallpaperGallery(Activity owner, String choice, Consumer<String> apply) {
        super(owner, android.R.style.Theme_Material_NoActionBar);
        setOwnerActivity(owner);
        density = owner.getResources().getDisplayMetrics().density;
        Window window = getWindow();
        window.setBackgroundDrawable(shape(0xff16171c, 0, 0));
        window.setDimAmount(.68f);
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        this.apply = apply;
        this.choice = choice;
        boolean random = WallpaperRotation.randomChoice(choice);
        active = DayNightWallpaper.dunes(choice) ? 0 : DayNightWallpaper.animated(choice)
                ? 1 : random ? 3 : 2;
        LinearLayout panel = new LinearLayout(owner);
        LinearLayout side = new LinearLayout(owner);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(dp(14), dp(22), dp(14), dp(22));
        side.setBackgroundColor(0xff292735);
        side.addView(label(getContext().getString(R.string.appearance_label),24), -1, dp(60));
        content = new LinearLayout(owner);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24),dp(22),dp(24),dp(18));
        panel.addView(side,dp(280),-1);
        panel.addView(content,new LinearLayout.LayoutParams(0,-1,1));
        grid = new GridView(owner);
        grid.setNumColumns(3);
        grid.setHorizontalSpacing(dp(12));
        grid.setVerticalSpacing(dp(12));
        grid.setDrawSelectorOnTop(true);
        grid.setSelector(focusRing());
        grid.setVerticalScrollBarEnabled(false);
        int[] icons = {R.drawable.dunes_mode, R.drawable.motion_mode, R.drawable.pictures_mode, R.drawable.shuffle_mode};
        for (int i=0; i<tabs.length; i++) {
            int index = i;
            TextView tab = button(names[i] + (active == i ? "   ✓" : ""));
            tab.setGravity(Gravity.CENTER_VERTICAL);
            tab.setCompoundDrawablesRelativeWithIntrinsicBounds(icons[i],0,0,0);
            tab.setCompoundDrawableTintList(tab.getTextColors());
            tab.setCompoundDrawablePadding(dp(10));
            tab.setPadding(dp(12),0,0,0);
            tab.setOnFocusChangeListener((v, focus) -> { if (focus) showPage(index); });
            tab.setOnClickListener(v -> { showPage(index); enter(); });
            tabs[i] = tab;
            LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(-1,dp(52));
            slot.topMargin = dp(12);
            side.addView(tab,slot);
        }
        side.addView(new View(owner), new LinearLayout.LayoutParams(-1,0,1));
        side.addView(label("Current wallpaper",14));
        side.addView(label(names[active],17));
        setContentView(panel);
        setOnDismissListener(d -> decoder.shutdownNow());
        setOnShowListener(d -> { showPage(active); tabs[active].requestFocus(); });
    }

    private final String[] names = {"Default theme","Animated wallpaper","Pictures","Shuffle"};
    private final TextView[] tabs = new TextView[names.length];
    private final LinearLayout content;
    private final Consumer<String> apply;
    private final String choice;
    private final int active;
    private int page = -1;
    private View target;

    private void enter() {
        if (target != null) target.requestFocus();
    }

    private void save(String value) {
        dismiss();
        if (!java.util.Objects.equals(value, choice)) apply.accept(value);
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (page >= 0 && e.getAction() == android.view.KeyEvent.ACTION_DOWN) {
            int key = e.getKeyCode();
            if (tabs[page].hasFocus()) {
                if (key == android.view.KeyEvent.KEYCODE_DPAD_UP || key == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                    int next = page + (key == android.view.KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
                    if (next >= 0 && next < tabs.length) tabs[next].requestFocus();
                    return true;
                }
                if (key == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) { enter(); return true; }
                if (key == android.view.KeyEvent.KEYCODE_DPAD_LEFT) return true;
            } else if (key == android.view.KeyEvent.KEYCODE_BACK || key == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                    && (getCurrentFocus() == null || !Boolean.TRUE.equals(getCurrentFocus().getTag())) && (!grid.hasFocus() || grid.getSelectedItemPosition() % 3 == 0)) {
                tabs[page].requestFocus();
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private TextView label(String value, int size) {
        TextView t = text(size);
        t.setText(value);
        if (size < 17) t.setTextColor(0xffc3c1d1);
        return t;
    }

    private TextView button(String value) {
        TextView t = label(value,17);
        t.setFocusable(true);
        t.setGravity(Gravity.CENTER);
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, shape(0xfff5f5ff,0,0));
        bg.addState(new int[]{android.R.attr.state_selected}, shape(0x25ffffff,0,0));
        bg.addState(new int[0], shape(0x0affffff,0,0));
        t.setBackground(bg);
        t.setTextColor(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_focused},{}}, new int[]{0xff161620,Color.WHITE}));
        return t;
    }

    private View sceneButton(String value, String title) {
        boolean current = value.equals(choice);
        View option = button(current ? "✓  " + title : title);
        if (current) target = option;
        option.setOnClickListener(v -> save(value));
        return option;
    }

    private void loadPhotos() {
        File dir = Config.dir(getContext());
        images = WallpaperRotation.images(dir == null ? null : new File(dir, "wallpapers"));
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (single != null && single.isFile()) images.add(0, single);
        String current = choice == null || WallpaperRotation.randomChoice(choice)
                ? getContext().getSharedPreferences("wallpaper_rotation", 0).getString("image", null) : choice;
        for (int i = 0; i < images.size(); i++)
            if (images.get(i).getName().equals(current)) initial = i;
        grid.setAdapter(new BaseAdapter() {
            public int getCount() { return images.size(); }
            public File getItem(int i) { return images.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View recycled, ViewGroup parent) {
                Tile tile = recycled == null ? new Tile() : (Tile) recycled;
                tile.bind(getItem(i), i == initial);
                return tile;
            }
        });
        grid.setOnItemClickListener((parent, view, i, id) -> save(images.get(i).getName()));
        grid.setOnItemLongClickListener((parent, view, i, id) -> tabs[2].requestFocus());
        fixed = initial >= 0 ? current : images.isEmpty() ? null : images.get(0).getName();
    }

    private void showPage(int index) {
        if (page == index) return;
        page = index;
        if (page >= 2 && images == null) loadPhotos();
        target = null;
        for (int i=0; i<tabs.length; i++) tabs[i].setSelected(page==i);
        content.removeAllViews();
        content.addView(label(names[index],24),-1,dp(44));
        if (page < 2) {
            boolean still = page == 0;
            if (still) content.addView(label("Choose one to keep, or switch both by local time",16),-1,dp(48));
            File dir = Config.dir(getContext());
            String[] scenes = still ? new String[]{DayNightWallpaper.DUSK, DayNightWallpaper.GRAPHITE}
                    : MotionScene.NAMES;
            int count = 0, columns = still ? 2 : 3;
            LinearLayout row = null;
            View[] above = new View[columns];
            for (String name : scenes) {
                if (!MotionScene.installed(dir, name)) continue;
                int col = count++ % columns;
                if (col == 0) {
                    row = new LinearLayout(getContext());
                    row.setWeightSum(columns);
                    content.addView(row,-1,dp(still ? 232 : 160));
                }
                LinearLayout column = new LinearLayout(getContext());
                column.setOrientation(LinearLayout.VERTICAL);
                column.setPadding(col > 0 ? dp(5) : 0, 0, col < columns-1 ? dp(5) : 0, 0);
                ImageView preview = new ImageView(getContext());
                preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                preview.setBackground(shape(0xff20202a,0,0));
                preview.setClipToOutline(true);
                column.addView(preview,-1,dp(still ? 162 : 94));
                decoder.execute(() -> {
                    Bitmap bitmap;
                    if (still) bitmap = Dunes.draw(DayNightWallpaper.GRAPHITE.equals(name),480);
                    else if (MotionScene.matches(name)) {
                        MotionScene scene = MotionScene.load(dir, name, true);
                        if (scene == null) return;
                        bitmap = Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888);
                        scene.draw(new android.graphics.Canvas(bitmap), 0);
                    } else bitmap = DayNightWallpaper.preview(DayNightWallpaper.AURORA.equals(name));
                    preview.post(() -> { if (page == index && isShowing()) preview.setImageBitmap(bitmap); });
                });
                column.addView(new View(getContext()),-1,dp(6));
                View option = sceneButton(name, name);
                // The first tile is closer to the sidebar than to the next row.
                // Keep vertical D-pad moves in the same column.
                option.setId(View.generateViewId());
                if (above[col] != null) {
                    above[col].setNextFocusDownId(option.getId());
                    option.setNextFocusUpId(above[col].getId());
                }
                above[col] = option;
                if (col > 0) option.setTag(Boolean.TRUE);
                if (!still && target == null) target = option;
                column.addView(option,-1,dp(46));
                row.addView(column,new LinearLayout.LayoutParams(0,-1,1));
            }
            if (still) {
                View both = sceneButton(WallpaperRotation.CHOICE_NONE, "Both  ·  Switch at 6 AM and 5 PM");
                if (target == null) target = both;
                content.addView(both,-1,dp(46));
            }
        } else if (grid.getCount()==0) {
            content.addView(label("No pictures available",16));
        } else if (page == 2) {
            target = grid;
            content.addView(grid,-1,dp(330));
            grid.setSelection(Math.max(0,initial));
        } else {
            content.addView(label("Choose when to change pictures",16),-1,dp(50));
            for (String mode : new String[]{fixed, WallpaperRotation.BOOT, WallpaperRotation.RETURN, WallpaperRotation.BOTH}) {
                boolean checked = mode.equals(choice) || mode.equals(fixed) && active != 3;
                String title = mode.equals(fixed) ? (active == 3 ? "Off · Keep current picture" : "Off") : getContext().getString(modeLabel(mode));
                TextView row = button(title + (checked ? "   ✓" : ""));
                row.setOnClickListener(v -> save(checked ? choice : mode));
                if (target == null || checked) target = row;
                LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(-1,dp(50));
                slot.bottomMargin = dp(10);
                content.addView(row,slot);
            }
        }
        if (page>=1) {
            TextView hint = label("OK to apply   ·   Back to modes",14);
            hint.setGravity(Gravity.BOTTOM);
            content.addView(hint,-1,dp(38));
        }
    }

    @Override protected void onStart() {
        super.onStart();
        getWindow().setLayout(dp(872), dp(466));
    }

    static int modeLabel(String mode) {
        if (WallpaperRotation.BOOT.equals(mode)) return R.string.random_boot;
        if (WallpaperRotation.RETURN.equals(mode)) return R.string.random_return;
        return R.string.random_both;
    }

    private int dp(int size) { return Math.round(density * size); }

    private GradientDrawable shape(int fill, int stroke, int width) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(width), stroke);
        return bg;
    }

    private StateListDrawable focusRing() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, shape(0x10ffffff, Color.WHITE, 3));
        states.addState(new int[]{}, shape(Color.TRANSPARENT, 0, 0));
        return states;
    }

    private TextView text(int size) {
        TextView t = new TextView(getContext());
        t.setTextColor(Color.WHITE);
        t.setTypeface(UiFont.get(getContext(), R.string.font_medium));
        t.setTextSize(size);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private final class Tile extends FrameLayout {
        final ImageView picture;
        final ImageView check;
        volatile File file;

        Tile() {
            super(WallpaperGallery.this.getContext());
            setLayoutParams(new GridView.LayoutParams(-1, dp(102)));
            setBackground(shape(0xff282a32, 0, 0));
            setClipToOutline(true);
            picture = new ImageView(getContext());
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            addView(picture, -1, -1);
            check = new ImageView(getContext());
            check.setImageResource(R.drawable.library_check);
            LayoutParams badge = new LayoutParams(dp(22), dp(22), Gravity.TOP | Gravity.END);
            badge.setMargins(dp(10), dp(10), dp(10), 0);
            addView(check, badge);
        }

        void bind(File image, boolean chosen) {
            if (image.equals(file)) return;
            file = image;
            picture.setImageDrawable(null);
            String name = image.getName();
            String label = name.equals(Config.WALLPAPER_NAME) ? "Original"
                    : name.substring(0, name.lastIndexOf('.')).replaceFirst("^[0-9]+[-_]", "")
                    .replace('-', ' ').replace('_', ' ');
            setContentDescription(label);
            setActivated(chosen);
            check.setVisibility(chosen ? VISIBLE : GONE);
            if (decoder.isShutdown()) return;
            decoder.execute(() -> {
                if (file != image) return;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(image.getPath(), o);
                if (o.outWidth <= 0 || o.outHeight <= 0) return;
                o.inSampleSize = 1;
                while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 960) o.inSampleSize *= 2;
                o.inJustDecodeBounds = false;
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap thumb = BitmapFactory.decodeFile(image.getPath(), o);
                if (thumb != null) picture.post(() -> {
                    if (file == image && isShowing()) picture.setImageBitmap(thumb);
                });
            });
        }
    }
}
