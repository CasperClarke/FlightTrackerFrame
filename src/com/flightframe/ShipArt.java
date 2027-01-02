package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;

/**
 * Pictures of cruise ships, from the side with the bow to the left and from above. Lines W of the livery file hold the
 * steps of each class, lines B the paint of each ship, lines I what stands behind the ships in a port; tools/liveries/ship_kit.py explains them. They are long, so they aren't kept
 * in memory, only where each of them begins in the file. Main thread, but for the painting.
 */
final class ShipArt {
    static final int DEEP = 230, HIGH = 246;                         // The waterline of a side view, and its lower edge.
    static final int FROM = 150, TALL = 160;                         // The part of a view from above that is used.
    static final float SHORE = 0.33f;                                // How high the picture of a port is for its width.
    private static final int EDGE = 8;                               // Room in front of the bow and behind the stern.
    static final float LONG = 1000 + 2 * EDGE;

    private final Context context;
    private final Typeface font;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService painter = Executors.newSingleThreadExecutor(Easel.beside("painting"));
    private final LruCache<String, Bitmap> sides = new LruCache<>(12);
    private final Map<String, Bitmap> tops = new HashMap<>();        // By class. Small.
    static final float SMALL = 100;                                   // Up to about this long on the map a ship is drawn with a pale edge. Its shape is the same at any size.
    private final Set<String> wanted = new HashSet<>(), failed = new HashSet<>();
    private boolean painting, closed;
    private int version = -1;

    ShipArt(Context context, Typeface font, Runnable changed) { this.context = context; this.font = font; this.changed = changed; }

    void close() { closed = true; painter.shutdownNow(); }

    void trim() { sides.evictAll(); }

    /** Work on the same thread, where find() may be used. */
    void beside(Runnable work) { if (!closed) painter.execute(work); }

    private void fresh() {
        if (version == Ship.version) return;
        version = Ship.version;
        sides.evictAll();
        tops.clear();
        wanted.clear();
        failed.clear();
    }

    /** From the side, so many pixels wide, or null while it isn't painted yet. */
    Bitmap side(Ship s, int wide) {
        fresh();
        String key = "B" + s.ids[0] + "\t" + s.kind + "\t" + wide;
        Bitmap b = sides.get(key);
        if (b == null) want(key);
        return b;
    }

    /** The lit windows of that picture alone, or null while they aren't painted yet. */
    Bitmap lit(Ship s, int wide) {
        fresh();
        String key = "B" + s.ids[0] + "\t" + s.kind + "\t" + wide + "\tlit";
        Bitmap b = sides.get(key);
        if (b == null) want(key);
        return b;
    }

    /** From above, with the bow to the left. All of a class look alike. small: to be drawn no longer than SMALL. */
    Bitmap top(String kind, boolean small) {
        fresh();
        Bitmap b = tops.get(kind + (small ? "\tsmall" : ""));
        if (b == null) want("W" + kind + (small ? "\tsmall" : ""));
        return b;
    }

    /** From the side, what belongs to a ship at anchor: "tender", the boat to the shore, or "pontoon", where people step into it. Null while it isn't painted, or when the file has none. */
    Bitmap boat(String name, int wide) {
        fresh();
        String key = name + "\tside\t" + wide;
        Bitmap b = tops.get(key);
        if (b == null) want("W" + key);
        return b;
    }

    /** From above, a part of the party's docks, so many pixels wide. */
    Bitmap dock(String name, int wide) {
        fresh();
        String key = name + "\tabove\t" + wide;
        Bitmap b = tops.get(key);
        if (b == null) want("W" + key);
        return b;
    }

    /** Whatever else the land is taken from: the kind of land behind a port, or 0 while that isn't known. */
    interface Kinds { char behind(double lat, double lon); }
    Kinds kinds = (lat, lon) -> 0;

    /** The same, and behind a port without a drawing the landscape that passes behind aircraft there. */
    Bitmap behind(Ship.Port p, int wide, boolean lit) {
        if (p == null || !p.shore.isEmpty()) return shore(p, wide, lit);
        char kind = kinds.behind(p.lat, p.lon);
        if (kind == 0 || lit && kind != 'u') return null;  // Only the city has windows that shine.
        fresh();
        String key = land(p, kind, wide) + (lit ? "\tlit" : "");
        Bitmap b = sides.get(key);
        if (b == null) want(key);
        return b;
    }

