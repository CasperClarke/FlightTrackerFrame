package com.flightframe;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything the frame remembers. */
final class Prefs {
    static final int MAX_TAILS = 8, MAX_AIRPORTS = 4, MAX_TRIPS = 4;
    final SharedPreferences store;
    private boolean gone;
    long santaOff;               // The Christmas Eve on which nobody wants to follow Santa any more.
    long santaGone;              // The one on which he was taken off the list.
    boolean blink;               // Whether the lights of aircraft flash, or stay on.
    boolean wholeDay;            // 24 hours on the clock instead of 12.
    boolean planes;              // Whether aircraft and airports are shown. Saved as "planes": "aircraft" is how they are drawn.
    boolean trains;              // Whether trains and their stations are shown.
    boolean metro;               // Whether a city's own trains are, once the map is there: see Transit.
    boolean pittsburgh;          // Whether somebody here agreed to the license of Pittsburgh's data: see Permit.
    boolean roads;               // Whether interstates and major roads are drawn on the map.
    boolean ships;               // Whether cruise ships and their ports are shown.
    static final int MAX_SHIPS = 6, MAX_TRAINS = 6;
    final List<String> rides = new ArrayList<>();  // Watched trains: "T2162 Acela", the name after the first space. Every day another one runs by that number.
    final List<String> fleet = new ArrayList<>();  // Those that are watched: number and name.
    static final int MAX_PORTS = 4;
    final List<String> ports = new ArrayList<>();  // Codes of the cruise ports that are watched.
    static final int MAX_STATIONS = 4;
    final List<String> stations = new ArrayList<>();  // Watched ones, with their names: "VBOS Boston South Station", "M@den:33727 Union Station", as the map follows them.
    boolean stationChimes;       // Whether trains that come and go there are heard, while sounds are on.
    boolean stationAlerts;       // Whether long-distance trains that do are pointed out.
    boolean metroAlerts;         // And a city's own, which come every few minutes.
    boolean portAlerts;          // Whether ships that come and go there are pointed out.
    String held;                 // The watched place where the map rests instead of at home: "AKORD" for an airport, "DUSMIA" for a port, "VBOS" or "M@..." for a station, or "".
    String portTold;             // Which were, lately, as PortNews packs it.
    boolean launches, orbits;    // Whether rocket launches and crew landings, and space stations, are shown.
    String zone;                 // The time zone picked, or "" for the one of the location.
    String zoneFor, zoneName;    // What was last asked about, and its zone. For Zones.
    long zoneAt;                 // When.
    boolean distress;            // Whether aircraft with an emergency code are followed or pointed out.
    boolean sounds;              // Whether what is tracked can be heard: a chime, a horn, a countdown.
    boolean tour;                // Whether the map visits aircraft and ships all over the world while nothing else goes on.
    boolean rare;                // Whether rare aircraft near the view are pointed out.
    boolean dims;                // Whether the screen gets a little dimmer from sunset and as dim as faint in the night hours.
    float faint;                 // That, from 0 to 1 as the eye sees it.
    boolean clock;               // Whether a clock takes the map's place in the night hours.
    static final int USUAL = 0, DIM = 1, CLOCK = 2;  // Both of them in one number, as they were saved up to 1.21.
    int nightFrom, nightUntil;   // Those hours, in minutes after midnight.
    boolean hasHome, miles, autoFollow, nearOnly, nightMap, weather, clouds, airportAlerts, autoUpdate;
    double homeLat, homeLon;
    float homeZoom, brightness;  // Brightness from 0 to 1 as the eye sees it, or -1 to leave it to the system.
    String homeName;
    int look;                    // How aircraft are drawn on the map.
    static final int RIMMED = 0, PAINTED = 1, CLASSIC = 2;
    boolean assistant;           // Whether Home Assistant is connected, at
    String broker, brokerUser, brokerPassword;  // this address, "" until it is set up.
    String frameName;            // What the frame is called there.
    String remoteButtons;        // The buttons Home Assistant was told of last, so that those of aircraft taken off the list can go.
    boolean alexa;               // Whether Alexa's relay is connected, at
    String relay, relayKey;      // this address, "" until it is set up. The key is how the relay knows the frame, and secret.
    private String remoteId;     // Tells this frame from others: those of one model can have the same serial number.
    static final String FRAME = "Flight Frame";
    String landings;             // Where watched tails last landed, as Landings packs it.
    final List<String> tails = new ArrayList<>(), airports = new ArrayList<>();
    final List<Trip> trips = new ArrayList<>();  // Flights that were looked up, the newest first.
    static final int MAX_NAME = 24;
    private final Map<String, String> names = new HashMap<>();  // What people call a tail or flight. Those taken off the list stay until a restart, for Undo.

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
        rare = store.getBoolean("rare", true);
        distress = store.getBoolean("distress", true);
        tour = store.getBoolean("tour", false);
        sounds = store.getBoolean("sounds", false);
        launches = store.getBoolean("launches", true);
        orbits = store.getBoolean("orbits", true);
        ships = store.getBoolean("ships", false);
        roads = store.getBoolean("roads", false);
        pittsburgh = store.getBoolean("pittsburghAgreed", false);
        trains = store.getBoolean("trains", false);
        metro = store.getBoolean("metro", store.getBoolean("boston", false));
        planes = store.getBoolean("planes", true);
        for (String s : store.getString("rides", "").split("\n")) if (s.indexOf(' ') > 1) rides.add(s);
        for (String s : store.getString("fleet", "").split("\n")) if (!s.isEmpty()) fleet.add(s);
        for (String s : store.getString("ports", "").split(",")) if (!s.isEmpty()) ports.add(s);
        portAlerts = store.getBoolean("portAlerts", true);
        for (String s : store.getString("stations", "").split("\n")) if (s.indexOf(' ') > 1) stations.add(s);
        stationChimes = store.getBoolean("stationChimes", true);
        stationAlerts = store.getBoolean("stationAlerts", true);
        metroAlerts = store.getBoolean("metroAlerts", false);
        held = store.getString("held", "");
        portTold = store.getString("portTold", "");
        int night = store.getInt("night", store.getBoolean("nightDim", true) ? DIM : USUAL);
        dims = store.getBoolean("dims", night != USUAL);
        clock = store.getBoolean("nightClock", night == CLOCK);
        faint = Math.max(0, Math.min(1, store.getFloat("faint", FAINT)));
        nightFrom = store.getInt("nightFrom", 22 * 60);
        nightUntil = store.getInt("nightUntil", 7 * 60);
        nightMap = store.getBoolean("nightMap", true);
        weather = store.getBoolean("showWeather", false);  // It was on for everybody until 1.7, chosen or not, and then saved as "weather".
        clouds = store.getBoolean("clouds", false);
        airportAlerts = store.getBoolean("airportAlerts", true);
        autoUpdate = store.getBoolean("autoUpdate", true);
        for (String t : store.getString("trips", "").split(",")) {
            Trip trip = Trip.unpack(t);
            if (trip != null) trips.add(trip);
        }
        landings = store.getString("landings", "");
        assistant = store.getBoolean("assistant", false);
        broker = store.getString("broker", "");
        brokerUser = store.getString("brokerUser", "");
        brokerPassword = store.getString("brokerPassword", "");
        frameName = store.getString("frameName", FRAME);
        remoteButtons = store.getString("remoteButtons", "");
        remoteId = store.getString("remoteId", "");
        alexa = store.getBoolean("alexa", false);
        relay = store.getString("relay", "");
        relayKey = store.getString("relayKey", "");
        blink = store.getBoolean("blink", true);
        santaOff = store.getLong("santaOff", 0);
        santaGone = store.getLong("santaGone", 0);
        wholeDay = store.getBoolean("wholeDay", false);
        zone = store.getString("zone", "");
        zoneFor = store.getString("zoneFor", "");
        zoneName = store.getString("zoneName", "");
        zoneAt = store.getLong("zoneAt", 0);
        // Up to 1.4 the edge was the usual look and was saved without anyone choosing it, so it doesn't count. Classic was chosen.
        look = store.getInt("aircraft", store.getInt("look", RIMMED) == CLASSIC ? CLASSIC : PAINTED);
        for (String a : store.getString("airports", "").split(",")) if (!a.isEmpty()) airports.add(a);
        for (String t : store.getString("tails", "").split(",")) if (!t.isEmpty()) tails.add(t);
        try {
            JSONObject all = new JSONObject(store.getString("names", "{}"));
            for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) { String k = it.next(); names.put(k, all.getString(k)); }
        } catch (JSONException e) { }  // Then they go by their tail numbers.
    }

    private static String key(String tail) { return tail.replace("-", "").toUpperCase(Locale.US); }

    /** What people call this tail or flight, or "". */
    String nickname(String tail) {
        String n = names.isEmpty() || tail.isEmpty() ? null : names.get(key(tail));
        return n == null ? "" : n;
    }

    /** The nickname, or else the tail itself. */
    String called(String tail) {
        String n = nickname(tail);
        return n.isEmpty() ? tail : n;
    }

    /** An empty name takes it away. */
    void name(String tail, String name) {
        String n = name.trim().replaceAll("\\s+", " ");
        if (n.isEmpty()) names.remove(key(tail)); else names.put(key(tail), n.length() > MAX_NAME ? n.substring(0, MAX_NAME).trim() : n);
        save();
    }

    /** Only of what is on the list. */
    private String packNames() {
        JSONObject out = new JSONObject();
        List<String> all = new ArrayList<>(tails);
        for (Trip t : trips) all.add(t.number);
        try { for (String t : all) if (!nickname(t).isEmpty()) out.put(key(t), nickname(t)); } catch (JSONException e) { throw new IllegalStateException(e); }
        return out.toString();
    }

    /** Whether it is within the night hours. minute: after midnight. They may go past it. */
    boolean atNight(int minute) { return nightFrom <= nightUntil ? minute >= nightFrom && minute < nightUntil : minute >= nightFrom || minute < nightUntil; }

    /** Whether anything is different in the night hours. Then there are no sounds in them either. */
    boolean nights() { return dims || clock; }

    boolean atNight() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return atNight(c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE));
    }

    private final Sun sun = new Sun();
    private static final double LOW = Math.sin(Math.toRadians(5));
    private static final int FADE = 30;  // Minutes before the night hours begin, and after they end.
    private static final float EVENING = 0.2f, FAINT = eye(0.06f);  // FAINT until somebody picks another.

    /** How far the evening has come at home, from 0 by day to 1: over about an hour around sunset, and back around sunrise. */
    private double evening(long now) {
        if (!hasHome) return 0;
        sun.set(now);
        double t = Math.max(0, Math.min(1, (LOW - sun.high(homeLat, homeLon)) / (2 * LOW)));
        return t * t * (3 - 2 * t);
    }

    /** How near the night hours are: 1 within them, 0 when they are more than half an hour away. minute: after midnight. */
    double nightly(double minute) {
        if (atNight((int) minute)) return 1;
        double left = ((nightFrom - minute) % 1440 + 1440) % 1440, gone = ((minute - nightUntil) % 1440 + 1440) % 1440;
        return Math.max(0, 1 - Math.min(left, gone) / FADE);
    }

    private double nightly(long now) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(now);
        return nightly(c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE) + c.get(java.util.Calendar.SECOND) / 60.0);
    }

    // The eye notices changes near black far more than near white, so the slider's scale is squared. Never quite off.
    static float light(float eye) { return 0.03f + 0.97f * eye * eye; }
    static float eye(float light) { return (float) Math.sqrt(Math.max(0, light - 0.03f) / 0.97f); }

    /**
     * How bright the screen is now, as the eye sees it. day: by day. A little less in the evening, and very little in the night
     * hours, which nights leaves out. The frame has no light sensor, so the sun and the clock have to tell.
     */
    float dimmed(float day, long now, boolean nights) {
        if (!dims) return day;
        float soft = day * (1 - EVENING * (float) evening(now));
        return nights ? soft + (Math.min(soft, faint) - soft) * (float) nightly(now) : soft;
    }

    /** Forgets everything. This one is of no use afterwards: make a new one. */
    void reset() {
        gone = true;
        store.edit().clear().commit();
    }

    void save() {
        if (gone) return;  // An answer that came in late must not bring the old settings back.
        List<String> flights = new ArrayList<>();
        for (Trip t : trips) flights.add(t.pack());
        SharedPreferences.Editor e = store.edit();
        if (hasHome) e.putLong("lat", Double.doubleToLongBits(homeLat)).putLong("lon", Double.doubleToLongBits(homeLon));
        e.putString("name", homeName).putFloat("zoom", homeZoom).putFloat("brightness", brightness).putBoolean("miles", miles).putBoolean("autoFollow", autoFollow)
                .putBoolean("nearOnly", nearOnly).putLong("santaOff", santaOff).putLong("santaGone", santaGone).putBoolean("dims", dims).putBoolean("nightClock", clock).putFloat("faint", faint).putBoolean("nightDim", nights()).putInt("night", clock ? CLOCK : dims ? DIM : USUAL).putInt("nightFrom", nightFrom).putInt("nightUntil", nightUntil).putBoolean("rare", rare).putBoolean("distress", distress).putBoolean("tour", tour).putBoolean("sounds", sounds).putBoolean("launches", launches).putBoolean("orbits", orbits).putString("names", packNames()).putBoolean("airportAlerts", airportAlerts).putBoolean("nightMap", nightMap).putBoolean("showWeather", weather).putBoolean("clouds", clouds).putBoolean("autoUpdate", autoUpdate).putInt("aircraft", look).putInt("look", look)
                .putString("tails", android.text.TextUtils.join(",", tails)).putString("airports", android.text.TextUtils.join(",", airports)).putString("landings", landings).putBoolean("assistant", assistant).putString("broker", broker).putString("brokerUser", brokerUser).putString("brokerPassword", brokerPassword)
                .putString("frameName", frameName).putString("remoteButtons", remoteButtons).putString("remoteId", remoteId).putBoolean("alexa", alexa).putString("relay", relay).putString("relayKey", relayKey).putBoolean("wholeDay", wholeDay).putBoolean("blink", blink).putString("zone", zone).putString("zoneFor", zoneFor).putString("zoneName", zoneName).putLong("zoneAt", zoneAt).putString("trips", android.text.TextUtils.join(",", flights)).putBoolean("ships", ships).putBoolean("roads", roads).putBoolean("pittsburghAgreed", pittsburgh).putBoolean("trains", trains).putBoolean("metro", metro).putBoolean("planes", planes).putString("rides", android.text.TextUtils.join("\n", rides)).putString("fleet", android.text.TextUtils.join("\n", fleet)).putString("ports", android.text.TextUtils.join(",", ports)).putBoolean("portAlerts", portAlerts).putString("stations", android.text.TextUtils.join("\n", stations)).putBoolean("stationChimes", stationChimes).putBoolean("stationAlerts", stationAlerts).putBoolean("metroAlerts", metroAlerts).putString("portTold", portTold).putString("held", held).apply();
    }

    /** What the world tour has shown lately, as Tour.keep() packs it. Every quarter of an hour something new, so it isn't saved along with the settings. */
    String toured() { return store.getString("toured", ""); }
    void toured(String seen) { if (!gone) store.edit().putString("toured", seen).apply(); }

    /** Its stops of the last day, as Recall.pack() makes them. */
    String stops() { return store.getString("stops", ""); }
    void stops(String all) { if (!gone) store.edit().putString("stops", all).apply(); }

    /** Made the first time it is needed. */
    String remoteId() {
        if (remoteId.isEmpty()) {
            remoteId = String.format(Locale.US, "%012x", new java.security.SecureRandom().nextLong() >>> 16);
            save();
        }
        return remoteId;
    }

    /** Made when it is needed, and anew after the frame left. */
    String relayKey() {
        if (relayKey.isEmpty()) {
            byte[] b = new byte[32];
            new java.security.SecureRandom().nextBytes(b);
            StringBuilder s = new StringBuilder();
            for (byte x : b) s.append(String.format(Locale.US, "%02x", x & 255));
            relayKey = s.toString();
            save();
        }
        return relayKey;
    }

    void setHome(double lat, double lon, String name) {
        homeLat = lat; homeLon = lon; homeName = name; hasHome = true;
        save();
    }

    /** A time of day, in minutes after midnight: "10 PM", "6:30 AM" or "22:00". */
    String hour(int minute) {
        int h = minute / 60, m = minute % 60;
        if (wholeDay) return String.format(Locale.US, "%d:%02d", h, m);
        return (h % 12 == 0 ? 12 : h % 12) + (m == 0 ? "" : String.format(Locale.US, ":%02d", m)) + (h < 12 ? " AM" : " PM");
    }

    /** The frame's own clock. */
    Times.Zone here() { return Times.here(this, System.currentTimeMillis()); }

    /** On the frame's clock: "3:45 PM EST" or "15:45 EST". */
    String time(long at) { return time(at, null); }

    /** Something at a place, on the clock there: "3:45 PM PST (6:45 PM EST)". Only the frame's time when both clocks agree or place is null. */
    String time(long at, Times.Zone place) { return Times.both(at, place, here(), wholeDay); }

    /** The same after the day there, unless that is today's date: "Thu 3:45 PM PST (6:45 PM EST)". */
    String when(long at, Times.Zone place) {
        Times.Zone here = here(), z = place == null ? here : place;
        int day = z.day(at);
        return (day == here.day(System.currentTimeMillis()) ? "" : Times.week(day) + " ") + time(at, place);
    }

    /** "n123ab " becomes "N123AB"; null when it can't be a registration. */
    static String cleanTail(String text) {
        String t = text.trim().toUpperCase(Locale.US);
        return t.matches("[A-Z0-9][A-Z0-9-]{1,8}") && !t.endsWith("-") ? t : null;
    }

    static boolean sameTail(String a, String b) { return a.replace("-", "").equalsIgnoreCase(b.replace("-", "")); }

    /** Where a ship is on the list of those that are watched, or -1. */
    int sail(Ship s) {
        for (int i = 0; i < fleet.size(); i++) for (long id : s.ids) if (fleet.get(i).startsWith(id + " ")) return i;
        return -1;
    }

    boolean sails(Ship s) { return sail(s) >= 0; }

    void sail(Ship s, boolean on) {
        int at = sail(s);
        if (at >= 0) fleet.remove(at);
        if (!on) Ship.drop(s);
        if (on && fleet.size() < MAX_SHIPS) fleet.add(s.ids[0] + " " + s.name.replaceAll("\\s+", " "));
        save();
    }

    /** Whether the train that runs by this number, like "T2162", is watched. */
    boolean rides(String key) { for (String s : rides) if (s.startsWith(key + " ")) return true; return false; }

    void ride(String key, String name, boolean on) {
        for (int i = rides.size() - 1; i >= 0; i--) if (rides.get(i).startsWith(key + " ")) rides.remove(i);
        if (on && rides.size() < MAX_TRAINS) rides.add(key + " " + name.replaceAll("\\s+", " "));
        save();
    }

    /** What comes before the first space. */
    static String first(String s) { int cut = s.indexOf(' '); return cut < 0 ? s : s.substring(0, cut); }

    boolean station(String id) { for (String s : stations) if (first(s).equals(id)) return true; return false; }
    String stationName(String id) { for (String s : stations) if (first(s).equals(id)) return s.substring(id.length() + 1); return ""; }

    void station(String id, String name, boolean on) {
        for (int i = stations.size() - 1; i >= 0; i--) if (first(stations.get(i)).equals(id)) stations.remove(i);
        if (on && stations.size() < MAX_STATIONS) stations.add(id + " " + name.replaceAll("\\s+", " "));
        save();
    }

    boolean watches(String reg) {
        for (String t : tails) if (sameTail(t, reg)) return true;
        return false;
    }

    String distance(double km) {
        double v = miles ? km * 0.621371 : km;
        return String.format(Locale.US, v < 10 ? "%.1f %s" : "%,.0f %s", v, miles ? "mi" : "km");
    }
}
