package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The whole screen: map, aircraft, and the information drawn over them. Everything is laid out in units where the
 * screen's short side is 800, so it looks the same on any panel.
 */
final class MapView extends View {
    interface Actions { void openSettings(); void openWatching(); void openSearch(); void openWifi(); }

    private static final float MIN_ZOOM = 2.1f, MAX_ZOOM = 14f;
    // Between these the flat map curls into a globe. Just above, the map photos fade into the built-in world picture.
    private static final float BALL_ZOOM = 2.9f, FLAT_ZOOM = 3.5f, PHOTO_ZOOM = 3.6f;
    private static final float CIRCLE_ZOOM = 4.6f;  // Wider than this, single circles would take too long to fill the view.
    static final float GONE = -9999;  // Screen position of anything on the far side of the globe.
    private static final long HOME_AFTER_MS = 120000, RESUME_AFTER_MS = 45000, KEEP_ZOOM_MS = 180000;
    static final int LINE = 0x33ffffff, TEXT = 0xffffffff, SOFT = 0xffd3d9d8, INK = 0xff0a1410;

    final Prefs prefs;
    final Tracker tracker;
    private final Tiles tiles;
    private final Weather weather, clouds;
    private final World world;
    private final Shapes shapes;
    private final Actions actions;
    final Typeface regular, medium, light;
    final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    final List<RectF> taken = new ArrayList<>();
    private final Room covered = new Room();  // Where aircraft and their tags were in the last frame.
    final List<Button> buttons = new ArrayList<>();
    final List<RectF> hud = new ArrayList<>();  // Where information sits; aircraft fade out behind it.
    private final Path jet = new Path();
    private RectF pressed;
    private boolean tapUsed;

    final Glass glass = new Glass();
    /**
     * The clock, cards, lists and buttons: a view of their own over the map. They change a few times a second at most,
     * so the map can redraw without laying out all their text again.
     */
    final android.view.View panels;
    final android.view.View panes;  // The glass below the panels' words. It changes with the map, the words seldom do.
    private final List<RectF> paneAt = new ArrayList<>();
    private final List<Float> paneRound = new ArrayList<>();
    final Crowd crowd;
    final Ground ground;  // Draws the map itself, where that is tried out. Else null.
    final Space space;
    final Harbor harbor;
    final Railway railway;
    final Subway subway;
    final Roads roads;
    final Forecast forecast;  // The weather at what is on the card.
    final Scene scene;  // The moving picture on a card, a view of its own, as it is drawn again all the time.
    private final PlaneScene air;
    final Lights lights = new Lights();
    final Ring[] rings;  // Around the chosen aircraft: the followed one, and one tapped meanwhile.
    private long panelsAt, panelsFor;
    private float panelsZoom;
    private Runnable onGlass;        // Told when the glass has changed, while settings are open on top.
    int tint = 0xffffffff;   // Highlights: the color of the aircraft on the card, as on the map; white without one.
    private boolean tinting;

    float unit = 1, w = 1280, h = 800;
    private double cx, cy;
    private float zoom, targetZoom;
    private boolean moved;           // Dragged away from where the map would sit by itself.
    private boolean zoomedByHand;    // The zoom stays as somebody left it, until the screen hasn't been touched for a while.
    private long keptAt;             // Since when, as not every choice is a touch on the map.
    private boolean arrived;         // The map has been at its own zoom for the followed one: from now on that only changes gently.
    private long touchedAt = -HOME_AFTER_MS, lastFrame, lookedAt;
    private double lookLat, lookLon, lookRadius;
    private boolean fingers;
    private float flingX, flingY;

    private String messageTitle, messageDetail;
    private long messageAt = -100000;
    static final long NOTE_MS = 40000, NEWS_MS = 15000;
    private boolean messageImportant;
    private String messageGuest = "";          // Of a launch or station, for a tap.

    private Airports.Airport messageAirport;   // Where a tap on the message leads, or null.
    private String messageStation = "";        // The watched station it is about, or "".
    private String messagePort = "";  // The code of the cruise port it is about, or "".
    private Plane messagePlane;                // Likewise.

    private String log;              // The tail whose last flights are on the card and the map, or null.
    private static final String STOPS = "*";  // In place of a tail: the list of the tour's last stops is open.
    private int older;               // Its page, 0 for the newest.
    private boolean recalled;        // peek was picked from that list, and closing its card leads back there.
    private long logOf;              // When the one that is picked from them began; 0 for the newest.
    private boolean logGo;           // The map hasn't gone to it yet.

    /** An airport marked on the map. */
    private static final class Field { Airports.Airport airport; double x, y; float half; boolean watched; final RectF pill = new RectF(); }
    private List<Field> fields = new ArrayList<>();
    private String fieldsFor = "";
    private boolean visiting;        // The map rests at the open airport instead of at home.
    private Plane peek;              // Picked from an airport's card: the map goes to it.

    private final List<Placed> placed = new ArrayList<>();
    private boolean rushing;  // The map moves so quickly that weather for this place would be painted too late.
    private boolean zooming;  // Quickly enough that details can wait a moment.
    private float lastZoom;
    private double rushX, rushY;
    private long placedAt, fieldsAt;
    private String placedFor = "";

    static final class Button {
        final RectF area; final Runnable action; final boolean shows;
        Button(RectF area, Runnable action) { this(area, action, true); }
        Button(RectF area, Runnable action, boolean shows) { this.area = area; this.action = action; this.shows = shows; }
    }

    private static final class Placed { final Word word = new Word(); String name; Tiles.Label label; float size, half, shown = 1; int color; Typeface face; }

    private final GestureDetector gestures;
    private final ScaleGestureDetector pinch;