    /** Each port has another part of the landscape, so that two of them don't look the same. */
    static String land(Ship.Port p, char kind, int wide) { return Scenery.landscape(kind) + "\t" + wide + "\t" + (p.code.hashCode() & 0xffff) % 1000; }

    /** What stands behind the ships in a port, its lower edge on the water, or null when it isn't painted yet or has no drawing. */
    Bitmap shore(Ship.Port p, int wide, boolean lit) {
        if (p == null || p.shore.isEmpty()) return null;
        fresh();
        String key = "I" + p.shore + "\t" + wide + (lit ? "\tlit" : "");
        Bitmap b = sides.get(key);
        if (b == null) want(key);
        return b;
    }

    /** What stands behind a ship at a place worth seeing, by the name of its line I. */
    Bitmap sight(String name, int wide, boolean lit) {
        if (name.equals("-")) return null;
        fresh();
        String key = "I" + name + "\t" + wide + (lit ? "\tlit" : "");
        Bitmap b = sides.get(key);
        if (b == null) want(key);
        return b;
    }

    /** Counts what was asked for and is still being painted. Whoever sees it stand still while asking has all there is. */
    int missing;

    private void want(String key) {
        if (closed || failed.contains(key)) return;
        missing++;
        if (!wanted.add(key) || painting) return;
        painting = true;
        main.post(this::paint);  // After the others of this drawing.
    }

