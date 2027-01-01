package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

/** What the frame can be told from elsewhere, whoever passes it on: Home Assistant or Alexa. And what there is to tell. Main thread only. */
final class Commands {
    interface Host {
        void brightnessChanged();
        /** Something else was changed: the map and an open settings page have to show it. */
        void told();
        /** Brings the map back from behind the night clock. */
        void wake();
        /** The frame's own brightness, for when none was set here. From 0 to 1, as the eye sees it. */
        float systemBrightness();
    }

    /** Gets what came of it, in a sentence that can be read out. */
    interface Reply { void said(String s); }

    private final Prefs prefs;
    private final Tracker tracker;
    private final MapView map;
    private final Host host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private int asked;   // Goes up with each search, so that late answers to old ones are ignored.
    String answer = "";  // What came of the last thing to follow, in a sentence that can be read out.

    Commands(Prefs prefs, Tracker tracker, MapView map, Host host) { this.prefs = prefs; this.tracker = tracker; this.map = map; this.host = host; }

    /** By day, in percent, on the same scale as the slider in Settings. */
    int brightness() { return Math.round(100 * (prefs.brightness < 0 ? host.systemBrightness() : prefs.brightness)); }

    void brightness(double percent) {
        if (Double.isNaN(percent)) return;
        prefs.brightness = (float) Math.max(0, Math.min(1, percent / 100));
        prefs.save();
        host.brightnessChanged();
        host.told();
    }

    static final String WEATHER = "weather", NIGHT_MAP = "night_map", AUTO_FOLLOW = "auto_follow", AIRPORT_NEWS = "airport_news";
    static final String[] NIGHTS = {"Normal", "Dim", "Clock"};  // Clock dims too, as it always did: that is what a bedroom needs. The clock alone can only be set on the frame.

    boolean is(String what) {
        switch (what) {
            case WEATHER: return prefs.weather;
            case NIGHT_MAP: return prefs.nightMap;
            case AUTO_FOLLOW: return prefs.autoFollow;
            case AIRPORT_NEWS: return prefs.airportAlerts;
            default: throw new IllegalArgumentException(what);
        }
    }

    void set(String what, boolean on) {
        switch (what) {
            case WEATHER: prefs.weather = on; break;
            case NIGHT_MAP: prefs.nightMap = on; break;
            case AUTO_FOLLOW: prefs.autoFollow = on; break;
            case AIRPORT_NEWS: prefs.airportAlerts = on; break;
            default: throw new IllegalArgumentException(what);
        }
        prefs.save();
        host.told();
    }

    String night() { return NIGHTS[prefs.clock ? 2 : prefs.dims ? 1 : 0]; }

    void night(String name) {
        for (int i = 0; i < NIGHTS.length; i++) if (NIGHTS[i].equalsIgnoreCase(name.trim())) {
            prefs.dims = i > 0;
            prefs.clock = i == 2;
            prefs.save();
            host.brightnessChanged();
            host.told();
        }
    }

    void home() {
        if (!prefs.hasHome) return;
        asked++;
        host.wake();
        map.leave();
    }

    /** said: a tail or flight number, typed or spelled out, or the name of a watched one. Goes there if it is in the air; the list stays as it is. */
    void follow(String said) { follow(said, s -> { }); }

    /** Nothing is said when something else was asked for before the answer was there. */
    void follow(String said, final Reply reply) {
        if (!prefs.hasHome) { reply.said("The frame isn't set up yet"); return; }
        String s = said.trim();
        if (s.isEmpty()) { home(); reply.said("Back at the home view"); return; }
        if (!prefs.planes) { say("Aircraft are turned off", "Turn them on in the settings"); reply.said(answer); return; }
        if (s.length() > 64) s = s.substring(0, 64);
        final int mine = ++asked;
        final Livery livery = tracker.livery;
        if (livery == null || livery.book() == null) { say("Still starting up", "Try again in a moment"); reply.said(answer); return; }
        String known = watched(s);
        final FlightSearch.Asked a = FlightSearch.read(known != null ? known : Spoken.written(s), livery.book());
        if (a == null) { say("Can't find " + s, "It isn't a tail or flight number"); reply.said(answer); return; }
        final String number = a.tail.isEmpty() ? a.number() : a.tail;
        host.wake();
        answer = "Looking for " + prefs.called(number);
        new Thread(() -> {
            final FlightSearch.Found f = FlightSearch.find(a, livery);
            main.post(() -> { if (mine == asked) { found(number, f); reply.said(answer); } });
        }, "asked for").start();
    }

    private void found(String number, FlightSearch.Found f) {
        String called = prefs.called(number);
        if (f.plane == null) { if (f.looked) say(called + " isn't in the air", ""); else say("Couldn't look for " + called, "The flight service didn't answer"); return; }
        if (!tracker.inTheAir(f.plane)) { say(called + (Stage.taxiing(f.plane) ? " is taxiing" : " is on the ground"), ""); return; }
        answer = "Following " + called;
        map.leaveLog();
        tracker.goTo(number, f.plane);
    }

    /** The number of the watched tail or flight that has this name, or null. */
    private String watched(String name) {
        for (Tracker.Watch w : tracker.watches) if (plain(prefs.nickname(w.tail)).equals(plain(name))) return w.tail;
        return null;
    }

    /** "Dad\u2019s plane" is written in several ways. */
    private static String plain(String s) { return s.toLowerCase(java.util.Locale.US).replaceAll("[^\\p{L}\\p{N}]", ""); }

    // ------------------------------------------------------------ what there is to tell

    String called(Plane p) {
        String n = tracker.nickname(p);
        return !n.isEmpty() ? n : p.reg.isEmpty() ? p.label() : p.reg;
    }

    /** The watched ones that are in the air, by name. */
    List<String> flying() {
        List<String> all = new ArrayList<>();
        for (Tracker.Watch w : tracker.watches) if ((w.flying() || w.carried) && !all.contains(prefs.called(w.tail))) all.add(prefs.called(w.tail));
        return all;
    }

    /** Whether the map is where the closest one can be seen. */
    boolean atHome() { return prefs.hasHome && tracker.followed == null && !tracker.santa && tracker.open == null && tracker.guest.isEmpty(); }

    /** The one nearest home, or null when there is none or the map isn't there to see it. */
    Plane closest() {
        if (!atHome()) return null;
        long now = SystemClock.elapsedRealtime();
        Plane best = null;
        double least = 160;
        for (Plane p : tracker.planes.values()) {
            if (!p.airborne() || p.wide || p.age(now) > 60000) continue;
            double km = Geo.km(prefs.homeLat, prefs.homeLon, p.lat, p.lon);
            if (km < least) { least = km; best = p; }
        }
        return best;
    }

    private void say(String title, String detail) {
        answer = title + (detail.isEmpty() ? "" : ". " + detail);
        map.message(title, detail, true);
    }
}
