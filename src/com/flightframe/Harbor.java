package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cruise ships and their ports on the map, in the list and on a card. Part of MapView, in the same units. Main thread only.
 * What is followed has a name, as for Space: B and the ship's number, or D and the port's code.
 */
final class Harbor {
    private static final int TEXT = MapView.TEXT, SOFT = MapView.SOFT, INK = MapView.INK, SEA = 0xff8fd3e8;
    private static final float GONE = MapView.GONE, NEAR = 14.3f;  // From this zoom on ships in a port lie at their piers in their real size, and not in a list beside it.
    private static final float NAMED = 7;      // From this zoom on the ships in a port are listed beside it with their names.
    private static final int LISTED = 6;       // At most so many, the last line then stands for the rest.
    private static final long SHIP_MS = 3 * Ship.HOUR, PORT_MS = 20 * 60000, LOOK_MS = 5 * 60000;

    private final MapView m;
    final Ships source;
    final ShipArt art;
    private volatile Sea chart;               // Where there is land, once it was read.
    private volatile Object chartOf;         // The livery file it goes with.
    private boolean charted;
    private Ship nearFor;                     // Whose zoom was worked out last, for which place, and what it was.
    private double nearLat, nearLon;
    private float nearZoom;
    private final SeaArt sea = new SeaArt();  // For the cards of ports.
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix turn = new Matrix();
    private final Map<Ship, Ship.Place> places = new HashMap<>();
    private final Map<Ship.Port, List<Ship>> lying = new HashMap<>();
    private long tickAt, placedAt;
    private int placedFor = -1, heardFor = -1;
    private String was = "";

    Harbor(Context context, MapView m) {
        this.m = m;
        final Context app = context.getApplicationContext();
        source = new Ships(m.prefs, m.tracker.feed::askShips, () -> {
            Object now = Tables.mark();
            if (chart != null && chartOf == now) return chart;
            chartOf = now;
            Sea newer = Sea.drawn();
            if (newer != null) chart = newer;
            else if (chart == null) try { chart = new Sea(app.getAssets().open("sea.bin")); } catch (IOException e) { Log.w("FlightFrame", "sea", e); }
            return chart;
        });
        art = new ShipArt(app, m.medium, () -> { m.refresh(); m.panels.invalidate(); });
    }

    /** Ships that were added by hand and aren't in the livery file. */
    private void own() {
        for (String s : m.prefs.fleet) {
            int cut = s.indexOf(' ');
            try { if (cut > 0) Ship.add(Long.parseLong(s.substring(0, cut)), s.substring(cut + 1)); } catch (NumberFormatException e) { }
        }
    }

    static boolean mine(String id) { return id.startsWith("B") || id.startsWith("D"); }

    private boolean on() { return m.prefs.ships && m.prefs.hasHome; }

    Ship ship(String id) { try { return id.startsWith("B") && on() ? Ship.of(Long.parseLong(id.substring(1))) : null; } catch (NumberFormatException e) { return null; } }
    Ship.Port port(String id) { return id.startsWith("D") && on() ? Ship.port(id.substring(1)) : null; }

    Ship.Place place(Ship s) {
        Ship.Place p = places.get(s);
        return p != null ? p : s.place(System.currentTimeMillis());
    }

    /** Goes to a ship, from the search or the settings. */
    void open(String id) {
        Ship s = ship(id);
        if (s == null) return;
        if (place(s).how == Ship.LOST) { m.message(s.at == 0 ? "Looking for " + s.name : s.name + " hasn't been heard lately", s.at == 0 ? "Its place isn't known yet" : "It comes back once a receiver on the shore hears it", false); return; }
        m.pick(id);
    }

    // ------------------------------------------------------------ time

    // A ship that turns out to be somewhere else than it was drawn goes over there instead of jumping.
    private static final class Glide {
        double lat, lon, toLat, toLon;
        float course, to;
        long at;
    }

    private static final long GLIDE_MS = 5000;
    private final Map<Ship, Glide> glides = new HashMap<>();

    boolean gliding() { return !glides.isEmpty(); }

    private static double turn(double from, double to) { double d = (to - from) % 360; return d > 180 ? d - 360 : d < -180 ? d + 360 : d; }

    /** before: where they were drawn a moment ago. */
    private void glide(Map<Ship, Ship.Place> before, long real) {
        for (Map.Entry<Ship, Ship.Place> e : before.entrySet()) {
            Ship.Place a = e.getValue(), b = places.get(e.getKey());
            if (b == null || a.how == Ship.LOST || b.how == Ship.LOST) { glides.remove(e.getKey()); continue; }
            Glide g = glides.get(e.getKey());
            // Under way already: only where to has changed a little.
            if (g != null && Geo.km(g.toLat, g.toLon, b.lat, b.lon) < 0.3) { g.toLat = b.lat; g.toLon = b.lon; g.to = b.course; continue; }
            double km = Geo.km(a.lat, a.lon, b.lat, b.lon);
            boolean seen = put(a.lat, a.lon);
            float px = x, py = y;
            seen |= put(b.lat, b.lon);
            if (!seen || km < 0.05 || km > 150 || !(Math.hypot(x - px, y - py) > 4)) { glides.remove(e.getKey()); continue; }  // Nobody would see it.
            g = new Glide();
            g.lat = a.lat; g.lon = a.lon; g.course = a.course; g.toLat = b.lat; g.toLon = b.lon; g.to = b.course; g.at = real;
            glides.put(e.getKey(), g);
        }
    }

    private void glided(long real) {
        for (java.util.Iterator<Map.Entry<Ship, Glide>> i = glides.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<Ship, Glide> e = i.next();
            Glide g = e.getValue();
            Ship.Place p = places.get(e.getKey());
            double k = Math.min(1, (real - g.at) / (double) GLIDE_MS);
            if (p == null) { i.remove(); continue; }
            if (k >= 1) i.remove();
            k = k * k * (3 - 2 * k);
            p.lat = g.lat + (g.toLat - g.lat) * k;
            p.lon = g.lon + turn(g.lon, g.toLon) * k;
            p.course = (float) ((g.course + turn(g.course, g.to) * k + 360) % 360);
        }
    }

    /** Called for every drawing. */
    void tick(long now) {
        work(now);
        if (!glides.isEmpty()) glided(SystemClock.elapsedRealtime());
    }