    private void paint() {
        if (closed || wanted.isEmpty()) { painting = false; return; }
        final Set<String> now = new HashSet<>(wanted);
        final int of = version;
        painter.execute(() -> {
            Map<String, Bitmap> done = new HashMap<>();
            try {
                Set<String> lines = new HashSet<>();
                for (String k : now) {
                    String[] f = k.split("\t");
                    lines.add(f[0]);
                    if (k.startsWith("B")) lines.add("W" + f[1]);
                }
                lines.add("W" + Ship.PLAIN);
                Map<String, String> found = find(lines);
                for (String k : now) try {
                    done.put(k, paint(k, found));
                } catch (JSONException | RuntimeException | OutOfMemoryError e) {
                    Log.w("FlightFrame", "ship " + k, e);
                }
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "ships", e);
            }
            main.post(() -> {
                painting = false;
                if (of == version) for (String k : now) {
                    wanted.remove(k);
                    Bitmap b = done.get(k);
                    if (b == null) failed.add(k); else if (k.startsWith("W")) tops.put(k.substring(1), b); else sides.put(k, b);
                }
                if (!wanted.isEmpty()) { painting = true; paint(); }
                changed.run();
            });
        });
    }

    private String placesOf = "";                                     // Which file these are places in. The painter's alone, as places.
    private final Map<String, Long> places = new HashMap<>();

    /** The lines that begin so, from the newest livery file that has ships. */
    Map<String, String> find(Set<String> starts) throws IOException {
        File newer = LiveryFile.newer(context);
        if (newer != null) try {
            Map<String, String> m = find(newer, newer.length() + " " + newer.lastModified(), starts);
            if (m.containsKey("W" + Ship.PLAIN)) return m;
        } catch (IOException e) {
            Log.i("FlightFrame", "ships: " + e);
        }
        return find(null, "own", starts);
    }

    private InputStream open(File f) throws IOException { return f == null ? context.getAssets().open("liveries.txt") : new FileInputStream(f); }

    /** The file has megabytes, and reading them as text takes a frame a second. So it is gone through once, and after that only the lines themselves are read. */
    private Map<String, String> find(File f, String name, Set<String> starts) throws IOException {
        if (!name.equals(placesOf)) {
            placesOf = "";
            places.clear();
            try (InputStream in = open(f)) { places(in, places); }
            placesOf = name;
        }
        List<String> order = new ArrayList<>();
        for (String k : starts) if (places.containsKey(k)) order.add(k);
        Collections.sort(order, (a, b) -> Long.compare(places.get(a), places.get(b)));
        Map<String, String> out = new HashMap<>();
        try (InputStream in = open(f)) {
            long at = 0;
            byte[] part = new byte[16384];
            ByteArrayOutputStream line = new ByteArrayOutputStream(32768);
            int have = 0, from = 0;  // What of part is still to be read.
            for (String k : order) {
                for (long far = places.get(k) - at; far > 0; ) {
                    if (from < have) { int n = (int) Math.min(far, have - from); from += n; at += n; far -= n; continue; }
                    long n = in.skip(far);
                    if (n <= 0) { if (in.read() < 0) throw new IOException("shorter than it was"); n = 1; }
                    at += n; far -= n;
                }
                line.reset();
                for (boolean end = false; !end; ) {
                    if (from == have) { from = 0; have = in.read(part); if (have <= 0) { have = 0; break; } }
                    int i = from;
                    while (i < have && part[i] != '\n') i++;
                    line.write(part, from, i - from);
                    end = i < have;
                    at += i - from + (end ? 1 : 0);
                    from = end ? i + 1 : i;
                }
                String l = line.toString("ISO-8859-1").trim();  // Nothing but ASCII in these lines.
                if (!l.startsWith(k)) { placesOf = ""; throw new IOException("another file by now"); }
                out.put(k, l);
            }
        }
        return out;
    }

    /** Where the lines W, B, I, U and ZL begin, by what stands before their first comma or tab. */
    static void places(InputStream in, Map<String, Long> places) throws IOException {
        byte[] part = new byte[65536];
        StringBuilder start = new StringBuilder();
        long at = 0, line = 0;
        boolean begins = true, reads = false;
        for (int n; (n = in.read(part)) > 0; at += n) for (int i = 0; i < n; i++) {
            byte b = part[i];
            if (b == '\n') { begins = true; reads = false; line = at + i + 1; }
            else if (begins) {
                begins = false;
                reads = b == 'W' || b == 'B' || b == 'I' || b == 'U' || b == 'Z';
                start.setLength(0);
                if (reads) start.append((char) b);
            } else if (reads) {
                if (start.length() == 1 && start.charAt(0) == 'Z' && b != 'L') reads = false;  // Of the trains' many lines only the landscapes.
                else if (b == ',' || b == '\t') { places.put(start.toString(), line); reads = false; } else start.append((char) b);
            }
        }
    }

    private Bitmap paint(String key, Map<String, String> lines) throws JSONException {
        String[] f = key.split("\t");
        if (key.startsWith("W")) {
            String l = lines.get(f[0]);
            if (f.length > 2 && f[1].equals("above")) return l == null ? null : top(l, Integer.parseInt(f[2]), 1);
            if (f.length > 2) return l == null ? null : side(l, null, Integer.parseInt(f[2]), font, false);
            if (l == null) l = lines.get("W" + Ship.PLAIN);
            return f.length > 1 ? edged(top(l, 112, 1)) : top(l, 320, 1);
        }
        if (key.startsWith("I")) {
            Bitmap b = shore(lines.get(f[0]), Integer.parseInt(f[1]), font, f.length > 2);
            return f.length > 2 ? soft(b) : b;
        }
        if (key.startsWith("ZL")) {
            Bitmap b = land(lines.get(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2]), f.length > 3);
            return f.length > 3 ? soft(b) : b;
        }
        String shape = lines.get("W" + f[1]), own = lines.get(f[0]);
        if (shape == null) shape = lines.get("W" + Ship.PLAIN);
        return f.length > 3 ? soft(side(shape, own, Integer.parseInt(f[2]), font, true)) : side(shape, own, Integer.parseInt(f[2]), font, false);
    }

    /** Lights as small as these jump from pixel to pixel when the ship rocks, which looks like flicker. So each one is spread a little. */
    private static Bitmap soft(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] from = new int[w * h], to = new int[w * h];
        b.getPixels(from, 0, w, 0, 0, w, h);
        for (int y = 1; y < h - 1; y++) for (int x = 1; x < w - 1; x++) {
            int sum = 0, i = y * w + x;
            for (int v = -1; v <= 1; v++) for (int u = -1; u <= 1; u++) sum += (from[i + v * w + u] >>> 24) * (2 - Math.abs(u)) * (2 - Math.abs(v));
            to[i] = Math.min(255, sum / 9) << 24 | 0xffd98a;
        }
        b.setPixels(to, 0, w, 0, 0, w, h);
        return b;
    }

    static Bitmap side(String shape, String own, int wide, Typeface font) throws JSONException { return side(shape, own, wide, font, false); }

    private static Bitmap side(String shape, String own, int wide, Typeface font, boolean lit) throws JSONException {
        Bitmap b = Bitmap.createBitmap(wide, Math.round(wide / LONG * HIGH), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(wide / LONG, wide / LONG);
        c.translate(EDGE, 0);
        new Steps(c, font, lit).draw(new JSONArray(shape.split("\t", 5)[3]), own == null ? null : new JSONArray(own.split("\t", 6)[5]));
        return b;
    }

    private static Bitmap shore(String line, int wide, Typeface font, boolean lit) throws JSONException {
        Bitmap b = Bitmap.createBitmap(wide, Math.round(wide * SHORE), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(wide / 1000f, wide / 1000f);
        c.translate(0, 1000 * SHORE - DEEP);
        new Steps(c, font, lit).draw(new JSONArray(line.split("\t", 2)[1]), null);
        return b;
    }

    private static final float LAND = 0.42f;  // How large a landscape is for the card, as behind an aircraft that flies low.

    /** A landscape in place of a port's drawing, its ground on the water. from: where it begins; it goes on at its right edge as at its left one. */
    static Bitmap land(String line, int wide, int from, boolean lit) throws JSONException {
        Bitmap b = Bitmap.createBitmap(wide, Math.round(wide * SHORE), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float k = LAND * wide / Scene.WIDE;
        JSONArray steps = new JSONArray(line.split("\t", 4)[2]);
        c.translate(0, b.getHeight());
        c.scale(k, k);
        c.translate(-from, -Scenery.GROUND);
        for (int i = 0; i < 2; i++) {
            c.save();
            c.clipRect(0, -1000, Scenery.WIDE, Scenery.GROUND);
            Steps all = new Steps(c, null, lit);
            all.pale = 256;  // The far city's windows are as pale as all of it.
            all.draw(steps, null);
            c.restore();
            c.translate(Scenery.WIDE, 0);
        }
        return b;
    }

    /** With a pale edge around it, as it is hard to see on dark water. */
    private static Bitmap edged(Bitmap b) {
        Bitmap out = Bitmap.createBitmap(b.getWidth() + 8, b.getHeight() + 8, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Bitmap shape = b.extractAlpha();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xd0eaf3f7);
        for (int i = 0; i < 12; i++) c.drawBitmap(shape, 4 + 1.8f * (float) Math.cos(i * Math.PI / 6), 4 + 1.8f * (float) Math.sin(i * Math.PI / 6), p);
        c.drawBitmap(b, 4, 4, null);
        shape.recycle();
        b.recycle();
        return out;
    }

    static Bitmap top(String shape, int wide, float broad) throws JSONException {
        Bitmap b = Bitmap.createBitmap(wide, Math.round(wide / LONG * TALL * broad), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(wide / LONG, wide / LONG * broad);
        c.translate(EDGE, -FROM);
        new Steps(c, null, false).draw(new JSONArray(shape.split("\t", 5)[4]), null);
        return b;
    }

    /** Tries everything a downloaded file says about ships, small. Throws when some of it can't be drawn. */
    static void check(InputStream from, Typeface font) throws IOException, JSONException {
        Map<String, String> shapes = new HashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(from, "ISO-8859-1"), 65536)) {
            for (String l; (l = in.readLine()) != null; ) {
                if (l.startsWith("W")) {
                    side(l, null, 60, font).recycle();
                    top(l, 60, 1).recycle();
                    shapes.put(l.substring(1, l.indexOf('\t')), "W\t0\t0\t[[\"paint\"],[\"own\"]]\t[]");
                } else if (l.startsWith("I")) {
                    shore(l, 60, font, false).recycle();
                } else if (l.startsWith("U")) {
                    for (int i = 0; i < 2; i++) { Scenery.Strip s = Scenery.paint(l, 100, i == 1); if (s.picture != null) s.picture.recycle(); }
                } else if (l.startsWith("B")) {
                    String[] f = l.split("\t", 6);
                    if (!shapes.containsKey(f[3])) throw new IOException("no ship " + f[3]);
                    side(shapes.get(f[3]), l, 60, font).recycle();
                }
            }
        }
    }

    /** Draws the steps. For the lit windows alone, everything takes away the light behind it, so only windows that can be seen shine. */
    static final class Steps {  // Trains are drawn with it too.
        private final Canvas c;
        private final Typeface font;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();

        private final boolean lit;
        float tall = 9;      // Windows lower than that can be lit, and darker than this.
        int pale = 190;

        Steps(Canvas c, Typeface font, boolean lit) {
            this.c = c;
            this.font = font;
            this.lit = lit;
            if (lit) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        }

        /** About half of the windows, always the same ones. */
        private void lamp(int seed, float x, float y, float w, float h) {
            if (!lit) return;
            seed = (seed ^ seed >>> 16) * 0x85ebca6b;
            seed = (seed ^ seed >>> 13) * 0xc2b2ae35;
            if (((seed ^ seed >>> 16) & 1) == 0) return;
            p.setXfermode(null);
            box(x, y, w, h, 0xffffffff);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        }

        void draw(JSONArray steps, JSONArray own) throws JSONException {
            int saved = c.save();
            for (int i = 0; i < steps.length(); i++) {
                JSONArray s = steps.getJSONArray(i);
                switch (s.getString(0)) {
                    // The ship's own paint comes in two parts: what goes under the windows, a step "-", and what goes on top.
                    case "paint": case "own": if (own != null) draw(part(own, s.getString(0).equals("own")), null); break;
                    case "clip": c.save(); c.clipPath(path(s.getString(1))); break;
                    case "unclip": if (c.getSaveCount() > saved + 1) c.restore(); break;
                    case "p": fill(s.getString(1), color(s, 2)); break;
                    case "s":
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeCap(Paint.Cap.ROUND);
                        p.setStrokeJoin(Paint.Join.ROUND);
                        p.setStrokeWidth(num(s, 3));
                        p.setColor(color(s, 2));
                        c.drawPath(path(s.getString(1)), p);
                        p.setStyle(Paint.Style.FILL);
                        break;
                    case "g": case "h": {
                        boolean down = s.getString(0).equals("g");
                        float a = num(s, 4), b = num(s, 5);
                        p.setColor(0xff000000);
                        p.setShader(new LinearGradient(down ? 0 : a, down ? a : 0, down ? 0 : b, down ? b : 0, color(s, 2), color(s, 3), Shader.TileMode.CLAMP));
                        c.drawPath(path(s.getString(1)), p);
                        p.setShader(null);
                        break;
                    }
                    case "win": {
                        float to = num(s, 2), y = num(s, 3), step = Math.max(1, num(s, 4)), w = num(s, 5), h = num(s, 6), round = Math.min(w, h) * 0.25f;
                        p.setColor(color(s, 7));
                        for (float x = num(s, 1); x + w <= to + 0.01f; x += step) { r.set(x, y, x + w, y + h); c.drawRoundRect(r, round, round, p); }
                        // Also posts, rails, chairs and pale window frames are drawn this way: those are narrow or light.
                        if (lit && w >= 2.2f && h >= 1.8f && h < tall && light(color(s, 7)) < pale) for (float x = num(s, 1), from = x; x + w <= to + 0.01f; x += step) lamp(Math.round((x - from) / step) + (int) y * 97, x, y, w, h);
                        break;
                    }
                    case "bal": balconies(s); break;
                    case "boat": boat(num(s, 1), num(s, 2), num(s, 3), color(s, 4)); break;
                    case "t":
                        // As an outline from big letters: small ones are set on whole pixels, which spoils the spacing.
                        p.setTypeface(s.length() > 6 ? Typeface.create(Typeface.SERIF, Typeface.NORMAL) : font);
                        p.setTextSize(100);
                        p.setColor(color(s, 4));
                        p.getTextPath(s.getString(5), 0, s.getString(5).length(), 0, 0, path);
                        c.save();
                        c.translate(num(s, 1), num(s, 2));
                        c.scale(num(s, 3) / 100, num(s, 3) / 100);
                        c.drawPath(path, p);
                        c.restore();
                        break;
                    default:  // From a newer app's file.
                }
            }
            c.restoreToCount(saved);
        }

        private static JSONArray part(JSONArray own, boolean top) throws JSONException {
            JSONArray under = new JSONArray(), over = new JSONArray();
            boolean split = false;
            for (int i = 0; i < own.length(); i++) {
                if (own.getJSONArray(i).getString(0).equals("-")) split = true;
                else (split ? over : under).put(own.get(i));
            }
            if (!split) return top ? under : over;
            return top ? over : under;
        }

        private static float num(JSONArray s, int i) throws JSONException { return (float) s.getDouble(i); }
        private static int color(JSONArray s, int i) throws JSONException { return android.graphics.Color.parseColor(s.getString(i)); }

        private static int light(int color) { return ((color >> 16 & 255) * 3 + (color >> 8 & 255) * 6 + (color & 255)) / 10; }

        private Path path(String d) { path.rewind(); SvgPath.append(path, d); return path; }
        private void fill(String d, int color) { p.setColor(color); c.drawPath(path(d), p); }
        private void box(float x, float y, float w, float h, int color) { p.setColor(color); c.drawRect(x, y, x + w, y + h, p); }

        /** Rows of balconies: rooms behind them, some lit by the sun and some in shade, walls between, and rails of glass. */
        private void balconies(JSONArray s) throws JSONException {
            float from = num(s, 1), to = num(s, 2), y = num(s, 3), gap = num(s, 5), cell = Math.max(2, num(s, 6));
            int rows = Math.min(30, s.getInt(4)), wall = color(s, 7), room = color(s, 8), rail = color(s, 9) & 0xffffff | 0xb0000000;
            for (int row = 0; row < rows; row++) {
                float t = y + row * gap, x = from;
                box(from, t, to - from, gap, wall);
                box(from, t + gap * 0.16f, to - from, gap * 0.78f, room);
                for (int i = 0; x < to - 1; i++, x += cell) {
                    long v = (i * 7919L + row * 104729L + (int) from) % 11;
                    float w = Math.min(cell, to - x);
                    if (v < 3) box(x + 1, t + gap * 0.2f, w * 0.45f, gap * 0.4f, 0x50ffffff);
                    else if (v > 8) box(x + 1, t + gap * 0.2f, w - 1, gap * 0.7f, 0x38000000);
                    box(x, t + gap * 0.12f, 0.9f, gap * 0.84f, wall);
                }
                box(from, t + gap * 0.56f, to - from, gap * 0.38f, rail);
                if (lit) { x = from; for (int i = 0; x < to - 1; i++, x += cell) lamp(i + (int) t * 97, x + 1, t + gap * 0.2f, Math.min(cell, to - x) - 1.4f, gap * 0.38f); }
            }
        }

        /** A lifeboat: x is its middle, y its top. */
        private void boat(float x, float y, float w, int color) {
            float h = w * 0.3f, l = x - w / 2, e = x + w / 2;
            path.rewind();
            path.moveTo(l, y + h * 0.5f);
            path.quadTo(x - w * 0.47f, y, x - w * 0.3f, y);
            path.lineTo(x + w * 0.3f, y);
            path.quadTo(x + w * 0.47f, y, e, y + h * 0.5f);
            path.close();
            p.setColor(color);
            c.drawPath(path, p);
            path.rewind();
            path.moveTo(l, y + h * 0.46f);
            path.lineTo(e, y + h * 0.46f);
            path.quadTo(x + w * 0.46f, y + h, x + w * 0.3f, y + h);
            path.lineTo(x - w * 0.3f, y + h);
            path.quadTo(x - w * 0.46f, y + h, l, y + h * 0.46f);
            path.close();
            p.setColor(0xffeef0ee);
            c.drawPath(path, p);
            box(x - w * 0.34f, y + h * 0.18f, w * 0.68f, h * 0.2f, 0x90203040);
            box(x - w * 0.3f, y + h * 0.04f, w * 0.6f, h * 0.08f, 0x60ffffff);
            box(x - w * 0.42f, y + h * 0.8f, w * 0.84f, h * 0.2f, 0x30203040);
        }
    }

    /** Lines B, D and W of the app's own file, for a downloaded one that has none. */
    static List<List<String>> own(Context c) throws IOException {
        List<List<String>> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) out.add(new ArrayList<>());
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open("liveries.txt"), "UTF-8"), 65536)) {
            for (String l; (l = in.readLine()) != null; ) {
                if (l.startsWith("B")) out.get(0).add(l.substring(1, l.lastIndexOf('\t')));
                else if (l.startsWith("D")) out.get(1).add(l.substring(1));
                else if (l.startsWith("W")) out.get(2).add(l.substring(1).split("\t\\[", 2)[0]);
            }
        }
        return out;
    }
}
