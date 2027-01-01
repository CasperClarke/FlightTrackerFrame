package com.flightframe;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Where ships go that nobody has heard for days and nobody can place any more: a port that doesn't exist, at 0, 0, where all of them have a
 * party until they are heard again. It isn't among the ports, so no ship is ever bound for it, and neither the search nor the map from far
 * away shows it. Line Q party of the livery file; without that line lost ships leave the map, as before. Main thread.
 */
final class Party {
    static final String CODE = "XXLST";
    private static final long LOST = 3 * 24 * Ship.HOUR, KNOWS = 24 * Ship.HOUR;
    static final int GUESTS = 18;
    private static final double PIERS = 1.2;  // Km from the middle. Farther out they lie at anchor.
    private static final int[] COLORS = {0xffff5a7a, 0xffffc93c, 0xff4fd18b, 0xff4db8ff, 0xffc78bff};

    private static Object from;
    private static Ship.Port port;

    /** Or null, when the livery file has none. */
    static Ship.Port port() {
        if (from != Tables.mark()) {
            from = Tables.mark();
            port = null;
            for (String[] f : Tables.of("party")) port = read(f);
        }
        return port;
    }

    /** name, latitude, longitude, berths. */
    static Ship.Port read(String[] f) {
        Ship.Port p = new Ship.Port(CODE, f[0], Tables.number(f[1], -80, 80), Tables.number(f[2], -180, 180), "", "party");
        p.berths = Ship.Berth.read(f[3]);
        if (p.berths.isEmpty()) throw new IllegalArgumentException("no berth");
        return p;
    }

    static boolean at(Ship.Place p) { return p != null && p.in != null && p.in.code.equals(CODE); }

    /**
     * p, or its place at the party. answered: when the service last answered; a frame that was offline has lost its line, not the ships.
     * One that waits in a port because nobody knows where it goes next is lost too, after some days.
     */
    static Ship.Place place(Ship s, Ship.Place p, long now, long answered) {
        if (s.at == 0 || s.heard == 0 || now - s.heard < LOST || s.askedAt == 0 || now - answered > KNOWS) return p;
        if (p.how != Ship.LOST && p.how != Ship.LATE && !(p.how == Ship.STILL && p.guess)) return p;
        Ship.Port to = port();
        if (to == null || s.needsWay(now, true)) return p;  // Its way is still being worked out: then it may well sail on.
        Ship.Place q = new Ship.Place();
        q.how = Ship.DOCKED;
        q.in = to;
        q.lat = to.lat; q.lon = to.lon; q.course = 270;
        q.guess = true;
        return q;
    }

    /** Only the ones lost last stay, in and places are changed. The others leave the map: the search still knows them. */
    static void few(List<Ship> in, Map<Ship, Ship.Place> places) {
        if (in.size() <= GUESTS) return;
        Collections.sort(in, (a, b) -> a.heard != b.heard ? Long.compare(b.heard, a.heard) : Long.compare(a.ids[0], b.ids[0]));
        for (Ship s : in.subList(GUESTS, in.size())) places.put(s, new Ship.Place());
        in.subList(GUESTS, in.size()).clear();
    }

    /** Those that found no room at the piers lie around them. */
    static void anchor(List<Ship> in, Map<Ship, Ship.Place> places) {
        for (Ship s : in) { Ship.Place p = places.get(s); p.anchored = p.tied && Geo.km(p.lat, p.lon, p.in.lat, p.in.lon) > PIERS; }
    }

    /** Where it said it was going, or "". */
    static String bound(Ship s) { return s.told != null ? s.told.name : s.said.isEmpty() ? "" : Ships.nice(s.said); }

    // ------------------------------------------------------------ on the map

    private static final int LAMPS = 12, TILES = 5;

    private static final int[] WATER = {0x38268aa5, 0x70268aa5, 0xff17607f, 0xff1d7390};
    private static final float[] REACH = {1.02f, 0.92f, 0.82f, 0.6f};  // In km. The satellite picture has a gray square at 0, 0, up to 0.76 km from the middle.

