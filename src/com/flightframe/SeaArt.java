package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/** A cruise ship on the water, on its card: the waves are as high and as long as they are out there, and in port it is tied to a pier, or lies at anchor off the shore. */
final class SeaArt {
    private static final float WATER = 158, BERTH = 180.5f, FAR = 142;  // The height of the waterline in the picture, at sea and at the quay, and of the shore behind the ship there.
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF at = new RectF();
    private Bitmap side;
    private Bitmap lit;  // The windows that shine at night.
    private Bitmap shore, lamps;  // What stands behind a ship in port, and its lights.
    private Bitmap tender, pontoon;  // At anchor: the boats that take people ashore, and where they step into them.
    static final float BOAT = 34;
    private static final float ROADS = 168, SMALLER = 0.76f;  // The waterline at anchor, and how large the ship is there for one at the quay.

    SeaArt() { line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); }

    void side(Bitmap b, Bitmap windows, Bitmap land, Bitmap lights) { side = b; lit = windows; shore = land; lamps = lights; }

    /** Whether there is a port behind a ship that isn't in it yet, or has just left it. */
    boolean near(boolean tied, boolean off) { return shore != null && !tied && !off; }

    void boats(Bitmap t, Bitmap p) { tender = t; pontoon = p; }

    /** What sailors call waves this high. */
    static String called(float metres) {
        return metres < 0.1f ? "Like glass" : metres < 0.5f ? "Smooth sea" : metres < 1.25f ? "Slight sea" : metres < 2.5f ? "Moderate sea" : metres < 4 ? "Rough sea" : metres < 6 ? "Very rough sea" : "High sea";
    }

    /** tied: to the pier. off: at anchor off the shore. high: of the waves in meters, -1 when not known. period: in seconds. dark: from 0 by day to 1 at night. */
    void draw(Canvas c, int w, int h, boolean tied, boolean off, float high, float period, float knots, float dark, long now) { draw(c, w, h, tied, off, high, period, knots, dark, now, null, null); }

    /** The same with the weather, and with a place worth seeing behind the ship. Both can be null. */
    void draw(Canvas c, int w, int h, boolean tied, boolean off, float high, float period, float knots, float dark, long now, Skies skies, ScenicArt place) {
        gray = skies == null ? 0 : skies.gray();
        float t = now % 3600000 / 1000f, waves = tied ? 0.15f : high < 0 ? 0.6f : high;
        float swell = Math.min(13, 0.9f + waves * 2.3f), wide = tied ? 46 : Math.max(44, Math.min(170, 1.4f * (period > 0 ? period * period : 30)));
        boolean near = near(tied, off), small = near || place != null, land = tied || off || small;  // small: as far out as at a place worth seeing.
        int far = water(0xff5f9dbb, 0xff0c1c2c, dark), deep = water(0xff17618c, 0xff061220, dark), front = water(0xff1f76a3, 0xff0a1b2b, dark);
        fill.setColor(0xff000000);
        float sea = land ? FAR - 4 : 118, water = tied ? BERTH : off ? ROADS : small ? ScenicArt.WATER : WATER, size = off ? SMALLER : small ? ScenicArt.SIZE : 1;
        fill.setShader(new LinearGradient(0, sea, 0, h, far, deep, Shader.TileMode.CLAMP));
        c.drawRect(0, sea, w, h, fill);
        fill.setShader(null);
        if (shore != null) { at.set(0, FAR - w * ShipArt.SHORE, w, FAR); picture(c, shore, lamps, skies == null ? dark : Math.max(dark, skies.dull())); }
        if (place != null) place.far(c);
        float run = tied || off ? 5 : 12 + knots * 2.2f;  // The water goes by to the right, as the bow points to the left.
        wave(c, w, land ? 153 : 137, swell * 0.4f, wide * 0.6f, t * run * 0.45f, h, water(0xff3f86aa, 0xff0b1a29, dark));
        if (place != null) place.middle(c);
        if (skies != null) skies.veil(c, w, h, sea, sea, dark);
        float slow = Math.max(3.2f, period), beat = (float) Math.sin(t * 2 * Math.PI / slow), heave = tied ? beat * 0.3f : beat * swell * 0.2f;
        c.save();
        c.translate(w / 2f, water + heave);
        if (!tied) c.rotate((float) Math.sin(t * 2 * Math.PI / slow + 1.2) * Math.min(1.7f, waves * 0.33f));
        c.scale(size, size);
        if (off) chain(c, dark);
        if (side != null) {
            float k = 336f / ShipArt.LONG;
            at.set(-168, -ShipArt.DEEP * k, 168, (ShipArt.HIGH - ShipArt.DEEP) * k);
            picture(c, side, lit, dark);
        }
        if (off && pontoon != null) { at.set(STEP - BOAT / 2 / size, 3 - BOAT * ShipArt.DEEP / 1000 / size, STEP + BOAT / 2 / size, 3 + BOAT * (ShipArt.HIGH - ShipArt.DEEP) / 1000 / size); picture(c, pontoon, null, dark); }
        c.restore();
        if (tied) { pier(c, w, h, water + heave, dark); return; }  // It hides the water in front.
        wave(c, w, water + 4, swell * 0.55f, wide * 0.85f, t * run, h, front);
        if (off && tender != null) { boat(c, w, t / 56 + 0.5f, dark); boat(c, w, t / 56, dark); }
        if (waves > 1.2f) caps(c, w, water + 4, swell * 0.55f, wide * 0.85f, t * run, dark);
        if (knots > 2) bow(c, w / 2f - 166 * size, water + 3 + heave, knots * size, t, dark);
        wave(c, w, water + 20, swell * 0.8f, wide * 1.15f, t * run * 1.35f, h, water(0xff175d86, 0xff081624, dark));
        if (waves > 1.8f) caps(c, w, water + 20, swell * 0.8f, wide * 1.15f, t * run * 1.35f, dark);
        if (water + 40 < h + swell) wave(c, w, water + 40, swell, wide * 1.5f, t * run * 1.8f, h, water(0xff114a6d, 0xff050f1a, dark));
    }

    private float gray;  // How cloudy it is.

    /** Under clouds the sea is gray too. */
    private int water(int day, int night, float dark) { return RocketArt.mix(gray > 0 ? RocketArt.mix(day, 0xff4c6069, gray * 0.5f) : day, night, dark); }

    private static final float STEP = 42;  // Where the pontoon is, from the middle of the ship.

    private void chain(Canvas c, float dark) {
        line.setColor(RocketArt.mix(0xff59636c, 0xff2a323a, dark));
        line.setStrokeWidth(1.5f);
        c.drawLine(-152, -15, -166, 6, line);
    }

    /** One boat on its way between the ship and the shore. go: how many times it has been there and back. */
    private void boat(Canvas c, int w, float go, float dark) {
        go -= (float) Math.floor(go);
        float ship = w / 2f + STEP * SMALLER + BOAT * 0.86f, land = w - 13, k;  // k: from 0 at the ship to 1 at the shore.
        boolean out = go >= 0.2f && go < 0.72f;
        if (go < 0.2f) k = 0; else if (go < 0.5f) k = ease((go - 0.2f) / 0.3f); else if (go < 0.7f) k = 1; else k = 1 - ease((go - 0.7f) / 0.3f);
        float near = ease(Math.max(0, (k - 0.55f) / 0.45f)), x = ship + (land - ship) * k, y = ROADS + 8 + (FAR + 9 - ROADS - 8) * near, size = 1 - 0.42f * near;
        boolean moves = k > 0 && k < 1;
        c.save();
        c.translate(x, y + (float) Math.sin(go * 56 * 1.9) * 0.5f);
        c.scale(out ? -size : size, size);
        if (moves) {
            line.setColor((int) (170 - 90 * dark) << 24 | 0xffffff);
            line.setStrokeWidth(1.2f);
            c.drawLine(BOAT * 0.4f, 0, BOAT * 0.72f, 0.6f, line);
            c.drawLine(-BOAT * 0.42f, 0.3f, -BOAT * 0.3f, -0.8f, line);
        }
        at.set(-BOAT / 2, -BOAT * ShipArt.DEEP / 1000, BOAT / 2, BOAT * (ShipArt.HIGH - ShipArt.DEEP) / 1000);
        picture(c, tender, null, dark);
        if (dark > 0.4f) { fill.setColor(0xb0ffd98a); c.drawRect(-BOAT * 0.17f, -BOAT * 0.142f, BOAT * 0.25f, -BOAT * 0.112f, fill); }
        c.restore();
    }

    private static float ease(float k) { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); }

    /** Darker at night, with its lights on. */
    private void picture(Canvas c, Bitmap b, Bitmap lights, float dark) {
        image.setColorFilter(dark < 0.05f ? null : new LightingColorFilter(RocketArt.mix(0xffffffff, 0xff5c6680, dark), 0));
        c.drawBitmap(b, null, at, image);
        if (dark <= 0.4f || lights == null) return;
        image.setColorFilter(null);
        image.setAlpha((int) (180 * Math.min(1, (dark - 0.4f) * 2)));
        c.drawBitmap(lights, null, at, image);
        image.setAlpha(255);
    }

    /** A port by itself, for its card: the sky, what stands there and the water, which doesn't move. */
    void port(Canvas c, RectF room, Bitmap land, Bitmap lights, float dark) {
        float water = room.bottom - 22, wide = room.width();
        fill.setColor(0xff000000);
        fill.setShader(new LinearGradient(0, room.top, 0, room.bottom, Scene.high(dark), Scene.low(dark), Shader.TileMode.CLAMP));
        c.drawRoundRect(room, 18, 18, fill);
        if (land != null) { at.set(room.left, water - wide * ShipArt.SHORE, room.right, water); picture(c, land, lights, dark); }
        path.rewind();
        path.moveTo(room.left, water);
        path.lineTo(room.right, water);
        path.lineTo(room.right, room.bottom - 18);
        path.quadTo(room.right, room.bottom, room.right - 18, room.bottom);
        path.lineTo(room.left + 18, room.bottom);
        path.quadTo(room.left, room.bottom, room.left, room.bottom - 18);
        path.close();
        fill.setShader(new LinearGradient(0, water, 0, room.bottom, RocketArt.mix(0xff3f86aa, 0xff0b1a29, dark), RocketArt.mix(0xff17618c, 0xff061220, dark), Shader.TileMode.CLAMP));
        c.drawPath(path, fill);
        fill.setShader(null);
    }

    private static float height(float x, float shift, float wide, float swell) {
        double a = (x - shift) * 2 * Math.PI / wide;
        return (sin(a) + 0.35f * sin(a * 0.57 + 1.3) + 0.18f * sin(2 * a + 0.4)) * swell;  // Uneven, and a little steeper on one side.
    }

    private static final float[] SINES = new float[2048];
    static { for (int i = 0; i < SINES.length; i++) SINES[i] = (float) Math.sin(i * 2 * Math.PI / SINES.length); }

    /** Off by a hundredth of a pixel at most. Android's own is slow, and the sea takes a thousand of them for each picture, twelve times a second. */
    private static float sin(double a) { return SINES[(int) Math.round(a * (SINES.length / (2 * Math.PI))) & SINES.length - 1]; }

    private void wave(Canvas c, int w, float y, float swell, float wide, float shift, int h, int color) {
        path.rewind();
        path.moveTo(0, h);
        for (int x = 0; x <= w; x += 8) path.lineTo(x, y - height(x, shift, wide, swell));
        path.lineTo(w, h);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    /** White tops, where the water is highest. */
    private void caps(Canvas c, int w, float y, float swell, float wide, float shift, float dark) {
        line.setColor((int) (200 - 110 * dark) << 24 | 0xffffff);
        line.setStrokeWidth(1.5f);
        float a, b = height(4, shift, wide, swell);
        for (int x = 4; x < w; x += 7) {
            a = b;
            b = height(x + 7, shift, wide, swell);
            if (a > swell * 0.85f && b > swell * 0.75f) c.drawLine(x, y - a, x + 7, y - b, line);
        }
    }

    /** The white water at the bow, and along the hull. */
    private void bow(Canvas c, float x, float y, float knots, float t, float dark) {
        float big = Math.min(1, knots / 20);
        int white = (int) (225 - 110 * dark);
        for (int i = 0; i < 9; i++) {
            float go = ((i / 9f + t * 0.55f) % 1), r = (1.6f + 2.6f * (1 - go)) * big;
            fill.setColor((int) (white * (1 - go)) << 24 | 0xffffff);
            c.drawCircle(x + 9 + go * 66, y - 2.5f * big * (1 - go) + (i % 3) * 0.9f, r, fill);
        }
        line.setStrokeWidth(1.3f);
        for (int i = 0; i < 6; i++) {
            float go = (i / 6f + t * 0.16f) % 1;
            line.setColor((int) (white * 0.55f * (1 - go * 0.6f)) << 24 | 0xffffff);
            c.drawLine(x + 70 + go * 262, y + 1, x + 92 + go * 262, y + 1.6f, line);
        }
    }

    /** The quay in front of the ship, with its ropes, fenders and gangways. water: the ship's waterline, a little below the edge of the quay. */
    private void pier(Canvas c, int w, int h, float water, float dark) {
        float top = h - 38, bow = w / 2f - 168, stern = w / 2f + 168;
        for (int x = 40; x < w; x += 58) {  // Fenders, between the hull and the quay.
            fill.setColor(RocketArt.mix(0xff2b3138, 0xff0c0f13, dark));
            c.drawRoundRect(x, top - 2.5f, x + 9, top + 4, 2.5f, 2.5f, fill);
        }
        fill.setColor(RocketArt.mix(0xffc4beb2, 0xff39414a, dark));
        c.drawRect(0, top, w, top + 15, fill);
        fill.setColor(RocketArt.mix(0xffa8a294, 0xff2b323a, dark));
        for (int x = -20; x < w; x += 44) {  // Joints between the slabs.
            path.rewind();
            path.moveTo(x + 8, top); path.lineTo(x + 9, top); path.lineTo(x + 1.2f, top + 15); path.lineTo(x, top + 15); path.close();
            c.drawPath(path, fill);
        }
        fill.setColor(RocketArt.mix(0xffe3c04a, 0xff5e5128, dark));
        c.drawRect(0, top + 1.2f, w, top + 2.4f, fill);
        fill.setColor(RocketArt.mix(0xffd9d4c9, 0xff454e58, dark));
        c.drawRect(0, top + 14, w, top + 17, fill);
        fill.setColor(RocketArt.mix(0xff8d877b, 0xff20262d, dark));
        c.drawRect(0, top + 17, w, h, fill);
        fill.setColor(RocketArt.mix(0xff6b665c, 0xff151a1f, dark));
        for (int x = 14; x < w; x += 46) c.drawRoundRect(x, top + 19, x + 9, h, 2, 2, fill);
        // Lines from the bow and the stern: one ahead, one across and a spring that runs the other way.
        float[][] lines = {{bow + 20, 14, 11, 9}, {bow + 25, 13, 40, 7}, {bow + 30, 12, 92, 9}, {stern - 9, 13, w - 11, 9}, {stern - 15, 13, w - 40, 7}, {stern - 20, 12, w - 92, 9}};
        for (float[] l : lines) bollard(c, l[2], top + l[3], dark);
        for (float[] l : lines) rope(c, l[0], water - l[1], l[2], top + l[3] - 3.4f, dark);
        // Ashore through two doors low in the hull, where hardly any ship has its name.
        gangway(c, w * 0.595f, water - 3.5f, 19, top + 12 - water + 3.5f, dark);
        gangway(c, w * 0.665f, water - 3.5f, 19, top + 12 - water + 3.5f, dark);
        tent(c, w * 0.535f, top + 13, dark);
        for (int i = 0; i < 9; i++) person(c, w * (i < 3 ? 0.575f : i < 6 ? 0.667f : 0.755f) + i % 3 * 4.6f, top + 9.5f + i * 7 % 5, i, dark);
        for (float x : new float[] {7, w - 15}) {
            line.setColor(RocketArt.mix(0xff737c85, 0xff59616b, dark));
            line.setStrokeWidth(1.4f);
            c.drawLine(x, top - 14, x, top + 8, line);
            c.drawLine(x, top - 14, x + 4, top - 15, line);
            if (dark > 0.4f) {
                fill.setColor(0x30ffd98a);
                c.drawCircle(x + 5, top - 14, 9, fill);
                fill.setColor(0x18ffd98a);
                at.set(x - 13, top + 4, x + 23, top + 13);
                c.drawOval(at, fill);
            }
            fill.setColor(dark > 0.4f ? 0xffffe2a6 : 0xffe9eef1);
            c.drawCircle(x + 5, top - 14, 1.7f, fill);
        }
    }

    private void bollard(Canvas c, float x, float y, float dark) {
        fill.setColor(0x40000000);
        at.set(x - 5, y - 1, x + 7, y + 2);
        c.drawOval(at, fill);
        fill.setColor(RocketArt.mix(0xff3a434c, 0xff14181c, dark));
        c.drawRoundRect(x - 2.6f, y - 6, x + 2.6f, y + 1, 1, 1, fill);
        fill.setColor(RocketArt.mix(0xffe0b23c, 0xff6b5a2c, dark));
        c.drawRoundRect(x - 4.4f, y - 8, x + 4.4f, y - 5, 1.5f, 1.5f, fill);
    }

    /** A thick line that hangs a little, with a loop round the bollard and a disc that keeps rats off. */
    private void rope(Canvas c, float x1, float y1, float x2, float y2, float dark) {
        float mx = (x1 + x2) / 2, my = (y1 + y2) / 2 + 1.5f + Math.abs(x2 - x1) * 0.045f;
        path.rewind();
        path.moveTo(x1, y1);
        path.quadTo(mx, my, x2, y2);
        path.addOval(x2 - 3, y2 - 1, x2 + 3, y2 + 1.4f, Path.Direction.CW);
        line.setColor(RocketArt.mix(0xff6d5c3a, 0xff1d1a14, dark));
        line.setStrokeWidth(2.3f);
        c.drawPath(path, line);
        line.setColor(RocketArt.mix(0xfff0e2bd, 0xff7c7560, dark));
        line.setStrokeWidth(1.2f);
        c.drawPath(path, line);
        float k = 0.4f, x = (1 - k) * (1 - k) * x1 + 2 * k * (1 - k) * mx + k * k * x2, y = (1 - k) * (1 - k) * y1 + 2 * k * (1 - k) * my + k * k * y2;
        fill.setColor(RocketArt.mix(0xffd7dde1, 0xff5b646d, dark));
        at.set(x - 1.3f, y - 2.8f, x + 1.3f, y + 2.8f);
        c.drawOval(at, fill);
        fill.setColor(RocketArt.mix(0xff27303a, 0xff0b0e12, dark));
        c.drawCircle(x1, y1, 1.3f, fill);
    }

    /** From an open door low in the hull a ramp with rails, down to the quay and towards the viewer. x, y: its upper left corner. */
    private void gangway(Canvas c, float x, float y, float out, float down, float dark) {
        fill.setColor(RocketArt.mix(0xffcfd7dc, 0xff59636c, dark));  // The door, with its flap folded away beside it.
        c.drawRect(x - 5.4f, y - 6.2f, x - 0.8f, y + 0.6f, fill);
        fill.setColor(RocketArt.mix(0xff141b21, 0xffe9bf74, dark > 0.4f ? 0.9f : 0));
        c.drawRect(x - 0.6f, y - 6.6f, x + 6.2f, y + 0.6f, fill);
        fill.setColor(0x38000000);
        quad(c, x + 3, y + down, x + out + 1, y + down, x + out + 10, y + down + 2, x + 6, y + down + 2.4f);
        int metal = RocketArt.mix(0xffe9eef1, 0xff6d7780, dark);
        rails(c, x + 5.6f, y, out + 2.4f, down - 0.6f, RocketArt.mix(0xffb4bfc7, 0xff515b64, dark));  // On the far side.
        fill.setColor(RocketArt.mix(0xff77838c, 0xff333b43, dark));  // What one walks on.
        quad(c, x, y, x + 5.6f, y, x + out + 8, y + down - 0.6f, x + out, y + down);
        line.setColor(RocketArt.mix(0xffa9b4bc, 0xff48515a, dark));
        line.setStrokeWidth(0.5f);
        for (int i = 1; i < 9; i++) { float k = i / 9f; c.drawLine(x + out * k, y + down * k, x + 5.6f + (out + 2.4f) * k, y + (down - 0.6f) * k, line); }
        for (int i = 0; i < 3; i++) { float k = 0.2f + i * 0.27f; person(c, x + 2.8f + (out + 1.2f) * k, y + down * k + 0.4f, i + (int) x, dark); }
        fill.setColor(metal);  // The near side: a white beam, and rails above it.
        quad(c, x, y - 0.4f, x + out, y + down - 0.4f, x + out, y + down + 1.4f, x, y + 1.4f);
        fill.setColor(RocketArt.mix(0xff2f6fb0, 0xff1b3352, dark));
        quad(c, x, y + 0.6f, x + out, y + down + 0.6f, x + out, y + down + 1.4f, x, y + 1.4f);
        rails(c, x, y, out, down, metal);
        fill.setColor(RocketArt.mix(0xffe3c04a, 0xff5e5128, dark));  // The plate at its foot.
        quad(c, x + out, y + down, x + out + 8, y + down - 0.6f, x + out + 9.6f, y + down + 0.6f, x + out + 1.6f, y + down + 1.4f);
    }

    private void rails(Canvas c, float x, float y, float out, float down, int color) {
        line.setColor(color);
        line.setStrokeWidth(0.7f);
        c.drawLine(x, y - 3.4f, x + out, y + down - 3.4f, line);
        line.setStrokeWidth(0.45f);
        c.drawLine(x, y - 1.8f, x + out, y + down - 1.8f, line);
        for (int i = 0; i <= 6; i++) c.drawLine(x + out * i / 6, y + down * i / 6 - 3.4f, x + out * i / 6, y + down * i / 6, line);
    }

    private void person(Canvas c, float x, float y, int which, float dark) {
        int[] shirts = {0xffd8483a, 0xffffffff, 0xff2f8fd0, 0xfff0b51f, 0xff2f9f7c, 0xffe07ab0};
        fill.setColor(RocketArt.mix(0xff39434d, 0xff14181c, dark));
        c.drawRect(x - 0.8f, y - 2, x + 0.8f, y, fill);
        fill.setColor(RocketArt.mix(shirts[which % 6], 0xff20262d, dark * 0.65f));
        c.drawRoundRect(x - 1.1f, y - 4.2f, x + 1.1f, y - 1.7f, 0.5f, 0.5f, fill);
        fill.setColor(RocketArt.mix(which % 3 == 0 ? 0xff7a4d33 : 0xffd9a684, 0xff20262d, dark * 0.6f));
        c.drawCircle(x, y - 5, 0.95f, fill);
    }

    /** A white tent, where the crew checks who comes back. */
    private void tent(Canvas c, float x, float y, float dark) {
        line.setColor(RocketArt.mix(0xffdfe5e9, 0xff59636c, dark));
        line.setStrokeWidth(0.8f);
        for (float a : new float[] {-9, -3, 3, 9}) c.drawLine(x + a, y - 8, x + a, y - (Math.abs(a) < 4 ? 2 : 0), line);
        person(c, x - 4, y - 1, 1, dark);
        person(c, x + 2, y - 0.5f, 2, dark);
        fill.setColor(RocketArt.mix(0xffffffff, 0xff77828c, dark));
        path.rewind();
        path.moveTo(x - 11, y - 7.6f); path.quadTo(x - 2, y - 10, x, y - 15); path.quadTo(x + 2, y - 10, x + 11, y - 7.6f); path.close();
        c.drawPath(path, fill);
        fill.setColor(RocketArt.mix(0xffc9d4dc, 0xff515c66, dark));
        quad(c, x - 11, y - 7.6f, x + 11, y - 7.6f, x + 10.4f, y - 6.2f, x - 10.4f, y - 6.2f);
    }

    private void quad(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        path.rewind();
        path.moveTo(x1, y1); path.lineTo(x2, y2); path.lineTo(x3, y3); path.lineTo(x4, y4); path.close();
        c.drawPath(path, fill);
    }
}
