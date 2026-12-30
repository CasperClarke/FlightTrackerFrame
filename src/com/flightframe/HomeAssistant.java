package com.flightframe;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Makes the frame a device in Home Assistant, over the MQTT broker that belongs to it. The frame tells the broker what it
 * has, and Home Assistant finds it there: www.home-assistant.io/integrations/mqtt/#mqtt-discovery. Off until somebody sets
 * it up, and then nothing here runs. Main thread only.
 */
final class HomeAssistant {
    static final int PORT = 1883;
    private static final long SKY_MS = 10000, REFUSED_MS = 5 * 60000;

    private final Prefs prefs;
    private final Tracker tracker;
    private final Commands commands;
    private final String version;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::tick, connect = this::connect;
    private Mqtt line;           // Now, or null.
    private boolean up;
    private int why = -1, failed;
    private String said = "", sky = "", key = "", shape = "";
    private long skyAt, leftAt = -1500;
    private Runnable watcher;    // The settings page, while it is open.

    HomeAssistant(Context c, Prefs prefs, Tracker tracker, Commands commands) {
        this.prefs = prefs; this.tracker = tracker; this.commands = commands;
        version = Updates.version(c);
    }

    /** Not at once after leaving: the broker must have heard the goodbye before the frame is back under the same name. */
    void start() { if (wanted()) main.postDelayed(connect, Math.max(0, leftAt + 1500 - SystemClock.elapsedRealtime())); }

    /** Without taking the device away: it shows as unavailable until the frame is back. */
    void stop() {
        main.removeCallbacks(tick);
        main.removeCallbacks(connect);
        if (line != null) line.drop();
        line = null;
        up = false;
        watcher = null;
    }

    private boolean wanted() { return prefs.assistant && !prefs.broker.isEmpty(); }

    /** The connection is about to be changed or switched off: takes the device away where it is now. Then change it and call start. */
    void leave() {
        if (up) {
            for (String topic : new String[] {config(), base() + "/state", base() + "/sky", base() + "/status"}) line.send(topic, "");
            line.finish();
            line = null;
            leftAt = SystemClock.elapsedRealtime();
            prefs.remoteButtons = "";
            prefs.save();
        }
        Runnable w = watcher;
        stop();
        watcher = w;
        why = -1;
        failed = 0;
    }

    void watch(Runnable r) { watcher = r; }

    private void show() { if (watcher != null) watcher.run(); }

    String status() {
        if (!wanted()) return "Off";
        if (up) return "Connected";
        switch (why) {
            case Mqtt.NO_ANSWER: return "No answer from " + prefs.broker;
            case Mqtt.NOT_MQTT: return "That address answers, but isn't an MQTT broker";
            case Mqtt.REFUSED: return "Wrong user name or password";
            case Mqtt.LOST: return "Connection lost. Trying again";
            default: return "Connecting\u2026";
        }
    }

    /** What was typed as "address" or "address:port", or null when it can't be one. */
    static String address(String typed) {
        String s = typed.trim().toLowerCase(Locale.US).replaceFirst("^(mqtt|tcp|http)://", "").replaceFirst("/+$", "");
        if (!s.matches("[a-z0-9]([a-z0-9.-]{0,60}[a-z0-9])?(:[0-9]{1,5})?")) return null;
        int port = port(s);
        return port > 0 && port < 65536 ? s : null;
    }

    static String host(String address) { return address.contains(":") ? address.substring(0, address.indexOf(':')) : address; }
    static int port(String address) { return address.contains(":") ? Integer.parseInt(address.substring(address.indexOf(':') + 1)) : PORT; }

    private String base() { return "flightframe/" + prefs.remoteId(); }
    private String config() { return "homeassistant/device/flightframe_" + prefs.remoteId() + "/config"; }

    private void connect() {
        main.removeCallbacks(connect);
        if (line != null || !wanted()) return;
        line = new Mqtt(host(prefs.broker), port(prefs.broker), "flightframe-" + prefs.remoteId(), prefs.brokerUser, prefs.brokerPassword, base() + "/set/+", base() + "/status", "offline", new Mqtt.Listener() {
            @Override public void onUp(Mqtt m) { main.post(() -> { if (m == line) began(); }); }
            @Override public void onMessage(Mqtt m, String topic, String text) { main.post(() -> { if (m == line) told(topic.substring(topic.lastIndexOf('/') + 1), text); }); }
            @Override public void onDown(Mqtt m, int why) { main.post(() -> { if (m == line) ended(why); }); }
        });
        line.open();
    }

    private void began() {
        Log.i("FlightFrame", "home assistant: connected");
        up = true;
        failed = 0;
        said = sky = key = shape = "";
        tick();
        line.send(base() + "/status", "online");
        show();
    }

    private void ended(int why) {
        if (up || why != this.why) Log.i("FlightFrame", "home assistant: down, " + why);
        line = null;
        up = false;
        this.why = why;
        main.removeCallbacks(tick);
        // Slowly after a wrong password: Home Assistant reports each one, and may shut out the address. It also refuses while it is starting.
        main.postDelayed(connect, why == Mqtt.REFUSED ? REFUSED_MS : Math.min(60000, 5000L << Math.min(4, failed++)));
        show();
    }

