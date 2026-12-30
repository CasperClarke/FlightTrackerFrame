package com.flightframe;

import android.os.Handler;
import android.os.Looper;

/** What the frame can be told from elsewhere, whoever passes it on: Home Assistant now, a voice assistant next. Main thread only. */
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
    static final String[] NIGHTS = {"Normal", "Dim", "Clock"};  // As Prefs counts them.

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

    void night(String name) {
        for (int i = 0; i < NIGHTS.length; i++) if (NIGHTS[i].equalsIgnoreCase(name.trim())) {
            prefs.night = i;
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
    void follow(String said) {
        if (!prefs.hasHome) return;
        String s = said.trim();
        if (s.isEmpty()) { home(); return; }
        if (s.length() > 64) s = s.substring(0, 64);
        final int mine = ++asked;
        final Livery livery = tracker.livery;
        if (livery == null || livery.book() == null) { say("Still starting up", "Try again in a moment"); return; }
        String known = watched(s);
        final FlightSearch.Asked a = FlightSearch.read(known != null ? known : Spoken.written(s), livery.book());
        if (a == null) { say("Can't find " + s, "It isn't a tail or flight number"); return; }
        final String number = a.tail.isEmpty() ? a.number() : a.tail;
        host.wake();
        answer = "Looking for " + prefs.called(number);
        new Thread(() -> {
            final FlightSearch.Found f = FlightSearch.find(a, livery);
            main.post(() -> { if (mine == asked) found(number, f); });
        }, "asked for").start();
    }

    private void found(String number, FlightSearch.Found f) {
        String called = prefs.called(number);
        if (f.plane == null) { if (f.looked) say(called + " isn't in the air", ""); else say("Couldn't look for " + called, "The flight service didn't answer"); return; }
        if (!tracker.inTheAir(f.plane)) { say(called + " is on the ground", ""); return; }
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

    private void say(String title, String detail) {
        answer = title + (detail.isEmpty() ? "" : ". " + detail);
        map.message(title, detail, true);
    }
}
