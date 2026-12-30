package com.flightframe;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Draws Santa's sleigh and five reindeer from the side, flying to the right, about 180 wide and 50 tall at size 1. */
final class Sleigh {
    private static final int RED = 0xffd2322d, DARK = 0xff9c1f1c, GOLD = 0xfff2c14e, FUR = 0xffa9744a, FAR = 0xff85583a, WHITE = 0xfffbf7f0, SKIN = 0xfff3c9a5, SACK = 0xff7d5a36, HOOF = 0xff4a3020;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tub = path("M-72 -8C-74 -2 -70 9 -60 10L-32 10C-24 10 -20 4 -19 -4C-15 -5 -14 -11 -18 -12C-24 -13 -24 -4 -30 -3L-46 -3C-52 -4 -56 -10 -57 -16C-62 -20 -71 -17 -72 -8Z"),
            trim = path("M-72 -9C-71 -17 -62 -20 -57 -16C-56 -10 -52 -4 -46 -3L-30 -3C-24 -4 -24 -13 -18 -12"),
            runner = path("M-76 14C-74 18 -70 18 -66 18L-24 18C-14 18 -10 12 -13 6M-60 10L-62 18M-34 10L-32 18"),
            sack = path("M-69 -14C-76 -26 -66 -36 -57 -33C-48 -34 -45 -20 -50 -8L-58 -12Z"),
            coat = path("M-50 -3C-51 -14 -46 -20 -40 -20C-34 -20 -29 -13 -30 -3Z"), arm = path("M-40 -14L-30 -9L-24 -11"),
            beard = path("M-42 -25C-41 -16 -34 -15 -32 -22L-33 -25Z"), hat = path("M-44 -27C-43 -36 -37 -38 -33 -29ZM-43 -33C-48 -36 -51 -32 -51 -28L-48 -28C-48 -31 -46 -31 -43 -29Z"),
            deer = path("M-11 -4C-6 -7 3 -6 7 -7C10 -10 11 -14 14 -16C17 -18 21 -15 23 -13C22 -11 19 -11 17 -11C16 -6 14 -1 9 1C3 3 -5 3 -10 2C-13 1 -14 -2 -11 -4Z"),
            legs = path("M8 0L15 4L20 2M5 1L11 7L16 7M-8 1L-14 6L-20 5M-10 0L-17 3L-22 1"), antlers = path("M14 -16C13 -20 10 -22 8 -23M12 -20L13 -24M14 -16C16 -20 15 -23 17 -26M15.5 -21L19 -22");

    private static Path path(String d) { Path p = new Path(); SvgPath.append(p, d); return p; }

    void draw(Canvas c, float x, float y, float size, boolean left, boolean lit, boolean shade) {
        c.save();
        c.translate(x, y);
        c.scale(left ? -size : size, size);
        c.rotate(-6);  // A little uphill.
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        Craft all = Craft.of("sleigh"), nose = Craft.of("sleigh nose");
        // A shade, to stand out from bright ground.
        fill.setColor(0x55000000);
        if (shade) c.drawOval(-92, -34, 98, 26, fill);
        if (all != null) { all.draw(c); if (lit && nose != null) nose.draw(c); c.restore(); return; }
        c.translate(-12, 0);
        stroke(c, null, GOLD, 1);
        c.drawLine(-24, -11, 78, -6, line);
        c.drawLine(-16, 6, 72, -2, line);
        reindeer(c, 11, -3, true, false, false);
        reindeer(c, 46, -5, true, false, false);
        reindeer(c, 5, 0, false, false, false);
        reindeer(c, 40, -2, false, false, false);
        reindeer(c, 76, -4, false, true, lit);  // Rudolph, ahead of the others.
        fill(c, sack, SACK);
        fill(c, coat, RED);
        fill.setColor(SKIN);
        c.drawCircle(-37, -25, 5.5f, fill);
        fill(c, beard, WHITE);
        fill(c, hat, RED);
        stroke(c, null, WHITE, 3);
        c.drawLine(-43.5f, -28, -32.5f, -29, line);
        fill.setColor(WHITE);
        c.drawCircle(-49.5f, -27, 2.4f, fill);
        stroke(c, arm, DARK, 5);
        fill(c, tub, RED);
        stroke(c, trim, GOLD, 2);
        stroke(c, runner, GOLD, 2.2f);
        c.restore();
    }

    private void reindeer(Canvas c, float x, float y, boolean far, boolean first, boolean lit) {
        c.save();
        c.translate(x, y);
        stroke(c, legs, far ? FAR : FUR, 2);
        stroke(c, antlers, far ? 0xffb79a72 : 0xffe0c79a, 1.3f);
        fill(c, deer, far ? FAR : FUR);
        if (lit) { fill.setColor(0x40ff3b30); c.drawCircle(23, -13, 8, fill); }
        fill.setColor(!first ? HOOF : lit ? 0xffff3b30 : 0xff8a2a24);
        c.drawCircle(23, -13, first ? 3 : 1.4f, fill);
        stroke(c, null, RED, 1.8f);
        c.drawLine(8, -7.5f, 10.5f, 0, line);
        c.restore();
    }

    private void fill(Canvas c, Path p, int color) { fill.setColor(color); c.drawPath(p, fill); }

    private void stroke(Canvas c, Path p, int color, float wide) { line.setColor(color); line.setStrokeWidth(wide); if (p != null) c.drawPath(p, line); }
}
