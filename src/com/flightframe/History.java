package com.flightframe;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Where a flight number really went in the last two days, from FreeFlightMap. It doesn't say anything about today's flight. */
final class History {
    String[][] ways = new String[0][];  // From and to, as codes that Airports knows.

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
        return h;
    }

    private static String code(JSONObject o, String key) { return o.isNull(key) ? "" : o.optString(key); }
}