    MapView(Context context, Prefs prefs, Tracker tracker, Tiles tiles, Weather weather, Weather clouds, World world, Shapes shapes, Actions actions) {
        super(context);
        this.prefs = prefs; this.tracker = tracker; this.tiles = tiles; this.weather = weather; this.clouds = clouds; this.world = world; this.shapes = shapes; this.actions = actions;
        shapes.painter = painter;
        pen.setFontFeatureSettings("tnum");
        regular = Typeface.createFromAsset(context.getAssets(), "Figtree-Regular.ttf");
        medium = Typeface.createFromAsset(context.getAssets(), "Figtree-Medium.ttf");
        light = Typeface.createFromAsset(context.getAssets(), "Figtree-Light.ttf");
        text.setFontFeatureSettings("tnum");
        SvgPath.append(jet, "M11 0C11 .9 9.800 1.500 8.200 1.500L3.800 1.500L-.8 9L-2.800 9L-.5 1.500L-5.100 1.500L-6.800 3.700L-8.300 3.700L-7.400 0L-8.300 -3.700L-6.800 -3.700L-5.100 -1.500L-.5 -1.500L-2.800 -9L-.8 -9L3.800 -1.500L8.200 -1.500C9.800 -1.500 11 -.9 11 0Z");
        panels = new android.view.View(context) {
            @Override protected void onDraw(Canvas c) { if (!boarded()) drawPanels(c); }
            @Override public void invalidate() { if (boarded()) callBoard(); else super.invalidate(); }
        };
        panes = new android.view.View(context) {
            @Override protected void onDraw(Canvas c) { if (!boarded()) drawPanes(c); }
            @Override public void invalidate() { if (!boarded()) super.invalidate(); }
        };
        crowd = new Crowd(context);
        ground = Ground.wanted(context) ? new Ground(context, this::refresh) : null;
        glass.simple = ground != null;
        overlay = ground != null ? new Overlay(this::refresh) : null;
        if (ground != null) tiles.chip = b -> ground.broken || ground.ready(b);
        space = new Space(this);
        harbor = new Harbor(context, this);
        railway = new Railway(context, this);
        subway = new Subway(context, this);
        roads = new Roads(context, this);
        forecast = new Forecast(tracker.feed::askWeather);
        forecast.radar = (lat, lon) -> prefs.weather && prefs.hasHome ? weather.at(lat, lon) : Weather.UNKNOWN;
        scene = new Scene(context, this);
        Scenery scenery = new Scenery(context.getApplicationContext(), harbor.art);
        harbor.art.kinds = scenery::behind;
        air = new PlaneScene(this, scenery);
        postDelayed(air::warm, 4000);
        rings = new Ring[] {new Ring(context), new Ring(context)};
        tracker.livery = new Livery(context.getApplicationContext(), medium, panels::invalidate);
        tracker.livery.colored = this::refresh;
        shapes.livery = tracker.livery;
        if (overlay == null) layers();
        goHome(true);
        pinch = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                zoomAt((float) (Math.log(d.getScaleFactor()) / Math.log(2)), d.getFocusX() / unit, d.getFocusY() / unit);
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) {
                flingX = flingY = 0;
                tapUsed = false;
                Button b = buttonAt(e.getX() / unit, e.getY() / unit);
                pressed = b == null || !b.shows ? null : b.area;
                return true;
            }
            // Buttons act at once. Only taps on the map wait to see whether a second tap follows.
            @Override public boolean onSingleTapUp(MotionEvent e) {
                Button b = buttonAt(e.getX() / unit, e.getY() / unit);
                if (b != null) { tapUsed = true; b.action.run(); } else harbor.touched(e.getX() / unit, e.getY() / unit);
                return true;
            }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                pressed = null;
                pan(dx / unit, dy / unit);
                moved = true;
                return true;
            }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (!pinch.isInProgress()) { flingX = -vx / unit; flingY = -vy / unit; moved = true; }
                return true;
            }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) { if (!tapUsed) tapMap(e.getX() / unit, e.getY() / unit); return true; }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (buttonAt(e.getX() / unit, e.getY() / unit) == null) step(1);
                return true;
            }
        });
    }

    // ------------------------------------------------------------ camera

    double scale() { aim(); return scale; }

    // The camera's numbers, worked out once per position: every aircraft on the screen needs them several times.
    private double scale, sinLat, cosLat, atX, atY, atCx = -1, atCy;
    private float curl, atZoom;
    private void aim() {
        if (zoom == atZoom && cx == atCx && cy == atCy) return;
        atZoom = zoom; atCx = cx; atCy = cy;
        view++;
        atX = Double.NaN;
        scale = Geo.TILE * Math.pow(2, zoom);
        double lat = Math.toRadians(Geo.lat(cy));
        sinLat = Math.sin(lat);
        cosLat = Math.cos(lat);
        float t = Math.max(0, Math.min(1, (FLAT_ZOOM + later() - zoom) / (FLAT_ZOOM - BALL_ZOOM)));
        curl = t * t * (3 - 2 * t);
        double lon = 2 * Math.PI * cx - Math.PI, sl = Math.sin(lon), cl = Math.cos(lon);
        eastX = (float) -sl; eastY = (float) cl;
        northX = (float) (-sinLat * cl); northY = (float) (-sinLat * sl); northZ = (float) cosLat;
        outX = (float) (cosLat * cl); outY = (float) (cosLat * sl); outZ = (float) sinLat;
    }

    /**
     * How much closer than elsewhere the globe stays one. Laid flat it opens up behind the pole, all the way to the sky. So that
     * waits until the pole is beyond the edge of the screen; right at a pole the map is never flat. At the equator the poles are at the globe's own edge.
     */
    private float later() {
        float t = Math.max(0, Math.min(1, ((float) Math.abs(Math.toDegrees(Math.asin(sinLat))) - 5) / 25)), far = t * t * (3 - 2 * t);
        if (far == 0 || h == 0) return 0;
        double needed = Math.log(2 * Math.PI * h * 0.55 / Math.max(0.0005, cosLat) / Geo.TILE) / Math.log(2);
        return far * (float) Math.max(0, needed - BALL_ZOOM);
    }

    /** 0 while the map is flat, 1 once it is a globe. */
    private float round() { aim(); return curl; }
    private double radius() { return scale() / (2 * Math.PI); }

    private float px, py;
    private void place(double x, double y) {
        aim();
        if (x == atX && y == atY) return;
        atX = x; atY = y;
        double d = x - cx;
        if (d > 0.5) d -= 1; else if (d < -0.5) d += 1;  // The short way round, across the date line.
        px = (float) (d * scale + w / 2);
        py = (float) ((y - cy) * scale + h / 2);
        if (curl == 0) return;
        double e = Math.exp(Math.PI * (1 - 2 * y)), sin = (e * e - 1) / (e * e + 1), cos = 2 * e / (e * e + 1);  // Of the latitude.
        double lon = d * 2 * Math.PI, cosLon = Math.cos(lon), r = scale / (2 * Math.PI);
        if (sin * sinLat + cos * cosLat * cosLon < 0.03) { px = py = GONE; return; }
        px += (w / 2 + cos * Math.sin(lon) * r - px) * curl;
        py += (h / 2 - (cosLat * sin - sinLat * cos * cosLon) * r - py) * curl;
    }
    // Which way the globe faces, for placing things from their point on a ball.
    private float eastX, eastY, northX, northY, northZ, outX, outY, outZ;

    /** Like place, for something with its point on a ball worked out already. Much quicker, and there are thousands of them. */
    private boolean put(float bx, float by, float bz, double x, double y) {
        aim();
        atX = Double.NaN;
        if (curl > 0 && outX * bx + outY * by + outZ * bz < 0.03f) { px = py = GONE; return false; }
        float fx = 0, fy = 0;
        if (curl < 1) {
            double d = x - cx;
            if (d > 0.5) d -= 1; else if (d < -0.5) d += 1;
            fx = (float) (d * scale + w / 2);
            fy = (float) ((y - cy) * scale + h / 2);
        }
        if (curl > 0) {
            float r = (float) (scale / (2 * Math.PI)), gx = w / 2 + (eastX * bx + eastY * by) * r, gy = h / 2 - (northX * bx + northY * by + northZ * bz) * r;
            fx += (gx - fx) * curl;
            fy += (gy - fy) * curl;
        }
        px = fx; py = fy;
        return true;
    }
    private boolean put(Plane p) { if (round() > 0) p.ball(); return put(p.ballX, p.ballY, p.ballZ, p.mapX(), p.mapY()); }

    private int view;
    /** Another number whenever the map has moved. */
    int view() { aim(); return view; }

    /** Surely farther than so many pixels outside the screen. Quick, for going through hundreds of ports and stations at every drawing; on the globe it says nothing. */
    boolean far(double x, double y, double edge) {
        aim();
        if (curl != 0) return false;
        double d = Math.abs(x - cx);
        return Math.min(d, 1 - d) * scale > w / 2f + edge || Math.abs(y - cy) * scale > h / 2f + edge;
    }

    float sx(double x, double y) { place(x, y); return px; }
    float sy(double x, double y) { place(x, y); return py; }

    private void pan(float dx, float dy) {
        double k = round(), lat = Math.toRadians(Geo.lat(cy));
        double turnX = dx / radius() / Math.max(0.25, Math.cos(lat)) / (2 * Math.PI);
        double turnY = Geo.y(Math.toDegrees(lat - dy / radius())) - cy;
        cx += dx / scale() * (1 - k) + turnX * k;
        cy += dy / scale() * (1 - k) + (dy == 0 ? 0 : turnY) * k;
        cx -= Math.floor(cx);
        double edge = Math.max(0.02, Math.min(0.5, h / 2 / scale()) * (1 - k));
        cy = Math.max(edge, Math.min(1 - edge, cy));
    }

    /** How close the map goes. Closer in a port, where ships in their real size have to fit their piers. */
    private float most() { return harbor.near(cx, cy) ? 16 : MAX_ZOOM; }

    private void zoomAt(float by, float x, float y) {
        float next = Math.max(MIN_ZOOM, Math.min(most(), zoom + by));
        double before = scale();
        zoom = targetZoom = next;
        double keep = (1 / before - 1 / scale()) * (1 - round());
        cx += (x - w / 2) * keep;
        cy += (y - h / 2) * keep;
        pan(0, 0);
        markZoomed();
    }

    /** Quick taps add up. But while the map finds its own way somewhere, they count from what is seen: its goal can lie on the other side of that. */
    private void step(float by) {
        targetZoom = Math.max(MIN_ZOOM, Math.min(most(), Math.round(((zoomedByHand ? targetZoom : zoom) + by) * 2) / 2f));
        markZoomed();
    }

    private void markZoomed() {
        logGo = false;
        zoomedByHand = true;
        keptAt = SystemClock.uptimeMillis();
        if (!leader() && !visiting) moved = true;
    }

    /** Whether there is something that the map goes along with. */
    private boolean leader() { return tracker.followed != null || tracker.santa || !tracker.guest.isEmpty(); }

    /** Somebody centers the map on something: it goes there as close as it is now. */
    private void keepZoom() {
        if (!zoomedByHand) targetZoom = zoom;  // Else a step of the buttons may still be on its way.
        zoomedByHand = true;
        keptAt = SystemClock.uptimeMillis();
    }

    /** The button that centers: back to what is followed, as close as the map is now, or home. */
    private void center() {
        tracker.select(null);
        if (!tracker.resting()) visit(null, false);
        if (!leader() && !tracker.resting()) { goHome(false); return; }
        log = null;
        moved = false;
        flingX = flingY = 0;
        keepZoom();
    }

    /** Opens an airport's card. With go, the map moves there and stays. */
    void visit(Airports.Airport a, boolean go) {
        if (a != null && go) { tracker.leaveTour(); tracker.hold("A" + a.code); }
        tracker.openAirport(a);
        visiting = a != null && (go || visiting);
        if (a != null) log = null;
        peek = null;
        if (go || a == null) { moved = false; flingX = flingY = 0; }
        if (go) keepZoom();
    }

    /** The map goes back to where it rests, unless somebody has moved it or reads something. a: the airport, or null when it is a port, which the tracker opens. */
    boolean rest(Airports.Airport a) {
        if (still || fingers || moved || log != null) return false;
        if (a != null) { visit(a, true); zoomedByHand = false; panels.invalidate(); }
        return true;
    }

    private void look(Plane p) {
        tracker.leaveTour();
        log = null;
        tracker.select(p);
        peek = p;
        recalled = false;  // Only back() says otherwise. Left from an earlier one, closing this card would open the tour's list.
        visiting = true;  // Closing the aircraft's card leads back to the airport.
        moved = false;
        keepZoom();
        flingX = flingY = 0;
    }

    void goHome(boolean now) {
        log = null;
        moved = false;
        zoomedByHand = arrived = false;
        flingX = flingY = 0;
        if (now) {
            cx = Geo.x(prefs.hasHome ? prefs.homeLon : -80);
            cy = Geo.y(prefs.hasHome ? prefs.homeLat : 28);
            zoom = targetZoom = prefs.hasHome ? prefs.homeZoom : 2.2f;
        }
    }

    /** Somebody closed what they were looking at: the map stays where it is, and goes on by itself once the screen hasn't been touched for a while. */
    void linger() {
        targetZoom = zoom;  // It may have been on its way.
        moved = true;
    }

    private void closeHere(Runnable close) { close.run(); linger(); }
    private void stopFollowing() { closeHere(() -> tracker.stopFollowing(true)); }
    private void closeAirport() {
        if (tracker.open != null) tracker.letGo("A" + tracker.open.airport.code);
        closeHere(() -> visit(null, false));
    }

    /** One that the map went to from an airport's card leads back to that card. */
    private void closePlane() { boolean back = recalled && peek != null; if (peek != null && tracker.open == null) closeHere(() -> tracker.select(null)); else tracker.select(null); if (back) openStops(older); }

    /** Lets go of everything and goes home. */
    void leave() {
        tracker.letGo(prefs.held);
        if (!tracker.guest.isEmpty()) tracker.stopGuest();  // May start following a watched aircraft, which is let go next.
        if (tracker.followed != null || tracker.santa) tracker.stopFollowing(true);
        tracker.hush();
        tracker.select(null);
        visit(null, false);
        goHome(false);
        refresh();
        panels.postInvalidate();
    }

    /** Closes the flight log, which would stay in front of an aircraft that is followed now. */
    void leaveLog() { log = null; }

    /** Settings changed the home zoom: show it right away. */
    void previewHome() {
        if (tracker.followed != null) return;
        goHome(still);  // Behind settings it goes there at once: gliding would draw the whole map for every step.
        refresh();
    }

    void followChanged() {
        visiting &= tracker.open != null;
        log = null;
        cruising = false;
        moved = false;
        arrived = false;
        flingX = flingY = 0;
        String guest = tracker.guest;
        // Launches and ports are seen whole only at a zoom of their own.
        if (!tracker.picking || !guest.isEmpty() && !(Harbor.mine(guest) ? harbor.sails(guest) : guest.startsWith("T") || Subway.mine(guest) || Space.orbits(guest))) { zoomedByHand = false; return; }
        keepZoom();
        if (tracker.santa || Space.orbits(guest)) targetZoom = Math.min(targetZoom, FAST_ZOOM);
    }

    private static final float FAST_ZOOM = 7;  // Closer, the ground would rush by under a space station.

    double centerLat() { return Geo.lat(cy); }
    double centerLon() { return Geo.lon(cx); }

    void message(String title, String detail, boolean important) {
        messageTitle = title; messageDetail = detail; messageImportant = important;
        messageAt = SystemClock.uptimeMillis();
        messageAirport = null;
        messagePort = messageStation = "";
        messagePlane = null;
        messageSanta = false;
        messageGuest = "";
        refresh();
        panels.postInvalidate();
    }

    void news(Airports.Airport a, String title, String detail) {
        if (messageAirport == null && reading()) return;
        message(title, detail, true);
        messageAirport = a;
    }

    /** A ship came into a watched port or left it. A tap goes to the port. */
    void portNews(String port, String title, String detail) {
        message(title, detail, true);
        messagePort = port;
    }

    /** A train came into a watched station or left it. A tap goes to the station. */
    void stationNews(String station, String title, String detail) {
        message(title, detail, true);
        messageStation = station;
    }

    /** Points out a rare aircraft, unless there is something else to read. It stays a little longer, for people to come and look. */
    boolean rare(Plane p, String title, String detail) {
        if (still || log != null || messageTitle != null && SystemClock.uptimeMillis() - messageAt < stay()) return false;
        message(title, detail, true);
        messagePlane = p;
        return true;
    }

    /** About a launch or a station, unless there is something else to read. A tap goes to it. now: whatever else is there. */
    boolean tell(String guest, String title, String detail, boolean now) {
        if (still || !now && messageTitle != null && SystemClock.uptimeMillis() - messageAt < stay()) return false;
        message(title, detail, true);
        messageGuest = guest;
        return true;
    }

    /** Whether somebody is reading a card or has just touched the map. */
    boolean busyNow() { return still || fingers || SystemClock.uptimeMillis() - touchedAt < 20000 && (tracker.selected != null || tracker.open != null || log != null); }

    /** Goes to a launch or station that was picked. */
    void pick(String guest) { tracker.hold(guest); tracker.select(null); visit(null, false); if (!tracker.guest.equals(guest) || tracker.touring) tracker.followGuest(guest); }

    /** Tries out what happens in an emergency, with an aircraft that has none. */
    void drill() {
        visit(null, false);
        String not = tracker.drill();
        if (not != null) message("No practice now", not, false);
        refresh();
    }

    /** What a search word asked for. */
    void rehearse(String word) { space.rehearse(word); refresh(); panels.invalidate(); }

    /** How long the message stays: longest where a tap leads somewhere people have to come and look at. */
    private long stay() { return messagePlane != null || messageSanta || !messageGuest.isEmpty() ? NOTE_MS : messageImportant ? NEWS_MS : 7000; }

    /** Whether something is up that mustn't be cut short by what can wait. */
    boolean reading() { return messageTitle != null && messageImportant && SystemClock.uptimeMillis() - messageAt < stay(); }

    /** Seen again after the night. */
    void awake() {
        messageTitle = null;
        touchedAt = SystemClock.uptimeMillis();
        lookedAt = 0;
        invalidate();
        panels.invalidate();
    }

    // ------------------------------------------------------------ the last flights of a watched tail

    private void openLog(String tail) {
        tracker.select(null);
        visit(null, false);
        log = tail;
        logOf = 0;
        showFlight();
    }

    private void closeLog() {
        if (log == null) return;
        closeHere(() -> log = null);
        panels.invalidate();
    }

    /** The map goes where the picked flight was. */
    private void showFlight() { logGo = true; moved = false; zoomedByHand = false; flingX = flingY = 0; invalidate(); panels.invalidate(); }

    /** The flight that is picked, or null. */
    private FlightLog.Flight flight() {
        List<FlightLog.Flight> all = tracker.log.of(log);
        for (FlightLog.Flight f : all) if (logOf == 0 || Math.abs(f.left - logOf) < 60000) return f;
        return all.isEmpty() ? null : all.get(0);
    }

    /** Where the map has to be to show a flight beside or above the card: x, y and zoom, or null when nobody knows where it was. */
    private double[] around(FlightLog.Flight f) {
        List<double[]> at = new ArrayList<>();
        for (Track.Fix x : f.line) at.add(new double[] {x.x, x.y});
        for (Airports.Airport a : new Airports.Airport[] {f.start, f.end}) if (a != null) at.add(new double[] {Geo.x(a.lon), Geo.y(a.lat)});
        if (at.isEmpty()) return null;
        double first = at.get(0)[0], left = first, right = first, top = 1, low = 0;
        for (double[] p : at) {
            double x = p[0] - first > 0.5 ? p[0] - 1 : p[0] - first < -0.5 ? p[0] + 1 : p[0];  // Across the date line.
            left = Math.min(left, x); right = Math.max(right, x); top = Math.min(top, p[1]); low = Math.max(low, p[1]);
        }
        boolean wide = w > h;
        float x0 = wide ? 470 : 60, x1 = w - (wide ? 320 : 60), y0 = wide ? 110 : 330, y1 = wide ? h - 110 : h - logTall() - 90;
        double z = Math.log(Math.min((x1 - x0) / Math.max(1e-9, right - left), (y1 - y0) / Math.max(1e-9, low - top)) / Geo.TILE) / Math.log(2);
        z = Math.max(FLAT_ZOOM + 0.1, Math.min(10.5, z));
        double s = Geo.TILE * Math.pow(2, z);
        return new double[] {(left + right) / 2 - ((x0 + x1) / 2 - w / 2) / s, (top + low) / 2 - ((y0 + y1) / 2 - h / 2) / s, z};
    }

    private int logRows() { return Math.min(w > h ? 7 : 9, tracker.log.of(log).size()); }
    private float logTall() { return 100 + Math.max(1, logRows()) * 54 + 18; }

    /** The flights of the last days, newest first. A tap on one shows it on the map. */
    private void logCard(Canvas c, boolean draw) {
        List<FlightLog.Flight> all = tracker.log.of(log);
        int n = logRows();
        float wide = Math.min(404, w - 44), tall = logTall(), left = 22, top = h - tall - 40, row = 54;
        RectF box = new RectF(left, top, left + wide, top + tall);
        taken.add(new RectF(box));
        if (!draw) return;
        panel(c, box, 36);
        float x = left + 24, inner = wide - 48, y = top + 96;
        say(c, fit(prefs.called(log), 30, medium, inner - 44), x, top + 48, 30, TEXT, medium);
        boolean done = tracker.log.complete(log);
        String days = "Last " + FlightLog.DAYS + " days", count = all.isEmpty() ? days : days + " \u00b7 " + all.size() + (all.size() == 1 ? " flight" : " flights");
        say(c, (prefs.nickname(log).isEmpty() ? "" : log + " \u00b7 ") + count + (all.isEmpty() || done ? "" : " so far"), x, top + 74, 15, SOFT, regular);
        cross(c, left + wide - 40, top + 40, this::closeLog);
        if (n == 0) { say(c, done ? "No flights seen" : "Looking them up\u2026", x, y + 32, 16, SOFT, regular); return; }
        FlightLog.Flight picked = flight();
        for (int i = 0; i < n; i++, y += row) {
            final FlightLog.Flight f = all.get(i);
            RectF area = new RectF(x - 14, y + 1, x + inner + 14, y + row - 1);
            boolean on = f == picked;
            if (on || held(area.centerX(), area.centerY())) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(on ? 0x40ffffff : 0x26ffffff);
                c.drawRoundRect(area, 18, 18, paint);
            }
            long mins = Math.max(1, (f.landed - f.left) / 60000);
            String when = Landings.when(f.left, System.currentTimeMillis(), t -> clockTime(t, f.start), f.start == null ? null : f.start.zone()), took = mins < 60 ? mins + " min" : mins / 60 + "h " + mins % 60 + "m";
            String[] two = Times.halves(when);
            when = two[0];
            if (two[1] != null) took = two[1] + " \u00b7 " + took;
            text.setTextAlign(Paint.Align.RIGHT);
            say(c, when, x + inner, y + 24, 15, TEXT, regular);
            say(c, took, x + inner, y + 43, 13, SOFT, regular);
            text.setTextAlign(Paint.Align.LEFT);
            float room = inner - measure(took, 13, regular) - 14;
            Airports.Airport a = f.start, b = f.end;
            say(c, fit(a == null && b == null ? "Airports not known" : a == null ? "To " + b.shown() : b == null ? "From " + a.shown() : a.shown() + " to " + b.shown(), 18, medium, inner - measure(when, 15, regular) - 14), x, y + 24, 18, TEXT, medium);
            float in = 0;
            if (!f.rounds.isEmpty()) {
                String around = "Went around" + (f.rounds.size() == 1 ? "" : f.rounds.size() == 2 ? " twice" : " " + f.rounds.size() + " times");
                if (b == null || !b.shown().equals(f.rounds.get(f.rounds.size() - 1).at)) around += " at " + f.rounds.get(f.rounds.size() - 1).at;
                say(c, around, x, y + 43, 13, ROUND, medium);
                in = text.measureText(around) + 10;
            }
            String places = a == null ? b == null ? "" : b.place : b == null ? a.place : a == b ? a.place : a.place + " to " + b.place;
            if (room - in > 60) say(c, fit(places, 13, regular, room - in), x + in, y + 43, 13, SOFT, regular);
            buttons.add(new Button(area, () -> { logOf = f.left; showFlight(); }));
        }
    }

    // ------------------------------------------------------------ where the world tour has been

    private void openStops(int page) {
        recalled = false;
        tracker.select(null);
        visit(null, false);
        log = STOPS;
        older = page;
        tracker.lookBack();
        invalidate();
        panels.invalidate();
    }

    private List<Recall.One> stops() {
        List<Recall.One> all = tracker.recall.last(System.currentTimeMillis());
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).ship() ? !prefs.ships || ship(all.get(i)) == null : all.get(i).train() ? !prefs.trains : !prefs.planes) all.remove(i);
        return all;
    }

    private static Ship ship(Recall.One o) {
        for (Ship s : Ship.all) if (s.id().equals(o.id)) return s;
        return null;
    }

    /** The stops of the last day, newest first. A tap goes there. */
    private void stopsCard(Canvas c, boolean draw) {
        List<Recall.One> all = stops();
        int page = w > h ? 6 : 9, pages = Math.max(1, (all.size() + page - 1) / page);
        older = Math.min(older, pages - 1);
        List<Recall.One> some = all.subList(older * page, Math.min(all.size(), (older + 1) * page));
        float row = 66, wide = Math.min(404, w - 44), left = 22, tall = 92 + Math.max(1, pages > 1 ? page : some.size()) * row + (pages > 1 ? 74 : 16), top = h - tall - 40, pic = 92;
        RectF box = new RectF(left, top, left + wide, top + tall);
        taken.add(new RectF(box));
        if (!draw) return;
        panel(c, box, 36);
        float x = left + 24, inner = wide - 48, y = top + 86;
        say(c, "World tour", x, top + 48, 30, TEXT, medium);
        say(c, "Last 24 hours \u00b7 " + all.size() + (all.size() == 1 ? " stop" : " stops"), x, top + 72, 15, SOFT, regular);
        cross(c, left + wide - 40, top + 40, () -> log = null);
        for (final Recall.One o : some) {
            RectF area = new RectF(x - 14, y + 1, x + inner + 14, y + row - 1);
            if (held(area.centerX(), area.centerY())) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x26ffffff);
                c.drawRoundRect(area, 18, 18, paint);
            }
            Ship s = o.ship() ? ship(o) : null;
            Bitmap b = s != null ? harbor.art.side(s, Math.round(pic * unit)) : o.train() ? null : tracker.livery.small(o.plane(), Math.round(pic * unit));
            if (b != null) {
                float high = b.getHeight() / unit * pic / (b.getWidth() / unit), k = Math.min(1, (row - 10) / high);
                rect.set(x + pic / 2 * (1 - k), y + row / 2 - high * k / 2, x + pic / 2 * (1 + k), y + row / 2 + high * k / 2);
                image.setAlpha(255);
                c.drawBitmap(b, null, rect, image);
            }
            float tx = x + pic + 14, room = inner - pic - 14;
            String when = prefs.time(o.at), state = s == null && !o.train() ? tracker.doing(o) : tracker.touring && tracker.guest.equals(o.id) ? "On the map now" : s != null ? harbor.state(s, true) : railway.doing(o.id);
            say(c, fit(o.title, 17, medium, room), tx, y + 22, 17, TEXT, medium);
            say(c, fit(when + (o.what.isEmpty() ? "" : " \u00b7 " + o.what), 13.5f, regular, room), tx, y + 40, 13.5f, SOFT, regular);
            int there = state.lastIndexOf(" (");  // Too long with both clocks, it is the port's alone: half a time says nothing.
            if (there > 0 && measure(state, 13.5f, medium) > room) state = state.substring(0, there);
            say(c, fit(state, 13.5f, medium, room), tx, y + 57, 13.5f, o.now != null && o.now.airborne() ? tint : TEXT, medium);
            buttons.add(new Button(area, () -> back(o)));
            y += row;
        }
        if (pages == 1) return;
        float by = top + tall - 62, half = (inner - 10) / 2;
        if (older > 0) textButton(c, "Newer", new RectF(x, by, x + half, by + 44), false, () -> older--);
        if (older < pages - 1) textButton(c, "Older", new RectF(x + half + 10, by, x + inner, by + 44), false, () -> older++);
    }

    /** Goes to one of them, and shows its card with Follow and Watch. */
    private void back(Recall.One o) {
        if (tracker.touring && o.id.equals(tracker.followed != null ? tracker.followed.hex : tracker.guest)) { log = null; return; }  // It is there.
        if (o.ship()) { log = null; pick(o.id); return; }
        if (o.train()) { log = null; railway.open(o.id); return; }
        Plane p = tracker.again(o);
        if (p == null && !o.asked) { message("Looking for " + (o.reg.isEmpty() ? o.title : o.reg), "Try again in a moment", false); return; }
        if (p == null) { message((o.reg.isEmpty() ? o.title : o.reg) + " can't be found right now", "Nobody hears it. It may have landed or be far from any receiver", false); return; }
        look(p);
        visiting = false;
        recalled = true;
    }

    /** All its flights faintly, and the picked one in the colors of its altitude. */
    private void drawLog(Canvas c) {
        FlightLog.Flight picked = flight();
        List<FlightLog.Flight> all = tracker.log.of(log);
        for (int i = Math.min(12, all.size()) - 1; i >= 0; i--) if (all.get(i) != picked) drawFlight(c, all.get(i), false);
        if (picked == null) return;
        drawFlight(c, picked, true);
        drawRounds(c, picked.rounds, true);
        for (Airports.Airport a : new Airports.Airport[] {picked.start, picked.end}) {
            if (a == null) continue;
            float x = sx(Geo.x(a.lon), Geo.y(a.lat)), y = sy(Geo.x(a.lon), Geo.y(a.lat));
            if (x == GONE || marked(a)) continue;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xb3000000);
            c.drawCircle(x, y, 8, paint);
            paint.setColor(0xffffffff);
            c.drawCircle(x, y, 5, paint);
            word(c, a.shown(), x, y - 15, 16, medium, TEXT, 0, 1, true);
        }
    }

    /** Whether the map shows this airport with its name anyway. */
    private boolean marked(Airports.Airport a) {
        for (Field f : fields) if (!f.pill.isEmpty() && f.airport.code.equals(a.code)) return true;
        return false;
    }

    // ------------------------------------------------------------ Christmas Eve

    private static final long FLYBY_MS = 5 * 60000, PRACTICE_MS = 15 * 60000, NOSE_MS = 800;
    private static final float SANTA_ZOOM = 4.5f;
    private Santa santa;
    private String santaFor = "";
    private long practice, practiceUntil;  // How far ahead of the clock a practice flight is, and until when it goes on.
    private boolean santaTold, messageSanta;
    private Sleigh sleigh;

    private long santaTime() { return System.currentTimeMillis() + practice; }

    /** The way he takes when he is on it now, else null. */
    private Santa santa() {
        if (!prefs.hasHome) return null;
        long real = SystemClock.elapsedRealtime();
        if (practice != 0 && real > practiceUntil) practice = 0;
        // Asked several times for every drawing, all year: the date is only looked at once a minute.
        if (santa == null || real >= santaCheck || santaPractice != practice || santaLat != prefs.homeLat || santaLon != prefs.homeLon) {
            santaCheck = real + 60000;
            santaPractice = practice;
            santaLat = prefs.homeLat; santaLon = prefs.homeLon;
            long eve = Santa.eve(santaTime());
            String key = eve + " " + santaLat + " " + santaLon + " " + java.util.TimeZone.getDefault().getID();
            if (!key.equals(santaFor)) { santaFor = key; santa = new Santa(eve, santaLat, santaLon, true, java.util.TimeZone.getDefault()); }
        }
        return santa.on(santaTime()) && (practice != 0 || prefs.santaGone != santa.eve) ? santa : null;
    }

    private long santaCheck, santaPractice;
    private double santaLat, santaLon;

    /** On any day: he comes by in a few minutes, to try it out. On Christmas Eve it is the real one. */
    void practice() {
        practice = 0;
        if (prefs.santaGone != 0) { prefs.santaGone = 0; prefs.save(); }
        if (prefs.hasHome && santa() == null) {
            practice = santa.home.at - FLYBY_MS - System.currentTimeMillis();
            practiceUntil = SystemClock.elapsedRealtime() + PRACTICE_MS;
        }
        santaTold = false;
        Santa s = santa();
        if (s == null) return;
        visit(null, false);
        tracker.santa(s.eve, practice != 0);
        tracker.followSanta();
    }

    /** Off the list and the map. Typing his name again brings him back. */
    private void dismissSanta() {
        if (practice == 0 && santa() != null) { prefs.santaGone = santa.eve; prefs.save(); }
        practice = 0;
        if (tracker.santa) closeHere(tracker::dismissSanta); else tracker.dismissSanta();
        if (messageSanta) messageTitle = null;
        refresh();
        panels.invalidate();
    }

    private void santaTick() {
        Santa s = santa();
        boolean before = tracker.santa;
        if (tracker.santa(s == null ? 0 : s.eve, practice != 0)) message("Santa is in the air", "Now following", true);
        if (before && s == null) message("Santa is back at the North Pole", "See you next year", true);
        if (s == null) { santaTold = false; return; }
        long left = s.home.at - santaTime();
        if (santaTold || left < 0 || left > 15 * 60000 || still || messageTitle != null && SystemClock.uptimeMillis() - messageAt < stay()) return;
        santaTold = true;
        message("Santa is almost here", "Time to be asleep!", true);
        messageSanta = true;
    }

    private void drawSanta(Canvas c) {
        Santa s = santa();
        if (s == null) return;
        long now = santaTime();
        double[] at = s.at(now);
        float x = sx(at[0], at[1]), y = sy(at[0], at[1]);
        if (x == GONE || x < -90 || x > w + 90 || y < -60 || y > h + 60) return;
        if (sleigh == null) sleigh = new Sleigh();
        final boolean left = s.leftward(now), lit = !tracker.santa || !prefs.blink || SystemClock.uptimeMillis() / NOSE_MS % 2 == 0;
        sketch(c, "sleigh", x, y, 100, on -> sleigh.draw(on, 0, 0, 0.8f, left, lit, true));
    }

    /** Where he has been so far tonight, and the next stop. */
    private void drawSantaWay(Canvas c) {
        Santa s = santa();
        if (s == null) return;
        long now = santaTime();
        List<double[]> way = new ArrayList<>();
        for (Santa.Stop o : s.stops) if (o.at <= now) way.add(new double[] {o.x, o.y});
        way.add(s.at(now));
        while (way.size() > 12) way.remove(0);
        float[] at = new float[2 * way.size()];
        int[] color = new int[way.size()];
        int n = 0;
        for (int i = 0; i < way.size(); i++) {
            float x = sx(way.get(i)[0] - Math.floor(way.get(i)[0]), way.get(i)[1]), y = sy(way.get(i)[0] - Math.floor(way.get(i)[0]), way.get(i)[1]);
            // On the far side, or over the edge of the flat map: the line begins again after that.
            if (x == GONE || n > 0 && Math.abs(x - at[2 * n - 2]) > scale() / 2) { n = 0; if (x == GONE) continue; }
            at[2 * n] = x; at[2 * n + 1] = y;
            color[n++] = (30 + 190 * i / way.size()) << 24 | 0xffd98a;
        }
        if (n > 1) ribbon(c, at, color, n, 3);
        Santa.Stop next = s.next(now);
        float x = sx(next.x - Math.floor(next.x), next.y), y = sy(next.x - Math.floor(next.x), next.y);
        if (x == GONE || next.home) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffffd98a);
        c.drawCircle(x, y, 4, paint);
        word(c, next.name, x, y + 24, 16, medium, TEXT, 0, 1, true);
    }

    /** At the top of the list while he is flying. */
    private float santaRow(Canvas c, float top, boolean draw) {
        Santa s = santa();
        if (s == null) return top;
        boolean on = tracker.santa;
        float right = w - 22;
        RectF box = new RectF(right - 270, top, right, top + 60), area = new RectF(box.left + 6, top + 6, right - 6, top + 54);
        taken.add(new RectF(box));
        if (!draw) return box.bottom + 12;
        panel(c, box, 28);
        if (on || held(area.centerX(), area.centerY())) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(on ? 0xffffffff : 0x33ffffff);
            c.drawRoundRect(area, 22, 22, paint);
        }
        say(c, "Santa", box.left + 22, top + 36, 18, on ? INK : TEXT, medium);
        text.setTextAlign(Paint.Align.RIGHT);
        say(c, fit("To " + s.next(santaTime()).name, 14, regular, 130), right - 60, top + 35, 14, on ? INK : SOFT, regular);
        text.setTextAlign(Paint.Align.LEFT);
        if (!on) buttons.add(new Button(area, tracker::followSanta));
        cross(c, right - 32, top + 30, on, this::dismissSanta);
        return box.bottom + 12;
    }

    private void santaCard(Canvas c, boolean draw) {
        Santa s = santa();
        if (s == null) return;
        float wide = Math.min(404, w - 44), left = 22, tall = 376, top = h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        taken.add(new RectF(box));
        if (!draw) return;
        panel(c, box, 36);
        long now = santaTime();
        if (sleigh == null) sleigh = new Sleigh();
        sleigh.draw(c, left + wide / 2 - 12, top + 80, 1.75f, false, true, false);
        float x = left + 24, inner = wide - 48, y = top + 160;
        say(c, "Santa Claus", x, y, 30, TEXT, medium);
        double[] at = s.at(now);
        double km = Geo.km(prefs.homeLat, prefs.homeLon, Geo.lat(at[1]), Geo.lon(at[0]));
        text.setTextAlign(Paint.Align.RIGHT);
        say(c, String.format(Locale.US, "%,d %s from home", Math.round(prefs.miles ? km / 1.609344 : km), prefs.miles ? "mi" : "km"), x + inner, y - 2, 14, SOFT, regular);
        text.setTextAlign(Paint.Align.LEFT);
        String[][] rows = {{"Last stop", s.last(now).home ? "Your place" : s.last(now).name}, {"Next stop", s.next(now).home ? "Your place" : s.next(now).name},
            {now < s.home.at ? "At your place about" : "Was at your place at", clockTime(Math.round((s.home.at - practice) / 300000.0) * 300)}, {"Presents delivered", String.format(Locale.US, "%,d", s.presents(now))}};
        for (String[] r : rows) {
            y += 32;
            say(c, r[0], x, y, 16, SOFT, regular);
            text.setTextAlign(Paint.Align.RIGHT);
            say(c, r[1], x + inner, y, 17, TEXT, medium);
            text.setTextAlign(Paint.Align.LEFT);
        }
        textButton(c, "Stop following", new RectF(x, top + tall - 72, x + inner, top + tall - 22), true, this::stopFollowing);
    }

    private void drawFlight(Canvas c, FlightLog.Flight f, boolean strong) {
        List<double[]> way = new ArrayList<>();
        if (strong && f.line.size() > 1) { drawPath(c, f.line, null); return; }
        for (Track.Fix x : f.line) way.add(new double[] {x.x, x.y});
        if (way.size() < 2 && f.start != null && f.end != null) {  // Only the ends are known: straight across.
            way.clear();
            way.add(new double[] {Geo.x(f.start.lon), Geo.y(f.start.lat)});
            way.add(new double[] {Geo.x(f.end.lon), Geo.y(f.end.lat)});
        }
        if (way.size() < 2) return;
        float[] at = new float[2 * way.size()];
        int[] color = new int[way.size()];
        java.util.Arrays.fill(color, strong ? 0xe6ffffff : 0x73ffffff);
        for (int i = 0; i < way.size(); i++) {
            at[2 * i] = sx(way.get(i)[0], way.get(i)[1]); at[2 * i + 1] = sy(way.get(i)[0], way.get(i)[1]);
            if (at[2 * i] == GONE) return;
        }
        ribbon(c, at, color, way.size(), strong ? 3.6f : 2.4f);
    }

    private static final double CRUISE_KM = 900;  // Across the longer side of the screen, everywhere on earth: about 560 miles. Up to this, one request reaches all but the corners.
    private boolean cruising;  // The followed aircraft is high and fast.

    /** Starts at a greater height and speed than it ends at, so that the map doesn't go back and forth near the limits. What isn't known changes nothing. */
    private boolean cruises(Plane p) {
        if (p.ground || p.altFt < 26000 || p.speedKt < 300) cruising = false;
        else if (p.altFt > 28000 && p.speedKt > 350) cruising = true;
        return cruising;
    }

    /** In steps, or each move north would be a new zoom. */
    private float cruiseZoom(Plane p) { return Math.round(10 * Math.log(Geo.kmPerPx(p.showLat, 0) * Math.max(w, h) / CRUISE_KM) / Math.log(2)) / 10f; }

    private float followZoom(Plane p) {
        if (!tracker.touring && cruises(p)) return cruiseZoom(p);  // The world tour is there to look at the aircraft itself.
        float alt = Float.isNaN(p.altFt) ? 20000 : p.ground || !(p.above < 10000) ? p.altFt : Math.max(0, p.above);
        // Close in for takeoff and landing, wide for the cruise.
        if (alt < 2500) return 11.2f;
        if (alt < 10000) return 11.2f - (alt - 2500) / 7500 * 1.7f;
        if (alt < 28000) return 9.5f - (alt - 10000) / 18000 * 1.3f;
        return 8.2f;
    }

    private static final float GENTLE = 0.25f;  // Zoom levels in a second.

    /** Moves the view by itself. Returns true while something is moving fast enough to need every frame. */
    private boolean drive(float dt, float gone, long now) {
        if (still) return false;
        Plane f = tracker.followed;
        boolean fast = false, leader = leader();
        behind = -1;
        double[] guest = tracker.guest.isEmpty() ? null : Harbor.mine(tracker.guest) ? harbor.aim() : Railway.mine(tracker.guest) ? railway.aim() : Subway.mine(tracker.guest) ? subway.aim() : space.aim();
        if (!fingers && moved && now - touchedAt > (leader ? RESUME_AFTER_MS : HOME_AFTER_MS)
                && (leader && !tracker.justLooking() || tracker.selected == null && (tracker.open == null || visiting))) {
            if (leader || tracker.resting()) { moved = false; log = null; flingX = flingY = 0; } else goHome(false);
        }
        // Somebody reads the card of an aircraft that came by where they had sent the map: closing in on that place would take it out of view.
        boolean reading = tracker.selected != null && tracker.selected != peek && (tracker.justLooking() || visiting && !tracker.resting());
        if (zoomedByHand && !moved && !fingers && !reading && now - Math.max(touchedAt, keptAt) > KEEP_ZOOM_MS) { zoomedByHand = false; arrived = true; }
        if (peek != tracker.selected) peek = null;
        visiting &= tracker.open != null;
        if (Math.hypot(flingX, flingY) > 15) {
            pan(flingX * dt, flingY * dt);
            float slow = (float) Math.exp(-dt * 4);
            flingX *= slow; flingY *= slow;
            fast = true;
        }
        if (log != null && now - touchedAt > HOME_AFTER_MS) { goHome(false); panels.invalidate(); }
        if (log != null && (tracker.selected != null || tracker.open != null)) log = null;  // Another card took its place.
        if (STOPS.equals(log)) tracker.lookBack();
        boolean flights = log != null && !STOPS.equals(log);
        FlightLog.Flight old = !flights || !logGo ? null : flight();
        double[] around = old == null ? null : around(old);
        if (!moved && !fingers && (f != null || prefs.hasHome) && (!flights || around != null)) {
            double tx, ty;
            if (flights) {
                if (!zoomedByHand) targetZoom = (float) around[2];
                tx = around[0];
                ty = around[1];
            } else if (peek != null || visiting) {
                if (peek == null && !zoomedByHand) targetZoom = 9.2f;
                tx = (peek != null ? Geo.x(peek.showLon) : Geo.x(tracker.open.airport.lon)) - (w > h ? 170 : 0) / scale();
                ty = (peek != null ? Geo.y(peek.showLat) : Geo.y(tracker.open.airport.lat)) + (w > h ? 10 : 200) / scale();
            } else if (guest != null) {
                if (!zoomedByHand) targetZoom = (float) guest[2];
                // Room for the card takes as many pixels at every zoom.
                double off = zoomedByHand || Railway.mine(tracker.guest) || Subway.mine(tracker.guest) ? 1 / scale() - Math.pow(2, -guest[2]) / Geo.TILE : 0;
                tx = guest[0] + guest[3] * off;
                ty = guest[1] + guest[4] * off;
            } else if (tracker.santa && santa() != null) {
                if (!zoomedByHand) targetZoom = SANTA_ZOOM;
                double[] at = santa.at(santaTime());
                tx = at[0] - (w > h ? 90 : 0) / scale();
                ty = at[1] + (w > h ? 10 : 90) / scale();
            } else if (f != null) {
                float usual = followZoom(f);  // Also tells whether it is in cruise.
                if (!zoomedByHand) targetZoom = usual;
                boolean wide = w > h;
                // Leave room for the card in the bottom left.
                tx = Geo.x(f.showLon) - (wide ? 90 : 0) / scale();
                ty = Geo.y(f.showLat) + (wide ? 10 : 90) / scale();
            } else {
                targetZoom = prefs.homeZoom;
                zoomedByHand = false;
                tx = Geo.x(prefs.homeLon);
                ty = Geo.y(prefs.homeLat);
            }
            if (zoomedByHand && targetZoom > MAX_ZOOM && !harbor.near(tx, ty)) targetZoom = MAX_ZOOM;
            double dx = tx - cx, dy = ty - cy;
            if (dx > 0.5) dx -= 1; else if (dx < -0.5) dx += 1;
            double px = behind = Math.hypot(dx, dy) * scale();
            if (px > 6000) {  // Too far to glide over a map that isn't loaded.
                cx = tx; cy = ty; zoom = zoomedByHand || tracker.touring ? targetZoom : targetZoom - 1.5f;  // The tour has loaded the pictures of that zoom.
            } else {
                double k = 1 - Math.exp(-gone * 3.2);
                cx += dx * k; cy += dy * k;
            }
            cx -= Math.floor(cx);
            // Behind a moving aircraft it always trails a little: that is no reason to hurry.
            Plane led = peek != null ? peek : visiting ? null : f;
            fast |= px > 1.5 + (led == null ? guest == null || visiting ? 0 : Math.min(40, space.quick * (1000 / 3.2 + gone * 500)) : Math.min(6, led.drift * scale() * (1000 / 3.2 + gone * 500)));
        }
        if (!prefs.hasHome && f == null && !moved && !fingers) cx = (cx + 1 - dt * 0.004) % 1;  // Turns slowly behind the welcome.
        float dz = targetZoom - zoom;
        if (Math.abs(dz) > 0.002f) {
            // By hand it answers at once. By the time that has really passed, or a slow frame would also zoom slowly.
            float by = dz * (1 - (float) Math.exp(zoomedByHand || moved ? -gone * 7 : -dt * 4));
            // As a ship nears the coast, or an aircraft leaves its cruise, the map closes in slowly.
            boolean gentle = arrived && !zoomedByHand && !moved && log == null && peek == null && !visiting && (f != null || tracker.guest.startsWith("B") || tracker.guest.startsWith("T") || Subway.mine(tracker.guest));
            zoom += gentle ? Math.max(-GENTLE * gone, Math.min(GENTLE * gone, by)) : by;
            pan(0, 0);  // Keeps the flat map's edges out of view on the way in from the globe.
            fast |= Math.abs(dz) > 0.01f;
        } else { zoom = targetZoom; arrived |= !zoomedByHand && !moved && leader; }
        return fast;
    }

    // ------------------------------------------------------------ touch

    @Override public boolean onTouchEvent(MotionEvent e) {
        touchedAt = SystemClock.uptimeMillis();
        tracker.touchedAt = SystemClock.elapsedRealtime();
        int action = e.getActionMasked();
        fingers = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
        if (!tapped(e, action)) {
            pinch.onTouchEvent(e);
            gestures.onTouchEvent(e);
            if (!fingers) pressed = null;
        }
        invalidate();
        if (action != MotionEvent.ACTION_MOVE) panels.invalidate();
        return true;
    }

    private static final int SLIDE = 24, BESIDE = 14, LIT_MS = 160;
    private Button tapping;  // The finger is on this button, and nothing has shown yet that it means the map.
    private float downX, downY;
    private long litUntil;

    /**
     * Buttons have taps of their own. Android's would leave out every second one of quick taps, as part of a double tap, and
     * those of a finger that slides a little or rests a while. While a drawing holds things up, a quick tap looks like that too.
     * False when the touch is meant for the map.
     */
    private boolean tapped(MotionEvent e, int action) {
        float x = e.getX() / unit, y = e.getY() / unit;
        if (action == MotionEvent.ACTION_DOWN) {
            tapping = buttonAt(x, y);
            if (tapping == null) tapping = beside(x, y);
            if (tapping != null && !tapping.shows) tapping = null;
            if (tapping == null) return false;
            downX = x; downY = y;
            flingX = flingY = 0;
            pressed = tapping.area;
            litUntil = 0;
            return true;
        }
        if (tapping == null) return false;
        if (action == MotionEvent.ACTION_UP) {
            Button b = tapping;
            tapping = null;
            litUntil = SystemClock.uptimeMillis() + LIT_MS;  // Or a quick one would never be seen to light up.
            panels.postInvalidateDelayed(LIT_MS + 10);
            b.action.run();
            return true;
        }
        if (action == MotionEvent.ACTION_CANCEL) { tapping = null; pressed = null; return true; }
        if (action == MotionEvent.ACTION_MOVE && Math.hypot(x - downX, y - downY) <= SLIDE) return true;
        // It moves the map after all, or a second finger has come.
        tapping = null;
        pressed = null;
        panels.invalidate();
        MotionEvent start = MotionEvent.obtain(e.getDownTime(), e.getEventTime(), MotionEvent.ACTION_DOWN, e.getX(), e.getY(), 0);
        pinch.onTouchEvent(start);
        gestures.onTouchEvent(start);
        start.recycle();
        pressed = null;
        return false;
    }

    /** A finger is wider than it seems to whoever aims with it. */
    private Button beside(float x, float y) {
        Button best = null;
        double near = BESIDE;
        for (Button b : buttons) {
            if (!b.shows) continue;
            double d = Math.hypot(Math.max(0, Math.max(b.area.left - x, x - b.area.right)), Math.max(0, Math.max(b.area.top - y, y - b.area.bottom)));
            if (d < near) { near = d; best = b; }
        }
        return best;
    }

    private Button buttonAt(float x, float y) {
        for (int i = buttons.size() - 1; i >= 0; i--) if (buttons.get(i).area.contains(x, y)) return buttons.get(i);
        return null;
    }

    private void tapMap(float x, float y) {
        panels.invalidate();
        Santa s = santa();
        double[] at = s == null ? null : s.at(santaTime());
        if (at != null && Math.abs(sx(at[0], at[1]) - x) < 60 && Math.abs(sy(at[0], at[1]) - y) < 34) { tracker.select(null); visit(null, false); if (!tracker.santa) tracker.followSanta(); return; }
        String guest = space.at(x, y);
        if (guest != null) { pick(guest); return; }
        Plane best = null;
        double near = 44;
        for (Plane p : shown) {
            if (!p.picked) continue;
            double d = Math.hypot(sx(p.mapX(), p.mapY()) - x, sy(p.mapX(), p.mapY()) - y);
            if (d < near) { near = d; best = p; }
        }
        String boat = harbor.at(x, y, near);
        if (boat != null) { pick(boat); return; }
        String train = railway.at(x, y, near);
        if (train == null) train = subway.at(x, y, near);
        if (train != null) { pick(train); return; }
        // An airport's name is its own target, however many aircraft stand on the field.
        Field field = null;
        double to = 30;
        for (Field f : fields) {
            if (f.pill.left - 8 < x && x < f.pill.right + 8 && f.pill.top - 8 < y && y < f.pill.bottom + 10 && near > 16) { field = f; best = null; break; }
            double d = Math.hypot(sx(f.x, f.y) - x, sy(f.x, f.y) - y);
            if (d < to && best == null) { to = d; field = f; }
        }
        if (field != null) { visit(field.airport, false); return; }
        if (best == null && log != null) { if (STOPS.equals(log)) log = null; else closeLog(); return; }
        if (best == null && tracker.selected == null && tracker.open != null) { if (!tracker.resting()) closeAirport(); return; }  // The one where the map rests has a button for that.
        if (peek != null && best != peek) closePlane();  // It isn't what led the map here any more.
        tracker.select(best == tracker.followed ? null : best);
    }

    // ------------------------------------------------------------ drawing

    @Override protected void onSizeChanged(int pw, int ph, int ow, int oh) {
        unit = Math.min(pw, ph) / 800f;
        w = pw / unit;
        h = ph / unit;
        placedFor = "";
        atCx = -1;
        words.evictAll();
        stars = null;
        panels.invalidate();
        if (boarded()) callBoard();
    }

    /** Whether the graphics chip draws the map by itself, and all that moves on it. */
    private boolean chip() { return ground != null && !ground.broken; }

    private boolean steady;  // The map stays with something that moves, and that is all it does.
    private double behind = -1;  // How far the map is from where it should be, in pixels, or -1 when it isn't on its way anywhere.
    private double goesX, goesY;  // How fast it goes then, in parts of the world a second, over the last few seconds.

    /** Before rushX and rushY are those of this drawing. */
    private void heading(float gone) {
        double dx = cx - rushX, dy = cy - rushY;
        steady = behind >= 0 && behind < 80 && !fingers && !moved && Math.abs(zoom - lastZoom) <= GENTLE * 1.1f * gone + 0.0005f && Math.abs(dx) < 0.5;
        if (!steady) { goesX = goesY = 0; return; }
        if (!(gone > 0)) return;
        double k = 1 - Math.exp(-gone / 4);
        goesX += (dx / gone - goesX) * k;
        goesY += (dy / gone - goesY) * k;
    }

    private long rushedAt;
    private boolean moving;  // The map is, in this drawing.
    private final Ground.Pace pace = new Ground.Pace("old");
    private boolean called;  // It is to be drawn with the next picture on the screen.
    private final android.view.Choreographer.FrameCallback beat = this::beat;

    /**
     * While the map moves, there is a picture at every second beat of the screen, 30 a second: as many as the frame can keep up. More, now and
     * then, would only make the others look late. With the chip, Android's own window stays as it is: putting it together again is half the work.
     */
    @Override public void invalidate() {
        if (!chip() && !moving) { super.invalidate(); return; }
        if (called) return;
        called = true;
        android.view.Choreographer.getInstance().postFrameCallback(beat);
    }

    private static final long CAP = 25000000;  // Nanoseconds: more than one beat, less than two.
    private long beatAt;

    private void beat(long at) {
        called = false;
        if (moving && at - beatAt < CAP) { invalidate(); return; }
        if (!chip()) { beatAt = at; super.invalidate(); return; }
        if (!isShown() || getWindowVisibility() != VISIBLE || w == 0) return;  // Being shown again draws it.
        // The chip hasn't begun the last one yet: another would only take its place, and nobody would see that one.
        if (ground.busy() && SystemClock.uptimeMillis() - lastFrame < 500) { invalidate(); return; }
        beatAt = at;
        draw(null, true);
    }

    @Override protected void onVisibilityChanged(View of, int to) { super.onVisibilityChanged(of, to); if (to == VISIBLE && beat != null) { invalidate(); if (boarded()) callBoard(); } }
    @Override protected void onWindowVisibilityChanged(int to) { super.onWindowVisibilityChanged(to); if (to == VISIBLE) invalidate(); }

    @Override protected void onDraw(Canvas c) { if (!chip()) draw(c, false); }

    private void draw(Canvas c, boolean chip) {
        long now = SystemClock.uptimeMillis(), real = SystemClock.elapsedRealtime();
        sinceFrame = Math.min(500, now - lastFrame);
        float gone = Math.min(0.5f, (now - lastFrame) / 1000f), dt = Math.min(0.1f, gone);
        lastFrame = now;
        tracker.tick();
        drowsy = drowsy(now);
        tracker.feed.setSlow(drowsy);
        sun.on = prefs.nightMap;
        sun.set(System.currentTimeMillis());
        space.tick(System.currentTimeMillis());
        harbor.tick(System.currentTimeMillis());
        railway.tick(System.currentTimeMillis());
        subway.tick(System.currentTimeMillis());
        santaTick();
        boolean fast = drive(dt, gone, now) || fingers;
        // While it rushes past, no new pictures are fetched: there would be fifty requests a second for places already gone.
        double hurry = gone > 0 ? Math.hypot(cx - rushX, cy - rushY) * scale() / gone + Math.abs(zoom - lastZoom) / gone * 800 : 0;
        heading(gone);
        rushX = cx; rushY = cy;
        if (hurry > (chip && !steady ? 60 : 900)) tiles.hold(250);
        if (hurry > 60) rushedAt = now;
        rushing = hurry > 60 || chip && now - rushedAt < 900;
        look(now);
        time.start(fast ? 7 : 25);
        if (!still) spin = (spin + 0.3f * Math.min(1, gone / 0.08f)) % 1;
        zooming = Math.abs(zoom - lastZoom) > 0.012f;
        lastZoom = zoom;
        easing = stirring = false;
        boolean lay = crowd.due(now, fast);
        float layStep = Math.max(dt, crowd.laidAt == 0 ? 0 : Math.min(0.3f, (now - crowd.laidAt) / 1000f));
        if (!lay || !crowd.canWait(fast)) choose(now, real, fast ? now + 6 : Long.MAX_VALUE);  // Else they would come in one drawing, and that would be a hitch.
        for (int i = shown.size() - 1; i >= 0; i--) {
            Plane p = shown.get(i);
            boolean own = tracked(p);
            if (!own && !lay) continue;
            p.settle(real);
            float to = p.picked ? 1 : 0, step = own ? dt : layStep;
            if (p.fade != to) {
                // Most come and go beyond the edges of the screen, where nobody sees it.
                p.fade = still || !own && !onScreen(p) ? to : Math.max(0, Math.min(1, p.fade + (p.picked ? step * 3 : -step * 4)));
                // In a busy sky one or another is always coming or going, so only for those that matter is the map drawn as often as it can be.
                if (p.fade > 0 && p.fade < 1) if (own) fast = true; else stirring = true;
            }
            if (p.fade <= 0 && !p.picked) { p.listed = false; shown.remove(i); }
        }

        if (chip) c = ground.begin(w, h, unit);
        else {
            c.save();
            c.scale(unit, unit);
            // A turn too small to see keeps Android from rounding each picture to whole pixels by itself.
            c.save();
            c.rotate(0.01f, w / 2, h / 2);
        }
        fast |= drawMap(c, now);
        covered.set(taken);
        covered.add(crowd.taken, crowd.offX(), crowd.offY());
        taken.clear();
        moving = fast;
        taken.addAll(hud);
        colorHighlights(dt);
        fast |= tinting;
        if (prefs.hasHome) { if (round() > 0) drawCountries(c); else drawNames(c); drawAirports(c); }
        drawHome(c);
        roads.draw(c);   // Below all that moves.
        subway.draw(c);  // Below the long-distance trains.
        railway.draw(c);
        subway.names(c);
        harbor.draw(c);
        easing |= harbor.gliding();
        drawTrack(c);
        sortPlanes(lay);
        if (!crowd.canWait(fast) && !crowd.starts(fast)) {  // At rest all is drawn in one go: a second view would have the screen put together twice.
            all.clear();
            all.addAll(others);
            all.addAll(own);
            Collections.sort(all, LOW);
            spinOthers = spin;
            drawPlanes(c, now, real, all, true);
            if (prefs.hasHome) drawCodes(c);
            crowd.rest();
        } else {
            if (lay) spinOthers = (spinOthers + 0.3f) % 1;
            if (chip) { if (lay) crowd.lay(now); crowd.build(now); crowd.place(); }  // Here they can go below those that matter.
            drawPlanes(c, now, real, own, true);
            if (!chip) if (lay) crowd.lay(now); else crowd.place();
        }
        drawSanta(c);
        space.draw(c);
        if (!chip) c.restore();
        shadeEdge(c);
        if (chip && boarded()) {
            int painted = overlay.painted;  // Before the parts are read.
            Ground.parts(c, overlay.parts);
            if (scene.ready(painted)) post(scene::come);
        }
        if (chip) ground.end(fast); else c.restore();
        if (chip && overlay != null && bare != bare()) { bare = !bare; getParent().requestTransparentRegion(this); }
        if (!chip && overlay != null) { overlay = null; glass.simple = false; layers(); panels.invalidate(); panes.invalidate(); getParent().requestTransparentRegion(this); }
        if (!chip && Ground.Pace.TELLING && pace.at(fast)) pace.tell("");
        final long at = now;
        boolean fresh = glass.refresh(w, h, cx, cy, zoom, still, small -> { drawMap(small, at); if (prefs.hasHome) drawTrack(small); });
        if (fresh && onGlass != null) onGlass.run();
        long leaving = messageAt + stay() - 400 - now;  // When the message starts to slide away.
        if (messageTitle == null || leaving < -400) leaving = 60000;
        long since = now - panelsAt;
        if (fresh) panes.invalidate();
        // While the map moves, the number of aircraft and the scale change all the time, and nobody reads them.
        if (tinting || since > (fast ? 600 : 200) && zoom != panelsZoom || since > 5000 || since > (fast ? 1200 : 500) && panelsFor != showing(now, real)) panels.invalidate();

        // Aircraft creep along between reports, so a slow redraw is smooth enough and keeps the frame cool.
        // Only ever one redraw is waiting. Something loading causes one of its own, and each used to start another round beside the first.
        removeCallbacks(redraw);
        awaited = false;
        if (still) postDelayed(redraw, time.ranOut ? SOON_MS : 4000);
        else if (fast && chip) invalidate();  // By way of Android it would be a beat later, and every other picture late.
        else if (fast || time.ranOut) postInvalidateOnAnimation(); else postDelayed(redraw, inStep(Math.max(16, Math.min(leaving > 0 ? leaving + 10 : 80, rest()))));
    }

    private static final int SOON_MS = 500;
    private boolean awaited;     // Something new is waiting to be drawn, while settings are open.
    private long busyUntil;
    private final Runnable redraw = this::redraw;

    /** Beside a chosen aircraft's ring and lights the map is redrawn in step with them, or the screen would be put together twice as often. */
    private long inStep(long wait) {
        if (wait < Lights.STEP_MS || tracker.shown() == null && tracker.followed == null && tracker.guest.isEmpty()) return wait;
        long now = SystemClock.uptimeMillis(), next = Lights.wait(now, now + Math.max(1, wait - Lights.STEP_MS + 1));
        return next < 16 ? next + Lights.STEP_MS : next;
    }

    private void redraw() {
        long left = busyUntil - SystemClock.uptimeMillis();
        if (still && left > 0) postDelayed(redraw, left); else invalidate();
    }

    /**
     * Something on the map is different. Behind settings, all that comes within half a second is drawn in one go: a weak
     * frame that drew the map for every picture loaded would have no time left for the taps. From any thread.
     */
    void refresh() {
        if (!still) { postInvalidate(); return; }
        post(() -> {
            if (!still) invalidate();
            if (!still || awaited) return;
            awaited = true;
            removeCallbacks(redraw);
            postDelayed(redraw, SOON_MS);
        });
    }

    /** Settings are being used: the map behind them waits. */
    void busy() { busyUntil = SystemClock.uptimeMillis() + 800; }

    /** How far a picture that came at this time has faded in. */
    private float faded(long now, long shownAt) { return still ? 1 : Math.max(0, Math.min(1, (now - shownAt) / 300f)); }

    private static final int LIMITED_MS = 10000;  // Without news for this long after a refusal, the clock says so. One refusal alone changes nothing on the map.

    /** Stands for all that the panels show, so that they are only laid out again when some of it is different. */
    private long showing(long now, long real) {
        Plane p = tracker.shown();
        long k = System.currentTimeMillis() / 60000;
        k = k * 31 + inView + (prefs.planes ? 0 : 1 << 20);
        k = k * 31 + (tracker.feed.lastOk == 0 ? 0 : real - tracker.feed.lastOk > 45000 ? 1 : 2);
        k = k * 31 + tracker.version;
        k = k * 31 + (tracker.feed.limited && real - tracker.feed.lastOk > LIMITED_MS ? 1 : 0);
        k = k * 31 + (messageTitle == null ? 0 : messageAt + (now - messageAt > stay() - 400 ? 1 : 0));
        k = k * 31 + (now - touchedAt > 8000 ? 1 : 0) + (away() ? 2 : 0) + (prefs.miles ? 4 : 0) + (dayShown ? 8 : 0) + (nightShown ? 16 : 0) + (tracker.wideView ? 32 : 0) + (tracker.onTour() ? 64 : 0);
        k = k * 31 + (prefs.weather ? weather.credit().hashCode() : 0) + (prefs.clouds ? 7 * clouds.credit().hashCode() : 0);
        k = k * 31 + Math.round(centerLat() * 2);
        k = k * 31 + (tracker.open == null ? 0 : tracker.open.hashCode() + tracker.reports.version);
        Santa s = santa();
        k = k * 31 + (s == null ? 0 : s.next(santaTime()).at + (tracker.santa ? now / 1000 : 0));  // The presents count up.
        k = k * 31 + space.showing();
        k = k * 31 + harbor.showing();
        k = k * 31 + railway.showing();
        k = k * 31 + subway.showing();
        k = k * 31 + roads.credit().length();
        k = k * 31 + (log == null ? 0 : STOPS.equals(log) ? 1 + tracker.recall.version * 7 + older + tracker.guest.hashCode() : log.hashCode() + logOf + tracker.log.version);
        for (Tracker.Watch t : tracker.watches) k = k * 31 + (t.carried ? 5 : t.live() ? t.plane.airborne() ? 2 : tracker.taxiing(t.plane) ? 3 : 1 : 0) + (t.plane != null && t.plane == tracker.followed ? 4 : 0) + prefs.called(t.tail).hashCode() + Math.round(t.due / 300) * 7 + (t.trip == null ? 0 : t.trip.from);
        for (Board b : tracker.boards) k = k * 31 + b.airport.code.hashCode();
        if (p == null) return k;
        double km = Geo.km(prefs.homeLat, prefs.homeLon, p.showLat, p.showLon);
        k = k * 31 + p.hex.hashCode() + p.fixAt + (tracker.taxiing(p) ? 1 : tracker.estimated(p) ? 2 : 0);
        if (p.landing != null) k = k * 31 + (p.down() ? 1 : 0) + (p.rolls() ? 2 : 0) + Math.round(p.ktNow() / 4) * 4 + (Float.isNaN(p.altFt) ? 0 : hundreds(p)) * 31;  // It comes down and slows without a new report.
        k = k * 31 + p.callsign.hashCode() + p.type.hashCode() * 3 + p.desc.hashCode() * 5 + p.owner.hashCode() * 7 + p.reg.hashCode() * 11;
        k = k * 31 + (p == tracker.followed ? 1 : 0) + Math.round(km < 17 ? km * 7 : km) * 2;
        k = k * 31 + (tracker.airlines.containsKey(p.callsign) ? 1 : 0) + (prefs.watches(p.reg) ? 2 : 0);
        Route r = tracker.route(p);
        k = k * 31 + (r == null ? 0 : r.showing());
        if (!tinting) k = k * 31 + tint;
        return k * 31 + System.identityHashCode(tracker.path(p)) + tracker.goArounds(p).size() * 7;
    }

    boolean dim;             // The screen is very dim, in the night hours.
    boolean drowsy;  // Then, with nobody there and nothing followed: everything goes slower.
    private static final long DROWSY_MS = 5 * 60000, DROWSY_REST_MS = 1000;

    private boolean drowsy(long now) {
        return dim && !still && !fingers && now - touchedAt > DROWSY_MS && tracker.followed == null && tracker.selected == null && (tracker.open == null && tracker.guest.isEmpty() || tracker.resting()) && !tracker.santa && log == null;
    }

    private boolean easing;   // A country's name is fading, or an aircraft turning that somebody follows, watches or has opened.
    private boolean stirring; // Likewise any other name or aircraft.
    private double quickest, quickOther;  // Of those aircraft, and of all others on the screen, in pixels a millisecond.
    private int many;         // How many aircraft are on the screen.
    private static final int FEW = 20, CROWD_MS = 300;

    /** Whether it is one to be shown as smoothly as can be: followed, tapped or on the list. */
    private boolean tracked(Plane p) {
        if (p == tracker.followed || p == tracker.shown()) return true;
        for (Tracker.Watch t : tracker.watches) if (t.plane == p) return true;
        return false;
    }

    private boolean onScreen(Plane p) { return put(p) && px > -60 && px < w + 60 && py > -60 && py < h + 60; }

    /**
     * How long the map can stay as it is. Drawing it all again for a tenth of a pixel is most of what a resting frame
     * did, so it waits until something has moved about a third of one. The more aircraft there are, the longer one drawing takes and
     * the more often one of them asks for the next. So in a crowd, those that nobody follows, watches or has opened wait a little longer.
     */
    private long rest() {
        if (easing || !prefs.hasHome) return 80;
        double most = drowsy ? DROWSY_REST_MS : tracker.santa ? 200 : 300, busy = Math.max(80, Math.min(CROWD_MS, 80 + 3 * (many - FEW)));
        double others = stirring ? busy : Math.max(busy, 0.35 / Math.max(1e-6, quickOther));
        return (long) Math.max(80, Math.min(Math.min(most, others), 0.35 / Math.max(1e-6, Math.max(quickest, space.quick))));
    }

    private void drawPanels(Canvas c) {
        panelsAt = SystemClock.uptimeMillis();
        panelsFor = showing(panelsAt, SystemClock.elapsedRealtime());
        panelsZoom = zoom;
        c.save();
        c.scale(unit, unit);
        List<RectF> aircraft = new ArrayList<>(taken);  // The map's own list, put back below.
        buttons.clear();
        paneAt.clear();
        paneRound.clear();
        taken.clear();
        layoutHud(c, false);
        hud.clear();
        hud.addAll(taken);
        scene.wanted = false;
        layoutHud(c, true);
        if (!scene.wanted) scene.rest();
        boolean sliding = drawMessage(c, panelsAt);
        taken.clear();
        taken.addAll(aircraft);
        c.restore();
        panes.invalidate();
        slid = sliding;
        if (sliding) panels.postInvalidateOnAnimation();
    }

    private void drawPanes(Canvas c) {
        c.save();
        c.scale(unit, unit);
        for (int i = 0; i < paneAt.size(); i++) glass.panel(c, paneAt.get(i), paneRound.get(i), 0, 0, 1);
        c.restore();
    }

    private void layers() {  // Kept as finished pictures: glass and words are slow to draw.
        panels.setLayerType(LAYER_TYPE_HARDWARE, null);
        panes.setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    // With the chip the panels are pictures on the map: see Overlay. Android's window is empty then, and the map is all it has to show.
    private Overlay overlay;
    private boolean boardCalled, bare, slid;  // slid: a message is on its way in or out.
    private long boardAt;
    private final Runnable paintBoard = this::paintBoard;
    private static final int BOARD_MS = 40;

    boolean boarded() { return overlay != null && chip(); }

    private void callBoard() {
        if (boardCalled) return;
        boardCalled = true;
        postDelayed(paintBoard, Math.max(0, boardAt + BOARD_MS - SystemClock.uptimeMillis()));
    }

    private void paintBoard() {
        boardCalled = false;
        if (!boarded() || w == 0 || getVisibility() != VISIBLE) return;
        boardAt = SystemClock.uptimeMillis();
        boolean only = slid;  // It was so already: nothing else needs to be painted again until it has arrived.
        // The words first, as they say where the glass goes. It is painted below them.
        android.graphics.Picture words = new android.graphics.Picture(), both = new android.graphics.Picture();
        drawPanels(words.beginRecording(getWidth(), getHeight()));
        words.endRecording();
        Canvas c = both.beginRecording(getWidth(), getHeight());
        drawPanes(c);
        c.drawPicture(words);
        both.endRecording();
        scene.on(overlay.show(both, getWidth(), getHeight(), only && slid && messageTitle != null ? (int) Math.ceil((messageBottom + 24) * unit) : 0));
    }

    /** Whether nothing at all is on Android's window, so that it can be left out. */
    boolean bare() {
        if (!boarded() || overlay.parts.length == 0 || getVisibility() != VISIBLE || crowd.getVisibility() == VISIBLE || scene.getVisibility() == VISIBLE) return false;
        for (Ring ring : rings) if (ring.getVisibility() == VISIBLE) return false;
        return true;
    }

    /** Glass for the panels, drawn in their own view below the words. */
    private void pane(RectF r, float radius) { paneAt.add(new RectF(r)); paneRound.add(radius); }

    int tint() { return tint; }

    private static final int UNTOUCHED_MS = 2 * 60000;

    /** Every minute: after a while without a touch, only the pictures on the screen are kept. */
    void letGo() {
        if (fingers || SystemClock.uptimeMillis() - touchedAt < UNTOUCHED_MS) return;
        tiles.rest();
        if (ground != null) ground.rest();
    }

    /** Android is short of memory: what isn't on the screen can be made again. */
    void trim() {
        harbor.art.trim();
        railway.art.trim();
        air.trim();
        words.trimToSize(1024);
        shapes.trim();
        lights.trim();
        if (round() == 0) stars = null;
    }

    /**
     * While settings are open: r runs when the glass changes, and the map holds still as one finished picture. A weak
     * frame has no time to redraw it for every key typed.
     */
    void onGlass(Runnable r) {
        onGlass = r;
        if (still && r == null && moved) touchedAt = SystemClock.uptimeMillis();  // Settings and the search were in front meanwhile: the map waits as if just touched.
        still = r != null;
        awaited = false;
        setLayerType(still ? LAYER_TYPE_HARDWARE : LAYER_TYPE_NONE, null);
        invalidate();
        panels.invalidate();
    }

    /** The same color, lightened if it is too dark to read on glass: blue and violet are. */
    private static int readable(int color) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        float light = 0.3f * r + 0.59f * g + 0.11f * b, k = Math.max(0, Math.min(1, (165 - light) / (255 - light)));
        return Color.rgb(Math.round(r + (255 - r) * k), Math.round(g + (255 - g) * k), Math.round(b + (255 - b) * k));
    }

    private static boolean near(int a, int b) { return Math.abs((a & 255) - (b & 255)) <= 16; }

    private void colorHighlights(float dt) {
        Plane p = tracker.shown();
        int to = p == null || p.down() || Float.isNaN(p.altFt) ? 0xffffffff : readable(Plane.altitudeColor(p.altFt));
        // A climb changes it a little with every report: not worth drawing everything at full speed for a while each time.
        if (near(to >> 16, tint >> 16) && near(to >> 8, tint >> 8) && near(to, tint)) tint = to;
        tinting = to != tint;
        if (!tinting) return;
        float k = Math.min(1, dt * 5);
        int next = 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = tint >> shift & 255, b = to >> shift & 255, step = Math.round((b - a) * k);
            if (step == 0) step = Integer.signum(b - a);
            next |= a + step << shift;
        }
        tint = next;
    }

    private void look(long now) {
        if (now - lookedAt < 500 || (!prefs.hasHome && tracker.followed == null && !moved)) return;
        lookedAt = now;
        double lat = centerLat(), lon = centerLon();
        double radius = Math.hypot(w, h) / 2 * Geo.kmPerPx(lat, zoom) / 1.852 * 1.1;
        tracker.feed.look(lat, lon, radius);
        // Behind a followed aircraft in cruise one request does, and most of them only ask about what is close to it. Zoomed out further by hand it is a wide view.
        tracker.feed.lean = radius > 250 && cruising && tracker.followed != null && zoom > cruiseZoom(tracker.followed) - 0.06f;
        tracker.wideView = radius > 250 && !tracker.feed.lean;
        tracker.view(round() > 0, cx, cy, w / 2 / scale(), h / 2 / scale());
        // Behind Santa or a rocket the view is wide for a day, and nobody looks for aircraft in it: they aren't asked for until the screen is touched.
        boolean wide = tracker.wideView && !((tracker.santa || !tracker.guest.isEmpty()) && now - touchedAt > HOME_AFTER_MS);
        tracker.feed.wide(wide, wide ? circles(lat, lon) : Collections.<double[]>emptyList());
    }

    /**
     * Circles of 250 nautical miles that cover the view, nearest the middle first. They sit on a fixed honeycomb over
     * the world, so moving the map a little asks for few new ones. From the globe there would be hundreds: there the
     * worldwide picture does the work, and circles only stand in around the middle when it can't be had.
     */
    private List<double[]> circles(final double lat, final double lon) {
        List<double[]> out = new ArrayList<>();
        boolean world = tracker.feed.skyAt >= 0 && SystemClock.elapsedRealtime() - tracker.feed.skyAt < 20 * 60000;
        if (zoom < CIRCLE_ZOOM && (world || tracker.feed.skyAt < 0 && SystemClock.elapsedRealtime() - wideSince < 20000)) return out;
        double degPx = 360 / scale(), tall = Math.min(22, h / 2 * degPx * Math.cos(Math.toRadians(lat)) + 3);
        double across = Math.min(40, w / 2 * degPx + 3), row = 6.2;
        for (int j = (int) Math.floor((lat - tall) / row); j <= Math.ceil((lat + tall) / row); j++) {
            double at = j * row;
            if (Math.abs(at) > 75) continue;
            int around = (int) Math.ceil(360 / (7.2 / Math.cos(Math.toRadians(at))));  // Whole circles, so they meet at the date line.
            double col = 360.0 / around, half = (j & 1) * col / 2;
            for (int i = (int) Math.floor((lon - across - half) / col); i <= Math.ceil((lon + across - half) / col); i++) {
                double x = i * col + half;
                // Every place belongs to the circle whose middle is nearest: at most 4.2 degrees north or south of it, or half a column to the side.
                if (Math.abs(at - lat) > tall - 3 + 4.5 || Math.abs(x - lon) > across - 3 + col / 2 + 0.3) continue;
                x -= 360 * Math.floor((x + 180) / 360);
                out.add(new double[] {at, x});
            }
        }
        Collections.sort(out, (a, b) -> Double.compare(Geo.km(lat, lon, a[0], a[1]), Geo.km(lat, lon, b[0], b[1])));
        return out.size() > 24 ? new ArrayList<>(out.subList(0, 24)) : out;
    }

    // ------------------------------------------------------------ which aircraft to draw

    private final List<Plane> shown = new ArrayList<>();
    private final java.util.Map<String, Plane> fromSky = new java.util.HashMap<>();
    private int inView, chosenVersion;
    private long chosenAt, wideSince, chooseCost, knownAt;
    private double chosenX, chosenY;
    private float chosenZoom;
    private Sky chosenSky;
    private int[] grid = new int[0];
    private float[] spotX = new float[0], spotY = new float[0];
    private int spots, gridWide, gridTall;
    private float gap;

    /** Closest two aircraft may be, in pixels. Close in, everything is shown. */
    private float spacing() {
        if (zoom >= 7.6f) return 0;
        float full = 24 + 14 * Math.max(0, Math.min(1, (zoom - 3) / 2.5f));  // Tighter on the globe, where aircraft are drawn smaller.
        float gap = full * Math.min(1, (7.6f - zoom) / 0.8f);
        return gap < 5 ? 0 : gap;  // Next to nothing would take a grid of next to nothing sized squares: too many to hold.
    }

    /**
     * Picks the aircraft to draw. In a wide view there are thousands, so they are thinned to an even spread: one is
     * left out when another already stands too close. Those already on screen go first, so the choice stays put.
     */
    private final Shapes.Budget time = new Shapes.Budget();  // For pictures of aircraft and names made during this frame.
    private boolean pickMore;  // Some were left for the next round.

    // One round of it, which takes several drawings while the map moves: over all of them the map stays where it was when the round began.
    private boolean choosing;
    private Plane[] offers = new Plane[0];
    private int offered, offersBefore, offersAll, skyAt, skyAll, fill, seenSoFar;
    private double fromX, fromY, fromScale;
    private Sky round;
    private final List<Plane> chosen = new ArrayList<>();

    /** until: when it has to stop for now. */
    private void choose(long now, long real, long until) {
        Plane.every = zoom < 5 ? 400 : zoom < 7 ? 250 : 0;
        if (!tracker.wideView) wideSince = real;
        if (round() > 0) until = Long.MAX_VALUE;
        if (!choosing) {
            boolean moving = Math.abs(zoom - chosenZoom) > 0.12f || Math.hypot(cx - chosenX, cy - chosenY) * scale() > 50;
            long since = now - chosenAt;
            if (since < 1000 && !(since > Math.max(120, 7 * chooseCost) && (moving || pickMore)) && !(since > 300 && chosenVersion != tracker.version)) return;
            chosenAt = now; chosenX = cx; chosenY = cy; chosenZoom = zoom; chosenVersion = tracker.version;
            chooseCost = 0;
            beginRound(real);
        }
        long begun = SystemClock.uptimeMillis();
        if (pickOn(real, until)) endRound();
        chooseCost += SystemClock.uptimeMillis() - begun;
    }

    private void beginRound(long real) {
        choosing = true;
        gap = spacing();
        fromX = cx; fromY = cy; fromScale = scale();
        seenSoFar = 0;
        pickMore = false;
        fill = 30;
        startGrid();
        chosen.clear();
        Plane special = tracker.shown(), followed = tracker.followed;
        if (followed != null) offer(followed, real, true);
        if (special != null) offer(special, real, true);
        for (Tracker.Watch t : tracker.watches) if (t.shows()) offer(t.plane, real, false);
        // First those that are there already, so that they stay.
        offersBefore = shown.size();
        offersAll = offersBefore + tracker.planes.size();
        if (offers.length < offersAll) offers = new Plane[offersAll + 200];
        int n = 0;
        for (Plane p : shown) offers[n++] = p;
        for (Plane p : tracker.planes.values()) offers[n++] = p;
        offered = skyAt = 0;
        round = null;
    }

    /** Whether it is done with all of them. */
    private boolean pickOn(long real, long until) {
        for (; offered < offersAll; offered++) {
            if ((offered & 31) == 31 && SystemClock.uptimeMillis() >= until) return false;
            Plane p = offers[offered];
            if (offered < offersBefore) {
                if (!p.next && (p.wide ? tracker.wideView && !tracker.planes.containsKey(p.hex) : tracker.planes.get(p.hex) == p)) offer(p, real, false);
            } else if (p.next) {
                if (spot(p) && spotIn()) seenSoFar++;
            } else if (offer(p, real, false)) seenSoFar++;
        }
        if (round == null) {
            Sky sky = tracker.sky;
            boolean fresh = sky != null && real - tracker.feed.skyAt < Plane.COAST_WIDE_MS;
            if (!tracker.wideView || !fresh) { fromSky.clear(); return true; }
            if (SystemClock.uptimeMillis() >= until) return false;
            round = sky;
            skyAll = sky.count;
            if (sky != chosenSky) {
                // Aircraft already drawn move on to their new position instead of being swapped for a copy.
                chosenSky = sky;
                java.util.Map<String, Plane> old = new java.util.HashMap<>(fromSky);
                fromSky.clear();
                for (int i = 0; i < sky.count && !old.isEmpty(); i++) {
                    Plane p = old.remove(sky.hex[i]);
                    if (p != null) { p.update(sky.plane(i)); fromSky.put(p.hex, p); sky.drawn[i] = p; }
                }
                for (Plane gone : old.values()) { gone.next = false; chosen.remove(gone); }
            }
            if (real - knownAt > 3000 || sky.count > 0 && fromSky.isEmpty()) {
                knownAt = real;
                for (int i = 0; i < sky.count; i++) sky.known[i] = tracker.planes.containsKey(sky.hex[i]);
            }
            sky.move(500, real);
        }
        Sky sky = round;
        for (; skyAt < skyAll; skyAt++) {
            int i = skyAt;
            if ((i & 63) == 63 && SystemClock.uptimeMillis() >= until) return false;
            if (sky.known[i] || !spot(sky.ballX[i], sky.ballY[i], sky.ballZ[i], sky.mapX[i], sky.mapY[i]) || !spotIn()) continue;
            seenSoFar++;
            Plane p = sky.drawn[i];
            if (p != null && p.next) continue;
            if (!room(spotAtX, spotAtY) || tracker.planes.containsKey(sky.hex[i])) continue;
            if (p == null) {
                if (fill-- <= 0) { pickMore = true; continue; }
                p = sky.plane(i);
                p.update(p);
                fromSky.put(p.hex, p);
                sky.drawn[i] = p;
            }
            p.settle(real);
            pick(p);
        }
        return true;
    }

    private void endRound() {
        choosing = false;
        inView = seenSoFar;
        for (Plane p : shown) p.picked = p.next;
        for (Plane p : chosen) {
            p.picked = true;
            p.next = false;
            if (!p.listed) { p.fade = 0; p.listed = true; shown.add(p); }
        }
        chosen.clear();
        java.util.Arrays.fill(offers, 0, offersAll, null);
        if (round != null && fromSky.size() > 1500) {
            for (java.util.Iterator<Plane> it = fromSky.values().iterator(); it.hasNext(); ) if (!it.next().picked) it.remove();
            for (int i = 0; i < round.count; i++) if (round.drawn[i] != null && !round.drawn[i].picked) round.drawn[i] = null;
        }
        round = null;
    }

    private float spotAtX, spotAtY;

    /** Where it is on the map as it was when this round began. */
    private boolean spot(float bx, float by, float bz, double x, double y) {
        if (round() > 0) {
            if (!put(bx, by, bz, x, y)) return false;
            spotAtX = px; spotAtY = py;
            return true;
        }
        double d = x - fromX;
        if (d > 0.5) d -= 1; else if (d < -0.5) d += 1;
        spotAtX = (float) (d * fromScale + w / 2);
        spotAtY = (float) ((y - fromY) * fromScale + h / 2);
        return true;
    }
    private boolean spot(Plane p) { if (round() > 0) p.ball(); return spot(p.ballX, p.ballY, p.ballZ, p.mapX(), p.mapY()); }
    private boolean spotIn() { return spotAtX > 0 && spotAtX < w && spotAtY > 0 && spotAtY < h; }

    private final List<RectF> nameSpots = new ArrayList<>();  // Country names on the globe: aircraft keep clear of them.

    private boolean seen;  // Whether the last one offered was in view at all.

    private boolean offer(Plane p, long real, boolean always) {
        seen = false;
        if (p.next) return false;
        p.settle(real);
        if (p.ground && zoom < 10.5f && !always) return false;  // Parked aircraft only clutter a wide view.
        if (!spot(p)) return false;
        float x = spotAtX, y = spotAtY;
        if ( x < -110 || x > w + 110 || y < -110 || y > h + 110) return false;
        seen = x > 0 && x < w && y > 0 && y < h;
        if (room(x, y) || always) pick(p);
        return seen;
    }

    private void pick(Plane p) {
        p.next = true;
        chosen.add(p);
    }

    private void startGrid() {
        spots = 0;
        if (gap <= 0) return;
        gridWide = (int) ((w + 240) / gap) + 1;
        gridTall = (int) ((h + 240) / gap) + 1;
        int cells = gridWide * gridTall * 4;  // Up to four fit in a square with sides of one gap.
        if (grid.length < cells) grid = new int[cells];
        java.util.Arrays.fill(grid, 0, cells, -1);
    }

    /** Whether one in this square of the grid is within the gap. */
    private boolean near(int i, int j, float x, float y) {
        for (int k = 0, at = (j * gridWide + i) * 4; k < 4 && grid[at + k] >= 0; k++) {
            float dx = spotX[grid[at + k]] - x, dy = spotY[grid[at + k]] - y;
            if (dx * dx + dy * dy < gap * gap) return true;
        }
        return false;
    }

    /** Claims a place on the screen, unless another aircraft is within the gap. */
    private boolean room(float x, float y) {
        if (gap <= 0) return true;
        int gx = Math.max(0, Math.min(gridWide - 1, (int) ((x + 120) / gap))), gy = Math.max(0, Math.min(gridTall - 1, (int) ((y + 120) / gap)));
        if (near(gx, gy, x, y)) return false;  // Of thousands, most find their place taken right there.
        if (round() > 0) for (RectF n : nameSpots) if (n.contains(x, y)) return false;
        for (int j = Math.max(0, gy - 1); j <= Math.min(gridTall - 1, gy + 1); j++) for (int i = Math.max(0, gx - 1); i <= Math.min(gridWide - 1, gx + 1); i++) {
            if ((i != gx || j != gy) && near(i, j, x, y)) return false;
        }
        if (spots == spotX.length) { spotX = java.util.Arrays.copyOf(spotX, spots * 2 + 256); spotY = java.util.Arrays.copyOf(spotY, spots * 2 + 256); }
        spotX[spots] = x; spotY[spots] = y;
        for (int k = 0, at = (gy * gridWide + gx) * 4; k < 4; k++) if (grid[at + k] < 0) { grid[at + k] = spots; break; }
        spots++;
        return true;
    }

    private boolean drawMap(Canvas c, long now) {
        float k = round();
        if (k == 0 && zoom >= PHOTO_ZOOM) {
            c.drawColor(0xff0a1420);
            if (!covered()) world.draw(c, cx, cy, scale(), 0, 0, w, h, zoom < 6, zooming, sun);
            world.rest();
            return drawTiles(c, now, 1) | drawWeather(c, now, 1);
        }
        if (k > 0) drawSky(c, k); else c.drawColor(SPACE);
        world.draw(c, cx, cy, scale(), (float) radius(), k, w, h, true, zooming, sun);
        if (k > 0) {
            dayShown = true;
            nightShown = sun.on;
            sharpTiles.clear();
            tiles.want(Collections.<Long>emptyList(), Collections.<Long>emptyList());
            boolean fading = drawWeather(c, now, 1);
            drawAir(c, k);
            return fading;
        }
        float strength = (zoom - FLAT_ZOOM) / (PHOTO_ZOOM - FLAT_ZOOM);
        return drawTiles(c, now, strength) | drawWeather(c, now, strength);
    }

    /** Whether every photo in view is there and fully faded in, so nothing is needed underneath. */
    private boolean covered() {
        int z = Math.max(Tiles.MIN_Z, Math.min(Tiles.MAX_Z, Math.round(zoom))), n = 1 << z;
        double left = cx - w / 2 / scale(), top = cy - h / 2 / scale();
        long now = SystemClock.uptimeMillis();
        for (int y = Math.max(0, (int) Math.floor(top * n)); y <= Math.min(n - 1, (int) Math.floor((top + h / scale()) * n)); y++) {
            for (int x = (int) Math.floor(left * n); x <= (int) Math.floor((left + w / scale()) * n); x++) {
                int wx = ((x % n) + n) % n;
                sun.shade(n, wx, y, 1);
                Tiles.Tile t = sun.least < 1 && sun.most > 0 ? tiles.peek(Tiles.dusk(z, wx, y)) : tiles.peek(z, wx, y, sun.most > 0);
                if (t == null || t.shownAt == 0 || faded(now, t.shownAt) < 1) return false;
            }
        }
        return true;
    }

    private static final int SPACE = 0xff04070d;
    private Bitmap stars;
    private final Sun sun = new Sun();
    private boolean dayShown = true, nightShown;  // Which pictures the map is made of just now, for the credits.
    volatile boolean still;

    /** The stars, drawn once. */
    private void drawSky(Canvas c, float k) {
        if (stars == null) {
            java.util.Random random = new java.util.Random(7);
            stars = Bitmap.createBitmap((int) Math.ceil(w * unit), (int) Math.ceil(h * unit), Bitmap.Config.RGB_565);
            Canvas into = new Canvas(stars);
            into.drawColor(SPACE);
            into.scale(unit, unit);
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 220; i++) {
                float x = random.nextFloat() * 1360, y = random.nextFloat() * 1360;
                paint.setColor(0xffdce8ff);
                paint.setAlpha(40 + i * 74 % 130);
                into.drawCircle(x, y, i % 7 == 0 ? 1.3f : 0.8f, paint);
            }
        }
        if (k < 1) { c.drawColor(SPACE); image.setAlpha((int) (k * 255)); }
        rect.set(0, 0, w, h);
        c.drawBitmap(stars, null, rect, image);
        image.setAlpha(255);
    }

    /** Darkens the globe towards its edge, for roundness, and puts the air around it. */
    private void drawAir(Canvas c, float k) {
        float a = Math.max(0, (k - 0.6f) / 0.4f), r = (float) radius();
        if (a == 0) return;
        world.drawAir(c, cx, cy, r, w, h, a, sun);
    }

    /** Country names on the globe. They ease in and out as it turns. */
    private void drawCountries(Canvas c) {
        List<RectF> used = new ArrayList<>();
        text.setTypeface(regular);
        text.setTextSize(14);
        text.setLetterSpacing(0.16f);
        text.setTextAlign(Paint.Align.CENTER);
        nameSpots.clear();
        int top = zoom < 2.6f ? 2 : zoom < 3.1f ? 3 : 4;
        for (World.Country n : world.countries) {
            float x = sx(n.x, n.y), y = sy(n.x, n.y);
            boolean show = x != GONE && n.rank <= top && x > -200 && x < w + 200 && y > -50 && y < h + 50 && Math.hypot(x - w / 2, y - h / 2) < Math.max(radius() * 0.86, w * (1 - round()));
            if (show) {
                if (n.half == 0) { text.setTypeface(regular); text.setTextSize(14); text.setLetterSpacing(0.16f); }
                if (n.half == 0) n.half = text.measureText(n.name) / 2 + 8;
                float half = n.half;
                RectF r = new RectF(x - half, y - 13, x + half, y + 13);
                for (RectF u : used) if (RectF.intersects(u, r)) { show = false; break; }
                if (show) used.add(r);
                for (RectF u : hud) if (show && RectF.intersects(u, r)) show = false;
                if (show) nameSpots.add(r);
            }
            n.shown = x == GONE ? 0 : Math.max(0, Math.min(1, n.shown + (show ? 0.1f : -0.2f) * (still ? 10 : 1)));
            easing |= n.shown > 0 && n.shown < 1;
            if (n.shown <= 0) continue;
            word(c, n.word, n.name, x, y + 5, 14, regular, 0xc8ffffff, 0.16f, n.shown, true);
        }
        text.setLetterSpacing(0);
        text.setTextAlign(Paint.Align.LEFT);
    }

    // The aerial photos on the screen: which, and how far each has faded in.
    private final List<long[]> sharpWant = new ArrayList<>();
    private final List<Tiles.Tile> sharpTiles = new ArrayList<>();
    private float[] sharpShown = new float[0];
    private int sharpZ, sharpX, sharpY, sharpWide, sharpCount;

    /** Looks up the aerial photos for this view. A level begins when its photos are nearly as fine as the screen, so that there are never many. */
    private boolean sharpen(long now) {
        sharpWant.clear();
        sharpTiles.clear();
        sharpCount = 0;
        sharpZ = Math.min(Tiles.SHARP_Z, (int) Math.floor(zoom + 0.25f));
        if (sharpZ <= Tiles.MAX_Z) return false;
        int n = 1 << sharpZ;
        double left = cx - w / 2 / scale(), top = cy - h / 2 / scale(), mx = cx * n - 0.5, my = cy * n - 0.5;
        sharpX = (int) Math.floor(left * n);
        sharpY = Math.max(0, (int) Math.floor(top * n));
        int x1 = (int) Math.floor((left + w / scale()) * n), y1 = Math.min(n - 1, (int) Math.floor((top + h / scale()) * n));
        sharpWide = x1 - sharpX + 1;
        int all = sharpWide * Math.max(0, y1 - sharpY + 1);
        if (sharpShown.length < all) sharpShown = new float[all];
        boolean fading = false;
        for (int y = sharpY; y <= y1; y++) for (int x = sharpX; x <= x1; x++) {
            int wx = ((x % n) + n) % n;
            Tiles.Tile t = null;
            if (tiles.aerial(sharpZ, wx, y)) {
                sun.shade(n, wx, y, 1);
                boolean both = sun.least < 1 && sun.most > 0;
                long key = both ? Tiles.dusk(sharpZ, wx, y) : Tiles.key(sharpZ, wx, y, sun.most > 0);
                t = tiles.peek(key);
                if (!zooming && (both ? tiles.due(t, sun.shades) : tiles.due(t))) sharpWant.add(new long[] {key, (long) (Math.hypot(x - mx, y - my) * 1000)});
                sharpCount++;
            }
            float shown = t == null || !admit(t, now) ? 0 : faded(now, t.shownAt);
            fading |= t != null && shown < 1;
            sharpShown[sharpTiles.size()] = shown;
            sharpTiles.add(t);
        }
        return fading;
    }

    /** Whether aerial photos cover all that can be seen of this piece of the map. */
    private boolean hidden(int x, int y, int z) {
        if (sharpTiles.isEmpty()) return false;
        int up = sharpZ - z, y1 = sharpY + sharpTiles.size() / sharpWide - 1;
        for (int j = Math.max(sharpY, y << up); j <= Math.min(y1, (y + 1 << up) - 1); j++) {
            for (int i = Math.max(sharpX, x << up); i <= Math.min(sharpX + sharpWide - 1, (x + 1 << up) - 1); i++) {
                if (sharpShown[(j - sharpY) * sharpWide + i - sharpX] < 1) return false;
            }
        }
        return true;
    }

    private void drawSharp(Canvas c) {
        double size = scale() / (1 << sharpZ), left = cx * scale() - w / 2, top = cy * scale() - h / 2;
        for (int k = 0; k < sharpTiles.size(); k++) {
            Tiles.Tile t = sharpTiles.get(k);
            if (t == null || t.shownAt == 0) continue;
            int x = sharpX + k % sharpWide, y = sharpY + k / sharpWide;
            rect.set((float) (x * size - left), (float) (y * size - top), (float) ((x + 1) * size - left) + 0.6f, (float) ((y + 1) * size - top) + 0.6f);
            image.setAlpha((int) (sharpShown[k] * 255));
            c.drawBitmap(t.bitmap, null, rect, image);
        }
        image.setAlpha(255);
    }

    private long admittedAt;

    /**
     * Whether a picture may be on the map yet. The first time, Android sends it to the graphics chip, a megabyte, and the
     * drawing waits for that. So only one is new at each drawing, however many have come in.
     */
    private boolean admit(Tiles.Tile t, long now) {
        if (chip() && !still && !ground.ready(t.bitmap)) { t.shownAt = 0; return false; }
        if (t.shownAt != 0) return true;
        if (!still && admittedAt == now) return false;
        admittedAt = t.shownAt = now;
        return true;
    }

    private static final int AHEAD_WAIT_MS = 15000;
    private Tour.Stop aheadOf;
    private final List<Long> aheadKeys = new ArrayList<>();  // The pictures of where the tour goes next that are still to come.
    private long aheadAt;

    /** Once everything here is loaded, the pictures of the tour's next stop come, one by one. One that doesn't come is left out: it isn't asked for over and over. */
    private void loadAhead(List<Long> keys, long now) {
        Tour.Stop s = tracker.ahead();
        if (s != aheadOf) {
            aheadOf = s;
            aheadKeys.clear();
            aheadAt = now;
            if (s != null) placesOf(s);
        }
        if (!keys.isEmpty()) { aheadAt = now; return; }
        while (!aheadKeys.isEmpty()) {
            if (tiles.due(tiles.peek(aheadKeys.get(0))) && now - aheadAt < AHEAD_WAIT_MS) { keys.add(aheadKeys.get(0)); return; }
            aheadKeys.remove(0);
            aheadAt = now;
        }
    }

    /** What the screen will show there. */
    private void placesOf(Tour.Stop s) {
        double x, y, at;
        boolean wide = w > h;
        if (s.plane != null) {
            Plane p = s.plane;
            at = followZoom(p);
            // Where it will be by then, if it flies on like this.
            double km = p.speedKt * 1.852 * (tracker.untilNext() + p.age(SystemClock.elapsedRealtime())) / 3600000, way = Math.toRadians(p.trackDeg);
            if (!(km > 0) || Double.isNaN(way)) km = way = 0;
            double lat = p.lat + km * Math.cos(way) / 111.2, lon = p.lon + km * Math.sin(way) / 111.2 / Math.max(0.1, Math.cos(Math.toRadians(p.lat))), scale = Geo.TILE * Math.pow(2, at);
            x = Geo.x(lon) - (wide ? 90 : 0) / scale;
            y = Geo.y(lat) + (wide ? 10 : 90) / scale;
        } else {
            double[] to = s.train != null ? railway.aim(s.train) : harbor.aim(s.ship.id());
            if (to == null) return;
            x = to[0]; y = to[1]; at = to[2];
        }
        int z = Math.max(Tiles.MIN_Z, Math.min(Tiles.MAX_Z, (int) Math.round(at))), up = Math.max(Tiles.MIN_Z, z - 3), few = 1 << up;
        // First the wider one: what is missing is shown from that.
        aheadKeys.add(Tiles.key(up, Math.min(few - 1, (int) ((x - Math.floor(x)) * few)), Math.max(0, Math.min(few - 1, (int) (y * few))), sun.dark(x - Math.floor(x), y) > 0.5f));
        screen(aheadKeys, x, y, at, z);
    }

    /** All pictures of level z that the screen shows with its middle there, the nearest first. */
    private void screen(List<Long> keys, double x, double y, double at, int z) {
        int n = 1 << z;
        double size = Geo.TILE * Math.pow(2, at) / n, mx = x * n, my = y * n, halfX = w / 2 / size, halfY = h / 2 / size;
        List<long[]> all = new ArrayList<>();
        for (int j = Math.max(0, (int) Math.floor(my - halfY)); j <= Math.min(n - 1, (int) Math.floor(my + halfY)); j++) for (int i = (int) Math.floor(mx - halfX); i <= (int) Math.floor(mx + halfX); i++) {
            int wx = ((i % n) + n) % n;
            sun.shade(n, wx, j, 1);
            long key = sun.least < 1 && sun.most > 0 ? Tiles.dusk(z, wx, j) : Tiles.key(z, wx, j, sun.least + sun.most >= 1);
            all.add(new long[] {key, (long) (Math.hypot(i + 0.5 - mx, j + 0.5 - my) * 1000)});
        }
        Collections.sort(all, (a, b) -> Long.compare(a[1], b[1]));
        for (long[] k : all) keys.add(k[0]);
    }

    private static final double SOON_S = 120, SOON_TILES = 1.4, SOON_ZOOM = 0.3;
    private final List<Long> soonKeys = new ArrayList<>();
    private long soonAt;

    /**
     * What the map will need in a moment while it stays with something that moves: the pictures on the side it goes to, and those of the next level
     * while an aircraft climbs or comes down. They would be asked for a little later anyway.
     */
    private List<Long> soon(int z, long now) {
        List<Long> out = new ArrayList<>();
        if (!steady || !tiles.roomy()) { soonKeys.clear(); soonAt = 0; return out; }
        if (now - soonAt > 500) {
            soonAt = now;
            soonKeys.clear();
            double by = Math.hypot(goesX, goesY), far = Math.min(by * SOON_S, SOON_TILES * Geo.TILE / scale());
            if (far * scale() > 8) {
                double x = cx + goesX / by * far, y = cy + goesY / by * far;
                screen(soonKeys, x, y, zoom, z);
                if (sharpZ > Tiles.MAX_Z) {
                    List<Long> close = new ArrayList<>();
                    screen(close, x, y, zoom, sharpZ);
                    for (long key : close) if (tiles.aerial(sharpZ, (int) (key >> 20 & 0xfffff), (int) (key & 0xfffff))) soonKeys.add(key);
                }
            }
            Plane f = tracker.followed;
            int next = f == null || zoomedByHand || !f.airborne() ? z : f.climbFpm < -300 ? z + 1 : f.climbFpm > 300 ? z - 1 : z;
            if (next != z && next <= Tiles.MAX_Z && next >= Tiles.MIN_Z && Math.abs(zoom - (z + next) / 2.0) < SOON_ZOOM) screen(soonKeys, cx, cy, (z + next) / 2.0, next);
        }
        for (long key : soonKeys) if (tiles.due(tiles.peek(key)) && !out.contains(key)) out.add(key);
        return out;
    }

    private boolean drawTiles(Canvas c, long now, float strength) {
        int z = Math.max(Tiles.MIN_Z, Math.min(Tiles.MAX_Z, Math.round(zoom)));
        int n = 1 << z;
        double size = scale() / n;
        double left = cx * scale() - w / 2, top = cy * scale() - h / 2;
        int x0 = (int) Math.floor(left / size), x1 = (int) Math.floor((left + w) / size);
        int y0 = Math.max(0, (int) Math.floor(top / size)), y1 = Math.min(n - 1, (int) Math.floor((top + h) / size));
        List<long[]> want = new ArrayList<>();
        Ground.solid(c, true);  // Photos, all of them.
        boolean fading = sharpen(now), day = false, night = false;
        int count = sharpCount;
        double mx = (left + w / 2) / size - 0.5, my = (top + h / 2) / size - 0.5;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int wx = ((x % n) + n) % n;
                rect.set((float) (x * size - left), (float) (y * size - top), (float) ((x + 1) * size - left) + 0.6f, (float) ((y + 1) * size - top) + 0.6f);
                sun.shade(n, wx, y, 1);
                boolean both = sun.least < 1 && sun.most > 0, dark = sun.least + sun.most >= 1;  // At dusk, the one that shows more.
                night |= sun.most > 0;
                day |= sun.least < 1;
                count++;
                long key = both ? Tiles.dusk(z, wx, y) : Tiles.key(z, wx, y, dark);
                Tiles.Tile t = tiles.peek(key);
                float shown = t == null || !admit(t, now) ? 0 : faded(now, t.shownAt);
                boolean under = hidden(x, y, z);  // The graphics chip needn't have both.
                if (shown < 1) {
                    if (strength >= 1 && !under) drawStandIn(c, z, wx, y, dark);
                    fading |= t != null;
                }
                if (t != null && t.shownAt != 0 && !under) {
                    image.setAlpha((int) (shown * strength * 255));
                    c.drawBitmap(t.bitmap, null, rect, image);
                    image.setAlpha(255);
                }
                if (both ? tiles.due(t, sun.shades) : tiles.due(t)) want.add(new long[] {key, (long) (Math.hypot(x - mx, y - my) * 1000) + (tiles.due(t) ? 0 : 100000)});
            }
        }
        Comparator<long[]> nearest = (a, b) -> Long.compare(a[1], b[1]);
        Collections.sort(want, nearest);
        List<Long> keys = new ArrayList<>();
        for (long[] k : want) keys.add(k[0]);
        Collections.sort(sharpWant, nearest);
        for (long[] k : sharpWant) keys.add(k[0]);  // Last: they only add detail.
        // A wider picture of the same place, to show while zooming out, offline, or on the very first start.
        int pz = Math.max(Tiles.MIN_Z, z - 3), pn = 1 << pz;
        int px = Math.min(pn - 1, (int) (cx * pn)), py = Math.min(pn - 1, (int) (cy * pn));
        boolean late = sun.dark(cx, cy) > 0.5f;
        if (tiles.due(tiles.peek(pz, px, py, late))) keys.add(0, Tiles.key(pz, px, py, late));
        List<Long> soon = soon(z, now);
        if (soon.isEmpty()) { int here = keys.size(); loadAhead(keys, now); while (keys.size() > here) soon.add(0, keys.remove(keys.size() - 1)); }
        drawSharp(c);
        Ground.solid(c, false);
        tiles.shown(count);
        dayShown = day;
        nightShown = night;
        tiles.want(keys, soon);
        return fading;
    }

    private static final float RAIN = 0.92f, CLOUDS = 0.78f;  // How solid they are: the map stays readable underneath.
    private static final int FOLDS = Weather.FOLDS;
    private final float[] sheetAt = new float[(FOLDS + 1) * (FOLDS + 1) * 2];
    private final int[] sheetTint = new int[(FOLDS + 1) * (FOLDS + 1)];

    /** Clouds, and rain and snow over them; under names and aircraft. */
    private boolean drawWeather(Canvas c, long now, float strength) {
        if (round() > 0) return drawLayers(c, now, strength);
        Ground.soft(c, true, cx, cy, scale());
        boolean fading = drawLayers(c, now, strength);
        Ground.soft(c, false, 0, 0, 0);
        return fading;
    }

    private boolean drawLayers(Canvas c, long now, float strength) {
        return drawLayer(c, now, clouds, prefs.clouds, strength * CLOUDS, 0.55f) | drawLayer(c, now, weather, prefs.weather, strength * RAIN, 0);
    }

    /** dim: how much darker it gets at night, when nothing shines on it. */
    private boolean drawLayer(Canvas c, long now, Weather layer, boolean on, float strength, float dim) {
        if (!on || !prefs.hasHome) { layer.off(); return false; }
        float k = round();
        layer.view(cx, cy, scale(), w, h, k > 0, zooming || rushing);
        Weather.Sheet s = k > 0 ? null : layer.sheet();
        Weather.Globe g = layer.globe();
        // The globe's also does for a wide map, until there is one that covers it.
        if (k > 0 || g != null && zoom < 5.5f && (s == null || !s.covers(cx, cy, w / scale(), h / scale(), 0))) {
            if (g == null) return false;
            if (g.shownAt == 0) g.shownAt = now;
            float shown = faded(now, g.shownAt);
            if (k == 0) world.draw(null, cx, cy, scale(), 0, 0, w, h, false, true, sun);
            world.drape(c, g.parts, cx, cy, scale(), k, w, h, strength * shown, dim);
            return shown < 1;
        }
        if (s == null) return false;
        if (s.shownAt == 0 && chip() && !still && s.bitmap != null && !ground.ready(s.bitmap)) {
            Weather.Sheet old = layer.before();
            if (old != null) drawSheet(c, old, strength, dim);
            return true;
        }
        if (s.shownAt == 0) s.shownAt = now;
        float shown = faded(now, s.shownAt);
        Weather.Sheet last = shown < 1 ? layer.before() : null;
        if (last != null) drawSheet(c, last, strength * (1 - shown), dim); else if (shown == 1) layer.forgetBefore();
        drawSheet(c, s, strength * shown, dim);
        return shown < 1;
    }

    private void drawSheet(Canvas c, Weather.Sheet s, float amount, float dim) {
        if (s.bitmap == null) return;
        double middle = s.cx + Math.round(cx - s.cx);
        for (int j = 0, n = 0; j <= FOLDS; j++) for (int i = 0; i <= FOLDS; i++, n++) {
            double x = middle + s.wide * ((double) i / FOLDS - 0.5), y = s.cy + s.tall * ((double) j / FOLDS - 0.5);
            sheetAt[2 * n] = (float) ((x - cx) * scale() + w / 2);
            sheetAt[2 * n + 1] = (float) ((y - cy) * scale() + h / 2);
            boolean border = i == 0 || j == 0 || i == FOLDS || j == FOLDS;
            sheetTint[n] = World.shade(border ? 0 : amount, dim == 0 ? 0 : dim * sun.dark(x, Math.max(0, Math.min(1, y))));
        }
        c.drawBitmapMesh(s.bitmap, FOLDS, FOLDS, sheetAt, 0, sheetTint, 0, image);
    }

    /** What there is of this place until the right picture is ready: as it was a little earlier or later in the day, or a piece of a wider one, stretched. */
    private void drawStandIn(Canvas c, int z, int x, int y, boolean dark) {
        for (int up = 0; up <= 5 && z - up >= Tiles.MIN_Z; up++) {
            Tiles.Tile t = tiles.peek(z - up, x >> up, y >> up, dark);
            if (t == null) t = tiles.peek(Tiles.dusk(z - up, x >> up, y >> up));
            if (t == null && up == 0) t = tiles.peek(z, x, y, !dark);
            if (t == null || moving && chip() && !ground.ready(t.bitmap)) continue;  // Below it is the map of the world.
            int part = Geo.TILE >> up, ox = (x & ((1 << up) - 1)) * part, oy = (y & ((1 << up) - 1)) * part;
            c.drawBitmap(t.bitmap, new android.graphics.Rect(ox, oy, ox + part, oy + part), rect, image);
            return;
        }
    }

    /** Chooses which place names fit. Only redone when the zoom or the tiles change, so names don't flicker. */
    private void placeNames() {
        int z = Math.max(Tiles.MIN_Z, Math.min(Tiles.MAX_Z, Math.round(zoom))), n = 1 << z;
        double left = cx - w / 2 / scale(), top = cy - h / 2 / scale();
        int x0 = (int) Math.floor(left * n), x1 = (int) Math.floor((left + w / scale()) * n);
        int y0 = Math.max(0, (int) Math.floor(top * n)), y1 = Math.min(n - 1, (int) Math.floor((top + h / scale()) * n));
        String key = z + "/" + Math.round(zoom * 12) + "/" + x0 + "/" + x1 + "/" + y0 + "/" + y1 + "/" + tiles.version;
        if (key.equals(placedFor)) return;
        long now = SystemClock.uptimeMillis();
        if (!still && !placed.isEmpty() && now - placedAt < 300) return;  // Each picture that comes in brings names.
        placedAt = now;
        placedFor = key;
        java.util.Map<String, Placed> before = new java.util.HashMap<>();
        for (Placed p : placed) before.put(p.name, p);
        placed.clear();
        List<Tiles.Label> all = new ArrayList<>();
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            Tiles.Tile t = tiles.peek(z, ((x % n) + n) % n, y, false);
            if (t == null) t = tiles.peek(z, ((x % n) + n) % n, y, true);  // The names are the same.
            if (t == null) t = tiles.peek(Tiles.dusk(z, ((x % n) + n) % n, y));
            if (t != null) for (Tiles.Label l : t.labels) if (wanted(l)) all.add(l);
        }
        Collections.sort(all, (a, b) -> order(a) - order(b));
        List<RectF> used = new ArrayList<>();
        for (Tiles.Label l : all) {
            Placed p = new Placed();
            p.label = l;
            p.name = shownName(l);
            boolean big = l.kind == Tiles.Label.CITY && l.rank <= 6;
            p.size = l.kind <= Tiles.Label.STATE ? 15 : big ? 20 : l.kind == Tiles.Label.CITY ? 17 : l.kind == Tiles.Label.TOWN ? 15 : 13;
            p.color = l.kind <= Tiles.Label.STATE ? 0xb3ffffff : big ? 0xf2ffffff : 0xccf0f4f8;
            p.face = big ? medium : regular;
            if (l.wide < 0) {
                text.setTypeface(p.face);
                text.setTextSize(p.size);
                text.setLetterSpacing(l.kind == Tiles.Label.COUNTRY || l.kind == Tiles.Label.STATE ? 0.18f : 0);
                l.wide = text.measureText(p.name);
            }
            float half = l.wide / 2 + 12;
            p.half = half - 12;
            float x = sx(l.x, l.y), y = sy(l.x, l.y);
            RectF r = new RectF(x - half, y - p.size, x + half, y + p.size);
            boolean free = true;
            for (RectF u : used) if (RectF.intersects(u, r)) { free = false; break; }
            if (!free) continue;
            used.add(r);
            Placed was = before.get(p.name);
            p.shown = was == null ? 0 : was.shown;  // Or those below aircraft would all flash up.
            placed.add(p);
            if (placed.size() >= 70) break;
        }
        text.setLetterSpacing(0);
    }

    private static int order(Tiles.Label l) {
        return l.kind == Tiles.Label.COUNTRY ? 1 : l.kind == Tiles.Label.CITY ? 2 + l.rank : l.kind == Tiles.Label.STATE ? 12 : l.kind * 20 + l.rank;
    }

    private boolean wanted(Tiles.Label l) {
        switch (l.kind) {
            case Tiles.Label.COUNTRY: return zoom < 6;
            case Tiles.Label.STATE: return zoom >= 4 && zoom < 7.4f;
            case Tiles.Label.CITY: return zoom >= 4 && l.rank <= zoom * 1.6f;
            case Tiles.Label.TOWN: return zoom >= 8.6f && l.rank <= zoom * 1.5f;
            case Tiles.Label.VILLAGE: return zoom >= 11;
            default: return false;  // Airports are marked from the app's own list.
        }
    }

    private static String shownName(Tiles.Label l) {
        return l.kind == Tiles.Label.COUNTRY || l.kind == Tiles.Label.STATE ? l.text.toUpperCase(Locale.US) : l.text;
    }

    private final android.util.LruCache<String, Bitmap> words = new android.util.LruCache<String, Bitmap>(4096) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024 + 1; }
    };
    private static final float WORD_EDGE = 6;

    /** Remembers the picture of one text, so that it needn't be looked up for every frame. */
    static final class Word { private Bitmap made; private String s; private int color; private float unit; }

    /**
     * Glowing text that belongs to a place on the map. Android rounds text to whole pixels but not pictures that are
     * turned, so plain text would twitch against the aircraft and photos under it. Kept as a picture it moves with them,
     * and the glow is only worked out once.
     */
    void word(Canvas c, String s, float x, float y, float size, Typeface face, int color, float spacing, float shown, boolean centered) { word(c, s, x, y, size, face, color, spacing, shown, centered, true); }

    void word(Canvas c, Word keep, String s, float x, float y, float size, Typeface face, int color, float spacing, float shown, boolean centered) {
        if (keep.made == null || keep.color != color || keep.unit != unit || !s.equals(keep.s)) {
            Bitmap b = words.get(lettered(s, size, face, color, spacing, true));
            if (b != null) {
                keep.made = b;
                keep.s = s; keep.color = color; keep.unit = unit;
            } else {
                paintWord(s, size, face, color, spacing);
                if (keep.made == null) return;  // Else what it said before stays until then.
            }
        }
        stamp(c, keep.made, x, y, size, shown, centered);
    }

    private void word(Canvas c, String s, float x, float y, float size, Typeface face, int color, float spacing, float shown, boolean centered, boolean glow) {
        Bitmap b = lettering(s, size, face, color, spacing, glow);
        if (b != null) stamp(c, b, x, y, size, shown, centered);
    }

    private String lettered(String s, float size, Typeface face, int color, float spacing, boolean glow) {
        return s + (char) ((int) size * 8 + (glow ? 4 : 0) + (face == medium ? 2 : 0) + (spacing > 0 ? 1 : 0)) + color;
    }

    final Easel painter = new Easel(this::refresh);
    private final TextPaint pen = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);  // The painter's own.

    private void paintWord(final String s, final float size, final Typeface face, final int color, final float spacing) {
        final float unit = this.unit;
        final String key = lettered(s, size, face, color, spacing, true);
        painter.ask("\n" + key, () -> new Bitmap[] {lettering(pen, unit, s, size, face, color, spacing, true)}, made -> { if (unit == this.unit) words.put(key, made[0]); });
    }

    private static Bitmap lettering(Paint text, float unit, String s, float size, Typeface face, int color, float spacing, boolean glow) {
        text.setTypeface(face);
        text.setTextSize(size);
        text.setLetterSpacing(spacing);
        text.setTextAlign(Paint.Align.LEFT);
        Bitmap b = Bitmap.createBitmap((int) Math.ceil((text.measureText(s) + 2 * WORD_EDGE) * unit), (int) Math.ceil((size * 1.5f + 2 * WORD_EDGE) * unit), Bitmap.Config.ARGB_8888);
        Canvas into = new Canvas(b);
        into.scale(unit, unit);
        if (glow) text.setShadowLayer(4, 0, 0, 0xf2000000);
        text.setColor(color);
        into.drawText(s, WORD_EDGE, WORD_EDGE + size * 1.1f, text);
        text.clearShadowLayer();
        text.setLetterSpacing(0);
        return b;
    }

    private Bitmap lettering(String s, float size, Typeface face, int color, float spacing, boolean glow) {
        String key = lettered(s, size, face, color, spacing, glow);
        Bitmap b = words.get(key);
        if (b == null) {
            if (!time.begin()) return null;
            words.put(key, b = lettering(text, unit, s, size, face, color, spacing, glow));
            time.end();
        }
        return b;
    }

    private void stamp(Canvas c, Bitmap b, float x, float y, float size, float shown, boolean centered) {
        float wide = b.getWidth() / unit, left = centered ? x - wide / 2 : x - WORD_EDGE, top = y - size * 1.1f - WORD_EDGE;
        rect.set(left, top, left + wide, top + b.getHeight() / unit);
        image.setAlpha((int) (shown * 255));
        c.drawBitmap(b, null, rect, image);
        image.setAlpha(255);
    }

    private void drawNames(Canvas c) {
        placeNames();
        for (Placed p : placed) {
            float x = sx(p.label.x, p.label.y), y = sy(p.label.x, p.label.y);
            if (x < -120 || x > w + 120 || y < -30 || y > h + 30) continue;
            // Names give way to aircraft, fading rather than blinking.
            rect.set(x - p.half, y - p.size * 0.6f, x + p.half, y + p.size * 0.6f);
            boolean hidden = covered.meets(rect.left, rect.top, rect.right, rect.bottom);
            p.shown = Math.max(0, Math.min(1, p.shown + (hidden ? -0.2f : 0.1f) * (still ? 10 : Math.max(1, sinceFrame / 80f))));
            stirring |= p.shown > 0 && p.shown < 1;
            if (p.shown <= 0) continue;
            word(c, p.word, p.name, x, y + p.size * 0.36f, p.size, p.face, p.color,
                    p.label.kind == Tiles.Label.COUNTRY || p.label.kind == Tiles.Label.STATE ? 0.18f : 0, p.shown, true);
        }
    }

    /** Picks the airports to mark: the watched ones always, others by size as the map comes closer. */
    private void findAirports() {
        String key = (int) (zoom * 8) + "/" + (int) (cx * scale() / 200) + "/" + (int) (cy * scale() / 200) + "/" + w + "/" + prefs.planes + tracker.airports + "/" + tracker.boards.hashCode();
        if (key.equals(fieldsFor)) return;
        long now = SystemClock.uptimeMillis();
        if (zooming && now - fieldsAt < 300) return;
        fieldsAt = now;
        fieldsFor = key;
        fields = new ArrayList<>();
        if (tracker.airports == null || !prefs.planes || zoom < 4) return;
        for (Board b : tracker.boards) addField(b.airport, true);
        if (zoom < 6) return;
        double lat = centerLat(), degPx = 360 / scale();
        List<Airports.Airport> near = tracker.airports.around(lat, centerLon(), (h / 2 + 260) * degPx * Math.cos(Math.toRadians(lat)) + 0.05, (w / 2 + 260) * degPx,
                zoom < 8 ? 'L' : zoom < 9.6f ? 'M' : zoom < 10.4f ? 'N' : 'S');
        for (Airports.Airport a : near) if (fields.size() < 60 && !tracker.watchesAirport(a.code)) addField(a, false);
    }

    private void addField(Airports.Airport a, boolean watched) {
        Field f = new Field();
        f.airport = a;
        f.watched = watched;
        f.x = Geo.x(a.lon);
        f.y = Geo.y(a.lat);
        f.half = measure(a.shown(), 14, medium) / 2 + 10;
        for (Field o : fields) {
            double dx = Math.abs(o.x - f.x);
            if (Math.min(dx, 1 - dx) * scale() < o.half + f.half + 6 && Math.abs(o.y - f.y) * scale() < 34) return;
        }
        fields.add(f);
    }

    private void drawAirports(Canvas c) {
        findAirports();
        for (Field f : fields) {
            float x = sx(f.x, f.y), y = sy(f.x, f.y);
            f.pill.setEmpty();
            if (x == GONE || x < -60 || x > w + 60 || y < -50 || y > h + 30) continue;
            boolean open = isOpen(f);
            f.pill.set(x - f.half, y + 15, x + f.half, y + 39);
            mark(c, "dot", x, y, 8, 8, on -> {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xb3000000);
                on.drawCircle(0, 0, 6.5f, paint);
                paint.setColor(0xffffffff);
                on.drawCircle(0, 0, 4, paint);
            });
            if (open) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2);
                paint.setColor(0xffffffff);
                c.drawCircle(x, y, 10, paint);
            }
            taken.add(new RectF(f.pill));
        }
    }

    private boolean isOpen(Field f) { return tracker.open != null && tracker.open.airport.code.equals(f.airport.code); }

    /** Airport names go over the aircraft: a busy field would hide its own name. */
    private void drawCodes(Canvas c) {
        for (Field f : fields) {
            if (f.pill.isEmpty()) continue;
            boolean strong = f.watched || isOpen(f);
            mark(c, (strong ? "code!" : "code ") + f.airport.shown(), f.pill.centerX(), f.pill.centerY(), f.half + 1, 13, on -> {
                rect.set(-f.half, -12, f.half, 12);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(strong ? 0xf2ffffff : 0xb3101614);
                on.drawRoundRect(rect, 12, 12, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1);
                paint.setColor(0x59ffffff);
                on.drawRoundRect(rect, 12, 12, paint);
                text.setTextAlign(Paint.Align.LEFT);
                say(on, f.airport.shown(), 10 - f.half, 5, 14, strong ? INK : TEXT, medium);
            });
        }
    }

    interface Drawing { void on(Canvas c); }

    /**
     * A sign that looks the same at every drawing, from a picture of it: circles and round corners are among the slowest things to draw.
     * d draws it around 0, 0, at most halfWide and halfHigh from there.
     */
    void mark(Canvas c, String key, float x, float y, float halfWide, float halfHigh, Drawing d) {
        String k = "\n" + key;  // No lettering begins so.
        Bitmap b = words.get(k);
        if (b == null) {
            if (!time.begin()) {
                if (Ground.is(c)) return;  // The chip knows only pictures. It comes with one of the next drawings.
                c.save(); c.translate(x, y); d.on(c); c.restore();
                return;
            }
            b = Bitmap.createBitmap((int) Math.ceil(2 * halfWide * unit), (int) Math.ceil(2 * halfHigh * unit), Bitmap.Config.ARGB_8888);
            Canvas into = new Canvas(b);
            into.translate(b.getWidth() / 2f, b.getHeight() / 2f);
            into.scale(unit, unit);
            d.on(into);
            words.put(k, b);
            time.end();
        }
        float hw = b.getWidth() / unit / 2, hh = b.getHeight() / unit / 2;
        rect.set(x - hw, y - hh, x + hw, y + hh);
        image.setAlpha(255);
        c.drawBitmap(b, null, rect, image);
    }

    private static final class Sketch { final Bitmap[] of = new Bitmap[2]; int now; long beat = -1; float unit; }
    private final java.util.Map<String, Sketch> sketches = new java.util.HashMap<>();

    /** Something that moves by itself and takes paths, which the graphics chip doesn't know: it gets a picture of it, a new one several times a second. half: how far it reaches. */
    void sketch(Canvas c, String key, float x, float y, float half, Drawing d) {
        if (!Ground.is(c)) { c.save(); c.translate(x, y); d.on(c); c.restore(); return; }
        Sketch s = sketches.get(key);
        if (s == null || s.unit != unit) {
            if (sketches.size() > 12) sketches.clear();
            sketches.put(key, s = new Sketch());
            s.unit = unit;
        }
        long beat = SystemClock.uptimeMillis() / 90;
        if (beat != s.beat) {  // By turns, as the chip may still be taking the last one.
            s.beat = beat;
            s.now ^= 1;
            int side = (int) Math.ceil(2 * half * unit);
            if (s.of[s.now] == null) s.of[s.now] = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888); else s.of[s.now].eraseColor(0);
            Canvas on = new Canvas(s.of[s.now]);
            on.translate(side / 2f, side / 2f);
            on.scale(unit, unit);
            d.on(on);
        }
        Bitmap b = s.of[s.now];
        float to = b.getWidth() / unit / 2;
        rect.set(x - to, y - to, x + to, y + to);
        image.setAlpha(255);
        c.drawBitmap(b, null, rect, image);
    }

    private void drawHome(Canvas c) {
        if (!prefs.hasHome) return;
        double hx = Geo.x(prefs.homeLon), hy = Geo.y(prefs.homeLat);
        float x = sx(hx, hy), y = sy(hx, hy);
        if (x == GONE) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x40ffffff);
        c.drawCircle(x, y, 13, paint);
        paint.setColor(0xffffffff);
        c.drawCircle(x, y, 6.5f, paint);
        paint.setColor(0xff1a2022);
        c.drawCircle(x, y, 3.2f, paint);
    }

    /** Whether the line from this point to the next can be on the screen. */
    private boolean seen(float[] at, int i) {
        float ax = at[2 * i], ay = at[2 * i + 1], bx = at[2 * i + 2], by = at[2 * i + 3];
        return ax != GONE && bx != GONE && Math.max(ax, bx) >= 0 && Math.min(ax, bx) <= w && Math.max(ay, by) >= 0 && Math.min(ay, by) <= h;
    }

    private void drawTrack(Canvas c) {
        if (log != null && !STOPS.equals(log)) { drawLog(c); return; }
        if (tracker.santa) drawSantaWay(c);
        space.drawWays(c);
        harbor.drawWay(c);
        if (tracker.followed != null) drawTrack(c, tracker.followed);
        if (tracker.selected != tracker.followed) drawTrack(c, tracker.selected);
    }

    private void drawTrack(Canvas c, Plane p) {
        Track t = tracker.path(p);
        if (t != null && t.line.size() > 1) drawPath(c, t.line, p);
        if (p != null) drawRounds(c, tracker.goArounds(p), false);
    }

    private static final int ROUND = 0xffffb84d;

    /** A ring on the path where it went around. In words too, once the map is close enough. times: and when, for flights whose card doesn't say it. */
    private void drawRounds(Canvas c, List<GoArounds.One> all, boolean times) {
        for (int i = 0; i < all.size(); i++) {
            GoArounds.One o = all.get(i);
            float x = sx(o.x, o.y), y = sy(o.x, o.y);
            if (x == GONE || x < -60 || x > w + 60 || y < -30 || y > h + 30) continue;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(6);
            paint.setColor(0x8c000000);
            c.drawCircle(x, y, 8, paint);
            paint.setStrokeWidth(3);
            paint.setColor(ROUND);
            c.drawCircle(x, y, 8, paint);
            if ((times || zoom >= 9) && i == all.size() - 1) word(c, times ? "Went around at " + roundTime(o) : "Went around", x + 17, y + 5, 14, medium, ROUND, 0, 1, false);
        }
    }

    private float[] dashAt = new float[400];
    private int dashed;

    /** Puts by the dashes of one piece of a line that can be seen. before: how much of the line came before it, so that they go on evenly. */
    private void dashes(float ax, float ay, float bx, float by, float before) {
        float far = (float) Math.hypot(bx - ax, by - ay), ux = (bx - ax) / far, uy = (by - ay) / far;
        float first = Math.max(0, Math.min(far, -ax * ux - ay * uy) - w - h);
        for (float d = first - (before + first) % 18; d < far; d += 18) {
            float s = Math.max(d, first), x = ax + ux * s, y = ay + uy * s, e = Math.min(d + 9, far) - s;
            if (e <= 0) continue;
            if (x > w + 20 && ux > 0 || x < -20 && ux < 0 || y > h + 20 && uy > 0 || y < -20 && uy < 0) break;
            if (dashed + 4 > dashAt.length) dashAt = java.util.Arrays.copyOf(dashAt, 2 * dashed);
            dashAt[dashed++] = x; dashAt[dashed++] = y; dashAt[dashed++] = x + ux * e; dashAt[dashed++] = y + uy * e;
        }
    }

    private float[] pathAt = new float[0], stretch = new float[0];
    private int[] stretchTints = new int[0], stretchDark = new int[0];

    /** p: the aircraft the path leads up to, or null when it is over. */
    private void drawPath(Canvas c, List<Track.Fix> line, Plane p) {
        final Onward on = tracker.estimated(p) ? p.onward : null;
        final int known = line.size(), more = on == null ? 0 : on.passed();
        int n = p == null ? known - 1 : known + more;
        if (pathAt.length < (n + 1) * 2) { pathAt = new float[(n + 50) * 2]; stretch = new float[(n + 50) * 2]; stretchTints = new int[n + 50]; stretchDark = new int[n + 50]; java.util.Arrays.fill(stretchDark, 0x8c000000); }
        final float[] at = pathAt;
        for (int i = 0; i < line.size(); i++) { Track.Fix f = line.get(i); at[2 * i] = sx(f.x, f.y); at[2 * i + 1] = sy(f.x, f.y); }
        // On from the last report along the estimated way.
        for (int i = 0; i < more; i++) { double x = on.passedX(i), y = on.passedY(i); at[2 * (known + i)] = sx(x, y); at[2 * (known + i) + 1] = sy(x, y); }
        if (p != null) { at[2 * n] = sx(p.mapX(), p.mapY()); at[2 * n + 1] = sy(p.mapX(), p.mapY()); }
        // The newest report sits ahead of the eased position for a moment; don't draw the line doubling back.
        int end = p != null && n > 1 && at[2 * n] != GONE && at[2 * n - 2] != GONE && Math.hypot(at[2 * n] - at[2 * n - 2], at[2 * n + 1] - at[2 * n - 1]) < 3 ? n - 1 : n;
        int solid = on == null ? end : Math.min(end, known - 1);
        // In one piece for every stretch that can be seen, on its dark outline: line by line, a long path was most of what was drawn.
        for (int pass = 0; pass < 2; pass++) for (int from = 0, i = 0; i <= solid; i++) {
            if (i < solid && seen(at, i)) continue;
            if (i > from) {
                int m = 0, left = 0;
                float kept = 0;
                for (int k = from; k <= i; k++) {
                    float alt = line.get(Math.min(k, line.size() - 1)).alt;
                    // What lies on the straight way between others needn't be drawn, unless the color changes there.
                    if (k > from && k < i && left < STRAIGHT && Math.abs(alt - kept) < 1000 && straight(stretch, m - 1, at, k)) { left++; continue; }
                    left = 0;
                    stretch[2 * m] = at[2 * k]; stretch[2 * m + 1] = at[2 * k + 1];
                    stretchTints[m++] = Plane.altitudeColor(alt);
                    kept = alt;
                }
                if (pass == 0) ribbon(c, stretch, stretchDark, m, 7); else ribbon(c, stretch, stretchTints, m, 4.2f);
            }
            from = i + 1;
        }
        if (solid < end) drawGuess(c, at, solid, end, Plane.altitudeColor(line.get(known - 1).alt));
    }

    /** The way since the signal was lost, dashed: nobody saw it go there. All the dashes go in one piece. */
    private void drawGuess(Canvas c, float[] at, int start, int end, int tint) {
        dashed = 0;
        float before = 0;
        for (int from = start, i = start; i <= end; i++) {
            if (i < end && seen(at, i)) continue;
            if (i > from) {
                int m = 0, left = 0;
                for (int k = from; k <= i; k++) {
                    if (k > from && k < i && left < STRAIGHT && straight(stretch, m - 1, at, k)) { left++; continue; }
                    left = 0;
                    stretch[2 * m] = at[2 * k]; stretch[2 * m + 1] = at[2 * k + 1];
                    if (m > 0) {
                        dashes(stretch[2 * m - 2], stretch[2 * m - 1], stretch[2 * m], stretch[2 * m + 1], before);
                        before += (float) Math.hypot(stretch[2 * m] - stretch[2 * m - 2], stretch[2 * m + 1] - stretch[2 * m - 1]);
                    }
                    m++;
                }
                ribbon(c, stretch, stretchDark, m, 7);
            }
            if (i < end && at[2 * i] != GONE && at[2 * i + 2] != GONE) before += (float) Math.hypot(at[2 * i + 2] - at[2 * i], at[2 * i + 3] - at[2 * i + 1]);
            from = i + 1;
        }
        if (dashed == 0) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(3.6f);
        paint.setColor(tint);
        c.drawLines(dashAt, 0, dashed, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    /** Where a ship has been. x and y as in Geo; guess: which pieces nobody saw, those are dashed; from place "leg" on it is the way since its last port; free: so many pixels around the end stay free, where the ship is drawn. */
    void drawVoyage(Canvas c, double[] x, double[] y, boolean[] guess, int n, int leg, float free) {
        if (n < 2) return;
        if (pathAt.length < n * 2 + 2) { pathAt = new float[(n + 50) * 2]; stretch = new float[(n + 50) * 2]; stretchTints = new int[n + 50]; stretchDark = new int[n + 50]; java.util.Arrays.fill(stretchDark, 0x8c000000); }
        float[] at = pathAt;
        for (int i = 0; i < n; i++) { place(x[i], y[i]); at[2 * i] = px; at[2 * i + 1] = py; }
        float ex = at[2 * n - 2], ey = at[2 * n - 1];
        if (ex != GONE) for (; n > 1; n--) {
            float ax = at[2 * n - 4], ay = at[2 * n - 3], off = ax == GONE ? free : (float) Math.hypot(ax - ex, ay - ey);
            if (off <= free && ax != GONE) continue;
            if (ax == GONE) break;
            float bx = at[2 * n - 2], by = at[2 * n - 1], low = 0, high = 1;  // Where this piece comes that near.
            for (int i = 0; i < 12; i++) { float k = (low + high) / 2; if (Math.hypot(ax + (bx - ax) * k - ex, ay + (by - ay) * k - ey) > free) low = k; else high = k; }
            at[2 * n - 2] = ax + (bx - ax) * low; at[2 * n - 1] = ay + (by - ay) * low;
            break;
        }
        leg = Math.min(leg, n - 1);
        for (int part = 0; part < 2; part++) {                 // What was before the last port first, and fainter.
            int start = part == 0 ? 0 : leg, end = part == 0 ? leg : n - 1, tint = part == 0 ? 0x8c8fd3e8 : 0xff8fd3e8;
            for (int from = start, i = start; i <= end; i++) {
                if (i < end && seen(at, i) && guess[i] == guess[from]) continue;
                if (i > from) piece(c, at, from, i, guess[from], tint, part == 0);
                from = i < end && seen(at, i) ? i : i + 1;
                if (from == i && i + 1 == end) { piece(c, at, i, end, guess[i], tint, part == 0); break; }
            }
        }
    }

    private void piece(Canvas c, float[] at, int from, int to, boolean guess, int tint, boolean faint) {
        if (guess) { drawGuess(c, at, from, to, tint); return; }
        int m = 0, left = 0;
        for (int k = from; k <= to; k++) {
            if (k > from && k < to && left < STRAIGHT && straight(stretch, m - 1, at, k)) { left++; continue; }
            left = 0;
            stretch[2 * m] = at[2 * k]; stretch[2 * m + 1] = at[2 * k + 1];
            stretchTints[m++] = tint;
        }
        if (!faint) ribbon(c, stretch, stretchDark, m, 6);
        ribbon(c, stretch, stretchTints, m, faint ? 2.6f : 3.6f);
    }

    /** Whether point k is within a third of a pixel of the way from the last one that was kept to the next. */
    private static boolean straight(float[] kept, int last, float[] at, int k) {
        float ax = kept[2 * last], ay = kept[2 * last + 1], dx = at[2 * k + 2] - ax, dy = at[2 * k + 3] - ay, x = at[2 * k] - ax, y = at[2 * k + 1] - ay;
        float along = x * dx + y * dy, all = dx * dx + dy * dy, off = x * dy - y * dx;
        return along >= 0 && along <= all && off * off <= 0.09f * all;
    }

    private final android.graphics.Matrix turn = new android.graphics.Matrix();
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private final List<Plane> own = new ArrayList<>(), others = new ArrayList<>(), all = new ArrayList<>();  // On the screen: followed, tapped or on the list, the rest, and both.
    /** Low first, so high aircraft are drawn on top. Known altitude only; NaN sorts high. */
    private static final Comparator<Plane> LOW = (a, b) -> Float.compare(a.altFt, b.altFt);
    private List<RectF> marks = taken;  // Where the aircraft being drawn, and their tags, are noted.

    private void sortPlanes(boolean lay) {
        own.clear();
        if (lay) others.clear();
        double drift = 0, other = 0;
        for (Plane p : shown) {
            boolean mine = tracked(p);
            if (!mine && !lay || !put(p) || px < -60 || px > w + 60 || py < -60 || py > h + 60) continue;
            (mine ? own : others).add(p);
            if (mine) { drift = Math.max(drift, p.drift); easing |= p.turning; }
            else { other = Math.max(other, p.drift); stirring |= p.turning; }
        }
        quickest = drift * scale();
        if (lay) quickOther = other * scale();
        many = own.size() + others.size();
        Collections.sort(own, LOW);
        if (lay) Collections.sort(others, LOW);
    }

    /** ours: with those that are followed, tapped or on the list, which have the rings. While the map moves they are drawn each time, the others less often. */
    private void drawPlanes(Canvas c, long now, long real, List<Plane> list, boolean ours) {
        drawUnder(c, list);
        ringed = 0;
        for (Plane p : list) drawPlane(c, p, now, real);
        if (ours) while (ringed < rings.length) rings[ringed++].setVisibility(INVISIBLE);
        drawTags(c, list);
    }

    private int ringed;
    private float airliner() { return Math.max(14, Math.min(50, 26 + (zoom - 6) * (zoom < 6 ? 5.5f : 4.5f))); }

    /** What is below all aircraft: their trails, and their light on the ground. */
    private void drawUnder(Canvas c, List<Plane> list) {
        float airliner = airliner();
        if (zoom > 5) {
            for (Plane p : list) { drawTrail(p); if (columns > 500) weave(c); }  // All in one go, or a few: each piece costs the graphics chip more than what is in it.
            weave(c);
        }
        if (zoom >= LIT_ZOOM && prefs.look != Prefs.CLASSIC) for (Plane p : list) shineAhead(c, p, airliner);
    }

    /** Whether something this large there reaches below one of the panels. */
    private boolean behind(float x, float y, float r) {
        for (RectF u : hud) if (u.intersects(x - r, y - r, x + r, y + r)) return true;
        return false;
    }

    private void drawPlane(Canvas c, Plane p, long now, long real) {
        Plane special = tracker.shown();
        float airliner = airliner();
        put(p);
        float x = px, y = py;
        boolean chosen = p == special || p == tracker.followed;
        float len = length(p, airliner, chosen);
        float alpha = p.fade;
        if (tracker.estimated(p)) alpha *= 0.6f;
        else if (!tracker.wideView && !p.wide && p.age(real) > 45000) alpha *= Math.max(0.25f, 1 - (p.age(real) - 45000) / 30000f);
        else for (RectF r : hud) if (r.contains(x, y)) { alpha *= 0.25f; break; }
        if (chosen) {
            boolean under = !still && Ground.is(c) && behind(x, y, len * 1.12f);
            easing |= under;
            // Android's window is a little ahead of the chip or behind it: the ring would shake. And it is above the panels, which the chip draws.
            if (moving && Ground.is(c) || under) {
                float pulse = rings[0].pulse();
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.2f);
                paint.setColor(p == special ? tint : 0xffffffff);
                paint.setAlpha((int) (200 * (1 - pulse)));
                c.drawCircle(x, y, len * (0.62f + 0.5f * pulse), paint);
            } else if (!still) rings[ringed++].show(x, y, len, p == special ? tint : 0xffffffff);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.2f);
            paint.setColor(p == special ? tint : 0xffffffff);
            paint.setAlpha(150);
            c.drawCircle(x, y, len * 0.72f, paint);
        }
        Bitmap b = shapes.sprite(p, len, p.color(), time);
        if (b == null) return;
        float size = len / Shapes.madeFor(p), half = b.getWidth() / 2f;
        final boolean turns = shapes.rotates(p);
        final boolean lit = zoom >= LIT_ZOOM && !p.wide && Shapes.formOf(p) != null && prefs.look != Prefs.CLASSIC;
        if (!lit && p.look.blades == null && p.look.rim == null) {  // On a wide map there are hundreds, and nothing but this to draw.
            marks.add(new RectF(x - len * 0.4f, y - len * 0.4f, x + len * 0.4f, y + len * 0.4f));
            if (Ground.is(c)) { Ground.spin(c, b, x, y, size, turns ? p.showTrack : 0, alpha); return; }
            turn.setTranslate(-half, -half);
            turn.postScale(size, size);
            if (turns) turn.postRotate(p.showTrack);
            turn.postTranslate(x, y);
            image.setAlpha((int) (alpha * 255));
            c.drawBitmap(b, turn, image);
            image.setAlpha(255);
            return;
        }
        c.save();  // Once for the aircraft and its lights: with a matrix each, Android does this for each.
        c.translate(x, y);
        if (turns) c.rotate(p.showTrack);
        rect.set(-half * size, -half * size, half * size, half * size);
        if (p.look.rim != null) {
            rim.setColor(p.color());
            rim.setAlpha((int) (alpha * 255));
            c.drawBitmap(p.look.rim, null, rect, rim);
        }
        image.setAlpha((int) (alpha * 255));
        c.drawBitmap(b, null, rect, image);
        if (p.look.blades != null) { c.save(); if (turns) c.rotate(-p.showTrack); drawRotors(c, p, 0, 0, size); c.restore(); }
        if (lit) {
            if (!turns) c.rotate(p.showTrack);
            lights.steady = !chosen || !prefs.blink;  // Many flashing at once are too much to look at.
            int stage = Stage.of(p, tracker.airports);
            if (!lights.steady || !lights.above(c, p.look, stage, len, alpha, time))
                lights.above(c, Shapes.formOf(p), stage, now + Lights.apart(p), still ? 0 : sinceFrame, len, alpha);
        }
        c.restore();
        image.setAlpha(255);
        marks.add(new RectF(x - len * 0.4f, y - len * 0.4f, x + len * 0.4f, y + len * 0.4f));
    }

    private void drawTags(Canvas c, List<Plane> list) {
        Plane special = tracker.shown();
        float airliner = airliner();
        full.set(taken);
        if (marks != taken) full.add(marks, 0, 0);
        if (zoom < 5 || (zoom < 7.2f && many > 40)) {  // Too crowded to name more than the chosen one.
            if (special != null && list.contains(special)) drawTag(c, special, true, airliner);
            return;
        }
        // The chosen aircraft gets its tag first, then the ones nearest the middle.
        for (Plane p : list) p.order = tagOrder(p, special);
        Collections.sort(list, (a, b) -> Double.compare(a.order, b.order));
        int tags = 0;
        for (Plane p : list) if (tags < 45 && drawTag(c, p, p == special || p == tracker.followed, airliner)) tags++;
    }

    /**
     * All aircraft but those that are followed, tapped or on the list, in a view of their own, of which Android keeps the list of drawings. Making it for
     * hundreds of them takes a weak processor most of its time. So while the map moves the view moves with it, and the list is only made
     * again a few times a second.
     */
    final class Crowd extends View {
        private static final int ROOM = 60;  // Around the screen.
        private final List<RectF> taken = new ArrayList<>();
        private double x, y;
        private float at = -9;
        private long laidAt, cost;
        private boolean laying;

        // Not a layer: with 400 aircraft in one, the frame's graphics chip (Mali-400) took over a second for each drawing. Its list of drawings is kept anyway.
        Crowd(Context context) { super(context); setVisibility(INVISIBLE); }

        @Override protected void onMeasure(int wide, int tall) {
            int pw = MeasureSpec.getSize(wide), ph = MeasureSpec.getSize(tall);
            int room = 2 * Math.round(ROOM * Math.min(pw, ph) / 800f);  // The map may not have been measured yet.
            setMeasuredDimension(pw + room, ph + room);
        }

        /** Whether it still fits when moved and stretched a little. */
        private boolean fits() { return laidAt != 0 && !still && round() == 0 && Math.abs(zoom - at) < (chip() ? 0.5f : 0.08f); }
        boolean canWait(boolean fast) { return fast && fits(); }
        /** Whether the map has begun to move, or has zoomed too far for the last one. */
        boolean starts(boolean fast) { return fast && !still && round() == 0; }

        void rest() {
            laidAt = 0;
            building = null;
            taken.clear();  // They are with the map's own.
            if (getVisibility() == VISIBLE && !laying) setVisibility(INVISIBLE);
            laying = false;
        }
        boolean due(long now, boolean fast) { return !canWait(fast) || building == null && now - laidAt >= Math.max(120, 4 * cost); }

        void lay(long now) {
            if (chip() && fits()) {  // The one there is will do until the next is ready.
                nextX = cx; nextY = cy; nextAt = zoom;
                next.clear();
                next.addAll(others);
                nextTaken.clear();
                done = -1;
                building = ground.keep(MapView.this.w, MapView.this.h, unit, ROOM);
                return;
            }
            building = null;
            laidAt = now;
            x = cx; y = cy; at = zoom;
            if (chip()) { fill(ground.keep(MapView.this.w, MapView.this.h, unit, ROOM), now); ground.kept(); return; }
            laying = true;
            if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
            place();
            invalidate();
        }

        // The next one, made a little at a time between two pictures: all at once it would make one of them late.
        private Canvas building;
        private final List<Plane> next = new ArrayList<>();
        private List<RectF> nextTaken = new ArrayList<>();
        private double nextX, nextY;
        private float nextAt;
        private int done;

        void build(long now) {
            if (building == null) return;
            long until = SystemClock.uptimeMillis() + SLICE_MS, real = SystemClock.elapsedRealtime();
            double keepX = cx, keepY = cy;
            float keepAt = zoom;
            cx = nextX; cy = nextY; zoom = nextAt;  // All of it as seen from where it was begun.
            marks = nextTaken;
            if (done < 0) { drawUnder(building, next); done = 0; }
            while (done < next.size() && SystemClock.uptimeMillis() < until) for (int i = 0; i < 8 && done < next.size(); i++) drawPlane(building, next.get(done++), now, real);
            if (done >= next.size() && SystemClock.uptimeMillis() < until) {
                drawTags(building, next);
                if (prefs.hasHome) drawCodes(building);
                ground.kept();
                building = null;
                x = nextX; y = nextY; at = nextAt;
                laidAt = now;
                taken.clear();
                taken.addAll(nextTaken);
                if (time.ranOut) refresh();
            }
            marks = MapView.this.taken;
            cx = keepX; cy = keepY; zoom = keepAt;
        }
        private static final int SLICE_MS = 6;

        float offX() { double d = x - cx; return (float) ((d - Math.round(d)) * scale()); }
        float offY() { return (float) ((y - cy) * scale()); }

        /** Moves it along with the map. */
        void place() {
            float k = (float) Math.pow(2, zoom - at);
            if (chip()) { ground.lay(MapView.this.w / 2 * (1 - k) + offX(), MapView.this.h / 2 * (1 - k) + offY(), k); return; }
            setPivotX((MapView.this.w / 2 + ROOM) * unit);
            setPivotY((MapView.this.h / 2 + ROOM) * unit);
            setScaleX(k);
            setScaleY(k);
            setTranslationX((offX() - ROOM) * unit);
            setTranslationY((offY() - ROOM) * unit);
        }

        @Override protected void onDraw(Canvas c) {
            // Android can ask for it by itself, when it has thrown the picture away. Then the map has to lay it anew.
            if (!laying) { if (laidAt == 0) return; laidAt = 0; MapView.this.postInvalidate(); return; }
            laying = false;
            long now = SystemClock.uptimeMillis();
            c.scale(unit, unit);
            c.translate(ROOM, ROOM);
            c.rotate(0.01f, MapView.this.w / 2, MapView.this.h / 2);  // As the map.
            fill(c, now);
        }

        private void fill(Canvas c, long now) {
            taken.clear();
            marks = taken;
            drawPlanes(c, now, SystemClock.elapsedRealtime(), others, false);
            marks = MapView.this.taken;
            if (prefs.hasHome) drawCodes(c);
            cost = SystemClock.uptimeMillis() - now;
            if (time.ranOut) refresh();
        }
    }

    private static final float LIT_ZOOM = 8;  // Further out, lights would be a blur on aircraft this small.
    private long sinceFrame;
    private float spin;  // How far the rotors have turned, as a part of the way from one blade to the next.
    private float spinOthers;  // The same for those that nobody follows. A larger step each time they are drawn would look like turning back.

    private float length(Plane p, float airliner, boolean chosen) { return shapes.length(p, airliner) * (chosen ? 1.25f : 1) * (p.ground ? 0.7f : 1); }

    /** At night the landing lights of an arriving aircraft light up the map ahead of it, below all aircraft. Never causes a redraw. */
    private void shineAhead(Canvas c, Plane p, float airliner) {
        if (p.wide || Shapes.formOf(p) == null) return;
        boolean on = Stage.arriving(p, tracker.airports);
        if (!on && p.stage.beam == 0) return;
        float dark = sun.dark(p.mapX(), p.mapY());
        p.stage.beam = Math.max(0, Math.min(1, p.stage.beam + (on ? 1 : -1) * (still ? 1 : sinceFrame / 800f)));
        if (dark * p.stage.beam < 0.02f || !put(p)) return;
        c.save();
        c.translate(px, py);
        c.rotate(p.showTrack);
        lights.ahead(c, length(p, airliner, p == tracker.shown() || p == tracker.followed), dark * p.stage.beam * p.fade);
        c.restore();
    }

    /**
     * Rotors turn a step whenever the map is redrawn anyway, a few times a second, and never cause a redraw themselves:
     * a weak frame would have to put the whole screen together many times more often for it.
     */
    private void drawRotors(Canvas c, Plane p, float x, float y, float size) {
        Above.Form f = Shapes.formOf(p);
        Bitmap b = p.look.blades;
        float perMeter = Shapes.madeFor(p) / f.longest();
        for (int i = 0; i < f.rotors(); i++) {
            turn.setTranslate(-b.getWidth() / 2f, -b.getHeight() / 2f);
            turn.postRotate((i == 0 ? -1 : 1) * (p.ground ? 0 : (tracked(p) ? spin : spinOthers) * 360 / f.blades) + 35);  // Two rotors turn against each other.
            turn.postTranslate(0, (f.mast(i) - f.length / 2) * perMeter);
            turn.postScale(size, size);
            turn.postRotate(p.showTrack);
            turn.postTranslate(x, y);
            c.drawBitmap(b, turn, image);
        }
    }

    private double tagOrder(Plane p, Plane special) {
        return p == special || p == tracker.followed ? -1 : Math.hypot(sx(p.mapX(), p.mapY()) - w / 2, sy(p.mapX(), p.mapY()) - h / 2);
    }

    /** The ring that widens around a chosen aircraft. A small view of its own, so that the map needn't be redrawn for it. */
    final class Ring extends View {
        private static final int SIDE = 210;  // Room for the largest there is.
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Runnable again = this::invalidate;
        private float len;
        private int color;

        Ring(Context context) {
            super(context);
            stroke.setStyle(Paint.Style.STROKE);
            setVisibility(INVISIBLE);
        }

        /** How far it has widened, from 0 to 1. */
        float pulse() { return SystemClock.uptimeMillis() % 2200 / 2200f; }

        /** In layout units, like the rest of the map. */
        void show(float x, float y, float len, int color) {
            setTranslationX((x - SIDE / 2f) * unit);
            setTranslationY((y - SIDE / 2f) * unit);
            if (len != this.len || color != this.color) { this.len = len; this.color = color; invalidate(); }
            if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
        }

        @Override protected void onMeasure(int wide, int tall) {
            // The map may not have been measured yet, so this goes by the space there is.
            int side = (int) Math.ceil(SIDE * Math.min(MeasureSpec.getSize(wide), MeasureSpec.getSize(tall)) / 800f);
            setMeasuredDimension(side, side);
        }

        @Override protected void onDraw(Canvas c) {
            float pulse = pulse();
            c.scale(unit, unit);
            stroke.setStrokeWidth(2.2f);
            stroke.setColor(color);
            stroke.setAlpha((int) (200 * (1 - pulse)));
            c.drawCircle(SIDE / 2f, SIDE / 2f, len * (0.62f + 0.5f * pulse), stroke);
            removeCallbacks(again);
            long now = SystemClock.uptimeMillis();
            postDelayed(again, Lights.wait(now, now + 1));
        }
    }

    private static final int STRAIGHT = 7;  // At most so many points in a row are left out of a line for lying on the way.
    private final float[] trailAt = new float[34];
    private final int[] trailColors = new int[17];

    private void drawTrail(Plane p) {
        if (tracker.path(p) != null) return;  // Its whole path is drawn already.
        int color = (p.urgent() ? Plane.altitudeColor(p.altFt) : p.color()) & 0xffffff, n = 0, left = 0;
        if (tracker.estimated(p)) return;  // Nobody saw it go there.
        // Skip the newest report: the drawn position is still easing towards it.
        int steps = Math.min(p.trailCount - 1, zoom < 6 ? 5 : 16);
        for (int i = -1; i < steps; i++) {
            int k = p.trailCount - 2 - i;
            double tx = i < 0 ? p.mapX() : p.trailX[k], ty = i < 0 ? p.mapY() : p.trailY[k];
            float x = sx(tx, ty), y = sy(tx, ty);
            if (x == GONE) break;
            // Flown straight on: the last point only moves out to here. Not many in a row, or a wide curve would lose its shape.
            if (n > 1 && left < STRAIGHT && level(n - 2, x, y)) { n--; left++; } else left = 0;
            trailAt[2 * n] = x; trailAt[2 * n + 1] = y;
            trailColors[n++] = (int) (150 * p.fade * (1 - (i + 1) / 16f)) << 24 | color;
        }
        strand(trailAt, trailColors, n, 2.4f);
    }

    /** Whether the point after this one of the trail lies on the way from it to x, y, by a third of a pixel. */
    private boolean level(int i, float x, float y) {
        float dx = x - trailAt[2 * i], dy = y - trailAt[2 * i + 1], ex = trailAt[2 * i + 2] - trailAt[2 * i], ey = trailAt[2 * i + 3] - trailAt[2 * i + 1];
        float along = ex * dx + ey * dy, all = dx * dx + dy * dy, off = ex * dy - ey * dx;
        return along >= 0 && along <= all && off * off <= 0.09f * all;
    }

    // What is waiting to be drawn in one go: the upper and the lower edge of one line after the other.
    private float[] points = new float[64], mesh = new float[512], lower = new float[256];
    private int[] tints = new int[32], shades = new int[256], under = new int[128];
    private int columns;
    private Bitmap thread;  // Solid along the middle, clear at both edges, which smooths them.

    /** One see-through line through all the points. Separate lines would show a darker tick wherever two of them meet. */
    void ribbon(Canvas c, float[] at, int[] colors, int n, float wide) {
        strand(at, colors, n, wide);
        weave(c);
    }

    /** Adds a line to those that weave() draws. */
    private void strand(float[] at, int[] colors, int n, float wide) {
        if (points.length < 2 * n) { points = new float[2 * n + 100]; tints = new int[n + 50]; }  // Kept: new ones for each line would be most of the garbage a drawing leaves.
        float[] p = points;
        int[] tint = tints;
        int m = 0;
        for (int i = 0; i < n; i++) {  // Points on top of each other have no direction, so they are left out.
            if (m > 0 && Math.hypot(at[2 * i] - p[2 * m - 2], at[2 * i + 1] - p[2 * m - 1]) < 1.5) continue;
            p[2 * m] = at[2 * i]; p[2 * m + 1] = at[2 * i + 1];
            tint[m++] = colors[i];
        }
        if (m < 2) return;
        int need = columns + m + 2;
        if (lower.length < 2 * need) {
            mesh = java.util.Arrays.copyOf(mesh, 8 * need); lower = java.util.Arrays.copyOf(lower, 4 * need);
            shades = java.util.Arrays.copyOf(shades, 4 * need); under = java.util.Arrays.copyOf(under, 2 * need);
        }
        if (columns > 0) {  // From the end of the last line to the start of this one, without any width.
            int o = columns - 1;
            column((mesh[2 * o] + lower[2 * o]) / 2, (mesh[2 * o + 1] + lower[2 * o + 1]) / 2, 0, 0, 0);
            column(p[0], p[1], 0, 0, 0);
        }
        float half = wide * 8 / 7 / 2, ux = 0, uy = 0;
        for (int i = 0; i < m; i++) {
            float vx = ux, vy = uy;  // The way on from here; at the end, the way it came.
            if (i < m - 1) {
                vx = p[2 * i + 2] - p[2 * i]; vy = p[2 * i + 3] - p[2 * i + 1];
                float len = (float) Math.hypot(vx, vy);
                vx /= len; vy /= len;
                if (i == 0) { ux = vx; uy = vy; }
            }
            // Across the corner, a little wider there so that the line keeps its width.
            float nx = -(uy + vy), ny = ux + vx, len = (float) Math.hypot(nx, ny);
            if (len < 0.2f) { nx = -vy; ny = vx; len = 1; }
            float reach = half * Math.min(1.6f, 2 / Math.max(0.2f, len));
            column(p[2 * i], p[2 * i + 1], nx * reach / len, ny * reach / len, tint[i]);
            ux = vx; uy = vy;
        }
    }

    private void column(float x, float y, float nx, float ny, int color) {
        int o = columns++;
        mesh[2 * o] = x + nx; mesh[2 * o + 1] = y + ny;
        lower[2 * o] = x - nx; lower[2 * o + 1] = y - ny;
        shades[o] = under[o] = color;
    }

    /** Draws all the lines that were added, as one. */
    private void weave(Canvas c) {
        int n = columns;
        columns = 0;
        if (n < 2) return;
        if (thread == null) {
            thread = Bitmap.createBitmap(2, 8, Bitmap.Config.ARGB_8888);
            for (int y = 1; y < 7; y++) { thread.setPixel(0, y, 0xffffffff); thread.setPixel(1, y, 0xffffffff); }
        }
        System.arraycopy(lower, 0, mesh, 2 * n, 2 * n);
        System.arraycopy(under, 0, shades, n, n);
        image.setAlpha(255);
        c.drawBitmapMesh(thread, n - 1, 1, mesh, 0, shades, 0, image);
    }

    private static int hundreds(Plane p) { return Math.round(p.ftNow() / 100f) * 100; }

    private static String altitude(Plane p) {
        if (Float.isNaN(p.altFt)) return "";
        return String.format(Locale.US, "%,d", hundreds(p));
    }

    private static String climb(Plane p) { return p.down() ? "" : p.climbFpm > 250 ? " \u2191" : p.climbFpm < -250 ? " \u2193" : ""; }

    private final Room full = new Room();  // The same as taken, while tags look for a place.

    /** Many rectangles, close together in memory: a crowded sky asks tens of thousands of times whether one is in the way. */
    private static final class Room {
        private float[] at = new float[400];
        private int n;

        void set(List<RectF> all) { n = 0; add(all, 0, 0); }

        void add(List<RectF> all, float dx, float dy) {
            for (int i = 0; i < all.size(); i++) {
                RectF r = all.get(i);
                add(r);
                at[n - 4] += dx; at[n - 3] += dy; at[n - 2] += dx; at[n - 1] += dy;
            }
        }

        void add(RectF r) {
            if (n + 4 > at.length) at = java.util.Arrays.copyOf(at, 2 * at.length);
            at[n] = r.left; at[n + 1] = r.top; at[n + 2] = r.right; at[n + 3] = r.bottom;
            n += 4;
        }

        boolean meets(float left, float top, float right, float bottom) {
            final float[] a = at;
            for (int i = 0; i < n; i += 4) if (a[i] < right && left < a[i + 2] && a[i + 1] < bottom && top < a[i + 3]) return true;
            return false;
        }
    }

    private boolean drawTag(Canvas c, Plane p, boolean chosen, float airliner) {
        float x = sx(p.mapX(), p.mapY()), y = sy(p.mapX(), p.mapY());
        Plane.Tag tag = p.tag;
        String nick = tracker.nickname(p), top = nick.isEmpty() ? p.label() : nick;
        boolean taxiing = tracker.taxiing(p), estimated = tracker.estimated(p);
        boolean down = p.down(), rolls = p.rolls();
        float ft = down || Float.isNaN(p.altFt) ? Float.NaN : hundreds(p);
        if (tag.wide < 0 || tag.estimated != estimated || tag.ground != down || tag.rolls != rolls || tag.taxiing != taxiing || Float.compare(tag.alt, ft) != 0 || Float.compare(tag.climb, p.climbFpm) != 0 || !tag.top.equals(top)) {
            if (!time.begin()) return false;
            tag.top = top; tag.ground = down; tag.rolls = rolls; tag.taxiing = taxiing; tag.estimated = estimated; tag.alt = ft; tag.climb = p.climbFpm;
            tag.under = estimated ? "Estimated" : (taxiing ? "Taxiing" : rolls ? "Landing" : down ? "Ground" : altitude(p)) + climb(p);
            tag.wide = Math.max(measure(top, 16, medium), measure(tag.under, 14, regular));
            time.end();
        }
        String under = tag.under;
        float wide = tag.wide;
        float gap = shapes.length(p, airliner) * (chosen ? 0.8f : 0.5f) + 6;
        RectF spot = null;
        for (int side = 0; side < 2 && spot == null; side++) {
            float left = side == 0 ? x + gap : x - gap - wide;
            if (chosen && side == 0 || !full.meets(left - 3, y - 17, left + wide + 3, y + 18)) spot = new RectF(left - 3, y - 17, left + wide + 3, y + 18);
        }
        if (spot == null) return false;
        marks.add(spot);
        full.add(spot);
        float at = spot.left + 3;
        word(c, tag.first, top, at, y - 2, 16, medium, p.urgent() ? 0xffff7a7a : TEXT, 0, 1, false);
        if (!under.isEmpty()) word(c, tag.second, under, at, y + 15, 14, regular, 0xffe4e8e7, 0, 1, false);
        return true;
    }

    private Shader edge;
    private float edgeFor;

    /** Keeps the legend and the credits readable. */
    private void shadeEdge(Canvas c) {
        if (Ground.is(c)) { Ground.fade(c, 0, h - 100, w, h, 0x00000000, 0x80000000); return; }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff000000);
        if (edge == null || edgeFor != h) { edgeFor = h; edge = new LinearGradient(0, h - 100, 0, h, 0x00000000, 0x80000000, Shader.TileMode.CLAMP); }
        paint.setShader(edge);
        c.drawRect(0, h - 100, w, h, paint);
        paint.setShader(null);
    }

    // ------------------------------------------------------------ information

    /** With draw false, only marks the space the panels use, so aircraft tags keep clear of them. */
    private void layoutHud(Canvas c, boolean draw) {
        if (!prefs.hasHome) { if (draw) welcome(c); return; }  // Nothing else is useful before there is a place.
        clock(c, draw);
        if (onGlass != null) { if (draw) legend(c); return; }  // Settings are open on top.
        if (!draw) taken.add(new RectF(w - (away() ? 288 : 220) - (tracker.recall.any(System.currentTimeMillis()) ? 68 : 0), 0, w, 84));  // Round buttons.
        if (!draw) taken.add(new RectF(w - 775, h - 34, w, h));  // Credits.
        if (!draw) taken.add(new RectF(w - 420, h - 75, w, h));  // Scale and altitude legend.
        if (draw) corner(c);
        airportList(c, railway.rows(c, harbor.rows(c, watchList(c, space.rows(c, santaRow(c, 94, draw), draw), draw), draw), draw), draw);
        Plane p = tracker.shown();
        if (STOPS.equals(log)) stopsCard(c, draw); else if (log != null) logCard(c, draw); else if (p != null) card(c, p, draw); else if (tracker.open != null) airportCard(c, tracker.open, draw); else if (Harbor.mine(tracker.guest)) harbor.card(c, draw); else if (Railway.mine(tracker.guest)) railway.card(c, draw); else if (Subway.mine(tracker.guest)) subway.card(c, draw); else if (!tracker.guest.isEmpty()) space.card(c, draw); else if (tracker.santa) santaCard(c, draw);
        if (draw) { legend(c); zoomButtons(c); }
    }

    void say(Canvas c, String s, float x, float y, float size, int color, Typeface face) {
        space(s);
        text.setTypeface(face);
        text.setTextSize(size);
        text.setColor(color);
        c.drawText(s, x, y, text);
    }

    String fit(String s, float size, Typeface face, float wide) {
        text.setTypeface(face);
        text.setTextSize(size);
        return TextUtils.ellipsize(s, text, wide, TextUtils.TruncateAt.END).toString();
    }

    void panel(Canvas c, RectF r, float radius) {
        pane(r, radius);
        buttons.add(new Button(new RectF(r), () -> { }, false));  // Taps on a panel don't reach the map.
    }

    private String clockAt = "", clockTime, clockHalf, clockLine;  // As it was written last, and for which minute.

    private String clockSays, clockState;
    private float clockHours, clockWide, stateWide;

    private void clock(Canvas c, boolean draw) {
        Date now = new Date();
        boolean day = prefs.wholeDay;
        String at = now.getTime() / 60000 + " " + day + java.util.TimeZone.getDefault().getID() + Locale.getDefault();
        if (!at.equals(clockAt)) {
            clockAt = at;
            clockTime = DateFormat.format(day ? "HH:mm" : "h:mm", now).toString();
            clockHalf = (day ? "" : DateFormat.format("a", now) + " ") + prefs.here().name(now.getTime());
            clockLine = DateFormat.format("EEEE, MMMM d", now).toString();
        }
        String time = clockTime, half = clockHalf, line = clockLine;
        int count = inView;
        long quiet = SystemClock.elapsedRealtime() - tracker.feed.lastOk;
        boolean limited = tracker.feed.limited && quiet > LIMITED_MS;
        boolean unset = now.getTime() < 1735689600000L;  // Before 2025: many frames forget the time without power.
        if (unset) { time = "\u2013:\u2013\u2013"; half = ""; line = "Waiting for the time"; }
        boolean waiting = tracker.feed.lastOk == 0, lost = prefs.planes && (limited || !waiting && quiet > 45000);
        String state = !prefs.planes ? "" : limited ? "Too many requests. Trying again soon" : waiting ? "Connecting\u2026" : lost ? "No live data. Trying again" : count == 1 ? "1 aircraft in view" : String.format(Locale.US, "%,d aircraft in view", count);
        String all = time + half + line;
        if (!all.equals(clockSays)) {  // Measuring words is slow on Android 6, and this is asked twice each time the panels change.
            clockSays = all;
            even = false;  // Even spacing looks gappy this large.
            clockHours = measure(time, 60, light);
            even = true;
            clockWide = Math.max(clockHours + 8 + measure(half, 20, medium), measure(line, 16, regular));
        }
        if (!state.equals(clockState)) { clockState = state; stateWide = measure(state, 14, regular); }
        float x = 46, hours = clockHours, wide = Math.max(clockWide, stateWide) + 48;
        RectF box = new RectF(22, 22, 22 + wide, state.isEmpty() ? 132 : 154);
        taken.add(new RectF(box));
        if (!draw) return;
        panel(c, box, 30);
        even = false;
        say(c, time, x - 3, 85, 60, TEXT, light);
        even = true;
        say(c, half, x + hours + 5, 85, 20, TEXT, medium);
        say(c, line, x, 112, 16, TEXT, regular);
        say(c, state, x, 135, 14, lost ? 0xffffc070 : SOFT, regular);
    }

    private boolean even = true;  // Digits as wide as each other, so that numbers don't shake as they change.

    /** Android 6 doesn't remember the shape of a text with any such setting: it is worked out letter by letter each time. So only for digits. */
    private void space(String s) {
        boolean digits = false;
        for (int i = 0; even && !digits && i < s.length(); i++) digits = s.charAt(i) >= '0' && s.charAt(i) <= '9';
        text.setFontFeatureSettings(digits ? "tnum" : null);
    }

    float measure(String s, float size, Typeface face) {
        space(s);
        text.setTypeface(face);
        text.setTextSize(size);
        return text.measureText(s);
    }

    /** True while a finger is on this button, so it can light up. */
    boolean held(float x, float y) { return (fingers || SystemClock.uptimeMillis() < litUntil) && pressed != null && pressed.contains(x, y); }

    private void roundButton(Canvas c, float x, float y, Runnable action) {
        pane(new RectF(x - 28, y - 28, x + 28, y + 28), 28);
        if (held(x, y)) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x59ffffff);
            c.drawCircle(x, y, 27, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(TEXT);
        paint.setStrokeWidth(2.4f);
        buttons.add(new Button(new RectF(x - 32, y - 32, x + 32, y + 32), action));
    }

    private boolean away() { return moved || visiting && !tracker.resting() || zoomedByHand && log != null; }

    private void corner(Canvas c) {
        float x = w - 50, y = 50;
        roundButton(c, x, y, actions::openSettings);
        paint.setStrokeCap(Paint.Cap.ROUND);
        float[] knob = {4, -5, 2};  // Three sliders.
        for (int i = -1; i <= 1; i++) {
            float ly = y + i * 8, kx = x + knob[i + 1];
            c.drawLine(x - 11, ly, kx - 4, ly, paint);
            c.drawLine(kx + 4, ly, x + 11, ly, paint);
            c.drawCircle(kx, ly, 3, paint);
        }
        x -= 68;
        roundButton(c, x, y, actions::openSearch);
        paint.setStrokeCap(Paint.Cap.ROUND);
        c.drawCircle(x - 2, y - 2, 8, paint);
        c.drawLine(x + 4, y + 4, x + 10, y + 10, paint);
        x -= 68;
        boolean on = tracker.onTour();
        roundButton(c, x, y, () -> { log = null; tracker.select(null); visit(null, false); goHome(false); tracker.explore(); });
        if (on) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(tint);
            c.drawCircle(x, y, 27, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(INK);
        }
        paint.setStrokeWidth(2);
        c.drawCircle(x, y, 12, paint);  // A globe.
        rect.set(x - 5.5f, y - 12, x + 5.5f, y + 12);
        c.drawOval(rect, paint);
        c.drawLine(x - 12, y, x + 12, y, paint);
        if (tracker.touring) {
            float half = measure("Next", 17, medium) / 2 + 20;
            x -= 40 + half;
            RectF r = new RectF(x - half, y - 28, x + half, y + 28);
            pane(r, 28);
            if (held(x, y)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x59ffffff);
                c.drawRoundRect(r, 28, 28, paint);
            }
            text.setTextAlign(Paint.Align.CENTER);
            say(c, "Next", x, y + 6, 17, TEXT, medium);
            text.setTextAlign(Paint.Align.LEFT);
            buttons.add(new Button(r, () -> { log = null; tracker.select(null); visit(null, false); tracker.skip(); }));
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(TEXT);
            paint.setStrokeWidth(2.4f);
            x += 28 - half;  // The next one is as far from its edge as from a round one.
        }
        if (tracker.recall.any(System.currentTimeMillis())) {
            x -= 68;
            roundButton(c, x, y, () -> { if (STOPS.equals(log)) log = null; else openStops(0); });
            paint.setStrokeCap(Paint.Cap.ROUND);  // A clock that runs back.
            rect.set(x - 11, y - 11, x + 11, y + 11);
            c.drawArc(rect, -150, 300, false, paint);
            c.drawLine(x - 9.5f, y - 5.5f, x - 10.5f, y - 12, paint);
            c.drawLine(x - 9.5f, y - 5.5f, x - 3, y - 6, paint);
            c.drawLine(x, y - 5, x, y + 1, paint);
            c.drawLine(x, y + 1, x + 4.5f, y + 3.5f, paint);
        }
        if (away()) {
            x -= 68;
            roundButton(c, x, y, this::center);
            paint.setStrokeCap(Paint.Cap.ROUND);
            c.drawCircle(x, y, 7, paint);
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2;
                c.drawLine(x + (float) Math.cos(a) * 7, y + (float) Math.sin(a) * 7, x + (float) Math.cos(a) * 13, y + (float) Math.sin(a) * 13, paint);
            }
        }
        cornerAt = x - 28;
    }

    private float cornerAt;  // How far to the left the round buttons reach, more of them on the world tour.

    String clockTime(double unixSeconds) { return prefs.time((long) (unixSeconds * 1000)); }
    /** Of something at an airport. */
    private String clockTime(double unixSeconds, Airports.Airport a) { return prefs.time((long) (unixSeconds * 1000), a == null ? null : a.zone()); }

    /** On the clock there. */
    private String roundTime(GoArounds.One o) { return prefs.time((long) (o.t * 1000), Times.at(Geo.lat(o.y), Geo.lon(o.x))); }

    /** How wide aside() gets. */
    float asideWide(String s, float size, Typeface face) {
        String[] two = Times.halves(s);
        return Math.max(measure(two[0], size, face), two[1] == null ? 0 : measure(two[1], size - 1.5f, face));
    }

    /** At the right end of a row. The time there and the frame's own go below each other, around where one line would be. */
    void aside(Canvas c, String s, float right, float y, float size, int color, Typeface face) {
        String[] two = Times.halves(s);
        text.setTextAlign(Paint.Align.RIGHT);
        say(c, two[0], right, two[1] == null ? y : y - 7.5f, size, color, face);
        if (two[1] != null) say(c, two[1], right, y + 8.5f, size - 1.5f, color, face);
        text.setTextAlign(Paint.Align.LEFT);
    }

    /** First the aircraft that can be followed now, then where up to four parked ones last landed; the rest are counted. */
    private float watchList(Canvas c, float top, boolean draw) {
        if (tracker.watches.isEmpty()) return top;
        List<Tracker.Watch> live = new ArrayList<>();
        for (Tracker.Watch t : tracker.watches) if (t.shows()) live.add(t);
        List<Tracker.Watch> parked = new ArrayList<>();
        for (Tracker.Watch t : tracker.watches) if (!t.shows() && parked.size() < 4 && tracker.parked(t, true) != null) parked.add(t);
        boolean pill = live.isEmpty() && parked.isEmpty();
        int quiet = tracker.watches.size() - live.size() - parked.size();
        String rest = pill ? quiet == 1 ? "Watching for " + prefs.called(tracker.watches.get(0).tail) : "Watching for " + quiet + " tails"
                : quiet + " more not flying";
        float row = 48, low = 40, wide = 270, right = w - 22;
        if (pill) {
            text.setTypeface(medium);
            text.setTextSize(16);
            wide = text.measureText(rest) + 60;
        }
        float tall = live.size() * row + parked.size() * low + (quiet > 0 ? 44 : 0) + (pill ? 0 : 12);
        RectF box = new RectF(right - wide, top, right, top + tall);
        taken.add(new RectF(box));
        if (!draw) return box.bottom + 12;
        panel(c, box, pill ? 22 : 28);
        float x = box.left + 22, y = top + (pill ? 0 : 6);
        for (final Tracker.Watch t : live) {
            boolean on = tracker.followed != null && t.plane == tracker.followed;
            RectF area = new RectF(box.left + 6, y, box.right - 6, y + row);
            if (on || held(area.centerX(), area.centerY())) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(on ? tint : 0x33ffffff);
                c.drawRoundRect(area, 22, 22, paint);
            }
            String flight = t.shows() && t.trip == null ? tracker.livery.flight(t.plane) : "", lands = tracker.lands(t), state = !lands.isEmpty() ? lands : on && !t.carried ? "Following" : t.state(tracker.followed, tracker.airports);
            String called = fit(prefs.called(t.tail), 18, medium, box.right - (on ? 22 : 38) - x - asideWide(state, 14, regular) - 12);
            say(c, called, x, y + 30, 18, on ? INK : TEXT, medium);
            float number = x + text.measureText(called) + 10;
            if (!flight.isEmpty() && number + measure(flight, 15, regular) + asideWide(state, 14, regular) + 14 < box.right - (on ? 22 : 38)) say(c, flight, number, y + 29.5f, 15, on ? INK : SOFT, regular);
            aside(c, state, box.right - (on ? 22 : 38), y + 29, 14, on ? INK : SOFT, regular);
            if (!on) {
                chevron(c, box.right - 24, y + row / 2);
                buttons.add(new Button(area, () -> { t.skip = false; tracker.follow(t.plane); }));
            }
            y += row;
        }
        for (final Tracker.Watch t : parked) {
            RectF area = new RectF(box.left + 6, y, box.right - 6, y + low);
            boolean on = t.trip == null && t.tail.equals(log);
            if (on || t.trip == null && held(area.centerX(), area.centerY())) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x33ffffff);
                c.drawRoundRect(area, 18, 18, paint);
            }
            String where = tracker.parked(t, true);
            say(c, fit(prefs.called(t.tail), 16, medium, box.right - 22 - x - asideWide(where, 14, regular) - 12), x, y + 26, 16, TEXT, medium);
            aside(c, where, box.right - 22, y + 25.5f, 14, SOFT, regular);
            buttons.add(new Button(area, t.trip != null ? actions::openWatching : () -> { if (on) closeLog(); else openLog(t.tail); }));
            y += low;
        }
        if (quiet > 0) {
            if (pill) dot(c, x + 2, y + 22, SOFT);
            say(c, rest, x + (pill ? 18 : 0), y + 28, pill ? 16 : 14, pill ? TEXT : SOFT, pill ? medium : regular);
            buttons.add(new Button(new RectF(box.left, y, box.right, y + 48), actions::openWatching));
        }
        return box.bottom + 12;
    }

    /** The watched airports, with how many are on the way to each. */
    private void airportList(Canvas c, float top, boolean draw) {
        if (tracker.boards.isEmpty()) return;
        float row = 48, right = w - 22;
        RectF box = new RectF(right - 270, top, right, top + tracker.boards.size() * row + 12);
        taken.add(new RectF(box));
        if (!draw) return;
        panel(c, box, 28);
        float y = top + 6;
        for (final Board b : tracker.boards) {
            boolean on = b == tracker.open;
            RectF area = new RectF(box.left + 6, y, box.right - 6, y + row);
            if (on || held(area.centerX(), area.centerY())) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(on ? 0xffffffff : 0x33ffffff);
                c.drawRoundRect(area, 22, 22, paint);
            }
            say(c, b.airport.shown(), box.left + 22, y + 30, 18, on ? INK : TEXT, medium);
            int in = b.count(Board.COMING) + b.count(Board.LANDING), out = b.count(Board.LEFT);
            text.setTextAlign(Paint.Align.RIGHT);
            say(c, in == 0 && out == 0 ? "Quiet" : in + " in \u00b7 " + out + " out", box.right - (on ? 22 : 38), y + 29, 14, on ? INK : SOFT, regular);
            text.setTextAlign(Paint.Align.LEFT);
            if (!on) chevron(c, box.right - 24, y + row / 2);
            buttons.add(new Button(area, () -> { if (on) closeAirport(); else visit(b.airport, true); }));
            y += row;
        }
    }

    private void chevron(Canvas c, float x, float y) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(2.2f);
        paint.setColor(SOFT);
        c.drawLine(x - 4, y - 6, x + 2, y, paint);
        c.drawLine(x + 2, y, x - 4, y + 6, paint);
    }

    private void cross(Canvas c, float bx, float by, Runnable action) { cross(c, bx, by, false, action); }

    /** white: what it is on. */
    void cross(Canvas c, float bx, float by, boolean white, Runnable action) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(white ? held(bx, by) ? 0x33000000 : 0x14000000 : held(bx, by) ? 0x66ffffff : 0x33ffffff);
        c.drawCircle(bx, by, 18, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(2.2f);
        paint.setColor(white ? INK : TEXT);
        c.drawLine(bx - 5.5f, by - 5.5f, bx + 5.5f, by + 5.5f, paint);
        c.drawLine(bx + 5.5f, by - 5.5f, bx - 5.5f, by + 5.5f, paint);
        buttons.add(new Button(new RectF(bx - 30, by - 30, bx + 30, by + 30), action));
    }

    /** A loudspeaker that shows whether it is on, and turns it on or off. */
    void speaker(Canvas c, float bx, float by, boolean on, Runnable action) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(held(bx, by) ? 0x66ffffff : 0x33ffffff);
        c.drawCircle(bx, by, 24, paint);
        paint.setColor(on ? TEXT : SOFT);
        Path p = new Path();
        p.moveTo(bx - 12, by - 4); p.lineTo(bx - 7, by - 4); p.lineTo(bx, by - 10); p.lineTo(bx, by + 10); p.lineTo(bx - 7, by + 4); p.lineTo(bx - 12, by + 4);
        p.close();
        c.drawPath(p, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(2.2f);
        if (on) {
            c.drawArc(new RectF(bx - 4, by - 5.5f, bx + 7, by + 5.5f), -50, 100, false, paint);
            c.drawArc(new RectF(bx - 8.5f, by - 10.5f, bx + 12.5f, by + 10.5f), -50, 100, false, paint);
        } else {
            c.drawLine(bx + 5, by - 4, bx + 13, by + 4, paint);
            c.drawLine(bx + 13, by - 4, bx + 5, by + 4, paint);
        }
        buttons.add(new Button(new RectF(bx - 32, by - 32, bx + 32, by + 32), action));
    }

    /** What is landing at an airport, and what has just left. */
    private void airportCard(Canvas c, final Board b, boolean draw) {
        List<Board.Move> in = b.list(true), out = b.list(false);
        int most = w > h ? 4 : 6, ins = Math.min(most, in.size()), outs = Math.min(most - 1, out.size());
        float row = 38, wide = Math.min(404, w - 44), left = 22;
        float tall = 88 + 56 + 30 + Math.max(1, ins) * row + 14 + 30 + Math.max(1, outs) * row + 84, top = h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        taken.add(new RectF(box));
        if (!draw) return;
        panel(c, box, 36);
        final Airports.Airport a = b.airport;
        float x = left + 24, inner = wide - 48, y = top + 88;
        say(c, a.shown(), x, top + 53, 34, TEXT, medium);
        float after = x + text.measureText(a.shown()) + 12;
        say(c, fit(a.place, 18, regular, left + wide - 66 - after), after, top + 52, 18, SOFT, regular);
        cross(c, left + wide - 40, top + 40, this::closeAirport);
        String[] sky = tracker.reports.of(a, prefs.miles);
        long measured = tracker.reports.at(a);
        String told = measured == 0 ? "" : prefs.time(measured, a.zone());
        aside(c, told, x + inner, y + 9, 14, SOFT, regular);
        say(c, fit(sky[0], measured == 0 ? 15 : 17, measured == 0 ? regular : medium, inner - asideWide(told, 14, regular) - 12), x, y + 9, measured == 0 ? 15 : 17, measured == 0 ? SOFT : TEXT, measured == 0 ? regular : medium);
        say(c, fit(sky[1], 14, regular, inner), x, y + 31, 14, SOFT, regular);
        y += 56;
        int coming = b.count(Board.COMING) + b.count(Board.LANDING);
        y = moves(c, "Arriving", coming == 0 ? "" : coming + " on the way", b.routes == null ? "Looking for flights\u2026" : "Nothing on the way in", in, a.zone(), ins, x, y, inner, row) + 14;
        moves(c, "Just left", out.isEmpty() ? "" : out.size() + " in 20 minutes", "Nothing in the last 20 minutes", out, a.zone(), outs, x, y, inner, row);

        float by = top + tall - 72;
        final boolean watched = tracker.watchesAirport(a.code);
        RectF one = new RectF(x, by, visiting ? x + inner : x + inner / 2 - 5, by + 50);
        textButton(c, watched ? "Watching" : visiting ? "Watch this airport" : "Watch", one, !watched, () -> {
            if (!watched && prefs.airports.size() >= Prefs.MAX_AIRPORTS) {
                message("Already watching " + Prefs.MAX_AIRPORTS + " airports", "Remove one in Settings, under Aircraft", false);
                return;
            }
            if (watched) prefs.airports.remove(a.code); else prefs.airports.add(a.code);
            prefs.save();
            tracker.airportsChanged();
            if (watched) tracker.unwatched("A" + a.code); else visit(a, true);
            message(watched ? "No longer watching " + a.shown() : "Watching " + a.shown(),
                    watched ? "It is off the list" : prefs.airportAlerts ? "Landings and departures will show up here" : "Notifications are off in settings", false);
        });
        if (!visiting) textButton(c, "Go there", new RectF(x + inner / 2 + 5, by, x + inner, by + 50), false, () -> visit(a, true));
    }

    private float moves(Canvas c, String title, String count, String none, List<Board.Move> list, Times.Zone zone, int n, float x, float y, float wide, float row) {
        say(c, title, x, y + 14, 16, TEXT, medium);
        text.setTextAlign(Paint.Align.RIGHT);
        say(c, count, x + wide, y + 14, 14, SOFT, regular);
        text.setTextAlign(Paint.Align.LEFT);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(LINE);
        c.drawRect(x, y + 24, x + wide, y + 25, paint);
        y += 30;
        if (n == 0) say(c, none, x, y + 24, 15, SOFT, regular);
        for (int i = 0; i < n; i++, y += row) {
            final Board.Move m = list.get(i);
            final Plane p = m.plane;
            RectF area = new RectF(x - 12, y, x + wide + 12, y + row);
            if (held(area.centerX(), area.centerY())) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x33ffffff);
                c.drawRoundRect(area, 16, 16, paint);
            }
            boolean over = m.state == Board.LANDED;
            dot(c, x + 5, y + 19, over || p.down() ? 0xffb4bcc8 : Plane.altitudeColor(p.altFt));
            say(c, m.name, x + 20, y + 25, 16, TEXT, medium);
            float from = x + 20 + text.measureText(m.name) + 10;
            String when = m.state == Board.COMING ? prefs.distance(m.km) : m.state == Board.LANDING ? "Landing now" : prefs.time(m.clock, zone);
            if (over) when = "Landed " + when;
            Typeface face = m.state == Board.LANDING ? medium : regular;
            aside(c, when, x + wide, y + 25, 15, m.state == Board.LANDING ? TEXT : SOFT, face);
            float room = x + wide - asideWide(when, 15, face) - 12 - from;
            String far = !m.place.isEmpty() ? (m.state == Board.LEFT ? "to " : "from ") + m.place : calm(p.desc.isEmpty() ? p.type : p.desc);
            say(c, fit(far, 14, regular, room), from, y + 25, 14, SOFT, regular);
            if (tracker.planes.get(m.hex) == p) buttons.add(new Button(area, () -> look(p)));
        }
        return n == 0 ? y + row : y;
    }

    private void dot(Canvas c, float x, float y, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawCircle(x, y, 5, paint);
    }

    /**
     * Appear with a touch and leave again, so the resting map stays clean. Beside the lists on the right when those reach down
     * here. Until 1.14.0 minus was at w - 50, h - 146. It was moved because one real frame felt no touch at that spot, which
     * turned out to be its screen protector coming off.
     */
    private void zoomButtons(Canvas c) {
        if (SystemClock.uptimeMillis() - touchedAt > 8000) return;
        float x = w - 50, y = h - 308;
        for (RectF r : hud) if (r.left > w / 2 - 60 && r.top < y && r.bottom > y - 40) x = w - 334;
        for (int i = 0; i < 2; i++) {
            final int by = i == 0 ? 1 : -1;
            roundButton(c, x, y + i * 68, () -> step(by));
            paint.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(x - 9, y + i * 68, x + 9, y + i * 68, paint);
            if (i == 0) c.drawLine(x, y - 9, x, y + 9, paint);
        }
    }

    void textButton(Canvas c, String label, RectF r, boolean strong, Runnable action) {
        paint.setStyle(Paint.Style.FILL);
        boolean down = held(r.centerX(), r.centerY());
        paint.setColor(strong ? tint : down ? 0x66ffffff : 0x33ffffff);
        c.drawRoundRect(r, r.height() / 2, r.height() / 2, paint);
        if (strong && down) { paint.setColor(0x66ffffff); c.drawRoundRect(r, r.height() / 2, r.height() / 2, paint); }
        text.setTextAlign(Paint.Align.CENTER);
        say(c, label, r.centerX(), r.centerY() + (r.height() > 50 ? 7 : 5.5f), r.height() > 50 ? 20 : 16, strong ? INK : TEXT, medium);
        text.setTextAlign(Paint.Align.LEFT);
        buttons.add(new Button(new RectF(r.left - 4, r.top - 8, r.right + 4, r.bottom + 8), action));
    }

    private Route noted;  // Which one the note is for.
    private String note = "";
    private Track troubled;  // Whose emergency the line below is about.
    private double troubledAt;
    private Route troubledOn;
    private String trouble = "";

    /** What the path of one with an emergency shows, or "". */
    private String trouble(Plane p, Track track, Route route) {
        if (track == null || !p.urgent() || tracker.estimated(p)) return "";
        if (track != troubled || track.lastT != troubledAt || route != troubledOn) {
            troubled = track; troubledAt = track.lastT; troubledOn = route;
            trouble = Trouble.seen(track.fixes, route, track.alarmAt);
        }
        return trouble;
    }

    private static final int PICTURE = 14;  // So much more than the picture the card grows by: the words below have some room above them already.

    private void card(Canvas c, final Plane p, boolean draw) {
        final Track track = tracker.path(p);
        boolean chart = track != null && track.fixes.size() > 4;
        final Route route = tracker.route(p);
        boolean ways = route != null && (route.from != null || route.to != null);
        if (route != noted) { noted = route; note = !ways ? "" : route.note(t -> clockTime(t, route.to)); }
        // When it is due where it was going says little in an emergency, so what it does now takes that line.
        String trouble = trouble(p, track, route), note = !trouble.isEmpty() && (route == null || !route.odd()) ? "" : this.note;
        int cut = note.lastIndexOf(" \u00b7 ");  // With two times in it, how late it usually is goes on a line of its own.
        String below = cut > 0 && measure(note, 15, medium) > Math.min(404, w - 44) - 48 ? note.substring(cut + 3) : null;
        final List<GoArounds.One> rounds = tracker.goArounds(p);
        final String around = GoArounds.note(rounds, t -> roundTime(rounds.get(rounds.size() - 1)));
        final String[] twice = measure(around, 15, medium) > Math.min(404, w - 44) - 48 ? Times.halves(around) : new String[] {around, null};
        float wide = Math.min(404, w - 44), tall = (chart ? 324 : 252) + (p.urgent() ? 46 : 0) + (ways ? 92 : 0) + (note.isEmpty() ? 0 : below == null ? 26 : 46) + (around.isEmpty() ? 0 : twice[1] == null ? 26 : 46) + (trouble.isEmpty() ? 0 : 26) + (tracker.estimated(p) ? 26 : 0), left = 22, top = h - tall - 40;
        // The card grows upwards for the side view, as far as the clock, so its buttons stay where they are.
        int stage = Stage.of(p, tracker.airports);
        Livery.Side view = tracker.livery.picture(p, Stage.down(stage), Stage.running(stage), Math.round(Scene.WIDE * PlaneScene.LONG * unit));
        // As on the cards of ships and trains, and like there some of its sky is left out when there is little room.
        float high = Math.min(Scene.HIGH, top - 168 - PICTURE), more = view == null || high < 84 ? 0 : high + PICTURE;
        RectF box = new RectF(left, top - more, left + wide, top + tall);
        taken.add(new RectF(box));
        if (!draw) return;
        panel(c, box, 36);
        if (view == null) air.soon(p, high, scene.dark(p.showLat, p.showLon, System.currentTimeMillis()));
        if (more > 0) {
            air.show(p, view);
            scene.show(air, left + (wide - Scene.WIDE) / 2, box.top + 18, Scene.HIGH - high);
        }
        final boolean following = p == tracker.followed;
        float x = left + 24, inner = wide - 48, y = top;
        if (p.urgent()) {
            rect.set(left + 12, y + 12, left + wide - 12, y + 50);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffd63a3a);
            c.drawRoundRect(rect, 24, 24, paint);
            say(c, p.drill ? "Practice. It has no emergency" : Trouble.reported(p.squawk, p.emergency), x, y + 37, 16, 0xffffffff, medium);
            text.setTextAlign(Paint.Align.RIGHT);
            say(c, track == null ? "" : Trouble.lasted(track.alarmAt, p.ground ? track.lastAirborne() : System.currentTimeMillis() / 1000.0), x + inner, y + 37, 16, 0xffffffff, medium);
            text.setTextAlign(Paint.Align.LEFT);
            y += 46;
        }
        String title = p.reg.isEmpty() ? p.label() : p.reg, nick = tracker.nickname(p);
        String flight = tracker.livery.flight(p);
        if (nick.isEmpty()) say(c, title, x, y + 53, 34, TEXT, medium);
        else {  // The number painted on it stays beside its nickname.
            float room = inner - (following ? 0 : 44) - measure(title, 18, regular) - 12;
            float size = Math.max(22, Math.min(34, 34 * room / measure(nick, 34, medium)));
            title = fit(nick, size, medium, room);
            say(c, title, x, y + 53, size, TEXT, medium);
        }
        float after = x + text.measureText(title) + 12;
        boolean fits = true;
        if (!nick.isEmpty()) {
            String number = p.reg.isEmpty() ? p.label() : p.reg;
            say(c, number, after, y + 52, 18, SOFT, regular);
            after += text.measureText(number) + 12;
            fits = after + measure(flight, 22, medium) <= x + inner - (following ? 0 : 44);
        }
        if (!flight.isEmpty() && fits) say(c, fit(flight, 22, medium, left + wide - 60 - after), after, y + 53, 22, tint, medium);
        else if (flight.isEmpty() && nick.isEmpty() && !p.callsign.isEmpty() && !p.callsign.equals(title)) say(c, fit(p.callsign, 18, regular, left + wide - 60 - after), after, y + 52, 18, SOFT, regular);
        if (!following) cross(c, left + wide - 40, y + 40, this::closePlane);
        String kind = p.desc.isEmpty() ? p.type.isEmpty() ? "Aircraft type not known" : p.type : calm(p.desc);
        String special = tracker.livery.special(p);
        if (!special.isEmpty()) kind += " \u00b7 " + special;
        String airline = tracker.airlines.get(p.callsign);
        String who = airline != null ? airline : calm(p.owner);
        say(c, fit(kind, 16, medium, inner), x, y + 80, 16, TEXT, medium);
        String away = prefs.distance(Geo.km(prefs.homeLat, prefs.homeLon, p.showLat, p.showLon)) + " from home";
        text.setTextAlign(Paint.Align.RIGHT);
        say(c, away, x + inner, y + 102, 15, SOFT, regular);
        float room = inner - text.measureText(away) - 16;
        text.setTextAlign(Paint.Align.LEFT);
        if (!flight.isEmpty()) {  // With what the pilots say on the radio. A long company name gives way to it.
            String radio = (who.isEmpty() ? "" : " \u00b7 ") + p.callsign;
            who = fit(who.replaceFirst(",? (Inc|Llc|Ltd|Corp|Co)\\.?$", ""), 15, regular, room - measure(radio, 15, regular)) + radio;
        }
        if (!who.isEmpty()) say(c, fit(who, 15, regular, room), x, y + 102, 15, SOFT, regular);

        if (ways) { route(c, route, x, y + 122, inner); y += 92; }
        if (!trouble.isEmpty()) {
            say(c, fit("On the map: " + trouble, 15, medium, inner), x, y + 119, 15, TEXT, medium);
            y += 26;
        }
        if (!note.isEmpty()) {
            say(c, fit(below == null ? note : note.substring(0, cut), 15, medium, inner), x, y + 119, 15, route.odd() ? 0xffffb84d : TEXT, medium);
            if (below != null) { say(c, fit(Character.toUpperCase(below.charAt(0)) + below.substring(1), 15, medium, inner), x, y + 139, 15, TEXT, medium); y += 20; }
            y += 26;
        }
        if (!around.isEmpty()) {
            say(c, fit(twice[0], 15, medium, inner), x, y + 119, 15, ROUND, medium);
            if (twice[1] != null) say(c, fit(twice[1], 15, medium, inner), x, y + 139, 15, ROUND, medium);
            y += twice[1] == null ? 26 : 46;
        }
        final boolean estimated = tracker.estimated(p);
        if (estimated) {
            say(c, "No signal since " + clockTime(System.currentTimeMillis() / 1000.0 - p.age(SystemClock.elapsedRealtime()) / 1000.0) + ", place estimated", x, y + 119, 15, 0xffffb84d, medium);
            y += 26;
        }
        String[] names = {estimated ? "Last altitude" : "Altitude", "Speed", "Heading", ""}, values = {
                tracker.taxiing(p) ? "Taxiing" : p.guessed ? "No signal" : p.rolls() ? "Landing" : p.down() ? "On ground" : Float.isNaN(p.altFt) ? "\u2013" : altitude(p) + " ft" + (estimated ? "" : climb(p)),
                Float.isNaN(p.speedKt) ? "\u2013" : prefs.miles ? Math.round(p.ktNow() * 1.15078f) + " mph" : Math.round(p.ktNow() * 1.852f) + " km/h",
                Float.isNaN(p.trackDeg) ? "\u2013" : Geo.compass(p.trackDeg), ""};
        if (chart) {
            long min = Math.max(0, (long) ((p.ground ? track.lastAirborne() : System.currentTimeMillis() / 1000.0) - track.start()) / 60);
            names[3] = track.fromTakeoff() ? p.ground ? "Flew for" : "In the air" : "Seen for";
            values[3] = min < 60 ? min + " min" : min / 60 + "h " + min % 60 + "m";
            altitudeChart(c, track.fixes, x, y + 184, inner, 52);
        }
        stats(c, names, values, x, y + 136, inner, chart ? 4 : 3);

        float by = top + tall - 72;
        final boolean watched = !p.reg.isEmpty() && prefs.watches(p.reg);
        float part = watched ? inner * 0.38f : inner / 2 - 5, rest = (inner - part - 20) / 2;
        RectF one = new RectF(x, by, x + part, by + 50), other = watched ? new RectF(x + part + 10, by, x + part + 10 + rest, by + 50) : new RectF(x + inner / 2 + 5, by, x + inner, by + 50);
        if (watched) textButton(c, "Flights", new RectF(x + inner - rest, by, x + inner, by + 50), false, () -> { for (String t : prefs.tails) if (Prefs.sameTail(t, p.reg)) { openLog(t); return; } });
        if (following && !tracker.touring) textButton(c, "Stop following", one, true, this::stopFollowing);  // One that the tour only visits can be followed too. The globe ends the tour.
        else textButton(c, "Follow", one, true, () -> tracker.follow(p));
        if (p.reg.isEmpty()) return;
        if (!watched && prefs.tails.size() >= Prefs.MAX_TAILS) return;
        textButton(c, watched ? "Watching" : "Watch this tail", other, false, () -> {
            if (watched) {
                for (int i = prefs.tails.size() - 1; i >= 0; i--) if (Prefs.sameTail(prefs.tails.get(i), p.reg)) prefs.tails.remove(i);
            } else prefs.tails.add(p.reg);
            prefs.save();
            tracker.tailsChanged();
            if (!watched && tracker.onTour() && p.airborne()) tracker.follow(p);  // Whether it is where the tour is or another one: the tour doesn't take the map from it now.
            message(watched ? "No longer watching " + p.reg : "Watching for " + p.reg,
                    watched ? "Its flights won't be followed automatically" : "The map will follow it whenever it flies", false);
        });
    }

    /** Departure on the left, arrival on the right, and how far along it is in between. Unknown ends are left out. */
    private void route(Canvas c, Route r, float x, float y, float wide) {
        float left = x, right = x + wide, half = wide / 2 - 14;
        if (r.from != null) {
            String when = r.tookOff > 0 ? clockTime(r.tookOff, r.from) : "";
            say(c, when.isEmpty() ? "From" : "Left " + when, x, y + 10, 14, SOFT, regular);
            say(c, r.from.shown(), x, y + 42, 32, TEXT, medium);
            left += text.measureText(r.from.shown()) + 16;
            say(c, fit(r.from.place, 14, regular, half), x, y + 63, 14, SOFT, regular);
        }
        if (r.to != null) {
            text.setTextAlign(Paint.Align.RIGHT);
            say(c, r.kind == Route.LANDED ? r.guess ? "Probably near" : "Landed at" : r.kind == Route.LANDING ? "Landing at" : "To", x + wide, y + 10, 14, r.kind == Route.LIKELY ? SOFT : tint, regular);
            say(c, r.to.shown(), x + wide, y + 42, 32, r.kind == Route.LIKELY ? 0xffe4e8e7 : TEXT, medium);
            right -= text.measureText(r.to.shown()) + 16;
            say(c, fit(r.to.place, 14, regular, half), x + wide, y + 63, 14, SOFT, regular);
            text.setTextAlign(Paint.Align.LEFT);
        }
        if (r.from == null || r.to == null || right - left < 60) return;
        float mid = y + 31, at = Math.max(left + 14, Math.min(right - 14, left + (float) r.gone * (right - left)));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(4);
        paint.setColor(0x4dffffff);
        c.drawLine(at + 16, mid, right, mid, paint);
        paint.setColor(tint);
        if (at - 14 > left) c.drawLine(left, mid, at - 14, mid, paint);
        paint.setStyle(Paint.Style.FILL);
        c.save();
        c.translate(at, mid);
        c.drawPath(jet, paint);
        c.restore();
    }

    /** Side by side with even gaps, a little smaller when the numbers are long. */
    private void stats(Canvas c, String[] names, String[] values, float x, float y, float wide, int n) {
        float size = 20, gap;
        float[] widths = new float[n];
        while (true) {
            float sum = 0;
            for (int i = 0; i < n; i++) sum += widths[i] = Math.max(measure(names[i], 14, regular), measure(values[i], size, medium));
            gap = (wide - sum) / (n - 1);
            if (gap >= 14 || size <= 15) break;
            size--;
        }
        gap = Math.min(gap, 60);
        for (int i = 0; i < n; i++) {
            say(c, names[i], x, y, 14, SOFT, regular);
            say(c, values[i], x, y + 25, size, i == 0 ? tint : TEXT, medium);
            x += widths[i] + gap;
        }
    }

    /** "UNITED AIRLINES INC" shouts; "United Airlines Inc" doesn't. Codes such as ERJ-170 stay as they are. */
    static String calm(String s) {
        StringBuilder out = new StringBuilder();
        for (String word : s.split(" ")) {
            boolean plain = word.matches("[A-Z]{4,}") || word.equals("INC") || word.equals("AIR") || word.equals("JET");
            out.append(out.length() > 0 ? " " : "").append(plain ? word.charAt(0) + word.substring(1).toLowerCase(Locale.US) : word);
        }
        return out.toString();
    }

    private void altitudeChart(Canvas c, List<Track.Fix> f, float x, float y, float wide, float tall) {
        double t0 = f.get(0).t, span = Math.max(60, f.get(f.size() - 1).t - t0);
        float top = 5000;
        for (Track.Fix k : f) if (k.alt > top) top = k.alt;
        Path line = new Path(), area = new Path();
        boolean started = false;
        float px = 0;
        int step = Math.max(1, f.size() / 220);
        for (int i = 0; i < f.size(); i += step) {
            Track.Fix k = f.get(i);
            if (Float.isNaN(k.alt)) continue;
            px = x + (float) ((k.t - t0) / span) * wide;
            float py = y + tall - k.alt / top * (tall - 6);
            if (!started) { line.moveTo(px, py); area.moveTo(px, y + tall); area.lineTo(px, py); started = true; }
            else { line.lineTo(px, py); area.lineTo(px, py); }
        }
        if (!started) return;
        area.lineTo(px, y + tall);
        area.close();
        paint.setStyle(Paint.Style.FILL);
        // Colored like the path on the map: the height on the chart is the altitude.
        int[] colors = new int[6], faint = new int[6];
        for (int i = 0; i < 6; i++) { colors[i] = Plane.altitudeColor(top * (5 - i) / 5); faint[i] = (colors[i] & 0xffffff) | ((0x60 - i * 0x0e) << 24); }
        paint.setColor(0xffffffff);
        paint.setShader(new LinearGradient(0, y + 6, 0, y + tall, faint, null, Shader.TileMode.CLAMP));
        c.drawPath(area, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.4f);
        paint.setShader(new LinearGradient(0, y + 6, 0, y + tall, colors, null, Shader.TileMode.CLAMP));
        c.drawPath(line, paint);
        paint.setShader(null);
        paint.setStrokeWidth(1);
        paint.setColor(LINE);
        c.drawLine(x, y + tall, x + wide, y + tall, paint);
    }

    private boolean online;  // For the welcome only.
    private long onlineAt;

    private void welcome(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x66000000);
        c.drawRect(0, 0, w, h, paint);
        text.setTextAlign(Paint.Align.CENTER);
        float y = h / 2 - 90;
        say(c, "Flight Frame", w / 2, y, 64, 0xffffffff, light);
        say(c, "Live aircraft over your home", w / 2, y + 42, 21, 0xffe4e8e7, regular);
        text.setTextAlign(Paint.Align.LEFT);
        long now = SystemClock.uptimeMillis();
        if (onlineAt == 0 || now - onlineAt > 2000) { onlineAt = now; online = Wifi.connected(getContext()); }
        // Finding the place needs the internet, so Wi-Fi comes first.
        RectF left = new RectF(w / 2 - 270, y + 88, w / 2 - 10, y + 144), right = new RectF(w / 2 + 10, y + 88, w / 2 + 270, y + 144);
        textButton(c, "Set up Wi-Fi", online ? right : left, !online, actions::openWifi);
        textButton(c, "Set your location", online ? left : right, online, actions::openSettings);
        text.setTextAlign(Paint.Align.CENTER);
        if (!online) say(c, "This frame isn't on Wi-Fi yet", w / 2, y + 182, 17, 0xffe4e8e7, regular);
        say(c, "NASA Blue Marble  \u00b7  Natural Earth", w / 2, h - 22, 11, 0xb3ffffff, regular);
        text.setTextAlign(Paint.Align.LEFT);
    }

    private void legend(Canvas c) {
        float wide = 230, x = w - wide - 26, y = h - 50;
        if (prefs.planes) mark(c, "altitudes", x + wide / 2, y + 2.5f, wide / 2 + 1, 3.5f, on -> {
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 46; i++) {
                paint.setColor(Plane.altitudeColor(i / 45f * 40000));
                on.drawRect((i - 23) * wide / 46, -2.5f, (i - 22) * wide / 46 + 0.5f, 2.5f, paint);
            }
        });
        even = false;
        text.setShadowLayer(3, 0, 0, 0xe6000000);
        String[] marks = {"0", "10k", "20k", "30k", "40k ft"};
        for (int i = 0; prefs.planes && i < 5; i++) {
            text.setTextAlign(i == 0 ? Paint.Align.LEFT : i == 4 ? Paint.Align.RIGHT : Paint.Align.CENTER);
            say(c, marks[i], x + wide * i / 4f, y - 7, 12, 0xffe4e8e7, regular);
        }
        text.setTextAlign(Paint.Align.LEFT);

        double kmPx = Geo.kmPerPx(centerLat(), zoom), per = prefs.miles ? 1.609344 : 1;
        double[] steps = {0.5, 1, 2, 5, 10, 20, 50, 100, 200, 500, 1000};
        double pick = steps[0];
        for (double s : steps) if (s * per / kmPx <= 130) pick = s;
        float len = (float) (pick * per / kmPx), sx = prefs.planes ? x - 34 - len : w - 26 - len;
        if (w > h && round() == 0) {  // One scale can't be right all over a globe.
            paint.setColor(0xffe4e8e7);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f);
            c.drawLine(sx, y + 4, sx + len, y + 4, paint);
            c.drawLine(sx, y - 1, sx, y + 4, paint);
            c.drawLine(sx + len, y - 1, sx + len, y + 4, paint);
            say(c, (pick < 1 ? "0.5" : String.valueOf((int) pick)) + (prefs.miles ? " mi" : " km"), sx, y - 7, 12, 0xffe4e8e7, regular);
        }
        text.setTextAlign(Paint.Align.RIGHT);
        int z = Math.round(zoom);
        String day = !dayShown && z <= Tiles.LIGHTS_Z ? "" : z <= 4 ? "NASA Blue Marble" : "Sentinel-2 cloudless 2020 by EOX (s2maps.eu), modified Copernicus Sentinel data";
        for (Tiles.Tile t : sharpTiles) if (t != null) { day += ", USGS The National Map"; break; }
        String radar = prefs.weather ? weather.credit() : "", sky = prefs.clouds ? clouds.credit() : "";
        if (!sky.isEmpty() && !sky.equals(radar)) radar += (radar.isEmpty() ? "" : ", ") + sky;
        String live = (prefs.planes ? ", adsb.fi, adsb.lol, FreeFlightMap" : "") + (radar.isEmpty() ? "" : ", " + radar) + (prefs.planes && tracker.wideView ? ", OpenSky Network" : "") + railway.credit() + subway.credit() + roads.credit() + space.credit() + harbor.credit();
        String credit = (live.isEmpty() ? "" : live.substring(2) + "  \u00b7  ") + (nightShown ? "NASA Black Marble" + (day.isEmpty() ? "" : ", ") : "") + day
                + (round() > 0 ? "  \u00b7  Natural Earth" + (harbor.on() ? ", \u00a9 OpenStreetMap contributors" : "") : "  \u00b7  \u00a9 OpenStreetMap, OpenMapTiles, OpenFreeMap");
        text.setTypeface(regular);
        text.setTextSize(10.5f);
        space(credit);
        int cut = text.measureText(credit) > w - 52 ? credit.indexOf("  \u00b7  ") : -1;  // Upright, one line is too short.
        if (cut > 0) {
            say(c, credit.substring(0, cut), w - 26, h - 20, 10.5f, 0xccffffff, regular);
            credit = credit.substring(cut + 5);
        }
        say(c, credit, w - 26, cut > 0 ? h - 6 : h - 18, 10.5f, 0xccffffff, regular);
        text.setTextAlign(Paint.Align.LEFT);
        text.clearShadowLayer();
        even = true;
    }

    private float messageBottom;  // When it has arrived.

    private boolean drawMessage(Canvas c, long now) {
        long age = now - messageAt, stay = stay();
        if (messageTitle == null || age > stay) return false;
        float in = Math.min(1, age / 350f), out = Math.min(1, (stay - age) / 350f), k = Math.min(in, out);
        k = 1 - (1 - k) * (1 - k);
        text.setTypeface(medium);
        text.setTextSize(22);
        float wide = text.measureText(messageTitle);
        text.setTypeface(regular);
        text.setTextSize(15);
        wide = Math.max(wide, text.measureText(messageDetail)) + 64;
        float from = 22, upTo = w - 22;
        if (w > h && cornerAt > w / 2) {  // Between the clock and the round buttons, as near to the middle as it fits.
            upTo = cornerAt - 14;
            for (RectF r : hud) if (r.left < 30 && r.top < 30) from = r.right + 14;
        }
        float room = upTo - from;
        wide = Math.min(room, wide);
        float mid = Math.max(from + wide / 2, Math.min(upTo - wide / 2, w / 2f));
        float rest = w > h ? 26 : 158;  // Upright, the clock and the watch list are in the way of the top edge.
        if (w < h) for (RectF r : hud) if (r.top < h / 3) rest = Math.max(rest, r.bottom + 16);
        float top = rest - (1 - k) * (rest + 84);
        rect.set(mid - wide / 2, top, mid + wide / 2, top + 76);
        messageBottom = rest + 76;
        pane(rect, 28);
        final Airports.Airport to = messageAirport;
        if (to != null) buttons.add(new Button(new RectF(rect), () -> { messageTitle = null; visit(to, true); }));
        if (messageSanta) buttons.add(new Button(new RectF(rect), () -> { messageTitle = null; tracker.followSanta(); }));
        final String port = messagePort;
        if (!port.isEmpty()) buttons.add(new Button(new RectF(rect), () -> { messageTitle = null; if (harbor.port("D" + port) != null) pick("D" + port); }));
        final String platform = messageStation;
        if (!platform.isEmpty()) buttons.add(new Button(new RectF(rect), () -> { messageTitle = null; pick(platform); }));
        if (to == null && port.isEmpty() && platform.isEmpty() && !messageSanta && messageGuest.isEmpty() && messagePlane == null) buttons.add(new Button(new RectF(rect), () -> messageTitle = null, false));
        final String guest = messageGuest;
        if (!guest.isEmpty()) buttons.add(new Button(new RectF(rect), () -> { messageTitle = null; space.open(guest); }));
        final Plane it = messagePlane;
        if (it != null) buttons.add(new Button(new RectF(rect), () -> {
            messageTitle = null;
            if (tracker.planes.get(it.hex) != it) message("It is out of range now", "The map can't show it any more", false);
            else if (tracker.followed == null || tracker.touring) tracker.follow(it);
            else look(it);  // Closing its card leads back to the followed one.
        }));
        text.setTextAlign(Paint.Align.CENTER);
        say(c, fit(messageTitle, 22, medium, wide - 32), mid, top + 34, 22, messageImportant ? tint : TEXT, medium);
        say(c, fit(messageDetail, 15, regular, wide - 32), mid, top + 58, 15, SOFT, regular);
        text.setTextAlign(Paint.Align.LEFT);
        return age < 400 || stay - age < 400;
    }
}
