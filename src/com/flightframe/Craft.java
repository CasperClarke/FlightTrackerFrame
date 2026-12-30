package com.flightframe;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The drawing of a spacecraft, or of a part of a rocket, from the livery file, in meters. tools/liveries/spacecraft.py explains the lines. */
final class Craft {
    private static volatile Map<String, Craft> all = new HashMap<>();

    /** Null when the file has none by this name: then the app draws its own simple one. */
    static Craft of(String name) { return all.get(name); }

    /** Changes with every livery file. */
    static Object mark() { return all; }

    /** The spacecraft that text begins with, or with anywhere has in it, of those the file draws this part of: Mengzhou for "Mengzhou 2" when it has a "Mengzhou up". Empty if none. */
    static String named(String text, String part, boolean anywhere) {
        String best = "", in = text.toLowerCase(java.util.Locale.US);
        for (String s : all.keySet()) {
            int n = s.length() - part.length() - 1;
            if (n <= best.length() || !s.endsWith(part) || s.charAt(n) != ' ') continue;
            String name = s.substring(0, n).toLowerCase(java.util.Locale.US);
            int at = anywhere ? in.indexOf(name) : in.startsWith(name) ? 0 : -1;
            // Not a Dragon for Dragonfly.
            if (at >= 0 && (at == 0 || !Character.isLetter(in.charAt(at - 1))) && (at + n == in.length() || !Character.isLetter(in.charAt(at + n)))) best = s.substring(0, n);
        }
        return best;
    }

    /** Lines of a livery file. One that is no good is left out. Returns how many were taken. */
    static int take(List<String> lines) {
        Map<String, Craft> found = new HashMap<>();
        for (String l : lines) try { if (found.size() < 500) found.put(l.substring(0, l.indexOf('|')), new Craft(l)); } catch (RuntimeException e) { android.util.Log.w("FlightFrame", "spacecraft left out: " + l.substring(0, Math.min(60, l.length()))); }
        all = found;
        return found.size();
    }

    final float across;  // How wide it is.
    private String[] steps;  // Until it is drawn for the first time.
    private Path[] paths;
    private Paint[] paints;
    private final RectF bounds = new RectF();

    private Craft(String line) {
        String[] f = line.split("\\|");
        across = Float.parseFloat(f[1]);
        if (f.length < 3 || f.length > 500 || !(across > 0.1f && across < 1000)) throw new IllegalArgumentException("odd");
        steps = java.util.Arrays.copyOfRange(f, 2, f.length);
        for (String s : steps) paint(s.substring(0, s.indexOf(' ')), true);
    }

    private static int color(String s) {
        if (s.length() != 6 && s.length() != 8) throw new IllegalArgumentException(s);
        return (int) Long.parseLong(s, 16) | (s.length() == 6 ? 0xff000000 : 0);
    }

    private static Paint paint(String s, boolean check) {
        int line = s.indexOf('~'), fade = s.indexOf('@');
        String[] c = s.substring(0, line > 0 ? line : fade > 0 ? fade : s.length()).split(">");
        int[] colors = new int[c.length];
        for (int i = 0; i < c.length; i++) colors[i] = color(c[i]);
        float wide = line > 0 ? Float.parseFloat(s.substring(line + 1)) : 0;
        float[] at = new float[4];
        if (fade > 0) { String[] n = s.substring(fade + 1).split(","); for (int i = 0; i < 4; i++) at[i] = Float.parseFloat(n[i]); }
        if (fade > 0 && colors.length < 2 || line > 0 && !(wide > 0)) throw new IllegalArgumentException(s);
        if (check) return null;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(fade > 0 ? 0xff000000 : colors[0]);
        if (line > 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(wide); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
        if (fade > 0) p.setShader(new LinearGradient(at[0], at[1], at[2], at[3], colors, null, Shader.TileMode.CLAMP));
        return p;
    }

    /** Where it is, around its 0, 0. Only from the screen's own thread. */
    RectF bounds() {
        load();
        return bounds;
    }

    /** At 0, 0 of the canvas. Only from the screen's own thread. */
    void draw(Canvas c) {
        load();
        for (int i = 0; i < paths.length; i++) c.drawPath(paths[i], paints[i]);
    }

    private void load() {
        if (paths == null) {
            RectF one = new RectF();
            Path[] made = new Path[steps.length];
            paints = new Paint[steps.length];
            for (int i = 0; i < steps.length; i++) {
                int cut = steps[i].indexOf(' ');
                made[i] = new Path();
                paints[i] = paint(steps[i].substring(0, cut), false);
                try { SvgPath.append(made[i], steps[i].substring(cut + 1)); } catch (RuntimeException e) { made[i].rewind(); }
                made[i].computeBounds(one, true);
                bounds.union(one);
            }
            paths = made;
            steps = null;
        }
    }
}
