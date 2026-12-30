package com.flightframe;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.Log;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;

/**
 * The whole earth, carried inside the app: the globe, and what shows under the flat map until its photos arrive.
 * The picture is cut into 16 x 8 pieces of 22.5 degrees. Each piece is a small mesh whose corners are placed by the
 * camera, so the same picture can lie flat, wrap a sphere, or be anywhere in between.
 */
final class World {
    static final int COLS = 16, ROWS = 8;
    private static final int CELLS = 4;
    private static final int GX = COLS * CELLS + 1, GY = ROWS * CELLS + 1;

    static final class Country { int rank; String name; double x, y; float shown, half; final MapView.Word word = new MapView.Word(); }

    volatile List<Country> countries = new ArrayList<>();

    private final AssetManager assets;
    private final Runnable changed;
    private final ExecutorService loader = Executors.newSingleThreadExecutor(Easel.beside("painting"));
    private final Bitmap[][] small = new Bitmap[2][];  // By day, and at night.
    private static final int SPOTS = (CELLS + 1) * (CELLS + 1);
    // How the sun falls on every corner of every piece. It creeps, so this is only worked out now and then.
    private final int[] shades = new int[COLS * ROWS * SPOTS], light = new int[shades.length];
    private final float[] least = new float[COLS * ROWS], most = new float[COLS * ROWS];
    private float litEast = 9, litUp = 9, litRound = -1;
    private boolean litOn;

