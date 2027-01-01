package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import org.json.JSONArray;
import org.json.JSONException;

/**
 * Pictures of trains: each vehicle from above, for the map, and from the side, for the card. Lines X of the livery file hold their steps,
 * drawn as the ships' are; 40 units are a meter, the front is to the left, the rails or the middle are at 230. Only what is on the screen is
 * painted, on the trains' worker, and only a few pictures are kept. Main thread, but for the painting.
 */
final class TrainArt {
    static final float UNIT = 40, RAIL = 230, TALL = 5.4f, ACROSS = 3.7f, PLATFORM = 11;  // Meters that a picture from the side is high, and one from above is wide.
    private static final int MOST = 1500 * 1024;

    private final Context context;
    private final Executor worker;
    private final Typeface font;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> pictures = new LruCache<String, Bitmap>(MOST) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); } };
    private final Map<String, Object[]> wanted = new HashMap<>();
    private final Set<String> failed = new HashSet<>();
    private boolean painting;
    private Rails of;

    TrainArt(Context context, Executor worker, Typeface font, Runnable changed) { this.context = context; this.worker = worker; this.font = font; this.changed = changed; }

    void clear() { trim(); wanted.clear(); failed.clear(); signs.clear(); of = null; }
    void trim() { pictures.evictAll(); for (Map<Rails.Kind, Bitmap> m : ready) m.clear(); }

    /** From above, or null while it isn't painted. perMeter: pixels; broad: how much wider than it is. */
    Bitmap top(Rails r, Rails.Kind k, float perMeter, float broad) { return of(r, k, perMeter, broad, 0); }
    /** From the side. */
    Bitmap side(Rails r, Rails.Kind k, float perMeter) { return of(r, k, perMeter, 1, 1); }
    /** Its lit windows alone. */
    Bitmap lit(Rails r, Rails.Kind k, float perMeter) { return of(r, k, perMeter, 1, 2); }

    private Bitmap of(Rails r, Rails.Kind k, float perMeter, float broad, int how) {  // 0 from above, 1 from the side, 2 its lights.
        if (of != r) { clear(); of = r; }
        Map<Rails.Kind, Bitmap> quick = ready[how];
        float size = perMeter * broad;
        if (sizes[how] != size) { quick.clear(); sizes[how] = size; }
        Bitmap b = quick.get(k);
        if (b != null) return b;
        String key = how + k.head + "\t" + size;
        if ((b = pictures.get(key)) != null) { quick.put(k, b); return b; }
        if (!failed.contains(key) && !wanted.containsKey(key)) { wanted.put(key, new Object[] {k, perMeter, broad, how}); if (!painting) { painting = true; main.post(this::paint); } }
        return null;
    }
    // Looked for at every drawing, so without making up a name for each.
    @SuppressWarnings("unchecked") private final Map<Rails.Kind, Bitmap>[] ready = new Map[] {new SmallMap(), new SmallMap(), new SmallMap()};
    private final float[] sizes = new float[3];
    private static final class SmallMap extends java.util.LinkedHashMap<Rails.Kind, Bitmap> { @Override protected boolean removeEldestEntry(Map.Entry<Rails.Kind, Bitmap> e) { return size() > 24; } }

    private void paint() {
        if (wanted.isEmpty()) { painting = false; return; }
        final Map<String, Object[]> now = new HashMap<>(wanted);
        final Rails r = of;
        worker.execute(() -> {
            final Map<String, Bitmap> done = new HashMap<>();
            for (Map.Entry<String, Object[]> e : now.entrySet()) try {
                Object[] o = e.getValue();
                done.put(e.getKey(), paint(r.line(context, (Rails.Kind) o[0]), ((Rails.Kind) o[0]).metres, (Float) o[1], (Float) o[2], (Integer) o[3], font));
            } catch (IOException | JSONException | RuntimeException | OutOfMemoryError x) { Log.w("FlightFrame", "train " + e.getKey(), x); }
            main.post(() -> {
                painting = false;
                if (of != r) return;
                for (String k : now.keySet()) { wanted.remove(k); Bitmap b = done.get(k); if (b == null) failed.add(k); else pictures.put(k, b); }
                if (!wanted.isEmpty()) { painting = true; paint(); }
                changed.run();
            });
        });
    }

    static Bitmap paint(String line, float metres, float perMeter, float broad, int how, Typeface font) throws JSONException {
        boolean top = how == 0;
        float across = line.startsWith("ZP") ? PLATFORM : ACROSS, high = top ? across * broad : TALL;
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(metres * perMeter)), Math.max(1, (int) Math.ceil(high * perMeter)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(b.getWidth() / (metres * UNIT), b.getHeight() / ((top ? across : TALL) * UNIT));
        c.translate(0, top ? across * UNIT / 2 - RAIL : (TALL - 0.1f) * UNIT - RAIL);
        ShipArt.Steps s = new ShipArt.Steps(c, font, how == 2);
        s.tall = 40; s.pale = 150;  // The pale ones are their frames.
        s.draw(new JSONArray(line.split("\t", 5)[top ? 4 : 3]), null);
        if (how == 2) c.drawColor(0xffffd98a, android.graphics.PorterDuff.Mode.SRC_IN);
        return b;
    }

    // ------------------------------------------------------------ signs for trains seen from far away

    static final float SIGN = 20, SIGN_HIGH = 12, LONG = 14, WIDE = 7.6f;  // The picture of one vehicle, and the vehicle in it.
    private static final int SHARP = 2;  // They are turned and made longer, so there are more dots than it takes.
    private final Map<String, Bitmap> signs = new java.util.LinkedHashMap<String, Bitmap>(32, 0.75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) { return size() > 48; } };
    @SuppressWarnings("unchecked") private final Map<Rails.Look, Bitmap>[] quick = new Map[] {new java.util.WeakHashMap<>(), new java.util.WeakHashMap<>(), new java.util.WeakHashMap<>(), new java.util.WeakHashMap<>()};

    /** A locomotive that points left, or a car, from above in its railroad's colors: simpler than the real ones, which would be too small to tell. */
    Bitmap sign(Rails.Look l, boolean first, boolean picked, float unit) {
        Map<Rails.Look, Bitmap> q = quick[(first ? 1 : 0) + (picked ? 2 : 0)];
        Bitmap b = q.get(l);
        if (b != null && b.getWidth() == Math.round(SIGN * unit * SHARP)) return b;
        String key = l.nose + "," + l.body + "," + l.stripe + first + picked + unit;
        b = signs.get(key);
        if (b == null) signs.put(key, b = sign(l.nose, l.body, l.stripe, first, picked, unit * SHARP));
        q.put(l, b);
        return b;
    }

    private static Bitmap sign(int nose, int body, int stripe, boolean first, boolean picked, float unit) {
        Bitmap b = Bitmap.createBitmap(Math.round(SIGN * unit), Math.round(SIGN_HIGH * unit), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(unit, unit);
        c.translate(SIGN / 2, SIGN_HIGH / 2);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(picked ? 0xffffffff : 0xff1b2730);  // A dark edge holds a pale train together on pale ground; the chosen one has a white one.
        c.drawPath(shape(first, picked ? 1.5f : 0.9f), p);
        p.setColor(first ? nose : body);
        Path in = shape(first, 0);
        c.drawPath(in, p);
        c.clipPath(in);
        p.setColor(0x38ffffff);
        c.drawRect(-LONG, -WIDE / 2, LONG, -WIDE / 2 + 1.5f, p);  // Light from one side, shade on the other.
        p.setColor(0x30000000);
        c.drawRect(-LONG, WIDE / 2 - 1.5f, LONG, WIDE / 2, p);
        p.setColor(stripe);
        c.drawRect(first ? -LONG / 2 + 5.4f : -LONG, -1, LONG, 1, p);
        if (first) { p.setColor(0xff14202a); c.drawRoundRect(new RectF(-LONG / 2 + 2.6f, -2.5f, -LONG / 2 + 4.4f, 2.5f), 0.8f, 0.8f, p); }
        return b;
    }

    private static Path shape(boolean first, float more) {
        float a = -LONG / 2 + 0.5f - more, z = LONG / 2 - 0.5f + more, h = WIDE / 2 + more;
        Path p = new Path();
        if (!first) { p.addRoundRect(new RectF(a, -h, z, h), 1.4f + more, 1.4f + more, Path.Direction.CW); return p; }
        p.moveTo(z, -h);
        p.lineTo(a + 5, -h);
        p.cubicTo(a + 1.6f, -h, a, -h * 0.55f, a, 0);
        p.cubicTo(a, h * 0.55f, a + 1.6f, h, a + 5, h);
        p.lineTo(z, h);
        p.close();
        return p;
    }
}
