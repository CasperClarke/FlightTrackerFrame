package com.flightframe;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Everything the frame remembers. */
final class Prefs {
    static final int MAX_TAILS = 8, MAX_AIRPORTS = 4, MAX_TRIPS = 4;
    final SharedPreferences store;
    boolean hasHome, miles, autoFollow, nearOnly, nightDim, nightMap, weather, airportAlerts, autoUpdate;
    double homeLat, homeLon;
    float homeZoom, brightness;  // Brightness from 0 to 1 as the eye sees it, or -1 to leave it to the system.
    String homeName;
    int look;                    // How aircraft are drawn on the map.
    static final int RIMMED = 0, PAINTED = 1, CLASSIC = 2;
    String landings;             // Where watched tails last landed, as Landings packs it.
    final List<String> tails = new ArrayList<>(), airports = new ArrayList<>();
    final List<Trip> trips = new ArrayList<>();  // Flights that were looked up, the newest first.

    Prefs(Context c) {
        store = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        homeLat = Double.longBitsToDouble(store.getLong("lat", 0));
        homeLon = Double.longBitsToDouble(store.getLong("lon", 0));
        hasHome = store.contains("lat");
        homeName = store.getString("name", "");
        homeZoom = store.getFloat("zoom", 8.6f);
        brightness = store.getFloat("brightness", -1);
        miles = store.getBoolean("miles", true);
        autoFollow = store.getBoolean("autoFollow", true);
        nearOnly = store.getBoolean("nearOnly", false);
        nightDim = store.getBoolean("nightDim", true);
        nightMap = store.getBoolean("nightMap", true);
        weather = store.getBoolean("weather", true);
        airportAlerts = store.getBoolean("airportAlerts", true);
        autoUpdate = store.getBoolean("autoUpdate", true);
        for (String t : store.getString("trips", "").split(",")) {
            Trip trip = Trip.unpack(t);
            if (trip != null) trips.add(trip);
        }
        landings = store.getString("landings", "");
        look = store.getInt("look", RIMMED);
        for (String a : store.getString("airports", "").split(",")) if (!a.isEmpty()) airports.add(a);
        for (String t : store.getString("tails", "").split(",")) if (!t.isEmpty()) tails.add(t);
    }

    void save() {
        List<String> flights = new ArrayList<>();
        for (Trip t : trips) flights.add(t.pack());
        SharedPreferences.Editor e = store.edit();
        if (hasHome) e.putLong("lat", Double.doubleToLongBits(homeLat)).putLong("lon", Double.doubleToLongBits(homeLon));
        e.putString("name", homeName).putFloat("zoom", homeZoom).putFloat("brightness", brightness).putBoolean("miles", miles).putBoolean("autoFollow", autoFollow)
                .putBoolean("nearOnly", nearOnly).putBoolean("nightDim", nightDim).putBoolean("airportAlerts", airportAlerts).putBoolean("nightMap", nightMap).putBoolean("weather", weather).putBoolean("autoUpdate", autoUpdate).putInt("look", look)
                .putString("tails", android.text.TextUtils.join(",", tails)).putString("airports", android.text.TextUtils.join(",", airports)).putString("landings", landings).putString("trips", android.text.TextUtils.join(",", flights)).apply();
    }

    void setHome(double lat, double lon, String name) {
        homeLat = lat; homeLon = lon; homeName = name; hasHome = true;
        save();
    }

    /** "n123ab " becomes "N123AB"; null when it can't be a registration. */
    static String cleanTail(String text) {
        String t = text.trim().toUpperCase(Locale.US);
        return t.matches("[A-Z0-9][A-Z0-9-]{1,8}") && !t.endsWith("-") ? t : null;
    }

    static boolean sameTail(String a, String b) { return a.replace("-", "").equalsIgnoreCase(b.replace("-", "")); }

    boolean watches(String reg) {
        for (String t : tails) if (sameTail(t, reg)) return true;
        return false;
    }

    String distance(double km) {
        double v = miles ? km * 0.621371 : km;
        return String.format(Locale.US, v < 10 ? "%.1f %s" : "%,.0f %s", v, miles ? "mi" : "km");
    }
}
