package com.flightframe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Interstates and major roads of the United States, as lines on the map. Part of MapView, in the same units. They come with the app
 * (assets/roads.txt, tools/make_roads.py), so nothing is asked for. Main thread only, but for the reading.
 *
 * Placing points on the screen is what costs time here. So a road is cut into short pieces, of which most are off the screen, from farther away only
 * every so many points are used, and while the map stands still, which it does nearly all day, they stay as placed.
 */
final class Roads {
    private static final float GONE = MapView.GONE;
    static final float FROM = 5, OTHERS = 8.25f;         // Zooms from which on there are interstates, and the other major roads.
    private static final int LONG = 48;                   // Points in a piece.
    private static final float[] APART = {0, 1, 4, 15};   // Km between points, from near to very far. Roads shorter than that are left out.
    private static final float[] BELOW = {99, 9, 7, 5.8f};  // And below which zoom these are enough.
    private static final int BIG = 0xf3d58a, SMALL = 0xe9dfca, EDGE = 0x1b2422;  // Pale: aircraft, trains and their lines go over them.

    /** Part of a road, at one of the three distances. */
    static final class Piece {
        final boolean big;
        final float[] x, y;                               // As in Geo. Good to 3 m.
        float west = 9, east = -9, north = 9, south = -9;
        Piece(boolean big, float[] x, float[] y) {
            this.big = big; this.x = x; this.y = y;
            for (float v : x) { west = Math.min(west, v); east = Math.max(east, v); }
            for (float v : y) { north = Math.min(north, v); south = Math.max(south, v); }
        }
    }

    /** Lines as placed on the screen, for Canvas.drawLines, and for which position of the map. */
    private static final class Lines {
        float[] at = new float[0];
        float w, h;
        int n, view = -1;
        Ground.Strip kept;                                // And as they were drawn.
    }

    private final MapView m;
    private final Context context;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<List<Piece>> all;                        // By distance. Null while they aren't needed.
    private boolean loading, shown;
    private long loadAt;
    private final Lines big = new Lines(), small = new Lines();
    int drawn;                                            // Lines in the last drawing, for tests.

    Roads(Context context, MapView m) { this.context = context.getApplicationContext(); this.m = m; }

    boolean on() { return m.prefs.roads && m.prefs.hasHome; }
    String credit() { return shown ? ", US Census Bureau" : ""; }

    /** Reads what make_roads.py wrote: one list for each distance. */
    static List<List<Piece>> read(InputStream in) throws IOException {
        List<List<Piece>> out = new ArrayList<>();
        for (int i = 0; i < APART.length; i++) out.add(new ArrayList<>());
        Geo.Rows rows = new Geo.Rows();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"), 65536);
        for (String l; (l = r.readLine()) != null; ) {
            if (!l.startsWith("R\t")) continue;
            boolean big = l.charAt(2) == 'I';
            double[][] at = City.points(l.substring(4), rows);
            for (int i = 0; i < APART.length; i++) if ((big || BELOW[i] > OTHERS) && (i == 0 || length(at) > APART[i])) cut(out.get(i), big, at[0], at[1], APART[i]);
        }
        if (out.get(0).isEmpty()) throw new IOException("no roads");
        return out;
    }

    /** From end to end, in km. */
    private static double length(double[][] at) { int n = at[0].length - 1; return Math.hypot(at[0][n] - at[0][0], at[1][n] - at[1][0]) * Rails.kmPerWorld(at[1][0]); }

    /** Leaves out points closer together than this, and cuts the rest into pieces that share their ends. */
    private static void cut(List<Piece> to, boolean big, double[] x, double[] y, float km) {
        float[] px = new float[x.length], py = new float[x.length];
        int n = 0;
        double apart = km / Rails.kmPerWorld(y[0]), lx = 9, ly = 9;
        for (int i = 0; i < x.length; i++) {
            if (i > 0 && i < x.length - 1 && Math.abs(x[i] - lx) + Math.abs(y[i] - ly) < apart) continue;
            px[n] = (float) (lx = x[i]); py[n++] = (float) (ly = y[i]);
        }
        for (int a = 0; a < n - 1; a += LONG - 1) { int b = Math.min(n, a + LONG); to.add(new Piece(big, java.util.Arrays.copyOfRange(px, a, b), java.util.Arrays.copyOfRange(py, a, b))); }
    }

