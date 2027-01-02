package com.flightframe;

import android.graphics.Color;
import android.os.SystemClock;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.IOException;

/** One aircraft. Positions arrive every several seconds; between them it is moved along its own track. */
final class Plane {
    private static final int TRAIL = 40;
    static final long COAST_MS = 75000, COAST_WIDE_MS = 25 * 60000;  // How long to move it on without a new report.
    String hex = "", callsign = "", reg = "", type = "", desc = "", owner = "", category = "", squawk = "", emergency = "";
    double lat, lon;
    long fixAt;  // elapsedRealtime of the position.
    float altFt = Float.NaN, speedKt = Float.NaN, trackDeg = Float.NaN, climbFpm = Float.NaN;
    boolean ground;
    float baroFt = Float.NaN, setHpa = Float.NaN;  // Its height by the standard air pressure, as it was sent, and the pressure its pilots have set.
    boolean byPressure;  // altFt comes from baroFt. What the real pressure makes of it: Pressure.
    Airports.Airport field;  // Where it was about to touch down at its last report, or null.
    long reachMs;      // How long after that report it gets there.
    long downAt;       // When it must have landed, for one that went quiet just before: nobody heard it on the ground. Else 0.
    static final long QUIET_MS = 45000, VALLEY_MS = 330000;  // The latter just before a lost signal is given up.
    Airports.Airport valley;  // Where it was coming down to, should it stay quiet that long. Else null.
    boolean guessed;          // It is down only by that.
    float above = Float.NaN;  // Its height above the airfields around, for one that is followed, tapped or on the list.
    Route.Known route;        // Where it comes from and goes, as it was last told on this flight. Else null.
    Onward onward;            // Where it should be by now, for one that has gone quiet in flight. Else null.
    Touchdown landing;        // What it should be doing since its last report, for one that is about to touch down or still rolls fast. Else null.
    boolean coming;           // It has come down and hasn't slowed on the ground yet.
    private boolean resting;  // It stands or rolls at an airfield without saying so.
    private long judged = Long.MIN_VALUE, since;  // The report that landing is from, and how old the last one was when it was last placed.
    private float wentKt = Float.NaN;  // Its last known speed: the last report often lacks it.
    GoArounds rounds;         // From its reports, for one that is followed, tapped or on the list. Else null.
    float top = -10000;       // The highest it was heard since it was on the ground.
    boolean wide;      // Known only from the worldwide picture, which is minutes apart.

    // Whether the map has picked it to be drawn, and how far it has faded in.
    boolean picked, listed, next;  // next: picked in the round that is still going on.
    float fade;
    double order;  // In which it gets its tag.

    // What is on screen: eased towards the newest position, so aircraft never jump.
    double showLat, showLon;
    float showTrack;
    private double mapX, mapY;
    float ballX, ballY, ballZ;  // The same place on a ball of size 1, once ball() was asked.
    static long every;          // Zoomed out they hardly move, and working out hundreds of places takes a weak frame long.
    private long settledAt;
    double drift;               // How fast it moves on the flat map, in widths of the world a millisecond.
    boolean turning;            // Still coming round to its new course.
    private int shade, shadeKind;
    private float shadeAlt;
    boolean urgent;
    boolean drill;     // Only shown as if it sent an emergency code, to try that out.

    /** The color it is drawn in. */
    int color() {
        boolean down = down();
        int kind = urgent ? 1 : down ? 2 : 3;
        if (kind != shadeKind || Float.compare(altFt, shadeAlt) != 0) {
            shadeKind = kind; shadeAlt = altFt;
            shade = urgent ? 0xffff4040 : down ? 0xffb4bcc8 : altitudeColor(altFt);
        }
        return shade;
    }
    final Shapes.Look look = new Shapes.Look();
    final Tag tag = new Tag();
    final Stage stage = new Stage();

    /** The two lines beside the aircraft, kept until something in them changes. */
    static final class Tag { final MapView.Word first = new MapView.Word(), second = new MapView.Word(); String top = "", under = ""; float alt, climb, wide = -1; boolean ground, rolls, taxiing, estimated; }
    private double offLat, offLon;
    private long offAt, offMs = 900;
    long firstSeen;
    double[] trailX, trailY;  // On the flat map. Made when needed: most aircraft in a wide view never need them.
    int trailCount;

