package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.LruCache;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Side views of aircraft in their own paint where it is known, else their airline's or their maker's, and flight
 * numbers as passengers know them. Everything comes from assets/liveries.txt, which tools/make_liveries.py builds; shapes.py there explains the drawing steps.
 */
final class Livery {
    private static final String PLAIN = "PLAIN", GREY = "GREY", COAST_GUARD = "USCG";

    /** What a livery file says. */
    static final class Book {
        final Map<String, String> types = new HashMap<>(), shapes = new HashMap<>(), paints = new HashMap<>(), flies = new HashMap<>(), codes = new HashMap<>();
        final Set<String> askFor = new HashSet<>();
        final Set<String> light = new HashSet<>(), fleets = new HashSet<>();  // Shapes of private aircraft, and the airlines that fly those.
        final Map<String, String[]> tails = new HashMap<>();  // Tail number to its paint and what that is called.
        final List<String[]> makers = new ArrayList<>();  // Types, and their maker's paint.
        final List<String[]> names = new ArrayList<>();
        final List<String> military = new ArrayList<>();

        Book(InputStream from) throws IOException {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(from, "UTF-8"), 65536)) {
                for (String l; (l = in.readLine()) != null; ) if (l.length() > 2) line(l);
            }
        }

        private void line(String l) {
            String rest = l.substring(2);
            int cut = rest.indexOf(' ');
            String first = cut < 0 ? rest : rest.substring(0, cut), then = cut < 0 ? "" : rest.substring(cut + 1);
            switch (l.charAt(0)) {
                case 'T': for (String t : then.split(" ")) types.put(t, first); break;
                case 'C': { String[] v = then.split(" "); flies.put(first, v[0]); if (!v[1].equals("-")) codes.put(first, v[1]); break; }
                case 'L': askFor.add(first); break;
                case 'N': names.add(new String[] {then, first}); break;
                case 'M': military.add(rest); break;
                case 'P': java.util.Collections.addAll(light, rest.split(" ")); break;
                case 'F': java.util.Collections.addAll(fleets, rest.split(" ")); break;
                case 'R': { String[] v = then.split(" ", 2); tails.put(first, new String[] {v[0], v.length > 1 ? v[1] : ""}); break; }
                case 'H': makers.add(new String[] {then, first}); break;
                case 'S': shapes.put(first, then); break;
                case 'A': paints.put(first, then); break;
            }
        }
    }

    private volatile boolean closed;
    private volatile Book book;  // null until the file is read. Replaced on the main thread only.

    private final Context context;
    private final Typeface font;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService painter = Executors.newSingleThreadExecutor(), registry = Executors.newSingleThreadExecutor();
    private final LruCache<String, Bitmap> pictures = new LruCache<>(4);
    private final Set<String> painting = new HashSet<>();
    private final Map<String, String> brands = new HashMap<>();  // Tail number to the airline it is painted for; "" when not listed.
    private final Map<String, Long> askedAt = new HashMap<>();

    Livery(Context context, Typeface font, Runnable changed) {
        this.context = context;
        this.font = font;
        this.changed = changed;
        painter.execute(this::load);
    }

    void close() { closed = true; painter.shutdownNow(); registry.shutdownNow(); }

    private void load() {
        Book b = null;
        File newer = LiveryFile.newer(context);
        if (newer != null) {
            try {
                b = new Book(new FileInputStream(newer));
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "downloaded liveries dropped", e);
                LiveryFile.drop(context);
            }
        }
        try {
            if (b == null) b = new Book(context.getAssets().open("liveries.txt"));
        } catch (IOException | RuntimeException e) {
            Log.e("FlightFrame", "liveries", e);
            return;
        }
        use(b);
    }

    private void use(final Book b) {
        main.post(() -> { book = b; brands.clear(); askedAt.clear(); pictures.evictAll(); painting.clear(); changed.run(); });
    }

    /** Called every minute: looks for newer liveries now and then, while nobody is using the frame. */
    void tick(boolean idle) { if (book != null && idle) LiveryFile.tick(context, this); }

    /**
     * Tries out a downloaded file by drawing all of it, small, and uses it if that works. Throws when it doesn't.
     * Runs on the thread of the download.
     */
    void adopt(File file, LiveryFile.Keep keep) throws IOException, JSONException {
        final Book b = new Book(new FileInputStream(file)), old = book;
        whole(b.shapes.size(), old.shapes.size(), "shapes");
        whole(b.paints.size(), old.paints.size(), "paints");
        whole(b.types.size(), old.types.size(), "types");
        whole(b.tails.size(), old.tails.size(), "tails");
        whole(b.flies.size(), old.flies.size(), "airlines");
        whole(b.names.size(), old.names.size(), "names");
        for (String s : b.types.values()) there(b.shapes, s);
        for (String s : new String[] {PLAIN, GREY, COAST_GUARD}) there(b.paints, s);
        for (String s : b.flies.values()) if (!s.equals("?")) there(b.paints, s);
        for (String[] v : b.tails.values()) there(b.paints, v[0]);
        for (String[] v : b.names) there(b.paints, v[1]);
        for (String[] v : b.makers) { there(b.paints, v[1]); "".matches(v[0]); }
        there(b.shapes, "a320");
        JSONObject plain = new JSONObject(b.paints.get(PLAIN)), usual = new JSONObject(b.shapes.get("a320"));
        for (String s : b.shapes.values()) draw(new JSONObject(s), plain, "", 40).recycle();
        for (String s : b.paints.values()) draw(usual, new JSONObject(s), "N1", 40).recycle();
        keep.run();
        use(b);
    }

    /** A file that lost much of what the frame already has was cut short or built wrong. */
    private static void whole(int now, int before, String what) throws IOException { if (now * 10L < before * 8L) throw new IOException("only " + now + " " + what); }
    private static void there(Map<String, String> in, String name) throws IOException { if (!in.containsKey(name)) throw new IOException("no " + name); }

    // ------------------------------------------------------------ who it flies for

    private static String prefix(Plane p) { return Route.airline(p.callsign) ? p.callsign.substring(0, 3) : ""; }

    /** The airline a registered owner's name stands for, or "". */
    private String named(String owner) {
        String o = owner.toLowerCase(Locale.US).trim();
        if (o.isEmpty()) return "";
        if (o.contains("coast guard")) return COAST_GUARD;
        for (String m : book.military) if (o.contains(m)) return GREY;
        for (String[] n : book.names) {
            if (n[0].startsWith("=") ? o.equals(n[0].substring(1)) : o.startsWith(n[0]) && (o.length() == n[0].length() || !Character.isLetter(o.charAt(n[0].length())) || n[0].endsWith(" air"))) return n[1];
        }
        return "";
    }

    /** The airline this tail is painted for, from the registry. null while that isn't known yet. */
    private String brand(final String reg) {
        String have = brands.get(reg);
        if (have != null) return have;
        Long asked = askedAt.get(reg);
        long now = SystemClock.elapsedRealtime();
        if (asked != null && now - asked < 60000) return null;
        askedAt.put(reg, now);
        if (closed) return null;
        final Book then = book;
        registry.execute(() -> {
            String found = null;
            try {
                found = named(new JSONObject(Net.text("https://api.adsbdb.com/v0/aircraft/" + URLEncoder.encode(reg, "UTF-8")))
                        .getJSONObject("response").getJSONObject("aircraft").optString("registered_owner"));
            } catch (Net.HttpError e) {
                if (e.code == 404) found = "";
            } catch (IOException | JSONException | RuntimeException e) {
                Log.i("FlightFrame", "registry " + reg + ": " + e);
            }
            final String done = found;
            main.post(() -> { if (done != null && book == then) { brands.put(reg, done); changed.run(); } });  // Newer liveries may not have that airline.
        });
        return null;
    }

    /** The flight number on the ticket, such as DL557; "" for private flights and when it isn't certain. */
    String flight(Plane p) {
        String from = prefix(p);
        if (book == null || from.isEmpty()) return "";
        String digits = p.callsign.substring(3), code = book.codes.get(from);
        if (!digits.matches("[0-9]{1,4}")) return "";  // Letters mean the callsign was made up to be easier to hear.
        digits = digits.replaceFirst("^0+(?=.)", "");
        if ("?".equals(book.flies.get(from))) {  // Regional airlines sell their flights under the big airline's number.
            String b = p.reg.isEmpty() ? "" : brand(p.reg);
            if (b == null) return "";
            if (book.codes.containsKey(b)) code = book.codes.get(b);
        }
        return code == null ? "" : code + digits;
    }

    /** What this aircraft's own paint is called, such as Retrojet; "" for ordinary paint. */
    String special(Plane p) {
        String[] own = book != null ? book.tails.get(p.reg) : null;
        return own == null ? "" : own[1];
    }

    /** The maker's own colors, for when nothing better is known. */
    private String maker(Plane p) {
        for (String[] m : book.makers) if (p.type.matches(m[0])) return m[1];
        return PLAIN;
    }

    /** Which paint; null while waiting for the registry. */
    private String paint(Plane p, String shape) {
        String[] own = book.tails.get(p.reg);
        if (own != null) return own[0];
        boolean small = book.light.contains(shape);
        String from = prefix(p), airline = small && !book.fleets.contains(from) ? null : book.flies.get(from);
        if (airline != null) {
            boolean several = airline.equals("?");
            if (!several && !book.askFor.contains(from)) return airline;
            String b = p.reg.isEmpty() ? "" : brand(p.reg);
            if (b == null && SystemClock.elapsedRealtime() - askedAt.get(p.reg) < 9000) return null;
            if (b != null && !b.isEmpty()) return b;
            if (!several) return airline;
        }
        String owner = named(p.owner);
        if (owner.equals(COAST_GUARD)) return shape.equals("c130") ? COAST_GUARD : PLAIN;
        if (owner.equals(GREY)) return GREY;
        boolean forces = shape.matches("c17|c130|fighter|f15|f18|t38|er2") || p.type.matches("K35.|[CR]135|E3[CT]F|E6|P8");
        if (forces && p.owner.isEmpty()) return GREY;
        return owner.isEmpty() || small && !book.fleets.contains(owner) ? maker(p) : owner;
    }

    /** The side view, this many pixels wide. null when there is none, or not yet. */
    Bitmap picture(Plane p, final int wide) {
        if (book == null) return null;
        final String kind = book.types.get(p.type), paint = kind == null ? null : paint(p, kind);
        if (paint == null) return null;
        final String look = book.paints.get(paint);
        if (look == null) return null;
        final String shape = look.contains("\"cargo\":1") && book.shapes.containsKey(kind + "f") ? kind + "f" : kind;  // 747 freighters have a short upper deck.
        final String number = look.contains("\"reg\"") ? p.reg : "";
        final String key = shape + " " + paint + " " + wide + " " + number;
        Bitmap have = pictures.get(key);
        if (have != null || closed || !painting.add(key)) return have;
        final String form = book.shapes.get(shape);
        final Book from = book;
        painter.execute(() -> {
            Bitmap b = null;
            try {
                b = draw(new JSONObject(form), new JSONObject(look), number, wide);
            } catch (JSONException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "livery " + key, e);
            }
            final Bitmap done = b;
            main.post(() -> {
                if (done == null || book != from) return;  // Stays marked, so it isn't tried over and over.
                painting.remove(key);
                pictures.put(key, done);
                changed.run();
            });
        });
        return null;
    }

    // ------------------------------------------------------------ painting

    private static final float[] ROUND_AT = {0, .16f, .34f, .55f, 1}, LONG_AT = {0, .5f, 1}, ENGINE_AT = {0, .22f, .5f, 1};
    private static final int[] ROUND = {0x1affffff, 0x61ffffff, 0x00ffffff, 0x080a1626, 0x7a0a1626}, LONG = {0x33ffffff, 0x00ffffff, 0x2e000000}, ENGINE = {0x1fffffff, 0x6bffffff, 0x00ffffff, 0x80050b14};

    private Bitmap draw(JSONObject shape, JSONObject paint, String number, int wide) throws JSONException {
        // Clipping leaves jagged edges, so it is drawn four times as large and shrunk.
        float k = wide * 4 / 1000f;
        Bitmap b = Bitmap.createBitmap(wide * 4, Math.round(shape.getInt("h") * k / 4) * 4, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(k, k);
        new Painter(c, shape, paint, number).run();
        for (int i = 0; i < 2; i++) {
            Bitmap half = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true);
            b.recycle();
            b = half;
        }
        return b;
    }

    private final class Painter {
        private final Canvas c;
        private final JSONObject shape, livery, name;
        private final String number;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float textX, textY, textSize, textEnd;
        private boolean big;

        Painter(Canvas c, JSONObject shape, JSONObject livery, String number) throws JSONException {
            this.c = c;
            this.number = number;
            this.shape = shape;
            this.livery = livery;
            name = livery.optJSONObject("text");
            if (name == null) return;
            JSONArray t = shape.getJSONArray("t");
            float d = num(t, 2), sp = (float) name.optDouble("sp", 0);
            big = name.optInt("big") == 1;
            text.setTypeface(font);
            text.setLetterSpacing(sp);
            text.setTextSize(100);
            float per = text.measureText(name.getString("s")) / 100;
            textX = num(t, 0) + (float) name.optDouble("x", 0) * d;
            textSize = Math.min(d * (float) name.optDouble("size", big ? .56 : .27), (big ? num(t, 3) - textX + d * .6f : 330) / per);
            textY = num(t, 1) + (big ? d * .38f + textSize * .36f : d * .27f);
            textEnd = textX + per * textSize;
            text.setTextSize(textSize);
            text.setStyle(Paint.Style.FILL_AND_STROKE);
            text.setStrokeWidth(textSize * .035f);
            if (name.optInt("i") == 1) text.setTextSkewX(-.25f);
        }

        private float num(JSONArray a, int i) throws JSONException { return (float) a.getDouble(i); }

        private Path path(String d) { Path q = new Path(); SvgPath.append(q, d); return q; }

        /** #rrggbb, or #aarrggbb. */
        private int color(String s) { return (int) Long.parseLong(s.substring(1), 16) | (s.length() == 7 ? 0xff000000 : 0); }

        private void fill(Path q, int color) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawPath(q, p); }

        private void shade(Path q, Shader s) { p.setStyle(Paint.Style.FILL); p.setColor(0xff000000); p.setShader(s); c.drawPath(q, p); p.setShader(null); }

        private void line(Path q, int color, float wide) { p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(wide); c.drawPath(q, p); }

        private Matrix frame(String f) throws JSONException {
            JSONArray a = shape.getJSONArray(f);
            Matrix m = new Matrix();
            if (f.equals("f")) {
                m.setPolyToPoly(new float[] {0, 0, 1, 0, 0, 1}, 0, new float[] {num(a, 0), num(a, 1), num(a, 2), num(a, 3), num(a, 4), num(a, 5)}, 0, 3);
            } else {
                float x = num(a, 2), y = f.equals("b") ? num(a, 3) : x;
                m.setScale(x, y);
                m.postTranslate(num(a, 0), num(a, 1));
            }
            return m;
        }

        /** Lettering in the paint: frame, "=words", color, size, x of the middle, y of the feet, boldness, slant, turn in radians. */
        private void words(JSONArray o, Matrix m) throws JSONException {
            Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
            t.setTypeface(font);
            t.setTextSize(100);
            String s = o.getString(1).substring(1);
            float size = num(o, 3), sin = (float) Math.sin(num(o, 8)), cos = (float) Math.cos(num(o, 8));
            Path q = new Path();
            t.getTextPath(s, 0, s.length(), -t.measureText(s) / 2, 0, q);
            Matrix place = new Matrix();
            place.setSkew(-num(o, 7), 0);
            place.postScale(size / 100, size / 100);
            place.postConcat(turned(sin, cos));
            place.postTranslate(num(o, 4), num(o, 5));
            place.postConcat(m);
            q.transform(place);
            fill(q, color(o.getString(2)));
            if (num(o, 6) > 0) line(q, color(o.getString(2)), m.mapRadius(size * num(o, 6)));
        }

        private Matrix turned(float sin, float cos) { Matrix m = new Matrix(); m.setSinCos(sin, cos); return m; }

        private void livery(String part) throws JSONException {
            JSONArray all = livery.getJSONArray(part);
            for (int i = 0; i < all.length(); i++) {
                JSONArray o = all.getJSONArray(i);
                Matrix m = frame(o.getString(0));
                if (o.getString(1).startsWith("=")) { words(o, m); continue; }
                Path q = path(o.getString(1));
                q.transform(m);
                String[] col = o.getString(2).split(">");
                if (col.length == 2) {
                    LinearGradient g = new LinearGradient(0, 0, 0, 1, color(col[0]), color(col[1]), Shader.TileMode.CLAMP);
                    g.setLocalMatrix(m);
                    shade(q, g);
                } else if (o.length() > 3) line(q, color(col[0]), m.mapRadius(num(o, 3)));
                else fill(q, color(col[0]));
            }
        }

        void run() throws JSONException {
            int base = color(livery.optString("base", "#f7f9fb"));
            JSONArray steps = shape.getJSONArray("steps");
            for (int i = 0; i < steps.length(); i++) {
                JSONArray s = steps.getJSONArray(i);
                switch (s.getString(0)) {
                    case "fin": case "body": {
                        boolean fin = s.getString(0).equals("fin");
                        Path q = path(shape.getString(fin ? "fin" : "body"));
                        c.save();
                        c.clipPath(q);
                        fill(q, base);
                        livery(fin ? "fin" : "body");
                        JSONArray f = shape.getJSONArray(fin ? "f" : "b");
                        shade(q, fin ? new LinearGradient(num(f, 0), 0, num(f, 4) + (num(f, 2) - num(f, 0)) * .7f, 0, LONG, LONG_AT, Shader.TileMode.CLAMP)
                                : new LinearGradient(0, num(f, 1), 0, num(f, 1) + num(f, 3), ROUND, ROUND_AT, Shader.TileMode.CLAMP));
                        c.restore();
                        break;
                    }
                    case "eng": {
                        Path q = path(s.getString(1));
                        float x0 = num(s, 2), y0 = num(s, 3), x1 = num(s, 4), y1 = num(s, 5), wide = x1 - x0;
                        c.save();
                        c.clipPath(q);
                        fill(q, color(livery.getString("eng")));
                        shade(q, new LinearGradient(0, y0, 0, y1, ENGINE, ENGINE_AT, Shader.TileMode.CLAMP));
                        p.setStyle(Paint.Style.FILL);
                        if (s.length() < 7) {  // A jet's, not a propeller's: intake ring and nozzle.
                            p.setColor(0xffe3e8ee);
                            c.drawRect(x0, y0, x0 + wide * .085f, y1, p);
                            p.setColor(0xff5c6570);
                            c.drawRect(x0 + wide * .78f, y0, x1 + wide * .1f, y1, p);
                        }
                        c.restore();
                        break;
                    }
                    case "wl": {
                        Path q = path(s.getString(1));
                        fill(q, color(livery.getString("wl")));
                        if (!livery.has("tip")) break;
                        c.save();
                        c.clipPath(q);
                        livery("tip");
                        c.restore();
                        break;
                    }
                    case "p": fill(path(s.getString(1)), color(s.getString(2))); break;
                    case "s": line(path(s.getString(1)), color(s.getString(2)), num(s, 3)); break;
                    case "g": shade(path(s.getString(1)), new LinearGradient(0, num(s, 4), 0, num(s, 5), color(s.getString(2)), color(s.getString(3)), Shader.TileMode.CLAMP)); break;
                    case "win": windows(s); break;
                    case "text": if (name != null) lettering(); break;
                    case "reg": if (!number.isEmpty() && livery.has("reg")) tailNumber(livery.getJSONArray("reg")); break;
                }
            }
        }

        private void windows(JSONArray s) throws JSONException {
            if (livery.optInt("cargo") == 1) return;
            float y = num(s, 3), step = num(s, 4), wide = num(s, 5), tall = num(s, 6);
            boolean behind = big && textY - textSize * .8f < y + tall && y < textY;  // None behind the airline's name: it would be hard to read.
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(color(livery.optString("win", "#263442")));
            for (float x = num(s, 1); x < num(s, 2); x += step) {
                if (behind && x > textX - step && x < textEnd + step * .3f) continue;
                c.drawRoundRect(new RectF(x, y, x + wide, y + tall), wide * .45f, wide * .45f, p);
            }
        }

        /** On the body or tail boom, or on the fin when the livery says so. */
        private void tailNumber(JSONArray reg) throws JSONException {
            boolean fin = reg.getString(1).equals("fin"), own = fin && shape.has("nf");
            JSONArray a = shape.getJSONArray(own ? "nf" : fin ? "c" : "n");
            float x = num(a, 0), y = num(a, 1), size = num(a, 2);
            if (fin && !own) { y += size * .12f; size *= .2f; }
            Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
            t.setTypeface(font);
            t.setTextSize(size);
            t.setLetterSpacing(.05f);
            t.setTextAlign(Paint.Align.CENTER);
            t.setStyle(Paint.Style.FILL_AND_STROKE);
            t.setStrokeJoin(Paint.Join.ROUND);
            if (own) t.setTextSkewX(-num(a, 3));
            for (int i = reg.length() > 2 ? 2 : 0; i >= 0; i -= 2) {  // First a rim in the color around it, to keep stripes off the letters.
                t.setColor(color(reg.getString(i)));
                t.setStrokeWidth(size * (i > 0 ? .3f : .05f));
                c.drawText(number, x, y + size * .36f, t);
            }
        }

        private void lettering() throws JSONException {
            JSONArray parts = name.optJSONArray("parts");
            if (parts == null) { text.setColor(color(name.getString("c"))); c.drawText(name.getString("s"), textX, textY, text); return; }
            float x = textX;
            for (int i = 0; i < parts.length(); i++) {
                String s = parts.getJSONArray(i).getString(0);
                text.setColor(color(parts.getJSONArray(i).getString(1)));
                c.drawText(s, x, textY, text);
                x += text.measureText(s);
            }
        }
    }
}