    private void light(Sun sun, float round) {
        if (sun.sinEast == litEast && sun.up == litUp && round == litRound && sun.on == litOn) return;
        litEast = sun.sinEast; litUp = sun.up; litRound = round; litOn = sun.on;
        for (int p = 0, k = 0; p < COLS * ROWS; p++) {
            least[p] = 1; most[p] = 0;
            for (int j = 0; j <= CELLS; j++) for (int i = 0; i <= CELLS; i++, k++) {
                int gx = p % COLS * CELLS + i, gy = p / COLS * CELLS + j;
                float high = sinLat[gy] * sun.up + cosLat[gy] * sun.level * (cosLon[gx] * sun.cosEast + sinLon[gx] * sun.sinEast);
                float dark = sun.dark(high);
                least[p] = Math.min(least[p], dark); most[p] = Math.max(most[p], dark);
                shades[k] = (int) (255 * dark) << 24 | 0xffffff;
                if (!sun.on || round <= 0) continue;
                // Seen from space the ground simply fades out as the sun sinks, with a faint warmth in the very last light.
                float bright = 1 - (1 - smooth(high, -0.06f, 0.5f)) * 0.72f * round, last = (1 - smooth(high, 0, 0.13f)) * round;
                light[k] = 0xff000000 | (int) (255 * bright) << 16 | (int) (255 * bright * (1 - 0.12f * last)) << 8 | (int) (255 * bright * (1 - 0.26f * last));
            }
        }
    }
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final LruCache<Integer, Bitmap> sharp;
    private final Set<Integer> asked = new HashSet<>();
    private static final android.graphics.LightingColorFilter NEAR = new android.graphics.LightingColorFilter(0xff8a9a90, 0);
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);

    private final float[] sinLon = new float[GX], cosLon = new float[GX], sinLat = new float[GY], cosLat = new float[GY];
    private final double[] flatY = new double[GY];
    private final float[] ballX = new float[GX * GY], ballY = new float[GX * GY];
    private final boolean[] front = new boolean[GX * GY];
    private final float[] mesh = new float[(CELLS + 1) * (CELLS + 1) * 2];

    World(AssetManager assets, Runnable changed) {
        this.assets = assets;
        this.changed = changed;
        // A little over half the globe is 104 pieces of 256 KB. Weaker frames keep fewer sharp ones.
        int kb = (int) Math.min(26 * 1024, Runtime.getRuntime().maxMemory() / 1024 / 5);
        sharp = new LruCache<Integer, Bitmap>(kb) {
            @Override protected int sizeOf(Integer key, Bitmap b) { return b.getByteCount() / 1024; }
        };
        for (int i = 0; i < GX; i++) {
            double lon = 2 * Math.PI * i / (GX - 1) - Math.PI;
            sinLon[i] = (float) Math.sin(lon);
            cosLon[i] = (float) Math.cos(lon);
        }
        for (int j = 0; j < GY; j++) {
            double lat = Math.PI / 2 - Math.PI * j / (GY - 1);
            sinLat[j] = (float) Math.sin(lat);
            cosLat[j] = (float) Math.cos(lat);
            flatY[j] = Geo.y(Math.toDegrees(lat));
        }
        loader.execute(this::loadCountries);
    }

    void close() { loader.shutdownNow(); }

    private static String file(boolean dark, String name) { return (dark ? "night_" : "world_") + name + ".jpg"; }

    private void loadSmall(final boolean dark) {
        loader.execute(() -> {
            try {
                Bitmap all;
                try (InputStream in = assets.open(file(dark, "small"))) { all = BitmapFactory.decodeStream(in); }
                int s = all.getWidth() / COLS;
                final Bitmap[] parts = new Bitmap[COLS * ROWS];
                for (int i = 0; i < parts.length; i++) parts[i] = Bitmap.createBitmap(all, i % COLS * s, i / COLS * s, s, s);
                if (dark) for (Bitmap b : parts) b.setHasAlpha(true);  // Or Android 6 won't let the day show through at dusk.
                main.post(() -> { small[dark ? 1 : 0] = parts; changed.run(); });
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.w("FlightFrame", "world: " + e);
            }
        });
    }

    private void loadCountries() {
        try {
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            try (InputStream in = assets.open("world_countries.json")) {
                byte[] part = new byte[4096];
                for (int n; (n = in.read(part)) > 0; ) raw.write(part, 0, n);
            }
            JSONArray a = new JSONArray(raw.toString("UTF-8"));
            List<Country> list = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                JSONArray one = a.getJSONArray(i);
                Country c = new Country();
                c.rank = one.getInt(0);
                c.name = one.getString(1).toUpperCase(java.util.Locale.US);
                c.x = Geo.x(one.getDouble(2));
                c.y = Geo.y(one.getDouble(3));
                list.add(c);
            }
            countries = list;
        } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) {
            Log.w("FlightFrame", "world: " + e);
        }
    }

    private boolean hold;

    /** wide: how large it is on the screen. The graphics chip has room for few large pictures; more than that and it loads them over and over. */
    private Bitmap piece(final int i, final boolean dark, float wide) {
        final boolean wantSharp = wide > 90, half = wide <= 190;
        final int key = (dark ? i + 1000 : i) + (half ? 2000 : 0);
        Bitmap b = sharp.get(key);
        if (b != null) return b;
        if (wantSharp && !hold && !loader.isShutdown() && asked.add(key)) {
            loader.execute(() -> {
                Bitmap got = null;
                BitmapFactory.Options size = new BitmapFactory.Options();
                size.inSampleSize = half ? 2 : 1;
                try (InputStream in = assets.open(file(dark, i / COLS + "_" + i % COLS))) {
                    got = BitmapFactory.decodeStream(in, null, size);
                    if (dark && got != null) got.setHasAlpha(true);
                } catch (IOException | OutOfMemoryError e) {
                    Log.w("FlightFrame", "world: " + e);
                }
                final Bitmap done = got;
                main.post(() -> {
                    if (done == null) return;  // Stays asked for: the small picture will do.
                    asked.remove(key);
                    sharp.put(key, done);
                    changed.run();
                });
            });
        }
        if (wantSharp) { b = sharp.get(half ? key - 2000 : key + 2000); if (b != null) return b; }  // The other size, meanwhile.
        Bitmap[] all = small[dark ? 1 : 0];
        if (all == null && asked.add(dark ? -2 : -1)) loadSmall(dark);
        return all == null ? null : all[i];
    }

    /** The globe's pieces take much memory and are quick to load again. */
    void rest() { if (sharp.size() > 6 * 1024) sharp.trimToSize(6 * 1024); }

    void trim() { sharp.evictAll(); }

    private final int[] own = new int[SPOTS];

    /** One piece's colors. Android 6 ignores the offset drawBitmapMesh takes, so they have to start at 0. */
    private int[] corners(int[] all, int piece) { System.arraycopy(all, piece * SPOTS, own, 0, SPOTS); return own; }

    private static float smooth(float x, float from, float to) {
        float t = Math.max(0, Math.min(1, (x - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private android.graphics.ColorMatrixColorFilter gold;
    private float goldFor = -1;
    private static float[] goldNumbers;
    private static final float[] NEAR_NUMBERS = {0x8a / 255f, 0, 0, 0, 0,  0, 0x9a / 255f, 0, 0, 0,  0, 0, 0x90 / 255f, 0, 0,  0, 0, 0, 1, 0};

    /** What one of these filters does, as Android's ColorMatrix has it. Android 6 doesn't tell. */
    static float[] numbers(android.graphics.ColorFilter f) { return f == null ? null : f == NEAR ? NEAR_NUMBERS : goldNumbers; }

    /** Turns the night picture's pale lights to gold and its ground nearly black. amount: 0 leaves it like the photos used close in. */
    private android.graphics.ColorFilter gold(float amount) {
        if (amount <= 0) return null;
        if (gold == null || goldFor != amount) {
            float[] to = {1.75f, 0.25f, -0.25f, 0, -34,  0.95f, 0.5f, -0.2f, 0, -31,  0.45f, 0.1f, 0.12f, 0, -14,  0, 0, 0, 1, 0};
            for (int i = 0; i < 20; i++) to[i] = to[i] * amount + (i % 6 == 0 ? 1 - amount : 0);
            gold = new android.graphics.ColorMatrixColorFilter(to);
            goldNumbers = to;
            goldFor = amount;
        }
        return gold;
    }

    private static final int AROUND = 72;
    private static final float INNER = 0.45f, OUTER = 1.2f;  // In globe radii.
    private Bitmap air, rim;
    private final float[] ring = new float[(AROUND + 1) * 4];
    private final float[] edge = new float[ring.length];
    private final int[] ringColors = new int[(AROUND + 1) * 2];

    /** The air: a haze that thickens to a bright line at the globe's edge and glows a little beyond, where the sun reaches it. */
    void drawAir(Canvas c, double cx, double cy, float radius, float w, float h, float amount, Sun sun) {
        if (air == null) {
            int tall = 512;
            air = Bitmap.createBitmap(2, tall, Bitmap.Config.ARGB_8888);
            rim = Bitmap.createBitmap(2, 64, Bitmap.Config.ARGB_8888);  // Darker towards the edge, all the way round.
            for (int y = 0; y < 64; y++) { int dark = (int) (0x60 * Math.max(0, y / 63.0 - 0.27) / 0.73) << 24 | 0x02060e; rim.setPixel(0, y, dark); rim.setPixel(1, y, dark); }
            for (int y = 0; y < tall; y++) {
                double d = INNER + (OUTER - INNER) * (y + 0.5) / tall, a, white;
                if (d < 1) {
                    double thick = 1 - Math.sqrt(1 - d * d);
                    a = 0.62 * Math.pow(thick, 1.7) + 0.38 * Math.exp((d - 1) / 0.012);
                    white = Math.pow(thick, 6);
                } else {
                    a = 0.8 * Math.exp((1 - d) / 0.011) + 0.2 * Math.exp((1 - d) / 0.05);
                    white = Math.exp((1 - d) / 0.008);
                    a *= Math.min(1, (OUTER - d) / 0.08);
                }
                int color = (int) (255 * Math.min(1, a)) << 24 | (int) (84 + 116 * white) << 16 | (int) (146 + 80 * white) << 8 | 255;
                air.setPixel(0, y, color);
                air.setPixel(1, y, color);
            }
        }
        double lat0 = Math.toRadians(Geo.lat(cy)), lon0 = 2 * Math.PI * cx - Math.PI;
        double sl = Math.sin(lon0), cl = Math.cos(lon0), s0 = Math.sin(lat0), c0 = Math.cos(lat0);
        double east = sun.level * (sun.sinEast * cl - sun.cosEast * sl), north = c0 * sun.up - s0 * sun.level * (sun.cosEast * cl + sun.sinEast * sl);
        for (int i = 0; i <= AROUND; i++) {
            double t = 2 * Math.PI * i / AROUND, x = Math.cos(t), y = Math.sin(t);
            float high = (float) (x * east + y * north), lit = sun.on ? 0.07f + 0.93f * smooth(high, -0.3f, 0.2f) : 0.8f;
            float warm = sun.on ? Math.max(0, 1 - Math.abs(high + 0.1f) / 0.12f) * 0.8f : 0;
            int color = (int) (255 * lit * amount) << 24 | 0xff0000 | (int) (255 - 70 * warm) << 8 | (int) (255 - 150 * warm);
            for (int side = 0; side < 2; side++) {
                float r = radius * (side == 0 ? INNER : OUTER);
                int k = side * (AROUND + 1) + i;
                ring[2 * k] = w / 2 + (float) x * r;
                ring[2 * k + 1] = h / 2 - (float) y * r;
                ringColors[k] = side == 0 ? color | 0xffffff : color;
            }
        }
        image.setColorFilter(null);
        for (int i = 0; i < edge.length; i += 2) {
            boolean outer = i >= edge.length / 2;
            edge[i] = w / 2 + (ring[i] - w / 2) * (outer ? 1 / OUTER : 1);
            edge[i + 1] = h / 2 + (ring[i + 1] - h / 2) * (outer ? 1 / OUTER : 1);
        }
        image.setAlpha((int) (255 * amount));
        c.drawBitmapMesh(rim, AROUND, 1, edge, 0, null, 0, image);
        image.setAlpha(255);
        c.drawBitmapMesh(air, AROUND, 1, ring, 0, ringColors, 0, image);
    }

    /**
     * cx, cy: the middle of the view in flat map coordinates. scale: pixels across the flat world. radius: of the globe.
     * round: 0 is flat, 1 is a globe. busy: the zoom is changing, so make do with the pictures at hand.
     */
    void draw(Canvas c, double cx, double cy, double scale, float radius, float round, float w, float h, boolean wantSharp, boolean busy, Sun sun) {
        // The photos used close in are darker and greener than this picture; match them, so filling in is less of a jump.
        android.graphics.ColorFilter match = wantSharp && scale < 512 * 20 ? null : NEAR;
        double lat0 = Math.toRadians(Geo.lat(cy)), lon0 = 2 * Math.PI * cx - Math.PI;
        float s0 = (float) Math.sin(lat0), c0 = (float) Math.cos(lat0), sl = (float) Math.sin(lon0), cl = (float) Math.cos(lon0);
        if (round > 0) {
            for (int j = 0, k = 0; j < GY; j++) for (int i = 0; i < GX; i++, k++) {
                float sd = sinLon[i] * cl - cosLon[i] * sl, cd = cosLon[i] * cl + sinLon[i] * sl;
                float e = cosLat[j] * sd, n = c0 * sinLat[j] - s0 * cosLat[j] * cd;
                front[k] = s0 * sinLat[j] + c0 * cosLat[j] * cd > 0;
                if (!front[k]) {  // Behind the edge: hold it on the edge.
                    float len = (float) Math.sqrt(e * e + n * n);
                    if (len > 1e-4f) { e /= len; n /= len; }
                }
                ballX[k] = w / 2 + e * radius;
                ballY[k] = h / 2 - n * radius;
            }
        }
        hold = busy;
        light(sun, round);
        if (c == null) return;
        // Drawn by the processor, for the glass, a color filter together with corner colors crashes Android 6.
        final boolean filters = c.isHardwareAccelerated();
        for (int row = 0; row < ROWS; row++) for (int col = 0; col < COLS; col++) {
            int p = row * COLS + col;
            if (!shape(row, col, cx, cy, scale, round, w, h)) continue;
            float wide = wantSharp ? Math.max(x1 - x0, y1 - y0) : 0;
            if (least[p] < 1) {
                Bitmap b = piece(p, false, wide);
                image.setColorFilter(filters || !sun.on || round <= 0 ? match : null);
                if (b != null) c.drawBitmapMesh(b, CELLS, CELLS, mesh, 0, sun.on && round > 0 ? corners(light, p) : null, 0, image);
            }
            if (most[p] > 0) {
                Bitmap b = piece(p, true, wide);
                image.setColorFilter(filters || least[p] == 1 ? gold(round) : null);
                if (b != null) c.drawBitmapMesh(b, CELLS, CELLS, mesh, 0, least[p] < 1 ? corners(shades, p) : null, 0, image);
            }
        }
    }

    private float x0, y0, x1, y1;

    /** Places the corners of a piece, after draw() has turned the globe. False if none of it is in view. */
    private boolean shape(int row, int col, double cx, double cy, double scale, float round, float w, float h) {
        // Whichever copy of this piece is nearest, across the date line.
        double shift = Math.round(cx - (col + 0.5) / COLS);
        boolean any = round == 0;
        x0 = y0 = 1e9f; x1 = y1 = -1e9f;
        for (int j = 0, m = 0; j <= CELLS; j++) for (int i = 0; i <= CELLS; i++) {
            int gx = col * CELLS + i, gy = row * CELLS + j, k = gy * GX + gx;
            float x = 0, y = 0;
            if (round < 1) {
                x = (float) (((double) gx / (GX - 1) + shift - cx) * scale + w / 2);
                y = (float) ((flatY[gy] - cy) * scale + h / 2);
            }
            if (round > 0) {
                any |= front[k];
                x += (ballX[k] - x) * round;
                y += (ballY[k] - y) * round;
            }
            mesh[m++] = x; mesh[m++] = y;
            x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
        }
        return any && x1 >= 0 && y1 >= 0 && x0 <= w && y0 <= h;
    }

    private final Paint over = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final int[] tint = new int[SPOTS];

    /** Lays weather over what draw() has just drawn, with the same numbers. dim: how much darker it gets at night. */
    void drape(Canvas c, Bitmap[] parts, double cx, double cy, double scale, float round, float w, float h, float amount, float dim) {
        for (int p = 0; p < parts.length; p++) {
            if (parts[p] == null || !shape(p / COLS, p % COLS, cx, cy, scale, round, w, h)) continue;
            for (int i = 0; i < SPOTS; i++) tint[i] = shade(amount, dim * (shades[p * SPOTS + i] >>> 24) / 255);
            c.drawBitmapMesh(parts[p], CELLS, CELLS, mesh, 0, tint, 0, over);
        }
    }

    /** White at this strength, darkened: for the corners of a mesh. */
    static int shade(float amount, float dark) {
        int v = (int) (255 * (1 - dark));
        return (int) (255 * amount) << 24 | v << 16 | v << 8 | v;
    }
}