    /** Reads one aircraft of an answer, or null when it has no place. Half of what is told about each is of no use here and is passed over. */
    static Plane read(JsonReader in, long receivedAt) throws IOException {
        Plane p = new Plane();
        p.lat = p.lon = Double.NaN;
        double seen = 0;
        float geometric = Float.NaN, trueHeading = Float.NaN, magnetic = Float.NaN, geometricRate = Float.NaN;
        in.beginObject();
        while (in.hasNext()) {
            switch (in.nextName()) {
                case "hex": p.hex = text(in).toLowerCase(java.util.Locale.US); break;
                case "lat": p.lat = number(in); break;
                case "lon": p.lon = number(in); break;
                case "flight": p.callsign = text(in); break;
                case "r": p.reg = text(in); break;
                case "t": p.type = text(in); break;
                case "desc": p.desc = text(in); break;
                case "ownOp": p.owner = text(in); break;
                case "category": p.category = text(in); break;
                case "squawk": p.squawk = text(in); break;
                case "emergency": p.emergency = text(in); break;
                case "alt_baro": {
                    String alt = text(in);
                    p.ground = alt.equals("ground");
                    p.altFt = p.ground ? 0 : (float) number(alt);
                    break;
                }
                case "nav_qnh": p.setHpa = (float) number(in); break;
                case "alt_geom": geometric = (float) number(in); break;
                case "gs": p.speedKt = (float) number(in); break;
                case "track": p.trackDeg = (float) number(in); break;
                case "true_heading": trueHeading = (float) number(in); break;
                case "mag_heading": magnetic = (float) number(in); break;
                case "baro_rate": p.climbFpm = (float) number(in); break;
                case "geom_rate": geometricRate = (float) number(in); break;
                case "seen_pos": seen = number(in); break;
                default: in.skipValue();
            }
        }
        in.endObject();
        if (p.hex.isEmpty() || !(Math.abs(p.lat) <= 90) || !(Math.abs(p.lon) <= 180)) return null;
        // Some aircraft send a mistyped tail number: one flew as "N5000000". The registry's one is right.
        if (!p.reg.isEmpty() && p.callsign.startsWith("N") && OWN_CALL.matcher(p.callsign).matches()) p.callsign = p.reg;
        p.baroFt = p.altFt;
        p.byPressure = !Float.isNaN(p.altFt);
        if (!p.byPressure) p.altFt = geometric;
        if (Float.isNaN(p.trackDeg)) p.trackDeg = Float.isNaN(trueHeading) ? magnetic : trueHeading;
        if (Float.isNaN(p.climbFpm)) p.climbFpm = geometricRate;
        p.fixAt = receivedAt - (long) (Math.max(0, Double.isNaN(seen) ? 0 : seen) * 1000);
        return p;
    }

    /** Something odd in one field must not cost the whole answer. */
    private static String text(JsonReader in) throws IOException {
        JsonToken kind = in.peek();
        if (kind == JsonToken.STRING || kind == JsonToken.NUMBER) return in.nextString().trim();
        in.skipValue();
        return "";
    }

    private static double number(JsonReader in) throws IOException { return in.peek() == JsonToken.NUMBER ? in.nextDouble() : number(text(in)); }

    private static double number(String s) {
        try { return s.isEmpty() ? Double.NaN : Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; }
    }

    /** Its height as it was sent. Paths are kept in that: what is downloaded of them can't be corrected any more. */
    float sentFt() { return byPressure ? baroFt : altFt; }

    /** Takes in a newer report of the same aircraft. */
    void update(Plane n) { update(n, SystemClock.elapsedRealtime()); }

