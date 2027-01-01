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

        Map<String, Above.Form> above = new HashMap<>();  // Types as they look from above.
        Map<String, String> gears = new HashMap<>();  // Landing gear and lights of the side views, by shape.

        /** The aircraft from above in the app's own file, for one that has none. */
        static Map<String, Above.Form> ownAbove(Context c) throws IOException {
            Map<String, Above.Form> out = new HashMap<>();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open("liveries.txt"), "UTF-8"))) {
                in.readLine();
                for (String l; (l = in.readLine()) != null && l.startsWith("O "); ) Above.read(l.substring(2), out);
            }
            return out;
        }

        /** The landing gear and lights in the app's own file, likewise. */
        static Map<String, String> ownGears(Context c) throws IOException {
            Map<String, String> out = new HashMap<>();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open("liveries.txt"), "UTF-8"))) {
                for (String l; (l = in.readLine()) != null; ) if (l.startsWith("G ")) { int cut = l.indexOf(' ', 2); out.put(l.substring(2, cut), l.substring(cut + 1)); }
            }
            return out;
        }

        /** Whether an airline sells its flights under these two characters. */
        boolean codeKnown(String code) { return codes.containsValue(code); }

        /** The code and name of the airline somebody means by "Delta", "DL" or "DAL", or null. */
        String[] airlineCalled(String said) {
            if (codes.containsKey(said)) return new String[] {codes.get(said), airlineName(codes.get(said))};
            String s = said.toLowerCase(Locale.US);
            if (s.length() < 3) return null;
            for (String end : new String[] {"", " air", " airlines", " air lines", " airways", null}) {
                for (String[] n : names) {
                    String name = n[0].startsWith("=") ? n[0].substring(1) : n[0], code = codes.get(n[1]);
                    if (code != null && (end == null ? name.startsWith(s) || s.startsWith(name) : name.equals(s + end))) return new String[] {code, airlineName(code)};
                }
            }
            return null;
        }

        /** "Delta Air Lines", or "" when the book has no good name. */
        String airlineName(String code) {
            switch (code) {  // The file can't tell what these are really called.
                case "AA": return "American Airlines";
                case "DL": return "Delta Air Lines";
                case "UA": return "United Airlines";
                case "WN": return "Southwest Airlines";
                case "AC": return "Air Canada";
                case "KL": return "KLM";
                case "NH": return "ANA";
                case "SK": return "SAS";
                case "TP": return "TAP Air Portugal";
            }
            String best = "";
            java.util.Set<String> all = new java.util.HashSet<>();
            for (String[] n : names) if (code.equals(codes.get(n[1]))) all.add(n[0]);
            for (String[] n : names) {
                if (!code.equals(codes.get(n[1])) || !n[1].equals(flies.get(n[1])) || n[0].matches(".*( express|eagle|connection|cargo)")) continue;
                // "Jetblue air lines", "airlines", "airline" and "airways": with all four there they are made up, to find it by, and it is just Jetblue.
                String plain = n[0].replaceFirst(" (air ?lines?|airways)$", "");
                if (!plain.equals(n[0]) && all.contains(plain + " air lines") && all.contains(plain + " airlines") && all.contains(plain + " airline") && all.contains(plain + " airways")) { best = plain; break; }
                if (n[0].endsWith(" air lines") && all.contains(n[0].replaceFirst("lines$", "co"))) { best = n[0].replaceFirst(" lines$", ""); break; }  // Likewise Korean Air.
                String name = n[0].replaceFirst("^=", "").replaceFirst(" air$", "");
                if (best.isEmpty() || name.matches(".*(air ?lines|airways)") && !best.matches(".*(air ?lines|airways)")) best = name;
            }
            char[] c = best.toCharArray();
            for (int i = 0; i < c.length; i++) if (i == 0 || c[i - 1] == ' ') c[i] = Character.toUpperCase(c[i]);
            return new String(c);
        }

        /** The airlines, by what they call themselves on the radio, that only fly this code's flights. The airline itself first. */
        List<String> callers(String code) {
            List<String> out = new ArrayList<>();
            for (Map.Entry<String, String> e : codes.entrySet()) if (e.getValue().equals(code) && !"?".equals(flies.get(e.getKey()))) out.add(e.getKey().equals(flies.get(e.getKey())) ? 0 : out.size(), e.getKey());
            return out;
        }

        /** Those that fly for several, this one among them. */
        List<String> sharers(String code) {
            List<String> out = new ArrayList<>();
            if (code.matches("AA|DL|UA|AS")) for (Map.Entry<String, String> e : flies.entrySet()) if (e.getValue().equals("?")) out.add(e.getKey());
            return out;
        }

        List<String> rockets = new ArrayList<>(), pieces = new ArrayList<>(), crafts = new ArrayList<>(), tables = new ArrayList<>();  // For Rocket, Craft and Tables.
        final Map<Character, Integer> trains = new HashMap<>();  // How many lines there are of each kind for trains, as U for what passes behind aircraft, and as m for subway cars.
        static int had(Map<Character, Integer> of, char kind) { Integer n = of.get(kind); return n == null ? 0 : n; }
        int shores;  // How many ports have something standing there.
        List<String> ships = new ArrayList<>(), ports = new ArrayList<>(), hulls = new ArrayList<>();  // For Ship.

        // How many of each there were. Those they are for keep what they need of them, so a book in use has only the numbers.
        private int rocketsHad, craftsHad, hullsHad;
        private Map<String, Integer> tablesHad;

        /** Before it comes into use. Any thread. */
        private void count() {
            rocketsHad = rockets.size(); craftsHad = crafts.size(); hullsHad = hulls.size();
            tablesHad = Tables.count(tables);
        }

        private void handOut() {
            Rocket.take(rockets, pieces);
            Craft.take(crafts);
            Tables.take(tables);
            Ship.take(ships, ports, hulls);
            rockets = pieces = crafts = tables = ships = ports = hulls = java.util.Collections.emptyList();
        }

        Book(InputStream from) throws IOException {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(from, "UTF-8"), 65536)) {
                for (String l; (l = in.readLine()) != null; ) if (l.length() > 2) line(l);
            }
        }

        private void line(String l) {
            if (l.charAt(0) == 'W') { hulls.add(l.substring(1, Math.min(l.length(), 60)).split("\t\\[")[0]); return; }  // ShipArt reads the rest when it needs it.
            if (l.charAt(0) == 'B') { ships.add(l.substring(1, l.lastIndexOf('\t'))); return; }
            if (l.charAt(0) == 'D') { ports.add(l.substring(1)); return; }
            if (l.charAt(0) >= 'X' && l.charAt(0) <= 'Z' || l.charAt(0) == 'U' || l.charAt(0) == 'm') { trains.put(l.charAt(0), had(trains, l.charAt(0)) + 1); return; }  // Rails reads them when trains are switched on, Scenery those with U, and Metro those with m.
            if (l.charAt(0) == 'I') { shores++; return; }  // The shore of a port. For ShipArt too.
            String rest = l.substring(2);
            int cut = rest.indexOf(' ');
            String first = cut < 0 ? rest : rest.substring(0, cut), then = cut < 0 ? "" : rest.substring(cut + 1);
            switch (l.charAt(0)) {
                case 'O': Above.read(rest, above); break;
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
                case 'G': gears.put(first, then); break;
                case 'K': rockets.add(rest); break;
                case 'J': pieces.add(rest); break;
                case 'E': crafts.add(rest); break;
                case 'Q': tables.add(rest); break;
                case 'A': paints.put(first, then); break;
            }
        }
    }

    /** Where a side view's lights are, when they flash, and what turns on it. tools/liveries/gear.py explains it. In the shape's units, and milliseconds. */
    static final class Gear {
        final float[] tip, tail, red, land, taxi;
        final int[] beacon, strobe;
        final float[][] props, rotors, tails;  // Empty when there are none.
        final Set<Integer> still = new HashSet<>();  // Steps of the drawing that show these standing still.

        Gear(JSONObject o) throws JSONException {
            JSONObject l = o.getJSONObject("lamps"), f = o.getJSONObject("flash");
            tip = spots(l, "tip"); tail = spots(l, "tail"); red = spots(l, "beacon"); land = spots(l, "land"); taxi = spots(l, "taxi");
            beacon = times(f, "beacon"); strobe = times(f, "strobe");
            JSONObject s = o.optJSONObject("spin");
            props = blades(s, "props", 5); rotors = blades(s, "rotors", 7); tails = blades(s, "tails", 5);
            JSONArray n = s == null ? null : s.optJSONArray("still");
            for (int i = 0; n != null && i < n.length(); i++) still.add(n.getInt(i));
        }

        private static float[] spots(JSONObject from, String name) throws JSONException {
            JSONArray a = from.getJSONArray(name);
            float[] out = new float[a.length()];
            for (int i = 0; i < out.length; i++) out[i] = (float) a.getDouble(i);
            if (out.length < 2) throw new JSONException(name);
            return out;
        }

        /** The last number of each is how many blades it has. */
        private static float[][] blades(JSONObject from, String name, int numbers) throws JSONException {
            JSONArray a = from == null ? null : from.optJSONArray(name);
            if (a == null) return new float[0][];
            float[][] out = new float[a.length()][numbers];
            if (out.length > 4) throw new JSONException(name);
            for (int i = 0; i < out.length; i++) {
                for (int k = 0; k < numbers; k++) out[i][k] = (float) a.getJSONArray(i).getDouble(k);
                float n = out[i][numbers - 1];
                if (!(n >= 2 && n <= 12)) throw new JSONException(name);
            }
            return out;
        }

        boolean turns() { return props.length + rotors.length + tails.length > 0; }

        private static int[] times(JSONObject from, String name) throws JSONException {
            JSONArray a = from.getJSONArray(name);
            int[] out = new int[a.length()];
            for (int i = 0; i < out.length; i++) out[i] = a.getInt(i);
            // Nothing may flash faster than real lights do, nor keep the frame busy.
            if (out.length < 2 || out.length > 4 || out[0] < 800 || out[0] > 10000) throw new JSONException(name);
            for (int i = 1; i < out.length; i++) if (out[i] < 0 || out[i] >= out[0]) throw new JSONException(name);
            return out;
        }
    }

    /** A finished side view. */
    static final class Side {
        final Bitmap picture;
        final Gear gear;  // null when nothing is known about its lights.
        final String of;  // The same with the wheels up and down.
        final boolean running;  // Its propellers and rotors are left out, to be drawn turning.
        Side(Bitmap picture, Gear gear, String of, boolean running) { this.picture = picture; this.gear = gear; this.of = of; this.running = running; }
    }

    private volatile boolean closed;
    private volatile Book book;  // null until the file is read. Replaced on the main thread only.

    private final Context context;
    private final Typeface font;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService painter = Executors.newSingleThreadExecutor(Easel.beside("painting")), registry = Executors.newSingleThreadExecutor(Easel.beside("painting"));
    private final LruCache<String, Side> pictures = new LruCache<>(4), small = new LruCache<>(24);  // small: for lists.
    private Side last;
    private final Set<String> painting = new HashSet<>();
    private final Map<String, String> brands = new HashMap<>();  // Tail number to the airline it is painted for; "" when not listed.
    private final Map<String, Long> askedAt = new HashMap<>();
    private final Map<String, String> houses = new HashMap<>();  // Type to its maker's paint.
    private final Map<String, Above.Coat> coats = new HashMap<>();
    Runnable colored = () -> { };  // Called when aircraft on the map may look different.
    int era;  // Goes up when another livery file comes into use.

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
            if (b.above.isEmpty()) b.above = Book.ownAbove(context);  // Published before there were any.
            if (b.gears.isEmpty()) b.gears = Book.ownGears(context);
            ownShips(b);
        } catch (IOException | RuntimeException e) {
            Log.e("FlightFrame", "liveries", e);
            return;
        }
        use(b);
    }

    private void ownShips(Book b) throws IOException {
        if (!b.ships.isEmpty() && !b.ports.isEmpty() && !b.hulls.isEmpty()) return;
        List<List<String>> own = ShipArt.own(context);
        b.ships = own.get(0);
        b.ports = own.get(1);
        b.hulls = own.get(2);
    }

    private void use(final Book b) {
        b.count();
        main.post(() -> { book = b; b.handOut(); brands.clear(); askedAt.clear(); pictures.evictAll(); small.evictAll(); last = null; painting.clear(); coats.clear(); houses.clear(); era++; changed.run(); colored.run(); });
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
        if (b.above.isEmpty()) b.above = Book.ownAbove(context); else whole(b.above.size(), old.above.size(), "types from above");
        if (b.gears.isEmpty()) b.gears = Book.ownGears(context); else whole(b.gears.size(), old.gears.size(), "landing gears");
        JSONObject plain = new JSONObject(b.paints.get(PLAIN)), usual = new JSONObject(b.shapes.get("a320"));
        for (String s : b.shapes.values()) draw(new JSONObject(s), null, plain, "", 40).recycle();
        for (Map.Entry<String, String> e : b.gears.entrySet()) {
            if (!b.shapes.containsKey(e.getKey())) continue;
            JSONObject g = new JSONObject(e.getValue());
            new Gear(g);
            draw(new JSONObject(b.shapes.get(e.getKey())), g, plain, "", 40).recycle();
        }
        for (String s : b.paints.values()) draw(usual, null, new JSONObject(s), "N1", 40).recycle();
        for (Above.Form f : new HashSet<>(b.above.values())) Above.body(f, 28, Above.PLAIN, true).recycle();
        for (Map.Entry<String, String> e : b.paints.entrySet()) seen(new JSONObject(b.shapes.get("a320")), new JSONObject(e.getValue()), e.getKey());
        whole(b.rockets.size(), old.rocketsHad, "rockets");
        whole(b.crafts.size(), old.craftsHad, "spacecraft");
        whole(b.shores, old.shores, "shores");
        for (Map.Entry<Character, Integer> e : old.trains.entrySet()) if (e.getKey() != 'm') whole(Book.had(b.trains, e.getKey()), e.getValue(), "lines " + e.getKey());
        if (Book.had(b.trains, 'm') > 0) {  // Without any, those of the app itself stay: it was made before there were some.
            whole(Book.had(b.trains, 'm'), Book.had(old.trains, 'm'), "lines of subway cars");
            try (FileInputStream in = new FileInputStream(file)) { Metro.check(in, font); }
        }
        Map<String, Integer> lists = Tables.count(b.tables);  // How many ships have calls goes with the season.
        for (Map.Entry<String, Integer> e : old.tablesHad.entrySet()) if (!e.getKey().equals("calls") && !e.getKey().equals("plan")) whole(lists.containsKey(e.getKey()) ? lists.get(e.getKey()) : 0, e.getValue(), e.getKey() + " lines");
        whole(b.hulls.size(), old.hullsHad, "ship classes");
        whole(Ship.readShips(b.ships).size(), Ship.fleet, "ships");
        whole(Ship.readPorts(b.ports).size(), Ship.harbors, "ports");
        if (b.ships.isEmpty() || b.ports.isEmpty() || b.hulls.isEmpty()) ownShips(b); else ShipArt.check(new FileInputStream(file), font);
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

    // ------------------------------------------------------------ flight numbers that somebody looks up. From any thread.

    /** What is known about airlines, or null while that is being read. */
    Book book() { return book; }

    /** The code this tail's flights are sold under, from the registry; "" when that doesn't say. Waits for the answer. */
    String soldAs(String reg) {
        Book b = book;
        String airline = b == null || reg.isEmpty() ? null : lookUp(reg);
        String code = airline == null ? null : b.codes.get(airline);
        return code == null ? "" : code;
    }

    /** 1 when this aircraft flies for the airline with this code, 0 when that can't be told, -1 when it doesn't or while it isn't known yet. */
    int flies(Plane p, String code) {
        String from = prefix(p);
        if (book == null || from.isEmpty()) return -1;
        if (!"?".equals(book.flies.get(from))) return book.codes.containsKey(from) ? code.equals(book.codes.get(from)) ? 1 : -1 : 0;
        String b = p.reg.isEmpty() ? "" : brand(p.reg, true);
        if (b == null) return -1;
        String sold = book.codes.get(b);
        return sold == null ? 0 : sold.equals(code) ? 1 : -1;
    }

    /** From the registry: an airline, "" for none, or null when it couldn't be asked. */
    private String lookUp(String reg) {
        try {
            return named(new JSONObject(Net.text("https://api.adsbdb.com/v0/aircraft/" + URLEncoder.encode(reg, "UTF-8")))
                    .getJSONObject("response").getJSONObject("aircraft").optString("registered_owner"));
        } catch (Net.HttpError e) {
            if (e.code == 404) return "";
        } catch (IOException | JSONException | RuntimeException e) {
            Log.i("FlightFrame", "registry " + reg + ": " + e);
        }
        return null;
    }

    /** The airline this tail is painted for, from the registry. null while that isn't known yet. */
    private String brand(final String reg, boolean ask) {
        String have = brands.get(reg);
        if (have != null || !ask) return have;
        Long asked = askedAt.get(reg);
        long now = SystemClock.elapsedRealtime();
        if (asked != null && now - asked < 60000) return null;
        askedAt.put(reg, now);
        if (closed) return null;
        final Book then = book;
        registry.execute(() -> {
            final String done = lookUp(reg);
            main.post(() -> { if (done != null && book == then) { brands.put(reg, done); changed.run(); colored.run(); } });  // Newer liveries may not have that airline.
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
            String b = p.reg.isEmpty() ? "" : brand(p.reg, true);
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

    /** The name of the paint that is known for this very aircraft, or "". */
    String paintOf(Plane p) {
        String[] own = book != null ? book.tails.get(p.reg) : null;
        return own == null ? "" : own[0];
    }

    /** The name of the airline that its flight number stands for, or "". */
    String airline(Plane p) {
        String code = book == null ? null : book.codes.get(prefix(p));
        return code == null ? "" : book.airlineName(code);
    }

    /** The maker's own colors, for when nothing better is known. */
    private String maker(Plane p) {
        String known = houses.get(p.type);
        if (known != null) return known;
        known = PLAIN;
        for (String[] m : book.makers) if (p.type.matches(m[0])) { known = m[1]; break; }
        houses.put(p.type, known);
        return known;
    }

    /** Which paint; null while waiting for the registry. Without asking it, the best that is known now: in the end the generic paint for the type. */
    private String paint(Plane p, String shape, boolean ask) {
        String[] own = book.tails.get(p.reg);
        if (own != null) return own[0];
        boolean small = book.light.contains(shape);
        String from = prefix(p), airline = small && !book.fleets.contains(from) ? null : book.flies.get(from);
        if (airline != null) {
            boolean several = airline.equals("?");
            if (!several && !book.askFor.contains(from)) return airline;
            String b = p.reg.isEmpty() ? "" : brand(p.reg, ask);
            if (ask && b == null && SystemClock.elapsedRealtime() - askedAt.get(p.reg) < 9000) return null;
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

    /** The side view, this many pixels wide, with the wheels up or down and the engines running or not. null when there is none, or not yet. */
    Side picture(Plane p, boolean down, boolean on, final int wide) { return picture(p, down, on, wide, pictures); }

    /** A small one for a list, or null when there is none, or not yet. Nobody is asked about its paint. */
    Bitmap small(Plane p, int wide) {
        Side s = picture(p, false, false, wide, small);
        return s == null ? null : s.picture;
    }

    private Side picture(Plane p, boolean down, boolean on, final int wide, final LruCache<String, Side> pictures) {
        if (book == null) return null;
        final String kind = book.types.get(p.type), paint = kind == null ? null : paint(p, kind, pictures != small);
        if (paint == null) return null;
        final String look = book.paints.get(paint);
        if (look == null) return null;
        final String shape = look.contains("\"cargo\":1") && book.shapes.containsKey(kind + "f") ? kind + "f" : kind;  // 747 freighters have a short upper deck.
        final String number = look.contains("\"reg\"") ? p.reg : "", gears = book.gears.get(shape);
        final boolean out = down && gears != null && (gears.contains("\"under\"") || gears.contains("\"over\""));  // Else its wheels are always out.
        final boolean running = on && gears != null && gears.contains("\"spin\"");
        final String of = shape + " " + paint + " " + wide + " " + number, key = of + (out ? " down" : "") + (running ? " running" : "");
        Side have = pictures.get(key);
        if (have != null) return pictures == small ? have : (last = have);
        Side other = pictures != small && last != null && last.of.equals(of) ? last : null;  // Until this one is painted.
        if (closed || !painting.add(key)) return other;
        final String form = book.shapes.get(shape);
        final Book from = book;
        painter.execute(() -> {
            Side s = null;
            try {
                JSONObject g = null;
                Gear gear = null;
                if (gears != null) try {
                    g = new JSONObject(gears);
                    gear = new Gear(g);
                } catch (JSONException e) {
                    Log.w("FlightFrame", "gear " + shape, e);
                }
                boolean turns = running && gear != null;
                s = new Side(draw(new JSONObject(form), out ? g : null, turns ? gear.still : ALL, new JSONObject(look), number, wide), gear, of, turns);
            } catch (JSONException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "livery " + key, e);
            }
            final Side done = s;
            main.post(() -> {
                if (done == null || book != from) return;  // Stays marked, so it isn't tried over and over.
                painting.remove(key);
                pictures.put(key, done);
                changed.run();
            });
        });
        return other;
    }

    // ------------------------------------------------------------ from above

    /** What a type looks like from above, or null. */
    Above.Form form(String type) { return book == null ? null : book.above.get(type); }

    /** The name of the paint an aircraft on the map wears, as far as that is known without asking the registry. */
    String paintAbove(Plane p) {
        if (book == null) return null;
        String kind = book.types.get(p.type);
        String found = paint(p, kind == null ? "" : kind, false);
        return kind == null && found.equals(houses.get(p.type)) ? PLAIN : found;  // Makers go by types that have a side view.
    }

    /** Whether only the registry knows which airline this one is painted for. The map never asks it: that waits until someone opens the card. */
    boolean unsure(Plane p) {
        if (book == null || p.reg.isEmpty() || p.wide || book.tails.containsKey(p.reg) || brands.containsKey(p.reg)) return false;
        String from = prefix(p);
        return "?".equals(book.flies.get(from)) || book.askFor.contains(from);
    }

    boolean known(String reg) { return brands.containsKey(reg); }

    /** A paint's colors as they show from above; null until they are worked out. */
    Above.Coat coat(final String paint) {
        Above.Coat have = coats.get(paint);
        final Book from = book;
        if (have != null || closed || from == null || !painting.add("above " + paint)) return have;
        painter.execute(() -> {
            Above.Coat c = Above.PLAIN;
            try {
                c = seen(new JSONObject(from.shapes.get("a320")), new JSONObject(from.paints.get(paint)), paint);
            } catch (JSONException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "from above " + paint, e);
            }
            final Above.Coat done = c;
            main.post(() -> { if (book == from) { coats.put(paint, done); painting.remove("above " + paint); colored.run(); } });
        });
        return null;
    }

    /** Paints a small side view and reads the colors off it: along the upper part of the body, and the fin's main one. */
    private Above.Coat seen(JSONObject shape, JSONObject paint, String called) throws JSONException {
        shape.put("steps", new JSONArray("[[\"fin\"],[\"body\"]]"));
        paint.remove("text");
        JSONArray at = shape.getJSONArray("b");
        float x = (float) at.getDouble(0), y = (float) at.getDouble(1), wide = (float) at.getDouble(2), tall = (float) at.getDouble(3), k = 0.1f;
        Bitmap b = draw(shape, null, paint, "", 100);
        int[] hull = new int[10];
        for (int i = 0; i < hull.length; i++) {
            hull[i] = unlit(b.getPixel((int) ((x + wide * (i + 0.5f) / hull.length) * k), (int) ((y + tall * 0.2f) * k)));
            if (i > 0 && apart(hull[i], hull[i - 1]) < 40) hull[i] = hull[i - 1];
        }
        int[] many = new int[512], sum = new int[512 * 3];
        for (int v = 1; v < (y - 6) * k; v++) for (int u = (int) (wide * 0.75f * k); u < 100; u++) {
            int c = b.getPixel(u, v);
            if (c >>> 24 < 250) continue;
            int bin = (c >> 21 & 7) << 6 | (c >> 13 & 7) << 3 | c >> 5 & 7;
            many[bin]++;
            sum[bin * 3] += c >> 16 & 255; sum[bin * 3 + 1] += c >> 8 & 255; sum[bin * 3 + 2] += c & 255;
        }
        b.recycle();
        int fin = hull[hull.length - 1];
        float best = 0;
        for (int i = 0; i < 512; i++) {
            if (many[i] == 0) continue;
            int c = 0xff000000 | sum[i * 3] / many[i] << 16 | sum[i * 3 + 1] / many[i] << 8 | sum[i * 3 + 2] / many[i];
            float score = many[i] * (pale(c) ? 0.2f : 1 + vivid(c) / 128f);  // A white fin is known by what is on it.
            if (score > best) { best = score; fin = c; }
        }
        int engine = color(paint.optString("eng", "#f7f9fb")), tip = color(paint.optString("wl", "#f7f9fb")), wing = called.equals(GREY) ? Above.mix(hull[0], 0xff000000, 0.06f) : Above.Coat.METAL;
        if (pale(tip)) tip = 0;
        JSONObject own = paint.optJSONObject("top");  // Where the side view doesn't tell the whole story.
        if (own != null) {
            JSONArray h = own.optJSONArray("hull");
            if (h != null && h.length() > 0) { hull = new int[h.length()]; for (int i = 0; i < hull.length; i++) hull[i] = color(h.getString(i)); }
            if (own.has("fin")) fin = color(own.getString("fin"));
            if (own.has("eng")) engine = color(own.getString("eng"));
            if (own.has("wing")) wing = color(own.getString("wing"));
            if (own.has("tip")) tip = color(own.getString("tip"));
        }
        return new Above.Coat(hull, fin, engine, wing, tip);
    }

    private static int color(String s) { return (int) Long.parseLong(s.substring(1), 16) | (s.length() == 7 ? 0xff000000 : 0); }

    private static int apart(int a, int b) { return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255)); }

    /** Takes off the light that painting puts on the upper part of the body. */
    private static int unlit(int c) {
        int out = 0xff000000;
        for (int s = 0; s < 24; s += 8) out |= Math.max(0, Math.min(255, Math.round(((c >> s & 255) - 255 * 0.3f) / 0.7f))) << s;
        return out;
    }

    private static int vivid(int c) { int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255; return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)); }

    private static boolean pale(int c) { return Math.min(c >> 16 & 255, Math.min(c >> 8 & 255, c & 255)) > 165; }

    // ------------------------------------------------------------ painting

    private static final float[] ROUND_AT = {0, .16f, .34f, .55f, 1}, LONG_AT = {0, .5f, 1}, ENGINE_AT = {0, .22f, .5f, 1};
    private static final int[] ROUND = {0x1affffff, 0x61ffffff, 0x00ffffff, 0x080a1626, 0x7a0a1626}, LONG = {0x33ffffff, 0x00ffffff, 0x2e000000}, ENGINE = {0x1fffffff, 0x6bffffff, 0x00ffffff, 0x80050b14};

    private static final Set<Integer> ALL = java.util.Collections.emptySet();

    private Bitmap draw(JSONObject shape, JSONObject gear, JSONObject paint, String number, int wide) throws JSONException { return draw(shape, gear, ALL, paint, number, wide); }

    /** With gear, its wheels are down. The steps with these numbers are left out. */
    private Bitmap draw(JSONObject shape, JSONObject gear, Set<Integer> without, JSONObject paint, String number, int wide) throws JSONException {
        // Clipping leaves jagged edges, so it is drawn four times as large and shrunk.
        float k = wide * 4 / 1000f;
        Bitmap b = Bitmap.createBitmap(wide * 4, Math.round((gear == null ? shape : gear).getInt("h") * k / 4) * 4, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(k, k);
        Painter painter = new Painter(c, shape, paint, number);
        if (gear != null) painter.run(gear.optJSONArray("under"), ALL);
        painter.run(shape.getJSONArray("steps"), without);
        if (gear != null) painter.run(gear.optJSONArray("over"), ALL);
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

        void run(JSONArray steps, Set<Integer> without) throws JSONException {
            if (steps == null) return;
            int base = color(livery.optString("base", "#f7f9fb"));
            for (int i = 0; i < steps.length(); i++) {
                if (without.contains(i)) continue;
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
                    case "w": wheel(num(s, 1), num(s, 2), num(s, 3)); break;
                    case "win": windows(s); break;
                    case "text": if (name != null) lettering(); break;
                    case "reg": if (!number.isEmpty() && livery.has("reg")) tailNumber(livery.getJSONArray("reg")); break;
                }
            }
        }

        private void wheel(float x, float y, float r) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xff151b21); c.drawCircle(x, y, r, p);
            p.setColor(0xffaeb8c2); c.drawCircle(x, y, r * .52f, p);
            p.setColor(0xff6b7682); c.drawCircle(x, y, r * .36f, p);
            p.setColor(0xffdfe5ea); c.drawCircle(x, y, r * .15f, p);
            p.setStyle(Paint.Style.STROKE); p.setColor(0xff4a5560); p.setStrokeWidth(r * .08f); c.drawCircle(x, y, r * .8f, p);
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
