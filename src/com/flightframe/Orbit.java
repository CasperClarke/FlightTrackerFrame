package com.flightframe;

/**
 * The way of something that circles the earth, from the orbital elements CelesTrak publishes, worked out with the usual
 * model for them, SGP4 (Hoots and Roehrich, Spacetrack Report 3, as corrected by Vallado and others in 2006). Only for
 * low orbits, which is all that is shown. Good to a few kilometers for a day or two after the elements were made.
 */
final class Orbit {
    private static final double RADIUS = 6378.135, KE = 60 / Math.sqrt(RADIUS * RADIUS * RADIUS / 398600.8), J2 = 0.001082616, J3 = -0.00000253881, J4 = -0.00000165597, TWO_PI = 2 * Math.PI;
    static final double SKY_KM = 6371;

    final String name;
    final int number;
    final long epoch;      // Clock milliseconds.
    final double tilt;     // In degrees.
    private final double e0, i0, node0, arg0, mean0, bstar, n0, a0, cosi, sini, con41, x1mth2, x7thm1, eta, c1, c4, c5, d2, d3, d4, t2, t3, t4, t5, omgc, xmc, delmo, sinmao, mdot, argdot, nodedot, nodecf, xlc, ayc;
    private final boolean simple;

    /** Angles in degrees, motion in turns a day, as published. */
    Orbit(String name, int number, long epoch, double motion, double ecc, double incl, double node, double arg, double mean, double drag) {
        this.name = name; this.number = number; this.epoch = epoch; tilt = incl;
        e0 = ecc; i0 = Math.toRadians(incl); node0 = Math.toRadians(node); arg0 = Math.toRadians(arg); mean0 = Math.toRadians(mean); bstar = drag;
        double no = motion * TWO_PI / 1440;
        cosi = Math.cos(i0); sini = Math.sin(i0);
        double cos2 = cosi * cosi, eo2 = e0 * e0, om2 = 1 - eo2, rt = Math.sqrt(om2);
        double ak = Math.pow(KE / no, 2.0 / 3), d1 = 0.75 * J2 * (3 * cos2 - 1) / (rt * om2), del = d1 / (ak * ak);
        double ad = ak * (1 - del * del - del * (1.0 / 3 + 134 * del * del / 81));
        del = d1 / (ad * ad);
        n0 = no / (1 + del);
        a0 = Math.pow(KE / n0, 2.0 / 3);
        double po = a0 * om2, con42 = 1 - 5 * cos2, posq = po * po, rp = a0 * (1 - e0);
        con41 = -con42 - cos2 - cos2;
        simple = rp < 220 / RADIUS + 1;
        double sfour = 78 / RADIUS + 1, qz = Math.pow((120 - 78) / RADIUS, 4), low = (rp - 1) * RADIUS;
        if (low < 156) { double s = low < 98 ? 20 : low - 78; qz = Math.pow((120 - s) / RADIUS, 4); sfour = s / RADIUS + 1; }
        double pinv = 1 / posq, tsi = 1 / (a0 - sfour), eeta;
        eta = a0 * e0 * tsi;
        double eta2 = eta * eta;
        eeta = e0 * eta;
        double psi = Math.abs(1 - eta2), coef = qz * Math.pow(tsi, 4), coef1 = coef / Math.pow(psi, 3.5);
        double cc2 = coef1 * n0 * (a0 * (1 + 1.5 * eta2 + eeta * (4 + eta2)) + 0.375 * J2 * tsi / psi * con41 * (8 + 3 * eta2 * (8 + eta2)));
        c1 = bstar * cc2;
        double cc3 = e0 > 1e-4 ? -2 * coef * tsi * (J3 / J2) * n0 * sini / e0 : 0;
        x1mth2 = 1 - cos2;
        c4 = 2 * n0 * coef1 * a0 * om2 * (eta * (2 + 0.5 * eta2) + e0 * (0.5 + 2 * eta2)
                - J2 * tsi / (a0 * psi) * (-3 * con41 * (1 - 2 * eeta + eta2 * (1.5 - 0.5 * eeta)) + 0.75 * x1mth2 * (2 * eta2 - eeta * (1 + eta2)) * Math.cos(2 * arg0)));
        c5 = 2 * coef1 * a0 * om2 * (1 + 2.75 * (eta2 + eeta) + eeta * eta2);
        double cos4 = cos2 * cos2, t1 = 1.5 * J2 * pinv * n0, tt = 0.5 * t1 * J2 * pinv, tq = -0.46875 * J4 * pinv * pinv * n0;
        mdot = n0 + 0.5 * t1 * rt * con41 + 0.0625 * tt * rt * (13 - 78 * cos2 + 137 * cos4);
        argdot = -0.5 * t1 * con42 + 0.0625 * tt * (7 - 114 * cos2 + 395 * cos4) + tq * (3 - 36 * cos2 + 49 * cos4);
        double xhdot = -t1 * cosi;
        nodedot = xhdot + (0.5 * tt * (4 - 19 * cos2) + 2 * tq * (3 - 7 * cos2)) * cosi;
        omgc = bstar * cc3 * Math.cos(arg0);
        xmc = e0 > 1e-4 ? -2.0 / 3 * coef * bstar / eeta : 0;
        nodecf = 3.5 * om2 * xhdot * c1;
        t2 = 1.5 * c1;
        xlc = -0.25 * (J3 / J2) * sini * (3 + 5 * cosi) / (Math.abs(cosi + 1) > 1.5e-12 ? 1 + cosi : 1.5e-12);
        ayc = -0.5 * (J3 / J2) * sini;
        delmo = Math.pow(1 + eta * Math.cos(mean0), 3);
        sinmao = Math.sin(mean0);
        x7thm1 = 7 * cos2 - 1;
        double c1s = c1 * c1;
        d2 = 4 * a0 * tsi * c1s;
        double temp = d2 * tsi * c1 / 3;
        d3 = (17 * a0 + sfour) * temp;
        d4 = 0.5 * temp * a0 * tsi * (221 * a0 + 31 * sfour) * c1;
        t3 = d2 + 2 * c1s;
        t4 = 0.25 * (3 * d3 + c1 * (12 * d2 + 10 * c1s));
        t5 = 0.2 * (3 * d4 + 12 * c1 * d3 + 6 * d2 * d2 + 15 * c1s * (2 * d2 + c1s));
    }

