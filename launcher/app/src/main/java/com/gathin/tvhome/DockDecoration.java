package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Draws the tvOS style lighter band behind the first (dock) row and adds a gap below it. */
public class DockDecoration extends RecyclerView.ItemDecoration {

    private final int dockSize;
    private final float density;
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    /** Extra band below the tiles for their names (always_show_names), in px. */
    private final float namesRoom;
    /** Light glass like the top bar's pills (config.xml dock_glass): a white tint that fades downwards. */
    private final boolean lightGlass;
    /** Padding all round the tiles equal to the gap between them (config.xml dock_even_padding). */
    private final boolean evenPadding;
    /** The band's top and bottom the glass gradient was made for; it is remade when they move. */
    private float shaderTop = Float.NaN, shaderBottom = Float.NaN;
    /** Draw the band and its edge (config.xml dock_band); false leaves the tiles floating on the wallpaper. */
    private final boolean bandVisible;
    /** single_row: the tiles after the dock share its row, so they take the same offsets to stay level with it. */
    private final boolean singleRow;
    /** dock_band_all: in a single row, the band runs behind every app instead of the dock apps only. */
    private final boolean bandAll;
    private final boolean sixTileDock;
    private final java.util.function.Supplier<WallpaperPlayer> wallpaper;
    private final int shelfAlpha;
    private final android.graphics.Path contour = new android.graphics.Path();

    private final Paint reflection = new Paint(Paint.ANTI_ALIAS_FLAG);

