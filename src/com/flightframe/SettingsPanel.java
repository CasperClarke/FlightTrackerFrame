package com.flightframe;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Settings, drawn over the map. It has its own on-screen keyboard because some photo frames ship without one.
 */
final class SettingsPanel extends FrameLayout {
    interface Host {
        void homeChanged();
        void brightnessChanged();
        /** Shows how dim the night will be. held: a finger is setting it. */
        void tryNight(boolean held);
        void homeZoomChanged();
        void tailsChanged();
        void settingsChanged();
        void airportsChanged();
        boolean airportsReady();
        /** The airport with this code, or null. */
        Airports.Airport airport(String typed);
        boolean inTheAir(Plane p);
        /** What a watched tail is doing, in a few words. */
        String tailState(String tail);
        Livery livery();
        /** Adds a flight. p: its aircraft when it is in the air, or null. */
        void watch(Trip t, Plane p);
        /** Moves the map to this aircraft if it is in the air. p: what the search found, or null. */
        void goTo(String tail, Plane p);
        void unwatch(Trip t);
        HomeAssistant assistant();
        Alexa alexa();
        Sounds sounds();
        void zoneChanged();
        /** Forgets all settings and shows the welcome again. */
        void startOver(boolean wifiToo);
        /** Shows Santa on his way: the real one on Christmas Eve, else a practice flight. */
        void santa();
        /** Moves the map to a cruise ship. */
        void ship(Ship s);
        /** Where it is, in a few words. */
        String shipState(Ship s);
        /** Moves the map to a cruise port. */
        void port(Ship.Port p);
        /** Which ships are there, in a few words, or "". */
        String portState(Ship.Port p);
        /** The same for a watched one, where it also counts who is on the way. */
        String watchedPort(Ship.Port p);
        /** Shows a practice launch or landing, or goes to a space station. word: what was typed. */
        void space(String word);
        /** The launches that are coming, among others. */
        Space space();
        /** The trains and stations that are known. */
        Railway railway();
        /** Moves the map to a train or a station. */
        void train(String id);
        Permit permit();
        /** What the license of Pittsburgh's data says now, or null. */
        void terms(Terms then);
        void drill();
        void close();
    }

    interface Terms { void are(String text); }
    private interface Submit { void run(String text); }

    private static final int TEXT = 0xffffffff, SOFT = 0xffd3d9d8, INK = 0xff0a1410, WARN = 0xffffc070;
    static final int WATCHING = 0, SHIPS = 2, SPACE = 3, MAP = 4, FRAME = 5, FIND = 6, WIFI = 7, TRAINS = 8, ROADS = 9;
    private final int accent, pressedAccent;  // The highlight color the map has just now.
    private final Activity activity;
    private final Prefs prefs;
    private final Host host;
    private final Typeface regular, medium;
    private final float unit;
    private final LinearLayout box;
    private final View back;  // The glass behind the box.
    private static final int EDGE = 18;  // Room around it for its shadow.
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView field, note;
    private LinearLayout results;
    private int tab;
    private int shownTab = -1;
    private String removed;  // What was just removed, an airport with AIRPORT before its code, while it can still be brought back.
    private static final String HALT = "#";  // Before a station, which shares its page with trains.
    private static final String AIRPORT = "@";  // Planes and airports share a page, and a tail can look like a code.
    private int removedAt;   // Where it was: the order is the priority.
    private String typed = "", hint = "";
    private int caret;  // Where in typed the next letter goes.
    private volatile int search;  // Goes up with each search, so late answers to old ones are ignored. Changed on the main thread only.
    private String operated;  // The flight number for which it asks who really flies it, or null.
    private boolean typing, finding;  // finding: the search for a flight, which was opened from the map and goes back there.
    private int at;  // Which of these is on the screen.
    private static final int TABS = 0, NETWORKS = 1, NETWORK = 2, ZONES = 3, RESET = 4, OTHER = 5, NAMING = 6, ASSISTANT = 7, ASSISTING = 8, ALEXA = 9;
    private Networks networks;  // While the Wi-Fi pages are open.
    private List<Networks.Spot> spots = new ArrayList<>();
    private boolean listed = true, direct;  // direct: Wi-Fi was opened from the welcome and goes back there.
    private Scroller scroll;  // The newest one.
    private int mainAt;  // How far down the main page was.

    SettingsPanel(Activity activity, Prefs prefs, int tab, final Glass glass, int accent, Host host) {
        super(activity);
        this.accent = accent;
        pressedAccent = accent == 0xffffffff ? 0xffc9d0ce : (Integer) new android.animation.ArgbEvaluator().evaluate(0.4f, accent, 0xffffffff);
        this.tab = tab;
        this.activity = activity; this.prefs = prefs; this.host = host;
        regular = Typeface.createFromAsset(activity.getAssets(), "Figtree-Regular.ttf");
        medium = Typeface.createFromAsset(activity.getAssets(), "Figtree-Medium.ttf");
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(m);
        unit = Math.min(m.widthPixels, m.heightPixels) / 800f;
        setBackgroundColor(0x40000000);
        setOnClickListener(v -> { if (!typing) host.close(); });  // A stray tap beside the keyboard loses nothing.
        box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(30), px(26), px(30), px(30));
        // Made by the graphics chip and kept as a finished picture. Laying it down in memory instead took a weak frame
        // longer than the rest of the page, each time a page of another height came up.
        back = new View(activity) {
            private final android.graphics.Paint shade = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.RectF area = new android.graphics.RectF();
            @Override protected void onDraw(android.graphics.Canvas c) {
                int edge = px(EDGE);
                c.translate(edge, edge);
                area.set(0, 0, getWidth() - 2 * edge, getHeight() - 2 * edge);
                glass.panel(c, area, 36 * unit, box.getLeft(), box.getTop(), unit);
                shade.setColor(0x40000000);  // More to read here than on the map.
                c.drawRoundRect(area, 36 * unit, 36 * unit, shade);
            }
        };
        back.setLayerType(LAYER_TYPE_HARDWARE, null);
        addView(back, new LayoutParams(0, 0));
        box.setClickable(true);
        // Hung from a fixed height, so the tabs stay put when a page is longer or shorter.
        LayoutParams place = new LayoutParams(px(740), LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        place.topMargin = px(m.heightPixels > m.widthPixels ? 170 : 28);
        addView(box, place);
        place.bottomMargin = px(28);  // A page with no room for all of it scrolls.
        if (tab == WIFI) { direct = true; this.tab = FRAME; showWifi(); } else if (!prefs.hasHome) showHome(); else if (tab == FIND) showFind(""); else showMain();
    }

    /** The map behind has changed. */
    void glassChanged() { back.invalidate(); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int edge = px(EDGE);
        back.layout(box.getLeft() - edge, box.getTop() - edge, box.getRight() + edge, box.getBottom() + edge);
    }

    private int px(float v) { return Math.round(v * unit); }