    /** Where it is among the stars, in km from the middle of the earth; null when it must have come down by then. */
    double[] at(long when) {
        double t = (when - epoch) / 60000.0, sq = t * t;
        double xm = mean0 + mdot * t, arg = arg0 + argdot * t, node = node0 + nodedot * t + nodecf * sq, m = xm;
        double ta = 1 - c1 * t, te = bstar * c4 * t, tl = t2 * sq;
        if (!simple) {
            double dm = xmc * (Math.pow(1 + eta * Math.cos(xm), 3) - delmo), both = omgc * t + dm;
            m = xm + both;
            arg -= both;
            ta -= d2 * sq + d3 * sq * t + d4 * sq * sq;
            te += bstar * c5 * (Math.sin(m) - sinmao);
            tl += t3 * sq * t + sq * sq * (t4 + t * t5);
        }
        double a = Math.pow(KE / n0, 2.0 / 3) * ta * ta, n = KE / Math.pow(a, 1.5), e = Math.max(1e-6, e0 - te);
        if (e >= 1 || a < 0.95) return null;
        m += n0 * tl;
        double u0 = m + arg;  // The mean angle from the node.
        double axn = e * Math.cos(arg), temp = 1 / (a * (1 - e * e)), ayn = e * Math.sin(arg) + temp * ayc, u = (u0 + temp * xlc * axn) % TWO_PI;
        double eo = u;
        for (int i = 0; i < 10; i++) {
            double s = Math.sin(eo), c = Math.cos(eo), step = (u - ayn * c + axn * s - eo) / (1 - c * axn - s * ayn);
            step = Math.max(-0.95, Math.min(0.95, step));
            eo += step;
            if (Math.abs(step) < 1e-12) break;
        }
        double s = Math.sin(eo), c = Math.cos(eo), ecose = axn * c + ayn * s, esine = axn * s - ayn * c, el2 = axn * axn + ayn * ayn, pl = a * (1 - el2);
        if (pl < 0) return null;
        double rl = a * (1 - ecose), beta = Math.sqrt(1 - el2), q = esine / (1 + beta);
        double sinu = a / rl * (s - ayn - axn * q), cosu = a / rl * (c - axn + ayn * q), su = Math.atan2(sinu, cosu), sin2 = 2 * cosu * sinu, cos2 = 1 - 2 * sinu * sinu;
        double j = 0.5 * J2 / pl, jj = j / pl, r = rl * (1 - 1.5 * jj * beta * con41) + 0.5 * j * x1mth2 * cos2;
        su -= 0.25 * jj * x7thm1 * sin2;
        double no = node + 1.5 * jj * cosi * sin2, in = i0 + 1.5 * jj * cosi * sini * cos2;
        if (r < 1) return null;
        double ss = Math.sin(su), cs = Math.cos(su), sn = Math.sin(no), cn = Math.cos(no), ci = Math.cos(in), si = Math.sin(in);
        return new double[] {r * RADIUS * (cn * cs - sn * ci * ss), r * RADIUS * (sn * cs + cn * ci * ss), r * RADIUS * si * ss};
    }

