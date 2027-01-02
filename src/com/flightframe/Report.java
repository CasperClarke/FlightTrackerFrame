package com.flightframe;

import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The weather an airport has reported, in words. Numbers are NaN when they weren't given. */
final class Report {
    static final long OLD_MS = 3 * 3600000;
    long at;                 // When it was measured, in clock milliseconds.
    float tempC = Float.NaN, windKt = Float.NaN, gustKt = Float.NaN, windDeg = Float.NaN, seesMi = Float.NaN, hPa = Float.NaN;  // windDeg: NaN while it keeps turning.
    String weather = "";     // As in the report: "-RA BR".
    String cover = "";       // Of the lowest layer that hides the sky, else of the densest.
    float baseFt = Float.NaN;

    /** From aviationweather.gov, or null when there is none. */
    static Report government(String json) throws JSONException {
        JSONArray all = new JSONArray(json);
        if (all.length() == 0) return null;
        JSONObject o = all.getJSONObject(0);
        Report r = new Report();
        r.at = o.optLong("obsTime") * 1000;
        if (r.at == 0) r.at = Landings.time(o, "reportTime");
        r.tempC = number(o, "temp"); r.windKt = number(o, "wspd"); r.gustKt = number(o, "wgst"); r.windDeg = number(o, "wdir");
        r.seesMi = number(o, "visib");
        r.hPa = number(o, "altim");
        r.weather = o.isNull("wxString") ? "" : o.optString("wxString");
        r.clouds(o.optJSONArray("clouds"), "base");
        return r;
    }

    /** From FreeFlightMap, or null when it has none for this airport. */
    static Report freeFlight(String json) throws JSONException {
        JSONObject o = new JSONObject(json).optJSONObject("observation");
        if (o == null) return null;
        Report r = new Report();
        r.at = Landings.time(o, "observed");
        r.tempC = number(o, "tempC"); r.windKt = number(o, "windKt"); r.gustKt = number(o, "gustKt"); r.windDeg = number(o, "windDir");
        r.seesMi = number(o, "visibilityMi");
        r.weather = o.isNull("weather") ? "" : o.optString("weather");
        r.clouds(o.optJSONArray("clouds"), "baseFt");
        return r;
    }

    /** "10+" counts as 10, "VRB" as unknown. */
    private static float number(JSONObject o, String key) {
        if (o.isNull(key)) return Float.NaN;
        try { return Float.parseFloat(o.optString(key).replace("+", "")); } catch (NumberFormatException e) { return Float.NaN; }
    }

    private static int dense(String c) { return c.equals("OVX") || c.equals("VV") ? 5 : c.equals("OVC") ? 4 : c.equals("BKN") ? 3 : c.equals("SCT") ? 2 : c.equals("FEW") ? 1 : 0; }

