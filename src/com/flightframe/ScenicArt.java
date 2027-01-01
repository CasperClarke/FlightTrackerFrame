package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * What moves on a ship's card at a place worth seeing: a lock that fills, ice that breaks off a glacier, a volcano. Which place has what is in the livery file, see Scenic;
 * here are only the movements. far() is behind the ship, near() in front. Main thread.
 */
final class ScenicArt {
    private static final int W = Scene.WIDE, H = Scene.HIGH;
    static final float FAR = 142, SIZE = 0.8f, WATER = 178;   // The height of the far shore in the picture; how large the ship is, and its waterline.
    private static final float LONG = 330, LIFT = 10, LOOP = 36;  // A lock's chamber, how high it lifts as drawn, and the seconds until all begins anew.

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF at = new RectF();
    private Scenic.Scene scene;
    private Bitmap land, glow, side, lit;
    private float dark, dull, t;
    private final float[] glints = new float[4 * 23];

    ScenicArt() { line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); }

    /** dull: how much the weather darkens what is far. */
    void set(Scenic.Scene s, Bitmap land, Bitmap glow, Bitmap side, Bitmap lit, float dark, float dull, long now) {
        scene = s; this.land = land; this.glow = glow; this.side = side; this.lit = lit;
        this.dark = dark; this.dull = Math.max(dark, dull);
        t = now % 3600000 / 1000f;
    }

    private boolean has(String move) { return scene.move(move) != null; }

    /** What follows the movement's name: numbers, or those given here when there are too few. */
    private float[] numbers(String move, float... usual) {
        String s = scene.move(move);
        String[] f = s == null ? new String[0] : s.split(",");
        try { for (int i = 0; i < usual.length && i < f.length; i++) usual[i] = Float.parseFloat(f[i]); } catch (NumberFormatException e) { }
        return usual;
    }

    /** Whether it has water of its own, not the waves of the sea. */
    boolean calm() { return has("water"); }
    boolean locks() { return has("locks"); }

    private int mix(int day, int night) { return RocketArt.mix(day, night, dark); }
    private static float ease(float k) { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); }

    private void quad(Canvas c, int color, float... q) {
        path.rewind();
        path.moveTo(q[0], q[1]);
        for (int i = 2; i < q.length; i += 2) path.lineTo(q[i], q[i + 1]);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    private void stroke(Canvas c, int color, float wide, float x, float y, float x2, float y2) { line.setColor(color); line.setStrokeWidth(wide); c.drawLine(x, y, x2, y2, line); }

    private void picture(Canvas c, Bitmap b, Bitmap lights, float dark) {
        if (b == null) return;
        image.setColorFilter(dark < 0.05f ? null : new LightingColorFilter(RocketArt.mix(0xffffffff, 0xff5c6680, dark), 0));
        c.drawBitmap(b, null, at, image);
        image.setColorFilter(null);
        if (lights == null || this.dark <= 0.4f) return;
        image.setAlpha((int) (180 * Math.min(1, (this.dark - 0.4f) * 2)));
        c.drawBitmap(lights, null, at, image);
        image.setAlpha(255);
    }

    private void land(Canvas c, float down) { at.set(0, FAR - W * ShipArt.SHORE + down, W, FAR + down); picture(c, land, glow, dull); }

    // ------------------------------------------------------------ behind the ship

    void far(Canvas c) {
        String v = scene.move("erupt");
        float[] top = numbers("erupt", W / 2f, 94);
        if (v != null) for (int i = 0; i < 12; i++) {  // Smoke, blown to the right.
            float go = (t * 0.1f + i / 12f) % 1;
            fill.setColor((int) (150 * (1 - go)) << 24 | mix(0xffb9b2b4, 0xff6a5a5a) & 0xffffff);
            c.drawCircle(top[0] - 3 + go * go * 70 + (float) Math.sin(i * 2.1) * 5 * go, FAR - top[1] - go * 58, 3 + Math.round(go * 6.5f) * 2, fill);
        }
        land(c, 0);
        if (v != null) erupt(c, top[0], FAR - top[1]);
        if (has("birds")) birds(c);
        if (!calm()) return;
        String[] two = scene.move("water").split(",");
        int a = 0xff6fa79c, b = 0xff2a6a6c;
        try { a = 0xff000000 | Integer.parseInt(two[0], 16); b = 0xff000000 | Integer.parseInt(two[1], 16); } catch (RuntimeException e) { }
        fill.setColor(0xff000000);
        fill.setShader(new LinearGradient(0, FAR - 4, 0, H, mix(a, 0xff0d1f26), mix(b, 0xff06121a), Shader.TileMode.CLAMP));
        c.drawRect(0, FAR - 4, W, H, fill);
        fill.setShader(null);
        for (int far = 0; far < 2; far++) {  // Light on small waves. They go by to the right, as the bow points to the left.
            for (int i = 0; i < 23; i++) {
                int n = 2 * i + far;
                float y = FAR + 2 + (n * 29 % 37) + far * 37, k = (y - FAR) / 74, x = (n * 97 + t * (5 + 22 * k)) % (W + 40) - 20, s = (6 + 12 * k) * (0.7f + 0.3f * (float) Math.sin(t * 1.1 + n * 1.7));
                glints[4 * i] = x; glints[4 * i + 1] = y; glints[4 * i + 2] = x + s; glints[4 * i + 3] = y;
            }
            line.setColor((int) (50 * (1 - 0.5f * dark)) << 24 | 0xffffff);
            line.setStrokeWidth(1.1f + far * 0.5f);
            c.drawLines(glints, line);
        }
        middle(c);
    }

    /** On the water, but still behind the ship. */
    void middle(Canvas c) {
        if (has("calve")) calve(c, numbers("calve", 333)[0]);
        if (has("floes")) for (int i = 0; i < 7; i++) floe(c, (i * 83 + t * 3) % (W + 40) - 20, FAR + 6 + i * 5 % 17, 5 + i * 3 % 6);
        if (has("boats")) for (int i = 0; i < 3; i++) sail(c, (40 + i * 140 + t * (2 + i)) % (W + 40) - 20, FAR + 4 + i * 3);
        if (has("ferry")) {
            float x = W + 20 - (t * 6 + 60) % (W + 60);
            quad(c, mix(0xffb5392f, 0xff3c1d1c), x - 9, FAR + 6, x + 9, FAR + 6, x + 7, FAR + 9.5f, x - 7, FAR + 9.5f);
            fill.setColor(mix(0xffffffff, 0xff6c757d));
            c.drawRect(x - 3, FAR + 1.5f, x + 4, FAR + 6, fill);
        }
        if (has("freighter")) freighter(c, W + 60 - (t * 7 + 190) % (W + 150), FAR + 9);
    }

    private void birds(Canvas c) {
        if (dark > 0.7f) return;
        for (int i = 0; i < 4; i++) {
            float x = W - (t * 9 + i * 17) % (W + 60) + 30, y = 44 + i % 2 * 9 + i * 3 + (float) Math.sin(t * 0.7 + i) * 3, a = (float) Math.sin(t * 5 + i) * 3;
            stroke(c, mix(0xff2c3a3a, 0xff10181c), 1.3f, x - 6, y - a, x, y);
            stroke(c, line.getColor(), 1.3f, x, y, x + 6, y - a);
        }
    }

    private void erupt(Canvas c, float x, float y) {
        float k = t % 9 / 2.4f;
        fill.setColor((int) (70 * (1 + 0.3f * Math.sin(t * 5))) << 24 | 0xff7a2a);
        c.drawCircle(x, y, 13, fill);
        fill.setColor(0x6effb050);
        c.drawCircle(x, y, 6, fill);
        if (k < 1) for (int i = 0; i < 26; i++) {
            float side = (float) Math.sin(i * 12.9898), up = 26 + (float) Math.abs(Math.sin(i * 78.233)) * 30;
            fill.setColor((int) (255 * (1 - k * k)) << 24 | (i % 3 == 0 ? 0xffe08a : 0xff6a2a));
            c.drawCircle(x + side * 26 * k, y - 1 - up * k * 1.6f + 44 * k * k, 1.25f, fill);
        }
    }

    /** A piece of ice breaks off and falls into the water, which splashes and runs away in rings. */
    private void calve(Canvas c, float x) {
        float k = t % 12;
        if (k < 3.2f) {
            float down = ease(k / 1.5f);
            c.save();
            c.clipRect(0, 0, W, FAR + 3);
            c.translate(x, FAR + down * 26);
            c.rotate(-16 * down);
            quad(c, mix(0xffe2f3fa, 0xff5a6c78), -7, 0, -7, -36, -1, -42, 7, -38, 8, 0);
            quad(c, mix(0xff86c5e2, 0xff34505e), 2, 0, 2, -40, 7, -38, 8, 0);
            c.restore();
            float go = (k - 0.7f) / 2.4f;
            if (go > 0) for (int i = 0; i < 22; i++) {
                float q = (i * 29 % 22 - 11) / 11f;
                fill.setColor((int) (220 * Math.max(0, 1 - go) * (1 - 0.5f * dark)) << 24 | 0xffffff);
                c.drawCircle(x + q * 26 * go, FAR + 1 - (20 + i % 7 * 4) * 4 * go * (1 - go) * (1 - Math.abs(q) * 0.6f), 1 + 2.4f * go, fill);
            }
        }
        if (k > 1.5f && k < 8) for (int i = 0; i < 3; i++) {
            float q = (k - 1.5f) * 9 - i * 6;
            if (q < 0) continue;
            line.setColor((int) (110 * (1 - k / 8)) << 24 | 0xffffff);
            line.setStrokeWidth(1);
            at.set(x - q * 3, FAR + 2 - q * 0.3f, x + q * 3, FAR + 2 + q * 0.55f);
            c.drawArc(at, 0, 180, false, line);
        }
    }

    private void floe(Canvas c, float x, float y, float w) {
        quad(c, mix(0xff8fd0e6, 0xff203a48), x - w, y, x - w * 0.8f, y + w * 0.22f, x + w * 0.8f, y + w * 0.2f, x + w, y);
        quad(c, mix(0xfff6fbfd, 0xff5c6b78), x - w, y, x - w * 0.6f, y - w * 0.34f, x + w * 0.1f, y - w * 0.42f, x + w * 0.7f, y - w * 0.18f, x + w, y);
    }

    private void sail(Canvas c, float x, float y) {
        quad(c, mix(0xfffbfbf8, 0xff6c757d), x, y, x + 1, y - 17, x + 9, y - 1);
        quad(c, mix(0xffe3ebef, 0xff59636c), x - 1, y - 1, x - 1, y - 14, x - 6, y - 1);
        quad(c, mix(0xff3a5f8a, 0xff162435), x - 7, y, x + 10, y, x + 7, y + 2.5f, x - 5, y + 2.5f);
    }

    private static final int[] BOXES = {0xffd8483a, 0xffe08a2f, 0xff2f9f7c, 0xffc9d2d8, 0xff2f6fb0};

    private void freighter(Canvas c, float x, float y) {
        quad(c, mix(0xff2f5f9c, 0xff141f30), x - 46, y - 9, x + 46, y - 8, x + 42, y, x - 43, y);
        for (int i = 0; i < 12; i++) for (int j = 0; j < 2 + i * 5 % 3; j++) {
            fill.setColor(RocketArt.mix(BOXES[(i * 3 + j * 2) % 5], 0xff20262d, dark * 0.7f));
            c.drawRect(x - 41 + i * 5.6f, y - 13 - j * 4.3f, x - 36 + i * 5.6f, y - 9 - j * 4.3f, fill);
        }
        fill.setColor(mix(0xfff4f6f6, 0xff59636c));
        c.drawRect(x + 30, y - 26, x + 39, y - 8, fill);
        fill.setColor(dark > 0.4f ? 0xffffe2a6 : 0xff44586a);
        c.drawRect(x + 31, y - 24, x + 38, y - 22, fill);
    }

    // ------------------------------------------------------------ the ship on calm water, and what is in front of it

    void ship(Canvas c, float knots) {
        hull(c, WATER + (float) Math.sin(t * 0.9) * 0.35f);
        if (knots < 1) return;
        float x = W / 2f - 168 * SIZE + 14, white = 1 - 0.5f * dark;
        for (int i = 0; i < 8; i++) {
            float go = (i / 8f + t * 0.5f) % 1;
            fill.setColor((int) (190 * (1 - go) * white) << 24 | 0xffffff);
            c.drawCircle(x + go * 50, WATER - 1 + i % 3 * 0.8f, (1.3f + 1.6f * (1 - go)) * 0.6f, fill);
        }
        for (int i = 0; i < 6; i++) {
            float go = (i / 6f + t * 0.13f) % 1;
            stroke(c, (int) (120 * (1 - go * 0.6f) * white) << 24 | 0xffffff, 1.1f, x + 40 + go * 190, WATER + 1, x + 56 + go * 190, WATER + 1.5f);
        }
    }

    private void hull(Canvas c, float y) {
        float k = 336 * SIZE / ShipArt.LONG;
        at.set(W / 2f - 168 * SIZE, y - ShipArt.DEEP * k, W / 2f + 168 * SIZE, y + (ShipArt.HIGH - ShipArt.DEEP) * k);
        picture(c, side, lit, dark);
    }

    void near(Canvas c) {
        if (has("buoys")) buoy(c, t * 26 % (W + 120) - 30, 203);
        if (has("floes")) for (int i = 0; i < 5; i++) floe(c, (i * 97 + 40 + t * 12) % (W + 60) - 30, 196 + i * 7 % 17, 8 + i * 5 % 9);
        if (has("penguins")) penguins(c, (60 + t * 12) % (W + 80) - 40);
        if (has("whale")) whale(c, 290, 210);
    }

    private void buoy(Canvas c, float x, float y) {
        int color = RocketArt.mix(0xff2f9f5c, 0xff20262d, dark * 0.6f);
        c.save();
        c.translate(x, y);
        c.rotate((float) Math.sin(t * 1.6) * 4);
        fill.setColor(color);
        c.drawRect(-3.4f, -3, 3.4f, 1.5f, fill);
        quad(c, color, -2.6f, -3, -0.9f, -13, 0.9f, -13, 2.6f, -3);
        fill.setColor(t % 3 < 0.5f ? 0xffffffff : mix(0xffd9dfe3, 0xff59636c));
        c.drawCircle(0, -14, 1.4f, fill);
        c.restore();
    }

    private void penguins(Canvas c, float x) {
        floe(c, x, 207, 30);
        for (int i = 0; i < 4; i++) {
            float px = x - 15 + i * 8, y = 199.5f + i % 2 - (float) Math.abs(Math.sin(t * 3 + i)) * 0.8f;
            fill.setColor(0xff1d252c);
            at.set(px - 2, y - 8.4f, px + 2, y);
            c.drawRoundRect(at, 2, 2, fill);
            fill.setColor(mix(0xfffbfbf8, 0xff8b949a));
            at.set(px - 1.2f, y - 5.6f, px + 1.2f, y - 0.3f);
            c.drawRoundRect(at, 1.2f, 1.2f, fill);
            fill.setColor(mix(0xfff0a030, 0xff6b4a1c));
            c.drawRect(px - 3.2f, y - 7.4f, px - 1.8f, y - 6.7f, fill);
            c.drawRect(px - 1.6f, y - 0.3f, px + 1.6f, y + 0.6f, fill);
        }
    }

    /** Its tail comes up and goes down again, every ten seconds. */
    private void whale(Canvas c, float x, float y) {
        float k = t % 10 / 5;
        if (k >= 1) return;
        c.save();
        c.translate(x, y);
        c.scale(0.72f, 0.72f);
        c.clipRect(-50, -60, 50, 1);
        c.translate(0, 26 - 26 * (float) Math.sin(k * Math.PI));
        c.rotate(-30 + 25 * k);
        path.rewind();
        path.moveTo(-2.5f, 4);
        path.cubicTo(-3, -9, -2, -14, -1.6f, -17);
        path.cubicTo(-6, -25, -15, -26, -20, -23);
        path.cubicTo(-16, -31, -6, -31, 0, -24.5f);
        path.cubicTo(6, -31, 16, -31, 20, -23);
        path.cubicTo(15, -26, 6, -25, 1.6f, -17);
        path.cubicTo(2, -14, 3, -9, 2.5f, 4);
        path.close();
        fill.setColor(mix(0xff2b3a46, 0xff0e151b));
        c.drawPath(path, fill);
        c.restore();
        fill.setColor(0x90ffffff);
        for (int i = 0; i < 10; i++) c.drawCircle(x + (i - 4.5f) / 4.5f * 11, y + 1 - i * 7 % 4, 1.5f, fill);
    }

    // ------------------------------------------------------------ a lock

    private float up;   // How much higher the next chamber is than this one; below 0 on the way down.
    private float gone, rise;  // How far the ship has moved on, and how much higher or lower it is by that.

    /** How high the walls are so far ahead of the gate behind the ship. They rise shortly before each gate. */
    private float step(float ahead) { float k = (float) Math.floor(ahead / LONG); return k * up + up * ease((ahead - k * LONG - LONG + 26) / 26); }

    /** In the picture, ahead is to the left. */
    private float across(float ahead) { return 360 - ahead + gone; }

    /** The upper edge of a wall that stands so low, and everything below it. */
    private void wall(Canvas c, float y, int color) {
        path.rewind();
        path.moveTo(W + 4, H + 4);
        for (int x = W + 4; x >= -8; x -= 6) path.lineTo(x, y - step(360 - x + gone) + rise);
        path.lineTo(-8, H + 4);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    /**
     * The chamber fills or empties, the gates open, the ship moves on into the next one, and so on. course: where the ship goes; in "locks:160" about
     * that one leads up.
     */
    void lock(Canvas c, float course) {
        up = Math.abs(Sea.turn(course, numbers("locks", 160)[0])) < 90 ? LIFT : -LIFT;
        float t = this.t % LOOP, level = ease((t - 3) / 14), open = ease((t - 17) / 3), shut = ease(t / 3), low = 196;  // low: the water before, beside the ship.
        gone = ease((t - 20.5f) / 13.5f) * LONG;
        rise = gone / LONG * up;
        float ship = level * up;
        int top = mix(0xffcfc9bb, 0xff3a424b), face = mix(0xff9d968a, 0xff262d34), wet = mix(0xff6f6f62, 0xff181d22), post = mix(0xff737c85, 0xff59616b);
        land(c, 8);
        wall(c, 146, top);
        wall(c, 153, face);
        for (int i = -1; i < 9; i++) {  // Lamps.
            float ahead = i * 82.5f + 40, x = across(ahead), y = 147 - step(ahead) + rise;
            if (x < -12 || x > W + 12) continue;
            stroke(c, post, 1.1f, x, y, x, y - 30);
            stroke(c, post, 1.1f, x - 5, y - 30, x + 5, y - 30);
            if (dark > 0.4f) { fill.setColor(0x28ffd98a); c.drawCircle(x - 5, y - 29, 8, fill); c.drawCircle(x + 5, y - 29, 8, fill); }
            fill.setColor(dark > 0.4f ? 0xffffe2a6 : 0xffe9eef1);
            c.drawCircle(x - 5, y - 29, 1.5f, fill);
            c.drawCircle(x + 5, y - 29, 1.5f, fill);
        }
        for (int i = 0; i < 3; i++) house(c, across(i * LONG + LONG - 10), 147 - step(i * LONG + LONG - 10) + rise);
        int light = mix(0xff5f8f86, 0xff0d1f26), deep = mix(0xff2f6664, 0xff07141a);
        for (int k = -1; k < 3; k++) {  // The water. That ahead already stands as high as this one will, that behind as it did before.
            float right = across(k * LONG), left = across((k + 1) * LONG);
            if (right < -10 || left > W + 10) continue;
            float y = low - (k == 0 ? ship : k * up) + rise - 30;
            fill.setColor(wet);
            c.drawRect(left, y - 5 - (k == 0 ? (up > 0 ? ship : ship - up) * 0.3f : 0), right, y + 2, fill);
            fill.setColor(0xff000000);
            fill.setShader(new LinearGradient(0, y, 0, y + 50, light, deep, Shader.TileMode.CLAMP));
            c.drawRect(left, y, right, H, fill);
            fill.setShader(null);
            if (k != 0 || level <= 0 || level >= 1) continue;
            for (int i = 0; i < 22; i++) {  // It wells up where the water comes in.
                float go = (t * 0.8f + i / 22f) % 1;
                fill.setColor((int) (120 * (1 - go) * Math.min(1, 4 * level * (1 - level) + 0.3f)) << 24 | 0xffffff);
                c.drawCircle(left + 20 + i * 14.5f, y + 5 + i * 11 % 24, 1 + 3 * go, fill);
            }
        }
        gate(c, across(LONG), low + rise, open, Math.min(ship, up), Math.max(ship, up));
        gate(c, across(0), low + rise, 1 - shut, Math.min(-up, ship), Math.max(-up, ship));
        float water = low - ship + rise - 2;
        hull(c, water);
        wall(c, 191, top);
        for (int q = 0; q < 3; q++) {  // A yellow edge, and the rails that the engines run on.
            path.rewind();
            for (int x = -8; x <= W + 4; x += 6) { float y = (q == 0 ? 191.5f : q == 1 ? 199 : 204) - step(360 - x + gone) + rise; if (x == -8) path.moveTo(x, y); else path.lineTo(x, y); }
            line.setColor(q == 0 ? mix(0xffe3c04a, 0xff5e5128) : mix(0xff6b665c, 0xff191d22));
            line.setStrokeWidth(q == 0 ? 1.3f : 1);
            c.drawPath(path, line);
        }
        wall(c, 209, face);
        for (int i = 0; i < 4; i++) {  // Electric engines hold the ship with ropes.
            float x = i < 2 ? 78 + i * 26 : 242 + i * 26 - 26, rope = i < 2 ? x - 13 : x + 13, ahead = 360 - x + gone, y = 202 - step(ahead) + rise;
            stroke(c, mix(0xff4a4f55, 0xff90989f), 0.8f, x, y - 6.5f, rope, water - (i < 2 ? 17 : 13));
            engine(c, x, y, (float) Math.toDegrees(Math.atan2(step(ahead + 5) - step(ahead - 5), 10)));
        }
    }

    private void house(Canvas c, float x, float y) {
        if (x < -20 || x > W + 20) return;
        fill.setColor(mix(0xfff7f3e8, 0xff4a5058));
        c.drawRect(x - 15, y - 17, x + 15, y, fill);
        quad(c, mix(0xffc5533c, 0xff4a2a26), x - 18, y - 17, x - 9, y - 25, x + 9, y - 25, x + 18, y - 17);
        fill.setColor(dark > 0.4f ? 0xffffd98a : 0xff6d7f8b);
        for (int j = 0; j < 4; j++) c.drawRect(x - 12 + j * 7, y - 13, x - 8.5f + j * 7, y - 6, fill);
    }

    /** Two leaves that meet in a V, which points at the higher water. low and high: of the water on its two sides. */
    private void gate(Canvas c, float x, float y, float open, float low, float high) {
        float k = 1 - open, v = up > 0 ? 1 : -1;
        if (x < -20 || x > W + 20 || k < 0.04f) return;
        float top = y - high - 36, tall = y - low - 28 - top, hinge = x + 6 * v, tip = hinge - 18 * v * k, far = top + 19 * k, near = top + 39 - 20 * k;
        int rail = mix(0xffe6ebee, 0xff6d7780);
        quad(c, mix(0xff59656c, 0xff1d242a), hinge, top, tip, far, tip, far + tall, hinge, top + tall);
        stroke(c, rail, 1.1f, hinge, top - 3, tip, far - 3);
        stroke(c, rail, 0.8f, hinge, top, tip, far);
        quad(c, mix(0xff737f86, 0xff262e35), hinge, top + 39, tip, near, tip, near + tall, hinge, top + 39 + tall);
        stroke(c, rail, 1.1f, hinge, top + 36, tip, near - 3);
        stroke(c, rail, 0.8f, hinge, top + 39, tip, near);
        for (int i = 1; i < 4; i++) stroke(c, 0x50000000, 0.8f, hinge, top + 39 + tall * i / 4, tip, near + tall * i / 4);
    }

    private void engine(Canvas c, float x, float y, float tilt) {
        c.save();
        c.translate(x, y);
        c.rotate(tilt);
        fill.setColor(0x38000000);
        c.drawRect(-9, -0.4f, 10, 1.2f, fill);
        fill.setColor(mix(0xffb9c2c8, 0xff4d565e));
        c.drawRect(-8, -6.4f, 8, -0.8f, fill);
        fill.setColor(mix(0xffe8b63a, 0xff6b5a2c));
        c.drawRect(-8, -2.6f, 8, -1.5f, fill);
        fill.setColor(mix(0xffd5dce0, 0xff59636c));
        c.drawRect(-7.4f, -10, -2.6f, -6, fill);
        c.drawRect(2.6f, -10, 7.4f, -6, fill);
        fill.setColor(dark > 0.4f ? 0xffffe2a6 : 0xff2b3a46);
        c.drawRect(-6.6f, -9.2f, -3.4f, -7.2f, fill);
        c.drawRect(3.4f, -9.2f, 6.6f, -7.2f, fill);
        fill.setColor(mix(0xff59636c, 0xff20262d));
        c.drawCircle(0, -6.6f, 1.7f, fill);
        fill.setColor(0xff22282e);
        for (int i = 0; i < 4; i++) c.drawCircle(i < 2 ? -5.6f + i * 3.2f : 2.4f + (i - 2) * 3.2f, -0.6f, 1.1f, fill);
        c.restore();
    }
}
