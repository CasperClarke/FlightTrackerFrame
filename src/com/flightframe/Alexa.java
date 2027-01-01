package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.util.List;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Lets Alexa tell the frame what to do, through a small relay on the internet: see alexa/README.md. The relay is given what
 * is said back and the frame's name, nothing else. Off until somebody sets it up, and then nothing here runs. Main thread only.
 */
final class Alexa {
    /** The relay's address, like flight-frame.yourname.workers.dev, so that nobody has to type it. Empty: the frame asks for it. */
    static final String RELAY = "flight-frame.flight-frame-relay.workers.dev";

    private final Prefs prefs;
    private final Tracker tracker;
    private final Commands commands;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable connect = this::connect;
    private Line line;       // Now, or null.
    private boolean up, paired;
    private String code = "", named = "";
    private int why = -1, failed;
    private Runnable watcher;  // The settings page, while it is open.

    Alexa(Prefs prefs, Tracker tracker, Commands commands) { this.prefs = prefs; this.tracker = tracker; this.commands = commands; }

    void start() { if (wanted() && line == null) main.post(connect); }

    void stop() {
        main.removeCallbacks(connect);
        if (line != null) line.drop();
        line = null;
        up = paired = false;
        code = "";
        watcher = null;
    }

    private boolean wanted() { return prefs.alexa && !relay().isEmpty(); }

    /** Where the relay is: as typed on the frame, or else as built in. */
    private String relay() { return prefs.relay.isEmpty() ? RELAY : prefs.relay; }

    /** Ends the link with the Amazon account too. Also when the relay can't be told: the frame comes back as another one. */
    void leave() {
        if (up) {
            send(json("t", "leave"));
            line.finish();
            line = null;
        }
        Runnable w = watcher;
        stop();
        watcher = w;
        why = -1;
        failed = 0;
        prefs.relayKey = "";
        prefs.save();
    }

    void watch(Runnable r) { watcher = r; }

    private void show() { if (watcher != null) watcher.run(); }

    /** The four digits to say to Alexa, or "". */
    String code() { return code; }

    String status() {
        if (!wanted()) return "Off";
        if (paired) return "Linked";
        if (!code.isEmpty()) return "Waiting to be paired";
        switch (why) {
            case Line.NO_ANSWER: return "The relay isn't responding";
            case Line.NOT_RELAY: return "There's no Flight Frame relay at that address";
            case Line.NOT_SAFE: return "Couldn't connect securely to that address";
            case Line.LOST: return "Connection lost. Reconnecting\u2026";
            default: return "Connecting\u2026";
        }
    }

    /** What was typed, as host or host:port, or null when it can't be one. ws:// in front stays: it means not encrypted, to try out a relay nearby. */
    static String address(String typed) {
        String s = typed.trim().toLowerCase(Locale.US).replaceFirst("^(https|wss)://", "").replaceFirst("(?<![:/])/.*$", "");
        String bare = s.replaceFirst("^ws://", "");
        if (!bare.matches("[a-z0-9]([a-z0-9.-]{0,120}[a-z0-9])?(:[0-9]{1,5})?") || !bare.contains(".")) return null;
        int port = port(s);
        return port > 0 && port < 65536 ? s : null;
    }

    static boolean safe(String address) { return !address.startsWith("ws://"); }
    static String host(String address) { return address.replaceFirst("^ws://", "").replaceFirst(":[0-9]+$", ""); }
    static int port(String address) {
        String bare = address.replaceFirst("^ws://", "");
        return bare.contains(":") ? Integer.parseInt(bare.substring(bare.indexOf(':') + 1)) : safe(address) ? 443 : 80;
    }

    private void connect() {
        main.removeCallbacks(connect);
        if (line != null || !wanted()) return;
        line = new Line(host(relay()), port(relay()), safe(relay()), prefs.relayKey(), new Line.Listener() {
            @Override public void onUp(Line l) { main.post(() -> { if (l == line) began(); }); }
            @Override public void onMessage(Line l, String text) { main.post(() -> { if (l == line) told(l, text); }); }
            @Override public void onDown(Line l, int why) { main.post(() -> { if (l == line) ended(why); }); }
        });
        line.open();
    }

    private void began() {
        Log.i("FlightFrame", "alexa: connected");
        up = true;
        failed = 0;
        hello();
    }

    private void hello() { send(json("t", "hello", "name", named = prefs.frameName)); }

    /** The frame may have another name now. */
    void renamed() { if (up && !named.equals(prefs.frameName)) hello(); }

    private void ended(int why) {
        if (up || why != this.why) Log.i("FlightFrame", "alexa: down, " + why);
        line = null;
        up = paired = false;
        code = "";
        this.why = why;
        main.postDelayed(connect, Math.min(120000, 5000L << Math.min(5, failed++)));
        show();
    }

