package com.flightframe;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The directions of an airport's runways, and which one the wind favors. */
final class Runways {
    private static final int LONG_FT = 5000;
    private static final float LIGHT_KT = 4;  // With less wind any direction may be in use.

    private Runways() {}

    /** One direction in degrees for each runway, of the long ones if there are any. From aviationweather.gov. */
    static float[] read(String json) throws JSONException {
        JSONArray all = new JSONArray(json);
        JSONArray list = all.length() == 0 ? null : all.getJSONObject(0).optJSONArray("runways");
        float[] out = new float[list == null ? 0 : list.length()];
        for (int longest = LONG_FT; ; longest = 0) {
            int n = 0;
            for (int i = 0; i < out.length; i++) {
                JSONObject r = list.optJSONObject(i);
                if (r == null || r.isNull("alignment")) continue;
                double deg = r.optDouble("alignment");
                if (Double.isNaN(deg) || feet(r.optString("dimension")) < longest) continue;
                out[n++] = (float) deg;
            }
            if (n > 0 || longest == 0) return java.util.Arrays.copyOf(out, n);
        }
    }

    /** "12000x150" */
    private static int feet(String size) {
        try { return Integer.parseInt(size.substring(0, Math.max(0, size.indexOf('x')))); } catch (NumberFormatException e) { return 0; }
    }

    /** The direction to land in with this wind, or NaN when it doesn't say. Rather where there are several side by side. */
    static float into(float[] ways, float windDeg, float windKt) {
        if (ways == null || !(windKt >= LIGHT_KT) || Float.isNaN(windDeg)) return Float.NaN;
        float best = Float.NaN;
        double most = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 2 * ways.length; i++) {
            float way = (ways[i / 2] + (i % 2) * 180) % 360;
            int beside = 0;
            for (float o : ways) {
                double off = Math.abs((o - way + 540) % 180);  // The other way round is the same runway.
                if (Math.min(off, 180 - off) <= 12) beside++;
            }
            double good = 4 * Math.min(3, beside) + windKt * Math.cos(Math.toRadians(way - windDeg));
            if (good > most + 0.01) { most = good; best = way; }
        }
        return best;
    }
}