    private void told(String what, String text) {
        Log.i("FlightFrame", "home assistant: " + what);
        switch (what) {
            case "brightness": try { commands.brightness(Double.parseDouble(text.trim())); } catch (NumberFormatException e) { } break;
            case "night": commands.night(text); break;
            case "follow": commands.follow(text); break;
            case "home": commands.home(); break;
            case Commands.WEATHER: case Commands.NIGHT_MAP: case Commands.AUTO_FOLLOW: case Commands.AIRPORT_NEWS:
                if (text.equals("ON") || text.equals("OFF")) commands.set(what, text.equals("ON"));
                break;
            default: return;
        }
        said = "";  // Said again also when nothing changed, or a switch there would stay where it was put.
        if (up) tick();
    }

    /** Every second: tells what is different. */
    private void tick() {
        main.removeCallbacks(tick);
        main.postDelayed(tick, 1000);
        try {
            describe();
            JSONObject o = new JSONObject().put("brightness", commands.brightness()).put("night", Commands.NIGHTS[prefs.night]);
            for (String s : new String[] {Commands.WEATHER, Commands.NIGHT_MAP, Commands.AUTO_FOLLOW, Commands.AIRPORT_NEWS}) o.put(s, commands.is(s) ? "ON" : "OFF");
            if (!o.toString().equals(said)) line.send(base() + "/state", said = o.toString());
            // Heights and distances always change, so those are only told now and then.
            long now = SystemClock.elapsedRealtime();
            String k = following() + "\n" + flying() + "\n" + commands.answer;
            if (k.equals(key) && now - skyAt < SKY_MS) return;
            key = k;
            skyAt = now;
            String s = sky(now).toString();
            if (!s.equals(sky)) line.send(base() + "/sky", sky = s);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------ what there is to tell

    private static String called(Tracker tracker, Plane p) {
        String n = tracker.nickname(p);
        return !n.isEmpty() ? n : p.reg.isEmpty() ? p.label() : p.reg;
    }

    private String following() { return tracker.followed == null ? "" : called(tracker, tracker.followed); }

    /** The watched ones that are in the air, by name. */
    private List<String> flying() {
        List<String> all = new ArrayList<>();
        for (Tracker.Watch w : tracker.watches) if (w.flying() && !all.contains(prefs.called(w.tail))) all.add(prefs.called(w.tail));
        return all;
    }

    private JSONObject sky(long now) throws JSONException {
        List<String> up = flying();
        Plane p = tracker.followed, near = closest(now);
        JSONObject about = about(p);
        if (p != null && p == tracker.shown()) {
            Route r = tracker.route(p);
            if (r != null && r.from != null) about.put("from", r.from.shown());
            if (r != null && r.to != null) about.put("to", r.to.shown());
        }
        return new JSONObject().put("following", following()).put("following_about", about)
                .put("closest", near == null ? "None" : called(tracker, near)).put("closest_about", about(near))  // Home Assistant shows "None" as unknown.
                .put("watched", up.isEmpty() ? "Nobody" : shorter(android.text.TextUtils.join(", ", up))).put("watched_about", new JSONObject().put("aircraft", new JSONArray(up)))
                .put("answer", commands.answer.isEmpty() ? "None" : shorter(commands.answer));
    }

    /** Home Assistant drops anything longer. */
    private static String shorter(String s) { return s.length() > 250 ? s.substring(0, 249) + "\u2026" : s; }

    /** The one nearest home, or null when the map isn't there to see it. */
    private Plane closest(long now) {
        if (!prefs.hasHome || tracker.followed != null || tracker.santa || tracker.open != null) return null;
        Plane best = null;
        double least = 160;
        for (Plane p : tracker.planes.values()) {
            if (!p.airborne() || p.wide || p.age(now) > 60000) continue;
            double km = Geo.km(prefs.homeLat, prefs.homeLon, p.lat, p.lon);
            if (km < least) { least = km; best = p; }
        }
        return best;
    }

    private JSONObject about(Plane p) throws JSONException {
        JSONObject o = new JSONObject();
        if (p == null) return o;
        String flight = tracker.livery == null ? "" : tracker.livery.flight(p), type = MapView.calm(p.desc.isEmpty() ? p.type : p.desc);
        if (!p.reg.isEmpty()) o.put("tail", p.reg);
        if (!flight.isEmpty()) o.put("flight", flight);
        if (!type.isEmpty()) o.put("type", type);
        if (!Float.isNaN(p.altFt)) o.put("altitude_ft", Math.round(p.altFt / 100) * 100);
        if (!Float.isNaN(p.speedKt)) o.put("speed_kt", Math.round(p.speedKt / 10) * 10);
        if (prefs.hasHome) o.put("distance", Math.round(Geo.km(prefs.homeLat, prefs.homeLon, p.lat, p.lon) * (prefs.miles ? 0.621371 : 1))).put("distance_unit", prefs.miles ? "mi" : "km");
        return o;
    }

    // ------------------------------------------------------------ the device

    /** A watched one may have a sign in its name, but not in its id. */
    private static String button(String tail) { return "follow_" + tail.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", ""); }

    /** Tells Home Assistant what the frame has. Again when its name or the watched aircraft change. */
    private void describe() throws JSONException {
        StringBuilder now = new StringBuilder(prefs.frameName);
        List<String> ids = new ArrayList<>();
        for (Tracker.Watch w : tracker.watches) {
            now.append('\n').append(w.tail).append(' ').append(prefs.called(w.tail));
            if (!ids.contains(button(w.tail))) ids.add(button(w.tail));
        }
        if (now.toString().equals(shape)) return;
        shape = now.toString();
        // A button that is gone has to be named once more without anything to it, or it would stay.
        JSONObject gone = new JSONObject();
        for (String id : prefs.remoteButtons.split(",")) if (!id.isEmpty() && !ids.contains(id)) gone.put(id, new JSONObject().put("p", "button"));
        if (gone.length() > 0) line.send(config(), device(gone).toString());
        line.send(config(), device(new JSONObject()).toString());
        String list = android.text.TextUtils.join(",", ids);
        if (!list.equals(prefs.remoteButtons)) { prefs.remoteButtons = list; prefs.save(); }
    }

    private JSONObject device(JSONObject parts) throws JSONException {
        String state = base() + "/state", sky = base() + "/sky";
        add(parts, "number", "brightness", "Brightness", "brightness-6").put("min", 0).put("max", 100).put("unit_of_measurement", "%").put("mode", "slider")
                .put("state_topic", state).put("value_template", "{{ value_json.brightness }}");
        toggle(parts, Commands.WEATHER, "Weather", "weather-pouring");
        toggle(parts, Commands.AUTO_FOLLOW, "Follow automatically", "airplane-marker");
        toggle(parts, Commands.NIGHT_MAP, "Night map", "weather-night").put("entity_category", "config");
        toggle(parts, Commands.AIRPORT_NEWS, "Airport news", "airport").put("entity_category", "config");
        add(parts, "select", "night", "At night", "theme-light-dark").put("entity_category", "config").put("options", new JSONArray(java.util.Arrays.asList(Commands.NIGHTS)))
                .put("state_topic", state).put("value_template", "{{ value_json.night }}");
        add(parts, "button", "home", "Home view", "home-map-marker");
        add(parts, "text", "follow", "Follow", "airplane-search").put("max", 64).put("state_topic", sky).put("value_template", "{{ value_json.following }}");
        sensor(parts, "following", "Following", "airplane", "{{ value_json.following or 'Nothing' }}");
        sensor(parts, "closest", "Closest aircraft", "airplane-landing", "{{ value_json.closest }}");
        sensor(parts, "watched", "Watched in the air", "airplane-takeoff", "{{ value_json.watched }}");
        sensor(parts, "answer", "Answer", "comment-text-outline", "{{ value_json.answer }}").put("entity_category", "diagnostic");
        for (Tracker.Watch w : tracker.watches) {
            JSONObject b = add(parts, "button", button(w.tail), "Follow " + prefs.called(w.tail), "airplane");
            b.put("command_topic", base() + "/set/follow").put("payload_press", w.tail);
        }
        return new JSONObject()
                .put("dev", new JSONObject().put("ids", "flightframe_" + prefs.remoteId()).put("name", prefs.frameName).put("mf", "Flight Frame").put("mdl", android.os.Build.MODEL).put("sw", version))
                .put("o", new JSONObject().put("name", "Flight Frame").put("sw", version).put("url", "https://github.com/CasperClarke/FlightTrackerFrame"))
                .put("availability_topic", base() + "/status")
                .put("cmps", parts);
    }

    private JSONObject add(JSONObject parts, String platform, String id, String name, String icon) throws JSONException {
        JSONObject o = new JSONObject().put("p", platform).put("unique_id", "flightframe_" + prefs.remoteId() + "_" + id).put("name", name).put("icon", "mdi:" + icon);
        if (!platform.equals("sensor")) o.put("command_topic", base() + "/set/" + id);
        parts.put(id, o);
        return o;
    }

    private JSONObject toggle(JSONObject parts, String id, String name, String icon) throws JSONException {
        return add(parts, "switch", id, name, icon).put("state_topic", base() + "/state").put("value_template", "{{ value_json." + id + " }}");
    }

    private JSONObject sensor(JSONObject parts, String id, String name, String icon, String value) throws JSONException {
        JSONObject o = add(parts, "sensor", id, name, icon).put("state_topic", base() + "/sky").put("value_template", value);
        if (!id.equals("answer")) o.put("json_attributes_topic", base() + "/sky").put("json_attributes_template", "{{ value_json." + id + "_about | tojson }}");
        return o;
    }
}
