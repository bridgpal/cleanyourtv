package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.Random;

/** Independent display list for sharp details. Only the soft light texture changes per frame. */
final class SceneDetails extends View {
    private final boolean animated;
    private boolean night;

    SceneDetails(Context context, boolean animated) {
        super(context);
        this.animated = animated;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setNight(boolean value) {
        if (night == value) return;
        night = value;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        int save = canvas.save();
        if (!animated) Dunes.paint(canvas, night);
        else if (night) skyline(canvas);
        canvas.restoreToCount(save);
    }

    static void skyline(Canvas canvas) {
        canvas.scale(canvas.getWidth() / 1920f, canvas.getHeight() / 1080f);
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random random = new Random(481);
        for (int n = 0; n < 650; n++) {
            brush.setColor(0xffe7f6ff);
            brush.setAlpha(50 + random.nextInt(145));
            canvas.drawCircle(random.nextFloat()*1920, random.nextFloat()*840,
                    .55f + random.nextFloat()*1.25f, brush);
        }
        Path path = new Path();
        for (int j = 0; j < 3; j++) {
            path.rewind();
            path.moveTo(0,1080);
            for (int i = 0; i <= 960; i++) {
                double x = i / 960.0;
                double h = 118 + 16*j + 10*Math.sin(x*9+j*4) + 5*Math.sin(x*23+j)
                        + 2.4*Math.sin(x*59+j) + Math.sin(x*197) + random.nextFloat()*.85;
                path.lineTo(i*2, (float) (6*h));
            }
            path.lineTo(1920,1080);
            path.close();
            brush.setColor(j == 0 ? 0xff16283f : j == 1 ? 0xff0b192e : 0xff050e20);
            canvas.drawPath(path, brush);
        }
    }
}
