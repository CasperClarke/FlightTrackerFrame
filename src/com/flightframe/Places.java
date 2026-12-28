package com.flightframe;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Finds a home location from coordinates, an airport code, a ZIP code or a town. Blocking. */
final class Places {
    static final class Place {
        final String name;
        final double lat, lon;
        Place(String name, double lat, double lon) { this.name = name; this.lat = lat; this.lon = lon; }
    }

    static List<Place> search(String text) throws IOException {
        List<Place> out = new ArrayList<>();
        String q = text.trim();
        Matcher m = Pattern.compile("(-?\\d+(?:\\.\\d+)?)\\s*[, ]\\s*(-?\\d+(?:\\.\\d+)?)").matcher(q);
        if (m.matches()) {
            double lat = Double.parseDouble(m.group(1)), lon = Double.parseDouble(m.group(2));
            if (Math.abs(lat) <= 85 && Math.abs(lon) <= 180) out.add(new Place(String.format(Locale.US, "%.4f, %.4f", lat, lon), lat, lon));
            return out;
        }
        try {
            if (q.matches("[A-Za-z]{3,4}")) {
                try {
                    JSONObject a = new JSONObject(Net.text("https://api.freeairportdb.com/v1/airports/" + q.toUpperCase(Locale.US))).getJSONObject("data");
                    out.add(new Place(a.getString("name"), a.getDouble("latitude"), a.getDouble("longitude")));
                } catch (Net.HttpError | JSONException e) {
                    // Not an airport code. It may still be a town.
                }
            }
            // A US address line: "23220", "Richmond VA 23220" or "Richmond, VA 23220-1234". The ZIP says it all.
            Matcher zip = Pattern.compile("(.*?)[, ]*\\b(\\d{5})(?:-\\d{4})?").matcher(q);
            if (zip.matches()) {
                try {
                    JSONObject a = new JSONObject(Net.text("https://api.zippopotam.us/us/" + zip.group(2)));
                    JSONArray places = a.getJSONArray("places");
                    for (int i = 0; i < places.length(); i++) {
                        JSONObject o = places.getJSONObject(i);
                        out.add(new Place(o.getString("place name") + ", " + o.getString("state") + " " + zip.group(2),
                                o.getDouble("latitude"), o.getDouble("longitude")));
                    }
                } catch (IOException | JSONException e) {
                    // Not a US ZIP code, or the service is away. The town search below still has a go.
                }
                if (!zip.group(1).trim().isEmpty()) {
                    if (!out.isEmpty()) return out;
                    q = zip.group(1).trim();
                }
            }
            geocode(q, out);
            // "Springfield IL" finds nothing, "Springfield, IL" does.
            int space = q.lastIndexOf(' ');
            if (out.isEmpty() && q.indexOf(',') < 0 && space > 0) geocode(q.substring(0, space) + ", " + q.substring(space + 1), out);
            if (out.isEmpty() && q.indexOf(',') > 0) geocode(q.substring(0, q.indexOf(',')), out);
        } catch (JSONException e) {
            throw new IOException(e);
        }
        return out;
    }

    private static void geocode(String q, List<Place> out) throws IOException, JSONException {
        JSONArray a = new JSONObject(Net.text("https://geocoding-api.open-meteo.com/v1/search?count=5&language=en&format=json&name="
                + URLEncoder.encode(q, "UTF-8"))).optJSONArray("results");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            String region = o.optString("admin1"), country = o.optString("country_code");
            out.add(new Place(o.getString("name") + (region.isEmpty() ? "" : ", " + region) + (country.isEmpty() ? "" : ", " + country),
                    o.getDouble("latitude"), o.getDouble("longitude")));
        }
    }

    private Places() {}
}
