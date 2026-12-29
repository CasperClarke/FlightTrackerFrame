package com.flightframe;

import android.graphics.Color;
import android.os.SystemClock;
import org.json.JSONObject;

/** One aircraft. Positions arrive every several seconds; between them it is moved along its own track. */
final class Plane {
    private static final int TRAIL = 40;
    static final long COAST_MS = 75000, COAST_WIDE_MS = 25 * 60000;  // How long to move it on without a new report.
    String hex = "", callsign = "", reg = "", type = "", desc = "", owner = "", category = "", squawk = "", emergency = "";
    double lat, lon;
    long fixAt;  // elapsedRealtime of the position.
    float altFt = Float.NaN, speedKt = Float.NaN, trackDeg = Float.NaN, climbFpm = Float.NaN;
    boolean ground;
    Airports.Airport field;  // Where it was about to touch down at its last report, or null.
    long reachMs;      // How long after that report it gets there.
    long downAt;       // When it must have landed, for one that went quiet just before: nobody heard it on the ground. Else 0.
    static final long QUIET_MS = 45000;
    boolean wide;      // Known only from the worldwide picture, which is minutes apart.

    // Whether the map has picked it to be drawn, and how far it has faded in.
    boolean picked, listed;
    float fade;
    double order;  // In which it gets its tag.

    // What is on screen: eased towards the newest position, so aircraft never jump.
    double showLat, showLon;
    float showTrack;
    private double mapX, mapY;
    float ballX, ballY, ballZ;  // The same place on a ball of size 1.
    static long every;          // Zoomed out they hardly move, and working out hundreds of places takes a weak frame long.
    private long settledAt;
    double drift;               // How fast it moves on the flat map, in widths of the world a millisecond.
    boolean turning;            // Still coming round to its new course.
    private int shade, shadeKind;
    private float shadeAlt;
    boolean urgent;

    /** The color it is drawn in. */
    int color() {
        int kind = urgent ? 1 : ground ? 2 : 3;
        if (kind != shadeKind || Float.compare(altFt, shadeAlt) != 0) {
            shadeKind = kind; shadeAlt = altFt;
            shade = urgent ? 0xffff4040 : ground ? 0xffb4bcc8 : altitudeColor(altFt);
        }
        return shade;
    }
    final Shapes.Look look = new Shapes.Look();
    final Tag tag = new Tag();
    final Stage stage = new Stage();

    /** The two lines beside the aircraft, kept until something in them changes. */
    static final class Tag { final MapView.Word first = new MapView.Word(), second = new MapView.Word(); String top = "", under = ""; float alt, climb, wide = -1; boolean ground; }
    private double offLat, offLon;
    private long offAt;
    long firstSeen;
    double[] trailX, trailY;  // On the flat map. Made when needed: most aircraft in a wide view never need them.
    int trailCount;

    static Plane parse(JSONObject o, long receivedAt) {
        double lat = o.optDouble("lat"), lon = o.optDouble("lon");
        String hex = o.optString("hex").trim().toLowerCase(java.util.Locale.US);
        if (hex.isEmpty() || !(Math.abs(lat) <= 90) || !(Math.abs(lon) <= 180)) return null;
        Plane p = new Plane();
        p.hex = hex;
        p.lat = lat;
        p.lon = lon;
        p.callsign = text(o, "flight");
        p.reg = text(o, "r");
        // Some aircraft send a mistyped tail number: one flew as "N5000000". The registry's one is right.
        if (!p.reg.isEmpty() && p.callsign.matches("N[0-9][0-9A-Z]*")) p.callsign = p.reg;
        p.type = text(o, "t");
        p.desc = text(o, "desc");
        p.owner = text(o, "ownOp");
        p.category = text(o, "category");
        p.squawk = text(o, "squawk");
        p.emergency = text(o, "emergency");
        p.ground = "ground".equals(o.optString("alt_baro"));
        p.altFt = p.ground ? 0 : number(o, "alt_baro");
        if (Float.isNaN(p.altFt)) p.altFt = number(o, "alt_geom");
        p.speedKt = number(o, "gs");
        p.trackDeg = number(o, "track");
        if (Float.isNaN(p.trackDeg)) p.trackDeg = number(o, "true_heading");
        if (Float.isNaN(p.trackDeg)) p.trackDeg = number(o, "mag_heading");
        p.climbFpm = number(o, "baro_rate");
        if (Float.isNaN(p.climbFpm)) p.climbFpm = number(o, "geom_rate");
        double seen = o.optDouble("seen_pos", 0);
        p.fixAt = receivedAt - (long) (Math.max(0, Double.isNaN(seen) ? 0 : seen) * 1000);
        return p;
    }

    private static String text(JSONObject o, String key) { return o.isNull(key) ? "" : o.optString(key).trim(); }

    private static float number(JSONObject o, String key) { return (float) o.optDouble(key, Double.NaN); }

    /** Takes in a newer report of the same aircraft. */
    void update(Plane n) { update(n, SystemClock.elapsedRealtime()); }

