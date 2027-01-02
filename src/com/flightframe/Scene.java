package com.flightframe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import java.util.Locale;

/**
 * The moving picture on the card of an aircraft, a rocket, a crew on its way home, a space station, a cruise ship or a train, and the clock or speed under it. A small
 * view of its own over the card: only this is drawn again twelve times a second, and once a second while nothing moves.
 */
final class Scene extends View {
    static final int WIDE = 368, HIGH = 218, TALL = HIGH + 62;  // The picture, and with the clock below it.
    private static final int W = WIDE, H = HIGH;
    private final MapView m;
    private final RocketArt art = new RocketArt();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path room = new Path(), cut = new Path();
    private final Sun sun = new Sun();
    private final Runnable again = this::invalidate;
    private Launch launch;
    private Homecoming home;
    private Orbit orbit;
    private Ship ship;
    private Ship.Place place;
    private final SeaArt sea = new SeaArt();
    private final ScenicArt scenic = new ScenicArt();
    private final Skies skies = new Skies();
    private android.graphics.Bitmap hull, windows, land, glow;  // Of a ship at a place worth seeing, and that place with its lit windows.
    private Scenic.Scene sight;
    private String shown = "";  // The ship whose picture was whole once, and since when. Until then its place stays empty.
    private long shownAt;
    boolean wanted;
    private float less;  // So much of the sky above a ship is left out, to have room for more below.

    Scene(Context context, MapView m) {
        super(context);
        this.m = m;
        setVisibility(INVISIBLE);
        room.addRoundRect(new RectF(0, 0, W, H), 22, 22, Path.Direction.CW);
        text.setFontFeatureSettings("tnum");
    }

    void show(Launch l, Homecoming h, Orbit o, float left, float top) {
        wanted = true;
        launch = l; home = h; orbit = o; ship = null; train = null; less = 0; shown = ""; land();
        put(l != null ? l : h != null ? h : o, left, top);
    }

    private RailScene rail;
    private Train train;
    private String[] said;

    /** said: what stands under it, large and then two small lines. */
    void show(RailScene r, Train t, String[] said, float left, float top, float less) {
        wanted = true;
        launch = null; home = null; orbit = null; ship = null; shown = "";
        if (tube != null) unrail();
        rail = r; train = t; this.said = said; this.less = less;
        land();
        put(t, left, top);
    }

    private MetroScene tube;

    /** The same for a subway train. of: its id, as the train itself is another object after every report. */
    void show(MetroScene with, String of, String[] said, float left, float top, float less) {
        wanted = true;
        launch = null; home = null; orbit = null; ship = null; shown = "";
        land();
        if (rail != null) unrail();
        tube = with; this.said = said; this.less = less;
        put(of, left, top);
    }

    private PlaneScene plane;

    /** Nothing stands under it: an aircraft's card has its speed in a row below. */
    void show(PlaneScene with, float left, float top, float less) {
        wanted = true;
        launch = null; home = null; orbit = null; ship = null; train = null; shown = "";
        unrail();
        plane = with; this.less = less;
        put(with.of, left, top);
    }

    private void land() { if (plane != null) { plane.close(); plane = null; } }

    void show(Ship s, Ship.Place p, android.graphics.Bitmap side, android.graphics.Bitmap lit, android.graphics.Bitmap shore, android.graphics.Bitmap lamps, boolean ready, float left, float top, float less) {
        wanted = true;
        launch = null; home = null; orbit = null; train = null;
        ship = s; place = p;
        land();
        unrail();
        this.less = less;
        sea.side(side, lit, shore, lamps);
        hull = side; windows = lit;
        if (ready && !s.id().equals(shown)) { shown = s.id(); shownAt = SystemClock.uptimeMillis(); }
        put(s, left, top);
    }

    /** The place worth seeing where that ship is, and its drawing, or null for both. Before show(). */
    void sight(Scenic.Scene s, android.graphics.Bitmap drawing, android.graphics.Bitmap lit) { sight = s; land = drawing; glow = lit; }

    void boats(android.graphics.Bitmap tender, android.graphics.Bitmap pontoon) { sea.boats(tender, pontoon); }

    /** Nothing to show for now. */
    void rest() { shown = ""; wrote = ""; written = null; whose = null; due = 0; setVisibility(INVISIBLE); unrail(); land(); }