    private void clouds(JSONArray all, String base) {
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            String c = o.optString("cover");
            if (dense(cover) >= 3 || !cover.isEmpty() && dense(c) <= dense(cover)) continue;  // They come lowest first.
            cover = c;
            baseFt = number(o, base);
        }
    }

    boolean old(long now) { return now - at > OLD_MS; }

    /** "46°F · Light rain", with how far one can see when that isn't far. */
    String first(boolean miles) {
        String s = Float.isNaN(tempC) ? "" : miles ? Math.round(tempC * 9 / 5 + 32) + "\u00b0F" : Math.round(tempC) + "\u00b0C";
        String now = words(weather);
        if (now.isEmpty()) now = sky();
        s += s.isEmpty() || now.isEmpty() ? now : " \u00b7 " + now;
        if (!(seesMi < 5)) return s;
        float far = miles ? seesMi : seesMi * 1.609344f;
        String sees = far >= 3 ? String.valueOf(Math.round(far)) : far < 0.95f ? String.format(Locale.US, "%.1f", Math.max(0.1f, far)) : String.format(Locale.US, "%.1f", far).replace(".0", "");
        return s + (s.isEmpty() ? "Visibility " : ", visibility ") + sees + (miles ? " mi" : " km");
    }

    /** "Wind NW 12 mph, gusts 22 · Overcast at 1,200 ft" */
    String second(boolean miles) {
        String s = "";
        if (!Float.isNaN(windKt)) {
            float k = miles ? 1.15078f : 1.852f;
            s = windKt < 1 ? "No wind" : "Wind " + (Float.isNaN(windDeg) ? "" : Geo.compass(windDeg) + " ") + Math.round(windKt * k) + (miles ? " mph" : " km/h") + (gustKt > windKt ? ", gusts " + Math.round(gustKt * k) : "");
        }
        // Clouds are given in feet everywhere, like altitudes.
        String above = dense(cover) >= 3 && !Float.isNaN(baseFt) ? sky() + String.format(Locale.US, " at %,.0f ft", baseFt) : words(weather).isEmpty() ? "" : sky();
        return s + (s.isEmpty() || above.isEmpty() ? "" : " \u00b7 ") + above;
    }

    private String sky() {
        if (cover.isEmpty()) return "";
        switch (dense(cover)) {
            case 5: return "Sky hidden";
            case 4: return "Overcast";
            case 3: return "Mostly cloudy";
            case 2: return "Partly cloudy";
            case 1: return "A few clouds";
            default: return "Clear";
        }
    }

    private static final String[][] SORTS = {{"DZ", "drizzle"}, {"RA", "rain"}, {"SN", "snow"}, {"SG", "snow grains"}, {"IC", "ice crystals"}, {"PL", "ice pellets"}, {"GR", "hail"}, {"GS", "small hail"}, {"UP", "rain or snow"},
            {"BR", "mist"}, {"FG", "fog"}, {"FU", "smoke"}, {"VA", "volcanic ash"}, {"DU", "dust"}, {"SA", "sand"}, {"HZ", "haze"}, {"PY", "spray"}, {"PO", "dust whirls"}, {"SQ", "squalls"}, {"FC", "funnel cloud"}, {"SS", "sandstorm"}, {"DS", "dust storm"}};

    /** "-SHRA BR" is "Light rain showers, mist". The two that come first are enough. */
    static String words(String report) {
        StringBuilder out = new StringBuilder();
        int n = 0;
        for (String one : report.trim().split("\\s+")) {
            String s = part(one);
            if (s.isEmpty() || n == 2) continue;
            out.append(n++ == 0 ? "" : ", ").append(s);
        }
        if (out.length() > 0) out.setCharAt(0, Character.toUpperCase(out.charAt(0)));
        return out.toString();
    }

    private static String part(String one) {
        String s = one, how = "";
        if (s.startsWith("-")) how = "light "; else if (s.startsWith("+")) how = "heavy ";
        s = s.replaceAll("[^A-Z]", "");
        boolean near = s.startsWith("VC");
        if (near) s = s.substring(2);
        String kind = "", rest = s;
        for (String k : new String[] {"SH", "TS", "FZ", "BL", "DR", "MI", "BC", "PR"}) if (s.startsWith(k)) { kind = k; rest = s.substring(2); }
        StringBuilder what = new StringBuilder();
        for (int i = 0; i + 1 < rest.length(); i += 2) for (String[] k : SORTS) if (rest.startsWith(k[0], i)) what.append(what.length() == 0 ? "" : " and ").append(k[1]);
        String w = what.toString(), all;
        switch (kind) {
            case "TS": all = w.isEmpty() ? "thunderstorm" : "thunderstorm with " + how + w; break;
            case "SH": all = w.isEmpty() ? "showers" : how + w + " showers"; break;
            case "": all = w.isEmpty() ? "" : how + w; break;
            default: all = w.isEmpty() ? "" : how + (kind.equals("FZ") ? "freezing " : kind.equals("BL") ? "blowing " : kind.equals("DR") ? "drifting " : kind.equals("MI") ? "shallow " : "patchy ") + w;
        }
        return all.isEmpty() || !near ? all : all + " nearby";
    }
}
