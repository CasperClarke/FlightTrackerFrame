package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.LruCache;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Aircraft as the map shows them: from above in their own paint (see Above), or as silhouettes in one color. The silhouettes
 * are from adsb.fi's map (tar1090), 88 shapes for 2,661 aircraft types, and also stand in for types Above doesn't know.
 */
final class Shapes {
    static final class Shape {
        final Path path = new Path();  // Centered on 0,0; longest side is 1; nose up.
        Path accent;
        boolean rotates;
    }

    /** Real wingspans in meters, so an A380 is drawn larger than a Cessna. From the Fireplace project's map. */
    private static final String SPANS = "a319 34 a320 36 a321 36 p8 38 e737 36 b737 35 b738 36 b739 36 airliner 34 blimp 20 "
            + "balloon 15 cessna 11 a359 65 a332 60 heavy_2e 61 md11 52 c130 40 hi_perf 11 f18 12 e3awacs 44 heavy_4e 66 "
            + "single_turbo 16 jet_nonswept 15 jet_swept 22 twin_large 22 twin_small 12 a225 88 a400 42 uav 15 lancaster 31 "
            + "beluga 45 c17 42 c5 68 super_guppy 47 wb57 37 a380 80 il_62 43 u2 31 glider 18 p3_orion 30 cirrus_sr22 12 "
            + "helicopter 12 pa24 11 a10 17 chinook 18 apache 15 blackhawk 16 s61 19 c2 25 b52 56 b707 44 strato 117 "
            + "b1b_lancer 42 e390 35 mil24 17 puma 15";