    private void load() {
        loading = true;
        Easel.beside("roads").newThread(() -> {  // A thread of its own, once: behind the trains' they would hold up every train for seconds.
            List<List<Piece>> got = null;
            long began = SystemClock.elapsedRealtime();
            try (InputStream in = context.getAssets().open("roads.txt")) { got = read(in); Log.i("FlightFrame", got.get(0).size() + " pieces of road in " + (SystemClock.elapsedRealtime() - began) + " ms"); } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "roads", e); }
            final List<List<Piece>> r = got;
            m.post(() -> {
                loading = false;
                if (r == null) loadAt = SystemClock.elapsedRealtime() + 10 * 60000;
                if (on()) { all = r; big.view = small.view = -1; m.refresh(); }
            });
        }).start();
    }

    void draw(Canvas c) {
        drawn = 0;
        shown = false;
        if (!on()) { all = null; big.at = small.at = new float[0]; big.kept = small.kept = null; big.view = small.view = -1; return; }
        double zoom = Math.log(m.scale() / Geo.TILE) / Math.log(2);
        if (zoom < FROM) return;
        if (all == null) { if (!loading && SystemClock.elapsedRealtime() >= loadAt) load(); return; }
        int far = 0;
        while (far + 1 < BELOW.length && zoom < BELOW[far + 1]) far++;
        float seen = (float) Math.min(1, (zoom - FROM) * 2), thick = zoom < 7 ? 1.3f : zoom < 9 ? 1.8f : zoom < 11 ? 2.4f : 3.2f;
        if (zoom >= OTHERS) lines(c, all.get(far), false, thick * 0.65f, (int) (Math.min(1, (zoom - OTHERS) * 2) * 0x88) << 24 | SMALL, 0);
        lines(c, all.get(far), true, thick, (int) (seen * 0xc0) << 24 | BIG, zoom < 8 ? 0 : 0x80000000 | EDGE);
    }

    /** edge: a darker line below it, a little wider, or 0. */
    private void lines(Canvas c, List<Piece> from, boolean isBig, float thick, int color, int edge) {
        Lines l = isBig ? big : small;
        boolean moved = l.view != m.view() || l.w != m.w || l.h != m.h;
        if (moved) { place(l, from, isBig); l.kept = null; }
        if (l.n == 0) return;
        shown = true;
        drawn += l.n / 4;
        if (Ground.again(c, l.kept)) return;
        int mark = Ground.mark(c);
        paint.setStyle(Paint.Style.STROKE);
        if (edge != 0) { paint.setStrokeWidth(thick + 1.6f); paint.setColor(edge); c.drawLines(l.at, 0, l.n, paint); }
        paint.setStrokeWidth(thick);
        paint.setColor(color);
        c.drawLines(l.at, 0, l.n, paint);
        paint.setStyle(Paint.Style.FILL);
        if (!moved) l.kept = Ground.strip(c, mark);
    }

    private void place(Lines l, List<Piece> from, boolean isBig) {
        l.view = m.view(); l.w = m.w; l.h = m.h;
        double scale = m.scale(), x = Geo.x(m.centerLon()), y = Geo.y(m.centerLat()), wide = m.w / scale / 2, high = m.h / scale / 2;
        if (scale < Geo.TILE * 64) { wide *= 1.5; high *= 1.5; }  // A globe shows more at its edges.
        float[] line = l.at;
        int n = 0;
        for (Piece p : from) {
            if (p.big != isBig || y + high < p.north || y - high > p.south) continue;
            if ((x + wide < p.west || x - wide > p.east) && (x + 1 + wide < p.west || x + 1 - wide > p.east) && (x - 1 + wide < p.west || x - 1 - wide > p.east)) continue;  // Also where the map shows both sides of the date line.
            int last = p.x.length - 1;
            if (n + 4 * last > line.length) line = java.util.Arrays.copyOf(line, 2 * line.length + 4 * last);
            float ax = m.sx(p.x[0], p.y[0]), ay = m.sy(p.x[0], p.y[0]);
            for (int i = 1; i <= last; i++) {
                float bx = m.sx(p.x[i], p.y[i]), by = m.sy(p.x[i], p.y[i]);
                if (ax == GONE || bx == GONE) { ax = bx; ay = by; continue; }
                if (i < last && Math.abs(bx - ax) + Math.abs(by - ay) < 5) continue;  // Nobody sees a bend that small.
                if (Math.max(ax, bx) > -8 && Math.min(ax, bx) < m.w + 8 && Math.max(ay, by) > -8 && Math.min(ay, by) < m.h + 8) { line[n++] = ax; line[n++] = ay; line[n++] = bx; line[n++] = by; }
                ax = bx; ay = by;
            }
        }
        l.at = line; l.n = n;
    }
}