    private void work(long now) {
        if (now / 1000 == tickAt) return;
        tickAt = now / 1000;
        Tracker t = m.tracker;
        if (!on()) {
            if (!places.isEmpty()) { places.clear(); lying.clear(); glides.clear(); }
            if (mine(t.guest)) t.guestOver("Cruise ships are switched off");
            return;
        }
        own();
        source.tick(now, ship(t.guest));
        if (placedFor != Ship.version + source.version * 1000 || now / 1000 % 10 == 0 || ship(t.guest) != null) {
            placedFor = Ship.version + source.version * 1000;
            long real = SystemClock.elapsedRealtime();
            Map<Ship, Ship.Place> before = real - placedAt < 30000 ? new HashMap<>(places) : new HashMap<Ship, Ship.Place>();
            placedAt = real;
            places.clear();
            lying.clear();
            for (Ship s : Ship.all) {
                Ship.Place p = s.place(now);
                places.put(s, p);
                if (p.in == null || p.how == Ship.LOST) continue;
                List<Ship> l = lying.get(p.in);
                if (l == null) lying.put(p.in, l = new ArrayList<>());
                l.add(s);
            }
            for (Map.Entry<Ship.Port, List<Ship>> e : lying.entrySet()) Ship.tie(e.getKey(), e.getValue(), places);
            glide(before, real);
        }
        if (t.sounds != null && heardFor != source.version) {
            heardFor = source.version;
            for (Ship s : Ship.all) if (s.at > 0 && !s.rough && (m.prefs.sails(s) || s.id().equals(t.guest) && !t.touring)) t.sounds.ship(s, now);
        }
        if (!t.guest.equals(was)) {
            was = t.guest;
            for (Ship s : Ship.all) if (s.guest() && !m.prefs.sails(s) && !s.id().equals(t.guest)) Ship.drop(s);
        }
        if (!mine(t.guest)) return;
        Ship s = ship(t.guest);
        long real = SystemClock.elapsedRealtime(), since = real - t.guestAt;
        if (s == null && port(t.guest) == null) t.guestOver("It isn't on the list any more");
        else if (s != null && place(s).how == Ship.LOST) t.guestOver(s.name + " hasn't been heard for a while");
        else if (since > (s != null ? SHIP_MS : PORT_MS) || since > LOOK_MS && real - t.touchedAt > LOOK_MS && t.watchedUp()) t.guestOver(s != null ? "Enough of " + s.name : "Enough of the port");
    }

    // ------------------------------------------------------------ the map

    private double zoom() { return Math.log(m.scale() / Geo.TILE) / Math.log(2); }

    private static final float PIER = 15.5f, CHANNEL = 14.6f, OPEN = 7.6f, COAST = 10.3f, HARBOR = 12.3f;
    /** Whether there is something to see closer than the map otherwise goes: a port near its middle. x and y as in Geo. */
    boolean near(double x, double y) {
        if (on()) for (Ship.Port p : Ship.ports) if (Math.abs(p.y - y) < 0.0003 && Math.abs(p.x - x) < 0.0003) return true;
        return false;
    }

    private static final int BESIDE = 250;    // Pixels from the ship to the nearest land.

    /** How close to look at a ship under way: so that the nearest land is in view, and wide on the open sea. */
    private float sailing(Ship s, double lat, double lon) {
        if (s == nearFor && Math.abs(lat - nearLat) < 0.005 && Math.abs(lon - nearLon) < 0.005) return nearZoom;
        Sea land = chart;
        if (land == null && !charted) { charted = true; m.tracker.feed.askShips(() -> source.sea.get()); }
        double port = 1000;
        for (Ship.Port p : Ship.ports) if (Math.abs(p.lat - lat) < 1.5) port = Math.min(port, Geo.km(lat, lon, p.lat, p.lon));
        float zoom = Math.min(HARBOR, reach(lat, port));  // Small islands with a port are missing on the chart.
        if (land != null) zoom = Math.max(zoom, Math.min(COAST, reach(lat, land.shore(lat, lon, 150))));
        zoom = Math.max(OPEN, zoom);
        if (land != null) { nearFor = s; nearLat = lat; nearLon = lon; nearZoom = zoom; }
        return zoom;
    }

    /** The zoom at which so many km are BESIDE pixels. */
    private static float reach(double lat, double km) { return (float) (Math.log(Geo.kmPerPx(lat, 0) * BESIDE / Math.max(0.1, km)) / Math.log(2)); }

    /** Where the map should be for the one that is followed: the middle, and how close. */
    double[] aim() {
        Ship s = ship(m.tracker.guest);
        Ship.Port d = port(m.tracker.guest);
        if (s == null && d == null) return null;
        Ship.Place p = s == null ? null : place(s);
        double lat = p == null ? d.lat : p.lat, lon = p == null ? d.lon : p.lon;
        float zoom = p == null ? 9.5f : p.in != null ? p.tied ? PIER : 13f : p.inside ? CHANNEL : sailing(s, p.lat, p.lon);
        boolean wide = m.w > m.h;
        double scale = Geo.TILE * Math.pow(2, zoom);
        return new double[] {Geo.x(lon) - (wide ? 90 : 0) / scale, Geo.y(lat) + (wide ? 10 : 150) / scale, zoom};
    }

    private float x, y;

    private boolean put(double lat, double lon) {
        return onScreen(Geo.x(lon), Geo.y(lat));
    }

    private boolean put(Ship.Place p) { return onScreen(p.x(), p.y()); }
    private boolean put(Ship.Port p) { return onScreen(p.x, p.y); }

    private boolean onScreen(double wx, double wy) {
        x = m.sx(wx, wy); y = m.sy(wx, wy);
        return x != GONE && x > -80 && x < m.w + 80 && y > -80 && y < m.h + 80;
    }

    /** The way ahead of the followed ship, dotted. */
    void drawWay(Canvas c) {
        Ship s = ship(m.tracker.guest);
        Ship.Place p = s == null ? null : place(s);
        if (p == null || p.how != Ship.SAILING || s.way == null) return;
        if (!put(p)) return;
        float px = x, py = y, left = 26;
        double gone = p.gone >= 0 ? p.gone : 0;
        paint.setColor(0xb3ffffff);
        for (int i = 1; i < s.way.at.length; i++) {
            if (s.way.far[i] <= gone) continue;
            float qx = m.sx(Geo.x(s.way.at[i][1]), Geo.y(s.way.at[i][0])), qy = m.sy(Geo.x(s.way.at[i][1]), Geo.y(s.way.at[i][0]));
            double far = qx == GONE ? 9999 : Math.hypot(qx - px, qy - py);
            if (far > 4000) return;
            for (; left <= far; left += 12) {
                float dx = px + (qx - px) * left / (float) far, dy = py + (qy - py) * left / (float) far;
                if (dx > -9 && dy > -9 && dx < m.w + 9 && dy < m.h + 9) c.drawCircle(dx, dy, 1.9f, paint);
            }
            left -= (float) far;
            px = qx; py = qy;
        }
    }

