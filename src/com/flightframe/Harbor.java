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
    private static final float GONE = MapView.GONE, REAL = 12.5f;  // From this zoom on ships lie where they were heard, not beside the port's name.
    private static final long SHIP_MS = 3 * Ship.HOUR, PORT_MS = 20 * 60000, LOOK_MS = 5 * 60000;

    private final MapView m;
    final Ships source;
    final ShipArt art;
    private final SeaArt sea = new SeaArt();  // For the cards of ports.
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix turn = new Matrix();
    private final Map<Ship, Ship.Place> places = new HashMap<>();
    private final Map<Ship.Port, List<Ship>> lying = new HashMap<>();
    private long tickAt;
    private int placedFor = -1;
    private String was = "";

    Harbor(Context context, MapView m) {
        this.m = m;
        final Context app = context.getApplicationContext();
        final Sea[] sea = new Sea[1];
        source = new Ships(m.prefs, m.tracker.feed::askShips, () -> {
            if (sea[0] == null) try { sea[0] = new Sea(app.getAssets().open("sea.bin")); } catch (IOException e) { Log.w("FlightFrame", "sea", e); }
            return sea[0];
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

    /** Called for every drawing. */
    void tick(long now) {
        if (now / 1000 == tickAt) return;
        tickAt = now / 1000;
        Tracker t = m.tracker;
        if (!on()) {
            if (!places.isEmpty()) { places.clear(); lying.clear(); }
            if (mine(t.guest)) t.guestOver("Cruise ships are switched off");
            return;
        }
        own();
        source.tick(now, ship(t.guest));
        if (placedFor != Ship.version + source.version * 1000 || now / 1000 % 10 == 0 || ship(t.guest) != null) {
            placedFor = Ship.version + source.version * 1000;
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

    /** Where the map should be for the one that is followed: the middle, and how close. */
    double[] aim() {
        Ship s = ship(m.tracker.guest);
        Ship.Port d = port(m.tracker.guest);
        if (s == null && d == null) return null;
        Ship.Place p = s == null ? null : place(s);
        double lat = p == null ? d.lat : p.lat, lon = p == null ? d.lon : p.lon;
        float zoom = p == null ? 9.5f : p.in != null ? 12f : 7.6f;
        boolean wide = m.w > m.h;
        double scale = Geo.TILE * Math.pow(2, zoom);
        return new double[] {Geo.x(lon) - (wide ? 90 : 0) / scale, Geo.y(lat) + (wide ? 10 : 150) / scale, zoom};
    }

    private float x, y;

    private boolean put(double lat, double lon) {
        double wx = Geo.x(lon), wy = Geo.y(lat);
        x = m.sx(wx, wy); y = m.sy(wx, wy);
        return x != GONE && x > -80 && x < m.w + 80 && y > -80 && y < m.h + 80;
    }

    /** The way ahead of the followed ship, dotted. */
    void drawWay(Canvas c) {
        Ship s = ship(m.tracker.guest);
        Ship.Place p = s == null ? null : place(s);
        if (p == null || p.how != Ship.SAILING || s.way == null) return;
        if (!put(p.lat, p.lon)) return;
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

    /** False when there is no room for it there, and it needn't be shown. */
    private boolean name(Canvas c, String s, float x, float y, float size, float shown, boolean must) {
        float half = m.measure(s, size, m.medium) / 2 + 3;
        RectF r = new RectF(x - half, y - size + 2, x + half, y + 4);
        if (!must) for (RectF o : m.taken) if (RectF.intersects(o, r)) return false;
        m.taken.add(r);
        m.word(c, s, x, y, size, m.medium, TEXT, 0, shown, true);
        return true;
    }

    void draw(Canvas c) {
        spots.clear();
        if (!on()) return;
        double zoom = zoom(), perKm = 1 / Geo.kmPerPx(m.centerLat(), zoom);
        String guest = m.tracker.guest;
        for (int first = 1; first >= 0; first--) for (Ship.Port p : Ship.ports) {
            List<Ship> in = lying.get(p);
            int n = in == null ? 0 : in.size();
            boolean picked = guest.equals("D" + p.code);
            if (n > 0 || picked ? first == 0 : first == 1) continue;
            if (n == 0 && !picked && zoom < 6.5 || zoom < 3.2 || !put(p.lat, p.lon)) continue;
            float at = x, top = y;
            for (Object[] o : spots) if (((String) o[0]).startsWith("D") && Math.abs((Float) o[1] - at) < 22 && Math.abs((Float) o[2] - top) < 20) { at = (Float) o[1] + 24; top = (Float) o[2]; }  // Side by side when they are too close.
            anchor(c, at, top, zoom < 5 ? 0.7f : 1, picked);
            m.taken.add(new RectF(at - 10, top - 10, at + 10, top + 10));
            spots.add(new Object[] {"D" + p.code, at, top});
            if (zoom >= 4.6) {
                float size = zoom < 6 ? 12.5f : 14, beside = m.measure(p.name, size, m.medium) / 2 + 17;
                if (!name(c, p.name, at, top + 27, size, 1, false) && !name(c, p.name, at + beside, top + 5, size, 1, false) && !name(c, p.name, at - beside, top + 5, size, 1, false) && picked) name(c, p.name, at, top + 27, size, 1, true);
            }
            if (n == 0) continue;
            boolean apart = zoom >= REAL;
            int row = 0;
            float long1 = zoom < 5 ? 22 : zoom < 7 ? 30 : 40, gap = long1 * 0.24f;
            for (Ship s : in) {
                Ship.Place q = place(s);
                boolean chosen = guest.equals(s.id());
                if (apart && !q.guess) { if (put(q.lat, q.lon)) ship(c, s, q, x, y, (float) Math.max(40, metres(s) / 1000 * perKm), chosen); continue; }
                if (row > 2 && !chosen) continue;
                ship(c, s, q, at, top - 19 - row * gap, long1, 270, chosen);
                row++;
            }
            if (n > 3 && !apart) m.word(c, "+" + (n - 3), at + long1 / 2 + 12, top - 15 - gap, 13, m.medium, TEXT, 0, 1, true);
        }
        for (Ship s : Ship.all) {
            Ship.Place p = places.get(s);
            if (p == null || p.how != Ship.SAILING && p.how != Ship.STILL || !put(p.lat, p.lon)) continue;
            boolean chosen = guest.equals(s.id());
            float at = x, top = y, size = (float) Math.max(chosen ? 74 : zoom < 5 ? 24 : zoom < 7 ? 34 : 46, metres(s) / 1000 * perKm);
            if (p.how == Ship.SAILING) wake(c, at, top, p.course, size);
            ship(c, s, p, at, top, size, chosen);
            if (zoom >= 5.5 || chosen) name(c, s.name, at, top + 20 + size * 0.32f * (float) Math.abs(Math.cos(Math.toRadians(p.course))), chosen ? 15 : 13, p.guess ? 0.75f : 1, chosen);
        }
    }

    private static float metres(Ship s) { return Ship.length(s.kind) > 0 ? Ship.length(s.kind) : 290; }

    private void ship(Canvas c, Ship s, Ship.Place p, float x, float y, float size, boolean chosen) { ship(c, s, p, x, y, size, p.course, chosen); }

    private void ship(Canvas c, Ship s, Ship.Place p, float x, float y, float size, float course, boolean chosen) {
        spots.add(new Object[] {s.id(), x, y});
        if (chosen) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.2f);
            paint.setColor(0xb3ffffff);
            c.drawCircle(x, y, size * 0.66f, paint);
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
        m.taken.add(new RectF(x - size * 0.4f, y - 5, x + size * 0.4f, y + 5));
    }

    /** Two faint lines behind the stern. */
    private void wake(Canvas c, float x, float y, float course, float size) {
        c.save();
        c.translate(x, y);
        c.rotate(course - 270);
        paint.setStrokeWidth(1.6f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 3; i++) {
            paint.setColor((0x70 - i * 0x26) << 24 | 0xffffff);
            float a = size * (0.5f + i * 0.2f), b = a + size * 0.17f, k = 0.16f;
            c.drawLine(a, 1 + (a - size * 0.5f) * k, b, 1 + (b - size * 0.5f) * k, paint);
            c.drawLine(a, -1 - (a - size * 0.5f) * k, b, -1 - (b - size * 0.5f) * k, paint);
        }
        c.restore();
    }

    private void anchor(Canvas c, float x, float y, float k, boolean picked) {
        c.save();
        c.translate(x, y);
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
        double to = Math.min(near, 30);
        for (Object[] s : spots) {
            double d = Math.hypot((Float) s[1] - tx, (Float) s[2] - ty) + (((String) s[0]).startsWith("D") ? 5 : 0);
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

    String credit() { return !on() ? "" : ", Open Waters AIS (AISHub contributors)" + (ship(m.tracker.guest) != null ? ", Open-Meteo" : ""); }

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

    private void shipCard(Canvas c, final Ship s, boolean draw) {
        final Ship.Place p = place(s);
        float wide = Math.min(404, m.w - 44), left = 22, tall = 18 + Scene.TALL + 226, top = m.h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        int across = Math.round(336 * m.unit), shore = Math.round(Scene.WIDE * m.unit);
        Ship.Port in = p.how == Ship.DOCKED || p.how == Ship.LATE ? p.in : null;
        m.scene.show(s, p, art.side(s, across), art.lit(s, across), art.shore(in, shore, false), art.shore(in, shore, true), left + (wide - Scene.WIDE) / 2, top + 18);
        float x = left + 24, inner = wide - 48, y = top + 18 + Scene.TALL + 28;
        m.say(c, m.fit(s.name, 28, m.medium, inner), x, y, 28, TEXT, m.medium);
        int length = Ship.length(s.kind);
        String about = s.guest() ? "Cruise ship" : s.line + " \u00b7 " + s.year + (length > 0 ? " \u00b7 " + (m.prefs.miles ? String.format(java.util.Locale.US, "%,d ft", Math.round(length * 3.28084f)) : length + " m") : "");
        m.say(c, m.fit(about, 16, m.regular, inner), x, y + 25, 16, SOFT, m.regular);
        y += 60;
        boolean docked = p.how == Ship.DOCKED || p.how == Ship.LATE;
        if (docked) line(c, p.how == Ship.LATE ? "Was due in" : "In port", p.how == Ship.LATE ? p.in.name + ", " + when(p.lands) : p.in.name, x, y, inner);
        else line(c, "From", s.from == null ? "Not known yet" : s.from.name, x, y, inner);
        y += 26;
        String bound = s.to == null || docked && p.in == s.to ? "" : s.to.name + (p.lands > 0 ? ", " + when(p.lands) : "");
        line(c, docked ? "Next" : "To", bound.isEmpty() ? docked || s.said.isEmpty() ? "Not known yet" : Ships.nice(s.said) : bound, x, y, inner);
        m.say(c, m.fit(p.guess ? "Estimated. Last heard " + ago(s) + (s.said.isEmpty() ? "" : ", bound for " + s.said) : "Heard " + ago(s), 12.5f, m.regular, inner), x, top + tall - 80, 12.5f, 0xffaeb7b5, m.regular);
        boolean watched = m.prefs.sails(s);
        float half = (inner - 10) / 2, foot = top + tall - 68;
        m.textButton(c, watched ? "Watching \u2713" : "Watch", new RectF(x, foot, x + half, foot + 48), false, () -> watch(s, !watched));
        m.textButton(c, "Close", new RectF(x + half + 10, foot, x + inner, foot + 48), true, m.tracker::stopGuest);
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
        y = part(c, "In port", in, ins, x, y, inner, row, true) + 14;
        part(c, "On the way", due, dues, x, y, inner, row, false);
    }

    private float part(Canvas c, String title, List<Ship> all, int n, float x, float y, float inner, float row, boolean here) {
        m.say(c, title + (all.size() > n ? " (" + all.size() + ")" : ""), x, y + 14, 15, SOFT, m.regular);
        y += 30;
        if (all.isEmpty()) { m.say(c, here ? "No cruise ship that is known" : "None that is known", x, y + 26, 17, TEXT, m.regular); return y + row; }
        for (int i = 0; i < n; i++) {
            Ship s = all.get(i);
            Ship.Place p = place(s);
            row(c, s, new RectF(x - 12, y, x + inner + 12, y + row), here ? p.how == Ship.LATE ? "Was due " + when(p.lands) : p.guess ? "Estimated" : "" : when(p.lands), false);
            y += row;
        }
        return y;
    }
}