    /** A shallow lagoon under the docks, lighter to the middle. */
    static void water(Canvas c, Paint paint, float x, float y, float perKm) {
        for (int i = 0; i < WATER.length; i++) { paint.setColor(WATER[i]); c.drawCircle(x, y, perKm * REACH[i], paint); }
    }

    /** Lamps along the piers and the lit floor in the middle, around x, y. They change at every drawing, which comes a few times a second. */
    static void lights(Canvas c, Paint paint, float x, float y, float perKm, long now) {
        int beat = (int) (now / 600 % 1000);
        float r = Math.max(1.2f, Math.min(4, perKm * 0.007f)), tile = perKm * 0.034f;
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            for (int j = 0; j < LAMPS; j++) {
                float far = perKm * (0.18f + 0.92f * j / (LAMPS - 1));
                paint.setColor(COLORS[(i + j + beat) % COLORS.length]);
                c.drawCircle(x + far * (float) Math.sin(a), y - far * (float) Math.cos(a), r, paint);
            }
        }
        for (int i = 0; i < TILES; i++) for (int j = 0; j < TILES; j++) {
            if ((i + j + beat) % 2 == 0) continue;
            paint.setColor(COLORS[(i * 3 + j * 2 + beat) % COLORS.length] & 0xffffff | 0xd0000000);
            c.drawCircle(x + (i - TILES / 2) * tile, y + (j - TILES / 2) * tile, tile * 0.42f, paint);
        }
    }

    /** Three balloons over the stern of a ship. */
    static void balloons(Canvas c, Paint paint, float x, float y, float size, float course, int which, long now) {
        double a = Math.toRadians(course);
        float sx = x - size * 0.36f * (float) Math.sin(a), sy = y + size * 0.36f * (float) Math.cos(a), r = Math.max(2.6f, Math.min(9, size * 0.032f));
        for (int i = 0; i < 3; i++) {
            float sway = (float) Math.sin(now % 60000 / 60000.0 * 2 * Math.PI * 12 + which + i) * r * 0.25f, bx = sx + (i - 1) * r * 1.5f + sway, by = sy - r * (i == 1 ? 3.4f : 2.6f);
            paint.setStrokeWidth(0.8f);
            paint.setColor(0xb3ffffff);
            c.drawLine(sx, sy, bx, by + r, paint);
            paint.setColor(COLORS[Math.abs(which + i * 2) % COLORS.length]);
            c.drawCircle(bx, by, r, paint);
        }
    }

    // ------------------------------------------------------------ on the card

    private static final Path flag = new Path();

    /** Over the picture of a ship there: a string of flags, and confetti that comes down. */
    static void over(Canvas c, Paint paint, int w, int h, long now) {
        paint.setStrokeWidth(1.2f);
        int n = 13;
        float px = 0, py = 14;
        for (int i = 1; i <= n; i++) {
            float x = w * i / (float) n, k = 2f * i / n - 1, y = 14 + 20 * (1 - k * k);
            paint.setColor(0xccffffff);
            c.drawLine(px, py, x, y, paint);
            float mx = (px + x) / 2, my = (py + y) / 2, sway = (float) Math.sin(now % 6000 / 6000.0 * 2 * Math.PI + i) * 1.6f;
            flag.rewind();
            flag.moveTo(mx - 7, my); flag.lineTo(mx + 7, my); flag.lineTo(mx + sway, my + 15); flag.close();
            paint.setColor(COLORS[i % COLORS.length]);
            c.drawPath(flag, paint);
            px = x; py = y;
        }
        for (int i = 0; i < 34; i++) {
            float fall = 14000 + i * 577 % 7000, k = (now % 86400000 % (long) fall) / fall, at = (k + i * 0.618f) % 1;
            float x = (i * 83.7f + 9) % w + (float) Math.sin(at * 14 + i) * 7, y = at * h;
            paint.setColor(COLORS[i % COLORS.length] & 0xffffff | 0xd9000000);
            c.save();
            c.translate(x, y);
            c.rotate(at * 900 + i * 40);
            c.drawRect(-2.4f, -1.4f, 2.4f, 1.4f, paint);
            c.restore();
        }
    }

    private Party() {}
}