    // The light catches the top lip and the lower edge. Cache the gradients while
    // focus reshapes either end so the animation only updates the contour.
    private void prepareGlass(float unit) {
        if (rect.top == shaderTop && rect.bottom == shaderBottom) return;
        shaderTop = rect.top;
        shaderBottom = rect.bottom;
        reflection.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                new int[]{0x24FFFFFF, 0x14EDF4FF, 0x0ADFE9FF, 0x06FFFFFF, 0x0FD6E4FF},
                new float[]{0, .09f, .42f, .85f, 1}, Shader.TileMode.CLAMP));
        edge.setStrokeWidth(1.6f * unit);
        edge.setAlpha(255); // The shader supplies the rim opacity.
        edge.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                new int[]{0x42FFFFFF, 0x20FFFFFF, 0x0EFFFFFF, 0x10FFFFFF, 0x21FFFFFF},
                new float[]{0, .12f, .52f, .87f, 1}, Shader.TileMode.CLAMP));
    }

    // Measured against the tvOS 27 normal and selected ends. A longer tangent
    // eases the straight edge into each corner instead of drawing a circular arc.
    private void drawShelf(Canvas canvas, View parent, float leftRadius, float rightRadius) {
        float l = rect.left, t = rect.top, r = rect.right, b = rect.bottom;
        float a = leftRadius, z = rightRadius;
        float i = a * .38f, k = z * .38f;
        contour.rewind();
        contour.moveTo(l + a, t);
        contour.lineTo(r - z, t);
        contour.cubicTo(r - k, t, r, t + k, r, t + z);
        contour.lineTo(r, b - z);
        contour.cubicTo(r, b - k, r - k, b, r - z, b);
        contour.lineTo(l + a, b);
        contour.cubicTo(l + i, b, l, b - i, l, b - a);
        contour.lineTo(l, t + a);
        contour.cubicTo(l, t + i, l + i, t, l + a, t);
        contour.close();
        wallpaper.get().drawDockBackdrop(canvas, parent, rect, contour);
        canvas.drawPath(contour, band);
        canvas.drawPath(contour, reflection);
        canvas.drawPath(contour, edge);
    }

    /**
     * @param translucent the cinematic shelf's band: the artwork and the glow show through it.
     * @param names       the dock tiles show their names, so the band reaches down over them.
     * @param opacity     the plain band's opacity in percent (dock_opacity), so a wallpaper can show through it.
     * @param lightGlass  a light frosted band like the pills, for a sky or wallpaper behind it.
     * @param evenPadding the band's padding is the gap between the tiles on all four sides (dock_even_padding).
     * @param bandVisible false skips the band and its edge, so the tiles float on the wallpaper (dock_band).
     * @param singleRow   every app sits in the dock's row (single_row); the band covers the dock apps only, unless bandAll.
     * @param bandAll     with singleRow, the band runs behind every app in the row (dock_band_all).
     */
    DockDecoration(int dockSize, float density, boolean translucent, boolean names, int opacity, boolean lightGlass,
                   boolean evenPadding, boolean bandVisible, boolean singleRow, boolean bandAll, boolean sixTileDock, java.util.function.Supplier<WallpaperPlayer> wallpaper) {
        this.wallpaper = wallpaper;
        this.sixTileDock = sixTileDock;
        this.dockSize = dockSize;
        this.singleRow = singleRow;
        this.bandAll = singleRow && bandAll;
        this.density = density;
        this.namesRoom = names ? 22 * density : 0;
        this.lightGlass = lightGlass;
        this.evenPadding = evenPadding;
        this.bandVisible = bandVisible;
        band.setColor(translucent ? 0x8C121014 : (Math.round(opacity * 2.55f) << 24) | 0x141416);
        shelfAlpha = band.getAlpha();
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(density);
        edge.setColor(lightGlass ? 0x38FFFFFF : translucent ? 0x26FFFFFF : 0x1FFFFFFF);
    }

    /** Concentric corners: the band's radius is the tiles' radius plus the band's padding around them. */
    static float radiusPx(float tileRadiusPx, float paddingPx) {
        return tileRadiusPx + paddingPx;
    }

    /**
     * The band's padding on every side for dock_even_padding: the gap between two dock tiles (a cell minus its tile, as
     * AppAdapter.tileWidthPx lays them out), capped by the room the grid leaves at its edges.
     */
    static float evenPaddingPx(int innerWidthPx, int columns, int tileWidthPx, float roomPx) {
        float gap = columns > 0 ? innerWidthPx / (float) columns - tileWidthPx : 0f;
        return Math.max(0f, Math.min(gap, roomPx));
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int pos = parent.getChildAdapterPosition(view);
        if (pos >= 0 && (singleRow || pos < dockSize)) {
            outRect.top = (int) (6 * density);
            outRect.bottom = (int) (12 * density);
        }
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!bandVisible) return;
        boolean any = false;
        float leftZoom = 0, rightZoom = 0;
        int cardWidth = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0 || (!bandAll && pos >= dockSize)) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : child.findViewById(R.id.card);
            if (card == null) continue;
            float l = child.getLeft() + card.getLeft();
            float t = child.getTop() + card.getTop() + child.getTranslationY();
            float r = l + card.getWidth();
            float b = t + card.getHeight();
            cardWidth = card.getWidth();
            if (sixTileDock) {
                float zoom = Math.max(0f, Math.min(1f, (card.getScaleX() - 1) / (SixTileDock.ZOOM - 1)));
                if (!any || l < rect.left) leftZoom = zoom;
                if (!any || r > rect.right) rightZoom = zoom;
            }
            if (!any) {
                rect.set(l, t, r, b);
                any = true;
            } else {
                rect.union(l, t, r, b);
            }
        }
        if (!any) return;
        float pad = 14 * density;
        // The band can only draw inside the grid, and the first and last dock tiles sit 12dp in from its
        // edges: a full 14dp at the sides sliced the rounded ends flat (#454). Keep the sides, with the
        // 1dp edge line, inside the grid; the top and bottom have room.
        // 22dp at the sides (the grid's 10dp padding makes room): a focused first or last tile grows about 7dp
        // outwards and still keeps about the band's top margin from its rounded end.
        float sidePad = 22 * density;
        float side = Math.max(0f, Math.min(sidePad, Math.min(rect.left, parent.getWidth() - rect.right) - density));
        float radius = AppAdapter.cornerRadius(cardWidth, density);
        if (sixTileDock) {
            float unit = parent.getWidth() / 1920f;
            // At 1080p the edge inset moves from 52 to 40 px on the selected side only.
            rect.inset(-38 * unit, -39 * unit);
            rect.left -= 12 * unit * leftZoom;
            rect.right += 12 * unit * rightZoom;
        } else if (evenPadding) {
            // The same padding on all four sides, so the band's corners are concentric with the tiles' everywhere.
            int inner = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            // A single row's tiles can run off the screen, so only its top limits the padding; its ends are clamped below.
            float room = (singleRow ? rect.top : Math.min(rect.top, Math.min(rect.left, parent.getWidth() - rect.right))) - density;
            float even = evenPaddingPx(inner, dockSize, cardWidth, room);
            rect.inset(-even, -even);
            radius = radiusPx(radius, even);
        } else {
            // dock_even_padding off: the band as before, with its fixed 26 dp corners.
            rect.inset(singleRow ? -sidePad : -side, -pad);
            radius = 26 * density;
        }
        if (singleRow) {
            // Tiles past the screen's edge: the band stops at the grid's edge with its rounded end instead of being
            // sliced square there.
            rect.left = Math.max(rect.left, density);
            rect.right = Math.min(rect.right, parent.getWidth() - density);
        }
        rect.bottom += namesRoom;
        if (lightGlass && !sixTileDock && (rect.top != shaderTop || rect.bottom != shaderBottom)) {
            // The pills' glass (pill_bg: white, 18% fading to 8%), a little fainter over this much larger area.
            band.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0x24FFFFFF, 0x0DFFFFFF,
                    Shader.TileMode.CLAMP));
            shaderTop = rect.top;
            shaderBottom = rect.bottom;
        }
        if (sixTileDock) {
            float unit = parent.getWidth() / 1920f;
            boolean light = wallpaper.get().lightDock();
            band.setColor(light ? 0x00F5F7FC : 0x000B0C12);
            band.setAlpha(Math.round(shelfAlpha * (light ? .48f : .82f)));
            prepareGlass(unit);
            drawShelf(c, parent, (77 - 11 * leftZoom) * unit, (77 - 11 * rightZoom) * unit);
            return;
        }
        c.drawRoundRect(rect, radius, radius, band);
        c.drawRoundRect(rect, radius, radius, edge);
    }
}