    private static JSONObject json(String... pairs) {
        try {
            JSONObject o = new JSONObject();
            for (int i = 0; i < pairs.length; i += 2) o.put(pairs[i], pairs[i + 1]);
            return o;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private void send(JSONObject o) { line.send(o.toString()); }

    private void told(final Line from, String text) {
        JSONObject o;
        try { o = new JSONObject(text); } catch (JSONException e) { return; }
        switch (o.optString("t")) {
            case "code": paired = false; code = o.optString("code"); show(); break;
            case "paired": paired = true; code = ""; show(); break;
            case "do":
                Log.i("FlightFrame", "alexa: " + o.optString("what"));
                final String id = o.optString("id");
                act(o.optString("what"), o.optString("value"), said -> { if (from == line) send(json("t", "done", "id", id, "say", said)); });
                break;
            default:
        }
    }

    private void act(String what, String value, Commands.Reply reply) {
        switch (what) {
            case "brightness": try { commands.brightness(Double.parseDouble(value)); } catch (NumberFormatException e) { return; } bright(reply); break;
            case "brighter": commands.brightness(commands.brightness() + 20); bright(reply); break;
            case "dimmer": commands.brightness(commands.brightness() - 20); bright(reply); break;
            case "night": commands.night(value); reply.said("At night: " + Commands.NIGHTS[prefs.night].toLowerCase(Locale.US)); break;
            case "home": commands.home(); reply.said("Back at the home view"); break;
            case "follow": commands.follow(value, reply); break;
            case "ask": reply.said(value.equals("closest") ? closest() : value.equals("watched") ? flying() : following()); break;
            case Commands.WEATHER: case Commands.NIGHT_MAP: case Commands.AUTO_FOLLOW: case Commands.AIRPORT_NEWS:
                commands.set(what, value.equals("ON"));
                String[] names = {Commands.WEATHER, "Weather", Commands.NIGHT_MAP, "Night map", Commands.AUTO_FOLLOW, "Automatic following", Commands.AIRPORT_NEWS, "Airport news"};
                for (int i = 0; i < names.length; i += 2) if (names[i].equals(what)) reply.said(names[i + 1] + (commands.is(what) ? " is on" : " is off"));
                break;
            default: reply.said("The frame doesn't know that yet. It may need an update");
        }
    }

    private void bright(Commands.Reply reply) { reply.said("Brightness " + commands.brightness() + " percent"); }

    // ------------------------------------------------------------ answers

    private String following() {
        Plane p = tracker.followed;
        if (p == null) return "It isn't following anything";
        StringBuilder b = new StringBuilder("Following ").append(commands.called(p)).append(about(p));
        Route r = p == tracker.shown() ? tracker.route(p) : null;
        if (r != null && r.to != null) b.append(", on the way to ").append(r.to.shown());
        if (tracker.estimated(p)) b.append(". Its signal is lost for now, so that is an estimate");
        return b.toString();
    }

    private String closest() {
        if (!prefs.planes) return "Aircraft are turned off";
        if (!commands.atHome()) return "I can only tell while the map is at home. Ask me to go home first";
        Plane p = commands.closest();
        return p == null ? "No aircraft nearby" : "The closest is " + commands.called(p) + about(p);
    }

    private String flying() {
        if (!prefs.planes) return "Aircraft are turned off";
        if (tracker.watches.isEmpty()) return "No aircraft are on the list yet";
        List<String> up = commands.flying();
        if (up.isEmpty()) return "Nobody is in the air";
        return (up.size() == 1 ? up.get(0) : android.text.TextUtils.join(", ", up.subList(0, up.size() - 1)) + " and " + up.get(up.size() - 1)) + (up.size() == 1 ? " is" : " are") + " in the air";
    }

    /** ", a Boeing 737-800, flight AA1587, 3 miles away at 12,300 feet" */
    private String about(Plane p) {
        StringBuilder b = new StringBuilder();
        String flight = tracker.livery == null ? "" : tracker.livery.flight(p), type = MapView.calm(p.desc);
        if (!type.isEmpty() && !type.matches("[A-Z0-9]{2,4}")) b.append(type.matches("(?i)[aeio].*") ? ", an " : ", a ").append(type);
        if (!flight.isEmpty() && !flight.equals(commands.called(p))) b.append(", flight ").append(flight);
        if (prefs.hasHome) {
            long far = Math.round(Geo.km(prefs.homeLat, prefs.homeLon, p.showLat, p.showLon) * (prefs.miles ? 0.621371 : 1));
            String unit = prefs.miles ? "mile" : "kilometer";
            b.append(far < 1 ? ", less than a " + unit : ", " + String.format(Locale.US, "%,d ", far) + unit + (far == 1 ? "" : "s")).append(" away");
        }
        if (!Float.isNaN(p.altFt) && p.airborne()) b.append(String.format(Locale.US, " at %,d feet", Math.round(p.altFt / 100) * 100));
        return b.toString();
    }
}
