package com.flightframe;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import java.util.List;

/**
 * Draws rockets from the side, their launch pads and landing places. One unit is a meter; 0, 0 is the middle of the
 * rocket's foot, and up is less. Everything is a little wider than in life, or most rockets would be thin lines.
 */
final class RocketArt {
    static final float WIDER = 1.25f;
    private static final int STEEL = 0xff8b939c, DARK = 0xff3a4149, LIGHT = 0xffb4bbc2, BLACK = 0xff1d1f23, CONCRETE = 0xff777c80;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), hot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    RocketArt() { line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); }

    // ------------------------------------------------------------ pieces

    private void rect(Canvas c, float l, float t, float r, float b, int color) { fill.setColor(color); c.drawRect(l, t, r, b, fill); }
    private void bar(Canvas c, float x0, float y0, float x1, float y1, float wide, int color) { line.setColor(color); line.setStrokeWidth(wide); c.drawLine(x0, y0, x1, y1, line); }

    static int mix(int a, int b, float k) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) out |= Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * k) << s;
        return out;
    }

    /** A round body, seen from the side: bright on the left, in shade on the right. */
    private void tube(Canvas c, float x, float foot, float wide, float tall, int color) {
        float h = wide * WIDER / 2;
        rect(c, x - h, foot - tall, x + h, foot, color);
        rect(c, x - h * 0.72f, foot - tall, x - h * 0.3f, foot, mix(color, 0xffffffff, 0.35f));
        rect(c, x + h * 0.25f, foot - tall, x + h, foot, mix(color, 0xff000000, 0.16f));
        rect(c, x + h * 0.7f, foot - tall, x + h, foot, mix(color, 0xff000000, 0.32f));
    }

    /** A pointed top that begins as wide as under and gets as wide as wide. */
    private void fairing(Canvas c, float x, float foot, float under, float wide, float tall, int color) {
        float u = under * WIDER / 2, h = wide * WIDER / 2, neck = wide > under ? Math.min(wide * 0.5f, tall * 0.15f) : 0, up = Math.min(tall * 0.62f, wide * 1.7f);
        for (int i = 0; i < 2; i++) {
            path.rewind();
            float in = i == 0 ? -1 : 0.25f;  // The whole, then its shaded side.
            path.moveTo(x + u * in, foot);
            path.lineTo(x + h * in, foot - neck);
            path.lineTo(x + h * in, foot - tall + up);
            path.cubicTo(x + h * in, foot - tall + up * 0.45f, x + h * 0.45f * in, foot - tall + up * 0.08f, x, foot - tall);
            path.cubicTo(x + h * 0.45f, foot - tall + up * 0.08f, x + h, foot - tall + up * 0.45f, x + h, foot - tall + up);
            path.lineTo(x + h, foot - neck);
            path.lineTo(x + u, foot);
            path.close();
            fill.setColor(i == 0 ? color : mix(color, 0xff000000, 0.18f));
            c.drawPath(path, fill);
        }
        rect(c, x - h * 0.7f, foot - tall + up, x - h * 0.35f, foot - neck, mix(color, 0xffffffff, 0.4f));
    }

    private void poly(Canvas c, int color, float... p) {
        path.rewind();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    private void nozzles(Canvas c, float x, float foot, float wide, int n) {
        float h = wide * WIDER / 2, one = h * 2 / (n + 0.4f);
        for (int i = 0; i < n; i++) {
            float m = x - h + one * (i + 0.7f);
            poly(c, 0xff2c2f34, m - one * 0.25f, foot, m + one * 0.25f, foot, m + one * 0.42f, foot + one * 0.75f, m - one * 0.42f, foot + one * 0.75f);
        }
    }

    // ------------------------------------------------------------ rockets

    /** A part from the livery file: first, second, top or booster. False when it has none. side: 1 to see it from the other side. */
    private boolean part(Canvas c, Rocket k, String what, float x, float foot, int side) {
        Craft a = Craft.of(k.kind + " " + what);
        if (a == null) return false;
        c.save();
        c.translate(x, foot);
        c.scale(side > 0 ? -WIDER : WIDER, 1);
        a.draw(c);
        c.restore();
        return true;
    }

    /** Something in the livery file that isn't part of a rocket. False when it has none by this name. */
    private static boolean own(Canvas c, String name, float x, float y) {
        Craft a = Craft.of(name);
        if (a == null) return false;
        c.save();
        c.translate(x, y);
        a.draw(c);
        c.restore();
        return true;
    }

    /** The part that goes on to orbit, standing at foot. */
    void upper(Canvas c, Rocket k, float foot, boolean fairing) {
        Rocket.Part s = k.second, t = k.top;
        if (k.nose == Rocket.SHIP) { if (!part(c, k, "top", 0, foot, 0)) ship(c, foot, t); c.save(); c.translate(0, foot); pieces(c, k, '2', 0); c.restore(); return; }
        if (!part(c, k, "second", 0, foot, 0)) tube(c, 0, foot, s.wide, s.tall, s.color);
        float at = foot - s.tall, h = t.wide * WIDER / 2;
        Craft real = k.nose == Rocket.DRAGON ? Craft.of(Craft.of(k.load() + " up") != null ? k.load() + " up" : "Crew Dragon up") : k.nose == Rocket.STARLINER ? Craft.of("Starliner launch") : k.nose == Rocket.ORION ? Craft.of("Orion launch") : fairing ? null : Craft.of(k.load() + " load");
        if (real != null) {
            c.save();
            c.translate(0, at);
            c.scale(WIDER, 1);
            real.draw(c);
            c.restore();
        } else if (k.nose == Rocket.DRAGON) {
            tube(c, 0, at, t.wide * 0.92f, t.tall * 0.45f, 0xffe9ebed);
            rect(c, 0, at - t.tall * 0.45f, h * 0.92f, at, 0xff26292f);  // Solar cells on one side of its trunk.
            float y = at - t.tall * 0.45f;
            path.rewind();
            path.moveTo(-h, y); path.lineTo(-h * 0.62f, y - t.tall * 0.4f);
            path.quadTo(-h * 0.45f, y - t.tall * 0.55f, 0, y - t.tall * 0.55f);
            path.quadTo(h * 0.45f, y - t.tall * 0.55f, h * 0.62f, y - t.tall * 0.4f);
            path.lineTo(h, y); path.close();
            fill.setColor(t.color); c.drawPath(path, fill);
            poly(c, mix(t.color, 0xff000000, 0.16f), h * 0.3f, y, h, y, h * 0.62f, y - t.tall * 0.4f, h * 0.2f, y - t.tall * 0.5f);
            rect(c, -h * 0.45f, y - t.tall * 0.27f, -h * 0.15f, y - t.tall * 0.17f, BLACK);
            rect(c, h * 0.05f, y - t.tall * 0.27f, h * 0.35f, y - t.tall * 0.17f, BLACK);
        } else if (k.nose == Rocket.STARLINER) {
            float m = t.tall * 0.45f, y = at - m;
            poly(c, 0xffcfd4d8, -s.wide * WIDER / 2, at, s.wide * WIDER / 2, at, h, at - m * 0.35f, h, y, -h, y, -h, at - m * 0.35f);
            poly(c, 0xffeceeef, -h, y, h, y, h * 0.36f, y - t.tall * 0.5f, -h * 0.36f, y - t.tall * 0.5f);
            poly(c, 0xff5f6b78, h * 0.35f, y, h, y, h * 0.36f, y - t.tall * 0.5f, h * 0.12f, y - t.tall * 0.5f);
            rect(c, -h * 0.4f, y - t.tall * 0.24f, -h * 0.12f, y - t.tall * 0.13f, BLACK);
        } else if (k.nose == Rocket.ORION) {
            poly(c, 0xffd9a066, -s.wide * WIDER / 2, at, s.wide * WIDER / 2, at, h, at - 3, -h, at - 3);
            tube(c, 0, at - 3, t.wide, 4, 0xfff0f0f0);
            poly(c, 0xfff0f0f0, -h, at - 7, h, at - 7, h * 0.22f, at - 12, -h * 0.22f, at - 12);
            rect(c, -h * 0.2f, at - t.tall + 1.5f, h * 0.2f, at - 12, 0xffe6e6e6);
            poly(c, 0xffe6e6e6, -h * 0.2f, at - t.tall + 1.6f, h * 0.2f, at - t.tall + 1.6f, 0, at - t.tall);
        } else if (fairing && part(c, k, k.nose == Rocket.TOWER ? "crew" : "top", 0, at, 0)) {  // Done.
        } else if (k.nose == Rocket.TOWER) {
            fairing(c, 0, at, s.wide, t.wide, t.tall * 0.75f, t.color);
            rect(c, -0.4f, at - t.tall, 0.4f, at - t.tall * 0.72f, 0xffd8d8d4);
            poly(c, 0xffd8d8d4, -0.9f, at - t.tall * 0.92f, 0.9f, at - t.tall * 0.92f, 0, at - t.tall * 1.05f);
        } else if (fairing) fairing(c, 0, at, s.wide, t.wide, t.tall, t.color);
        else {  // The fairing has come off.
            tube(c, 0, at, t.wide * 0.55f, t.tall * 0.5f, 0xffd2b15c);
            rect(c, -t.wide * 0.2f, at - t.tall * 0.42f, t.wide * 0.1f, at - t.tall * 0.12f, 0xff4d5a86);
        }
        if (fairing) { c.save(); c.translate(0, foot); pieces(c, k, '2', 0); c.restore(); }
    }

    private void ship(Canvas c, float foot, Rocket.Part t) {
        float h = t.wide * WIDER / 2, w = t.wide;
        // The flaps, then the hull, whose right half has black tiles.
        poly(c, 0xff2a2c31, h * 0.7f, foot - 1, h + w * 0.42f, foot - 2, h + w * 0.42f, foot - 8, h * 0.9f, foot - 14);
        poly(c, 0xff80868d, -h * 0.7f, foot - 1, -h - w * 0.42f, foot - 2, -h - w * 0.42f, foot - 8, -h * 0.9f, foot - 14);
        poly(c, 0xff2a2c31, h * 0.6f, foot - t.tall + 9, h + w * 0.2f, foot - t.tall + 12.5f, h + w * 0.2f, foot - t.tall + 16, h * 0.8f, foot - t.tall + 17);
        poly(c, 0xff80868d, -h * 0.6f, foot - t.tall + 9, -h - w * 0.2f, foot - t.tall + 12.5f, -h - w * 0.2f, foot - t.tall + 16, -h * 0.8f, foot - t.tall + 17);
        fairing(c, 0, foot, t.wide, t.wide, t.tall, t.color);
        path.rewind();
        float up = Math.min(t.tall * 0.62f, t.wide * 1.7f);
        path.moveTo(h * 0.15f, foot); path.lineTo(h * 0.15f, foot - t.tall + up);
        path.cubicTo(h * 0.15f, foot - t.tall + up * 0.45f, h * 0.05f, foot - t.tall + up * 0.1f, 0, foot - t.tall);
        path.cubicTo(h * 0.45f, foot - t.tall + up * 0.08f, h, foot - t.tall + up * 0.45f, h, foot - t.tall + up);
        path.lineTo(h, foot); path.close();
        fill.setColor(0xff26282d); c.drawPath(path, fill);
        rect(c, -h * 0.35f, foot - 24, -h * 0.02f, foot - 22.6f, BLACK);  // The slot for its cargo.
    }

    /** The first stage alone. legs: from 0, folded, to 1, out. fins: whether they stand out. */
    void first(Canvas c, Rocket k, float foot, float legs, boolean fins) { first(c, k, foot, legs, fins, "first"); }

    private boolean first(Canvas c, Rocket k, float foot, float legs, boolean fins, String what) {
        Rocket.Part s = k.first;
        float h = s.wide * WIDER / 2, top = foot - s.tall;
        boolean real = part(c, k, what, 0, foot, 0);
        if (!real) {
            nozzles(c, 0, foot, s.wide, k.nose == Rocket.SHIP ? 5 : s.wide > 5 ? 4 : s.wide > 3.4f ? 3 : 2);
            tube(c, 0, foot, s.wide, s.tall, s.color);
        }
        if (k.band && !real) rect(c, -h, top, h, top + 6.2f, BLACK);
        boolean own = fins && part(c, k, "fins", 0, foot, 0);
        if (k.nose == Rocket.SHIP) {
            if (!real) for (int i = 1; i < 9; i++) rect(c, -h, foot - s.tall * i / 9, h, foot - s.tall * i / 9 + 0.3f, 0x30000000);
            if (!real) for (int i = 0; i < 4; i++) rect(c, -h + h * (0.15f + 0.5f * i), top, -h + h * (0.35f + 0.5f * i), top + 2.2f, BLACK);  // Vents for the hot staging.
            for (int side = -1; side <= 1; side += 2) { if (!own) grid(c, side * h, top + 7, side, 5, 5.5f); if (!real) rect(c, side > 0 ? h : -h - 0.9f, foot - 24, side > 0 ? h + 0.9f : -h, foot - 2, 0xff8c9298); }
            if (!own) grid(c, -1.8f, top + 7, 1, 3.6f, 5.5f);
        } else if (k.legs || k.first.wide > 6 && k.fuel == Rocket.METHANE) {
            if (s.wide > 6 && k.fuel == Rocket.METHANE) { if (!real) for (int side = -1; side <= 1; side += 2) {  // New Glenn's strakes and fins.
                poly(c, mix(s.color, 0xff000000, 0.2f), side * h, foot - 12, side * (h + 2.4f), foot - 3, side * (h + 2.4f), foot - 1, side * h, foot - 1);
                poly(c, k.second.color, side * h, top + 9, side * (h + 2.8f), top + 7.5f, side * (h + 2.8f), top + 5.5f, side * h, top + 5);
            } } else if (!own) for (int side = -1; side <= 1; side += 2) if (fins) grid(c, side * h, top + 5, side, 1.9f, 1.6f); else rect(c, side > 0 ? h : -h - 0.5f, top + 3.4f, side > 0 ? h + 0.5f : -h, top + 5, STEEL);
            if (Craft.of(k.kind + " leg") != null) legs(c, k, foot, legs); else if (legs > 0 || s.wide < 6) { leg(c, h, foot, s, legs, 1); leg(c, h, foot, s, legs, -1); }  // The wide ones keep them inside.
        }
        if (k.flame && !real) {  // Vulcan's red swoosh.
            path.rewind();
            path.moveTo(-h, foot - 4); path.cubicTo(-h * 0.2f, foot - s.tall * 0.3f, h * 0.5f, foot - s.tall * 0.35f, h * 0.2f, foot - s.tall * 0.85f);
            path.cubicTo(h * 1.1f, foot - s.tall * 0.45f, h * 0.6f, foot - s.tall * 0.2f, h, foot - 2); path.lineTo(-h, foot - 2); path.close();
            fill.setColor(0xffc4362f); c.drawPath(path, fill);
        }
        if (k.nose == Rocket.ORION && !real) { rect(c, -h, foot - s.tall * 0.2f, h, foot - s.tall * 0.2f + 0.4f, 0x40000000); rect(c, -h, top + 14, h, top + 18, 0xffbf6b2b); }
        c.save(); c.translate(0, foot); pieces(c, k, '1', 0); c.restore();
        // A dark stain from its own flames, once it has flown.
        if (!real && (legs > 0 || fins)) rect(c, -h, foot - s.tall * 0.55f, h, foot, 0x38101010);
        return real;
    }

    /** Legs from the livery file: drawn folded, for the right side, around the point where they turn. */
    private void legs(Canvas c, Rocket k, float foot, float out) {
        Craft a = Craft.of(k.kind + " leg");
        for (String[] f : Tables.of("leg")) if (f[0].equals(k.kind)) for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.translate(0, foot);
            c.scale(side * WIDER, 1);
            c.translate(Float.parseFloat(f[1]), -Float.parseFloat(f[2]));
            c.rotate(Float.parseFloat(f[3]) * out);
            a.draw(c);
            c.restore();
        }
    }

    private void leg(Canvas c, float h, float foot, Rocket.Part s, float out, int side) {
        float len = s.tall * 0.2f, a = (float) Math.toRadians(-82 + 100 * out), x = side * h * 0.8f, y = foot - 1.2f;
        float tx = x + side * (float) Math.cos(a) * len, ty = y + (float) Math.sin(a) * len;
        bar(c, x, y, tx, ty, s.wide * 0.32f, out > 0.05f ? 0xff24262a : 0xff34373c);
        if (out > 0.3f) bar(c, side * h, foot - len * 0.8f, x + (tx - x) * 0.75f, y + (ty - y) * 0.75f, s.wide * 0.14f, 0xff4b4f55);
        if (out > 0.9f) bar(c, tx - s.wide * 0.25f, ty + 0.2f, tx + s.wide * 0.25f, ty + 0.2f, s.wide * 0.18f, 0xff24262a);
    }

    private void grid(Canvas c, float x, float y, int side, float wide, float tall) {
        float l = side > 0 ? x : x - wide, r = l + wide;
        rect(c, l, y - tall, r, y, 0xff3d4147);
        float bit = Math.max(0.12f, wide * 0.05f);
        for (int i = 1; i < 4; i++) { rect(c, l + wide * i / 4 - bit, y - tall, l + wide * i / 4 + bit, y, 0xff8d949c); rect(c, l, y - tall * i / 4 - bit, r, y - tall * i / 4 + bit, 0xff8d949c); }
    }

    /** The boosters beside the first stage: those behind first, then those in front. */
    private void sides(Canvas c, Rocket k, float foot, boolean front) {
        if (k.boosters == 0) return;
        Rocket.Part b = k.booster;
        float gap = (k.first.wide + b.wide) * WIDER / 2;
        int pairs = (k.boosters + 1) / 2;
        for (int i = 0; i < pairs; i++) {
            boolean before = i == pairs - 1 && pairs > 1;
            if (before != front) continue;
            float x = pairs == 1 ? gap : before ? gap * 0.42f : gap;
            for (int side = -1; side <= 1; side += 2) {
                if (side > 0 && i == 0 && k.boosters % 2 == 1) continue;
                one(c, k, side * x, foot, side);
            }
        }
    }

    private void one(Canvas c, Rocket k, float x, float foot, int side) {
        Rocket.Part b = k.booster;
        float h = b.wide * WIDER / 2;
        if (part(c, k, "booster", x, foot, k.cones ? side : 0)) return;
        nozzles(c, x, foot, b.wide, k.cones ? 3 : k.legs ? 3 : 1);
        if (k.cones) {  // Soyuz: long cones that lean on the core.
            float lean = -side * h * 0.9f;
            poly(c, b.color, x - h, foot, x + h, foot, x + h * 0.75f + lean * 0.3f, foot - b.tall * 0.45f, x + lean + h * 0.12f, foot - b.tall, x + lean - h * 0.12f, foot - b.tall, x - h * 0.75f + lean * 0.3f, foot - b.tall * 0.45f);
            poly(c, 0xffc98a4b, x - h, foot, x + h, foot, x + h * 0.93f, foot - b.tall * 0.16f, x - h * 0.93f, foot - b.tall * 0.16f);
            poly(c, 0x28000000, x + h * 0.25f, foot, x + h, foot, x + h * 0.75f + lean * 0.3f, foot - b.tall * 0.45f, x + lean + h * 0.12f, foot - b.tall);
            return;
        }
        float cone = b.wide * 1.6f;
        tube(c, x, foot, b.wide, b.tall - cone, b.color);
        fairing(c, x, foot - b.tall + cone, b.wide, b.wide, cone, b.color);
    }

    /** All of it, as it stands on the pad. */
    void whole(Canvas c, Rocket k, boolean boosters, boolean fairing) {
        if (boosters) sides(c, k, 0, false);
        upper(c, k, -k.first.tall, fairing);
        first(c, k, 0, 0, false);  // After the upper part, whose engine sits inside it.
        if (boosters) sides(c, k, 0, true);
        if (k.wings) { poly(c, 0xffe4e6e8, 0, -k.first.tall * 0.75f, -4.2f, -k.first.tall * 0.35f, 0, -k.first.tall * 0.35f); poly(c, 0xffd0d3d6, 0, -k.first.tall * 0.75f, 4.2f, -k.first.tall * 0.35f, 0, -k.first.tall * 0.35f); }
    }

    /** A booster of the side kind that lands on its own. */
    void sideAlone(Canvas c, Rocket k, float foot, float legs, boolean fins) {
        if (!first(c, k, foot, legs, fins, "booster")) fairing(c, 0, foot - k.first.tall, k.first.wide, k.first.wide, k.first.wide * 1.6f, k.first.color);
    }

    // ------------------------------------------------------------ fire and smoke

    private static Object fires;  // The livery file that these are from.
    private static java.util.Map<Character, int[]> colors = new java.util.HashMap<>();

    /** Colors of the flame from the outside in. */
    private static int[] flame(char fuel) {
        if (fires != Tables.mark()) {
            java.util.Map<Character, int[]> all = new java.util.HashMap<>();
            fires = Tables.mark();
            for (String[] f : Tables.of("flame")) all.put(f[0].charAt(0), new int[] {Tables.color(f[1]), Tables.color(f[2]), Tables.color(f[3])});
            colors = all;
        }
        int[] drawn = colors.get(fuel);
        if (drawn != null) return drawn;
        switch (fuel) {
            case Rocket.HYDROGEN: return new int[] {0x409db8ff, 0x80cfe0ff, 0xe0f4f8ff};
            case Rocket.METHANE: return new int[] {0x60c98cff, 0xb0ffb07a, 0xf0fff2df};
            case Rocket.SOLID: return new int[] {0x90ffb347, 0xd0ffe08a, 0xfffffbe6};
            case Rocket.STORABLE: return new int[] {0x50ff9a5c, 0x90ffc79a, 0xe0fff0e0};
            default: return new int[] {0x80ff8a2a, 0xd0ffc04d, 0xfffff3c4};
        }
    }

    /** beat: any number that goes up, for the flicker. thin: from 0 near the ground to 1 where the air is so thin that it spreads out. */
    void flame(Canvas c, float x, float foot, float wide, float length, char fuel, int beat, float thin) {
        int[] color = flame(fuel);
        float h = wide * WIDER / 2, flick = 1 + 0.09f * (float) Math.sin(beat * 2.4) + 0.06f * (float) Math.sin(beat * 5.3 + 1);
        for (int i = 0; i < 3; i++) {
            float size = 1 - i * 0.27f, l = length * flick * (1 - i * 0.3f), out = h * size * (1.25f + thin * (i == 0 ? 3.4f : 1.2f));
            path.rewind();
            path.moveTo(x - h * 0.8f * size, foot);
            path.cubicTo(x - out, foot + l * 0.3f, x - out * 0.7f, foot + l * 0.7f, x, foot + l);
            path.cubicTo(x + out * 0.7f, foot + l * 0.7f, x + out, foot + l * 0.3f, x + h * 0.8f * size, foot);
            path.close();
            int a = color[i] >>> 24;
            fill.setColor((int) (a * (1 - thin * 0.45f)) << 24 | color[i] & 0xffffff);
            c.drawPath(path, fill);
        }
    }

    /** All the flames of a rocket that climbs. */
    void flames(Canvas c, Rocket k, boolean boosters, float length, int beat, float thin) {
        if (boosters && k.boosters > 0) {
            float gap = (k.first.wide + k.booster.wide) * WIDER / 2;
            char f = k.cones || k.legs || k.booster.tall > 23 && k.booster.wide > 2.1f && k.booster.wide < 3.6f ? k.legs || k.cones || k.fuel == Rocket.STORABLE ? k.fuel : Rocket.KEROSENE : k.fuel == Rocket.STORABLE ? Rocket.STORABLE : Rocket.SOLID;
            flame(c, -gap, 0, k.booster.wide * 1.15f, length * 1.15f, f, beat, thin);
            if (k.boosters > 1) flame(c, gap, 0, k.booster.wide * 1.15f, length * 1.15f, f, beat + 3, thin);
        }
        flame(c, 0, k.first.wide * 0.2f, k.first.wide * 0.9f, length, k.fuel, beat, thin);
    }

    /** Smoke that rolls out to both sides along the ground. big: from 0 to 1. */
    void smoke(Canvas c, float ground, float reach, float big, int beat, int tint) {
        if (big <= 0) return;
        for (int i = 0; i < 26; i++) {
            float k = (i * 0.618f + 0.13f) % 1, side = i % 2 == 0 ? 1 : -1, x = side * reach * big * (0.08f + 0.95f * k), r = reach * 0.17f * (0.45f + 0.75f * ((i * 0.37f) % 1)) * (0.35f + 0.65f * big);
            float roll = (float) Math.sin(beat * 0.35 + i * 1.7) * r * 0.12f;
            int shade = mix(tint, i % 3 == 0 ? 0xffffffff : 0xff6f6a66, i % 3 == 0 ? 0.3f : 0.12f);
            fill.setColor((int) (205 - 90 * k) << 24 | shade & 0xffffff);
            c.drawCircle(x + roll, ground - r * (0.45f + 0.5f * (1 - k)) + roll * 0.5f, r, fill);
        }
    }

    // ------------------------------------------------------------ pads

    private void lattice(Canvas c, float x, float ground, float wide, float tall, int color) {
        float l = x - wide / 2, r = x + wide / 2, bit = wide * 0.09f;
        fill.setColor(mix(color, 0xff000000, 0.45f) & 0xffffff | 0x70000000);
        c.drawRect(l, ground - tall, r, ground, fill);
        float step = wide * 1.05f;
        for (float y = ground; y > ground - tall + step * 0.4f; y -= step) {
            float up = Math.max(ground - tall, y - step);
            bar(c, l, y, r, up, bit * 0.7f, color); bar(c, r, y, l, up, bit * 0.7f, color); bar(c, l, up, r, up, bit * 0.7f, color);
        }
        bar(c, l, ground, l, ground - tall, bit, color); bar(c, r, ground, r, ground - tall, bit, color);
    }

    static final int TOWER_CATCH = 1, STRONGBACK = 2, ARMS = 3, TULIP = 4;

    static int padOf(Rocket k, String name) {
        String p = k.pad;
        if (p.equals("none")) return 0;
        if (p.equals("catch") || p.isEmpty() && k.nose == Rocket.SHIP) return TOWER_CATCH;
        if (p.equals("strongback") || p.isEmpty() && name.matches("(Falcon|Electron|HASTE|Firefly|Antares).*")) return STRONGBACK;
        return p.equals("tulip") || p.isEmpty() && k.cones ? TULIP : ARMS;
    }

    /** A number of the way its pad moves, or the usual one. */
    private static float move(Rocket k, int i, float usual) { return i < k.moves.length ? k.moves[i] : usual; }

    /** Further pieces from the livery file. */
    void pieces(Canvas c, Rocket k, char layer, double t) {
        for (Rocket.Piece p : Rocket.more) {
            if (p.layer != layer || !p.owner.equals(k.kind) && !p.owner.equals(k.pieces)) continue;
            if (p.made == null) { p.made = new Path(); try { SvgPath.append(p.made, p.path); } catch (RuntimeException e) { p.made = new Path(); android.util.Log.w("FlightFrame", "piece: " + p.path); } }
            float turn = 0, x = 0, y = 0;
            for (float[] m : p.moves) { float on = ease((t - m[3]) / (m[4] - m[3])); turn += m[0] * on; x += m[1] * on; y += m[2] * on; }
            c.save();
            c.translate(x, y);
            c.rotate(turn, p.x, p.y);
            fill.setColor(p.color);
            c.drawPath(p.made, fill);
            c.restore();
        }
    }

    /** The mount and what stands behind the rocket. t: seconds from liftoff. ground: below 0 by the height of the mount. */
    void pad(Canvas c, Rocket k, int pad, float ground, double t, int beat) {
        float all = k.tall(), h = k.first.wide * WIDER / 2, sides = k.booster == null ? h : h + k.booster.wide * WIDER;
        if (k.wings) return;
        pieces(c, k, 'b', t);
        if (pad == TOWER_CATCH) {
            float x = tower(0, -26);
            if (!own(c, "catch tower", x, ground)) {
                lattice(c, x, ground, 11, 146, 0xff6d747c);
                rect(c, x - 7, ground - 6, x + 7, ground, DARK);
            }
            // The arm with the ship's hoses swings away as it leaves.
            float away = ease((t + move(k, 0, 1)) / move(k, 1, 5)), reach = 20 - 15 * away;
            float y = -k.first.tall - 6;
            bar(c, x + 5, y, x + 5 + reach, y, 2, STEEL); bar(c, x + 5, y + 5, x + 5 + reach * 0.8f, y, 0.9f, STEEL);
        } else if (pad == STRONGBACK) {
            // It leans back a little some minutes before, and falls back as the rocket leaves.
            float lean = move(k, 0, 1.5f) * ease((t + move(k, 1, 265)) / move(k, 2, 55)) + move(k, 3, 43.5f) * ease((t + 0.2) / move(k, 4, 6)), x = -h - k.first.wide * 0.3f, tall = k.first.tall + k.second.tall * 0.9f, wide = k.first.wide * 0.75f;
            c.save();
            c.rotate(-lean, x - wide, ground + 1);
            lattice(c, x - wide / 2, 0.5f, wide, tall, 0xffd0d4d8);
            for (float at : new float[] {0.35f, 0.72f, 0.97f}) bar(c, x - wide * 0.3f, -tall * at, x + k.first.wide * 0.3f, -tall * at, wide * 0.28f, 0xffb9bec4);
            c.restore();
            rect(c, x - wide * 1.6f, ground * 0.4f, x + wide * 0.3f, ground, DARK);
        } else if (pad == TULIP) {
            lattice(c, -h - 13, ground, 4, all * 0.75f, 0xff7e6a52);
            float out = move(k, 0, 48) * ease((t + 0.3) / move(k, 1, 4));
            for (int side = -1; side <= 1; side += 2) {
                c.save();
                c.rotate(side * out, side * (sides + 3.5f), ground);
                bar(c, side * (sides + 3.5f), ground, side * (sides * 0.75f + 0.4f), -k.first.tall * 0.62f, 1.1f, 0xff5d7a62);
                bar(c, side * (sides + 6), ground, side * (sides * 0.75f + 0.8f), -k.first.tall * 0.55f, 0.7f, 0xff4b6350);
                c.restore();
            }
        } else if (pad == ARMS) {
            float wide = Math.max(2.6f, all * 0.075f), x = -sides - wide * 1.1f - 1;
            lattice(c, x - wide * 0.3f, ground, wide, all * 1.04f, k.nose == Rocket.ORION ? 0xff8d9298 : 0xff9aa0a6);
            bar(c, x - wide * 0.3f, ground - all * 1.04f, x - wide * 0.3f, ground - all * 1.2f, wide * 0.07f, LIGHT);
            // Its arms let go and swing back as the rocket leaves.
            float back = 1 - 0.8f * ease((t + move(k, 0, 0.5f)) / move(k, 1, 3.5f));
            for (float at : new float[] {k.first.tall * 0.55f, k.first.tall + k.second.tall * 0.5f, k.first.tall + k.second.tall + k.top.tall * 0.35f}) {
                float from = x + wide * 0.2f, to = from + (-h - from) * back;
                if (at < k.first.tall && k.boosters > 0) continue;
                bar(c, from, -at, to, -at, wide * 0.17f, STEEL); bar(c, from, -at + wide * 0.5f, from + (to - from) * 0.7f, -at, wide * 0.08f, STEEL);
            }
        }
        // What it stands on.
        if (own(c, k.kind + " mount", 0, ground)) {  // Done.
        } else if (pad == TOWER_CATCH) {
            for (int side = -1; side <= 1; side += 2) bar(c, side * 9, ground, side * 7, 2.5f, 1.8f, 0xff5e656d);
            rect(c, -10, 1, 10, 4, 0xff4a5058);
        } else {
            float w = sides * 1.35f + h * 0.3f;
            poly(c, 0xff565c62, -w, 1, w, 1, w * 1.15f, ground, -w * 1.15f, ground);
            rect(c, -h * 0.8f, ground * 0.45f, h * 0.8f, ground, 0xff1c1f22);
        }
    }

    /**
     * One of Mechazilla's arms: the far one goes behind the booster, the near one in front of it. close: 0 wide open, 1
     * shut around it. high: how far up they hold, as a height above 0.
     */
    void catcher(Canvas c, float high, float close, boolean near) {
        float x = tower(0, -26), y = -high, open = 1 - close, end = x + 47 - open * 5;
        if (arm(c, near, x, y, open)) return;
        if (near) {
            rect(c, x - 7.5f, y - 4, x + 7.5f, y + 5, 0xff3f464e);  // The carriage that rides up and down the tower.
            bar(c, x + 7, y + 1, end, y + 1 + open * 17, 3.4f, 0xff79828c);
            bar(c, x + 7, y + 4.4f, x + 27, y + 2.6f + open * 8, 1, LIGHT);
        } else bar(c, x + 7, y, end, y - open * 14, 3, 0xff515962);
    }

    /** A number of the tower that catches, or the usual one: where it stands, how high it holds the booster's foot, how high the arms are above that, and how far their ends are apart from shut on the near and the far side. */
    private static float tower(int i, float usual) { List<String[]> f = Tables.of("catch"); return f.isEmpty() ? usual : Float.parseFloat(f.get(0)[i]); }

    /** From the livery file, drawn shut: 0, 0 is where the arm meets the tower's carriage, 40 to the right of that its end. */
    private static boolean arm(Canvas c, boolean near, float x, float y, float open) {
        Craft arm = Craft.of(near ? "catch arm near" : "catch arm far");
        if (arm == null) return false;
        if (near) own(c, "catch carriage", x, y);
        c.save();
        c.translate(x + 7, y);
        c.scale((40 - 5 * open) / 40, 1);
        c.skew(0, open * (near ? tower(3, 17) : -tower(4, 14)) / 40);
        arm.draw(c);
        c.restore();
        return true;
    }

    /** The booster sinks in between the arms, which close around it. left: seconds until they hold it. */
    void caught(Canvas c, Rocket k, float ground, double left, boolean burns, int beat) {
        float hold = tower(1, 46), high = hold + tower(2, 61), close = ease((3.5 - left) / 3.8), up = (float) (left > 0 ? 1.6 * Math.pow(left, 1.55) : 0);
        pad(c, k, TOWER_CATCH, ground, 1000, beat);
        catcher(c, high, close, false);
        c.save();
        c.translate((float) (left > 0 ? Math.min(30, left * left * 0.35) : 0), 0);
        c.rotate((float) (left > 0 ? Math.min(6, left * 0.8) : 0), 0, -hold - up - k.first.tall / 2);
        if (burns) flame(c, 0, -hold - up, 4, 34, k.fuel, beat, 0);
        first(c, k, -hold - up, 0, true);
        c.restore();
        catcher(c, high, close, true);
    }

    static float ease(double k) { double v = Math.max(0, Math.min(1, k)); return (float) (v * v * (3 - 2 * v)); }

    // ------------------------------------------------------------ landing places

    /** place: what the launch list calls it. The livery file may have a drawing by that name, or one for all. */
    void droneShip(Canvas c, String place, float deck, int beat, boolean night) {
        float rock = (float) Math.sin(beat * 0.12) * 0.35f;
        c.save();
        c.rotate(rock, 0, deck);
        String name = Craft.of(place) != null ? place : "drone ship";
        if (own(c, name, 0, deck)) { if (night) own(c, name + " lamps", 0, deck); c.restore(); return; }
        poly(c, 0xff2f353c, -44, deck, 44, deck, 39, deck + 6.5f, -39, deck + 6.5f);
        rect(c, -46, deck - 0.6f, 46, deck + 0.9f, 0xff596069);
        for (int side = -1; side <= 1; side += 2) { rect(c, side > 0 ? 34 : -42, deck - 5.4f, side > 0 ? 42 : -34, deck - 0.6f, 0xff767f88); rect(c, side > 0 ? 35 : -41, deck - 4.2f, side > 0 ? 41 : -35, deck - 3.2f, 0xff2b3036); }
        if (night) for (int side = -1; side <= 1; side += 2) { fill.setColor(0x50fff1c0); c.drawCircle(side * 32, deck - 2, 3.2f, fill); fill.setColor(0xfffff6d8); c.drawCircle(side * 32, deck - 2, 0.8f, fill); }
        c.restore();
    }

    void landingPad(Canvas c, String place, float ground) {
        if (own(c, place, 0, ground) || own(c, "landing pad", 0, ground)) return;
        rect(c, -34, ground - 0.4f, 34, ground + 1.6f, CONCRETE);
        rect(c, -30, ground - 0.4f, 30, ground + 0.3f, 0xffa7acb0);
        rect(c, -4, ground - 0.4f, 4, ground + 0.3f, 0xffd9b13b);
    }

    void capsule(Canvas c, String ship, float foot, float chutes, float glow, int beat) {
        float w = 4 * WIDER / 2 * 1.3f;
        Craft real = Craft.of(ship), above = Craft.of(ship + " chutes");
        if (chutes > 0 && above != null) {
            c.save();
            c.translate(0, foot);
            c.scale(chutes, 0.35f + 0.65f * chutes);  // They unfold.
            above.draw(c);
            c.restore();
        } else if (chutes > 0) for (int i = 0; i < 4; i++) {
            float x = (i - 1.5f) * 7.2f * chutes, y = foot - 24 - (i == 1 || i == 2 ? 3 : 0), r = 5.4f * chutes;
            bar(c, 0, foot - 5, x - r * 0.8f, y, 0.16f, 0xc0e8e8e8); bar(c, 0, foot - 5, x + r * 0.8f, y, 0.16f, 0xc0e8e8e8);
            path.rewind(); path.moveTo(x - r, y); path.cubicTo(x - r, y - r * 1.5f, x + r, y - r * 1.5f, x + r, y); path.quadTo(x + r * 0.5f, y - r * 0.35f, x, y); path.quadTo(x - r * 0.5f, y - r * 0.35f, x - r, y); path.close();
            fill.setColor(i % 2 == 0 ? 0xfff3f1ec : 0xffe2703a); c.drawPath(path, fill);
        }
        if (glow > 0) {  // Glowing air under its heat shield, streaming up past it.
            if (hot.getShader() == null) hot.setShader(new RadialGradient(0, 0, 1, new int[] {0xfffff4d6, 0xffffcf7d, 0xc8ff8436, 0x50ff5a1e, 0x00ff4a10}, new float[] {0, 0.3f, 0.55f, 0.78f, 1}, Shader.TileMode.CLAMP));
            float flick = 1 + 0.05f * (float) Math.sin(beat * 2.1) + 0.03f * (float) Math.sin(beat * 5.3);
            for (int i = 0; i < 2; i++) {
                hot.setAlpha((int) (glow * (i == 0 ? 120 : 255)));
                c.save();
                c.translate(0, foot - (i == 0 ? w * 1.5f : -w * 0.1f));
                c.scale(w * (i == 0 ? 1.7f : 2.1f * flick), w * (i == 0 ? 3.4f * flick : 1.15f));
                c.drawCircle(0, 0, 1, hot);
                c.restore();
            }
        }
        if (real != null) {
            c.save();
            c.translate(0, foot);
            c.scale(1.6f, 1.6f);
            real.draw(c);
            c.restore();
            return;
        }
        boolean round = ship.equals("Soyuz") || ship.equals("Shenzhou");
        if (round) {
            path.rewind(); path.moveTo(-w * 0.85f, foot); path.cubicTo(-w * 0.95f, foot - 3.5f, -w * 0.5f, foot - 5.6f, 0, foot - 5.6f); path.cubicTo(w * 0.5f, foot - 5.6f, w * 0.95f, foot - 3.5f, w * 0.85f, foot); path.close();
            fill.setColor(0xff8a7a66); c.drawPath(path, fill);
        } else {
            poly(c, 0xfff0f1f2, -w, foot, w, foot, w * 0.45f, foot - 5, -w * 0.45f, foot - 5);
            poly(c, 0xffcfd3d7, w * 0.25f, foot, w, foot, w * 0.45f, foot - 5, w * 0.1f, foot - 5);
        }
        rect(c, -w, foot - 0.4f, w, foot + 0.5f, 0xff2b2522);
        rect(c, -w * 0.35f, foot - 3, -w * 0.05f, foot - 1.9f, BLACK);
    }

    /** Something in orbit, seen from above; about size wide. */
    /** name: of a ship on its own, such as Crew Dragon. */
    void satellite(Canvas c, int number, String name, float size) {
        Craft station = Craft.of(String.valueOf(number)), ship = station == null ? Craft.of(Craft.named(name, "up", false) + " up") : null;
        c.save();
        if (station != null || ship != null) {
            float k = station != null ? size / station.across : size / Math.max(ship.bounds().width(), ship.bounds().height() * 1.25f);
            c.scale(k, k);
            if (ship != null) c.translate(-ship.bounds().centerX(), -ship.bounds().centerY());  // Its middle, not its foot.
            (station != null ? station : ship).draw(c);
            c.restore();
            return;
        }
        if (number == 25544) {
            c.scale(size / 68, size / 68);
            for (float x : new float[] {-30, -22, 22, 30}) for (int s = -1; s <= 1; s += 2) { rect(c, x - 3, s > 0 ? 2 : -17, x + 3, s > 0 ? 17 : -2, 0xffd9a441); bar(c, x, s * 2, x, s * 17, 0.5f, 0xff8c6420); }
            rect(c, -34, -1.6f, 34, 1.6f, 0xffe4e6e8);
            rect(c, -13, 3, -6, 12, 0xffcfd8dc); rect(c, 6, 3, 13, 12, 0xffcfd8dc);
            rect(c, -3.5f, -14, 3.5f, 15, 0xfff6f7f8); rect(c, -11, -7, 11, -2, 0xfff6f7f8); rect(c, 1, -14, 3.5f, 15, 0xffcdd2d6);
        } else if (number == 48274) {
            c.scale(size / 60, size / 60);
            for (int s = -1; s <= 1; s += 2) { rect(c, s > 0 ? 17 : -20, -24, s > 0 ? 20 : -17, 24, 0xff5a6fae); rect(c, s > 0 ? 22 : -25, -24, s > 0 ? 25 : -22, 24, 0xff5a6fae); }
            rect(c, -21, -2.6f, 21, 2.6f, 0xfff0f2f3); rect(c, -3, -17, 3, 9, 0xfff6f7f8); rect(c, 1, -17, 3, 9, 0xffcdd2d6);
            rect(c, -12, -14, -4, -11, 0xff5a6fae); rect(c, 4, -14, 12, -11, 0xff5a6fae);
        } else if (number == 20580) {
            c.scale(size / 26, size / 26);
            rect(c, -13, -4, -5, 4, 0xffd9a441); rect(c, 5, -4, 13, 4, 0xffd9a441);
            rect(c, -3.6f, -11, 3.6f, 11, 0xffdfe3e6); rect(c, 1, -11, 3.6f, 11, 0xffb3babf); rect(c, -3.6f, -11, 3.6f, -9, BLACK);
        } else {
            c.scale(size / 22, size / 22);
            rect(c, -11, 1, -4, 5, 0xff5a6fae); rect(c, 4, 1, 11, 5, 0xff5a6fae);
            poly(c, 0xfff2f3f4, -4, 7, 4, 7, 4, 0, 1.6f, -8, -1.6f, -8, -4, 0);
            poly(c, 0xffcdd2d6, 1, 7, 4, 7, 4, 0, 1.6f, -8, 0.6f, -8);
        }
        c.restore();
    }
}
