package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.json.JSONException;

/**
 * The real weather at whatever is on the card, for its picture. Everything that wants to know asks here, so that the limits count for all. What falls is taken from
 * the radar where the map shows it, so that card and map never say different things; the rest, and what falls elsewhere, is Open-Meteo's. Main thread.
 */
final class Forecast {
    private static final long OLD = 30 * 60000, GAP = 2000, FAILED = 2 * 60000, REST = 15 * 60000;  // For the same place, between two questions, after the first one without an answer, and at most.
    static final int AN_HOUR = 20;  // Open-Meteo allows 10,000 questions a day to everybody behind one connection, and the waves and time zones are asked there too.
    // So far away an answer counts, in km. Not farther: it can snow on a mountain and be 15 degrees at the airport 60 km from it.
    private static final double HERE = 20, WIDE = 130, CLOUDS = 50, SOON = 0.6;  // For what is high above the weather, for the clouds alone, and the share of it from where on a new one is asked for.
    private static final int KEPT = 6;

    private static final class Known { double lat, lon; Skies.Now sky, dry; }

    /** What the radar on the map shows at a place. */
    interface Echo { int at(double lat, double lon); }

    Ships.Source source = Net::small;
    Echo radar = (lat, lon) -> Weather.UNKNOWN;
    private final Executor worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Known> known = new ArrayList<>();  // The newest one last.
    private final long[] asked = new long[AN_HOUR];
    private int asks, answers;
    private long nextAt, rest = FAILED;
    private boolean asking;

    Forecast(Executor worker) { this.worker = worker; java.util.Arrays.fill(asked, -3600000); }

    private Skies.Now fair, pale;

    /** While nothing is known: a few clouds, and a pale sky as long as the answer is on its way. A clear one would look as if it were known to be clear. */
    private Skies.Now known(Skies.Now n, long now) {
        if (n != null) return n;
        if (fair == null || Math.abs(now - fair.at) > OLD) {
            fair = new Skies.Now(Skies.DRY, 0, 0.4f, 0, 0, Float.NaN, now);
            pale = new Skies.Now(Skies.DRY, 0, 0.8f, 0, 0, Float.NaN, now);
        }
        return rest == FAILED && asks - answers > 0 | SystemClock.elapsedRealtime() < nextAt ? pale : fair;
    }

    /** Whether that is only what stands in for an answer. */
    boolean guess(Skies.Now n) { return n != null && (n == fair || n == pale); }

    /** The weather there as far as it is known. If that is old or from too far away, it is asked for, and here with one of the next calls. */
    Skies.Now at(double lat, double lon, long now) { return known(seen(said(lat, lon, now, HERE), lat, lon, now), now); }

    /** The same for something high above, where only the clouds below matter. */
    Skies.Now below(double lat, double lon, long now) { return known(said(lat, lon, now, WIDE), now); }

    private Skies.Now said(double lat, double lon, long now, double reach) {
        Known best = null;
        double least = Math.max(reach, CLOUDS);
        for (Known k : known) {
            if (Math.abs(now - k.sky.at) > Skies.GOOD) continue;
            double km = Geo.km(k.lat, k.lon, lat, lon);
            if (km <= least) { best = k; least = km; }
        }
        if ((best == null || least > reach * SOON || Math.abs(now - best.sky.at) > OLD) && !asking) {
            long at = SystemClock.elapsedRealtime();
            if (at >= nextAt && at - asked[asks % AN_HOUR] >= 3600000) ask(lat, lon, now);
        }
        return best == null ? null : least <= reach ? best.sky : best.dry;
    }

    private void ask(double lat, double lon, long now) {
        asking = true;
        asked[asks++ % AN_HOUR] = SystemClock.elapsedRealtime();
        worker.execute(() -> {
            Skies.Now n = null;
            boolean no = false;
            try { n = Skies.read(new String(source.get(Skies.url(lat, lon)), "UTF-8"), now); } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "sky: " + e); no = e instanceof Net.HttpError; }
            final Skies.Now got = n;
            final boolean refused = no;
            main.post(() -> {
                asking = false;
                answers++;
                nextAt = SystemClock.elapsedRealtime() + (got != null ? GAP : refused ? REST : rest);
                rest = got != null ? FAILED : Math.min(REST, rest * 2);
                if (got == null) return;
                Known k = new Known();
                k.lat = lat; k.lon = lon; k.sky = got; k.dry = got.dry();
                for (int i = known.size() - 1; i >= 0; i--) if (Geo.km(known.get(i).lat, known.get(i).lon, lat, lon) < HERE * SOON) known.remove(i);  // The newer one is the better one.
                known.add(k);
                if (known.size() > KEPT) known.remove(0);
            });
        });
    }

    private static final long LOOK_MS = 2000, KEEP_MS = 10 * 60000;  // So often the radar is looked at, and so long what it showed counts while its next picture is loading.
    private double echoLat, echoLon;
    private long lookedAt, echoAt;
    private int echo = Weather.UNKNOWN;
    private Skies.Now of, mixed;
    private int mixedEcho = Weather.UNKNOWN;

    private Skies.Now seen(Skies.Now said, double lat, double lon, long now) {
        long time = SystemClock.elapsedRealtime();
        boolean moved = Geo.km(lat, lon, echoLat, echoLon) > HERE;
        if (moved || time - lookedAt >= LOOK_MS || lookedAt == 0) {
            lookedAt = time;
            int e = radar.at(lat, lon);
            if (e != Weather.UNKNOWN || moved || time - echoAt > KEEP_MS) { echo = e; echoAt = time; echoLat = lat; echoLon = lon; }
        }
        if (echo == Weather.UNKNOWN) return said;
        if (said != of || echo != mixedEcho || mixed == null || Math.abs(now - mixed.at) > OLD) { of = said; mixedEcho = echo; mixed = Skies.seen(said, echo, now); }
        return mixed;
    }
}