    private final List<Object[]> spots = new ArrayList<>();  // What is drawn: a ship or port, and where.
    private final List<Object[]> plates = new ArrayList<>(); // Names that can be tapped too: whose, and the room they take.
    private final List<Board> boards = new ArrayList<>();
    private final List<RectF> sailing = new ArrayList<>();   // Ships under way, which the lists of the ports leave free if they can.

    /** The ships in a port, one below the other beside its anchor. */
    private static final class Board {
        Ship.Port port;
        List<Ship> in;
        float x, y;           // The anchor.
        RectF box;
    }

    /** False when there is no room for it there, and it needn't be shown. */
    private boolean name(Canvas c, String s, float x, float y, float size, float shown, boolean must) { return name(c, null, s, x, y, size, shown, must); }

    private boolean name(Canvas c, String id, String s, float x, float y, float size, float shown, boolean must) {
        float half = width(s, size) / 2 + 3;
        RectF r = new RectF(x - half, y - size + 2, x + half, y + 4);
        if (!must && !free(r, m.taken)) return false;
        m.taken.add(r);
        if (id != null) plates.add(new Object[] {id, new RectF(r.left - 4, r.top - 5, r.right + 4, r.bottom + 6)});
        m.word(c, s, x, y, size, m.medium, TEXT, 0, shown, true);
        return true;
    }

    private final Map<String, Float> widths = new HashMap<>();  // Of names on the map, for they are asked for at every drawing.

    private float width(String s, float size) {
        String key = s + (int) (size * 2);
        Float w = widths.get(key);
        if (w == null) { if (widths.size() > 800) widths.clear(); widths.put(key, w = m.measure(s, size, m.medium)); }
        return w;
    }

    private static boolean free(RectF r, List<RectF> others) {
        for (RectF o : others) if (RectF.intersects(o, r)) return false;
        return true;
    }

    void draw(Canvas c) {
        spots.clear();
        plates.clear();
        boards.clear();
        if (!on()) return;
        double zoom = zoom(), perKm = 1 / Geo.kmPerPx(m.centerLat(), zoom);
        String guest = m.tracker.guest;
        berths.clear();
        List<Object[]> later = new ArrayList<>();
        for (int first = 1; first >= 0; first--) for (Ship.Port p : Ship.ports) {
            List<Ship> in = lying.get(p);
            int n = in == null ? 0 : in.size();
            boolean picked = guest.equals(p.id);
            if (n > 0 || picked ? first == 0 : first == 1) continue;
            if (n > 0 && zoom >= NEAR) in = berth(in, perKm);  // Also when the port's own place is out of view.
            if (n == 0 && !picked && zoom < 6.5 || zoom < 3.2 || !put(p)) continue;
            float at = x, top = y;
            for (Object[] o : spots) if (((String) o[0]).startsWith("D") && Math.abs((Float) o[1] - at) < 22 && Math.abs((Float) o[2] - top) < 20) { at = (Float) o[1] + 24; top = (Float) o[2]; }  // Side by side when they are too close.
            anchor(c, at, top, zoom < 5 ? 0.7f : 1, picked);
            m.taken.add(new RectF(at - 10, top - 10, at + 10, top + 10));
            spots.add(new Object[] {p.id, at, top});
            if (n > 0 && zoom >= NEAR) later.add(new Object[] {p, at, top});
            else if (zoom >= 4.6) {
                float size = zoom < 6 ? 12.5f : 14, beside = width(p.name, size) / 2 + 17;
                if (!name(c, p.name, at, top + 27, size, 1, false) && !name(c, p.name, at + beside, top + 5, size, 1, false) && !name(c, p.name, at - beside, top + 5, size, 1, false) && picked) name(c, p.name, at, top + 27, size, 1, true);
            }
            if (n == 0) continue;
            if (in.isEmpty()) continue;
            if (zoom < NAMED) { stack(c, p, in, at, top, zoom); continue; }
            Board b = new Board();
            b.port = p; b.in = in; b.x = at; b.y = top;
            boards.add(b);
        }
        for (Berth b : berths) ship(c, b.ship, b.place, b.x, b.y, b.size, b.course, guest.equals(b.ship.id()));
        List<float[]> written = new ArrayList<>();
        for (Berth b : berths) along(c, b, guest.equals(b.ship.id()), written);
        for (Object[] o : later) {  // The port's name, where the ships leave room for it.
            Ship.Port p = (Ship.Port) o[0];
            float at = (Float) o[1], top = (Float) o[2], beside = width(p.name, 15) / 2 + 17;
            boolean done = false;
            for (int i = 0; i < 12 && !done; i++) done = name(c, p.id, p.name, at, i % 2 == 0 ? top + 27 + i * 14 : top - 6 - i * 14, 15, 1, false) || name(c, p.id, p.name, i % 2 == 0 ? at + beside + i * 14 : at - beside - i * 14, top + 5, 15, 1, false);
        }
        sailing.clear();
        if (!boards.isEmpty()) for (Ship s : Ship.all) {
            Ship.Place p = places.get(s);
            if (p != null && (p.how == Ship.SAILING || p.how == Ship.STILL) && put(p)) { float half = large(s, zoom, perKm) * 0.4f; sailing.add(new RectF(x - half, y - half, x + half, y + half)); }
        }
        for (Board b : boards) if (!room(b)) stack(c, b.port, b.in, b.x, b.y, zoom);
        for (Ship s : Ship.all) {
            Ship.Place p = places.get(s);
            if (p == null || p.how != Ship.SAILING && p.how != Ship.STILL || !put(p)) continue;
            boolean chosen = guest.equals(s.id());
            float at = x, top = y, size = Math.max(chosen ? 90 : 0, large(s, zoom, perKm));
            if (p.how == Ship.SAILING) wake(c, at, top, p.course, size);
            ship(c, s, p, at, top, size, chosen);
            if (zoom >= 5.5 || chosen) name(c, s.id(), s.name, at, top + 18 + (chosen ? ring(size, p.course) : size * (0.05f + 0.4f * (float) Math.abs(Math.cos(Math.toRadians(p.course))))), chosen ? 15 : 13, p.guess ? 0.75f : 1, chosen);
        }
        for (Board b : boards) if (b.box != null) board(c, b);
    }

