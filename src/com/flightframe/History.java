package com.flightframe;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Where a flight number really went in the last two days, from FreeFlightMap. It doesn't say anything about today's flight. */
final class History {
    String[][] ways = new String[0][];  // From and to, as codes that Airports knows.
    String from = "", to = "";          // The newest of its flights that has landed.
    double left, landed;                // Its times in Unix seconds; 0 without one.
    int late;                           // How many minutes behind its plan it was, as far as they know.

    static History read(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        History h = new History();
        JSONArray usual = o.optJSONArray("usual");
        java.util.List<String[]> all = new java.util.ArrayList<>();
        for (int i = 0; usual != null && i < usual.length(); i++) {
            JSONObject u = usual.getJSONObject(i);
            String a = code(u, "departure"), b = code(u, "destination");
            if (!a.isEmpty() && !b.isEmpty() && !a.equals(b)) all.add(new String[] {a, b});
        }
        h.ways = all.toArray(h.ways);
        JSONObject last = o.optJSONObject("latest");
        if (last == null || !"observed".equals(last.optString("arrival")) || last.optBoolean("diverted") || last.optBoolean("returnedToOrigin")) return h;
        double left = time(last, "started"), landed = time(last, "ended");
        if (left == 0 || landed <= left) return h;
        h.from = code(last, "departure");
        h.to = code(last, "destination");
        h.left = left;
        h.landed = landed;
        h.late = last.optInt("delayMinutes", 0);
        return h;
    }

    private static String code(JSONObject o, String key) { return o.isNull(key) ? "" : o.optString(key); }

    /** "2026-12-29T14:05:09.123Z" to Unix seconds; 0 when it isn't there. */
    private static double time(JSONObject o, String key) {
        String s = o.isNull(key) ? "" : o.optString(key);
        if (!s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}.*Z")) return 0;
        java.util.Calendar c = new java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC"), java.util.Locale.US);
        c.clear();
        c.set(number(s, 0, 4), number(s, 5, 7) - 1, number(s, 8, 10), number(s, 11, 13), number(s, 14, 16), number(s, 17, 19));
        return c.getTimeInMillis() / 1000.0;
    }

    private static int number(String s, int from, int to) { return Integer.parseInt(s.substring(from, to)); }
}