    void update(Plane n, long now) {
        // The services repeat the last report for a while, and its time comes out a little different each time.
        if (n != this && n.fixAt <= fixAt + (downAt > 0 && !n.ground ? 5000 : 0)) return;
        if (n != this) {
            place(now);
            double wasLat = showLat, wasLon = showLon;
            boolean estimated = onward != null;
            onward = null;
            landing = null;
            resting = false;
            comes(n);
            lat = n.lat; lon = n.lon; fixAt = n.fixAt;
            reachMs = downAt = 0;
            field = valley = null;
            guessed = false;
            altFt = n.altFt; baroFt = n.baroFt; setHpa = n.setHpa; byPressure = n.byPressure; speedKt = n.speedKt; climbFpm = n.climbFpm; ground = n.ground;
            if (!Float.isNaN(n.trackDeg)) trackDeg = n.trackDeg;
            if (!n.callsign.isEmpty()) callsign = n.callsign;
            if (!n.reg.isEmpty()) reg = n.reg;
            if (!n.type.isEmpty()) type = n.type;
            if (!n.desc.isEmpty()) desc = n.desc;
            if (!n.owner.isEmpty()) owner = n.owner;
            if (!n.category.isEmpty()) category = n.category;
            squawk = n.squawk; emergency = n.emergency;
            double[] at = predicted(now);
            ease(wasLat, wasLon, at, now, estimated);
            wide = n.wide;
        } else {
            comes(n);
            firstSeen = now;
            showTrack = Float.isNaN(trackDeg) ? 0 : trackDeg;
        }
        if (!Float.isNaN(speedKt)) wentKt = speedKt;
        top = ground ? -10000 : altFt > top ? altFt : top;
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

    /** n: its newest report, before it is taken in. Faster than at the last one on the ground: it takes off again. */
    private void comes(Plane n) {
        if (n.ground) { if (!(n.speedKt >= SLOW_KT) || n != this && ground && n.speedKt > speedKt + 5) coming = false; }
        else if (n.climbFpm < -300) coming = true;
        else if (n.climbFpm > 300) coming = false;
    }

    /** With every new report, once its height is corrected. */
    void judge(Airports airports, long now) {
        if (judged == fixAt) return;
        judged = fixAt;
        resting = Touchdown.rests(this, airports);
        Touchdown t = Touchdown.of(this, airports);
        if (t == null) return;
        place(now);
        double wasLat = showLat, wasLon = showLon;
        landing = t;
        ease(wasLat, wasLon, predicted(now), now, false);
        place(now);
    }

    /** It should be landing now, and none of what follows was heard. */
    private boolean lands() { return landing != null && onward == null && downAt == 0; }
    /** On the ground, by its report or by what it should be doing by now. Only for what is shown. */
    boolean down() { return ground || resting || lands() && since >= landing.airMs; }
    /** Rolling out after the landing. */
    boolean rolls() { return lands() && since >= landing.airMs && landing.kt(since) >= 1; }
    float ftNow() { return lands() && !ground ? landing.feet(since) : altFt; }
    float ktNow() { return lands() ? landing.kt(since) : speedKt; }

    /** Glides there from where it was shown until now, more slowly after an estimate, which can be far off. */
    private void ease(double wasLat, double wasLon, double[] to, long now, boolean estimated) {
        offLat = wasLat - to[0];
        offLon = wasLon - to[1];
        if (estimated) offLon = (offLon + 540) % 360 - 180;
        if (Math.abs(offLat) > (estimated ? 4 : 0.2) || Math.abs(offLon) > (estimated ? 6 : 0.3)) offLat = offLon = 0;  // Too far off to glide.
        offMs = estimated ? 2500 : 900;
        offAt = now;
    }

    /** It has gone quiet: moves it on towards there, or straight on for null. The rest as in Onward. */
    void carryOn(Airports.Airport to, long intoMs, float runway, float[] flown, long now) {
        if (Float.isNaN(wentKt) || Float.isNaN(trackDeg)) return;
        place(now);
        double wasLat = showLat, wasLon = showLon;
        onward = new Onward(lat, lon, trackDeg, wentKt, altFt, climbFpm, to, intoMs, runway, flown);
        ease(wasLat, wasLon, predicted(now), now, true);
        place(now);
    }

    private static final java.util.regex.Pattern OWN_CALL = java.util.regex.Pattern.compile("N[0-9][0-9A-Z]*");

    private double[] predicted(long now) {
        if (onward != null) {
            onward.at(now - fixAt);
            return new double[] {onward.lat, onward.lon};
        }
        double hours = Math.min(wide ? COAST_WIDE_MS : COAST_MS, Math.max(0, now - fixAt));  // In milliseconds first.
        if (reachMs > 0) hours = Math.min(hours, reachMs);  // Not on beyond the airport.
        hours /= 3600000.0;
        if (Float.isNaN(speedKt) || Float.isNaN(trackDeg) || (ground && speedKt < 3)) return new double[] {lat, lon};
        double nm = landing != null ? landing.nm(now - fixAt) : speedKt * hours;
        if (trackDeg != aimedDeg || lat != aimedLat) {  // Only with a new report. This is asked for every aircraft with every drawing.
            aimedDeg = trackDeg; aimedLat = lat;
            double r = Math.toRadians(trackDeg);
            north = Math.cos(r); east = Math.sin(r); narrow = Math.max(0.05, Math.cos(Math.toRadians(lat)));
        }
        return new double[] {lat + nm * north / 60, lon + nm * east / 60 / narrow};
    }

    private float aimedDeg = Float.NaN;
    private double aimedLat, north, east, narrow;  // The way it flies, and how much closer together the meridians are there than at the equator.

    /** It is about to touch down here. */
    void approaching(Airports.Airport a) {
        double km = Geo.km(lat, lon, a.lat, a.lon);
        field = a;
        reachMs = Math.max(1, (long) (km / (Math.max(60, Float.isNaN(speedKt) ? 0 : speedKt) * 1.852) * 3600000));
    }

    /** Whether it has been quiet for so long that it must be down. */
    boolean due(long now) { return field != null && downAt == 0 && now - fixAt > Math.max(QUIET_MS, landing != null ? landing.endMs : reachMs + 15000); }

    /** The same for one that was still far out. */
    boolean overdue(long now) { return field == null && valley != null && downAt == 0 && now - fixAt > (late() ? intoValleyMs() : VALLEY_MS); }

    /** Whether it still had so far to go that the map doesn't wait for it to be down. */
    boolean late() { return valley != null && intoValleyMs() > VALLEY_MS + 30000; }

    /** How long it takes to there by the shortest way at a usual speed. */
    long intoValleyMs() { return (long) (Geo.km(lat, lon, valley.lat, valley.lon) * 1.2 / (170 * 1.852) * 3600000); }

    /** It has come down there, as far as anybody knows. */
    void intoValley() {
        reachMs = late() ? intoValleyMs() : Math.min(VALLEY_MS, intoValleyMs());
        field = valley;
        guessed = true;
    }

    /** Nobody will report its landing, so this is it: standing at the field from now on, unless it is heard in the air again. */
    void touchDown(long now) {
        place(now);
        boolean rolled = landing != null;
        downAt = fixAt + (rolled ? landing.airMs : reachMs);
        landing = null;
        ground = true;
        onward = null;
        altFt = speedKt = climbFpm = 0;
        lat = rolled ? showLat : field.lat; lon = rolled ? showLon : field.lon;  // It has rolled out already.
        offLat = showLat - lat; offLon = showLon - lon;
        offAt = now;
        offMs = 900;
        stage.touchDown();
        place(now);
    }

    /** Works out where to draw it now. */
    void settle(long now) { if (now - settledAt >= every) place(now); }

    private void place(long now) {
        this.since = now - fixAt;
        long since = now - settledAt;
        settledAt = now;
        urgent = drill || squawk.equals("7500") || squawk.equals("7600") || squawk.equals("7700");
        double[] at = predicted(now);
        double past = (now - offAt) / (double) offMs, left = past > 20 ? 0 : Math.exp(-past);  // By then it is a few millimeters.
        showLat = at[0] + offLat * left;
        showLon = at[1] + offLon * left;
        double wasX = mapX, wasY = mapY;
        mapX = Geo.x(showLon);
        mapY = Geo.y(showLat);
        if (since > 0) drift = Math.hypot(mapX - wasX, mapY - wasY) / since;
        onBall = false;
        if (!Float.isNaN(trackDeg)) {
            float turn = (((onward != null ? (float) onward.course : trackDeg) - showTrack) % 360 + 540) % 360 - 180;
            turn *= 1 - (float) Math.exp(-Math.min(since, 2000) / 625.0);  // The same however often it is drawn.
            showTrack += turn;
            turning = since > 0 ? Math.abs(turn) > 0.5f : turning;
        }
    }

    private boolean onBall;

    /** Works out its place on the ball. Only the globe needs it. */
    void ball() {
        if (onBall) return;
        onBall = true;
        double la = Math.toRadians(showLat), lo = Math.toRadians(showLon), c = Math.cos(la);
        ballX = (float) (c * Math.cos(lo)); ballY = (float) (c * Math.sin(lo)); ballZ = (float) Math.sin(la);
    }

    long age(long now) { return now - fixAt; }

    static final float SLOW_KT = 35;
    boolean hovering;  // Slow, but clearly up: a helicopter over one place, or an airship.

    /** Many small aircraft never say that they are on the ground, so a slow one counts as down, unless it hovers. */
    boolean airborne() { return !ground && (Float.isNaN(speedKt) || speedKt > SLOW_KT || hovering); }

    private static final long STANDING_MS = 2 * 60000;
    private double restLat, restLon;
    private float restAlt;
    private long restAt = -1;  // Since which report it has been in the same place at the same height.

    /**
     * Whether it hangs in the air. was: it was in the air until now. Altitudes go by air pressure and can be some hundred feet off,
     * and the ground may lie higher than the nearest airfield. So one that wasn't seen flying has to be well above that, and one
     * that doesn't move at all for two minutes stands on some strip or pad: a hovering one always drifts a little.
     */
    boolean hovers(Airports airports, boolean was) {
        if (ground || !(speedKt <= SLOW_KT) || Float.isNaN(altFt) || airports == null) { restAt = -1; return false; }
        if (restAt < 0 || Math.abs(altFt - restAlt) > 60 || Geo.km(lat, lon, restLat, restLon) > 0.1) { restAt = fixAt; restAlt = altFt; restLat = lat; restLon = lon; }
        if (fixAt - restAt >= STANDING_MS) return false;
        Airports.Airport a = airports.best(lat, lon, 25, true, (x, km) -> km);
        if (a == null) return was;
        float high = altFt - a.elevation;
        return high > 1000 || was && high > (Geo.km(lat, lon, a.lat, a.lon) < (a.small() ? 4 : 6) ? 700 : 300);
    }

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