    /** Seen from far away: up to three ships over the anchor. Of several none could be hit, so there the port is what a tap opens. */
    private void stack(Canvas c, Ship.Port p, List<Ship> in, float at, float top, double zoom) {
        float long1 = zoom < 5 ? 26 : zoom < 7 ? 36 : 46, gap = long1 * 0.24f;
        int row = 0;
        for (Ship s : in) {
            boolean chosen = m.tracker.guest.equals(s.id());
            if (row > 2 && !chosen) continue;
            ship(c, s, place(s), at, top - 19 - row * gap, long1, 270, chosen);
            if (in.size() > 1) spots.get(spots.size() - 1)[0] = p.id;
            row++;
        }
        if (in.size() > 3) m.word(c, "+" + (in.size() - 3), at + long1 / 2 + 12, top - 15 - gap, 13, m.medium, TEXT, 0, 1, true);
        Ship s = in.get(0);
        if (in.size() == 1 && zoom >= 5.5) name(c, s.id(), s.name, at, top - 28, 13, place(s).guess ? 0.75f : 1, false);
    }

    private static final float[][] LONG = {{4.5f, 26}, {6, 38}, {7, 52}, {9, 78}, {11, 110}, {14, 130}};

    /** How long a ship is drawn. Far more than it is, but at least as long as it really is; the closer, the larger, and a large ship larger than a small one. */
    private static float large(Ship s, double zoom, double perKm) {
        float k = LONG[LONG.length - 1][1];
        if (zoom <= LONG[0][0]) k = LONG[0][1];
        else for (int i = 1; i < LONG.length; i++) if (zoom < LONG[i][0]) { k = LONG[i - 1][1] + (LONG[i][1] - LONG[i - 1][1]) * (float) (zoom - LONG[i - 1][0]) / (LONG[i][0] - LONG[i - 1][0]); break; }
        k *= Math.max(0.75f, Math.min(1.15f, 0.5f + metres(s) / 620));
        float real = (float) (metres(s) / 1000 * perKm);
        return Math.max(k, real);
    }

    /** A ship at its pier. */
    private static final class Berth {
        Ship ship;
        Ship.Place place;
        float x, y, size, course;
    }
    private final List<Berth> berths = new ArrayList<>();

    /** The name runs along the hull, never upside down: below it, or above where the next ship's name is in the way. */
    private void along(Canvas c, Berth b, boolean chosen, List<float[]> written) {
        float lean = (b.course + 90) % 180;
        lean = lean > 90 ? lean - 180 : lean;
        double a = Math.toRadians(lean);
        float dx = -(float) Math.sin(a), dy = (float) Math.cos(a), out = chosen ? ring(b.size, 270) : b.size * 0.065f, half = width(b.ship.name, 15) / 2;
        int side = 1;
        for (int n = 0; n < 2; n++, side = -side) {
            boolean clear = true;
            for (int i = -4; i <= 4 && clear; i++) {
                float px = b.x + side * dx * (out + 12) + dy * half * i / 4, py = b.y + side * dy * (out + 12) - dx * half * i / 4;
                for (float[] w : written) if (Math.hypot(w[0] - px, w[1] - py) < 17) clear = false;
                for (Berth o : berths) if (o != b && off(o, px, py) < o.size * 0.06f + 8) clear = false;
            }
            if (clear) break;
        }
        c.save();
        c.rotate(lean, b.x, b.y);
        m.word(c, b.ship.name, b.x, b.y + (side > 0 ? out + 17 : -out - 7), 15, m.medium, TEXT, 0, b.place.guess ? 0.8f : 1, true);
        c.restore();
        for (int i = -6; i <= 6; i++) {
            float px = b.x + side * dx * (out + 12) + dy * half * i / 6, py = b.y + side * dy * (out + 12) - dx * half * i / 6;
            written.add(new float[] {px, py});
            m.taken.add(new RectF(px - 8, py - 8, px + 8, py + 8));
        }
    }

    /** Where the ships of a port lie, as long as they really are. The rest, whose berth nobody knows, is returned. */
    private List<Ship> berth(List<Ship> in, double perKm) {
        List<Ship> rest = new ArrayList<>();
        for (Ship s : in) {
            Berth b = new Berth();
            b.ship = s;
            b.place = place(s);
            if (!b.place.tied) { rest.add(s); continue; }
            put(b.place);
            if (x == GONE || x < -250 || x > m.w + 250 || y < -250 || y > m.h + 250) continue;
            b.size = Math.max(60, (float) (metres(s) / 1000 * perKm));
            b.course = b.place.course;
            b.x = x; b.y = y;
            berths.add(b);
        }
        return rest;
    }

    private static double off(Berth b, float x, float y) { return off(b.x, b.y, b.size, b.course, x, y); }

    /** How far a place is from the middle line of a ship. */
    private static double off(float sx, float sy, float size, float course, float x, float y) {
        double a = Math.toRadians(course), ux = Math.sin(a), uy = -Math.cos(a), along = (x - sx) * ux + (y - sy) * uy, half = size * 0.46;
        along = Math.max(-half, Math.min(half, along));
        return Math.hypot(x - sx - along * ux, y - sy - along * uy);
    }

    private static final float LINE = 34, ICON = 62;

