package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;

/**
 * The picture on an aircraft's card: in front its side view with lights and turning propellers, behind it the sky of the hour with the weather there, the kind
 * of land it is over, and near the ground the runway and the airport. Drawn by Scene. Everything behind it is a few pictures from Scenery that slide by,
 * what is far slowly and what is near fast. The aircraft flies to the left, so they go to the right. Main thread.
 */
final class PlaneScene {
    private static final float WIDE = Scene.WIDE;
    private static final float GROUND = 22;                // From the picture's lower edge up to the wheels of one on the ground.
    static final float LONG = 0.84f;                       // How much of the picture's width the aircraft takes.
    private static final float NEAR_FT = 3200;             // Below this height an airport is looked for, and its picture painted ahead.
    private static final float BASE_FT = 9000, TOP_FT = 15000;  // Where a closed layer of clouds is thought to be. Nobody says how high it really is.
    private static final long FADE_MS = 1400, OPEN_MS = 250, STAYS_MS = 4000;  // One picture into the next; the first ones on a new card; and how long the land stays at least, over islands and bays.

    private final MapView m;
    private final Scenery scenery;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), strip = new Paint();
    private final RectF to = new RectF();

    private final Skies skies = new Skies(1.9f);  // The aircraft takes most of the picture, so what falls has to stand out in front of it.

    private Plane plane;
    private Livery.Side side;
    String of = "";                                 // Which aircraft all below is about.
    private String shownOf = "";                            // Which side view is fading in or there, and since when.
    private long shownAt, drawnAt, fixAt;
    private int stage;
    private Airports.Airport field;                         // The airport it is at or close above, or null.
    private float aboveFt, height, pace, tilt, tiltGoal;     // Height at the last report and as it is drawn, in feet; knots as drawn.
    private double near, middle, far, sky;                  // How far each has slid, in the card's units.
    private boolean moves;

    PlaneScene(MapView m, Scenery scenery) { this.m = m; this.scenery = scenery; }

    void show(Plane p, Livery.Side s) {
        plane = p; side = s;
        scenery.wake();
        boolean other = !p.hex.equals(of);
        if (!s.of.equals(shownOf)) { shownOf = s.of; shownAt = SystemClock.uptimeMillis(); }  // Wheels going up or down are no reason to fade.
        if (!other && p.fixAt == fixAt && p.down() == (aboveFt == 0)) return;
        fixAt = p.fixAt;
        Airports all = m.tracker.airports;
        aboveFt = p.down() ? 0 : Math.max(1, Float.isNaN(p.altFt) ? 5000 : all == null ? p.altFt : all.above(p.lat, p.lon, p.altFt));
        field = all == null || aboveFt > NEAR_FT ? null : all.best(p.lat, p.lon, 8, true, (a, km) -> km + (a.kind == 'L' ? 0 : a.kind == 'M' ? 2 : 4));
        if (field != null && !p.down()) aboveFt = Math.max(1, p.altFt - field.elevation);
        if (other) {
            of = p.hex;
            height = aboveFt; pace = going(); tilt = tiltGoal = Stage.tilt(p);
            forget();
        }
    }

    private void forget() { for (Layer l : layers) { l.now = l.was = ""; l.first = true; } below = 0; asked = ""; }

    /** Its side view isn't there yet: what will be behind it is painted in the meantime. */
    void soon(Plane p, float high, float dark) {
        if (high < 84) return;
        scenery.wake();
        char k = scenery.land(p.showLat, p.showLon);
        Airports all = m.tracker.airports;
        float h = p.down() ? 0 : Float.isNaN(p.altFt) ? 5000 : all == null ? p.altFt : all.above(p.lat, p.lon, p.altFt);
        if (k != 0) { paint(k, h, big(high), dark); ready("Uclouds", clouds(h) * big(high), dark * 0.75f); }
        if (plane == null) scenery.rest();
    }

    /** The files are gone through before the first card needs them. */
    void warm() { scenery.warm(); }

    /** Whether it is at the airport, not just on the way there: on the ground, climbing away from it, or about to cross the beginning of the runway. The way down to a large one may lead low over a small one. */
    private boolean here(float h) {
        if (field == null) return false;
        if (plane.down()) return true;
        double km = Geo.km(field.lat, field.lon, plane.showLat, plane.showLon);
        return h < 250 && km < 7 || plane.climbFpm > 0 && h < 1000 && km < (field.kind == 'L' ? 3.2 : field.kind == 'M' ? 2.6 : 1.6);
    }

    /** The card is closed: the large pictures go. */
    void close() { plane = null; side = null; of = shownOf = ""; drawnAt = 0; scenery.rest(); forget(); }

    /** Memory is short. What is still to be seen is painted again. */
    void trim() { scenery.clear(); }

    double lat() { return plane.showLat; }
    double lon() { return plane.showLon; }

    private float going() { return Float.isNaN(plane.speedKt) ? plane.down() ? 0 : 200 : plane.ktNow() < 1 ? 0 : Math.min(600, plane.ktNow()); }

    static float ramp(float x, float from, float until) { return Math.max(0, Math.min(1, (x - from) / (until - from))); }
    private static int mix(int a, int b, float k) { return RocketArt.mix(a, b, Math.max(0, Math.min(1, k))); }
    private static float steps(float x, int n) { return Math.round(x * n) / (float) n; }

    // ------------------------------------------------------------ what slides

    /** One of the pictures. When another one takes its place the two fade into each other. */
    private final class Layer {
        String now = "", was = "";
        float size, sizeWas;
        long since;
        boolean first = true;  // On a card that was just opened.

        /** size: of the picture, 1 for 1000 wide. foot: where its ground is. rises: how far that goes up with the size. */
        void draw(Canvas c, String name, float size, float foot, float rises, double by, float dark, float alpha, long time) {
            if (!name.equals(now) || size != this.size) { was = now; sizeWas = this.size; now = name; this.size = size; since = 0; }
            boolean there = now.isEmpty() || ready(now, size, dark) | strip(now, size, false) != null;  // Its lights may come a little later.
            if (since == 0 && there) since = time;
            float k = since == 0 ? 0 : Math.min(1, (time - since) / (float) (first ? OPEN_MS : FADE_MS));
            if (k < 1) moves = true; else { was = ""; if (!now.isEmpty() || time - shownAt > 3000) first = false; }
            if (!was.isEmpty()) slide(c, was, sizeWas, foot + rises * sizeWas, by, dark, now.isEmpty() ? alpha * (1 - k) : alpha);
            if (!now.isEmpty()) slide(c, now, size, foot + rises * size, by, dark, alpha * k);
        }
    }

    private final Layer clouds = new Layer(), land = new Layer(), fields = new Layer(), deck = new Layer(), airport = new Layer(), floor = new Layer();
    private final Layer[] layers = {clouds, land, fields, deck, airport, floor};

    private Scenery.Strip strip(String name, float size, boolean lit) { return scenery.strip(name, Math.round(Scenery.WIDE * size * m.unit), lit); }
    private boolean ready(String name, float size, float dark) { return name.isEmpty() || strip(name, size, false) != null & (dark <= 0.35f || strip(name, size, true) != null); }

    private float big = 1;
    private char below;                                     // What the land is taken for, and since when.
    private long belowAt;
    private String asked = "";

    private static String land(char k) { return k == 0 || k == 'w' ? "" : Scenery.landscape(k); }
    private static String fields(char k) { return k == 0 ? "" : k == 'w' || k == 'c' ? "Usea" : k == 'd' || k == 'u' || k == 'i' ? "Ufields_" + k : k == 'm' || k == 'f' ? "Ufields_m" : "Ufields"; }
    private static float big(float high) { return high > 185 ? 1.3f : 1; }
    private static float clouds(float h) { return h < 200 ? 0.36f : h > 24000 ? 0.3f : 0.5f; }
    private static float size(float h) { return h < 5000 ? 0.42f : h < 10000 ? 0.32f : 0.24f; }
    private String airport() { return field.kind == 'L' ? "Ubig" : field.kind == 'M' ? "Umid" : "Usmall"; }

    /** Has the land's pictures painted, the largest first. */
    private void paint(char k, float h, float big, float dark) {
        if (h < 20000 && k != 'w') ready(land(k), size(h) * big, dark);
        if (h > 40) ready(fields(k), 0.42f * big, dark);
    }

    /** What will be needed in a moment is painted before. */
    private void ahead(char k, float h, float dark) {
        double far = pace * 0.000514 * 25, to = Math.toRadians(Float.isNaN(plane.trackDeg) ? 0 : plane.trackDeg);
        char next = plane.down() || Float.isNaN(plane.trackDeg) ? k : scenery.land(plane.showLat + far * Math.cos(to) / 111.2, plane.showLon + far * Math.sin(to) / (111.2 * Math.max(0.1, Math.cos(Math.toRadians(plane.showLat)))));
        boolean near = field != null && !plane.down() && plane.climbFpm < 0 && h < 1200, rolls = stage > Stage.TAXI, lit = dark > 0.35f;
        String all = "" + k + next + near + rolls + size(h) + big + lit + (h < 20000) + (h > 40);
        if (all.equals(asked)) return;
        asked = all;
        paint(k, h, big, dark);
        if (next != 0 && next != k) paint(next, h, big, dark);
        if (!near) return;
        ready(airport(), 0.33f * big, dark);
        ready("Urunway", 0.66f * big, dark);
    }

    private int shade = -1;
    private LightingColorFilter night;

    private void slide(Canvas c, String name, float size, float foot, double by, float dark, float alpha) {
        if (alpha <= 0.01f) return;
        for (int i = 0; i < 2; i++) {
            if (i == 1 && dark <= 0.35f) break;  // By day nothing shines.
            Scenery.Strip s = strip(name, size, i == 1);
            if (s == null || s.picture == null) continue;
            strip.setAlpha((int) (255 * alpha * (i == 1 ? ramp(dark, 0.35f, 0.65f) : 1)));
            int step = Math.round(dark * 20);
            if (i == 0 && step != shade) {
                shade = step;
                int red = (int) (255 * (1 - 0.74f * step / 20)), green = (int) (255 * (1 - 0.69f * step / 20)), blue = (int) (255 * (1 - 0.58f * step / 20));
                night = step == 0 ? null : new LightingColorFilter(red << 16 | green << 8 | blue, 0);
            }
            strip.setColorFilter(i == 0 ? night : null);
            // On whole pixels and never stretched: on a slow frame that takes a third of the time.
            int wide = s.picture.getWidth();
            float y = Math.round((foot - Scenery.GROUND * size) * m.unit) + s.from;
            c.save();
            c.scale(1 / m.unit, 1 / m.unit);
            for (float x = Math.round(by * m.unit % wide) - wide; x < WIDE * m.unit; x += wide) if (x + wide > 0) c.drawBitmap(s.picture, x, y, strip);
            c.restore();
        }
    }

    /** Colors from one edge to another. Only made anew when they change. */
    private static final class Wash {
        private int top, low;
        private float from, until;
        private Shader shader;

        void draw(Canvas c, Paint p, float y0, float y1, int a, int b) {
            if (shader == null || a != top || b != low || y0 != from || y1 != until) { top = a; low = b; from = y0; until = y1; shader = new LinearGradient(0, y0, 0, y1, a, b, Shader.TileMode.CLAMP); }
            p.setColor(0xffffffff);
            p.setShader(shader);
            c.drawRect(0, y0, WIDE, y1, p);
            p.setShader(null);
        }
    }

    private final Wash air = new Wash(), mist = new Wash(), veil = new Wash();
    private Shader glow, shadow;

    // ------------------------------------------------------------ the picture

    /** In the card's units, its corner at 0, 0. sun: the sine of its height. Returns how long it may stay as it is, in milliseconds, or 0 when it moves on with the next step. */
    long draw(Canvas c, float high, double sun, float dark) {
        long now = SystemClock.uptimeMillis();
        float passed = drawnAt == 0 ? 0 : Math.min(1, (now - drawnAt) / 1000f);
        drawnAt = now;
        moves = false;
        stage = Stage.of(plane, m.tracker.airports);
        move(passed);
        dark = steps(dark, 40);
        float dusk = steps((float) Math.max(0, 1 - Math.abs(Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, sun)))) - 0.5) / 6.5), 20);
        big = big(high);
        float h = height, ground = high - GROUND * big, horizon = ground - 6 - 10 * big * ramp(h, 0, 2500);

        // The sky, darker above the higher it is.
        float up = steps(ramp(h, 8000, 38000), 40);
        int top = mix(mix(0xff5b9bd0, 0xff1f5c9e, up), mix(0xff07101f, 0xff040814, up), dark), low = mix(mix(0xffc9e2f1, 0xffa5cdec, up), 0xff1d2b4a, dark);
        top = mix(top, 0xff4a5f95, dusk * 0.8f);
        low = mix(low, 0xfff4b183, dusk * 0.95f);
        fill.setColor(low);
        c.drawRect(0, 0, WIDE, high, fill);
        air.draw(c, fill, 0, Math.round(horizon) + 4, top, low);
        if (dusk > 0) glow(c, WIDE * 0.16f, horizon - 4, dusk);
        if (dark > 0.5f) stars(c, horizon, ramp(dark, 0.5f, 1), mix(top, low, 0.18f));
        // The weather is below the clouds. In them everything is white for a moment, and above them the sun shines on what looks like snow.
        long clock = System.currentTimeMillis();
        float middleFt = (BASE_FT + TOP_FT) / 2;
        boolean under = h < middleFt, here = here(h);
        char kind = scenery.land(plane.showLat, plane.showLon);
        if (kind == 'w' && here) kind = 'c';  // An airport by the sea, with runways built into it.
        if (kind != below && (below == 0 || here || now - belowAt > STAYS_MS)) { below = kind; belowAt = now; }
        kind = below;
        ahead(kind, h, dark);
        Skies.Now there = under ? m.forecast.at(plane.showLat, plane.showLon, clock) : m.forecast.below(plane.showLat, plane.showLon, clock), w = there != null && Math.abs(clock - there.at) < Skies.GOOD ? there : null;
        float cover = w == null ? 0.3f : w.clouds, closed = m.forecast.guess(w) ? 0 : ramp(cover, 0.55f, 0.85f);
        boolean falls = under && w != null && w.kind != Skies.DRY;
        skies.set(under ? w : null, w == null ? 0 : w.lean(Float.isNaN(plane.trackDeg) ? 270 : plane.trackDeg, pace), clock);
        float t = falls ? now % 3600000 / 1000f : (float) (sky / 3.5 % 100000), gray = skies.gray(), clearDark = dark;  // Dry clouds only go by as it flies.
        if (falls) moves = true;
        skies.sky(c, Scene.WIDE, horizon, dark, t);
        low = mix(low, mix(0xffb0bbc3, 0xff1a222b, dark), gray);
        dark += skies.dull() * (1 - dark);
        boolean aloft = h > 24000;
        float some = w == null ? 1 : falls ? 0 : under ? ramp(cover, 0.05f, 0.2f) * (1 - gray) : ramp(cover, 0.05f, 0.2f);
        clouds.draw(c, "Uclouds", clouds(h) * big, horizon + (h < 200 ? 6 : aloft ? 22 : 30), 0, aloft ? sky / 2 : sky, dark * 0.75f, some * (aloft ? 0.55f : 0.9f) * (1 - 0.55f * dark), now);

        // The land, or the sea, and the air between.
        land.draw(c, land(kind), size(h) * big, horizon, kind == 'c' ? 45 : 30, far, dark, 1 - ramp(h, 12000, 20000), now);
        fields.draw(c, fields(kind), 0.42f * big, high + 2, 0, middle, dark, kind == 'c' ? ramp(h, 200, 500) : ramp(h, 0, 40), now);
        float haze = steps(0.15f * ramp(h, 0, 3000) + 0.5f * ramp(h, 4000, 30000), 50);
        if (haze > 0) {
            int clear = low & 0xffffff, thick = (int) (255 * Math.min(1, haze * 1.3f)) << 24 | clear, line = Math.round(horizon) + 2;
            mist.draw(c, fill, line - 42, line, clear, thick);
            veil.draw(c, fill, line, high, thick, (int) (255 * haze * 0.55f) << 24 | clear);
        }

        float over = closed * ramp(h, middleFt, TOP_FT + 3000);
        deck.draw(c, over == 0 ? "" : "Udeck", 0.5f * big, high + 4 + 30 * (1 - over), 0, middle * 1.4, dark * 0.85f, Math.min(1, over * 1.5f), now);

        // The airport, and the ground it rolls on, which goes down faster than what is farther away.
        boolean rolls = stage > Stage.TAXI;
        airport.draw(c, !here ? "" : airport(), (rolls ? 0.33f : 0.5f) * big, ground - (rolls ? 7 : 4) + h * 0.045f, 0, rolls ? middle : near * 0.45, dark, 1, now);
        float bottom = ground + h * 0.32f;
        boolean close = bottom < high + 22 * big && (plane.down() || here);
        floor.draw(c, !close ? "" : rolls ? "Urunway" : "Uapron", 0.66f * big, bottom, 0, near, dark, 1, now);
        skies.veil(c, Scene.WIDE, (int) Math.ceil(high), horizon - 30, horizon, clearDark);
        float inside = closed * Math.min(ramp(h, BASE_FT, middleFt), 1 - ramp(h, middleFt, TOP_FT));
        if (inside > 0) white(c, high, inside * 0.95f, clearDark);
        long wait = plane(c, high, ground, close ? bottom : 9999, clearDark, now);
        if (inside > 0) white(c, high, inside * 0.35f, clearDark);
        skies.front(c, Scene.WIDE, (int) Math.ceil(high), plane.down() ? ground : (int) Math.ceil(high), clearDark, t);
        return moves ? 0 : wait;
    }

    private void white(Canvas c, float high, float thick, float dark) {
        fill.setColor((int) (255 * thick) << 24 | mix(0xffe3e9ee, 0xff1c2530, dark) & 0xffffff);
        c.drawRect(0, 0, WIDE, high, fill);
    }

    /** Between two reports it goes on as it did, and nothing ever jumps. */
    private void move(float passed) {
        float knots = going(), since = Math.min(30, (SystemClock.elapsedRealtime() - plane.fixAt) / 1000f), goal = plane.down() ? 0 : aboveFt;
        if (!plane.down() && plane.landing != null && field != null) goal = Math.max(1, plane.ftNow() - field.elevation);
        else if (!plane.down() && !Float.isNaN(plane.climbFpm)) goal = Math.max(1, aboveFt + plane.climbFpm * since / 60);
        height += (goal - height) * Math.min(1, passed * 0.8f);
        if (Math.abs(goal - height) < 2) height = goal; else moves = true;
        pace += Math.max(-25 * passed, Math.min(25 * passed, knots - pace));
        if (pace > 0) moves = true;
        float h = height, low = Math.min(320, pace * 2.1f), flies = Math.max(0.3f, Math.min(1.2f, pace / 450));
        float mid = pace < 1 ? 0 : low * 0.2f + (26 * flies - low * 0.2f) * ramp(h, 300, 5000);
        near += low * passed;
        middle += mid * passed;
        far += mid * 0.25f * passed;
        sky += pace < 1 ? 0 : (low * 0.02f + (22 * flies - low * 0.02f) * ramp(h, 500, 10000)) * passed;

        // It gets to a new tilt within a second, and rates that waver a little don't move it.
        float lean = Stage.tilt(plane);
        if (Math.abs(lean - tiltGoal) >= 0.5f || lean == 0) tiltGoal = lean;
        tilt += Math.max(-6 * passed, Math.min(6 * passed, tiltGoal - tilt));
        if (tilt != tiltGoal) moves = true;
    }

    private void glow(Canvas c, float x, float y, float dusk) {
        if (glow == null) glow = new RadialGradient(0, 0, 90, 0xb0ffe2a8, 0x00ffc080, Shader.TileMode.CLAMP);
        c.save();
        c.clipRect(0, 0, WIDE, y + 8);
        c.translate(x, y);
        fill.setColor(0xffffffff);
        fill.setAlpha((int) (255 * dusk));
        fill.setShader(glow);
        c.drawCircle(0, 0, 90, fill);
        fill.setShader(null);
        c.restore();
    }

    private void stars(Canvas c, float horizon, float bright, int behind) {
        for (int i = 0; i < 34; i++) {
            fill.setColor((int) (2 * bright * (50 + i * 17 % 50)) << 24 | 0xffffff);
            c.drawCircle((i * i * 53.7f + i * 91 + 20) % WIDE, (i * i * 17.3f + i * 37 + 5) % (horizon * 0.9f), i % 5 == 0 ? 1.2f : 0.75f, fill);
        }
        fill.setColor(mix(behind, 0xfff3ecd6, bright));
        c.drawCircle(WIDE * 0.14f, 26, 9, fill);
        fill.setColor(behind);
        c.drawCircle(WIDE * 0.14f + 4.5f, 23, 8, fill);
    }

    private Bitmap footOf;
    private int foot;

    /** The lowest row of it that is not clear: the tires. */
    private int foot(Bitmap b) {
        if (b == footOf) return foot;
        footOf = b;
        int w = b.getWidth();
        int[] row = new int[w];
        for (int y = b.getHeight() - 1; y > 0; y--) {
            b.getPixels(row, 0, w, 0, y, w, 1);
            for (int p : row) if (Color.alpha(p) > 120) return foot = y + 1;
        }
        return foot = b.getHeight();
    }

    /** floor: where its shadow falls. Returns as draw() does, for its lights alone. */
    private long plane(Canvas c, float high, float ground, float floor, float dark, long now) {
        Bitmap b = side.picture;
        boolean down = Stage.down(stage);
        float w = WIDE * LONG, tall = w * b.getHeight() / b.getWidth(), feet = w * (down ? foot(b) : b.getHeight()) / b.getWidth(), room = height < 30 ? ground - 5 : high - 20;
        if (feet > room) { float k = room / feet; w *= k; tall *= k; feet *= k; }
        float stands = ground - feet, flies = (high - tall) / 2, x = (WIDE - w) / 2, y = stands + (Math.min(stands, flies) - stands) * Math.min(1, height / 200);
        if (height > 200) y = flies + (Math.min(stands, flies) - flies) * (1 - ramp(height, 200, 600));
        if (height <= 200 && floor < high + 10) {
            if (shadow == null) shadow = new RadialGradient(0, 0, 1, 0x80000000, 0, Shader.TileMode.CLAMP);
            c.save();
            c.translate(WIDE / 2 + height * 0.1f, floor + 2);
            c.scale(w * 0.47f, 5);
            fill.setColor(0xffffffff);
            fill.setAlpha((int) (255 * (1 - height / 260)));
            fill.setShader(shadow);
            c.drawCircle(0, 0, 1, fill);
            fill.setShader(null);
            c.restore();
        }
        float shown = Math.min(1, (now - shownAt) / 300f);
        if (shown < 1) moves = true;
        c.save();
        c.rotate(tilt, WIDE / 2, height < 5 ? ground : y + tall / 2);  // It looks to the left, so clockwise is nose up.
        to.set(x, y, x + w, y + tall);
        image.setAlpha((int) (255 * shown));
        tint(steps(dark, 20));
        c.drawBitmap(b, null, to, image);
        long wait = 1000;
        if (side.gear != null && shown == 1) {
            long step = now / Lights.STEP_MS, time = step * Lights.STEP_MS;
            float k = w / 1000;
            if (side.running) {
                moves = true;
                c.save();
                c.translate(x, y);
                c.scale(k, k);
                m.lights.spin(c, side.gear, step);
                c.restore();
            }
            m.lights.steady = !m.prefs.blink;
            long flash = m.lights.side(c, side.gear, stage, time + Lights.apart(plane), x, y, k, Math.max(0.75f, k / 0.368f));  // They shrink with it, but not as much.
            if (flash > 0) wait = Math.min(wait, Lights.wait(now, time + flash));
        }
        c.restore();
        return wait;
    }

    private float tinted;

    /** At night it is a little darker, but never hard to see. */
    private void tint(float dark) {
        if (dark == tinted) return;
        tinted = dark;
        int v = (int) (255 * (1 - 0.24f * dark)), blue = (int) (255 * (1 - 0.16f * dark));
        image.setColorFilter(dark == 0 ? null : new LightingColorFilter(v << 16 | v << 8 | blue, 0));
    }
}