    private final Map<String, Shape> shapes = new HashMap<>();
    private final Map<String, Float> spans = new HashMap<>();
    private JSONObject types = new JSONObject(), categories = new JSONObject();
    private final LruCache<String, Bitmap> sprites = new LruCache<String, Bitmap>(10 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024 + 1; }
    };

    private final Prefs prefs;
    Livery livery;  // Where the paint comes from.
    Easel painter;  // Without one, pictures are made at once.

    Shapes(Context context, Prefs prefs) {
        this.prefs = prefs;
        String[] s = SPANS.split(" ");
        for (int i = 0; i + 1 < s.length; i += 2) spans.put(s[i], Float.valueOf(s[i + 1]));
        try (InputStream in = context.getAssets().open("aircraft.json")) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            JSONObject doc = new JSONObject(out.toString("UTF-8")), all = doc.getJSONObject("shapes");
            types = doc.getJSONObject("types");
            categories = doc.getJSONObject("categories");
            for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
                String name = it.next();
                try {
                    shapes.put(name, build(all.getJSONObject(name)));
                } catch (JSONException | RuntimeException e) {
                    android.util.Log.w("FlightFrame", "shape " + name + ": " + e);
                }
            }
        } catch (IOException | JSONException e) {
            android.util.Log.e("FlightFrame", "aircraft shapes", e);
        }
    }

    int count() { return shapes.size(); }

    void trim() { sprites.trimToSize(2 * 1024); }

    private static Shape build(JSONObject o) throws JSONException {
        Shape s = new Shape();
        s.rotates = !o.optBoolean("noRotate");
        add(s.path, o.get("path"));
        if (o.has("accent")) { s.accent = new Path(); add(s.accent, o.get("accent")); }
        Matrix m = new Matrix();
        String transform = o.optString("transform");
        if (!transform.isEmpty()) {
            String[] v = transform.substring(transform.indexOf('(') + 1, transform.indexOf(')')).split("[ ,]+");
            if (transform.startsWith("scale")) m.postScale(Float.parseFloat(v[0]), Float.parseFloat(v[1]));
            if (transform.startsWith("rotate")) m.postRotate(Float.parseFloat(v[0]), Float.parseFloat(v[1]), Float.parseFloat(v[2]));
        }
        String[] box = o.getString("viewBox").trim().split("[ ,]+");
        if (o.optBoolean("noAspect"))
            m.postScale((float) o.getDouble("w") / Float.parseFloat(box[2]), (float) o.getDouble("h") / Float.parseFloat(box[3]));
        s.path.transform(m);
        RectF r = new RectF();
        s.path.computeBounds(r, true);
        float k = 1 / Math.max(r.width(), r.height());
        Matrix fit = new Matrix();
        fit.postTranslate(-r.centerX(), -r.centerY());
        fit.postScale(k, k);
        s.path.transform(fit);
        if (s.accent != null) { s.accent.transform(m); s.accent.transform(fit); }
        return s;
    }

    private static void add(Path p, Object d) throws JSONException {
        if (d instanceof JSONArray) {
            for (int i = 0; i < ((JSONArray) d).length(); i++) SvgPath.append(p, ((JSONArray) d).getString(i));
        } else {
            SvgPath.append(p, d.toString());
        }
    }

    /** What was last worked out for one aircraft. Looking it all up again for every frame is slow on a weak frame. */
    static final class Look {
        private String type, category, name;
        private float airliner = -1, length;
        private int size, color;
        private Bitmap picture;
        // What it wears, and what that was worked out from.
        private Above.Form form;
        private String paint, callsign, reg, owner;
        private boolean unsure;
        private int era, style = -1;  // era: the livery file it was all looked up in.
        private Above.Coat coat;
        Bitmap rim;  // To be drawn under the picture, in the color of the altitude. null when there is none.
        // Its steady lights in one picture, and what that was made for.
        Bitmap lights;
        Above.Form lightsForm;
        int lightsStage, lightsSize;
        Bitmap blades;  // Of a helicopter's rotor, to be drawn over the picture. null when there is none.
        private boolean rimmed;
    }

    private String name(Plane p) {
        Look l = p.look;
        if (l.name == null || !p.type.equals(l.type) || !p.category.equals(l.category) || livery != null && l.era != livery.era) {
            if (livery != null) l.era = livery.era;
            l.type = p.type;
            l.category = p.category;
            l.name = find(p);
            l.form = form(p);
            l.airliner = -1;
            l.picture = l.blades = null;
            l.paint = null;
        }
        if (l.style != prefs.look) { l.style = prefs.look; l.airliner = -1; l.picture = null; l.rim = l.blades = null; }
        return l.name;
    }

    private String find(Plane p) {
        JSONArray a = types.optJSONArray(p.type);
        if (a == null) a = categories.optJSONArray(p.category);
        String n = a == null ? "airliner" : a.optString(0);
        return shapes.containsKey(n) ? n : "airliner";
    }

    private static final String[] USUAL = {"A1", "C172", "A2", "C25A", "A3", "A320", "A4", "B752", "A5", "A333", "A7", "AS50"};

    private Above.Form form(Plane p) {
        if (livery == null) return null;
        Above.Form f = livery.form(p.type);
        if (f != null || types.has(p.type)) return f;
        for (int i = 0; i < USUAL.length; i += 2) if (USUAL[i].equals(p.category)) return livery.form(USUAL[i + 1]);
        return categories.has(p.category) ? null : livery.form("A320");
    }

    boolean rotates(Plane p) { Shape s = shapes.get(name(p)); return s == null || s.rotates || p.look.form != null && prefs.look != Prefs.CLASSIC; }

    /** On-screen length for a 36 m airliner of the given length: grows gently with real size. */
    float length(Plane p, float airliner) {
        name(p);
        if (p.look.airliner != airliner) { p.look.length = measure(p, airliner); p.look.airliner = airliner; }
        return p.look.length;
    }

    private float measure(Plane p, float airliner) {
        if (prefs.look != Prefs.CLASSIC) {
            float real = p.look.form != null ? p.look.form.longest() : span(p);
            return Math.max(Math.min(18, airliner * 0.62f), Math.min(airliner * 1.65f, airliner * (float) Math.pow(real / 38f, 0.6)));
        }
        return Math.max(airliner * 0.62f, Math.min(airliner * 1.45f, airliner * (float) Math.pow(span(p) / 36f, 0.42)));
    }

    private float span(Plane p) {
        JSONArray a = types.optJSONArray(p.type);
        Float span = spans.get(name(p));
        return (span == null ? 12f : span) * (a == null ? 1f : (float) a.optDouble(1, 1));
    }

    private static final int[] SIZES = {14, 20, 28, 39, 55, 80, 110};

    /** Pictures are made in a few sizes and shrunk to fit, or zooming would redraw every aircraft on every frame. */
    static int size(float length) {
        for (int s : SIZES) if (s >= length) return s;
        return SIZES[SIZES.length - 1];
    }

    static Above.Form formOf(Plane p) { return p.look.form; }
    static Above.Form formOf(Look l) { return l.form; }

    /** How large the picture that sprite() gave for it was made. */
    static int madeFor(Plane p) { return p.look.size; }

    /** A crisp picture of the aircraft, nose up, with a dark edge and a soft shadow. Out of time, it may be the last one, or null. */
    Bitmap sprite(Plane p, float length, int color, Budget time) {
        int px = size(length);
        String n = name(p);
        Look l = p.look;
        if (prefs.look != Prefs.CLASSIC) return painted(p, px, time);
        px = Math.min(px, 80);
        if (l.picture == null || l.size != px || l.color != color) {
            Bitmap b = make(n, px, color, time);
            if (b == null) return l.picture;
            l.picture = b;
            l.size = px;
            l.color = color;
        }
        return l.picture;
    }

    /** Keeps the making of pictures from holding up a frame: past its time, the rest waits for the next frames. */
    static final class Budget {
        private long left, began;
        boolean ranOut;
        void start(int ms) { left = ms * 1000000L; ranOut = false; }
        boolean begin() { if (left <= 0) { ranOut = true; return false; } began = System.nanoTime(); return true; }
        void end() { left -= System.nanoTime() - began; }
    }

    /** What the aircraft wears. The livery only has to be found again when something it depends on has changed. */
    private Above.Coat coat(Plane p, Budget time) {
        Look l = p.look;
        if (livery == null) return Above.PLAIN;
        boolean same = l.paint != null && p.callsign.equals(l.callsign) && p.reg.equals(l.reg) && p.owner.equals(l.owner);
        if (!same || l.unsure && livery.known(p.reg)) {
            if (!time.begin()) return l.coat != null ? l.coat : Above.PLAIN;
            l.paint = livery.paintAbove(p);
            l.callsign = p.callsign; l.reg = p.reg; l.owner = p.owner;
            l.unsure = livery.unsure(p);
            time.end();
        }
        Above.Coat c = l.paint == null ? null : livery.coat(l.paint);
        return c != null ? c : l.coat != null ? l.coat : Above.PLAIN;
    }

    private Bitmap painted(Plane p, int px, Budget time) {
        Look l = p.look;
        boolean rimmed = prefs.look == Prefs.RIMMED || p.urgent();
        Above.Coat coat = coat(p, time);
        if (l.picture != null && l.size == px && l.coat == coat && l.rimmed == rimmed) return l.picture;
        String what = (l.form != null ? "=" + l.form.id : l.name) + " " + px;
        String key = what + (rimmed ? " r " : " ") + coat.id;
        Bitmap b = sprites.get(key), rim = rimmed ? sprites.get(what) : null;
        if (b == null || rimmed && rim == null) {
            if (painter != null) {
                final Above.Form form = l.form;
                final Shape shape = shapes.get(l.name);
                painter.ask(key, () -> {
                    Path outline = form != null ? null : scaled(shape, px);
                    return new Bitmap[] {form != null ? Above.body(form, px, coat, rimmed) : Above.body(outline, px, coat, rimmed),
                            !rimmed ? null : form != null ? Above.rim(form, px) : Above.rim(outline, px)};
                }, made -> { sprites.put(key, made[0]); if (made[1] != null) sprites.put(what, made[1]); });
                return l.picture;
            }
            if (!time.begin()) return l.picture;
            Path outline = l.form != null ? null : scaled(shapes.get(l.name), px);
            if (rimmed && rim == null) sprites.put(what, rim = l.form != null ? Above.rim(l.form, px) : Above.rim(outline, px));
            if (b == null) sprites.put(key, b = l.form != null ? Above.body(l.form, px, coat, rimmed) : Above.body(outline, px, coat, rimmed));
            time.end();
        }
        if (l.form != null && l.form.blades > 0) {
            l.blades = sprites.get("blades " + what);
            if (l.blades == null) sprites.put("blades " + what, l.blades = Above.blades(l.form, px));
        }
        l.picture = b;
        l.rim = rim;
        l.size = px;
        l.coat = coat;
        l.rimmed = rimmed;
        return b;
    }

    private static Path scaled(Shape s, int px) {
        Path out = new Path();
        Matrix m = new Matrix();
        m.setScale(px, px);
        if (s != null) s.path.transform(m, out);
        return out;
    }

    private Bitmap make(String n, int px, int color, Budget time) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[0] = Math.round(hsv[0] / 8) * 8 % 360;  // A few dozen colors are enough, and keep the cache small.
        String key = n + px + "_" + (int) hsv[0] + "_" + (int) (hsv[1] * 10);
        Bitmap b = sprites.get(key);
        if (b != null) return b;
        if (!time.begin()) return null;
        int size = (int) (px * 1.5f) + 12;
        b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Shape s = shapes.get(n);
        if (s == null) { time.end(); return b; }
        Canvas c = new Canvas(b);
        c.translate(size / 2f, size / 2f);
        Matrix m = new Matrix();
        m.setScale(px, px);
        Path body = new Path();
        s.path.transform(m, body);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xb0000000);
        if (px > 23) paint.setMaskFilter(new BlurMaskFilter(Math.max(2f, px * 0.07f), BlurMaskFilter.Blur.NORMAL));
        c.drawPath(body, paint);
        paint.setMaskFilter(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Math.max(2f, px * 0.055f));
        paint.setColor(0xe60a0f16);
        c.drawPath(body, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.HSVToColor(hsv));
        c.drawPath(body, paint);
        if (s.accent != null) {
            Path extra = new Path();
            s.accent.transform(m, extra);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1f);
            paint.setColor(0x80101820);
            c.drawPath(extra, paint);
        }
        sprites.put(key, b);
        time.end();
        return b;
    }
}