    /** Finds room for a port's ships near its anchor. */
    private boolean room(Board b) {
        Collections.sort(b.in = new ArrayList<>(b.in), (s, t) -> Boolean.compare(place(s).guess, place(t).guess));
        for (int i = LISTED - 1; i < b.in.size(); i++) if (b.in.size() > LISTED && m.tracker.guest.equals(b.in.get(i).id())) b.in.add(0, b.in.remove(i));  // The followed one is always in it.
        float wide = 0;
        for (int i = 0; i < lines(b); i++) wide = Math.max(wide, width(says(b, i), 14));
        wide += ICON + 22;
        float tall = lines(b) * LINE + 6, x = b.x, y = b.y;
        float[][] tries = {{x - wide / 2, y - 18 - tall}, {x - 22, y - 18 - tall}, {x + 22 - wide, y - 18 - tall}, {x - wide / 2, y + 36}, {x - 22, y + 36}, {x + 22 - wide, y + 36},
                {x + 20, y - tall / 2}, {x - 20 - wide, y - tall / 2}, {x + 46, y - 18 - tall}, {x - 46 - wide, y - 18 - tall}, {x + 46, y + 40}, {x - 46 - wide, y + 40}};
        List<RectF> firm = new ArrayList<>();
        for (Board o : boards) { if (o.box != null) firm.add(o.box); if (o != b) firm.add(new RectF(o.x - 11, o.y - 11, o.x + 11, o.y + 11)); }
        firm.addAll(m.hud);
        List<RectF> soft = new ArrayList<>(m.taken);
        soft.addAll(sailing);
        for (int strict = 1; strict >= 0; strict--) for (float[] t : tries) {
            RectF r = new RectF(t[0], t[1], t[0] + wide, t[1] + tall);
            if (x > 0 && y > 0 && x < m.w && y < m.h && (r.left < 4 || r.top < 4 || r.right > m.w - 4 || r.bottom > m.h - 4)) continue;
            if (!free(r, firm) || strict > 0 && !free(r, soft)) continue;
            b.box = r;
            m.taken.add(r);
            for (int i = 0; i < lines(b); i++) plates.add(new Object[] {rest(b, i) ? b.port.id : b.in.get(i).id(), new RectF(r.left, r.top + 3 + i * LINE, r.right, r.top + 3 + (i + 1) * LINE)});
            return true;
        }
        return false;
    }

    private static int lines(Board b) { return Math.min(LISTED, b.in.size()); }
    private static boolean rest(Board b, int i) { return i == LISTED - 1 && b.in.size() > LISTED; }
    private static String says(Board b, int i) { return rest(b, i) ? b.in.size() - i + " more" : b.in.get(i).name; }

