package com.flightframe;

import android.graphics.Path;

/** Turns SVG path text into an Android Path. */
final class SvgPath {
    private final String s;
    private int i;

    private SvgPath(String s) { this.s = s; }

    static void append(Path p, String d) { new SvgPath(d).run(p); }

    private void run(Path p) {
        float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0;
        char cmd = 0, last = 0;
        while (true) {
            space();
            if (i >= s.length()) return;
            char ch = s.charAt(i);
            if (Character.isLetter(ch)) { cmd = ch; i++; }
            else if (cmd == 'M') cmd = 'L';
            else if (cmd == 'm') cmd = 'l';
            else if (cmd == 0 || cmd == 'z' || cmd == 'Z') throw new IllegalArgumentException("bad path");
            boolean rel = Character.isLowerCase(cmd);
            float ox = rel ? x : 0, oy = rel ? y : 0;
            char up = Character.toUpperCase(cmd);
            switch (up) {
                case 'M': x = ox + num(); y = oy + num(); p.moveTo(x, y); sx = x; sy = y; break;
                case 'L': x = ox + num(); y = oy + num(); p.lineTo(x, y); break;
                case 'H': x = ox + num(); p.lineTo(x, y); break;
                case 'V': y = oy + num(); p.lineTo(x, y); break;
                case 'C': case 'S': {
                    float ax, ay;
                    if (up == 'C') { ax = ox + num(); ay = oy + num(); }
                    else { boolean smooth = last == 'C' || last == 'S'; ax = smooth ? 2 * x - cx : x; ay = smooth ? 2 * y - cy : y; }
                    cx = ox + num(); cy = oy + num();
                    x = ox + num(); y = oy + num();
                    p.cubicTo(ax, ay, cx, cy, x, y);
                    break;
                }
                case 'Q': case 'T': {
                    if (up == 'Q') { cx = ox + num(); cy = oy + num(); }
                    else { boolean smooth = last == 'Q' || last == 'T'; cx = smooth ? 2 * x - cx : x; cy = smooth ? 2 * y - cy : y; }
                    x = ox + num(); y = oy + num();
                    p.quadTo(cx, cy, x, y);
                    break;
                }
                case 'A': {
                    float rx = num(), ry = num(), rot = num();
                    boolean large = flag(), sweep = flag();
                    float nx = ox + num(), ny = oy + num();
                    arc(p, x, y, nx, ny, rx, ry, rot, large, sweep);
                    x = nx; y = ny;
                    break;
                }
                case 'Z': p.close(); x = sx; y = sy; break;
                default: throw new IllegalArgumentException("bad path command " + cmd);
            }
            last = up;
        }
    }

    private static void arc(Path p, double x0, double y0, double x1, double y1, double rx, double ry, double deg,
                            boolean large, boolean sweep) {
        rx = Math.abs(rx); ry = Math.abs(ry);
        if (rx == 0 || ry == 0) { p.lineTo((float) x1, (float) y1); return; }
        if (x0 == x1 && y0 == y1) return;
        double f = Math.toRadians(deg), cos = Math.cos(f), sin = Math.sin(f);
        double dx = (x0 - x1) / 2, dy = (y0 - y1) / 2;
        double px = cos * dx + sin * dy, py = -sin * dx + cos * dy;
        double over = px * px / (rx * rx) + py * py / (ry * ry);
        if (over > 1) { rx *= Math.sqrt(over); ry *= Math.sqrt(over); }
        double den = rx * rx * py * py + ry * ry * px * px;
        double q = Math.sqrt(Math.max(0, (rx * rx * ry * ry - den) / den)) * (large == sweep ? -1 : 1);
        double cxp = q * rx * py / ry, cyp = -q * ry * px / rx;
        double cx = cos * cxp - sin * cyp + (x0 + x1) / 2, cy = sin * cxp + cos * cyp + (y0 + y1) / 2;
        double a = Math.atan2((py - cyp) / ry, (px - cxp) / rx), b = Math.atan2((-py - cyp) / ry, (-px - cxp) / rx);
        double turn = b - a;
        if (sweep && turn < 0) turn += 2 * Math.PI;
        if (!sweep && turn > 0) turn -= 2 * Math.PI;
        int n = (int) Math.ceil(Math.abs(turn) / (Math.PI / 2) - 1e-9);
        double step = turn / n, k = 4.0 / 3 * Math.tan(step / 4);
        for (int i = 0; i < n; i++) {
            double t0 = a + i * step, t1 = t0 + step;
            double ax = Math.cos(t0) - k * Math.sin(t0), ay = Math.sin(t0) + k * Math.cos(t0);
            double bx = Math.cos(t1) + k * Math.sin(t1), by = Math.sin(t1) - k * Math.cos(t1);
            double ex = Math.cos(t1), ey = Math.sin(t1);
            p.cubicTo((float) (cx + cos * rx * ax - sin * ry * ay), (float) (cy + sin * rx * ax + cos * ry * ay),
                    (float) (cx + cos * rx * bx - sin * ry * by), (float) (cy + sin * rx * bx + cos * ry * by),
                    (float) (cx + cos * rx * ex - sin * ry * ey), (float) (cy + sin * rx * ex + cos * ry * ey));
        }
    }

    private void space() {
        while (i < s.length() && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) i++;
    }

    private boolean flag() { space(); return s.charAt(i++) == '1'; }  // Flags may be packed together: "a1 1 0 01.5 2".

    private float num() {
        space();
        int start = i;
        boolean dot = false, digits = false;
        if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
        for (; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') digits = true;
            else if (c == '.' && !dot) dot = true;
            else if ((c == 'e' || c == 'E') && digits) {
                if (i + 1 < s.length() && (s.charAt(i + 1) == '-' || s.charAt(i + 1) == '+')) i++;
                dot = true;
            } else break;
        }
        return Float.parseFloat(s.substring(start, i));
    }
}