    /** The train's card made way for another one: its large pictures go. */
    private void unrail() {
        if (rail != null) { rail.close(); rail = null; train = null; }
        if (tube != null) { tube.close(); tube = null; }
    }

    // The card below it is painted beside the main thread, which can take a second when there is much to do. Until it is there, a new picture
    // isn't shown, and one that moves stays: it would lie on the card of the one before.
    private static final int NEXT = Integer.MAX_VALUE;
    private Object whose;
    private float toX, toY;
    private boolean blank;
    private int due;  // The board with its card, 0 when that is on the screen, NEXT when it is being drawn.

    private void put(Object of, float left, float top) {
        boolean other = !of.equals(whose), moved = left != toX || top != toY;
        whose = of; toX = left; toY = top;
        if (other) blank = true;
        if (other || moved) due = NEXT;
        if (due > 0 && !m.boarded()) come();
        setVisibility(VISIBLE);
        invalidate();
    }

    /** The card that was just drawn is on this board. */
    void on(int board) { if (due == NEXT) due = board; }

    /** So many boards are on the screen: whether the picture can come now, with come(). */
    boolean ready(int boards) { return due > 0 && due <= boards; }

    void come() {
        if (due == NEXT && m.boarded()) return;  // Another one meanwhile.
        due = 0; blank = false;
        setTranslationX(toX * m.unit);
        setTranslationY(toY * m.unit);
        invalidate();
    }

    @Override protected void onMeasure(int wide, int tall) {
        float k = Math.min(MeasureSpec.getSize(wide), MeasureSpec.getSize(tall)) / 800f;  // As for the map's other small views.
        setMeasuredDimension((int) Math.ceil(WIDE * k), (int) Math.ceil(TALL * k));
    }

