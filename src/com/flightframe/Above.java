package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.Map;

/**
 * Aircraft from above, drawn from each type's real measurements and painted in the colors of its livery. Both come
 * from the livery file, so that a new one brings the side view and this one together.
 */
final class Above {
    /** The colors that show from above. */
    static final class Coat {
        static final int WHITE = 0xfff7f9fb, METAL = 0xffc3cad2;
        final int[] hull;  // From nose to tail.
        final int fin, engine, wing, tip;  // tip is 0 when the wingtips aren't painted.
        final int id;
        private static int made;
        Coat(int[] hull, int fin, int engine, int wing, int tip) { this.hull = hull; this.fin = fin; this.engine = engine; this.wing = wing; this.tip = tip; synchronized (Coat.class) { id = ++made; } }
    }

    static final Coat PLAIN = new Coat(new int[] {Coat.WHITE}, 0xff9aa7b4, Coat.WHITE, Coat.METAL, 0);

    /** One type, in meters, the nose at 0,0 and the tail further down. */
    static final class Form {
        float length, span, hull, wing, sweep, root, tip, kink, tailSpan, tail, tailRoot, tailTip, tailSweep;
        float[][] engines = {};  // Out from the middle, front, length, width, propeller.
        String kinds = "", flags = "";
        int blades;  // Of a helicopter.
        int id;  // No two are alike, whichever file they are from.
        boolean is(char flag) { return flags.indexOf(flag) >= 0; }
        float longest() { return Math.max(length, span); }

        // Of a helicopter, whose span is its rotor's. Some have two rotors, one behind the other.
        int rotors() { return blades == 0 ? 0 : is('d') ? 2 : 1; }
        float reach() { return is('d') ? span * 0.42f : span / 2; }
        /** How far back a rotor's middle is from the nose. */
        float mast(int i) { return !is('d') ? span / 2 : i == 0 ? span * 0.3f : length - span * 0.3f; }
    }

    private static int read;

    /** Takes in one line of the livery file. tools/liveries/above.py explains the numbers. */
    static void read(String line, Map<String, Form> into) {
        String[] v = line.split(" ");
        boolean helicopter = v[0].equals("H");
        if (!helicopter && !v[0].equals("P")) return;  // Something a later app knows.
        Form f = new Form();
        f.length = Float.parseFloat(v[2]); f.span = Float.parseFloat(v[3]); f.hull = Float.parseFloat(v[4]);
        if (helicopter) {
            f.blades = Integer.parseInt(v[5]);
            f.flags = v[6];
        } else {
            float[] n = new float[10];
            for (int i = 0; i < 10; i++) n[i] = Float.parseFloat(v[5 + i]);
            f.wing = n[0]; f.sweep = n[1]; f.root = n[2]; f.tip = n[3]; f.kink = n[4];
            f.tailSpan = n[5]; f.tail = n[6]; f.tailRoot = n[7]; f.tailTip = n[8]; f.tailSweep = n[9];
            f.flags = v[15];
            f.engines = new float[v.length - 16][5];
            for (int i = 16; i < v.length; i++) {
                String[] e = v[i].split(",");
                f.kinds += e[0];
                for (int k = 0; k < 5; k++) f.engines[i - 16][k] = Float.parseFloat(e[k + 1]);
            }
        }
        if (!(f.length > 0 && f.span > 0 && f.hull > 0)) throw new IllegalArgumentException(line);
        synchronized (Above.class) { f.id = ++read; }
        for (String type : v[1].split(",")) into.put(type, f);
    }

    /** How wide and tall a picture is whose aircraft is this many pixels long. */
    static int side(int px) { return (int) (px * 1.3f) + 12; }

    /** How wide the rim is on each side, and the dark line on aircraft without one. */
    private static float edge(int px) { return 1.2f + px * 0.012f; }

    private static float bare(int px) { return 1 + px * 0.012f; }

    /** Where the rim in the color of the altitude goes, for any color to be poured in. */
    static Bitmap rim(Form f, int px) {
        Bitmap b = Bitmap.createBitmap(side(px), side(px), Bitmap.Config.ALPHA_8);
        Pen pen = new Pen(b, f, px);
        pen.outline(0xff000000, LINE + edge(px));
        return b;
    }

