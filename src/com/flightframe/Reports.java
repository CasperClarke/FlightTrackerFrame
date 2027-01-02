package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import org.json.JSONException;

/**
 * The weather at the airport whose card is open, from the US government's aviation weather service, which has the
 * reports of the whole world and needs no key. FreeFlightMap stands in when that doesn't answer. Main thread only.
 */
final class Reports {
    private static final long EVERY_MS = 15 * 60000, AGAIN_MS = 2 * 60000;
    private static final Report NONE = new Report();
    private final Flights flights;  // Shares its limit on requests to FreeFlightMap.
    private final Executor worker;
    private final Pressure pressure;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Report> known = new HashMap<>();
    private final Map<String, Long> dueAt = new HashMap<>();
    private final Map<String, float[]> runways = new HashMap<>();  // Empty: asked for, or there are none.
    int version;

    Reports(Flights flights, Executor worker, Pressure pressure) { this.flights = flights; this.worker = worker; this.pressure = pressure; }

    /** What to say, in two lines; the second may be empty. */
    String[] of(Airports.Airport a, boolean miles) {
        Report r = known.get(a.code);
        if (station(a) == null || r == NONE || r != null && r.old(System.currentTimeMillis())) return new String[] {"No weather report here", ""};
        if (r == null) return new String[] {dueAt.containsKey(a.code) && dueAt.get(a.code) < 0 ? "The weather can't be had just now" : "Looking up the weather\u2026", ""};
        return new String[] {r.first(miles), r.second(miles)};
    }

    /** When the one shown was measured, in clock milliseconds, or 0. */
    long at(Airports.Airport a) {
        Report r = known.get(a.code);
        return r == null || r == NONE || r.old(System.currentTimeMillis()) ? 0 : r.at;
    }

    /** What weather services call this airport, or null for a field that can't have a station. Small American ones are listed without the K. */
    static String station(Airports.Airport a) {
        String c = a.code;
        if (c.matches("[A-Z]{4}|K[A-Z0-9]{3}")) return c;
        return c.matches("[A-Z0-9]{3}") && a.lat > 24 && a.lat < 50 && a.lon > -125 && a.lon < -66 ? "K" + c : null;
    }

    /** Called often, with the airport whose card is open or null. */
    void tick(Airports.Airport a) {
        if (a == null) return;
        String station = station(a);
        long now = SystemClock.elapsedRealtime();
        Long due = dueAt.get(a.code);
        if (station == null || due != null && now < Math.abs(due)) return;
        if (known.size() > 100) { known.clear(); dueAt.clear(); runways.clear(); }
        dueAt.put(a.code, now + AGAIN_MS);
        float[] ways = runways.get(a.code);
        if (ways != null && ways.length == 0) runways.remove(a.code);  // Perhaps they can be had this time.
        ask(a, station);
    }

    /**
     * The direction landings should have at this airport with the wind there, or NaN while that isn't known. On 145 landings at
     * 19 airports it was right 103 times, wrong 21 times, and the wind was too light 21 times.
     */
    float landing(Airports.Airport a) {
        String station = station(a);
        if (station == null) return Float.NaN;
        tick(a);
        if (!runways.containsKey(a.code)) { runways.put(a.code, new float[0]); askRunways(a.code, station); }
        Report r = known.get(a.code);
        return r == null || r == NONE || r.old(System.currentTimeMillis()) ? Float.NaN : Runways.into(runways.get(a.code), r.windDeg, r.windKt);
    }

    private void askRunways(final String code, final String station) {
        worker.execute(() -> {
            try {
                final float[] found = Runways.read(Net.text("https://aviationweather.gov/api/data/airport?format=json&ids=" + station));
                main.post(() -> runways.put(code, found));
            } catch (IOException | JSONException | RuntimeException e) {
                Log.i("FlightFrame", "runways of " + station + ": " + e);
            }
        });
    }

    private void ask(final Airports.Airport a, final String station) {
        final String code = a.code;
        worker.execute(() -> {
            Report r = null;
            boolean told = false;
            try {
                r = Report.government(Net.text("https://aviationweather.gov/api/data/metar?format=json&ids=" + station));
                told = true;
            } catch (Net.HttpError e) {
                told = e.code == 204;  // There is none.
                if (!told) Log.i("FlightFrame", "weather at " + station + ": " + e);
            } catch (IOException | JSONException | RuntimeException e) {
                Log.i("FlightFrame", "weather at " + station + ": " + e);
            }
            if (!told && !flights.resting()) {
                try {
                    r = Report.freeFlight(Net.text("https://api.freeflightmap.com/v1/airports/" + station + "/weather"));
                    told = r != null;  // It has fewer stations.
                } catch (Net.HttpError e) {
                    if (e.code != 404) flights.rest(e.code);
                } catch (IOException | JSONException | RuntimeException e) {
                    Log.i("FlightFrame", "weather at " + station + ": " + e);
                }
            }
            final Report found = r;
            final boolean sure = told;
            main.post(() -> {
                version++;
                long now = SystemClock.elapsedRealtime();
                if (found != null && !found.old(System.currentTimeMillis())) pressure.report(a, found.hPa, now);
                if (sure) known.put(code, found == null ? NONE : found);
                dueAt.put(code, sure ? now + EVERY_MS : -(now + AGAIN_MS));  // Below 0: the last try came to nothing.
            });
        });
    }
}
