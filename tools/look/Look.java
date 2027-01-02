package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Pictures of what is in assets/liveries.txt, drawn by the app. look.sh runs it: -Dwhat, -Dnames (a file, one name a line) and -Dout. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 29, application = android.app.Application.class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Look {
    private interface Draw { void at(Canvas c, String name) throws Exception; }

    private final String repo = System.getProperty("repo");
    private final Map<String, String> lines = new HashMap<>(), ships = new HashMap<>();  // Lines W, I and B of ships and ports, U and some of trains, and ships by their name.
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RocketArt art = new RocketArt();
    private Livery.Book book;
    private Livery livery;
    private Typeface font;
    private int wrong;

    @Test public void look() throws Exception {
        font = Typeface.createFromFile(repo + "/assets/Figtree-Medium.ttf");
        book = new Livery.Book(new FileInputStream(repo + "/assets/liveries.txt"));
        livery = new Livery(RuntimeEnvironment.getApplication(), font, () -> { });
        for (String l : Files.readAllLines(Paths.get(repo, "assets/liveries.txt"))) {
            if (l.startsWith("W") || l.startsWith("I") || l.startsWith("U") || l.startsWith("X") || l.startsWith("ZL") || l.startsWith("ZP")) lines.put(l.substring(0, l.indexOf('\t')), l);
            if (l.startsWith("B")) ships.put(l.split("\t")[1], l);
        }
        Rocket.take(book.rockets, book.pieces);
        Craft.take(book.crafts);
        Tables.take(book.tables);
        String what = System.getProperty("what");
        if (what.equals("all")) all();
        else {
            List<String> names = Files.readAllLines(Paths.get(System.getProperty("names")));
            switch (what) {
                case "plane": sheet(names, 3, 720, 330, 0xff24323a, this::plane); break;
                case "above": sheet(names, 4, 340, 360, 0xff2c3d44, this::above); break;
                case "rocket": sheet(names, 4, 480, 840, 0xff7fa6c9, (c, n) -> rocket(c, n, -60)); break;
                case "liftoff": { List<String> t = new ArrayList<>(); for (double s : new double[] {-400, -60, -1, 0.5, 1.5, 3, 4.5, 6}) t.add(names.get(0) + " @ " + s); sheet(t, 4, 480, 840, 0xff7fa6c9, (c, n) -> rocket(c, n.split(" @ ")[0], Double.parseDouble(n.split(" @ ")[1]))); break; }
                case "landing": sheet(names.size() > 1 ? names.subList(1, names.size()) : Collections.singletonList("ship"), 3, 640, 640, 0xff7fa6c9, (c, n) -> landing(c, names.get(0), n)); break;
                case "craft": sheet(names, 4, 480, 480, 0xff26425c, this::craft); break;
                case "ship": sheet(names, 1, 1600, 700, 0xffa9cbe0, this::ship); break;
                case "train": sheet(names, 1, 1500, 760, 0xffa9cbe0, this::train); break;
                case "metro": metros = new Metro(new FileInputStream(repo + "/assets/liveries.txt")); sheet(names, 1, 1500, 500, 0xffa9cbe0, this::metro); break;
                case "scene": Tables.take(book.tables); sheet(names, 3, 560, 352, 0xff101c26, this::scene); break;
                case "behind": sheet(names, 1, 1500, 560, 0xffa9cbe0, this::behind); break;
                case "port": sheet(names, 2, 760, 500, 0xff101c26, this::port); break;
                default: throw new IOException(what);
            }
        }
        Assert.assertEquals(0, wrong);
    }

    private void sheet(List<String> names, int most, int wide, int tall, int color, Draw d) throws Exception {
        int across = Math.min(most, names.size());
        Bitmap b = Bitmap.createBitmap(across * wide, (names.size() + across - 1) / across * tall, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(color);
        for (int i = 0; i < names.size(); i++) {
            final String name = names.get(i);
            c.save();
            c.translate(i % across * wide, i / across * tall);
            c.clipRect(0, 0, wide, tall);
            c.save();
            attempt(name, () -> d.at(c, name));
            c.restoreToCount(2);
            paint.setColor(0xffffffff);
            paint.setTextSize(22);
            paint.setTypeface(font);
            paint.setShadowLayer(4, 0, 1, 0xc0000000);
            c.drawText(name, 14, 28, paint);
            paint.clearShadowLayer();
            c.restore();
        }
        try (OutputStream o = new FileOutputStream(System.getProperty("out"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        System.out.println("say " + System.getProperty("out") + ", " + b.getWidth() + " x " + b.getHeight());
    }

    private interface Try { void run() throws Exception; }

    private void attempt(String name, Try t) {
        try { t.run(); } catch (Exception e) {
            Throwable why = e instanceof InvocationTargetException ? e.getCause() : e;
            wrong++;
            System.out.println("WRONG " + name + ": " + (why instanceof NullPointerException || why instanceof IndexOutOfBoundsException ? "not in the livery file, or written differently" : why.toString()));
        }
    }

    private static <T> T there(T x, String what) throws IOException { if (x == null) throw new IOException("the livery file has no " + what); return x; }

    // ------------------------------------------------------------ planes

    private static Object call(Object on, Class<?> of, String name, Class<?>[] kinds, Object... with) throws Exception {
        Method m = of.getDeclaredMethod(name, kinds);
        m.setAccessible(true);
        return m.invoke(on, with);
    }

    private Bitmap side(String shape, String paint, String tail, boolean wheels, int wide) throws Exception {
        String gear = wheels ? book.gears.get(shape) : null;
        return (Bitmap) call(livery, Livery.class, "draw", new Class<?>[] {JSONObject.class, JSONObject.class, JSONObject.class, String.class, int.class},
                new JSONObject(there(book.shapes.get(shape), "shape " + shape)), gear == null ? null : new JSONObject(gear), new JSONObject(there(book.paints.get(paint), "paint " + paint)), tail, wide);
    }

    private void plane(Canvas c, String name) throws Exception {
        String[] f = name.split(":");
        Bitmap b = side(f[0], f.length > 1 ? f[1] : "PLAIN", f.length > 2 ? f[2] : "", true, 660);
        float y = 40 + (290 - b.getHeight()) / 2f;
        c.drawBitmap(b, 30, y, null);
        String gear = book.gears.get(f[0]);
        if (gear == null) { System.out.println("say " + f[0] + " has no line in gear.py: no wheels, no lights"); return; }
        Livery.Gear g = new Livery.Gear(new JSONObject(gear));
        long flash = 0;  // A moment when both kinds of flash are lit.
        while (flash < 60000 && !(Lights.lit(g.beacon, flash, 60) && Lights.lit(g.strobe, flash, 60))) flash += 10;
        new Lights().side(c, g, Stage.FINAL, flash, 30, y, 0.66f, 1);
    }

    private void above(Canvas c, String name) throws Exception {
        String[] f = name.split(":");
        Above.Coat coat = f.length < 2 ? Above.PLAIN : (Above.Coat) call(livery, Livery.class, "seen", new Class<?>[] {JSONObject.class, JSONObject.class, String.class},
                new JSONObject(book.shapes.get("a320")), new JSONObject(there(book.paints.get(f[1]), "paint " + f[1])), f[1]);
        Bitmap b = Above.body(there(book.above.get(f[0]), "view from above of " + f[0]), 290, coat, false);
        c.drawBitmap(b, (340 - b.getWidth()) / 2f, 40 + (310 - b.getHeight()) / 2f, null);
    }

    // ------------------------------------------------------------ rockets

    private void rocket(Canvas c, String name, double t) throws Exception {
        boolean crew = name.startsWith("*");
        Rocket k = Rocket.of(crew ? name.substring(1) : name, crew);
        if (!k.known()) throw new IOException("no line in rockets.py, so it would be plain white");
        float all = k.tall(), up = all * 0.06f, h = 840;
        int pad = RocketArt.padOf(k, name);
        boolean tower = pad == RocketArt.TOWER_CATCH;
        float z = (h - 150) / (all * (tower ? 1.25f : 1.22f));
        ground(c, 480, h, 70, false);
        c.translate(480 * (tower ? 0.6f : 0.56f), h - 60 - up * z);
        c.scale(z, z);
        art.pad(c, k, pad, up, t, 7);
        if (tower) { art.catcher(c, 122, 0, false); art.catcher(c, 122, 0, true); }
        if (t > -3) art.smoke(c, up, all * 0.75f, (float) Math.min(1, (t + 3) / 6), 7, 0xffe9e4dc);
        c.save();
        c.clipRect(-999, -999, 999, up);
        c.translate(0, t > 0 ? (float) (-all * 0.018 * t * t) : 0);
        if (t > -3) art.flames(c, k, true, all * (t > 0 ? 0.4f : 0.12f), 7, 0);
        art.whole(c, k, true, true);
        c.restore();
        art.pieces(c, k, 'f', t);
    }

    private void landing(Canvas c, String rocket, String where) {
        Rocket k = Rocket.of(rocket, false);
        float tall = k.first.tall, stand = k.legs ? tall * 0.062f - 1 : 0;
        boolean tower = where.equals("tower"), pad = where.toLowerCase(java.util.Locale.US).contains("landing");
        ground(c, 640, 640, 70, !tower && !pad);
        c.translate(320, 640 - 76);
        float z = tower ? 3.4f : 500 / (tall * 1.75f);
        c.scale(z, z);
        if (tower) { art.caught(c, k, 6, 2, true, 5); return; }
        if (pad) art.landingPad(c, where, 0); else art.droneShip(c, where, 0, 0, false);
        art.smoke(c, 0, tall * 0.75f, 0.5f, 5, pad ? 0xffd8d2c8 : 0xffe6ecef);
        art.flame(c, 0, -tall * 0.25f - stand, k.first.wide * 0.55f, tall * 0.2f, k.fuel, 5, 0);
        art.first(c, k, -tall * 0.25f - stand, 1, true);
    }

    private void ground(Canvas c, float wide, float high, float tall, boolean water) {
        paint.setColor(water ? 0xff1f4e74 : 0xff5f7a52);
        c.drawRect(0, high - tall, wide, high, paint);
    }

    private void craft(Canvas c, String name) throws Exception {
        Craft a = there(Craft.of(name), "drawing " + name);
        RectF r = a.bounds();
        float z = 400 / Math.max(r.width(), r.height());
        c.translate(240, 255);
        c.scale(z, z);
        c.translate(-r.centerX(), -r.centerY());
        a.draw(c);
    }

    // ------------------------------------------------------------ ships and ports

    private void ship(Canvas c, String name) throws Exception {
        String own = there(ships.get(name), "ship " + name), shape = there(lines.get("W" + own.split("\t")[3]), "class of " + name);
        float sea = 40 + 1540 / ShipArt.LONG * ShipArt.DEEP;
        c.drawBitmap(ShipArt.side(shape, own, 1540, font), 30, 40, null);
        paint.setColor(0xff1c6f9c);
        c.drawRect(0, sea, 1600, 700, paint);
        c.drawBitmap(ShipArt.top(shape, 1540, 1), 30, sea + 20, null);
    }

    /** Lines X and ZL: "m alc42 vsleep" is a locomotive and a sleeper in the mountains, and below them both from above. */
    private void train(Canvas c, String name) throws Exception {
        String[] f = name.split(" ");
        String land = there(lines.get("ZL" + f[0]), "landscape " + f[0]);
        c.scale(1.5f, 1.5f);
        for (int i = 2; i < 4; i++) steps(c, land.split("\t")[i]);
        c.translate(40, 300 - 230 * 0.42f);
        c.scale(0.42f, 0.42f);
        for (int top = 0; top < 2; top++) {
            c.save();
            c.translate(0, top * 250);
            for (int i = 1; i < f.length; i++) {
                String[] v = there(lines.get(f[i].startsWith("ZP") ? f[i] : "X" + f[i]), "vehicle " + f[i]).split("\t");
                steps(c, v[3 + top]);
                c.translate(Float.parseFloat(v[1]) * 40, 0);
            }
            c.restore();
        }
    }

    private Metro metros;

    /** Subway cars: "s Red Park_Street red4=1938 red4.r=1939" is a background, a line, a station and the cars before it with their numbers. */
    private void metro(Canvas c, String name) throws Exception {
        String[] f = name.split(" ");
        Metro.Land l = metros.lands.get(f[0]);
        int line = 0xffffffff;
        for (String city : new String[] {"boston", "denver"}) for (String s : Files.readAllLines(Paths.get(repo, "assets/" + city + ".txt"))) { String[] v = s.split("\t"); if (v[0].equals("L") && v[1].startsWith(f[1])) line = android.graphics.Color.parseColor(v[4]); }
        for (boolean far : new boolean[] {true, false}) c.drawBitmap(MetroScene.paint(l, far, far ? f[2].replace('_', ' ') : "", line, 500 / RailScene.DOWN, font), 0, 0, null);
        float perMeter = 23 * 500 / 330f, x = 30;
        for (int i = 3; i < f.length; i++) {
            String[] v = f[i].split("=");
            Metro.Kind k = metros.kinds.get(v[0]);
            if (k == null) throw new IOException("no car " + v[0]);
            c.drawBitmap(MetroScene.paint(new Metro.Coach(k, v.length > 1 ? v[1] : ""), perMeter, !l.open, font), x, 500 / 330f * 300 - (TrainArt.TALL - 0.1f) * perMeter, null);
            x += k.metres * perMeter;
        }
    }

    private void steps(Canvas c, String s) throws Exception {
        Class<?> k = Class.forName("com.flightframe.ShipArt$Steps");
        java.lang.reflect.Constructor<?> make = k.getDeclaredConstructor(Canvas.class, Typeface.class, boolean.class);
        make.setAccessible(true);
        call(make.newInstance(c, font, false), k, "draw", new Class<?>[] {org.json.JSONArray.class, org.json.JSONArray.class}, new org.json.JSONArray(s), null);
    }

    private Bitmap made(String key, Map<String, String> from) throws Exception {
        return (Bitmap) call(new ShipArt(RuntimeEnvironment.getApplication(), font, () -> { }), ShipArt.class, "paint", new Class<?>[] {String.class, Map.class}, key, from);
    }

    /** What passes behind an aircraft. night: in front, and only what shines then. */
    private void behind(Canvas c, String name) throws Exception {
        boolean night = name.startsWith("night:");
        if (night) c.drawColor(0xff141c28);
        Scenery.Strip s = Scenery.paint(there(lines.get("U" + name.substring(night ? 6 : 0)), name), 1500, night);
        if (s.picture != null) c.drawBitmap(s.picture, 0, s.from + 30, null);
    }

    private void port(Canvas c, String name) throws Exception {
        boolean night = name.startsWith("night:");
        String[] f = name.substring(night ? 6 : 0).split("=");
        float dark = night ? 1 : 0;
        String key = "I" + f[0] + "\t736";
        boolean some = lines.containsKey("I" + f[0]);
        if (!some) System.out.println("say " + f[0] + " has nothing in ship_shores.py: open water");
        Bitmap land = some ? made(key, lines) : null, lamps = some && night ? made(key + "\tlit", lines) : null;
        SeaArt sea = new SeaArt();
        c.translate(12, 44);
        c.scale(2, 2);
        if (f.length < 2) { sea.port(c, new RectF(0, 0, 368, 150), land, lamps, dark); return; }
        String own = there(ships.get(f[1]), "ship " + f[1]), kind = own.split("\t")[3];
        Map<String, String> all = new HashMap<>(lines);
        all.put("Bx", own);
        paint.setColor(night ? 0xff0a1428 : 0xffa9cbe0);
        c.drawRect(0, 0, 368, 218, paint);
        sea.side(made("Bx\t" + kind + "\t672", all), night ? made("Bx\t" + kind + "\t672\tlit", all) : null, land, lamps);
        sea.draw(c, 368, 218, true, false, 0, 0, 0, dark, 0);
    }

    /** gatun, or gatun,night,rain=Carnival Breeze@20 up: a place of ship_scenes.py, a port by its code (also tied or off: at the quay, at anchor) or "sea", weather, a ship, the second and which way: up or down. */
    private void scene(Canvas c, String name) throws Exception {
        String[] when = name.split("@"), f = when[0].split("="), words = f[0].split(",");
        List<String> how = Arrays.asList(words);
        float t = when.length > 1 ? Float.parseFloat(when[1]) : 8, dark = how.contains("night") ? 1 : 0;
        Scenic.Scene of = null;
        for (String[] l : Tables.of("scene")) if (l[0].equals(words[0])) of = new Scenic.Scene(l);
        Ship.Port port = null;
        for (Ship.Port p : Ship.readPorts(book.ports)) if (p.code.equals(words[0])) port = p;
        if (of == null && port == null && !words[0].equals("sea")) throw new IOException("no such scene: " + words[0]);
        int[][] codes = {{51, 90}, {65, 100}, {75, 100}, {45, 60}, {95, 100}, {3, 100}, {2, 45}};
        int k = -1;
        for (int i = 0; i < 7; i++) if (how.contains(new String[] {"drizzle", "rain", "snow", "fog", "thunder", "gray", "clouds"}[i])) k = i;
        Skies skies = new Skies();
        if (k >= 0) skies.set(new Skies.Now(Skies.kind(codes[k][0]), Skies.much(codes[k][0]), codes[k][1] / 100f, 15, 0, 0, 0), 0.4f, 0);
        String ship = f.length > 1 ? f[1] : "Norwegian Sun", own = there(ships.get(ship), "ship " + ship), hull = own.split("\t")[3];
        Map<String, String> all = new HashMap<>(lines);
        all.put("Bx", own);
        Bitmap side = made("Bx\t" + hull + "\t672", all), lit = dark > 0 ? made("Bx\t" + hull + "\t672\tlit", all) : null;
        Bitmap land = of == null || of.drawing.equals("-") ? null : made("I" + of.drawing + "\t736", lines), glow = land == null || dark == 0 ? null : made("I" + of.drawing + "\t736\tlit", lines);
        long now = (long) (t * 1000);
        SeaArt sea = new SeaArt();
        Bitmap shore = null, lamps = null;
        if (port != null && !port.shore.isEmpty()) { shore = made("I" + port.shore + "\t736", lines); lamps = dark == 0 ? null : made("I" + port.shore + "\t736\tlit", lines); }
        else if (port != null) {
            String key = ShipArt.land(port, new Lands(new FileInputStream(System.getProperty("repo") + "/assets/lands.bin"), new FileInputStream(System.getProperty("repo") + "/assets/coast.bin")).behind(port.lat, port.lon), 736);
            shore = made(key, lines);
            lamps = dark == 0 || !key.startsWith("ZLu") ? null : made(key + "\tlit", lines);
        }
        sea.side(side, lit, shore, lamps);
        ScenicArt place = new ScenicArt();
        if (of != null) place.set(of, land, glow, side, lit, dark, skies.dull(), now);
        c.scale(1.5f, 1.5f);
        c.clipRect(0, 0, 368, 218);
        paint.setColor(-1);
        paint.setShader(new LinearGradient(0, 0, 0, 218, Scene.high(dark), Scene.low(dark), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 368, 218, paint);
        paint.setShader(null);
        Scene.sail(c, sea, of == null ? null : place, skies, how.contains("tied"), how.contains("off"), port == null ? 1 : 0.3f, 7, how.contains("tied") || how.contains("off") ? 0 : 9, how.contains("down") ? 330 : 150, dark, now);
    }

    // ------------------------------------------------------------ the check

    private interface Each { void draw(String name) throws Exception; }

    private void each(String what, Iterable<String> names, Each e) {
        int n = 0;
        for (String s : names) { n++; attempt(what + ": " + s, () -> e.draw(s)); }
        System.out.println("say " + n + " " + what );
    }

    /** Everything in the file once, small, and nothing left out by the app because it couldn't read it. */
    private void all() throws Exception {
        Canvas c = new Canvas(Bitmap.createBitmap(480, 840, Bitmap.Config.ARGB_8888));
        each("shapes", new TreeSet<>(book.shapes.keySet()), s -> side(s, "PLAIN", "", true, 300).recycle());
        each("paints", new TreeSet<>(book.paints.keySet()), s -> side("a320", s, "N1", false, 300).recycle());
        each("types from above", new TreeSet<>(book.above.keySet()), s -> Above.body(book.above.get(s), 60, Above.PLAIN, true).recycle());
        List<String> kinds = new ArrayList<>(), crafts = new ArrayList<>(), classes = new ArrayList<>(), shores = new ArrayList<>(), trains = new ArrayList<>(), behind = new ArrayList<>();
        for (String l : book.rockets) kinds.add(l.substring(0, l.indexOf('|')));
        for (String l : book.crafts) crafts.add(l.substring(0, l.indexOf('|')));
        for (String l : lines.keySet()) (l.startsWith("W") ? classes : l.startsWith("I") ? shores : l.startsWith("U") ? behind : trains).add(l);
        each("rockets", kinds, s -> { if (!s.equals(Rocket.of(s, false).kind)) throw new IOException("its line can't be read, or another one takes its name"); c.save(); rocket(c, s, 1); c.restoreToCount(1); });
        each("spacecraft and parts of rockets", crafts, s -> { c.save(); craft(c, s); c.restoreToCount(1); });
        for (String l : book.tables) if (!l.startsWith("sea\t") && Tables.take(Collections.singletonList(l)) != 1) { wrong++; System.out.println("WRONG list line " + l.replace('\t', ' ')); }
        Tables.take(book.tables);
        System.out.println("say " + book.tables.size() + " list lines");
        try { new Sea(new FileInputStream(System.getProperty("repo") + "/assets/coast.bin"), Tables.of("lane")); } catch (Exception e) { wrong++; System.out.println("WRONG the sea chart or a canal: " + e); }
        if (Rocket.more.size() != book.pieces.size()) { wrong++; System.out.println("WRONG a piece of a pad can't be read"); }
        each("ship classes", classes, s -> { ShipArt.side(lines.get(s), null, 300, font).recycle(); ShipArt.top(lines.get(s), 100, 1).recycle(); });
        each("ships", ships.keySet(), s -> ShipArt.side(there(lines.get("W" + ships.get(s).split("\t")[3]), "class of it"), ships.get(s), 300, font).recycle());
        each("shores", shores, s -> made(s + "\t300", lines).recycle());
        each("pictures behind aircraft", behind, s -> { Scenery.paint(lines.get(s), 300, false); Scenery.paint(lines.get(s), 300, true); });
        each("vehicles of trains, landscapes and platforms", trains, s -> { String[] v = lines.get(s).split("\t"); steps(c, v[s.startsWith("ZL") ? 2 : 3]); steps(c, v[s.startsWith("ZL") ? 3 : 4]); });
        System.out.println("say " + Ship.readPorts(book.ports).size() + " of " + book.ports.size() + " ports");
        if (Ship.readPorts(book.ports).size() != book.ports.size()) wrong++;
    }
}
