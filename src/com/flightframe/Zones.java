package com.flightframe;

import android.app.AlarmManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The frame's time zone: the one of its location, or one picked in Settings. An old Android also has old rules for when
 * clocks change (Mexico gave that up in 2022), so once a day the service is asked how far the zone is from UTC, and where
 * Android has that wrong a zone that is right today stands in.
 */
final class Zones {
    private static final long HOUR = 3600000L, DAY = 24 * HOUR, AGAIN_MS = 10 * 60000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean asking;
    private static long retryAt;
    private static String failed = "";  // What the last question that got no answer was about.

    /** Those to pick from: the zone, and what it is called here. */
    static final String[][] ALL = {
        {"America/New_York", "Eastern"}, {"America/Chicago", "Central"}, {"America/Denver", "Mountain"}, {"America/Phoenix", "Arizona"},
        {"America/Los_Angeles", "Pacific"}, {"America/Anchorage", "Alaska"}, {"Pacific/Honolulu", "Hawaii"}, {"America/Puerto_Rico", "Puerto Rico"},
        {"America/Halifax", "Halifax"}, {"America/St_Johns", "St. John's"}, {"America/Mexico_City", "Mexico City"}, {"America/Bogota", "Bogot\u00e1"},
        {"America/Lima", "Lima"}, {"America/Santiago", "Santiago"}, {"America/Sao_Paulo", "S\u00e3o Paulo"}, {"America/Argentina/Buenos_Aires", "Buenos Aires"},
        {"Atlantic/Reykjavik", "Reykjavik"}, {"Europe/London", "London"}, {"Europe/Dublin", "Dublin"}, {"Europe/Lisbon", "Lisbon"},
        {"Europe/Paris", "Paris"}, {"Europe/Madrid", "Madrid"}, {"Europe/Amsterdam", "Amsterdam"}, {"Europe/Berlin", "Berlin"}, {"Europe/Rome", "Rome"},
        {"Europe/Stockholm", "Stockholm"}, {"Europe/Warsaw", "Warsaw"}, {"Europe/Athens", "Athens"}, {"Europe/Helsinki", "Helsinki"},
        {"Europe/Istanbul", "Istanbul"}, {"Europe/Moscow", "Moscow"}, {"Africa/Lagos", "Lagos"}, {"Africa/Cairo", "Cairo"},
        {"Africa/Johannesburg", "Johannesburg"}, {"Africa/Nairobi", "Nairobi"}, {"Asia/Dubai", "Dubai"}, {"Asia/Karachi", "Karachi"},
        {"Asia/Kolkata", "India"}, {"Asia/Dhaka", "Dhaka"}, {"Asia/Bangkok", "Bangkok"}, {"Asia/Singapore", "Singapore"}, {"Asia/Hong_Kong", "Hong Kong"},
        {"Asia/Shanghai", "China"}, {"Asia/Manila", "Manila"}, {"Asia/Seoul", "Seoul"}, {"Asia/Tokyo", "Tokyo"}, {"Australia/Perth", "Perth"},
        {"Australia/Adelaide", "Adelaide"}, {"Australia/Brisbane", "Brisbane"}, {"Australia/Sydney", "Sydney"}, {"Pacific/Auckland", "Auckland"}};

    /** "Chicago" for America/Chicago, "Central" where the list has a name for it. */
    static String name(String zone) {
        for (String[] z : ALL) if (z[0].equals(zone)) return z[1];
        return zone.substring(zone.lastIndexOf('/') + 1).replace('_', ' ');
    }

    /** What the answer has to be about. */
    private static String about(Prefs p) {
        return !p.zone.isEmpty() ? p.zone : p.hasHome ? String.format(Locale.US, "%.2f,%.2f", p.homeLat, p.homeLon) : "";
    }

    /** A stand-in is only right until the clocks change somewhere, so it is looked at more often. */
    private static long every(Prefs p) { return TimeZone.getDefault().getID().equals(p.zoneName) ? DAY : HOUR; }

    /** Called every minute, and when the location or the choice changes. then runs once the zone is another one. */
    static void tick(final Context c, final Prefs p, final Runnable then) {
        final String about = about(p);
        if (about.isEmpty() || asking || about.equals(p.zoneFor) && Math.abs(System.currentTimeMillis() - p.zoneAt) < every(p)) return;
        if (about.equals(failed) && SystemClock.elapsedRealtime() < retryAt) return;
        asking = true;
        final double lat = p.homeLat, lon = p.homeLon;
        final String picked = p.zone;
        new Thread(() -> {
            String zone = null;
            int offset = 0;
            try {
                // One value of the weather comes along: without any, the service doesn't promise an answer.
                JSONObject o = new JSONObject(Net.text(String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=temperature_2m&timezone=%s",
                        lat, lon, picked.isEmpty() ? "auto" : picked.replace("/", "%2F"))));
                zone = o.getString("timezone");
                offset = o.getInt("utc_offset_seconds");
            } catch (IOException | JSONException | RuntimeException e) {
                zone = null;
                Log.w("FlightFrame", "time zone: " + e);
            }
            final String found = zone;
            final int seconds = offset;
            MAIN.post(() -> {
                asking = false;
                if (!about.equals(about(p))) { tick(c, p, then); return; }  // Changed meanwhile.
                if (found == null) { failed = about; retryAt = SystemClock.elapsedRealtime() + AGAIN_MS; return; }
                failed = "";
                p.zoneFor = about;
                p.zoneAt = System.currentTimeMillis();
                p.zoneName = found;
                p.save();
                use(c, right(found, seconds, System.currentTimeMillis()));
                then.run();
            });
        }, "time zone").start();
    }

    /** The zone itself when Android has it and agrees on today's time there, or one that is that far from UTC. */
    static String right(String zone, int seconds, long now) {
        int ms = seconds * 1000;
        if (known(zone) && TimeZone.getTimeZone(zone).getOffset(now) == ms) return zone;
        int hours = seconds / 3600;
        String plain = seconds == 0 ? "Etc/GMT" : "Etc/GMT" + (hours > 0 ? "-" : "+") + Math.abs(hours);  // Their signs are the other way round.
        if (seconds % 3600 == 0 && known(plain)) return plain;
        for (String id : TimeZone.getAvailableIDs(ms)) if (TimeZone.getTimeZone(id).getOffset(now) == ms) return id;
        return known(zone) ? zone : null;
    }

    private static boolean known(String zone) {
        for (String id : TimeZone.getAvailableIDs()) if (id.equals(zone)) return true;
        return false;
    }

    /** Makes it the whole frame's. A newer Android doesn't let an app do that, so there it is only this app's. */
    static void use(Context c, String zone) {
        if (zone == null || zone.equals(TimeZone.getDefault().getID())) return;
        Log.i("FlightFrame", "time zone: " + zone);
        try {
            ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).setTimeZone(zone);
        } catch (RuntimeException e) {
            Log.w("FlightFrame", "time zone: " + e);
        }
        TimeZone.setDefault(TimeZone.getTimeZone(zone));  // At once: Android tells the app a little later.
    }

    private Zones() {}
}