    private void board(Canvas c, Board b) {
        RectF r = b.box;
        paint.setColor(SEA);
        paint.setStrokeWidth(1.4f);
        float ex = Math.max(r.left + 14, Math.min(r.right - 14, b.x)), ey = Math.max(r.top + 14, Math.min(r.bottom - 14, b.y)), far = (float) Math.hypot(ex - b.x, ey - b.y);
        if (far > 10) c.drawLine(b.x + (ex - b.x) * 10 / far, b.y + (ey - b.y) * 10 / far, ex, ey, paint);
        paint.setColor(0xe010262f);
        c.drawRoundRect(r, 14, 14, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0x998fd3e8);
        c.drawRoundRect(r, 14, 14, paint);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < lines(b); i++) {
            float mid = r.top + 3 + (i + 0.5f) * LINE;
            boolean rest = rest(b, i);
            Ship s = b.in.get(i);
            Ship.Place p = place(s);
            if (!rest && m.tracker.guest.equals(s.id())) {
                paint.setColor(0x40ffffff);
                c.drawRoundRect(new RectF(r.left + 4, mid - LINE / 2 + 1, r.right - 4, mid + LINE / 2 - 1), 11, 11, paint);
            }
            if (!rest) { ship(c, s, p, r.left + 8 + ICON / 2, mid, 58, 270, false); spots.remove(spots.size() - 1); }
            String t = says(b, i);
            m.word(c, t, r.left + ICON + 14 + width(t, 14) / 2, mid + 5, 14, m.medium, TEXT, 0, p.guess && !rest ? 0.8f : 1, true);
        }
    }

    private static float metres(Ship s) { return Ship.length(s.kind) > 0 ? Ship.length(s.kind) : 290; }

    private void ship(Canvas c, Ship s, Ship.Place p, float x, float y, float size, boolean chosen) { ship(c, s, p, x, y, size, p.course, chosen); }

    /** How far below the ship the ring around it reaches. */
    private static float ring(float size, float course) {
        if (size < 100) return size * 0.62f;
        float broad = size * 0.11f + 5;
        return broad + (size * 0.55f - broad) * (float) Math.abs(Math.cos(Math.toRadians(course)));
    }

    private void ship(Canvas c, Ship s, Ship.Place p, float x, float y, float size, float course, boolean chosen) {
        spots.add(new Object[] {s.id(), x, y, size, course});
        if (chosen) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.2f);
            paint.setColor(0xb3ffffff);
            if (size < 100) c.drawCircle(x, y, size * 0.62f, paint);
            else {
                float half = size * 0.55f, broad = size * 0.11f + 5;
                c.save();
                c.rotate(course - 270, x, y);
                c.drawRoundRect(new RectF(x - half, y - broad, x + half, y + broad), broad, broad, paint);
                c.restore();
            }
            paint.setStyle(Paint.Style.FILL);
        }
        boolean small = size <= ShipArt.SMALL;
        Bitmap b = art.top(s.kind, small);
        if (b == null) return;
        float k = size / (b.getWidth() - (small ? 8 : 0));
        turn.setTranslate(-b.getWidth() / 2f, -b.getHeight() / 2f);
        turn.postScale(k, k);
        turn.postRotate(course - 270);
        turn.postTranslate(x, y);
        image.setAlpha(p.how == Ship.LATE || p.how == Ship.STILL && p.guess ? 120 : p.guess ? 175 : 255);
        c.drawBitmap(b, turn, image);
        float ux = (float) Math.sin(Math.toRadians(course)), uy = -(float) Math.cos(Math.toRadians(course)), wide = size * 0.05f + 2;
        int n = size < 100 ? 1 : 4;
        if (n == 1) wide = size * 0.1f;
        for (int i = -n; i <= n; i++) { float bx = x + ux * size * i / (2 * n + 1), by = y + uy * size * i / (2 * n + 1); m.taken.add(new RectF(bx - wide, by - wide, bx + wide, by + wide)); }
    }

    /** Two faint lines behind the stern. */
    private void wake(Canvas c, float x, float y, float course, float size) {
        c.save();
        c.translate(x, y);
        c.rotate(course - 270);
        final float made = Math.max(8, Math.round(size / 8) * 8);  // Not a picture for each step of a zoom.
        c.scale(size / made, size / made);
        m.mark(c, "wake" + made, made * 0.79f, 0, made * 0.29f + 2, made * 0.1f + 3, on -> { on.translate(-made * 0.79f, 0); wake(on, made); });
        c.restore();
    }

    private void wake(Canvas c, float size) {
        paint.setStrokeWidth(1.6f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 3; i++) {
            paint.setColor((0x70 - i * 0x26) << 24 | 0xffffff);
            float a = size * (0.5f + i * 0.2f), b = a + size * 0.17f, k = 0.16f;
            c.drawLine(a, 1 + (a - size * 0.5f) * k, b, 1 + (b - size * 0.5f) * k, paint);
            c.drawLine(a, -1 - (a - size * 0.5f) * k, b, -1 - (b - size * 0.5f) * k, paint);
        }
    }

    private void anchor(Canvas c, float x, float y, float k, boolean picked) {
        m.mark(c, "anchor" + k + picked, x, y, 11 * k, 11 * k, on -> anchor(on, k, picked));
    }

    private void anchor(Canvas c, float k, boolean picked) {
        c.save();
        c.scale(k, k);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(picked ? 0xffffffff : 0xd910303c);
        c.drawCircle(0, 0, 10, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(1.4f);
        paint.setColor(SEA);
        c.drawCircle(0, 0, 10, paint);
        paint.setColor(picked ? INK : 0xffffffff);
        paint.setStrokeWidth(1.6f);
        c.drawCircle(0, -4.6f, 1.5f, paint);
        c.drawLine(0, -3, 0, 5.5f, paint);
        c.drawLine(-2.6f, -1, 2.6f, -1, paint);
        c.drawArc(new RectF(-5, -4.5f, 5, 5.5f), 20, 140, false, paint);
        paint.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /** What is at this place on the screen and nearer than so many pixels, or null. Ships go before their port. */
    String at(float tx, float ty, double near) {
        String best = null;
        if (near > 14) for (int i = plates.size() - 1; i >= 0; i--) if (((RectF) plates.get(i)[1]).contains(tx, ty)) return (String) plates.get(i)[0];
        double to = Math.min(near, 30);
        for (Object[] s : spots) {
            double d = Math.hypot((Float) s[1] - tx, (Float) s[2] - ty) + (((String) s[0]).startsWith("D") ? 5 : 0);
            if (s.length > 3 && (Float) s[3] > 60) d = Math.max(0, off((Float) s[1], (Float) s[2], (Float) s[3], (Float) s[4], tx, ty) - (Float) s[3] * 0.06);  // Anywhere on a large ship.
            if (d < to) { to = d; best = (String) s[0]; }
        }
        return best;
    }

    // ------------------------------------------------------------ list and card

    /** Stands for what the list and the card show. */
    long showing() {
        if (!on()) return 0;
        long k = m.tracker.guest.hashCode() + source.version * 7L + Ship.version;
        for (String id : m.prefs.fleet) k = k * 31 + id.hashCode();
        return k;
    }

    String credit() { return !on() ? "" : ", Open Waters AIS (AISHub contributors), NOAA" + (ship(m.tracker.guest) != null ? ", Open-Meteo" : ""); }

    /** "In Miami", "To Nassau, 7:00 AM". */
    String state(Ship s, boolean time) {
        Ship.Place p = place(s);
        switch (p.how) {
            case Ship.DOCKED: return "In " + p.in.name;
            case Ship.LATE: return time ? "Was due in " + p.in.name : "In " + p.in.name + "?";
            case Ship.SAILING: return s.to == null ? "At sea" : "To " + s.to.name + (time && p.lands > 0 ? ", " + when(p.lands) : "");
            case Ship.STILL: return p.guess ? "Heard " + ago(s) : "Not moving";
            default: return s.at == 0 ? "Not heard yet" : "Heard " + ago(s);
        }
    }

    String when(long at) {
        String t = m.prefs.time(at);
        return android.text.format.DateUtils.isToday(at) ? t : android.text.format.DateFormat.format("EEE", at) + " " + t;
    }

    private static String ago(Ship s) {
        long min = Math.max(0, System.currentTimeMillis() - s.at) / 60000;
        return min < 2 ? "just now" : min < 60 ? min + " min ago" : min < 120 ? "an hour ago" : min < 48 * 60 ? min / 60 + " hours ago" : min / 1440 + " days ago";
    }

    /** The ships somebody watches. */
    float rows(Canvas c, float top, boolean draw) {
        if (!on()) return top;
        List<Ship> all = new ArrayList<>();
        for (Ship s : Ship.all) if (m.prefs.sails(s)) all.add(s);
        if (all.isEmpty()) return top;
        Collections.sort(all, (a, b) -> m.prefs.sail(a) - m.prefs.sail(b));
        float row = 48, right = m.w - 22;
        RectF box = new RectF(right - 270, top, right, top + all.size() * row + 12);
        m.taken.add(new RectF(box));
        if (!draw) return box.bottom + 12;
        m.panel(c, box, 28);
        float y = top + 6;
        for (final Ship s : all) { row(c, s, new RectF(box.left + 6, y, box.right - 6, y + row), state(s, false), m.tracker.guest.equals(s.id())); y += row; }
        return box.bottom + 12;
    }

    private void row(Canvas c, final Ship s, RectF area, String state, boolean on) {
        if (on || m.held(area.centerX(), area.centerY())) {
            paint.setColor(on ? 0xffffffff : 0x33ffffff);
            c.drawRoundRect(area, 22, 22, paint);
        }
        float room = area.width() - 32, wide = Math.min(m.measure(state, 14, m.regular), room * 0.56f);
        m.say(c, m.fit(s.brief(), 17, m.medium, room - wide - 10), area.left + 16, area.top + 30, 17, on ? INK : TEXT, m.medium);
        m.text.setTextAlign(Paint.Align.RIGHT);
        m.say(c, m.fit(state, 14, m.regular, wide + 1), area.right - 16, area.top + 29, 14, on ? INK : SOFT, m.regular);
        m.text.setTextAlign(Paint.Align.LEFT);
        m.buttons.add(new MapView.Button(area, () -> { if (on) m.tracker.stopGuest(); else open(s.id()); }));
    }

    void card(Canvas c, boolean draw) {
        final Ship s = ship(m.tracker.guest);
        if (s != null) { shipCard(c, s, draw); return; }
        Ship.Port p = port(m.tracker.guest);
        if (p != null) portCard(c, p, draw);
    }

    private void line(Canvas c, String what, String says, float x, float y, float inner) {
        m.say(c, what, x, y, 16, SOFT, m.regular);
        m.text.setTextAlign(Paint.Align.RIGHT);
        m.say(c, m.fit(says, 17, m.medium, inner - m.measure(what, 16, m.regular) - 14), x + inner, y, 17, TEXT, m.medium);
        m.text.setTextAlign(Paint.Align.LEFT);
    }

    private static final int DAYS = 7;
    private static final float STEP = 25;

    /** One line of a ship's week. */
    private static final class Stop {
        final String day, port, time;
        final boolean on;  // It lies there now.
        Stop(String day, String port, String time, boolean on) { this.day = day; this.port = port; this.time = time; this.on = on; }
    }

    private static String day(int day, int today, boolean date) {
        return day == today ? "Today" : android.text.format.DateFormat.format(date ? "EEE d" : "EEE", new java.util.GregorianCalendar(1970, 0, 1 + day)).toString();
    }

    /** Today and the next six days by the ports' calendars, and by what the ship said. Empty when no calendar has it. Days that nobody knows about share a line. */
    private List<Stop> week(Ship s, Ship.Place p, long now) {
        List<Stop> out = new ArrayList<>();
        int today = (int) Math.floor((now + java.util.TimeZone.getDefault().getOffset(now)) / (double) Calls.DAY);
        List<Calls.Call> all = Calls.between(s, today, DAYS);
        if (all.isEmpty()) return out;
        Ship.Port in = p.how == Ship.DOCKED ? p.in : null;
        boolean here = false, said = s.listed || s.to == null || s.to == in || p.how == Ship.LATE || p.lands <= now;  // Whether these two already have a line.
        for (Calls.Call c : all) {
            if (c.port == in && c.begins() - 12 * Ship.HOUR <= now && now < c.over() + 12 * Ship.HOUR) here = true;
            if (c.port == s.to && Math.abs(c.begins() - p.lands) < Calls.DAY) said = true;
        }
        int bare = -1;  // The first of the days without anything.
        for (int d = today; d <= today + DAYS; d++) {
            List<Stop> some = new ArrayList<>();
            if (d < today + DAYS) {
                if (d == today && in != null && !here) some.add(new Stop(day(d, today, true), in.name, "In port now", true));
                if (d == today && p.how == Ship.LATE) some.add(new Stop(day(d, today, true), p.in.name, "Was due " + when(p.lands), false));
                for (Calls.Call c : all) {
                    if (c.day != d && !(d == today && c.day < d)) continue;
                    boolean on = c.port == in && c.begins() - 12 * Ship.HOUR <= now && now < c.over() + 12 * Ship.HOUR;
                    some.add(new Stop(day(d, today, true), c.port.name, hours(c, on), on));
                }
                if (!said && (int) Math.floor((p.lands + java.util.TimeZone.getDefault().getOffset(p.lands)) / (double) Calls.DAY) == d) { some.add(new Stop(day(d, today, true), s.to.name, "Due " + m.prefs.time(p.lands), false)); said = true; }
            }
            if (some.isEmpty() && d < today + DAYS) { if (bare < 0) bare = d; continue; }
            if (bare >= 0) { out.add(new Stop(bare == d - 1 ? day(bare, today, true) : day(bare, today, false) + "\u2013" + day(d - 1, today, false), "", "Not listed", false)); bare = -1; }
            out.addAll(some);
        }
        return out.size() > DAYS + 1 ? new ArrayList<>(out.subList(0, DAYS + 1)) : out;
    }

    /** On the port's own clock, as the ship's guests know it. */
    private String hours(Calls.Call c, boolean on) {
        if (c.arrives > 0 && c.leaves > 0) return m.prefs.time(c.arrives, c.clock()) + " \u2013 " + (c.lastDay() > c.day ? android.text.format.DateFormat.format("EEE", new java.util.GregorianCalendar(1970, 0, 1 + c.lastDay())) + " " : "") + m.prefs.time(c.leaves, c.clock());
        return on ? "In port now" : c.arrives > 0 ? "From " + m.prefs.time(c.arrives, c.clock()) : c.leaves > 0 ? "Until " + m.prefs.time(c.leaves, c.clock()) : c.likely ? "Likely" : "Time not listed";
    }

    private void shipCard(Canvas c, final Ship s, boolean draw) {
        final Ship.Place p = place(s);
        List<Stop> week = week(s, p, System.currentTimeMillis());
        boolean listed = !week.isEmpty();
        float body = 226 + (listed ? week.size() * STEP - 46 : 0);
        float less = Math.max(0, Math.min(90, 18 + Scene.TALL + body + 40 + 168 - m.h));  // The clock is above.
        float wide = Math.min(404, m.w - 44), left = 22, high = Scene.TALL - less, tall = 18 + high + body, top = m.h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        int across = Math.round(336 * m.unit), shore = Math.round(Scene.WIDE * m.unit);
        Ship.Port in = p.how == Ship.DOCKED || p.how == Ship.LATE ? p.in : null;
        m.scene.show(s, p, art.side(s, across), art.lit(s, across), art.shore(in, shore, false), art.shore(in, shore, true), left + (wide - Scene.WIDE) / 2, top + 18, less);
        float x = left + 24, inner = wide - 48, y = top + 18 + high + 28;
        m.say(c, m.fit(s.name, 28, m.medium, inner), x, y, 28, TEXT, m.medium);
        int length = Ship.length(s.kind);
        String about = s.guest() ? "Cruise ship" : s.line + " \u00b7 " + s.year + (length > 0 ? " \u00b7 " + (m.prefs.miles ? String.format(java.util.Locale.US, "%,d ft", Math.round(length * 3.28084f)) : length + " m") : "");
        m.say(c, m.fit(about, 16, m.regular, inner), x, y + 25, 16, SOFT, m.regular);
        y += 60;
        if (listed) week(c, week, x, y - 4, inner);
        else {
            boolean docked = p.how == Ship.DOCKED || p.how == Ship.LATE;
            if (docked) line(c, p.how == Ship.LATE ? "Was due in" : "In port", p.how == Ship.LATE ? p.in.name + ", " + when(p.lands) : p.in.name, x, y, inner);
            else line(c, "From", s.from == null ? "Not known yet" : s.from.name, x, y, inner);
            y += 26;
            String bound = s.to == null || docked && p.in == s.to ? "" : s.to.name + (p.lands > 0 ? ", " + when(p.lands) : "");
            line(c, docked ? "Next" : "To", bound.isEmpty() ? docked || s.said.isEmpty() ? "Not known yet" : Ships.nice(s.said) : bound, x, y, inner);
        }
        m.say(c, m.fit((p.guess ? "Estimated. " + (s.seen ? "Its weather report came " : "Last heard ") : s.seen ? "By its weather report " : "Heard ") + ago(s) + (listed ? ". Port times, can change" : p.guess && !s.said.isEmpty() ? ", bound for " + s.said : ""), 12.5f, m.regular, inner), x, top + tall - 80, 12.5f, 0xffaeb7b5, m.regular);
        boolean watched = m.prefs.sails(s);
        float half = (inner - 10) / 2, foot = top + tall - 68;
        m.textButton(c, watched ? "Watching \u2713" : "Watch", new RectF(x, foot, x + half, foot + 48), false, () -> watch(s, !watched));
        m.textButton(c, "Close", new RectF(x + half + 10, foot, x + inner, foot + 48), true, m.tracker::stopGuest);
    }

    private void week(Canvas c, List<Stop> week, float x, float y, float inner) {
        for (Stop s : week) {
            if (s.on) {
                paint.setColor(0x26ffffff);
                c.drawRoundRect(new RectF(x - 8, y - 18, x + inner + 8, y + STEP - 18), 9, 9, paint);
            }
            boolean bare = s.port.isEmpty();
            float wide = m.measure(s.time, 14.5f, m.regular);
            m.say(c, s.day, x, y, 15.5f, SOFT, m.regular);
            if (bare) m.say(c, s.time, x + Math.max(64, m.measure(s.day, 15.5f, m.regular) + 12), y, 15.5f, 0xff8b9694, m.regular);
            else {
                m.say(c, m.fit(s.port, 16, m.medium, inner - 64 - wide - 8), x + 64, y, 16, TEXT, m.medium);
                m.text.setTextAlign(Paint.Align.RIGHT);
                m.say(c, s.time, x + inner, y, 14.5f, SOFT, m.regular);
                m.text.setTextAlign(Paint.Align.LEFT);
            }
            y += STEP;
        }
    }

    private void watch(Ship s, boolean on) {
        if (on && m.prefs.fleet.size() >= Prefs.MAX_SHIPS) { m.message("The list of ships is full", "Take one off in Settings, under Ships", false); return; }
        m.prefs.sail(s, on);
        if (!on) Ship.back(s);  // Its card stays until it is closed.
        m.panels.invalidate();
    }

    private void portCard(Canvas c, final Ship.Port p, boolean draw) {
        List<Ship> in = lying.containsKey(p) ? new ArrayList<>(lying.get(p)) : new ArrayList<>(), due = new ArrayList<>();
        Collections.sort(in, (a, b) -> place(a).how - place(b).how);
        for (Ship s : Ship.all) if (s.to == p && place(s).how == Ship.SAILING) due.add(s);
        Collections.sort(due, (a, b) -> Long.compare(place(a).lands, place(b).lands));
        float picture = p.shore.isEmpty() ? 0 : 158;
        int ins = Math.min(5, in.size()), dues = Math.min(5, due.size());
        // On a screen this low, more than six rows would reach the clock. The longer list gives way.
        if (picture > 0 && m.h < 860) while (Math.max(1, ins) + Math.max(1, dues) > 6) { if (ins > dues) ins--; else dues--; }
        float row = 40, wide = Math.min(404, m.w - 44), left = 22, tall = picture + 88 + 30 + Math.max(1, ins) * row + 14 + 30 + Math.max(1, dues) * row + 24, top = m.h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        if (picture > 0) {
            RectF room = new RectF(left + 18, top + 18, left + wide - 18, top + 18 + picture - 8);
            int shore = Math.round(room.width() * m.unit);
            sea.port(c, room, art.shore(p, shore, false), art.shore(p, shore, true), m.scene.dark(p.lat, p.lon, System.currentTimeMillis()));
        }
        float x = left + 24, inner = wide - 48, y = top + picture + 88;
        m.say(c, m.fit(p.name, 30, m.medium, inner - 44), x, top + picture + 52, 30, TEXT, m.medium);
        m.cross(c, left + wide - 40, top + picture + 40, false, m.tracker::stopGuest);
        if (!p.code.equals(turnedFor)) { turnedFor = p.code; turned[0] = turned[1] = 0; }
        y = part(c, "In port", in, ins, x, y, inner, row, true) + 14;
        part(c, "On the way", due, dues, x, y, inner, row, false);
    }

    private final int[] turned = new int[2];  // Which ships of the two lists come first, when there are more than fit.
    private String turnedFor = "";

    private float part(Canvas c, String title, List<Ship> all, int n, float x, float y, float inner, float row, boolean here) {
        final int which = here ? 0 : 1, many = all.size(), step = n;
        if (turned[which] >= many) turned[which] = 0;
        final int from = turned[which];
        m.say(c, title + (many > n ? " (" + many + ")" : ""), x, y + 14, 15, SOFT, m.regular);
        if (many > n) {
            String more = from + 1 + " to " + Math.min(many, from + n) + ", show more";
            m.text.setTextAlign(Paint.Align.RIGHT);
            m.say(c, more, x + inner, y + 14, 15, SEA, m.medium);
            m.text.setTextAlign(Paint.Align.LEFT);
            m.buttons.add(new MapView.Button(new RectF(x + inner - m.measure(more, 15, m.medium) - 12, y - 12, x + inner + 12, y + 28), () -> { turned[which] = from + step >= many ? 0 : from + step; m.panels.invalidate(); }));
        }
        y += 30;
        if (all.isEmpty()) { m.say(c, here ? "No cruise ship that is known" : "None that is known", x, y + 26, 17, TEXT, m.regular); return y + row; }
        for (int i = from; i < Math.min(many, from + n); i++, y += row) {
            Ship s = all.get(i);
            Ship.Place p = place(s);
            row(c, s, new RectF(x - 12, y, x + inner + 12, y + row), here ? p.how == Ship.LATE ? "Was due " + when(p.lands) : p.guess ? "Estimated" : "" : when(p.lands), false);
        }
        return y + (from + n - many > 0 && from > 0 ? (from + n - many) * row : 0);
    }
}