    /** The blades of a rotor, around the middle of a picture of their own, so that they can turn on a finished one. */
    static Bitmap blades(Form f, int px) {
        float reach = f.reach() / f.longest() * px * 0.97f;
        int side = (int) Math.ceil(2 * reach) + 4;
        Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = centered(b);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < f.blades; i++) {
            double a = 2 * Math.PI * i / f.blades;
            paint.setStrokeWidth(pass == 0 ? 2.2f : 1.1f); paint.setColor(pass == 0 ? 0xc80a0f16 : 0xffdfe6ec);
            c.drawLine(0, 0, (float) Math.cos(a) * reach, (float) Math.sin(a) * reach, paint);
        }
        return b;
    }

    private static final float LINE = 0.7f;  // The dark line between aircraft and rim.

    /** The aircraft and its shadow. With a rim, room is left for it. */
    static Bitmap body(Form f, int px, Coat coat, boolean rim) {
        Bitmap b = Bitmap.createBitmap(side(px), side(px), Bitmap.Config.ARGB_8888);
        Pen pen = new Pen(b, f, px);
        float wide = LINE + edge(px);
        if (px > 23) pen.paint.setMaskFilter(new BlurMaskFilter(Math.max(2f, px * 0.05f) * pen.u, BlurMaskFilter.Blur.NORMAL));
        pen.outline(0xb0000000, rim ? wide : bare(px));
        pen.paint.setMaskFilter(null);
        if (rim) {
            pen.paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            pen.outline(0xff000000, wide);
            pen.paint.setXfermode(null);
        }
        pen.outline(0xe60a0f16, rim ? LINE : bare(px));
        if (f.blades > 0) pen.helicopter(coat); else pen.airplane(coat);
        return b;
    }

    /** The same two for a type there is only a silhouette of, given in pixels around the middle. */
    static Bitmap rim(Path outline, int px) {
        Bitmap b = Bitmap.createBitmap(side(px), side(px), Bitmap.Config.ALPHA_8);
        Paint paint = stroke(LINE + edge(px), 0xff000000);
        centered(b).drawPath(outline, paint);
        return b;
    }

    static Bitmap body(Path outline, int px, Coat coat, boolean rim) {
        Bitmap b = Bitmap.createBitmap(side(px), side(px), Bitmap.Config.ARGB_8888);
        Canvas c = centered(b);
        float wide = LINE + edge(px);
        Paint paint = stroke(rim ? wide : bare(px), 0xb0000000);
        if (px > 23) paint.setMaskFilter(new BlurMaskFilter(Math.max(2f, px * 0.05f), BlurMaskFilter.Blur.NORMAL));
        c.drawPath(outline, paint);
        paint = stroke(wide, 0xff000000);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        if (rim) c.drawPath(outline, paint);
        c.drawPath(outline, stroke(rim ? LINE : bare(px), 0xe60a0f16));
        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int color = coat.hull[coat.hull.length / 2];
        paint.setShader(new LinearGradient(-px / 2f, 0, px / 2f, 0, mix(color, 0xffffffff, 0.12f), mix(color, DARK, 0.22f), Shader.TileMode.CLAMP));
        c.drawPath(outline, paint);
        return b;
    }

    private static Canvas centered(Bitmap b) { Canvas c = new Canvas(b); c.translate(b.getWidth() / 2f, b.getHeight() / 2f); return c; }

    private static Paint stroke(float wide, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(2 * wide);
        p.setColor(color);
        return p;
    }

    static int mix(int a, int b, float t) {
        int out = 0xff000000;
        for (int s = 0; s < 24; s += 8) out |= Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t) << s;
        return out;
    }

    static int light(int c) { return ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) / 3; }

    private static final int DARK = 0xff0a1626, GLASS = 0xff17202b;

    /** Draws one aircraft in meters. On small pictures its finest parts are drawn wider than they are, or they would vanish. */
    private static final class Pen {
        final Canvas c;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Form f;
        final int px;
        final float u;     // The size of a pixel.
        final float hull;  // Half its width.
        private final Path path = new Path();
        private final RectF r = new RectF();

        Pen(Bitmap b, Form f, int px) {
            c = new Canvas(b);
            this.f = f;
            this.px = px;
            u = f.longest() / px;
            hull = Math.max(f.hull, (f.is('l') ? 2.9f : 3.3f) * u) / 2;
            c.translate(b.getWidth() / 2f, b.getHeight() / 2f);
            c.scale(1 / u, 1 / u);
            c.translate(0, -f.length / 2);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        private void fill(int color) { paint.setStyle(Paint.Style.FILL); paint.setColor(color); c.drawPath(path, paint); }

        private void line(int color, float wide) { paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(wide * u); paint.setColor(color); c.drawPath(path, paint); }

        /** Everything at once, so that overlapping parts don't darken each other. */
        void outline(int color, float wide) {
            Path all = new Path();
            if (f.blades > 0) {
                body(f.span / 2);
                all.addPath(path);
            } else {
                hull(); all.addPath(path);
                if (f.is('w')) { cockpit(); all.addPath(path); }
                for (int s = -1; s <= 1; s += 2) {
                    wing(s); all.addPath(path);
                    tail(s); all.addPath(path);
                    if (f.is('e')) { end(s); all.addPath(path); }
                    for (int i = 0; i < f.engines.length; i++) if (engine(i, s)) all.addPath(path);
                }
            }
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setStrokeWidth(2 * wide * u);
            paint.setColor(color);
            c.drawPath(all, paint);
        }

        // -------------------------------------------------------- outlines

        /** What sticks out in front of a cargo hall that is wider than the aircraft it was built from. */
        private void cockpit() {
            float h = hull * 0.56f, y = f.length * 0.2f;
            path.rewind();
            path.moveTo(0, 0);
            path.cubicTo(h * 0.75f, 0, h, f.hull * 0.45f, h, f.hull * 0.8f);
            path.lineTo(h, y); path.lineTo(-h, y); path.lineTo(-h, f.hull * 0.8f);
            path.cubicTo(-h, f.hull * 0.45f, -h * 0.75f, 0, 0, 0);
            path.close();
        }

        /** A small fin at the end of the tail. */
        private void end(int s) {
            float x = s * f.tailSpan / 2, half = Math.max(f.tailTip * 0.06f, 0.6f * u), y = f.tail + (float) Math.tan(Math.toRadians(f.tailSweep)) * f.tailSpan / 2, tall = Math.max(f.tailTip * 1.15f, 2.4f * u);
            r.set(x - half, y, x + half, y + tall);
            path.rewind();
            path.addRoundRect(r, half, half, Path.Direction.CW);
        }

        private void hull() {
            float h = hull, len = f.length, end = Math.max(h * 0.18f, 0.45f * u), nose = f.hull * (f.is('l') ? 1.1f : 1.5f);
            path.rewind();
            if (f.is('w')) {  // The hall begins behind the cockpit.
                float at = f.length * 0.075f;
                nose = f.length * 0.24f;
                path.moveTo(0, at);
                path.cubicTo(h * 0.6f, at, h, at + (nose - at) * 0.5f, h, nose);
            } else {
                path.moveTo(0, 0);
                path.cubicTo(h * 0.75f, 0, h, nose * 0.55f, h, nose);
            }
            float full = f.is('l') || f.is('b') ? 0.5f : 0.66f;  // Small aircraft taper from the cabin on.
            path.lineTo(h, len * full);
            path.cubicTo(h, len * (full + 0.14f), h * 0.5f, len * 0.93f, end, len);
            path.lineTo(-end, len);
            path.cubicTo(-h * 0.5f, len * 0.93f, -h, len * (full + 0.14f), -h, len * full);
            path.lineTo(-h, nose);
            if (f.is('w')) { float at = f.length * 0.075f; path.cubicTo(-h, at + (nose - at) * 0.5f, -h * 0.6f, at, 0, at); }
            else path.cubicTo(-h, nose * 0.55f, -h * 0.75f, 0, 0, 0);
            path.close();
        }

        /** One side of a wing or tail: front of the root, sweep, chords, and half the span. */
        private void surface(int s, float x0, float y0, float sweep, float root, float tip, float half, float kink) {
            float back = (float) Math.tan(Math.toRadians(sweep)), y1 = y0 + back * (half - x0), round = Math.min(tip * 0.3f, half * 0.03f);
            path.rewind();
            path.moveTo(0, y0 - x0 * back * 0.3f);
            path.lineTo(s * x0, y0);
            path.lineTo(s * (half - round), y1 - back * round);
            path.quadTo(s * half, y1, s * half, y1 + tip * 0.35f);
            path.lineTo(s * half, y1 + tip);
            if (kink > 0) {
                float straight = (y1 + tip - y0 - root) * 0.32f;
                path.lineTo(s * (x0 + (half - x0) * 0.32f), y0 + root + kink * 0.15f + Math.max(0, straight * 0.35f));
            }
            path.lineTo(s * x0, y0 + root + kink * 0.15f);
            path.lineTo(0, y0 + root + kink * 0.15f);
            path.close();
        }

        private void wing(int s) { surface(s, hull * 0.8f, f.wing + f.hull * 0.2f, f.sweep, Math.max(f.root, 2.6f * u), Math.max(f.tip, 1.3f * u), f.span / 2, f.kink); }

        private void tail(int s) { surface(s, 0, f.tail, f.tailSweep, Math.max(f.tailRoot, 1.9f * u), Math.max(f.tailTip, 1.3f * u), f.tailSpan / 2, 0); }

        /** false for one that has no housing to draw on this side. */
        private boolean engine(int i, int s) {
            char kind = f.kinds.charAt(i);
            float[] e = f.engines[i];
            if (kind == 'n' || kind == 'c' && s < 0) return false;
            float wide = Math.max(e[3], (kind == 'r' ? 1.9f : kind == 'c' ? 2.2f : kind == 'j' ? 2.6f : 2f) * u), tall = Math.max(e[2], 3 * u);
            float x = kind == 'c' ? 0 : kind == 'r' ? hull + wide * 0.55f : Math.max(e[0], hull + wide * 0.75f);
            r.set(s * x - wide / 2, e[1], s * x + wide / 2, e[1] + tall);
            path.rewind();
            path.addRoundRect(r, wide * 0.42f, wide * 0.42f, Path.Direction.CW);
            return true;
        }

        // -------------------------------------------------------- painting

        private int[] rounded(int color) { return new int[] {mix(color, DARK, 0.3f), mix(color, 0xffffffff, 0.18f), color, mix(color, DARK, 0.36f)}; }
        private static final float[] ROUND = {0, 0.42f, 0.6f, 1};

        /** Fills the outline as something round lit from the upper left. */
        private void tube(int color, float half) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff000000);
            paint.setShader(new LinearGradient(-half, 0, half, 0, rounded(color), ROUND, Shader.TileMode.CLAMP));
            c.drawPath(path, paint);
            paint.setShader(null);
        }

        private void surfaceIn(int s, int color) { fill(s < 0 ? mix(color, 0xffffffff, 0.12f) : mix(color, DARK, 0.1f)); }

        private void wings(Coat coat, int color) {
            for (int s = -1; s <= 1; s += 2) {
                wing(s);
                surfaceIn(s, color);
                float half = f.span / 2, back = (float) Math.tan(Math.toRadians(f.sweep)) * (half - hull * 0.8f), y = f.wing + f.hull * 0.2f;
                if (coat.tip != 0 && f.span > 25) {
                    c.save();
                    c.clipPath(path);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(coat.tip);
                    float x = half - Math.max(1.4f * u, half * 0.03f);
                    c.drawRect(s < 0 ? -half - u : x, y, s < 0 ? -x : half + u, y + back + f.tip + u, paint);
                    c.restore();
                }
                if (px < 39) continue;
                paint.setStyle(Paint.Style.STROKE);  // Where the flaps begin.
                paint.setStrokeWidth(0.7f * u);
                paint.setColor(0x591e2834);
                c.drawLine(s * (hull + (half - hull) * 0.12f), y + f.root * 0.76f + back * 0.06f, s * half * 0.93f, y + back * 0.93f + f.tip * 0.66f, paint);
            }
        }

        private void tails(int color) {
            for (int s = -1; s <= 1; s += 2) {
                tail(s);
                surfaceIn(s, color);
                if (f.is('t')) line(0x730a0f16, 0.5f);
            }
        }

        private void propeller(float x, float y, float across) {
            float half = Math.max(across, 4 * u) / 2, thick = Math.max(across * 0.05f, 0.55f * u);
            r.set(x - half, y - thick, x + half, y + thick);
            paint.setStyle(Paint.Style.FILL); paint.setColor(0xb4e1e8ee); c.drawOval(r, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(0.5f * u); paint.setColor(0x8c0a0f16); c.drawOval(r, paint);
        }

        private void engines(Coat coat, boolean top) {
            for (int i = 0; i < f.engines.length; i++) for (int s = -1; s <= 1; s += 2) {
                char kind = f.kinds.charAt(i);
                if ((kind == 'c' || kind == 'o') != top || !engine(i, s)) continue;
                // Dark ones are lightened, or they would sink into the outline.
                fill(light(coat.engine) < 110 ? mix(coat.engine, 0xffffffff, 0.25f) : mix(coat.engine, DARK, 0.08f));
                if (top) line(0x990a0f16, 0.6f);
                if (px < 39 || kind == 'p' || kind == 'x') continue;
                float wide = r.width();
                r.set(r.centerX() - wide * 0.36f, r.top + 0.1f * u, r.centerX() + wide * 0.36f, r.top + 1.5f * u);
                paint.setStyle(Paint.Style.FILL); paint.setColor(0xbf141c26); c.drawOval(r, paint);
            }
        }

        void airplane(Coat coat) {
            boolean high = f.is('u'), raised = f.is('t');
            // Small aircraft wear their paint on the wings too.
            int wing = f.is('b') && light(coat.hull[0]) > 150 ? mix(coat.hull[0], Coat.METAL, 0.45f) : coat.wing;
            if (f.is('c')) {  // The small wing at the nose.
                for (int s = -1; s <= 1; s += 2) { surface(s, 0, f.length * 0.09f, 0, f.root * 0.45f, f.root * 0.3f, f.span * 0.12f, 0); line(0xe60a0f16, 2.2f); surfaceIn(s, wing); }
            }
            engines(coat, false);
            if (!high) wings(coat, wing);
            if (!raised) tails(wing);
            if (f.is('w')) { cockpit(); tube(coat.hull[0], hull * 0.56f); }
            hull();
            for (int i = 0, n = coat.hull.length; i < n; i++) {
                if (i > 0 && coat.hull[i] == coat.hull[i - 1]) continue;
                c.save();
                c.clipRect(-hull * 2, i == 0 ? -u : f.length * i / n, hull * 2, f.length + u);
                tube(coat.hull[i], hull);
                c.restore();
            }
            if (f.is('w')) line(0x660a0f16, 0.5f);
            if (high) {
                wings(coat, wing);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(mix(wing, 0xffffffff, 0.08f));
                float top = f.wing + f.hull * 0.2f;
                c.drawRect(-hull * 0.85f, top, hull * 0.85f, top + Math.max(f.root, 2.6f * u), paint);
            }
            if (raised) tails(wing);
            engines(coat, true);
            fin(coat);
            glass(high);
            for (int i = 0; i < f.engines.length; i++) {
                char kind = f.kinds.charAt(i);
                float[] e = f.engines[i];
                if (kind == 'n') propeller(0, 0, e[4]);
                if (kind == 'p' || kind == 'x') for (int s = -1; s <= 1; s += 2) propeller(s * Math.max(e[0], hull + 1.5f * u), kind == 'p' ? e[1] : e[1] + e[2], e[4]);
            }
        }

        private void fin(Coat coat) {
            if (f.is('v')) return;  // Its tail is the fin.
            if (f.is('e')) for (int s = -1; s <= 1; s += 2) { end(s); fill(coat.fin); line(0x800a0f16, 0.45f); }
            float half = Math.max(f.hull * 0.24f, 2.2f * u) / 2, front = f.tail - f.tailRoot * (f.is('t') ? 0.8f : 0.45f), end = Math.min(f.length, f.tail + f.tailRoot), at = front + (end - front) * 0.35f;
            path.rewind();
            path.moveTo(0, front);
            path.lineTo(half, at); path.lineTo(half, end); path.lineTo(-half, end); path.lineTo(-half, at);
            path.close();
            if (!f.is('f')) { fill(coat.fin); line(0x800a0f16, 0.45f); return; }
            for (int s = -1; s <= 1; s += 2) {  // Two of them, side by side.
                c.save();
                c.translate(s * Math.max(hull * 0.7f, 1.6f * u), 0);
                fill(coat.fin); line(0x800a0f16, 0.45f);
                c.restore();
            }
        }

        private void glass(boolean high) {
            boolean small = f.is('l'), whale = f.is('w');
            float y = small ? high ? f.wing - f.hull * 0.32f : f.wing : f.hull * (whale ? 0.3f : 0.62f), wide = hull * (small ? 0.72f : whale ? 0.45f : 0.62f), tall = Math.max(f.hull * (small ? high ? 0.45f : 0.8f : 0.3f), 1.1f * u);
            path.rewind();
            path.moveTo(-wide * 0.7f, y);
            path.quadTo(0, y - tall * 0.6f, wide * 0.7f, y);
            path.lineTo(wide, y + tall);
            path.quadTo(0, y + tall * 0.55f, -wide, y + tall);
            path.close();
            fill(GLASS);
        }

        // -------------------------------------------------------- helicopters

        private void body(float mast) {
            float h = Math.max(f.hull / 2, 2.8f * u), top = Math.max(0, mast - f.length * 0.28f), low = mast + Math.max(f.length * 0.2f, h), boom = Math.max(h * 0.2f, u);
            path.rewind();
            if (f.is('d')) { r.set(-h, 0, h, f.length); path.addRoundRect(r, h, h, Path.Direction.CW); return; }
            path.moveTo(0, top);
            path.cubicTo(h * 1.25f, top, h * 1.25f, low - h * 0.6f, boom, low);
            path.lineTo(boom * 0.8f, f.length);
            path.lineTo(-boom * 0.8f, f.length);
            path.lineTo(-boom, low);
            path.cubicTo(-h * 1.25f, low - h * 0.6f, -h * 1.25f, top, 0, top);
            path.close();
        }

        void helicopter(Coat coat) {
            float mast = f.span / 2, h = Math.max(f.hull / 2, 2.8f * u), top = Math.max(0, mast - f.length * 0.28f);
            int color = f.is('d') || light(coat.fin) > 200 || light(coat.hull[0]) < 200 ? coat.hull[0] : coat.fin;  // White ones are hard to see through the rotor.
            body(mast);
            tube(color, h);
            line(0xe60a0f16, 0.6f);
            r.set(-h * 0.62f, top + f.length * 0.03f, h * 0.62f, top + Math.max(f.length * 0.13f, 2 * u));
            paint.setStyle(Paint.Style.FILL); paint.setColor(GLASS); c.drawOval(r, paint);
            if (!f.is('d')) {  // The tail rotor and the small wing beside it.
                paint.setStyle(Paint.Style.STROKE); paint.setColor(0xffdfe6ec); paint.setStrokeWidth(1.2f * u);
                c.drawLine(-h * 0.9f, f.length * 0.9f, h * 0.9f, f.length * 0.9f, paint);
            }
            paint.setStyle(Paint.Style.FILL); paint.setColor(0x38e1e8ee);
            for (int i = 0; i < f.rotors(); i++) c.drawCircle(0, f.mast(i), f.reach(), paint);
        }

    }

    private Above() {}
}
