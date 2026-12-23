package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** Draw the still wallpaper once per local day part, also used for the gallery samples. */
final class Dunes {
    private static final Shader.TileMode CLAMP = Shader.TileMode.CLAMP;

    static Bitmap draw(boolean night, int width) {
        Bitmap bitmap = Bitmap.createBitmap(width, width * 9 / 16, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        paint(c, night);
        return bitmap;
    }

    static void paint(Canvas c, boolean night) {
        c.scale(c.getWidth() / 1000f, c.getHeight() / 562.5f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        c.drawColor(night ? 0xff090a0d : 0xff17142a);
        if (night) {
            p.setShader(new RadialGradient(580, 254, 710, 0xff494a52, 0xff090a0d, CLAMP));
            c.drawPaint(p);
        } else {
            p.setShader(new RadialGradient(350, 316, 475, 0xff51386b, 0x004e3968, CLAMP));
            c.drawPaint(p);
            c.save();
            c.scale(1, .63f);
            p.setShader(new RadialGradient(770, 550, 550, 0xffa75e62, 0x00995860, CLAMP));
            c.drawPaint(p);
            c.restore();
        }
        int ink = night ? 0x00e5edf9 : 0x00ffd4bc;
        int[][] curves = {
            {257,230,185,335,417,644,258,918,164,1020,189},
            {214,201,235,335,375,528,332,827,159,1020,259},
            {345,185,373,276,236,488,303,786,451,1020,248},
            {399,188,303,287,319,505,371,822,272,1020,347}
        };
        for (int[] a : curves) {
            Path path = new Path();
            path.moveTo(-10, a[0]);
            path.cubicTo(a[1],a[2],a[3],a[4],a[5],a[6]);
            path.cubicTo(2*a[5]-a[3],2*a[6]-a[4],a[7],a[8],a[9],a[10]);
            path.lineTo(1020,580);
            path.lineTo(-10,580);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0,a[0]-50,65,550,ink | 0x22000000,night ? 0x9607080a : 0x96100c20,CLAMP));
            c.drawPath(path,p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(.56f);
            p.setColor(ink | 0x30000000);
            c.drawPath(path,p);
        }
    }
}
