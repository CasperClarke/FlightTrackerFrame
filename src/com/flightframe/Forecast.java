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

/** Asks for the real weather at whatever is on the card, for its picture. Everything that wants to know asks here, so that the pauses between questions count for all. Main thread. */
final class Forecast {
    static final long SOON = 5 * 60000, OLD = 30 * 60000, REST = 15 * 60000;  // Between two questions, for the same place, and after one without an answer.
    private static final double HERE = 60, NEAR = 150;  // So far away an answer is as good as new, or better than none, in km.
    private static final int KEPT = 6;

    private static final class Known { double lat, lon; Skies.Now sky; }

    Ships.Source source = Net::small;
    private final Executor worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Known> known = new ArrayList<>();  // The newest one last.
    private long nextAt;
    private boolean asking;

    Forecast(Executor worker) { this.worker = worker; }

    /** The weather there as far as it is known, or null. If that is old or from too far away, it is asked for, and here with one of the next calls. */
    Skies.Now at(double lat, double lon, long now) {
        Known best = null;
        double least = NEAR;
        boolean good = false;
        for (Known k : known) {
            double km = Geo.km(k.lat, k.lon, lat, lon);
            if (km > NEAR || Math.abs(now - k.sky.at) > Skies.GOOD) continue;
            boolean fits = km < HERE && Math.abs(now - k.sky.at) < OLD;
            if (good && !fits || good == fits && km > least) continue;
            best = k; least = km; good = fits;
        }
        if (!good && !asking && SystemClock.elapsedRealtime() >= nextAt) ask(lat, lon, now);
        return best == null ? null : best.sky;
    }

    private void ask(double lat, double lon, long now) {
        asking = true;
        worker.execute(() -> {
            Skies.Now n = null;
            try { n = Skies.read(new String(source.get(Skies.url(lat, lon)), "UTF-8"), now); } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "sky: " + e); }
            final Skies.Now got = n;
            main.post(() -> {
                asking = false;
                nextAt = SystemClock.elapsedRealtime() + (got == null ? REST : known.isEmpty() ? 0 : SOON);
                if (got == null) return;
                Known k = new Known();
                k.lat = lat; k.lon = lon; k.sky = got;
                known.add(k);
                if (known.size() > KEPT) known.remove(0);
            });
        });
    }
}