    void update(Plane n, long now) {
        // The services repeat the last report for a while, and its time comes out a little different each time.
        if (n != this && n.fixAt <= fixAt + (downAt > 0 && !n.ground ? 5000 : 0)) return;
        if (n != this) {
            place(now);
            double wasLat = showLat, wasLon = showLon;
            lat = n.lat; lon = n.lon; fixAt = n.fixAt;
            reachMs = downAt = 0;
            field = null;
            altFt = n.altFt; speedKt = n.speedKt; climbFpm = n.climbFpm; ground = n.ground;
            if (!Float.isNaN(n.trackDeg)) trackDeg = n.trackDeg;
            if (!n.callsign.isEmpty()) callsign = n.callsign;
            if (!n.reg.isEmpty()) reg = n.reg;
            if (!n.type.isEmpty()) type = n.type;
            if (!n.desc.isEmpty()) desc = n.desc;
            if (!n.owner.isEmpty()) owner = n.owner;
            if (!n.category.isEmpty()) category = n.category;
            squawk = n.squawk; emergency = n.emergency;
            double[] at = predicted(now);
            offLat = wasLat - at[0];
            offLon = wasLon - at[1];
            if (Math.abs(offLat) > 0.2 || Math.abs(offLon) > 0.3) offLat = offLon = 0;  // Too far off to glide.
            offAt = now;
            wide = n.wide;
        } else {
            firstSeen = now;
            showTrack = Float.isNaN(trackDeg) ? 0 : trackDeg;
        }
        if (n.wide) { place(now); return; }
        if (trailX == null) { trailX = new double[TRAIL]; trailY = new double[TRAIL]; }
        if (trailCount == TRAIL) {
            System.arraycopy(trailX, 1, trailX, 0, TRAIL - 1);
            System.arraycopy(trailY, 1, trailY, 0, TRAIL - 1);
            trailCount--;
        }
        trailX[trailCount] = Geo.x(lon);
        trailY[trailCount++] = Geo.y(lat);
        place(now);
    }

    private double[] predicted(long now) {
        double hours = Math.min(wide ? COAST_WIDE_MS : COAST_MS, Math.max(0, now - fixAt));  // In milliseconds first.
        if (reachMs > 0) hours = Math.min(hours, reachMs);  // Not on beyond the airport.
        hours /= 3600000.0;
        if (Float.isNaN(speedKt) || Float.isNaN(trackDeg) || (ground && speedKt < 3)) return new double[] {lat, lon};
        double nm = speedKt * hours, r = Math.toRadians(trackDeg);
        return new double[] {lat + nm * Math.cos(r) / 60,
                lon + nm * Math.sin(r) / 60 / Math.max(0.05, Math.cos(Math.toRadians(lat)))};
    }

    /** It is about to touch down here. */
    void approaching(Airports.Airport a) {
        double km = Geo.km(lat, lon, a.lat, a.lon);
        field = a;
        reachMs = Math.max(1, (long) (km / (Math.max(60, Float.isNaN(speedKt) ? 0 : speedKt) * 1.852) * 3600000));
    }

    /** Whether it has been quiet for so long that it must be down. */
    boolean due(long now) { return field != null && downAt == 0 && now - fixAt > Math.max(QUIET_MS, reachMs + 15000); }

    /** Nobody will report its landing, so this is it: standing at the field from now on, unless it is heard in the air again. */
    void touchDown(long now) {
        place(now);
        downAt = fixAt + reachMs;
        ground = true;
        altFt = speedKt = climbFpm = 0;
        lat = field.lat; lon = field.lon;
        offLat = showLat - lat; offLon = showLon - lon;
        offAt = now;
        stage.touchDown();
        place(now);
    }

    /** Works out where to draw it now. */
    void settle(long now) { if (now - settledAt >= every) place(now); }

    private void place(long now) {
        long since = now - settledAt;
        settledAt = now;
        urgent = squawk.equals("7500") || squawk.equals("7600") || squawk.equals("7700");
        double[] at = predicted(now);
        double left = Math.exp(-(now - offAt) / 900.0);
        showLat = at[0] + offLat * left;
        showLon = at[1] + offLon * left;
        double wasX = mapX, wasY = mapY;
        mapX = Geo.x(showLon);
        mapY = Geo.y(showLat);
        if (since > 0) drift = Math.hypot(mapX - wasX, mapY - wasY) / since;
        double la = Math.toRadians(showLat), lo = Math.toRadians(showLon), c = Math.cos(la);
        ballX = (float) (c * Math.cos(lo)); ballY = (float) (c * Math.sin(lo)); ballZ = (float) Math.sin(la);
        if (!Float.isNaN(trackDeg)) {
            float turn = ((trackDeg - showTrack) % 360 + 540) % 360 - 180;
            turn *= 1 - (float) Math.exp(-Math.min(since, 2000) / 625.0);  // The same however often it is drawn.
            showTrack += turn;
            turning = since > 0 ? Math.abs(turn) > 0.5f : turning;
        }
    }

    long age(long now) { return now - fixAt; }

    boolean airborne() { return !ground && (Float.isNaN(speedKt) || speedKt > 35); }

    String label() { return !callsign.isEmpty() ? callsign : !reg.isEmpty() ? reg : hex.toUpperCase(java.util.Locale.US); }

    double mapX() { return mapX; }
    double mapY() { return mapY; }

    boolean urgent() { return urgent; }

    /** Flight Dial's altitude scale: orange near the ground, green, cyan and blue on the way up, magenta at 40,000 ft. */
    static int altitudeColor(float feet) {
        if (Float.isNaN(feet)) return 0xffb4bcc8;
        float[] alt = {0, 4000, 8000, 20000, 30000, 40000}, hue = {22, 50, 120, 185, 218, 300};
        float h = hue[5];
        if (feet <= 0) h = hue[0];
        else for (int i = 1; i < 6; i++) {
            if (feet <= alt[i]) { h = hue[i - 1] + (hue[i] - hue[i - 1]) * (feet - alt[i - 1]) / (alt[i] - alt[i - 1]); break; }
        }
        return Color.HSVToColor(new float[] {h, 0.66f, 1f});
    }
}