    private GradientDrawable round(int color, float radius, int edge) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius * unit);
        if (edge != 0) d.setStroke(Math.max(1, px(1)), edge);
        return d;
    }

    private TextView label(String s, float size, int color, Typeface face) {
        TextView t = new TextView(activity);
        t.setText(s);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * unit);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    /** A rounded shape that lights up while touched. */
    private StateListDrawable touchable(int color, int down, float radius) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[] {android.R.attr.state_pressed}, round(down, radius, 0));
        d.addState(new int[0], round(color, radius, 0));
        return d;
    }

    private TextView button(String s, boolean strong, OnClickListener action) {
        TextView t = label(s, 18, strong ? INK : TEXT, medium);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine();
        t.setMinHeight(px(50));
        t.setPadding(px(22), 0, px(22), 0);
        t.setBackground(strong ? touchable(accent, pressedAccent, 25) : touchable(0x33ffffff, 0x66ffffff, 25));
        t.setOnClickListener(action);
        return t;
    }

    /** Back: from the keyboard to the settings list, and from the list to the map. */
    boolean back() {
        if (at == NETWORK) { showWifi(); return true; }
        if (at == NETWORKS && direct) return false;
        if (at == NETWORKS || at == ZONES || at == RESET || at == NAMING || at == ASSISTANT || at == ALEXA) { showMain(); return true; }
        if (at == ASSISTING) { asker.run(); return true; }
        if (finding) {
            if (operated != null) {
                String said = typed;
                if (typing) showFind(operated); else { showOperated(operated); type(said); }
                return true;
            }
            if (typing) return false;
            showFind(typed);
            return true;
        }
        if (typing && prefs.hasHome) { showMain(); return true; }
        return false;
    }

    private void header(String title, String action, OnClickListener onAction) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label(title, 27, Color.WHITE, medium), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (action != null) row.addView(button(action, false, onAction));
        box.addView(row);
    }

    // ------------------------------------------------------------ the three pages

    /** Called when the panel goes away. */
    void closed() { at = OTHER; main.removeCallbacks(count); search++; Named.forget(); wifiOff(); host.assistant().watch(null); host.alexa().watch(null); host.sounds().enough(); }

    private void wifiOff() {
        if (networks != null) networks.close();
        networks = null;
    }

    void zoneChanged() { if (at == TABS && tab == FRAME) showMain(); }

    /** Something was changed from elsewhere. */
    void told() { if (at == TABS) showMain(); }

    /** Knows how far down it should be before it has been laid out: a page can be made anew twice in a row before that. */
    private final class Scroller extends android.widget.ScrollView {
        private int to;
        Scroller(int to) { super(activity); this.to = to; }
        int place() { return to > 0 ? to : getScrollY(); }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (to > 0 && getChildAt(0).getHeight() > 0) { int y = to; to = 0; scrollTo(0, y); }
        }
        @Override protected void onScrollChanged(int x, int y, int oldX, int oldY) {
            super.onScrollChanged(x, y, oldX, oldY);
            if (at == TABS && this == scroll) mainAt = y;
        }
    }

    /** Room for more than fits. to: how far down it starts. */
    private LinearLayout scroller(float top, final int to) {
        Scroller s = new Scroller(to);
        s.setScrollbarFadingEnabled(false);  // Shows that there is more.
        s.setOverScrollMode(OVER_SCROLL_NEVER);
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        s.addView(page);
        box.addView(s, spaced(top));
        scroll = s;
        return page;
    }

    private void showMain() {
        wifiOff();
        typing = false;
        search++;
        int from = tab != shownTab ? 0 : at == TABS && scroll != null ? scroll.place() : mainAt;  // Stays where it was, after a change or on another page.
        mainAt = from;
        shownTab = tab;
        at = TABS;
        clocks.clear();
        main.removeCallbacks(count);
        box.removeAllViews();
        header("Settings", "Done", v -> host.close());
        final int[] tabs = {WATCHING, SHIPS, TRAINS, ROADS, SPACE, MAP, FRAME};
        int chosen = 0;
        for (int i = 0; i < tabs.length; i++) if (tabs[i] == tab) chosen = i;
        segments(box, new String[] {"Aircraft", "Ships", "Trains", "Roads", "Space", "Map", "Frame"}, chosen, 20, i -> { tab = tabs[i]; removed = null; showMain(); });
        LinearLayout page = scroller(0, from);
        if (tab == WATCHING) watchingPage(page); else if (tab == SHIPS) shipsPage(page); else if (tab == TRAINS) trainsPage(page); else if (tab == ROADS) roadsPage(page); else if (tab == SPACE) spacePage(page); else if (tab == MAP) mapPage(page); else framePage(page);
    }

    private void watchingPage(LinearLayout page) {
        toggle(group(page), "Aircraft", "Show planes and airports on the map", prefs.planes, true, () -> prefs.planes = !prefs.planes);
        if (!prefs.planes) return;
        int n = prefs.tails.size();
        int all = n + prefs.trips.size();
        if (all == 0) {
            LinearLayout empty = group(page);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(px(24), px(34), px(24), px(34));
            empty.addView(label("No planes yet", 22, TEXT, medium));
            TextView t = label("Add a tail number and the map will follow that plane whenever it flies.", 17, SOFT, regular);
            t.setPadding(0, px(6), 0, px(20));
            empty.addView(t);
            empty.addView(button("Add a tail number", true, v -> showTail()));
        } else {
            TextView tip = label(all == 1 ? "Tap to add a nickname" : "The map follows the first one on this list that's flying. Tap one to add a nickname", 15, SOFT, regular);
            tip.setPadding(px(4), 0, 0, 0);
            page.addView(tip, spaced(0));
            for (int i = 0; i < prefs.trips.size(); i++) page.addView(flight(i, all), listed());
            for (int i = 0; i < n; i++) page.addView(tail(i, all), listed());
            if (n < Prefs.MAX_TAILS) page.addView(add("+  Add a tail number", this::showTail), listed());
        }
        if (removed != null && !removed.startsWith(AIRPORT)) {
            final String tail = removed;
            undo(page, prefs.called(tail), () -> {
                if (!prefs.watches(tail) && prefs.tails.size() < Prefs.MAX_TAILS) prefs.tails.add(Math.min(removedAt, prefs.tails.size()), tail);
                prefs.save();
                host.tailsChanged();
            });
        }
        LinearLayout g = group(page);
        toggle(g, "Follow automatically", prefs.trips.isEmpty() ? "Move the map to planes on your list when they fly" : "Move the map to flights and planes on your list when they fly", prefs.autoFollow, true, () -> prefs.autoFollow = !prefs.autoFollow);
        if (prefs.autoFollow) toggle(g, "Only near home", "Only follow planes within " + prefs.distance(Tracker.NEAR_KM) + " of home", prefs.nearOnly, () -> prefs.nearOnly = !prefs.nearOnly);
        airportsPart(page);
    }

    private void undo(LinearLayout page, String name, final Runnable bring) {
        LinearLayout line = new LinearLayout(activity);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(label(name + " removed", 17, SOFT, regular), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        line.addView(button("Undo", false, v -> { removed = null; bring.run(); showMain(); }));
        page.addView(line, spaced(10));
    }

    /** The watched airports, on the same page as the planes. */
    private void airportsPart(LinearLayout page) {
        int n = prefs.airports.size();
        TextView tip = label(n == 0 ? "Add an airport, or tap any airport on the map to see arrivals and departures" : "Tap an airport on the map to see arrivals and departures", 15, SOFT, regular);
        tip.setPadding(px(4), 0, 0, 0);
        page.addView(tip, spaced(22));
        for (int i = 0; i < n || (i == n && n < Prefs.MAX_AIRPORTS); i += 2) {
            LinearLayout line = new LinearLayout(activity);
            for (int j = i; j < i + 2; j++) {
                line.addView(j < n ? airport(prefs.airports.get(j)) : j == n && n < Prefs.MAX_AIRPORTS ? add("+  Add an airport", this::showAirport) : new View(activity), cell(j > i));
            }
            page.addView(line, spaced(10));
        }
        if (removed != null && removed.startsWith(AIRPORT)) {
            final String code = removed.substring(AIRPORT.length());
            Airports.Airport a = host.airport(code);
            undo(page, a == null ? code : a.shown(), () -> {
                if (!prefs.airports.contains(code) && prefs.airports.size() < Prefs.MAX_AIRPORTS) prefs.airports.add(code);
                prefs.save();
                host.airportsChanged();
            });
        }
        if (n > 0) toggle(group(page), "Landing and takeoff alerts", "Show a message on the map for the airports on your list", prefs.airportAlerts, () -> prefs.airportAlerts = !prefs.airportAlerts);
    }

    private void shipsPage(LinearLayout page) {
        toggle(group(page), "Cruise ships", "Show cruise ships and ports on the map", prefs.ships, true, () -> prefs.ships = !prefs.ships);
        if (!prefs.ships) return;
        int n = prefs.fleet.size();
        TextView tip = label(n == 0 ? "Add a ship to keep track of it on the map" : "Tap a ship to find it on the map", 15, SOFT, regular);
        tip.setPadding(px(4), 0, 0, 0);
        page.addView(tip, spaced(14));
        for (int i = 0; i < n || (i == n && n < Prefs.MAX_SHIPS); i += 2) {
            LinearLayout line = new LinearLayout(activity);
            for (int j = i; j < i + 2; j++) line.addView(j < n ? ship(prefs.fleet.get(j)) : j == n && n < Prefs.MAX_SHIPS ? add("+  Add a ship", this::showShip) : new View(activity), cell(j > i));
            page.addView(line, spaced(10));
        }
        if (removed != null && removed.indexOf(' ') > 0) {
            final String[] r = removed.split(" ", 2);
            undo(page, r[1], () -> prefs.sail(Ship.add(Long.parseLong(r[0]), r[1]), true));
        }
        portsPart(page);
    }

    private void trainsPage(LinearLayout page) {
        LinearLayout g = group(page);
        toggle(g, "Passenger trains", "Show Amtrak, Brightline and VIA Rail trains on the map", prefs.trains, true, () -> prefs.trains = !prefs.trains);
        toggle(g, "City trains", "Show subways and local trains over Boston, Denver or Pittsburgh", prefs.metro, true, () -> prefs.metro = !prefs.metro);
        if (prefs.metro) {
            final Permit p = host.permit();
            row(g, "Pittsburgh light rail", p.state()).addView(prefs.pittsburgh ? button("Remove", false, v -> { p.withdraw(); host.settingsChanged(); showMain(); }) : button("Read the terms", false, v -> showTerms()));
            if (prefs.pittsburgh && !Transit.PITTSBURGH.there) follow(p, p.state(), search);
        }
        if (prefs.trains) ridesPart(page);
        if (prefs.trains || prefs.metro) stationsPart(page);
    }

    /** Says how far the frame is with Pittsburgh's lines, as long as the page is open. */
    private void follow(final Permit p, final String was, final int asked) {
        main.postDelayed(() -> { if (search != asked || at != TABS || tab != TRAINS) return; if (p.state().equals(was)) follow(p, was, asked); else showMain(); }, 2000);
    }

    /** The license of Pittsburgh's data, as it is on its operator's site just now. The button to agree is below its end. */
    private void showTerms() {
        page(OTHER, "Pittsburgh's terms", "Cancel", v -> showMain());
        final int asked = search;
        final LinearLayout list = scroller(18, 0);
        say(list, "Pittsburgh Regional Transit gives its data to people who accept these terms. The frame then gets its timetable, 20 MB, and where its trains are directly from there, and the timetable again every month.");
        final TextView text = label("Loading the terms\u2026", 16, TEXT, regular);
        text.setPadding(px(4), px(18), px(4), px(18));
        list.addView(text);
        host.terms(s -> {
            if (search != asked) return;  // Somebody went on.
            if (s == null) { text.setText("The terms couldn't be loaded from " + Permit.TERMS + ". Try again later."); return; }
            text.setText(Permit.TERMS + "\n\n" + s);
            say(list, "With I agree you accept these terms for yourself. Remove, on the page before, ends that and deletes the data.");
            list.addView(button("I agree", true, v -> { host.permit().agree(); host.settingsChanged(); showMain(); }), spaced(18));
        });
    }

    private void ridesPart(LinearLayout page) {
        int n = prefs.rides.size();
        TextView tip = label(n == 0 ? "Add a train and the map will follow it whenever it runs" : "Tap a train to find it on the map", 15, SOFT, regular);
        tip.setPadding(px(4), 0, 0, 0);
        page.addView(tip, spaced(14));
        for (int i = 0; i < n || (i == n && n < Prefs.MAX_TRAINS); i += 2) {
            LinearLayout line = new LinearLayout(activity);
            for (int j = i; j < i + 2; j++) line.addView(j < n ? train(prefs.rides.get(j)) : j == n && n < Prefs.MAX_TRAINS ? add("+  Add a train", this::showTrain) : new View(activity), cell(j > i));
            page.addView(line, spaced(10));
        }
        if (removed != null && removed.indexOf(' ') > 0 && !removed.startsWith(HALT)) {
            final String[] r = removed.split(" ", 2);
            undo(page, r[1] + " " + Railway.number(r[0]), () -> prefs.ride(r[0], r[1], true));
        }
    }

    /** The watched stations, on the same page as the trains. */
    private void stationsPart(LinearLayout page) {
        host.railway().places();
        int n = prefs.stations.size();
        TextView tip = label(n == 0 ? "Watch a station to know when trains come and go" : "Tap a station to go to it", 15, SOFT, regular);
        tip.setPadding(px(4), 0, 0, 0);
        page.addView(tip, spaced(22));
        for (int i = 0; i < n || (i == n && n < Prefs.MAX_STATIONS); i += 2) {
            LinearLayout line = new LinearLayout(activity);
            for (int j = i; j < i + 2; j++) line.addView(j < n ? station(prefs.stations.get(j)) : j == n && n < Prefs.MAX_STATIONS ? add("+  Add a station", this::showStation) : new View(activity), cell(j > i));
            page.addView(line, spaced(10));
        }
        if (removed != null && removed.startsWith(HALT)) {
            final String[] r = removed.substring(1).split(" ", 2);
            undo(page, r[1], () -> prefs.station(r[0], r[1], true));
        }
        if (n == 0) return;
        LinearLayout g = group(page);
        toggle(g, "Station chimes", prefs.sounds ? "Play when a train arrives at a watched station or leaves it" : "Sounds are off. Turn them on under Frame to hear the chimes", prefs.stationChimes, () -> prefs.stationChimes = !prefs.stationChimes);
        if (prefs.trains) toggle(g, "Notify on the map", "Show a message when a passenger train arrives there or leaves", prefs.stationAlerts, () -> prefs.stationAlerts = !prefs.stationAlerts);
        if (prefs.metro) toggle(g, "Notify about city trains", "Show a message for subways and local trains too. There can be many", prefs.metroAlerts, () -> prefs.metroAlerts = !prefs.metroAlerts);
    }

    private View station(final String kept) {
        final String id = Prefs.first(kept), name = kept.substring(id.length() + 1);
        boolean off = id.startsWith("V") ? !prefs.trains : !prefs.metro || !Transit.of(id).there;
        LinearLayout t = chip(name, off ? "Turned off" : id.startsWith("V") ? "Passenger trains" : Transit.of(id).name, "Remove " + name, () -> {
            prefs.station(id, "", false);
            removed = HALT + kept;
            host.settingsChanged();
        });
        t.setBackground(touchable(0x1fffffff, 0x40ffffff, 22));
        if (!off) t.setOnClickListener(v -> { host.close(); host.train(id); });
        return t;
    }

    private void showStation() {
        at = OTHER;
        keyboard("Add a station", "Enter the station's name, like " + (prefs.trains ? "South Station" : "Union Station"), true, "Search", this::findStation);
    }

    private void findStation(String s) {
        results.removeAllViews();
        List<String[]> found = host.railway().stations(s);
        if (found.isEmpty()) { warn(s.trim().length() < 2 ? "Enter a name first." : "No station with that name. Check the spelling."); return; }
        if (found.size() == 1) { addStation(found.get(0)); return; }
        note.setTextColor(SOFT);
        note.setText(found.size() > 4 ? found.size() + " stations. Choose one, or enter more of its name" : "Choose the station");
        for (final String[] one : found.subList(0, Math.min(4, found.size()))) {
            TextView b = button(one[1] + ", " + one[2], false, v -> addStation(one));
            b.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = px(6);
            results.addView(b, lp);
        }
    }

    private void addStation(String[] one) {
        if (prefs.station(one[0])) { warn(one[1] + " is already on your list."); return; }
        if (prefs.stations.size() < Prefs.MAX_STATIONS) { prefs.station(one[0], one[1], true); prefs.held = one[0]; }  // The map goes there, as after Watch on its card.
        prefs.save();
        removed = null;
        host.settingsChanged();
        showMain();
    }

    private void roadsPage(LinearLayout page) {
        toggle(group(page), "Major roads", "Highlight interstates and major highways on the map. United States only", prefs.roads, () -> prefs.roads = !prefs.roads);
    }

    private View train(final String kept) {
        final String key = kept.substring(0, kept.indexOf(' ')), name = kept.substring(kept.indexOf(' ') + 1) + " " + Railway.number(key);
        String[] state = Times.halves(host.railway().state(key));
        LinearLayout t = chip(name, state[1] == null ? state[0] : state[0] + "\n" + state[1], "Remove " + name, () -> {
            prefs.ride(key, "", false);
            removed = kept;
            host.settingsChanged();
        });
        t.setBackground(touchable(0x1fffffff, 0x40ffffff, 22));
        t.setOnClickListener(v -> { host.close(); host.train(key); });
        return t;
    }

    private void showTrain() {
        at = OTHER;
        keyboard("Add a train", "Enter the train's name or number, like Acela or 2162", true, "Search", this::findTrain);
    }

    private void findTrain(String s) {
        results.removeAllViews();
        List<Train> found = host.railway().like(s);
        final String number = s.trim();
        if (found.isEmpty() && number.matches("\\d{1,4}")) { addTrain("T" + number, "Amtrak"); return; }  // It may run tomorrow.
        if (found.isEmpty()) { warn(number.length() < 2 ? "Enter a name or number first." : "No train with that name is running now. You can also add one by its number."); return; }
        if (found.size() == 1) { addTrain(found.get(0).key(), found.get(0).name()); return; }
        note.setTextColor(SOFT);
        note.setText(found.size() > 4 ? found.size() + " trains. Choose one, or enter its number" : "Choose the train");
        for (final Train t : found.subList(0, Math.min(4, found.size()))) {
            TextView b = button(t.title() + ", " + t.from + " to " + t.to, false, v -> addTrain(t.key(), t.name()));
            b.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = px(6);
            results.addView(b, lp);
        }
    }

    private void addTrain(String key, String name) {
        if (prefs.rides(key)) { warn(name + " " + Railway.number(key) + " is already on your list."); return; }
        if (prefs.rides.size() < Prefs.MAX_TRAINS) { prefs.ride(key, name, true); prefs.held = key; }  // The map goes there, as after Watch on its card.
        prefs.save();
        removed = null;
        host.settingsChanged();
        showMain();
    }

    /** The watched ports, on the same page as the ships. */
    private void portsPart(LinearLayout page) {
        int n = prefs.ports.size();
        TextView tip = label(n == 0 ? "Watch a port to see which ships come and go" : "Tap a port to go to it", 15, SOFT, regular);
        tip.setPadding(px(4), 0, 0, 0);
        page.addView(tip, spaced(22));
        for (int i = 0; i < n || (i == n && n < Prefs.MAX_PORTS); i += 2) {
            LinearLayout line = new LinearLayout(activity);
            for (int j = i; j < i + 2; j++) line.addView(j < n ? port(prefs.ports.get(j)) : j == n && n < Prefs.MAX_PORTS ? add("+  Add a port", this::showPort) : new View(activity), cell(j > i));
            page.addView(line, spaced(10));
        }
        if (removed != null && removed.indexOf(' ') < 0) {
            final String code = removed;
            Ship.Port p = Ship.port(code);
            undo(page, p == null ? code : p.name, () -> {
                if (!prefs.ports.contains(code) && prefs.ports.size() < Prefs.MAX_PORTS) prefs.ports.add(code);
                prefs.save();
                host.settingsChanged();
            });
        }
        if (n > 0) toggle(group(page), "Notify on the map", "Show a message when a ship arrives at a watched port or leaves it", prefs.portAlerts, () -> prefs.portAlerts = !prefs.portAlerts);
    }

    private View port(final String code) {
        final Ship.Port p = Ship.port(code);
        String name = p == null ? code : p.name, there = p == null ? "" : host.watchedPort(p);
        LinearLayout t = chip(name, there.isEmpty() ? "Quiet" : there, "Remove " + name, () -> {
            prefs.ports.remove(code);
            prefs.save();
            removed = code;
            host.settingsChanged();
        });
        t.setBackground(touchable(0x1fffffff, 0x40ffffff, 22));
        if (p != null) t.setOnClickListener(v -> { host.close(); host.port(p); });
        return t;
    }

    private void showPort() {
        at = OTHER;
        keyboard("Add a port", "Enter the port name, like Miami or Cozumel", true, "Search", this::findPort);
    }

    private void findPort(String s) {
        results.removeAllViews();
        List<Named.Hit> found = new ArrayList<>();
        for (Named.Hit h : Named.find(s, true)) if (h.port != null) found.add(h);
        if (found.isEmpty()) { warn(s.trim().length() < 2 ? "Enter a name first." : "No cruise port with that name. Check the spelling."); return; }
        Named.Hit sure = Named.meant(found, false);
        if (sure != null) { addPort(sure.port); return; }
        note.setTextColor(SOFT);
        note.setText(found.get(0).rank == Named.MISTAKE ? "Did you mean one of these?" : "Choose the port");
        for (final Named.Hit h : found.subList(0, Math.min(4, found.size()))) {
            TextView b = button(h.port.name + (h.also.isEmpty() ? "" : ", " + h.also), false, v -> addPort(h.port));
            b.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = px(6);
            results.addView(b, lp);
        }
    }

    private void addPort(Ship.Port p) {
        if (prefs.ports.contains(p.code)) { warn(p.name + " is already on your list."); return; }
        if (prefs.ports.size() < Prefs.MAX_PORTS) { prefs.ports.add(p.code); prefs.held = p.id; }  // The map goes there, as after Watch on its card.
        prefs.save();
        removed = null;
        host.settingsChanged();
        showMain();
    }

    private View ship(final String kept) {
        final Ship s = Ship.of(Long.parseLong(kept.substring(0, kept.indexOf(' '))));
        final String name = kept.substring(kept.indexOf(' ') + 1);
        String[] state = Times.halves(s == null ? "" : host.shipState(s));  // Half as wide as a plane's, so two times go below each other.
        LinearLayout t = chip(name, state[1] == null ? state[0] : state[0] + "\n" + state[1], "Remove " + name, () -> {
            if (s != null) prefs.sail(s, false); else { prefs.fleet.remove(kept); prefs.save(); }
            removed = kept;
            host.settingsChanged();
        });
        t.setBackground(touchable(0x1fffffff, 0x40ffffff, 22));
        if (s != null) t.setOnClickListener(v -> { host.close(); host.ship(s); });
        return t;
    }

    private void showShip() {
        at = OTHER;
        keyboard("Add a ship", "Enter the ship's name, like Icon of the Seas", true, "Search", this::findShip);
    }

    private void findShip(final String s) {
        results.removeAllViews();
        List<Ship> known = Ship.like(s);
        if (!known.isEmpty()) { offer(known, null); return; }
        if (s.trim().length() < 3) { warn("Enter a name first."); return; }
        final int mine = ++search;
        note.setTextColor(SOFT);
        note.setText("Searching\u2026");
        new Thread(() -> {
            List<String[]> found = null;
            try { found = Ships.search(Net::small, s.trim()); } catch (IOException | org.json.JSONException | RuntimeException e) { android.util.Log.i("FlightFrame", "ship search: " + e); }
            final List<String[]> list = found;
            main.post(() -> {
                if (mine != search) return;
                if (list == null) warn("Search isn't working right now. Try again in a minute."); else if (list.isEmpty()) warn("No passenger ship found with that name."); else offer(null, list);
            });
        }).start();
    }

    /** Ships to choose from: known ones, or others as number, name and length. */
    private void offer(List<Ship> known, List<String[]> others) {
        note.setTextColor(SOFT);
        note.setText("Choose a ship");
        int n = Math.min(4, known != null ? known.size() : others.size());
        for (int i = 0; i < n; i++) {
            final Ship s = known == null ? null : known.get(i);
            final String[] o = s == null ? others.get(i) : null;
            TextView b = button(s != null ? s.name + (s.guest() ? "" : ", " + s.line) : o[1] + (o[2].isEmpty() ? "" : ", " + (prefs.miles ? Math.round(Integer.parseInt(o[2]) * 3.28084f) + " ft" : o[2] + " m")), false, v -> {
                Ship it = s != null ? s : Ship.add(Long.parseLong(o[0]), o[1]);
                if (!prefs.sails(it)) prefs.sail(it, true);
                removed = null;
                host.settingsChanged();
                showMain();
            });
            b.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = px(6);
            results.addView(b, lp);
        }
    }

    // ------------------------------------------------------------ space

    private final java.util.LinkedHashMap<Launch, TextView> clocks = new java.util.LinkedHashMap<>();  // On the page just now: how long until each leaves.
    private int launchesFor;  // Which list that was.
    private final Runnable count = this::count;
    private RocketArt art;

    private void spacePage(LinearLayout page) {
        LinearLayout g = group(page);
        toggle(g, "Rocket launches", "Follow US launches on the map. Search LAUNCH for a demo", prefs.launches, true, () -> prefs.launches = !prefs.launches);
        toggle(g, "Space stations", "Show them on the map, with an alert before one passes over", prefs.orbits, () -> prefs.orbits = !prefs.orbits);
        if (!prefs.launches) return;
        Launches source = host.space().source;
        launchesFor = source.version;
        long now = System.currentTimeMillis();
        List<Launch> all = source.ahead(now);
        TextView tip = label(all.isEmpty() ? "The launch schedule hasn't loaded yet. The frame will keep trying" : "Upcoming launches. Tap one to see its launch pad", 15, SOFT, regular);
        tip.setPadding(px(4), 0, 0, 0);
        page.addView(tip, spaced(14));
        for (Launch l : all) page.addView(launch(l, now), spaced(8));
        if (!all.isEmpty() && source.listed > Launches.NO_TIME) {
            TextView from = label("Source: The Space Devs, " + android.text.format.DateFormat.format("MMM d", source.listed) + ", " + prefs.time(source.listed) + ". Times often change", 14, SOFT, regular);
            from.setPadding(px(4), 0, 0, 0);
            page.addView(from, spaced(12));
        }
        main.postDelayed(count, 1000 - now % 1000);
    }

    /** Once a second while the list is on the screen. */
    private void count() {
        if (at != TABS || tab != SPACE || !prefs.launches) return;
        long now = System.currentTimeMillis();
        boolean stale = host.space().source.version != launchesFor;
        for (java.util.Map.Entry<Launch, TextView> e : clocks.entrySet()) {
            stale |= !e.getKey().coming(now);
            String s = e.getKey().left(now, true);
            if (!s.contentEquals(e.getValue().getText())) e.getValue().setText(s);
        }
        if (stale) showMain(); else main.postDelayed(count, 1000 - now % 1000);
    }

    private View launch(final Launch l, long now) {
        LinearLayout t = new LinearLayout(activity);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(14), px(8), px(20), px(8));
        t.addView(new Standing(l.kind), new LinearLayout.LayoutParams(px(56), px(84)));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(px(12), 0, px(12), 0);
        words.addView(line(l.name(), 20, TEXT, medium));
        words.addView(line(l.mission.isEmpty() ? l.maker : l.mission, 16, TEXT, regular));
        words.addView(line(l.from(), 14, SOFT, regular));
        words.addView(line(l.when(prefs) + (l.exact && l.status == Launch.LIKELY ? ", not confirmed" : ""), 14, SOFT, regular));
        t.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        boolean set = l.exact && l.status != Launch.HOLD;
        TextView left = line(l.left(now, true), set ? 22 : 16, l.status == Launch.HOLD ? WARN : set ? TEXT : SOFT, medium);
        left.setFontFeatureSettings("tnum");
        t.addView(left);
        clocks.put(l, left);
        t.setBackground(l.hop() ? round(0x1fffffff, 22, 0) : touchable(0x1fffffff, 0x40ffffff, 22));
        if (!l.hop()) t.setOnClickListener(v -> { host.close(); host.space().look(l); });
        return t;
    }

    private TextView line(String s, float size, int color, Typeface face) {
        TextView t = label(s, size, color, face);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** A rocket as it stands on its pad. Kept as a finished picture, so that the list scrolls easily, and not painted by the graphics chip, which blurs it: see Scene.sharp. */
    private final class Standing extends View {
        private final Rocket kind;
        Standing(Rocket kind) { super(activity); this.kind = kind; setLayerType(LAYER_TYPE_SOFTWARE, null); if (art == null) art = new RocketArt(); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float wide = kind.first.wide + (kind.boosters > 0 ? 2.4f * kind.booster.wide : 0) + (kind.wings ? 5 : 0), size = Math.min(getHeight() * 0.96f / kind.tall(), getWidth() * 0.9f / wide);
            c.translate(getWidth() / 2f, getHeight() * 0.98f);
            c.scale(size, size);
            art.whole(c, kind, kind.boosters > 0, true);
        }
    }

    private View airport(final String code) {
        Airports.Airport a = host.airport(code);
        return chip(a == null ? code : a.shown(), a == null ? "" : a.place, "Remove " + code, () -> {
            prefs.airports.remove(code);
            prefs.save();
            removed = AIRPORT + code;
            host.airportsChanged();
        });
    }

    private LinearLayout.LayoutParams cell(boolean second) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(66), 1);
        lp.leftMargin = second ? px(10) : 0;
        return lp;
    }

    private LinearLayout.LayoutParams spaced(float top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(top);
        return lp;
    }

    private LinearLayout.LayoutParams listed() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(62));
        lp.topMargin = px(8);
        return lp;
    }

    /** A looked up flight. All of them come before the tails. */
    private View flight(final int at, int all) {
        final Trip t = prefs.trips.get(at);
        LinearLayout row = chip(all > 1 ? at + 1 + ".  " : "", t.number, () -> { removed = null; host.unwatch(t); });
        arrows(row, prefs.trips, at, prefs.called(t.number));
        return row;
    }

    private View tail(final int at, int all) {
        final String tail = prefs.tails.get(at);
        LinearLayout row = chip(all > 1 ? prefs.trips.size() + at + 1 + ".  " : "", tail, () -> {
            prefs.tails.remove(tail);
            prefs.save();
            removed = tail;
            removedAt = at;
            host.tailsChanged();
        });
        arrows(row, prefs.tails, at, prefs.called(tail));
        return row;
    }

    /** The list is in order of priority: two buttons to change it, the one that leads nowhere faded. */
    private void arrows(LinearLayout row, final List<?> list, final int at, String called) {
        if (list.size() < 2) return;
        for (int i = 0; i < 2; i++) {
            final int to = i == 0 ? at - 1 : at + 1;
            TextView b = small(i == 0 ? "\u2191" : "\u2193", "Move " + called + (i == 0 ? " up" : " down"), () -> {
                if (Math.max(at, to) < list.size()) java.util.Collections.swap(list, at, to);  // A flight may have landed and left meanwhile.
                prefs.save();
                removed = null;
                host.tailsChanged();
            });
            b.setTextColor(TEXT);
            b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(24));
            b.setBackground(touchable(0x33ffffff, 0x80ffffff, 25));
            if (to < 0 || to >= list.size()) { b.setAlpha(0.3f); b.setOnClickListener(null); b.setClickable(false); }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(64), px(50));
            lp.rightMargin = px(8);
            row.addView(b, 1 + i, lp);
        }
    }

    /** A watched tail or flight: by its nickname, with the number below. Tapping it names it. */
    private LinearLayout chip(String place, final String tail, Runnable remove) {
        String called = prefs.called(tail), state = host.tailState(tail);
        LinearLayout t = chip(place + called, called.equals(tail) ? state : tail + (state.isEmpty() ? "" : " \u00b7 " + state), "Remove " + called, remove);
        t.setBackground(touchable(0x1fffffff, 0x40ffffff, 22));
        t.setOnClickListener(v -> showName(tail));
        return t;
    }

    private void showName(final String tail) {
        at = NAMING;
        removed = null;
        keyboard("Nickname for " + tail, "For example, Dad's plane. Leave blank to show the number", true, "Save", s -> {
            if (s.trim().length() > Prefs.MAX_NAME) { warn("Names can be up to " + Prefs.MAX_NAME + " characters long."); return; }
            prefs.name(tail, s);
            host.settingsChanged();
            showMain();
        });
        String now = prefs.nickname(tail);
        if (now.isEmpty()) return;
        typed = now;
        caret = now.length();
        showTyped();
    }

    private LinearLayout chip(String name, String detail, String says, final Runnable remove) {
        LinearLayout t = new LinearLayout(activity);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(20), 0, px(8), 0);
        t.setBackground(round(0x1fffffff, 22, 0));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView n = label(name, 20, TEXT, medium);
        n.setSingleLine();
        n.setEllipsize(TextUtils.TruncateAt.END);
        words.addView(n);
        String[] lines = detail.split("\n");
        for (String l : lines) {
            TextView d = label(l, lines.length > 1 ? 13 : 14, SOFT, regular);
            d.setSingleLine();
            d.setIncludeFontPadding(lines.length == 1);
            d.setEllipsize(TextUtils.TruncateAt.END);
            words.addView(d);
        }
        t.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        t.addView(small("\u2715", says, remove), new LinearLayout.LayoutParams(px(50), px(50)));
        return t;
    }

    private TextView small(String sign, String says, final Runnable action) {
        TextView x = label(sign, 18, SOFT, regular);
        x.setGravity(Gravity.CENTER);
        x.setContentDescription(says);
        x.setBackground(touchable(0, 0x4dffffff, 25));
        x.setOnClickListener(v -> { action.run(); showMain(); });
        return x;
    }

    private View add(String words, final Runnable action) {
        TextView t = label(words, 18, TEXT, medium);
        t.setGravity(Gravity.CENTER);
        t.setBackground(touchable(0x33ffffff, 0x66ffffff, 22));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    private void mapPage(LinearLayout page) {
        LinearLayout g = group(page);
        row(g, "Home", prefs.homeName).addView(button("Change", false, v -> showHome()));

        final TextView size = label(across(), 17, TEXT, medium);
        size.setGravity(Gravity.CENTER);
        LinearLayout step = row(g, "Home view", "How far out the map zooms at home");
        step.addView(round("\u2212", v -> zoomHome(-0.5f, size)));
        step.addView(size, new LinearLayout.LayoutParams(px(130), ViewGroup.LayoutParams.WRAP_CONTENT));
        step.addView(round("+", v -> zoomHome(0.5f, size)));

        toggle(g, "Night map", "Show city lights where it's dark", prefs.nightMap, () -> prefs.nightMap = !prefs.nightMap);
        toggle(g, "Weather", "Show rain, snow and storms where radar is available", prefs.weather, () -> prefs.weather = !prefs.weather);
        toggle(g, "Clouds", "Show clouds from satellite images, updated hourly", prefs.clouds, () -> prefs.clouds = !prefs.clouds);

        List<String> some = new java.util.ArrayList<>();
        if (prefs.planes) some.add("cool planes");
        if (prefs.ships) some.add("ships");
        if (prefs.trains) some.add("trains");
        String sights = TextUtils.join(", ", some).replaceFirst(", (\\w+)$", " and $1");
        toggle(g, "World tour", sights.isEmpty() ? "Turn on aircraft, ships or trains to use it" : "Visit " + sights + " when nothing is being followed", prefs.tour, () -> prefs.tour = !prefs.tour);

        if (prefs.planes) planesPart(g);

        LinearLayout units = row(g, "Units", null);
        LinearLayout pick = new LinearLayout(activity);
        segments(pick, new String[] {"Miles", "Kilometers"}, prefs.miles ? 0 : 1, 0, i -> { prefs.miles = i == 0; changed(); });
        units.addView(pick, new LinearLayout.LayoutParams(px(290), ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void planesPart(LinearLayout g) {
        toggle(g, "Rare aircraft", "Show an alert when a rare plane is nearby", prefs.rare, () -> prefs.rare = !prefs.rare);

        toggle(g, "Emergencies", "Follow in the US, alert elsewhere. Search EMERGENCY for a demo", prefs.distress, () -> prefs.distress = !prefs.distress);

        LinearLayout look = row(g, "Plane colors", new String[] {"Real colors, outlined by altitude", "Real colors", "One color, based on altitude"}[prefs.look]);
        LinearLayout looks = new LinearLayout(activity);
        segments(looks, new String[] {"Edge", "Paint", "Classic"}, prefs.look, 0, i -> { prefs.look = i; changed(); });
        look.addView(looks, new LinearLayout.LayoutParams(px(290), ViewGroup.LayoutParams.WRAP_CONTENT));

        toggle(g, "Blinking lights", "Only on the plane you're following or have tapped", prefs.blink, () -> prefs.blink = !prefs.blink);
    }

    private String across() {
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(m);
        return prefs.distance(Geo.kmPerPx(prefs.homeLat, prefs.homeZoom) * m.widthPixels / unit) + " wide";
    }

    private void zoomHome(float by, TextView size) {
        prefs.homeZoom = Math.max(5, Math.min(12, Math.round((prefs.homeZoom + by) * 2) / 2f));
        prefs.save();
        size.setText(across());
        host.homeZoomChanged();
    }

    private View round(String s, OnClickListener action) {
        TextView t = label(s, 26, TEXT, regular);
        t.setGravity(Gravity.CENTER);
        t.setBackground(touchable(0x33ffffff, 0x66ffffff, 25));
        t.setContentDescription(s.equals("+") ? "Closer" : "Wider");
        t.setOnClickListener(action);
        t.setLayoutParams(new LinearLayout.LayoutParams(px(50), px(50)));
        return t;
    }

    private void framePage(LinearLayout page) {
        LinearLayout g = group(page);
        row(g, "Brightness", null).addView(new Slider(Slider.DAY), new LinearLayout.LayoutParams(px(330), px(60)));
        toggle(g, "Dim at night", "Lower the brightness a little after sunset and more overnight", prefs.dims, true, () -> prefs.dims = !prefs.dims);
        if (prefs.dims) row(g, "Night brightness", "Raise it if daytime areas look like night").addView(new Slider(Slider.NIGHT), new LinearLayout.LayoutParams(px(330), px(60)));
        toggle(g, "Night clock", "Show a clock instead of the map overnight", prefs.clock, true, () -> prefs.clock = !prefs.clock);
        if (prefs.nights()) { hours(g, "Starts at", true); hours(g, "Ends at", false); }
        row(g, "Wi-Fi", Wifi.connected(activity) ? "Connected" : "Not connected").addView(button("Set up", false, v -> showWifi()));

        LinearLayout s = group(page);
        toggle(s, "Sounds", "Play when planes, ships or rockets you follow leave or arrive, and for trains at stations you watch", prefs.sounds, true, () -> { prefs.sounds = !prefs.sounds; if (!prefs.sounds) host.sounds().stop(); });
        if (prefs.sounds) {
            row(s, "Volume", !prefs.nights() ? null : "Muted from " + prefs.hour(prefs.nightFrom) + " to " + prefs.hour(prefs.nightUntil) + " " + zoneNow()).addView(new Slider(Slider.VOLUME), new LinearLayout.LayoutParams(px(330), px(60)));
            LinearLayout listen = row(s, "Test sounds", null);
            String[][] all = {{"Plane or train", Sounds.CHIME}, {"Ship", Sounds.HORN}, {"Rocket", Sounds.ROCKET}};
            for (final String[] one : all) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.leftMargin = px(10);
                listen.addView(button(one[0], false, v -> host.sounds().attempt(one[1])), lp);
            }
        }

        LinearLayout t = group(page);
        LinearLayout hours = row(t, "Clock", null), pick = new LinearLayout(activity);
        segments(pick, new String[] {"12-hour", "24-hour"}, prefs.wholeDay ? 1 : 0, 0, i -> { prefs.wholeDay = i == 1; changed(); });
        hours.addView(pick, new LinearLayout.LayoutParams(px(290), ViewGroup.LayoutParams.WRAP_CONTENT));
        row(t, "Time zone", prefs.zone.isEmpty() ? "Automatic" + (prefs.zoneFor.isEmpty() ? "" : ": " + Zones.name(prefs.zoneName)) : Zones.name(prefs.zone)).addView(button("Change", false, v -> showZones()));

        LinearLayout from = group(page);
        row(from, "Alexa", !prefs.alexa && prefs.relay.isEmpty() ? "Control the frame with your voice" : host.alexa().status()).addView(button(!prefs.alexa && prefs.relay.isEmpty() ? "Set up" : "Change", false, v -> showAlexa()));
        host.alexa().watch(() -> { if (tab == FRAME && at == TABS) showMain(); });
        row(from, "Home Assistant", prefs.broker.isEmpty() ? "Connect to your smart home" : host.assistant().status()).addView(button(prefs.broker.isEmpty() ? "Set up" : "Change", false, v -> showAssistant()));
        host.assistant().watch(() -> { if (tab == FRAME && at == TABS) showMain(); });

        LinearLayout u = group(page);
        LinearLayout version = row(u, "Version " + Updates.version(activity), Updates.detail(activity));
        if (!Updates.busy()) version.addView(button(Updates.ready() != null ? "Install" : "Check", Updates.ready() != null, v -> Updates.press(activity)));
        Updates.watch(() -> { if (tab == FRAME && at == TABS) showMain(); });
        if (Admin.owner(activity)) toggle(u, "Automatic updates", "Install new versions overnight", prefs.autoUpdate, () -> prefs.autoUpdate = !prefs.autoUpdate);
        final boolean on = Wireless.on();
        toggle(u, "Wireless debugging", Wireless.detail(), on, true, () -> {
            if (!Wireless.set(!on)) android.widget.Toast.makeText(activity, "Couldn't change wireless debugging on this frame", android.widget.Toast.LENGTH_LONG).show();
        });

        LinearLayout r = group(page);
        row(r, "Android settings", null).addView(button("Open", false, v -> android()));
        row(r, "Reset frame", "Erase all settings and set up the frame again").addView(button("Reset", false, v -> showReset()));
    }

    /** One end of the night hours, half an hour at a time. */
    private void hours(LinearLayout g, String title, final boolean from) {
        final TextView shown = label("", 17, TEXT, medium);
        shown.setGravity(Gravity.CENTER);
        LinearLayout row = row(g, title, null);
        for (int by = -30; by <= 30; by += 60) {
            final int step = by;
            View b = round(by < 0 ? "\u2212" : "+", v -> {
                int next = (from ? prefs.nightFrom : prefs.nightUntil) + step;
                if ((next + 1440) % 1440 == (from ? prefs.nightUntil : prefs.nightFrom)) next += step;  // There is always a night.
                next = (next + 1440) % 1440;
                if (from) prefs.nightFrom = next; else prefs.nightUntil = next;
                prefs.save();
                shown.setText(prefs.hour(next) + " " + zoneNow());
                host.settingsChanged();
            });
            b.setContentDescription(title + (by < 0 ? ", earlier" : ", later"));
            if (by > 0) row.addView(shown, new LinearLayout.LayoutParams(px(130), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(b);
        }
        shown.setText(prefs.hour(from ? prefs.nightFrom : prefs.nightUntil) + " " + zoneNow());
    }

    private String zoneNow() { return prefs.here().name(System.currentTimeMillis()); }

    private void android() {
        try {
            activity.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
        } catch (RuntimeException e) {
            android.widget.Toast.makeText(activity, "Android settings aren't available on this frame", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void page(int which, String title, String action, OnClickListener onAction) {
        at = which;
        typing = false;
        search++;
        box.removeAllViews();
        header(title, action, onAction);
    }

    private void showReset() {
        page(RESET, "Reset this frame?", "Cancel", v -> showMain());
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        box.addView(body);
        say(body, "This erases your location, all settings, and every plane, flight, airport and ship on your lists. You'll start again from the welcome screen. This can't be undone.");
        say(body, "The installed app version and the plane artwork are kept.");
        final boolean[] wifi = {false};
        if (Admin.owner(activity)) toggle(group(body), "Also forget Wi-Fi", "And delete saved maps. Use this before giving the frame away", false, () -> wifi[0] = !wifi[0]);
        body.addView(button("Reset this frame", true, v -> host.startOver(wifi[0])), spaced(20));
    }

    private void showZones() {
        page(ZONES, "Time zone", "Back", v -> showMain());
        LinearLayout list = scroller(18, 0);
        LinearLayout g = group(list);
        zone(g, "", "Automatic", prefs.hasHome ? "Based on your location, " + prefs.homeName : "Based on your location");
        g = group(list);
        for (int i = 0; i < Zones.ALL.length; i++) {
            if (i == 8) g = group(list);  // Below those of the US.
            java.util.TimeZone z = java.util.TimeZone.getTimeZone(Zones.ALL[i][0]);
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(prefs.wholeDay ? "EEE HH:mm" : "EEE h:mm a", java.util.Locale.getDefault());
            f.setTimeZone(z);
            Times.Zone known = Times.named(Zones.ALL[i][0]);
            long now = System.currentTimeMillis();
            zone(g, Zones.ALL[i][0], Zones.ALL[i][1], known == null ? f.format(new java.util.Date()) : Times.week(known.day(now)) + " " + Times.bare(now, known, prefs.wholeDay) + " " + known.name(now));
        }
    }

    private void zone(LinearLayout g, final String id, String name, String detail) {
        LinearLayout r = row(g, name, detail);
        if (prefs.zone.equals(id)) r.addView(tick());
        r.setOnClickListener(v -> {
            prefs.zone = id;
            prefs.zoneFor = "";
            prefs.save();
            if (!id.isEmpty()) Zones.use(activity, id);
            host.zoneChanged();
            host.settingsChanged();
            showMain();
        });
    }

    private TextView tick() {
        TextView t = label("\u2713", 24, accent, medium);
        t.setPadding(px(10), 0, px(14), 0);
        return t;
    }

    // ------------------------------------------------------------ Home Assistant

    private Runnable asker = this::showMain;  // The page that a question was asked from.

    private void showAssistant() {
        asker = this::showAssistant;
        int from = at == ASSISTANT && scroll != null ? scroll.place() : 0;
        page(ASSISTANT, "Home Assistant", "Back", v -> showMain());
        final HomeAssistant a = host.assistant();
        a.watch(() -> { if (at == ASSISTANT) showAssistant(); });
        LinearLayout page = scroller(18, from);
        if (prefs.broker.isEmpty()) {
            say(page, "Add this frame to Home Assistant to change its brightness, turn the weather on or off, or follow a plane from there.");
            say(page, "You'll need the MQTT integration in Home Assistant and a broker, such as Mosquitto. Have the broker's address, user name and password ready.");
            page.addView(button("Set up", true, v -> askBroker(true)), spaced(20));
            return;
        }
        LinearLayout g = group(page);
        toggle(g, "Connect", a.status(), prefs.assistant, true, () -> {
            a.leave();
            prefs.assistant = !prefs.assistant;
            prefs.save();
            a.start();
        });
        row(g, "Frame name", prefs.frameName).addView(button("Change", false, v -> askFrameName()));
        g = group(page);
        row(g, "Broker address", prefs.broker).addView(button("Change", false, v -> askBroker(false)));
        row(g, "User name", prefs.brokerUser.isEmpty() ? "None" : prefs.brokerUser).addView(button("Change", false, v -> askUser(false)));
        row(g, "Password", prefs.brokerPassword.isEmpty() ? "None" : "Saved").addView(button("Change", false, v -> askPassword()));
        say(page, "The connection to the broker isn't encrypted, so only use it on your home network.");
        page.getChildAt(page.getChildCount() - 1).setPadding(px(4), px(14), px(4), 0);
    }

    private void askBroker(final boolean first) {
        asking("Broker address", "Enter an IP address, like 192.168.1.20. Names ending in .local may not work", "Next", SIGNS, prefs.broker, s -> {
            String address = HomeAssistant.address(s);
            if (address == null) { warn("That doesn't look like a valid address."); return; }
            relink(() -> prefs.broker = address, first ? () -> askUser(true) : this::showAssistant);
        });
    }

    private void askUser(final boolean first) {
        asking("User name", "Enter the broker's user name. Leave blank if there isn't one", first ? "Next" : "Save", SMALL, prefs.brokerUser, s ->
                relink(() -> { prefs.brokerUser = s.trim(); if (s.trim().isEmpty()) prefs.brokerPassword = ""; else if (first) prefs.assistant = false; }, first && !s.trim().isEmpty() ? this::askPassword : this::begin));
    }

    private void askPassword() {
        asking("Password", "Enter the broker's password" + (prefs.brokerUser.isEmpty() ? "" : " for " + prefs.brokerUser), "Save", SMALL, "", s -> relink(() -> prefs.brokerPassword = s, this::begin));
    }

    private void askFrameName() {
        asking("Frame name", "For example, Kitchen Frame. Give each frame a different name", "Save", CAPITAL, prefs.frameName, s -> {
            String name = s.trim().replaceAll("\\s+", " ");
            if (name.length() > Prefs.MAX_NAME) { warn("Names can be up to " + Prefs.MAX_NAME + " characters long."); return; }
            prefs.frameName = name.isEmpty() ? Prefs.FRAME : name;
            prefs.save();
            host.alexa().renamed();
            asker.run();
        });
    }

    /** All is known now: connects. */
    private void begin() {
        prefs.assistant = true;
        prefs.save();
        host.assistant().start();
        showAssistant();
    }

    /** Changes where to connect, after taking the device away from where it was. */
    private void relink(Runnable change, Runnable then) {
        host.assistant().leave();
        change.run();
        prefs.save();
        host.assistant().start();
        then.run();
    }

    private void asking(String title, String hint, String go, int first, String now, Submit submit) {
        at = ASSISTING;
        layer = first;
        keyboard(title, hint, true, go, submit);
        typed = now;
        caret = now.length();
        showTyped();
    }

    // ------------------------------------------------------------ Alexa

    private void showAlexa() {
        asker = this::showAlexa;
        int from = at == ALEXA && scroll != null ? scroll.place() : 0;
        page(ALEXA, "Alexa", "Back", v -> showMain());
        final Alexa a = host.alexa();
        a.watch(() -> { if (at == ALEXA) showAlexa(); });
        LinearLayout page = scroller(18, from);
        final boolean known = !Alexa.RELAY.isEmpty();
        if (prefs.relay.isEmpty() && !(known && prefs.alexa)) {
            say(page, "Use an Echo to change the brightness, turn the weather on or off, or follow a plane.");
            say(page, known ? "You'll need the Flight Frame skill in your Alexa account. The frame will then show a four-digit code to say to your Echo. You only do this once."
                    : "You'll need a Flight Frame skill in your Amazon account and the address of its relay. The setup steps are in the alexa folder of the app's source code.");
            page.addView(button(known ? "Turn on" : "Set up", true, v -> { if (known) useRelay(""); else askRelay(); }), spaced(20));
            return;
        }
        LinearLayout g = group(page);
        toggle(g, "Connect", a.status(), prefs.alexa, true, () -> {
            a.leave();
            prefs.alexa = !prefs.alexa;
            prefs.save();
            a.start();
        });
        row(g, "Frame name", prefs.frameName).addView(button("Change", false, v -> askFrameName()));
        if (!prefs.relay.isEmpty()) row(g, "Relay address", prefs.relay).addView(button("Change", false, v -> askRelay()));
        if (!a.code().isEmpty()) {
            LinearLayout c = group(page);
            row(c, "Say this to your Echo", "\u201cAlexa, ask Flight Frame to pair " + a.code().replaceAll("(?<=.)(?=.)", " ") + "\u201d").addView(label(a.code(), 40, accent, medium));
        } else if (prefs.alexa && a.status().equals("Linked")) {
            say(page, "Try saying \u201cAlexa, ask Flight Frame\u2026\u201d followed by:");
            say(page, "\u2026to follow November five six five Alpha Bravo\n\u2026to set the brightness to forty percent\n\u2026to turn the weather off\n\u2026what\u2019s overhead\n\u2026to go home");
        }
    }

    private void askRelay() {
        asking("Relay address", "For example, flight-frame.yourname.workers.dev", "Save", SMALL, prefs.relay, s -> {
            String address = Alexa.address(s);
            if (address == null) { warn("That doesn't look like a valid address."); return; }
            useRelay(address);
        });
    }

    /** "" is the one that is built in. */
    private void useRelay(String address) {
        host.alexa().leave();
        prefs.relay = address;
        prefs.alexa = true;
        prefs.save();
        host.alexa().start();
        showAlexa();
    }

    // ------------------------------------------------------------ Wi-Fi

    private TextView status;
    private LinearLayout around;
    private String listShown;

    private void showWifi() {
        page(NETWORKS, "Wi-Fi", direct ? "Close" : "Back", v -> { if (direct) host.close(); else showMain(); });
        LinearLayout buttons = new LinearLayout(activity);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1), other = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        other.leftMargin = px(10);
        buttons.addView(button("Other network", false, v -> showName()), half);
        buttons.addView(button("Android settings", false, v -> android()), other);
        box.addView(buttons, spaced(18));
        status = label("Looking for networks\u2026", 17, SOFT, regular);
        status.setPadding(px(4), 0, px(4), 0);
        box.addView(status, spaced(14));
        around = scroller(12, 0);
        listShown = null;
        if (networks == null) {
            spots = new ArrayList<>();
            networks = new Networks(activity, new Networks.Listener() {
                @Override public void onNetworks(List<Networks.Spot> all, boolean can) { spots = all; listed = can; if (at == NETWORKS) showSpots(); }
                @Override public void onJoined(Networks.Spot s, int how) { if (at == NETWORK && s == joining) showJoined(s, how); }
            });
        } else if (!spots.isEmpty()) showSpots();
    }

    /** Only when something is different: a list that is made again under a finger loses the tap. */
    private void showSpots() {
        String now = spots + " " + listed;
        if (now.equals(listShown)) return;
        listShown = now;
        boolean heard = false;
        for (Networks.Spot s : spots) heard |= s.bars >= 0;
        status.setText(!listed ? "This app can't see nearby networks. Tap Other network and enter the name, or use Android settings."
                : heard ? "Choose a network" : "Looking for networks\u2026");
        around.removeAllViews();
        if (spots.isEmpty()) return;
        LinearLayout g = group(around);
        for (final Networks.Spot s : spots) {
            LinearLayout r = row(g, s.name, about(s));
            if (s.connected) r.addView(tick());
            if (s.bars >= 0) r.addView(new Bars(s.bars), new LinearLayout.LayoutParams(px(44), px(34)));
            r.setOnClickListener(v -> pick(s));
        }
    }

    private static String about(Networks.Spot s) {
        return s.connected ? s.online ? "Connected" : "Connected, no internet" : s.saved ? s.bars < 0 ? "Saved, out of range" : "Saved"
                : s.lock == Networks.OPEN ? "No password" : s.lock == Networks.COMPANY ? "Needs a user name and password" : s.lock == Networks.TOO_NEW ? "Not supported on this frame (WPA3)" : "Needs a password";
    }

    private void pick(final Networks.Spot s) {
        if (s.saved) { showSpot(s); return; }
        if (s.lock == Networks.OPEN) { join(s, null); return; }
        if (s.lock == Networks.WPA || s.lock == Networks.WEP) { showPassword(s, "", null); return; }
        page(NETWORK, s.name, "Back", v -> showWifi());
        LinearLayout body = body();
        say(body, s.lock == Networks.COMPANY ? "This network needs a user name as well as a password, like many office and school networks. You can connect to it in Android settings."
                : "This network only allows WPA3, which this frame doesn't support. If it's your network, set the router to allow both WPA2 and WPA3, or use its guest network.");
        if (s.lock == Networks.COMPANY) body.addView(button("Android settings", true, v -> android()), spaced(18));
    }

    private LinearLayout body() {
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        box.addView(body);
        return body;
    }

    private void showSpot(final Networks.Spot s) {
        page(NETWORK, s.name, "Back", v -> showWifi());
        LinearLayout body = body();
        say(body, about(s) + ".");
        final TextView said = (TextView) body.getChildAt(0);
        if (!s.connected) body.addView(button("Connect", true, v -> join(s, null)), spaced(18));
        final boolean[] sure = {false};
        body.addView(button("Forget this network", false, v -> {
            if (!sure[0]) {
                sure[0] = true;
                ((TextView) v).setText("Tap again to confirm");
                if (s.connected) said.setText("The frame is using this network now. If you forget it, the frame will be offline until you join another one.");
                return;
            }
            networks.forget(s, gone -> {
                if (at != NETWORK || !body.isAttachedToWindow()) return;
                if (gone) showWifi(); else { said.setTextColor(WARN); said.setText("This app can't forget this network. Use Android settings instead."); }
            });
        }), spaced(s.connected ? 18 : 10));
    }

    private void showName() {
        at = NETWORK;
        keyboard("Other network", "Enter the network name exactly as it's written, including capital letters", true, "Next", s -> {
            if (s.isEmpty()) { warn("Enter the name first."); return; }
            if (s.length() > 32) { warn("Network names can be up to 32 characters long."); return; }
            Networks.Spot typed = new Networks.Spot(s, Networks.WPA);
            for (Networks.Spot k : spots) if (k.saved && k.lock == Networks.WPA && k.name.equals(s)) typed = k;  // Its password would be replaced.
            showPassword(typed, "", null);
        });
    }

    /** problem: what was wrong with this one, or null. */
    private void showPassword(final Networks.Spot s, String text, String problem) {
        at = NETWORK;
        final boolean hidden = s.bars < 0 && !s.saved;
        keyboard(s.name, hidden ? "Enter the password. Leave blank if there isn't one" : s.saved ? "Enter the new password. It will replace the saved one" : "Enter the password", true, "Join", p -> {
            if (hidden && p.isEmpty()) { join(new Networks.Spot(s.name, Networks.OPEN), null); return; }
            String wrong = Networks.problem(s.lock, p);
            if (wrong != null) { warn(wrong); return; }
            join(s, p);
        });
        typed = text;
        caret = text.length();
        showTyped();
        if (problem != null) warn(problem);
    }

    private Networks.Spot joining;
    private String tried;

    private void join(Networks.Spot s, String password) {
        joining = s;
        tried = password;
        page(NETWORK, s.name, "Back", v -> showWifi());
        say(body(), "Connecting\u2026 This can take about 30 seconds.");
        networks.join(s, password);
    }

    private void showJoined(final Networks.Spot s, int how) {
        if (how == Networks.WRONG && tried != null) { showPassword(s, tried, "Wrong password. Check for capital letters and try again."); return; }
        page(NETWORK, s.name, "Back", v -> showWifi());
        LinearLayout body = body();
        if (how == Networks.WRONG) {  // Android 6 keeps one password for a network, so the saved one is only given up when asked.
            say(body, "The saved password didn't work. A weak signal can also cause this, so try again before you enter a new password.");
            body.addView(button("Try again", true, v -> join(s, null)), spaced(18));
            body.addView(button("Enter a new password", false, v -> showPassword(s, "", null)), spaced(10));
            return;
        }
        boolean on = how == Networks.ONLINE || how == Networks.NO_INTERNET;
        say(body, how == Networks.ONLINE ? "Connected." : how == Networks.NO_INTERNET ? "Connected, but there's no internet. If this network has a sign-in page, open Android settings. Otherwise, check the router."
                : how == Networks.REFUSED ? "This network was saved outside this app, so its password can't be changed here. Use Android settings instead."
                : "Couldn't connect. Check the " + (s.bars < 0 ? "name and password" : "password") + ", and make sure the router isn't too far away.");
        if (on && !prefs.hasHome) body.addView(button("Set your location", true, v -> showHome()), spaced(18));
        else if (on) body.addView(button("Done", true, v -> { if (direct) host.close(); else showMain(); }), spaced(18));
        else if (how == Networks.FAILED) body.addView(button("Try again", true, v -> { if (tried == null) join(s, null); else showPassword(s, tried, null); }), spaced(18));
        if (how != Networks.ONLINE) body.addView(button("Android settings", false, v -> android()), spaced(10));
    }

    /** How strong a network is. */
    private final class Bars extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int bars;
        Bars(int bars) { super(activity); this.bars = bars; }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float wide = px(5), gap = px(4), low = getHeight() - px(6);
            for (int i = 0; i < 4; i++) {
                paint.setColor(i < bars ? TEXT : 0x40ffffff);
                float x = i * (wide + gap), tall = px(7 + 5 * i);
                c.drawRoundRect(x, low - tall, x + wide, low, wide / 2, wide / 2, paint);
            }
        }
    }

    private void changed() { prefs.save(); host.settingsChanged(); if (at == ASSISTANT) showAssistant(); else if (at == ALEXA) showAlexa(); else showMain(); }

    private interface Pick { void run(int index); }

    /** A row of choices with the current one filled in. */
    private void segments(LinearLayout into, String[] names, int current, float top, final Pick pick) {
        LinearLayout bar = new LinearLayout(activity);
        bar.setPadding(px(4), px(4), px(4), px(4));
        bar.setBackground(round(0x26ffffff, 27, 0));
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView t = label(names[i], 18, i == current ? INK : TEXT, medium);
            t.setGravity(Gravity.CENTER);
            t.setBackground(i == current ? round(accent, 23, 0) : touchable(0, 0x33ffffff, 23));
            t.setOnClickListener(v -> { if (index != current) pick.run(index); });
            bar.addView(t, new LinearLayout.LayoutParams(0, px(46), 1));
        }
        LinearLayout.LayoutParams lp = spaced(top);
        lp.bottomMargin = px(top == 0 ? 0 : 20);
        into.addView(bar, lp);
    }

    /** A rounded block that holds related rows. */
    private LinearLayout group(LinearLayout page) {
        LinearLayout g = new LinearLayout(activity);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(round(0x1fffffff, 22, 0));
        g.setPadding(px(22), px(4), px(14), px(4));
        page.addView(g, spaced(page.getChildCount() == 0 ? 0 : 16));
        return g;
    }

    private LinearLayout row(LinearLayout group, String title, String detail) {
        if (group.getChildCount() > 0) {
            View rule = new View(activity);
            rule.setBackgroundColor(0x26ffffff);
            group.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, px(1))));
        }
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(78));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(0, 0, px(14), 0);
        words.addView(label(title, 20, TEXT, medium));
        if (detail != null && !detail.isEmpty()) {
            TextView d = label(detail, 16, SOFT, regular);
            d.setSingleLine();
            d.setEllipsize(TextUtils.TruncateAt.END);
            words.addView(d);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        group.addView(row);
        return row;
    }

    private void toggle(LinearLayout group, String title, String detail, boolean on, Runnable flip) { toggle(group, title, detail, on, false, flip); }

    /** With remake, the rest of the page depends on it and is put together again. */
    private void toggle(LinearLayout group, String title, String detail, boolean on, boolean remake, Runnable flip) {
        LinearLayout row = row(group, title, detail);
        final Switch s = new Switch(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(62), px(36));
        lp.rightMargin = px(8);
        row.addView(s, lp);
        row.setContentDescription(title + (on ? ", on" : ", off"));
        final boolean[] now = {on};
        row.setOnClickListener(v -> {
            row.setClickable(false);
            s.slide(() -> {
                flip.run();
                if (remake || !row.isAttachedToWindow()) { changed(); return; }  // Or the page was put together meanwhile, with the old setting.
                prefs.save();
                host.settingsChanged();
                now[0] = !now[0];
                row.setContentDescription(title + (now[0] ? ", on" : ", off"));
                row.setClickable(true);
            });
        });
    }

    /** The screen's brightness by day or at night, or the volume. The app has its own because Android's crashes on some frames, and has no buttons there. */
    private final class Slider extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private float at;
        private long setAt;

        static final int DAY = 0, NIGHT = 1, VOLUME = 2;
        private final int kind;

        Slider(int kind) {
            super(activity);
            this.kind = kind;
            if (kind == VOLUME) { at = host.sounds().volume(); setContentDescription("Volume"); return; }
            if (kind == NIGHT) { at = prefs.faint; setContentDescription("Night brightness"); return; }
            at = prefs.brightness;
            if (at < 0) at = (float) Math.sqrt(android.provider.Settings.System.getInt(activity.getContentResolver(), android.provider.Settings.System.SCREEN_BRIGHTNESS, 255) / 255f);
            at = Math.min(1, at);
            setContentDescription("Brightness");
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            int what = e.getActionMasked();
            if (what == android.view.MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (what == android.view.MotionEvent.ACTION_CANCEL) { prefs.save(); if (kind == NIGHT) host.tryNight(false); return true; }
            float r = px(15);
            at = Math.max(0, Math.min(1, (e.getX() - r) / (getWidth() - 2 * r)));
            if (kind == VOLUME) {
                host.sounds().volume(at);
                invalidate();
                if (what == android.view.MotionEvent.ACTION_UP) { host.sounds().enough(); host.sounds().attempt(Sounds.CHIME); }
                return true;
            }
            if (kind == NIGHT) prefs.faint = at; else prefs.brightness = at;
            // Android lays out the whole window again for each change, which is too much for every step of a finger.
            if (what != android.view.MotionEvent.ACTION_MOVE || android.os.SystemClock.uptimeMillis() - setAt > 120) {
                setAt = android.os.SystemClock.uptimeMillis();
                if (kind == NIGHT) host.tryNight(what != android.view.MotionEvent.ACTION_UP); else host.brightnessChanged();
            }
            invalidate();
            if (what == android.view.MotionEvent.ACTION_UP) prefs.save();
            return true;
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float r = px(15), y = getHeight() / 2f, x = r + (getWidth() - 2 * r) * at, half = px(4);
            paint.setColor(0x40ffffff);
            c.drawRoundRect(r - half, y - half, getWidth() - r + half, y + half, half, half, paint);
            paint.setColor(accent);
            c.drawRoundRect(r - half, y - half, x, y + half, half, half, paint);
            paint.setColor(0xffffffff);
            c.drawCircle(x, y, r, paint);
        }
    }

    private final class Switch extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private float at;

        private int to;  // Not from where it is: a slow frame may not have drawn the last step yet.

        Switch(boolean on) { super(activity); at = to = on ? 1 : 0; }

        void slide(final Runnable then) {
            to = 1 - to;
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(at, to);
            a.setDuration(140);
            a.addUpdateListener(v -> { at = (Float) v.getAnimatedValue(); invalidate(); });
            a.start();
            main.postDelayed(then, 170);
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float h = getHeight(), w = getWidth(), r = h / 2;
            paint.setColor((Integer) new android.animation.ArgbEvaluator().evaluate(at, 0x40ffffff, accent));
            c.drawRoundRect(0, 0, w, h, r, r, paint);
            paint.setColor((Integer) new android.animation.ArgbEvaluator().evaluate(at, 0xffffffff, INK));
            c.drawCircle(r + (w - h) * at, r, r - px(4), paint);
        }
    }

    // ------------------------------------------------------------ typing

    private void showTail() {
        at = OTHER;
        keyboard("Add a tail number", "Enter the number painted on the plane, like N14544", false, "Add", s -> {
            String tail = Prefs.cleanTail(s);
            if (tail == null) { warn("That doesn't look like a tail number."); return; }
            if (prefs.watches(tail)) { warn(tail + " is already on your list."); return; }
            prefs.tails.add(tail);
            prefs.save();
            removed = null;
            host.tailsChanged();
            showMain();
        });
    }

    // ------------------------------------------------------------ finding a flight

    private void showFind(String before) {
        finding = true;
        operated = null;
        keyboard("Search", prefs.trains ? "Search for a flight, tail number, ship, port, train, station or spacecraft" : "Search for a flight, tail number, cruise ship, port or spacecraft", true, "Search", this::find);
        spots();
        gather();
        type(before);
    }

    private void gather() {
        List<Named.Thing> things = host.space().things(System.currentTimeMillis());
        things.addAll(host.railway().things());
        Named.space(things);
    }

    // What is offered while somebody types: always as much room, so that the keys stay where they are.

    private static final int OFFERS = 4;
    private Offer[] offers;  // Only while flights, ships and ports are searched for.

    private static final int PLANE = 0, SHIP = 1, PORT = 2, CRAFT = 3, ROCKET = 4, TRAIN = 5, STATION = 6;

    private final class Offer extends LinearLayout {
        private final TextView name = label("", 19, TEXT, medium), detail = label("", 14, SOFT, regular);
        private final Sign sign = new Sign();
        Offer() {
            super(activity);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(px(12), 0, px(14), 0);
            setBackground(touchable(0x1fffffff, 0x59ffffff, 22));
            addView(sign, new LayoutParams(px(40), px(40)));
            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(VERTICAL);
            words.setPadding(px(12), 0, 0, 0);
            for (TextView t : new TextView[] {name, detail}) { t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); words.addView(t); }
            addView(words, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        }
        void show(int what, String title, String about, OnClickListener action) {
            if (!title.contentEquals(name.getText())) name.setText(title);
            if (!about.contentEquals(detail.getText())) detail.setText(about);
            sign.show(what);
            setOnClickListener(action);
            setVisibility(VISIBLE);
        }
        void hide() { setVisibility(INVISIBLE); }
    }

    /** What an offer is: an aircraft, a ship, a port with the anchor it has on the map, something in orbit, or a launch. */
    private final class Sign extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private int what = -1;
        Sign() { super(activity); }
        void show(int what) { if (this.what != what) { this.what = what; invalidate(); } }
        @Override protected void onDraw(android.graphics.Canvas c) {
            c.scale(getWidth() / 40f, getHeight() / 40f);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(0xd910303c);
            c.drawCircle(20, 20, 20, paint);
            paint.setColor(0xffffffff);
            if (what == PORT) {
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                paint.setStrokeWidth(2.4f);
                c.drawCircle(20, 11.5f, 2.6f, paint);
                c.drawLine(20, 14.5f, 20, 30, paint);
                c.drawLine(15, 18.5f, 25, 18.5f, paint);
                c.drawArc(new android.graphics.RectF(11, 11, 29, 30), 20, 140, false, paint);
                return;
            }
            android.graphics.Path p = new android.graphics.Path();
            if (what == SHIP) {
                p.moveTo(6, 22); p.lineTo(34, 22); p.lineTo(30.5f, 29); p.lineTo(9, 29); p.close();
                p.addRect(10, 17, 29, 20.6f, android.graphics.Path.Direction.CW);
                p.addRect(13, 12.8f, 25, 15.8f, android.graphics.Path.Direction.CW);
                p.addRect(20, 8.5f, 23.5f, 11.8f, android.graphics.Path.Direction.CW);
            } else if (what == TRAIN || what == STATION) {
                boolean small = what == STATION;
                if (small) { p.addRect(8, 11, 32, 13.6f, android.graphics.Path.Direction.CW); p.addRect(10, 13.6f, 12, 31, android.graphics.Path.Direction.CW); p.addRect(28, 13.6f, 30, 31, android.graphics.Path.Direction.CW); p.addRect(8, 31, 32, 33, android.graphics.Path.Direction.CW); c.drawPath(p, paint); p.reset(); c.translate(20, 24); c.scale(0.55f, 0.55f); c.translate(-20, -20); }
                p.setFillType(android.graphics.Path.FillType.EVEN_ODD);
                p.addRoundRect(new android.graphics.RectF(12.5f, 7.5f, 27.5f, 28), 4, 4, android.graphics.Path.Direction.CW);
                p.addRoundRect(new android.graphics.RectF(15, 11.5f, 25, 18.5f), 1.5f, 1.5f, android.graphics.Path.Direction.CW);
                p.addCircle(16.3f, 23.6f, 1.5f, android.graphics.Path.Direction.CW);
                p.addCircle(23.7f, 23.6f, 1.5f, android.graphics.Path.Direction.CW);
                p.moveTo(14.5f, 29.5f); p.lineTo(17, 29.5f); p.lineTo(14, 34); p.lineTo(11.5f, 34); p.close();
                p.moveTo(25.5f, 29.5f); p.lineTo(23, 29.5f); p.lineTo(26, 34); p.lineTo(28.5f, 34); p.close();
            } else if (what == CRAFT) {
                c.rotate(-35, 20, 20);
                p.addRoundRect(new android.graphics.RectF(16, 13.5f, 24, 26.5f), 2.5f, 2.5f, android.graphics.Path.Direction.CW);
                for (float x : new float[] {5, 10, 25.6f, 30.6f}) p.addRect(x, 16, x + 4.4f, 24, android.graphics.Path.Direction.CW);
            } else if (what == ROCKET) {
                p.moveTo(20, 5.5f); p.quadTo(24.5f, 10, 24.5f, 16); p.lineTo(24.5f, 22); p.lineTo(28.5f, 27); p.lineTo(28.5f, 30); p.lineTo(24, 28);
                p.lineTo(16, 28); p.lineTo(11.5f, 30); p.lineTo(11.5f, 27); p.lineTo(15.5f, 22); p.lineTo(15.5f, 16); p.quadTo(15.5f, 10, 20, 5.5f); p.close();
                p.moveTo(17.5f, 29.5f); p.lineTo(22.5f, 29.5f); p.lineTo(20, 35); p.close();
            } else {
                p.moveTo(20, 6.5f); p.lineTo(22, 11); p.lineTo(22, 16.5f); p.lineTo(33.5f, 23); p.lineTo(33.5f, 25.6f); p.lineTo(22, 22.4f); p.lineTo(21.4f, 28.6f); p.lineTo(25, 31.4f); p.lineTo(25, 33.2f); p.lineTo(20, 32);
                p.lineTo(15, 33.2f); p.lineTo(15, 31.4f); p.lineTo(18.6f, 28.6f); p.lineTo(18, 22.4f); p.lineTo(6.5f, 25.6f); p.lineTo(6.5f, 23); p.lineTo(18, 16.5f); p.lineTo(18, 11); p.close();
            }
            c.drawPath(p, paint);
        }
    }

    private void spots() {
        offers = new Offer[OFFERS];
        for (int i = 0; i < OFFERS; i += 2) {
            LinearLayout line = new LinearLayout(activity);
            for (int j = i; j < i + 2; j++) line.addView(offers[j] = new Offer(), cell(j > i));
            results.addView(line, spaced(i == 0 ? 14 : 8));
        }
    }

    /** Offers what fits so far, and says what the text would mean. entered: Search was pressed, and it wasn't clear which is meant. */
    private void offer(boolean entered) {
        String t = typed.trim();
        if (t.isEmpty()) {
            example(0, PLANE, "AA123", "Flight number");
            example(1, SHIP, "Icon of the Seas", "Cruise ship");
            example(2, PORT, "Nassau", "Cruise port");
            if (prefs.trains) example(3, TRAIN, "Acela", "Train"); else example(3, CRAFT, "Space Station", "Spacecraft");
            note.setText(hint);
            return;
        }
        FlightSearch.Asked a = asked(t);
        boolean flight = a != null && (a.tail.isEmpty() || t.length() > 3);
        List<Named.Hit> hits = Named.find(t, !flight && !airline(t));
        int n = 0;
        boolean after = flight && named(hits);  // FALCON 9 could be a tail number, but hardly is.
        if (flight && !after) flight(n++, a);
        final String word = Space.word(t);
        if (word != null && !word.matches("S\\d+")) {
            boolean home = word.equals("LANDING"), any = word.startsWith("LAUNCH") || word.equals("BOOSTBACK");
            offers[n++].show(ROCKET, home ? "Practice landing" : "Practice launch", home ? "A crew comes home" : any ? "Lifts off in a minute" : Named.title(word) + " \u00b7 Lifts off in a minute", v -> { host.close(); host.space(word); });
        }
        int room = OFFERS - n - (after ? 1 : 0);
        for (int i = 0; i < Math.min(room, hits.size()); i++) {
            final Named.Hit h = hits.get(i);
            String state, about;
            if (h.thing != null) {
                state = "";
                about = h.thing.about;
            } else if (h.ship != null) {
                state = prefs.ships ? host.shipState(h.ship) : "";
                about = h.ship.guest() ? "Cruise ship" : state.isEmpty() || !h.ship.name.startsWith(h.ship.line) ? h.ship.line : "";
            } else {
                state = prefs.ships ? host.portState(h.port) : "";
                about = h.also.isEmpty() ? "Cruise port" : "Port \u00b7 " + h.also;
            }
            offers[n++].show(h.ship != null ? SHIP : h.port != null ? PORT : h.thing.rails() ? h.thing.id.startsWith("V") ? STATION : TRAIN : h.thing.orbits() || h.thing.id.startsWith("R") ? CRAFT : ROCKET, h.name(), state.isEmpty() ? about : about.isEmpty() ? state : about + " \u00b7 " + state, v -> go(h));
        }
        if (after) flight(n++, a);
        while (n < OFFERS) offers[n++].hide();
        note.setTextColor(SOFT);
        note.setText(hits.size() > room ? hits.size() + " matches. Choose one or keep typing" : !hits.isEmpty() && hits.get(0).rank == Named.MISTAKE ? "Did you mean one of these?" : entered ? "Choose one of these" : hint);
    }

    private void flight(int i, final FlightSearch.Asked a) {
        offers[i].show(PLANE, a.tail.isEmpty() ? "Flight " + a.number() : a.tail, a.tail.isEmpty() ? a.name.isEmpty() ? "Look it up" : a.name : "Tail number", v -> lookUp(a));
    }

    /** Whether a name begins like that. */
    private static boolean named(List<Named.Hit> hits) { return !hits.isEmpty() && hits.get(0).rank <= Named.OTHER; }

    private void example(int i, int what, final String text, String about) { offers[i].show(what, text, about, v -> { typed = ""; caret = 0; type(text); }); }

    private FlightSearch.Asked asked(String s) { return host.livery() == null || host.livery().book() == null ? null : FlightSearch.read(s, host.livery().book()); }

    /** Whether this begins a flight's number: "Delta". */
    private boolean airline(String s) { return host.livery() != null && host.livery().book() != null && host.livery().book().airlineCalled(s.toUpperCase(java.util.Locale.US)) != null; }

    /** Goes to a ship, a port or something in space. */
    private void go(final Named.Hit h) {
        final boolean orbits = h.thing != null && h.thing.orbits(), rails = h.thing != null && h.thing.rails(), launches = h.thing != null && !orbits && !rails;
        if (orbits ? prefs.orbits : rails ? prefs.trains : launches ? prefs.launches : prefs.ships) {
            if (launches && h.thing.id.equals(Named.Thing.LIST)) { finding = false; Named.forget(); tab = SPACE; showMain(); return; }
            if (rails && h.thing.id.length() < 2) { finding = false; Named.forget(); tab = TRAINS; showMain(); return; }
            host.close();
            if (rails) host.train(h.thing.id); else if (h.thing != null) host.space(h.thing.id); else if (h.ship != null) host.ship(h.ship); else host.port(h.port);
            return;
        }
        typing = false;
        box.removeAllViews();
        header(h.name(), "Search again", v -> showFind(""));
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        box.addView(page, spaced(20));
        row(group(page), rails ? "Trains are turned off" : orbits ? "Space stations are turned off" : launches ? "Rocket launches are turned off" : "Cruise ships are turned off",
            rails ? "Turn them on to see passenger trains and stations on the map" : orbits ? "Turn them on to see spacecraft on the map" : launches ? "Turn them on to see upcoming launches" : "Turn them on to see ships and ports on the map");
        say(page, "You can turn them off again in Settings, under " + (rails ? "Trains" : h.thing != null ? "Space" : "Ships") + ".");
        page.addView(button(launches || rails ? "Turn on" : "Turn on and show on map", true, v -> {
            if (rails) prefs.trains = true; else if (orbits) prefs.orbits = true; else if (launches) prefs.launches = true; else prefs.ships = true;
            prefs.save();
            host.settingsChanged();
            go(h);
        }), spaced(18));
        page.addView(button("Not now", false, v -> host.close()), spaced(10));
    }

    /** What has been typed so far, as the search will take it. */
    private String meaning() {
        if (operated != null) {
            FlightSearch.Operated o = host.livery() == null || host.livery().book() == null ? null : FlightSearch.operated(typed, host.livery().book());
            return o == null || o.callers.isEmpty() ? hint : o.name + ", " + place("", o.from) + " to " + place("", o.to);
        }
        return hint;
    }

    private void find(String s) {
        final Livery livery = host.livery();
        if (livery == null || livery.book() == null) { warn("Still starting up. Try again in a moment."); return; }
        if (s.trim().equalsIgnoreCase("SANTA")) { host.close(); host.santa(); return; }  // Not told anywhere on the frame.
        if (s.trim().equalsIgnoreCase("EMERGENCY")) { host.close(); host.drill(); return; }
        final String word = Space.word(s);
        if (word != null && !word.matches("S\\d+")) { host.close(); host.space(word); return; }
        gather();  // The trains may have come since the search was opened.
        final FlightSearch.Asked asked = FlightSearch.read(s, livery.book());
        List<Named.Hit> hits = Named.find(s, asked == null && !airline(s.trim()));
        Named.Hit meant = Named.meant(hits, asked != null);
        if (word != null) for (Named.Hit h : hits) if (h.id().equals(word)) { meant = h; break; }  // A station.
        if (meant != null) { go(meant); return; }
        if (asked != null && !named(hits)) { lookUp(asked); return; }
        if (!hits.isEmpty()) { offer(true); return; }
        warn("No matches. Try a flight number, like AA123, or a full tail number.");
    }

    private void lookUp(final FlightSearch.Asked asked) {
        if (!prefs.planes) { grounded(asked); return; }
        final Livery livery = host.livery();
        final int mine = ++search;
        note.setTextColor(SOFT);
        note.setText("Looking it up\u2026");
        new Thread(() -> {
            final FlightSearch.Found f = FlightSearch.find(asked, livery);
            main.post(() -> { if (mine == search && isAttachedToWindow()) showFound(f, 0, 0); });
        }).start();
    }

    /** A flight was asked for while aircraft are switched off. */
    private void grounded(final FlightSearch.Asked asked) {
        final String said = asked.tail.isEmpty() ? asked.number() : asked.tail;
        typing = false;
        box.removeAllViews();
        header(said, "Search again", v -> showFind(""));
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        box.addView(page, spaced(20));
        row(group(page), "Aircraft are turned off", "Turn them on to see planes and airports on the map");
        say(page, "You can turn them off again in Settings, under Aircraft.");
        page.addView(button("Turn on", true, v -> {
            prefs.planes = true;
            prefs.save();
            host.settingsChanged();
            showFind(said);
            lookUp(asked);
        }), spaced(18));
        page.addView(button("Not now", false, v -> host.close()), spaced(10));
    }

    private String place(String city, String code) {
        Airports.Airport a = code.isEmpty() ? null : host.airport(code);
        return city.isEmpty() && a != null ? a.place + " (" + a.shown() + ")" : city.isEmpty() ? code : a == null ? city : city + " (" + a.shown() + ")";
    }

    /** Whether it is about where a flight between those airports would be. */
    private boolean onRoute(FlightSearch.Found f) {
        Airports.Airport a = f.start.isEmpty() ? null : host.airport(f.start), b = f.end.isEmpty() ? null : host.airport(f.end);
        return a == null || b == null || Geo.onWay(a.lat, a.lon, f.plane.lat, f.plane.lon, b.lat, b.lon);
    }

    /** What the search found. day: the chosen one, counted from today. first: the first day on the row of days. */
    private void showFound(final FlightSearch.Found f, final int day, final int first) {
        typing = false;
        box.removeAllViews();
        final FlightSearch.Asked a = f.asked;
        final boolean flight = a.tail.isEmpty(), up = f.plane != null && host.inTheAir(f.plane);
        header(flight ? a.number() : a.tail, "Search again", v -> showFind(""));
        LinearLayout.LayoutParams beside = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        beside.leftMargin = px(10);
        ((LinearLayout) box.getChildAt(0)).addView(button("Close", false, v -> host.close()), beside);
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        box.addView(page, spaced(20));
        LinearLayout g = group(page);
        if (flight) {
            if (up && f.left == 0 && !onRoute(f)) f.start = f.end = "";  // The listing is out of date.
            String route = f.start.isEmpty() || f.end.isEmpty() ? "" : (f.left == 0 ? "Usually " : "") + place(f.startCity, f.start) + " to " + place(f.endCity, f.end);
            row(g, (f.name.isEmpty() ? "Flight" : f.name) + " " + a.digits, route);
        } else row(g, f.type.isEmpty() ? "Aircraft " + a.tail : f.type, f.name);

        String about = "";
        if (f.plane != null) {
            about = f.plane.reg.isEmpty() || !flight ? "" : "Aircraft " + f.plane.reg;
            if (!f.sure) about = "Probably this plane, flying as " + f.plane.callsign;
        } else if (!f.looked) about = "Flight lookup isn't responding. You can still add it";
        else if (f.left > 0) {
            Airports.Airport from = f.start.isEmpty() ? null : host.airport(f.start);
            Times.Zone there = from == null ? null : from.zone();
            String when = Landings.when(f.left, System.currentTimeMillis(), t -> "at " + prefs.time((long) (t * 1000), there), there);
            about = "Last took off " + (when.startsWith("Today") || when.startsWith("Yesterday") ? when.toLowerCase(java.util.Locale.US).charAt(0) + when.substring(1) : when);
        } else if (flight && !f.known()) about = "No information found. Check that the number is right";
        row(g, up ? "In the air now" : f.plane != null ? Stage.taxiing(f.plane) ? "Taxiing now" : "On the ground now" : f.looked ? "Not in the air now" : "Couldn't check if it's in the air", about);

        if (!flight) {
            boolean have = prefs.watches(a.tail);
            if (have || prefs.tails.size() >= Prefs.MAX_TAILS) {
                say(page, have ? a.tail + " is already on your list." : "The list is full. Remove a tail number in Settings first.");
                if (up) page.addView(button("Go to it now", true, v -> { host.goTo(a.tail, f.plane); host.close(); }), spaced(18));
                return;
            }
            say(page, up ? "The map will go to it now, and follow it every time it flies until you remove it." : "The map will follow this plane every time it flies until you remove it.");
            page.addView(button("Watch this tail", true, v -> {
                if (!prefs.watches(a.tail)) prefs.tails.add(a.tail);
                prefs.save();
                host.tailsChanged();
                host.goTo(a.tail, f.plane);
                host.close();
            }), spaced(18));
            return;
        }
        String radio = "Some flights, mostly in Europe, use a different number on the radio and can't be found this way. The plane's tail number always works.";
        if (f.calls.isEmpty()) { say(page, "This airline's flights can't be added by flight number. Use the plane's tail number instead."); return; }
        boolean full = prefs.trips.size() >= Prefs.MAX_TRIPS;
        for (Trip t : prefs.trips) if (t.number.equals(a.number())) full = false;  // It takes that one's place.
        if (full) { say(page, "You're already watching " + Prefs.MAX_TRIPS + " flights. Remove one in Settings first."); return; }

        // The days, four at a time.
        final long now = System.currentTimeMillis();
        final int days = 4, back = first > 0 ? 1 : 0;
        String[] names = new String[days + back + 1];
        for (int i = 0; i < days; i++) {
            int d = first + i;
            names[back + i] = d == 0 ? up ? "Now" : "Today" : d == 1 ? "Tomorrow" : new java.text.SimpleDateFormat(d < 7 ? "EEE d" : "MMM d", java.util.Locale.getDefault()).format(new java.util.Date(Trip.plus(now, d)));
        }
        if (first > 0) names[0] = "Earlier";
        names[days + back] = "Later";
        segments(page, names, day < first || day >= first + days ? -1 : day - first + back, 18, i -> {
            if (i < back) showFound(f, first - days, first - days);
            else if (i == days + back) { if (first < 56) showFound(f, first + days, first + days); }
            else showFound(f, first + i - back, first);
        });
        final boolean live = up && day == 0;
        say(page, live ? "The map will go to it now and show where it lands. The flight is then removed from your list."
                : f.plane != null || f.left > 0 ? "The map will look for it that day and follow it after takeoff. The flight is removed from your list after it lands."
                : "The map will look for it that day. " + radio);
        page.addView(button("Watch this flight", true, v -> {
            Airports.Airport from = f.start.isEmpty() ? null : host.airport(f.start);
            Trip t = live ? Trip.now(a.number(), f.plane, now) : Trip.on(a.number(), f.calls, Trip.plus(now, day), f.left, from != null ? from.lon : f.startLon, !f.several);
            t.start = f.start;
            t.end = f.end;
            host.watch(t, live ? f.plane : null);
            host.close();
        }), spaced(18));
        if (!up || !f.sure) page.addView(button("Operated by another airline?", false, v -> showOperated(a.number())), spaced(10));
    }

    /** For a number like AA6780 on a plane of British Airways, which flies under a number of its own. */
    private void showOperated(final String number) {
        operated = number;
        keyboard("Who operates " + number + "?", "Enter the airline and both airport codes, like British Airways JFK LHR", true, "Search", s -> findOperated(number, s));
    }

    private void findOperated(final String number, String s) {
        final Livery livery = host.livery();
        if (livery == null || livery.book() == null || !host.airportsReady()) { warn("Still starting up. Try again in a moment."); return; }
        final FlightSearch.Operated o = FlightSearch.operated(s, livery.book());
        if (o == null) { warn("Enter the airline, then both airport codes, like British Airways JFK LHR."); return; }
        final Airports.Airport from = host.airport(o.from), to = host.airport(o.to);
        if (from == null || to == null) { warn("No airport with the code " + (from == null ? o.from : o.to) + "."); return; }
        if (o.callers.isEmpty()) { warn("That airline isn't supported. Use the plane's tail number instead."); return; }
        final int mine = ++search;
        note.setTextColor(SOFT);
        note.setText("Looking it up\u2026");
        final java.io.File folder = activity.getFilesDir();
        new Thread(() -> {
            FlightSearch.Flying all = null;
            List<String> calls = null;
            try {
                calls = FlightSearch.listed(Feed.routeList(folder), o.callers, from.code, to.code);
                if (calls != null) all = FlightSearch.flying(calls, new FlightSearch.Service() {
                    @Override public byte[] ask(List<String> some) throws IOException { return Net.find("callsign", some); }
                    @Override public boolean wanted() { return mine == search; }
                });
            } catch (RuntimeException | OutOfMemoryError e) { android.util.Log.i("FlightFrame", "search: " + e); }
            if (mine != search) return;
            final boolean none = calls != null && calls.isEmpty();  // Then waiting for it to take off is no use.
            final FlightSearch.Flying found = all == null || all.planes.isEmpty() && all.missed ? null : all;
            main.post(() -> {
                if (mine != search || !isAttachedToWindow()) return;
                if (none) warn("No " + o.name + " flights are listed on that route. Use the plane's tail number instead.");
                else if (found == null) warn("Flight lookup isn't responding. Try again in a moment.");
                else showBetween(number, o.name, from, to, found, 0);
            });
        }).start();
    }

    private static final int MOST = 5;  // Rows that fit.

    /** The flights to choose from. The landing time tells them apart, as the ticket has that too. skip: how many went before on the last page. */
    private void showBetween(final String number, final String name, final Airports.Airport from, final Airports.Airport to, final FlightSearch.Flying found, final int skip) {
        typing = false;
        box.removeAllViews();
        header(number, "Search again", v -> showOperated(number));
        LinearLayout.LayoutParams beside = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        beside.leftMargin = px(10);
        ((LinearLayout) box.getChildAt(0)).addView(button("Close", false, v -> host.close()), beside);
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        box.addView(page, spaced(20));

        final double now = System.currentTimeMillis() / 1000.0;
        final java.util.Map<Plane, Double> lands = new java.util.HashMap<>();
        final java.util.Set<Plane> round = new java.util.HashSet<>();  // Far from the straight way: around Russia it is much longer. Or the list is wrong about it.
        final List<Plane> up = new ArrayList<>(found.planes);
        for (Plane p : up) {
            p.showLat = p.lat; p.showLon = p.lon;  // It isn't on the map yet, so nothing has moved it to its place.
            lands.put(p, Route.due(p, from, to, now));
            if (!Geo.onWay(from.lat, from.lon, p.lat, p.lon, to.lat, to.lon)) round.add(p);
        }
        java.util.Collections.sort(up, (a, b) -> round.contains(a) != round.contains(b) ? round.contains(a) ? 1 : -1 : Double.compare(lands.get(a), lands.get(b)));
        LinearLayout g = group(page);
        row(g, name, from.place + " (" + from.shown() + ") to " + to.place + " (" + to.shown() + ")");
        if (up.isEmpty()) {
            row(g, "None in the air now", "Try again after the flight takes off");
            say(page, "This kind of flight can only be found while it's in the air. The plane's tail number always works.");
            return;
        }
        boolean full = prefs.trips.size() >= Prefs.MAX_TRIPS;
        for (Trip t : prefs.trips) if (t.number.equals(number)) full = false;  // It takes that one's place.
        for (final Plane p : up.subList(skip, Math.min(skip + MOST, up.size()))) {
            double at = lands.get(p);
            boolean far = round.contains(p);
            String time = at == 0 ? "" : prefs.time((long) (at * 1000), to.zone());
            LinearLayout r = row(g, at == 0 ? "In the air now" : far ? "Lands " + time + " or later" : "Lands about " + time, (far ? "Not on a direct route. " : "") + "Flying as " + p.callsign + (p.reg.isEmpty() ? "" : ", aircraft " + p.reg));
            if (!full) r.addView(button("Watch", true, v -> {
                Trip t = Trip.now(number, p, System.currentTimeMillis());
                t.start = from.code;
                t.end = to.code;
                host.watch(t, p);
                host.close();
            }));
        }
        boolean one = Times.same((long) (now * 1000), to.zone(), prefs.here());
        String whose = to.zone() == null ? "The time is this frame's." : (one ? "The time is" : "The first time is") + " local there, as on the ticket.";
        say(page, full ? "You're already watching " + Prefs.MAX_TRIPS + " flights. Remove one in Settings first."
                : up.size() == 1 && !found.missed ? "This is the only flight on that route right now. " + whose
                : "Choose the one that matches the landing time on the ticket. " + whose);
        if (found.missed) say(page, "Some flights couldn't be checked. If yours isn't here, search again in a moment.");
        final int next = skip + MOST < up.size() ? skip + MOST : 0;
        if (up.size() > MOST) page.addView(button(next > 0 ? "Show more" : "Back to the first ones", false, v -> showBetween(number, name, from, to, found, next)), spaced(10));
    }

    private void say(LinearLayout page, String s) {
        TextView t = label(s, 17, SOFT, regular);
        t.setPadding(px(4), 0, px(4), 0);
        page.addView(t, spaced(page.getChildCount() > 1 ? 0 : 18));
    }

    private void showAirport() {
        at = OTHER;
        keyboard("Add an airport", "Enter the airport code, like ORD or KFCI", false, "Add", s -> {
            if (!host.airportsReady()) { warn("The airport list is still loading. Try again in a moment."); return; }
            Airports.Airport a = host.airport(s);
            if (a == null) { warn("No airport with that code."); return; }
            if (prefs.airports.contains(a.code)) { warn(a.shown() + " is already on your list."); return; }
            prefs.airports.add(a.code);
            prefs.held = "A" + a.code;  // The map goes there, as after Watch on its card.
            prefs.save();
            removed = null;
            host.airportsChanged();
            showMain();
        });
    }

    private void showHome() {
        wifiOff();
        at = OTHER;
        keyboard("Your location", "Enter a city and state, ZIP code, airport code or coordinates", true, "Search", this::findPlace);
    }

    private void findPlace(final String s) {
        if (s.trim().length() < 2) { warn("Enter a place first."); return; }
        final int mine = ++search;
        note.setTextColor(SOFT);
        note.setText("Searching\u2026");
        results.removeAllViews();
        new Thread(() -> {
            List<Places.Place> found = new ArrayList<>();
            String problem = null;
            try {
                found = Places.search(s);
                if (found.isEmpty()) problem = "No results. Try the nearest larger town.";
            } catch (IOException e) {
                problem = "Couldn't search. Check the frame's Wi-Fi.";
            }
            final List<Places.Place> list = found;
            final String text = problem;
            main.post(() -> {
                if (mine != search) return;
                if (text != null) { warn(text); return; }
                note.setText("Choose your location");
                for (final Places.Place p : list.subList(0, Math.min(4, list.size()))) {
                    TextView b = button(p.name, false, v -> {
                        prefs.setHome(p.lat, p.lon, p.name);
                        host.homeChanged();
                        host.close();
                    });
                    b.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.topMargin = px(6);
                    results.addView(b, lp);
                }
            });
        }).start();
    }

    private void keyboard(String title, String hint, boolean words, String go, final Submit submit) {
        typing = true;
        typed = "";
        caret = 0;
        search++;
        offers = null;
        box.removeAllViews();
        header(title, "Cancel", v -> { if (at == NETWORK) showWifi(); else if (at == ASSISTING) showAssistant(); else if (prefs.hasHome && !finding) showMain(); else host.close(); });
        this.hint = hint;
        note = label(hint, 16, SOFT, regular);
        field = label("|", 30, Color.WHITE, medium);
        field.setSingleLine();
        field.setOnTouchListener((v, e) -> {  // Touch or slide to move the cursor.
            int at = field.getOffsetForPosition(e.getX(), e.getY());
            caret = Math.max(0, Math.min(typed.length(), at > caret ? at - 1 : at));
            showTyped();
            return true;
        });
        field.setPadding(px(18), px(12), px(18), px(12));
        field.setBackground(round(0x59000000, 20, 0x80ffffff));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.topMargin = px(14);
        fp.bottomMargin = px(8);
        box.addView(field, fp);
        box.addView(note);
        results = new LinearLayout(activity);
        results.setOrientation(LinearLayout.VERTICAL);
        box.addView(results);
        final LinearLayout keys = new LinearLayout(activity);
        keys.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kp.topMargin = px(12);
        box.addView(keys, kp);
        if (at == NETWORK || at == NAMING || at == ASSISTING) { if (at != ASSISTING) layer = at == NAMING ? CAPITAL : SMALL; exactKeys(keys, go, submit); } else keys(keys, words, go, submit);
        type("");
    }

    private void keys(LinearLayout keys, boolean words, String go, final Submit submit) {
        String[] rows = {"1234567890", "QWERTYUIOP", "ASDFGHJKL-", words && !finding ? "ZXCVBNM,." : "ZXCVBNM"};
        for (int i = 0; i < rows.length; i++) {
            LinearLayout line = line(keys, rows[i], 60);
            if (i == 3) key(line, "\u232b", words && !finding ? 1 : 3, false, v -> erase());
        }
        LinearLayout last = line(keys, "", 64);
        if (words) key(last, "space", 6, false, v -> type(" "));
        key(last, go, words ? 4 : 1, true, v -> submit.run(typed));
    }

    private LinearLayout line(LinearLayout keys, String letters, int tall) {
        LinearLayout line = new LinearLayout(activity);
        for (char k : letters.toCharArray()) {
            final String s = String.valueOf(k);
            key(line, s, 1, false, v -> type(s));
        }
        keys.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(tall)));
        return line;
    }

    private void erase() { if (caret > 0) { typed = typed.substring(0, caret - 1) + typed.substring(caret); caret--; type(""); } }

    private static final int SMALL = 0, CAPITAL = 1, CAPITALS = 2, SIGNS = 3;  // CAPITAL: for one letter.
    private int layer;

    /** For Wi-Fi names and passwords: every character on an American keyboard. */
    private void exactKeys(final LinearLayout keys, final String go, final Submit submit) {
        keys.removeAllViews();
        final boolean signs = layer == SIGNS;
        String[] rows = signs ? new String[] {"1234567890", "!@#$%^&*()", "-_=+[]{}\\|", ";:'\",.?/"} : new String[] {"1234567890", "qwertyuiop", at == NAMING ? "asdfghjkl'" : "asdfghjkl", "zxcvbnm"};
        for (int i = 0; i < rows.length; i++) {
            LinearLayout line = new LinearLayout(activity);
            if (i == 3 && !signs) key(line, layer == SMALL ? "shift" : layer == CAPITAL ? "Shift" : "CAPS", 1.5f, layer != SMALL, v -> { layer = layer == SMALL ? CAPITAL : layer == CAPITAL ? CAPITALS : SMALL; exactKeys(keys, go, submit); });
            exact(line, layer == CAPITAL || layer == CAPITALS ? rows[i].toUpperCase(java.util.Locale.US) : rows[i], keys, go, submit);
            if (i == 3) key(line, "\u232b", signs ? 2 : 1.5f, false, v -> erase());
            keys.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(60)));
        }
        LinearLayout last = new LinearLayout(activity);
        key(last, signs ? "abc" : "!#$", 1.5f, false, v -> { layer = signs ? SMALL : SIGNS; exactKeys(keys, go, submit); });
        if (signs) exact(last, "`~<>", keys, go, submit);
        key(last, "space", signs ? 2 : 5, false, v -> type(" "));
        key(last, go, signs ? 2.5f : 3.5f, true, v -> submit.run(typed));
        keys.addView(last, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(64)));
    }

    private void exact(LinearLayout line, String letters, final LinearLayout keys, final String go, final Submit submit) {
        for (char k : letters.toCharArray()) {
            final String s = String.valueOf(k);
            key(line, s, 1, false, v -> {
                type(s);
                if (layer == CAPITAL && Character.isLetter(s.charAt(0))) { layer = SMALL; exactKeys(keys, go, submit); }
            });
        }
    }

    private void warn(String s) { note.setTextColor(WARN); note.setText(s); }

    private void showTyped() {
        field.setText(typed.substring(0, caret) + "|" + typed.substring(caret));
        final int at = caret;
        field.post(() -> {  // Keeps the cursor in view when there is more than fits.
            android.text.Layout l = field.getLayout();
            if (l == null || at > field.length()) return;
            int room = field.getWidth() - field.getPaddingLeft() - field.getPaddingRight(), x = (int) l.getPrimaryHorizontal(at), from = field.getScrollX();
            if (x > from + room - px(20)) from = x - room + px(20); else if (x < from + px(20)) from = Math.max(0, x - px(20));
            field.scrollTo(Math.min(from, Math.max(0, (int) l.getLineWidth(0) - room)), 0);
        });
    }

    private void type(String s) {
        if (typed.length() < 64) { typed = typed.substring(0, caret) + s + typed.substring(caret); caret += s.length(); }
        showTyped();
        note.setTextColor(SOFT);
        if (offers != null) offer(false); else if (results.getChildCount() == 0) note.setText(finding ? meaning() : hint);  // Clears the last problem.
    }

    private void key(LinearLayout line, String s, float weight, boolean strong, OnClickListener action) {
        TextView t = label(s, 22, strong ? INK : TEXT, medium);
        t.setGravity(Gravity.CENTER);
        t.setBackground(strong ? touchable(accent, pressedAccent, 16) : touchable(0x2effffff, 0x73ffffff, 16));
        t.setOnClickListener(action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight);
        lp.setMargins(px(3), px(3), px(3), px(3));
        line.addView(t, lp);
    }
}
