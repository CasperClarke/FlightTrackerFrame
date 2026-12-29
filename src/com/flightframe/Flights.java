package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Asks FreeFlightMap about the one aircraft whose card is open: where its flight number went lately, and delays at US
 * airports. It needs no key, and allows 6 requests a minute per internet connection. Main thread only.
 */
final class Flights {
    private static final String BASE = "https://api.freeflightmap.com/v1/";
    private static final long LINGER_MS = 1000, AGAIN_MS = 60000, OLD_MS = 6 * 3600000, DELAYS_MS = 10 * 60000;

    private final Executor worker;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, History> known = new HashMap<>();  // By callsign.
    private final Map<String, Long> askedAt = new HashMap<>();
    private Map<String, String> delays = Collections.emptyMap();
    private long delaysAsked, delaysAt, restUntil, openSince;
    private String open = "";

    Flights(Executor worker, Runnable changed) { this.worker = worker; this.changed = changed; }

    /** null until it is known. */
    History history(String callsign) { return known.get(callsign); }

    /** What holds up flights to an airport, or "". */
    String delay(Airports.Airport a) {
        String s = a == null || !american(a) || SystemClock.elapsedRealtime() - delaysAt > 3 * DELAYS_MS ? null : delays.get(a.iata);
        return s == null ? "" : s;
    }

    private static boolean american(Airports.Airport a) {
        String c = a.code;
        return c.length() == 4 && (c.charAt(0) == 'K' || c.startsWith("PA") || c.startsWith("PH") || c.startsWith("PG") || c.startsWith("TJ"));
    }

    /** Called often, with the aircraft on the card or null. */
    void tick(Plane p, Route r) {
        long now = SystemClock.elapsedRealtime();
        if (p == null) { open = ""; return; }
        if (!p.callsign.equals(open)) { open = p.callsign; openSince = now; }
        if (now - openSince < LINGER_MS || now < restUntil || !Route.airline(p.callsign)) return;  // A quick look costs nothing.
        want(p.callsign);
        if (r != null && r.to != null && american(r.to) && (delaysAsked == 0 || now - delaysAsked > DELAYS_MS)) { delaysAsked = now; airports(); }
    }

    /** Asks where this number went, unless that was done lately. */
    void want(String callsign) {
        long now = SystemClock.elapsedRealtime();
        if (now < restUntil || !Route.airline(callsign)) return;
        Long asked = askedAt.get(callsign);
        if (asked != null && now - asked <= (known.containsKey(callsign) ? OLD_MS : AGAIN_MS)) return;
        if (askedAt.size() > 200) { askedAt.clear(); known.clear(); }
        askedAt.put(callsign, now);
        flight(callsign);
    }

    private void flight(final String callsign) {
        worker.execute(() -> {
            History h = null;
            try {
                h = History.read(Net.text(BASE + "routes/" + callsign));
            } catch (Net.HttpError e) {
                if (e.code == 404) h = new History();  // Not one it has seen.
                else rest(e.code);
            } catch (IOException | JSONException | RuntimeException e) {
                Log.i("FlightFrame", "history " + callsign + ": " + e);
            }
            final History found = h;
            if (found != null) main.post(() -> { known.put(callsign, found); changed.run(); });
        });
    }

    boolean resting() { return SystemClock.elapsedRealtime() < restUntil; }

    /** Refused: leave the service alone for a while. From any thread. */
    void rest(int code) {
        Log.i("FlightFrame", "FreeFlightMap: HTTP " + code);
        main.post(() -> restUntil = SystemClock.elapsedRealtime() + (code == 429 ? 60000 : 10 * 60000));
    }

    private void airports() {
        worker.execute(() -> {
            try {
                final Map<String, String> now = arriving(Net.text(BASE + "airports/delays"));
                main.post(() -> { delays = now; delaysAt = SystemClock.elapsedRealtime(); changed.run(); });
            } catch (Net.HttpError e) {
                rest(e.code);
            } catch (IOException | JSONException | RuntimeException e) {
                Log.i("FlightFrame", "airport delays: " + e);
            }
        });
    }

    /** By airport, what to say about flights on their way there. Late departures and closures don't concern those. */
    static Map<String, String> arriving(String json) throws JSONException {
        Map<String, String> out = new HashMap<>();
        JSONArray all = new JSONObject(json).getJSONArray("delays");
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.getJSONObject(i);
            String at = o.optString("airport"), kind = o.optString("kind"), label = o.optString("label"), detail = o.isNull("detail") ? "" : o.optString("detail");
            if (at.isEmpty() || label.isEmpty() || kind.startsWith("departure") || kind.contains("clos")) continue;
            out.put(at, at + ": " + label.toLowerCase(java.util.Locale.US) + (detail.isEmpty() ? "" : ", " + detail));
        }
        return out;
    }
}