    /** "4:32", or "1:04:32". */
    static String clock(double seconds) {
        long s = Math.max(0, (long) Math.floor(seconds + 0.001));
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private String speed(double kmPerSecond) { return String.format(Locale.US, "%,d %s", Math.round(kmPerSecond * 3600 / (m.prefs.miles ? 1.609344 : 1) / 10) * 10, m.prefs.miles ? "mph" : "km/h"); }

    /** Of a time with the frame's own beside it only the first is written: there is no room, and the list on the card has both. */
    private void words(Canvas c, String big, String one, String two) {
        String all = big + '\n' + one + '\n' + two;
        if (!all.equals(wrote)) { wrote = all; written = null; write(c, big, one, two); return; }
        // The same as in the picture before, as nearly always: measuring and writing it twelve times a second took as long as the sea.
        if (written == null) {
            written = android.graphics.Bitmap.createBitmap((int) Math.ceil(WIDE * m.unit), (int) Math.ceil((TALL - H) * m.unit), android.graphics.Bitmap.Config.ARGB_8888);
            Canvas on = new Canvas(written);
            on.scale(m.unit, m.unit);
            on.translate(0, -H);
            write(on, big, one, two);
        }
        c.save();
        c.translate(0, H);
        c.scale(1 / m.unit, 1 / m.unit);
        c.drawBitmap(written, 0, 0, null);
        c.restore();
    }

    private String wrote = "";
    private android.graphics.Bitmap written;

    private void write(Canvas c, String big, String one, String two) {
        one = Times.halves(one)[0];
        float room = W - 6 - 4 - 12 - Math.max(m.measure(one, 16, m.medium), m.measure(two, 14, m.regular));
        text.setTextAlign(Paint.Align.LEFT);
        text.setTypeface(m.light);
        text.setTextSize(46);
        text.setTextSize(Math.max(30, Math.min(46, 46 * room / text.measureText(big))));
        text.setColor(0xffffffff);
        c.drawText(big, 4, H + 48, text);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTypeface(m.medium);
        text.setTextSize(16);
        c.drawText(one, W - 6, H + 28, text);
        text.setTypeface(m.regular);
        text.setTextSize(14);
        text.setColor(MapView.SOFT);
        c.drawText(two, W - 6, H + 48, text);
    }

    private void label(Canvas c, String s, float x) {
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(m.medium);
        text.setTextSize(12.5f);
        text.setColor(0xe6ffffff);
        text.setShadowLayer(3, 0, 0, 0xc0000000);
        c.drawText(s, x, H - 10, text);
        text.clearShadowLayer();
    }

    @Override protected void onDraw(Canvas c) {
        removeCallbacks(again);
        if (blank) return;
        long now = System.currentTimeMillis();
        int beat = (int) (SystemClock.uptimeMillis() / Lights.STEP_MS % 1000000);
        c.scale(m.unit, m.unit);
        long wait = 1000;
        sun.set(now);
        c.translate(0, -less);
        c.save();
        if (less > 0) { cut.rewind(); cut.addRoundRect(new RectF(0, less, W, H), 22, 22, Path.Direction.CW); c.clipPath(cut); } else c.clipPath(room);
        if (launch != null) {
            double t = m.space.time(launch, now);
            boolean[] lively = {false};
            sharp(c, on -> lively[0] = launch(on, launch, t, beat));
            c.restore();
            double real = launch.since(now);
            if (t >= 0 || launch.practice && t >= -0.001) {
                Launch.Spot s = launch.first(t);
                words(c, "T+" + clock(t), "About " + m.prefs.distance(s.high) + " up", speed(s.fast));
            } else if (launch.status == Launch.HOLD) words(c, "On hold", "Planned for " + (real < -72000 ? launch.day("MMM d", false) : m.prefs.time(launch.net, launch.zone())), launch.practice ? "Practice" : "Waiting for a new time");
            else if (real >= 0 && launch.exact) words(c, "T\u22120:00", "Liftoff due now", m.space.source.refused ? "Can't ask just now" : "Waiting for word");
            else if (!launch.exact) words(c, "Not yet", launch.when(m.prefs), "Time not set");
            else if (real <= -86400) words(c, launch.left(now, false), launch.day("MMM d", false) + ", " + m.prefs.time(launch.net, launch.zone()), launch.status == Launch.GO ? "Go for launch" : "Not confirmed yet");
            else words(c, "T\u2212" + clock(Math.ceil(-real)), "Liftoff " + m.prefs.time(launch.net, launch.zone()), launch.practice ? "Practice" : launch.status == Launch.GO ? "Go for launch" : "Not confirmed yet");
            wait = lively[0] ? 0 : 1000 - ((now - launch.net) % 1000 + 1000) % 1000;
        } else if (home != null) {
            double left = home.left(now);
            boolean[] lively = {false};
            sharp(c, on -> lively[0] = home(on, home, left, beat));
            c.restore();
            Launch.Spot s = home.at(Math.max(0, left));
            words(c, clock(Math.ceil(Math.max(0, left))), left <= 0 ? "Should be down" : home.water ? "Until splashdown" : "Until landing", left <= 0 ? "" : "About " + m.prefs.distance(s.high) + " up");
            wait = lively[0] ? 0 : 1000 - ((now - home.lands) % 1000 + 1000) % 1000;
        } else if (orbit != null) {
            double[] p = orbit.over(now);
            sharp(c, on -> orbit(on, orbit, p));
            c.restore();
            if (p != null) words(c, m.prefs.distance(p[2]) + " up", speed(Math.sqrt(398600.44 / (6371 + p[2]))), Math.round(orbit.minutes()) + " min per orbit");
        } else if (ship != null) {
            float dark = dark(place.lat, place.lon), knots = place.how == Ship.SAILING ? place.knots >= 0 ? place.knots : ship.speed > 1.5f ? ship.speed : 17 : 0;
            boolean port = place.how == Ship.DOCKED || place.how == Ship.LATE, off = port && place.anchored, tied = port && !off, lost = Party.at(place);
            if (port) knots = 0;
            float seen = shown.equals(ship.id()) ? Math.min(1, (SystemClock.uptimeMillis() - shownAt) / 250f) : 0;
            if (seen < 1) c.saveLayerAlpha(0, 0, W, H, (int) (255 * seen), Canvas.ALL_SAVE_FLAG);
            if (seen > 0) sky(c, 0, W, 0, dark);
            float high = now - ship.waveAt < 6 * Ship.HOUR ? ship.wave : -1;
            if (place.inside || off) high = Math.min(Math.max(high, off ? 0.2f : -1), 0.3f);  // The waves are those outside.
            if (seen > 0) ship(c, tied, off, lost, high, knots, dark, now);
            if (seen > 0 && lost) Party.over(c, fill, W, H, SystemClock.uptimeMillis());
            if (seen < 1) c.restore();
            c.restore();
            String waves = port ? place.how == Ship.LATE ? "May have left" : off ? "Boats go ashore" : "Tied to the pier" : high < 0 ? "Waves not known" : "Waves " + (m.prefs.miles ? (high * 3.28084f < 1.5f ? "1 ft" : Math.round(high * 3.28084f) + " ft") : String.format(Locale.US, "%.1f m", high));
            if (sight != null) { waves = sight.name; if (ship.in == null && place.how == Ship.STILL) knots = 0; }
            if (seen == 0) { }  // Together with its picture, or they would stand on the card before this one for a moment.
            else if (lost) words(c, "Lost", "At the party", "Until it's heard again");
            else words(c, off ? "At anchor" : tied ? "In port" : String.format(Locale.US, place.guess ? "~%d kn" : "%d kn", Math.round(knots)), waves, port ? place.guess ? "Estimated" : "" : sight != null ? sight.text : high < 0 ? "" : SeaArt.called(high));
            wait = 0;
        } else if (train != null) {
            float dark = dark(Geo.lat(train.place.y), Geo.lon(train.place.x));
            sky(c, 0, W, 0, dark);
            rail.draw(c, W, m.unit, dark, m.forecast.at(Geo.lat(train.place.y), Geo.lon(train.place.x), System.currentTimeMillis()));
            c.restore();
            words(c, said[0], said[1], said[2]);
            wait = 0;
        } else if (tube != null) {
            float dark = dark(tube.lat(), tube.lon());
            sky(c, 0, W, 0, dark);
            wait = tube.draw(c, W, m.unit, dark);
            c.restore();
            words(c, said[0], said[1], said[2]);
        } else if (plane != null) {
            c.translate(0, less);
            double high = sun.high(plane.lat(), plane.lon());
            wait = plane.draw(c, H - less, high, sun.dark(high));
            c.restore();
        } else c.restore();
        long at = SystemClock.uptimeMillis();
        postDelayed(again, m.still ? 1000 : wait > 0 ? wait + 5 : Lights.wait(at, at + 1));
    }

    private void ship(Canvas c, boolean tied, boolean off, boolean lost, float high, float knots, float dark, long now) {
        long real = SystemClock.uptimeMillis();
        Skies.Now weather = lost ? null : m.forecast.at(place.lat, place.lon, now);
        skies.set(weather, weather == null ? 0 : weather.lean(place.course, knots), now);
        if (sight != null) scenic.set(sight, land, glow, hull, windows, dark, skies.dull(), real);
        sail(c, sea, sight == null ? null : scenic, skies, tied, off, high, ship.period, knots, place.course, dark, real);
    }

    /** From back to front: the sky, the place or the open sea, the ship, and rain or snow before it all. Place may be null. */
    static void sail(Canvas c, SeaArt sea, ScenicArt place, Skies skies, boolean tied, boolean off, float high, float period, float knots, float course, float dark, long real) {
        float t = real % 3600000 / 1000f;
        skies.sky(c, W, tied || off || place != null || sea.near(tied, off) ? ScenicArt.FAR : 118, dark, t);
        if (place != null && place.locks()) place.lock(c, course);
        else if (place != null && place.calm()) {
            place.far(c);
            skies.veil(c, W, H, ScenicArt.FAR - 4, ScenicArt.FAR, dark);
            place.ship(c, knots);
        } else sea.draw(c, W, H, tied, off, high, period, knots, dark, real, skies, place);
        if (place != null && !place.locks()) place.near(c);
        skies.front(c, W, H, tied ? H : 150, dark, t);
    }

    private android.graphics.Bitmap plate;
    private Canvas onto;
    private final RectF all = new RectF(0, 0, W, H);
    private final Paint clear = new Paint(Paint.FILTER_BITMAP_FLAG);

    /**
     * Rockets are drawn in meters and made larger from there. Before Android 9 the graphics chip gets a path as a picture of
     * its size in meters and stretches that: the smaller the rocket, the more it blurs. So there the whole scene is painted
     * dot by dot first.
     */
    private void sharp(Canvas c, MapView.Drawing d) {
        if (android.os.Build.VERSION.SDK_INT >= 28 || !c.isHardwareAccelerated()) { d.on(c); return; }
        int w = Math.max(1, Math.round(W * m.unit)), h = Math.max(1, Math.round(H * m.unit));
        if (plate == null || plate.getWidth() != w || plate.getHeight() != h) {
            plate = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
            onto = new Canvas(plate);
        }
        plate.eraseColor(0);
        onto.save();
        onto.scale((float) w / W, (float) h / H);
        d.on(onto);
        onto.restore();
        c.drawBitmap(plate, null, all, clear);
    }

    // ------------------------------------------------------------ places

    /** The color of the sky above, and down at the horizon. */
    static int high(float dark) { return RocketArt.mix(0xff3a6ea5, 0xff050a18, dark); }
    static int low(float dark) { return RocketArt.mix(0xffbcd6e8, 0xff1a2746, dark); }

    /** high: in km. dark: from 0 by day to 1 at night. */
    private void sky(Canvas c, float l, float r, double high, float dark) {
        float up = (float) Math.min(1, high / 50);
        int top = RocketArt.mix(high(dark), 0xff02040a, up), low = RocketArt.mix(low(dark), 0xff0c2140, up);
        fill.setColor(0xff000000);
        fill.setShader(new LinearGradient(0, 0, 0, H, top, low, Shader.TileMode.CLAMP));
        c.drawRect(l, 0, r, H, fill);
        fill.setShader(null);
        int bright = (int) (170 * Math.max(dark, up * up));
        if (bright > 20) for (int i = 0; i < 26; i++) {
            float x = (i * 137.5f + 20) % W, y = (i * 61.8f + 9) % (H * 0.8f);
            if (x < l + 2 || x > r - 2) continue;
            fill.setColor(bright * (40 + i * 17 % 60) / 100 << 24 | 0xffffff);
            c.drawCircle(x, y, i % 5 == 0 ? 1.4f : 0.9f, fill);
        }
        if (high > 30) {  // The edge of the earth.
            float rise = (float) Math.min(30, 6 + high / 12), big = 900, y = H + big - rise, x = (l + r) / 2;
            fill.setColor(0x407fc4ff);
            c.drawCircle(x, y, big + 5, fill);
            fill.setColor(RocketArt.mix(0xff2f73ad, 0xff0b1a30, dark));
            c.drawCircle(x, y, big, fill);
        }
    }

    float dark(double lat, double lon, long now) { sun.set(now); return dark(lat, lon); }
    private float dark(double lat, double lon) { return sun.dark(sun.high(lat, lon)); }

    private void ground(Canvas c, float l, float r, float y, boolean water, float dark) {
        if (y > H) return;
        fill.setColor(RocketArt.mix(water ? 0xff27597f : 0xff66805a, water ? 0xff0a1826 : 0xff141d18, dark));
        c.drawRect(l, y, r, H, fill);
    }

    // ------------------------------------------------------------ a launch

    /** True while something moves. */
    private boolean launch(Canvas c, Launch l, double t, int beat) {
        Launch.Return down = null, next = null;
        for (Launch.Return r : l.returns) {
            if (t > r.lands - 20 && t < r.lands + 22 && (down == null || r.lands < down.lands)) down = r;
            if (t > r.apart && t < r.lands + 22 && (next == null || r.lands < next.lands)) next = r;
        }
        if (down != null) landing(c, l, down, t, beat);
        else if (next == null) climb(c, l, t, beat, 0, W);
        else {
            c.save();
            c.clipRect(0, 0, W / 2f - 1, H);
            booster(c, l, next, t, beat, 0, W / 2f);
            c.restore();
            c.save();
            c.clipRect(W / 2f + 1, 0, W, H);
            climb(c, l, t, beat, W / 2f, W);
            c.restore();
            label(c, next.side ? "Side booster" : l.kind.nose == Rocket.SHIP ? "Booster" : "First stage", W / 4f);
            label(c, t < l.split ? "Main stage" : l.kind.nose == Rocket.SHIP ? "Ship" : l.ship ? "Capsule" : "Second stage", W * 3 / 4f);
        }
        return t > -4;
    }

    private void climb(Canvas c, Launch l, double t, int beat, float left, float right) {
        Rocket k = l.kind;
        Launch.Spot s = l.first(Math.max(0, t));
        float dark = dark(s.lat, s.lon), all = k.tall(), mid = (left + right) / 2;
        sky(c, left, right, s.high, dark);
        // Upright on the pad, then lying down along its way.
        float tilt = (float) l.lean(t);
        char fuel = k.fuel;
        if (t >= l.split) {
            fuel = k.above;
            float tall = k.second.tall + k.top.tall, z = Math.min(H * 0.42f / tall, (right - left) * 0.42f / tall);
            c.save();
            c.translate(mid - 6, H * 0.46f);
            c.rotate(tilt);
            c.scale(z, z);
            c.translate(0, tall / 2);
            if (l.burning(t)) art.flame(c, 0, 0, Math.min(k.second.wide, k.top.wide) * 0.8f, tall * 0.6f, fuel, beat, 0.8f);
            art.upper(c, k, 0, t < l.open);
            c.restore();
            return;
        }
        int pad = RocketArt.padOf(k, l.rocket);
        float up = all * 0.06f, away = RocketArt.ease((t - 2) / 7);
        float near = (H - 16) / Math.max(all * 1.2f, pad == RocketArt.TOWER_CATCH ? 156 : 0), z = near + (H * 0.5f / all - near) * away;
        double rise = t > 0 ? all * 0.017 * t * t : 0;
        float foot = H - 12 - up * near - (float) Math.min(rise, all) * near, y = foot + (H * 0.7f - foot) * away;
        c.save();
        c.translate(mid + (pad == RocketArt.TOWER_CATCH ? 14 : 10) * (1 - away), y);
        c.scale(z, z);
        float floor = up + (float) rise;  // The ground, from the rocket's foot.
        boolean low = y + (floor - all * 1.4f) * z < H;
        if (low && y + floor * z < H) { c.save(); c.translate(-mid, 0); fill.setColor(RocketArt.mix(0xff66805a, 0xff141d18, dark)); c.drawRect(-W / z, floor - up * 0.35f, W * 2 / z, floor + H / z, fill); c.restore(); }
        if (low && t < 30) {
            c.save();
            c.translate(0, (float) rise);
            art.pad(c, k, pad, up, t, beat);
            if (pad == RocketArt.TOWER_CATCH) { art.catcher(c, 122, 0, false); art.catcher(c, 122, 0, true); }
            if (t > -3) art.smoke(c, up, all * 0.75f, (float) Math.min(1, (t + 3) / 6), beat, RocketArt.mix(0xffe9e4dc, 0xff8f8b86, dark * 0.6f));
            c.restore();
        }
        c.save();
        if (floor < all * 0.6f) c.clipRect(-9999, -9999, 9999, floor);
        c.rotate(tilt, 0, -all / 2);
        boolean sides = k.boosters > 0 && (l.apart <= 0 || t < l.apart);
        if (l.burning(t)) art.flames(c, k, sides, all * (t < 0 ? 0.12f : 0.42f), beat, (float) Math.min(1, s.high / 60));
        art.whole(c, k, sides, true);
        c.restore();
        if (low && t < 30) { c.save(); c.translate(0, (float) rise); art.pieces(c, k, 'f', t); c.restore(); }
        if (low && t > -3 && t < 30) { c.save(); c.translate(0, (float) rise); art.smoke(c, up * 1.2f, all * 0.6f, (float) Math.min(0.6, (t + 3) / 9), beat + 3, RocketArt.mix(0xffe9e4dc, 0xff8f8b86, dark * 0.6f)); c.restore(); }
        c.restore();
    }

    /** One that comes back, before it is near the ground. */
    private void booster(Canvas c, Launch l, Launch.Return r, double t, int beat, float left, float right) {
        Launch.Spot s = l.back(r, t);
        sky(c, left, right, s.high, dark(s.lat, s.lon));
        Rocket k = l.kind;
        float tall = k.first.tall, z = H * 0.55f / tall;
        c.save();
        c.translate((left + right) / 2, H * 0.45f);
        c.rotate((float) l.lean(r, t));
        c.scale(z, z);
        c.translate(0, tall / 2);
        if (l.burning(r, t)) art.flame(c, 0, 0, k.first.wide * 0.7f, tall * 0.42f, k.fuel, beat, (float) Math.min(1, s.high / 60));
        if (r.side) art.sideAlone(c, k, 0, 0, true); else art.first(c, k, 0, 0, true);
        c.restore();
    }

    private void landing(Canvas c, Launch l, Launch.Return r, double t, int beat) {
        double left = r.lands - t;
        double[] at = l.target(r);
        float dark = dark(at[0], at[1]);
        Rocket k = l.kind;
        sky(c, 0, W, 0, dark);
        boolean caught = k.caught && r.kind == Launch.PAD, water = r.kind != Launch.PAD;
        ground(c, 0, W, H - 16, water, dark);
        if (caught) {
            c.save();
            c.translate(W * 0.5f, H - 22);
            c.scale((H - 34) / 146f, (H - 34) / 146f);
            art.caught(c, k, 6, left, l.burning(r, t), beat);
            c.restore();
            return;
        }
        float tall = k.first.tall, z = (H - 40) / (tall * 1.75f);
        c.save();
        c.translate(W / 2f, H - (r.kind == Launch.SHIP ? 24 : 18));
        c.scale(z, z);
        float wide = 44 * z > W * 0.44f ? W * 0.44f / 44 / z : 1;
        if (r.kind == Launch.SHIP) art.droneShip(c, r.place, 0, beat, dark > 0.5f);
        else if (r.kind == Launch.PAD) art.landingPad(c, r.place, 0);
        int pair = 0;
        for (Launch.Return o : l.returns) if (o.side && r.side && Math.abs(o.lands - r.lands) < 30) pair++;
        for (int i = 0; i < Math.max(1, Math.min(2, pair)); i++) {
            double on = left + i * 2;  // Of two, one comes down a little later.
            float x = pair < 2 ? 0 : (i == 0 ? -1 : 1) * tall * 0.62f, stand = k.legs && r.kind != Launch.SEA ? tall * 0.062f - 1 : 0;
            float high = on > 0 ? (float) (0.45 * Math.pow(on, 1.75)) : r.kind == Launch.SEA ? (float) Math.max(-tall, on * 6) : 0;
            boolean lost = r.landed != null && !r.landed && on < 0;
            c.save();
            c.translate(x, 0);
            if (r.kind == Launch.SEA) c.clipRect(-999, -999, 999, 3);
            if (on < 7) art.smoke(c, 0, tall * 0.75f, (float) Math.min(0.7, (7 - on) / 9) * (on < 0 ? Math.max(0, 1 + (float) on / 14) : 1), beat, water ? 0xffe6ecef : 0xffd8d2c8);
            if (on > 0 && l.burning(r, r.lands - on)) { c.save(); c.clipRect(-999, -999, 999, 0); art.flame(c, 0, -high - stand, k.first.wide * 0.55f, tall * 0.42f, k.fuel, beat, 0); c.restore(); }
            if (!lost) { if (r.side) art.sideAlone(c, k, -high - stand, k.legs ? RocketArt.ease((8 - on) / 5) : 0, true); else art.first(c, k, -high - stand, k.legs ? RocketArt.ease((8 - on) / 5) : 0, true); }
            c.restore();
        }
        c.restore();
    }

    // ------------------------------------------------------------ a crew comes home

    private boolean home(Canvas c, Homecoming h, double left, int beat) {
        Launch.Spot s = h.at(Math.max(0, left));
        float dark = dark(s.lat, s.lon);
        sky(c, 0, W, s.high, dark);
        boolean open = left < Homecoming.CHUTES;
        float z = open ? H / 58f : H / 19f, floor = H - 18;
        float high = left > 0 ? (float) (left * 7.5) : 0;  // In meters, near the ground.
        float y = Math.min(H * 0.86f, floor), ground = floor + high * z * 0.35f;
        if (open) ground(c, 0, W, ground, h.water, dark);
        c.save();
        c.translate(W / 2f, open ? y : H * 0.6f);
        c.scale(z, z);
        if (!open) c.rotate(-14);
        float glow = open ? 0 : RocketArt.ease((Homecoming.AIR - left) / 60) * RocketArt.ease((left - Homecoming.CHUTES - 60) / 60);
        art.capsule(c, h.ship, h.water && left <= 0 ? 0.8f + 0.3f * (float) Math.sin(beat * 0.15) : 0, open ? RocketArt.ease((Homecoming.CHUTES - left) / 6) * RocketArt.ease((left + 6) / 5) : 0, glow, beat);
        c.restore();
        if (open && h.water && left <= 0) { fill.setColor(RocketArt.mix(0xcc27597f, 0xcc0a1826, dark)); c.drawRect(0, floor + 4, W, H, fill); }
        return left < Homecoming.AIR && (glow > 0 || open && (left < 60 || left > Homecoming.CHUTES - 10));
    }

    // ------------------------------------------------------------ in orbit

    private void orbit(Canvas c, Orbit o, double[] p) {
        float dark = p == null ? 0 : dark(p[0], p[1]);
        sky(c, 0, W, 400, dark);
        c.save();
        c.translate(W / 2f, H * 0.43f);
        c.rotate(-12);
        art.satellite(c, o.number, Space.name(o), 168);
        c.restore();
    }
}