    /** How far the earth has turned, in radians. */
    static double turned(long when) {
        double d = when / 86400000.0 + 2440587.5 - 2451545.0, c = d / 36525;
        return Math.toRadians((280.46061837 + 360.98564736629 * d + 0.000387933 * c * c) % 360);
    }

    /** Latitude and longitude of the ground below it, and its height in km. Null when it must have come down. */
    double[] over(long when) {
        double[] p = at(when);
        if (p == null) return null;
        double lon = Math.toDegrees(Math.atan2(p[1], p[0]) - turned(when)), flat = Math.hypot(p[0], p[1]), lat = Math.atan2(p[2], flat), f = 0.00669438, k = 1;
        for (int i = 0; i < 4; i++) {  // The earth isn't quite round.
            k = 1 / Math.sqrt(1 - f * Math.sin(lat) * Math.sin(lat));
            lat = Math.atan2(p[2] + 6378.137 * k * f * Math.sin(lat), flat);
        }
        return new double[] {Math.toDegrees(lat), ((lon + 540) % 360 + 360) % 360 - 180, flat / Math.cos(lat) - 6378.137 * k};
    }

    /** Where the plane of its orbit crosses the equator northward at that time, in radians among the stars. */
    double node(long when) { return node0 + nodedot * (when - epoch) / 60000.0; }

    double minutes() { return TWO_PI / n0; }

    /** Seen from a place: how high above the horizon, in degrees, and in which direction. */
    double[] seen(long when, double lat, double lon) {
        double[] o = over(when);
        if (o == null) return null;
        double[] a = point(lat, lon, 0), b = point(o[0], o[1], o[2]), d = {b[0] - a[0], b[1] - a[1], b[2] - a[2]};
        double up = (d[0] * a[0] + d[1] * a[1] + d[2] * a[2]) / SKY_KM / Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
        return new double[] {Math.toDegrees(Math.asin(up)), Geo.bearing(lat, lon, o[0], o[1])};
    }

    private static double[] point(double lat, double lon, double high) {
        double a = Math.toRadians(lat), o = Math.toRadians(lon), r = SKY_KM + high;
        return new double[] {r * Math.cos(a) * Math.cos(o), r * Math.cos(a) * Math.sin(o), r * Math.sin(a)};
    }

    /** One time it comes over a place. */
    static final class Pass { long rises, best, sets; double high; String from; boolean visible; }

    /** The next time it stands at least 30 degrees above the horizon, within the given hours, or null. Takes some thousand steps. */
    Pass next(long from, double lat, double lon, int hours, boolean onlyVisible) {
        Sun sun = new Sun();
        Pass p = null;
        for (long t = from; t < from + hours * 3600000L; t += 20000) {
            double[] s = seen(t, lat, lon);
            if (s == null) return null;
            if (s[0] > 10) {
                if (p == null) { p = new Pass(); p.rises = t; p.from = Geo.compass(s[1]); }
                if (s[0] > p.high) { p.high = s[0]; p.best = t; }
            } else if (p != null) {
                p.sets = t;
                sun.set(p.best);
                // To be seen, it has to be in sunlight while the sky is dark.
                p.visible = sun.high(lat, lon) < -0.1 && lit(p.best, sun);
                if (p.high >= 30 && (p.visible || !onlyVisible)) return p;
                p = null;
            } else if (s[0] < -20) t += 100000;
        }
        return null;
    }

    /** Whether it is out of the earth's shadow. */
    private boolean lit(long when, Sun sun) {
        double[] o = over(when);
        double r = SKY_KM + o[2], high = sun.high(o[0], o[1]);
        return high > 0 || r * Math.sqrt(1 - high * high) > SKY_KM;
    }
}
