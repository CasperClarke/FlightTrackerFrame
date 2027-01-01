package com.flightframe;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;

/** Tries out where trains are thought to be: standing for hours, late, backward, off their line, on a detour; and what the livery file alone can add. */
public class TrainChecks {
    static Rails r; static final long M = 60000, T = 1798800000000L; private static int bad;
    static void is(String what, boolean ok, Object got) { if (!ok) bad++; System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got)); }
    static Train.Stop stop(String code, long comes, long goes, String how) { Train.Stop s = new Train.Stop(); s.code = s.name = code; s.planned = s.comes = comes; s.leaves = s.goes = goes; s.left = how.equals("left"); s.here = how.equals("here"); return s; }
    static Train train(long at, double km, float speed) {  // From OTM to OSC, which it leaves at T and comes to two hours later.
        Rails.Station a = r.byCode.get("OSC"), b = r.byCode.get("CRN"); Rails.Way w = r.way(a, b);
        Train t = new Train(); t.id = "T5-31"; t.number = "5"; t.route = "California Zephyr"; t.provider = "Amtrak"; t.at = at; t.speed = speed; t.a = a; t.b = b; t.last = stop("OSC", T - 3 * M, T, "left"); t.next.add(stop("CRN", T + 40 * M, T + 42 * M, "")); t.next.add(stop("OMA", T + 180 * M, T + 180 * M, ""));
        t.x = t.rx = w.x((float) km); t.y = t.ry = w.y((float) km); t.still = speed >= 0 && speed < 4 ? at : 0; return t;
    }
    static void judge(Train t) { if (t.way != null || t.judged) return; Rails.Way w = t.a == null || t.b == null ? null : r.way(t.before, t.a, t.b), o = null; if (w == null || !w.known || w.nearest(t.x, t.y, 0)[1] > Train.OFF) { o = r.closest(t.x, t.y, 0.3f, t.heading); if (o == null) o = map(t.x, t.y, t.heading); } t.on(w, o); }
    static double off(Train t) { return Math.hypot(t.place.x - t.rx, t.place.y - t.ry) * Rails.kmPerWorld(t.ry); }
    static Train next(Train old, Train t) { Train u = Trains.after(old, t, t.at); judge(u); u.place(t.at); return u; }
    public static void main(String[] a) throws Exception {
        try (InputStream in = new FileInputStream("assets/liveries.txt")) { r = new Rails(in); }
        Train t = train(T + 5 * M, 8, 100); judge(t); t.place(T + 5 * M); float k0 = t.place.km; t.place(T + 7 * M);
        is("a moving train goes on", t.place.km - k0 > 3 && t.place.km - k0 < 3.6, t.place.km - k0);
        // Stands on the open line.
        Train s = next(t, train(T + 7 * M, 11, 0)); s.place(T + 8 * M); float k1 = s.place.km; s.place(T + 30 * M);
        is("one that stood when last heard isn't rolled on", Math.abs(s.place.km - k1) < 0.01 && s.place.stands, s.place.km - k1);
        for (int i = 1; i <= 40; i++) s = next(s, train(T + (7 + 4 * i) * M, 11.03, 0));
        is("stands for 160 minutes, counted", (T + 167 * M - s.still) / M == 160, (T + 167 * M - s.still) / M);
        is("it sits, so the map may leave", s.sits(T + 167 * M), s.stood + " reports");
        is("how late it is grows while it stands", s.late(T + 167 * M) == 127, s.late(T + 167 * M));
        s.place(T + 170 * M - 1000); float was = s.place.km; Train g = next(s, train(T + 170 * M, 12.5, 80));
        is("no jump when it goes on", Math.abs(g.place.km - was) < 0.2, g.place.km - was); double race = 0; for (int i = 1; i <= 300; i++) { float w0 = g.place.km; g.place(T + 170 * M + i * 1000); race = Math.max(race, (g.place.km - w0) * 3600); }
        is("but it follows", g.place.km > 12.5 + 400 / 60.0 - 3.8 && g.still == 0, g.place.km);
        is("without racing", race < 80 * 1.12, race + " km/h");
        // Out of one station and into the next, second by second.
        Train p = train(T - 2 * M, 0, 0); p.last = stop("OSC", T - 3 * M, T, "here"); p.x = p.rx = p.a.x; p.y = p.ry = p.a.y; judge(p); p.place(T - M); float from = p.place.km, end = p.way.length(), v0 = 0, pull = 0, slow = 0, v30 = 0, top = 0, last = 0; long off1 = 0;
        for (int i = -59; i < 45 * 60; i++) { float w0 = p.place.km; p.place(T + i * 1000L); float v = (p.place.km - w0) * 3600; pull = Math.max(pull, v - v0); slow = Math.max(slow, v0 - v); top = Math.max(top, v); v0 = v; if (off1 == 0 && p.place.km > from + 0.001) off1 = i; if (i == off1 + 30) v30 = v; if (w0 < end - 0.1 && p.place.km >= end - 0.1) last = v; }
        is("leaves slowly and gains speed", off1 > 0 && v30 > 5 && v30 < 45 && pull < 6, v30 + " km/h after 30 s, " + pull + " more in a second");
        is("slows down for the next one", last < 45 && slow < 8 && p.place.km > end - 0.05 && p.place.stands, last + " km/h 100 m before, " + slow + ", ends " + (end - p.place.km));
        is("never faster than that line allows", top < 127 * 1.12, top);
        Train near = train(T - 2 * M, 0, 0); near.last = stop("OSC", T - 3 * M, T, "here"); near.x = near.rx = near.a.x; near.y = near.ry = near.a.y; judge(near); near.place(T - M); int crawl = 0; for (int i = 0; i < 45 * 60; i++) { near.place(T + i * 1000L); if (near.place.km > near.way.length() - 0.3 && !near.place.stands && near.pace() < 6) crawl++; }
        is("doesn't crawl into it", crawl < 12, crawl + " s");
        // After a start it is drawn before anybody knows its track. It is under way then, and doesn't start from a stop.
        Train begun = train(T - M, 12.5, 60); begun.place(T); judge(begun); begun.place(T + 1000); float first = begun.place.km; begun.place(T + 2000); float pace1 = (begun.place.km - first) * 3600;
        is("under way from the start", pace1 > 50 && pace1 < 75, pace1 + " km/h");
        // A report that is off by 3 km, either way: the speed changes little and slowly, as the train has no reason to brake.
        for (int way = -1; way < 2; way += 2) {
            Train c = train(T + 5 * M, 12, 110); judge(c); c.place(T + 5 * M); for (int i = 1; i <= 180; i++) c.place(T + 5 * M + i * 1000L);
            Train f = next(c, train(T + 8 * M, 17.5 + 3 * way, 110)); f.place(T + 8 * M); float w0 = f.place.km, least = 999, fastest = 0, jerk = 0, v1 = -1; for (int i = 1; i < 240; i++) { f.place(T + 8 * M + i * 1000L); float v = (f.place.km - w0) * 3600; w0 = f.place.km; least = Math.min(least, v); fastest = Math.max(fastest, v); if (v1 >= 0) jerk = Math.max(jerk, Math.abs(v - v1)); v1 = v; }
            is("a report " + (way < 0 ? "behind" : "ahead") + " of it isn't to be seen", least > 60 && fastest < 127.5 && jerk < 2, least + " to " + fastest + " km/h, " + jerk + " in a second");
        }
        Train b1 = train(T + 5 * M, 12, -1); judge(b1); Train b2 = train(T + 6 * M, 12, -1), b3 = train(T + 7 * M, 12, -1), b4 = train(T + 8 * M, 12, -1); Train n1 = Trains.after(b1, b2, T + 6 * M), n2b = Trains.after(n1, b3, T + 7 * M), n3 = Trains.after(n2b, b4, T + 8 * M);
        is("the same place twice more is no news, three times is a stop", n1 == b1 && n2b == b1 && n3 == b4 && b4.still > 0, n3.still);
        Train g1 = train(T + 20 * M, 40, 100); judge(g1); g1.place(T + 20 * M); g1.forget(); g1.place(T + 27 * M); judge(g1); g1.place(T + 27 * M + 1000);
        is("one that nobody looked at is where it has to be by now", g1.way != null && g1.place.km > 48, g1.place.km);
        Train h1 = train(T + M, 0, 0); h1.last.here = true; h1.last.left = false; h1.last.leaves = h1.last.goes = T + 2 * M; judge(h1); h1.place(T + M); float h0 = h1.place.km; h1.place(T + 7 * M); boolean waits = h1.place.stands && h1.place.km == h0; for (long i = T + 7 * M; i < T + 13 * M; i += 1000) h1.place(i);
        is("waits for the word that it left, but not for ever", waits && !h1.place.stands && h1.place.km > h0 + 1, waits + " " + h1.place.km);
        // As real ones do: 15 mph after a minute, 42 after three, and not at full speed before five.
        Run real = new Run(T, 0, 0, 127).go(60, 0, 127); float[] mph = new float[7]; for (int i = 0; i < 7; i++) mph[i] = real.speed(T + i * M) / 1.609f;
        is("gains speed like a real one", mph[1] > 12 && mph[1] < 20 && mph[3] > 36 && mph[3] < 50 && mph[5] > 54 && mph[5] < 70, Arrays.toString(mph));
        double left = 0; for (long i = 0; i < 3600 && left == 0; i++) if (60 - real.at(T + i * 1000) < 3.2 && real.speed(T + i * 1000) < 120) left = 60 - real.at(T + i * 1000); is("brakes over more than a mile", left > 1.6, left);
        // Said to have left a stop that it has yet to come to: it goes there first, and that stop is its next one.
        Train e1 = train(T + 5 * M, 0, 90); e1.before = r.byCode.get("MTP"); Rails.Way lead = r.way(e1.before, e1.a, e1.b); e1.x = e1.rx = lead.x(lead.start - 6); e1.y = e1.ry = lead.y(lead.start - 6); judge(e1); e1.place(T + 5 * M); e1.place(T + 5 * M + 1000);
        is("on its way to a stop it is said to have left", lead.start > 10 && e1.coming() == e1.last && lead.start - e1.place.km > 5.8, e1.place.km + " of " + lead.start); float hold = 999; boolean early = false; for (int i = 2; i < 900; i++) { float w0 = e1.place.km; e1.place(T + 5 * M + i * 1000L); if (e1.coming() == null && e1.place.km < lead.start - 0.06) early = true; if (Math.abs(e1.place.km - lead.start) < 0.1) hold = Math.min(hold, (e1.place.km - w0) * 3600); }
        is("stops there and goes on, and only then the next stop is its next one", !early && hold < 25 && e1.coming() == null && e1.place.km > lead.start + 1, hold + " km/h, " + e1.place.km);
        // At its last stop, which its railroad goes on expecting it at.
        Train n = train(T + 5 * M, 0, -1); n.last = n.passed; n.b = r.byCode.get("OSC"); n.x = n.rx = n.b.x; n.y = n.ry = n.b.y; n.next = new ArrayList<>(Arrays.asList(stop("OSC", T + 4 * M, 0, "")));
        n.a = null; n.still = T + 3 * M; n.place(T + 5 * M);
        is("arrived, though nobody said so", n.at() == n.due() && n.slip(T + 30 * M) == 0, n.at());
        Train n2 = train(T + 9 * M, 0, -1); n2.last = null; n2.a = null; n2.b = n.b; n2.x = n2.rx = n.x; n2.y = n2.ry = n.y; n2.next = new ArrayList<>(Arrays.asList(stop("OSC", T + 8 * M, 0, ""))); n2.since(n);
        is("and when doesn't move along with the clock", n2.due().comes == T + 4 * M, (n2.due().comes - T) / M);
        is("two names of one station", r.byCode.get("MCO").one == r.byCode.get("BMCO").one && r.byCode.get("LAK").one == r.byCode.get("LKL").one && r.byCode.get("NHV").one != r.byCode.get("STS").one, "");
        // Backward.
        t.place(T + 9 * M); float k9 = t.place.km, low = k9; Train b = next(t, train(T + 9 * M, 9, 20)); boolean ever = false; for (int i = 1; i <= 2400; i++) { float w0 = b.place.km; b.place(T + 9 * M + i * 1000L); ever |= b.place.km < w0 - 0.0005f; }
        is("a report farther back: never goes backward", !ever && Math.abs(b.place.km - k9) < 60, k9 + " to " + b.place.km);
        Train z = train(T + 5 * M, 8, 124); judge(z); z.place(T + 5 * M); z.place(T + 5 * M + 20000); for (int i = 21; i < 120; i++) z.place(T + 5 * M + i * 1000L); float kz = z.place.km; Train y = next(z, train(T + 7 * M, 8.5, 0)); float most = 0; for (int i = 1; i < 500; i++) { float w0 = y.place.km; y.place(T + 7 * M + i * 1000L); most = Math.max(most, w0 - y.place.km); }
        is("one that ran ahead and then turns out to stand: only brakes", most < 0.0001 && y.place.km - kz < 2.5 && y.place.stands, kz + " to " + y.place.km);
        // Impossible and off the tracks.
        Train o = train(T + 5 * M, 8, 100); judge(o); o.place(T + 5 * M);
        Train far = train(T + 7 * M, 8, 100); far.x = far.rx = Geo.x(-80.2); far.y = far.ry = Geo.y(25.8);
        Train u = next(o, far); is("1,800 km in 2 minutes isn't believed", u == o, u == o);
        Train mid = train(T + 7 * M, 11, 100); mid.y = mid.ry = Geo.y(Geo.lat(mid.y) + 0.06);  // 6.7 km north, in the fields.
        is("no line there", map(mid.x, mid.y, 270) == null, "one");
        Train h = next(t, mid); is("in the fields: held where it was", h.held && off(h) > 5, off(h)); h.place(T + 20 * M); is("and stays there", h.held && h.place.guess, off(h));
        for (int i = 1; i < 3; i++) { Train m2 = train(T + (7 + i) * M, 11 + i, 100); m2.y = m2.ry = Geo.y(Geo.lat(m2.y) + 0.06); h = next(h, m2); }
        is("after three such reports it is shown there", h.free && off(h) < 0.01, off(h));
        Train back = next(h, train(T + 12 * M, 15, 100)); is("and back on its line with the next good one", !back.free && back.way != null && off(back) < 12, back.place.km); back.place(T + 13 * M);
        // Another line: the other main line across Iowa, 60 km north (Marshalltown).
        Train d = train(T + 60 * M, 11, 60); d.x = d.rx = Geo.x(-92.908); d.y = d.ry = Geo.y(42.045); Train start = train(T + 5 * M, 8, 100); judge(start); start.place(T + 5 * M);
        Train e = next(start, d); is("a detour: on that line, not its own", e.away && e.way != null, off(e)); e.place(T + 61 * M); is("on that line, and goes on along it", off(e) < 1.3, off(e));
        // At a station.
        Train w = train(T + 5 * M, 0, 0); w.last = stop("OSC", T - 3 * M, T + 90 * M, "here"); w.x = w.rx = w.a.x; w.y = w.ry = w.a.y; judge(w); w.place(T + 20 * M); float p0 = w.place.km;
        is("stands at a station until its time", w.place.stands && w.sits(T + 20 * M) && w.late(T + 20 * M) == 0, p0);
        w.place(T + 95 * M); is("nothing said since: goes on at its time", w.place.km > p0 + 1, w.place.km);
        Train v = train(T + 95 * M, 0, 0); v.last = stop("OSC", T - 3 * M, T + 90 * M, "here"); v.x = v.rx = v.a.x; v.y = v.ry = v.a.y; judge(v); v.place(T + 100 * M);
        is("still there after its time: stays", v.place.km - v.way.start < 0.5 && v.place.stands, v.place.km + ", late " + v.late(T + 100 * M));
        // Silent for long: on past its next stop, then away.
        Train q = train(T + 5 * M, 8, 100); judge(q); boolean on = false; for (int i = 6; i < 50; i++) { on |= q.onward(r, T + i * M); judge(q); q.place(T + i * M); } is("without news it goes on after its next stop", on && q.a.code.equals("CRN"), q.a.code + " " + q.place.km); is("and leaves the map after 45 minutes", !q.shown(T + 51 * M), "");
        // Sidings.
        String[] f = {"-78.9369", "40.94082", "-78.95995", "40.95026"}; double mx = (Double.parseDouble(f[0]) + Double.parseDouble(f[2])) / 2, my = (Double.parseDouble(f[1]) + Double.parseDouble(f[3])) / 2; int[] sd = new int[3];
        for (int i = 0; i < 3; i++) try (InputStream in = new BufferedInputStream(new FileInputStream("assets/rails.bin"))) { sd[i] = Lines.siding(in, Geo.x(mx), Geo.y(i == 2 ? my + 0.05 : my), i == 0 ? 300 : 120); }
        is("a siding: left going one way, right the other, none beside it", sd[0] == -1 && sd[1] == 1 && sd[2] == 0, Arrays.toString(sd));
        // Its length on the map: short while it is drawn larger than life, and never longer than that or the real one.
        Rails.Look meteor = r.look("Amtrak", "Silver Meteor", "97"); Rails.Kind[] set = meteor.kinds; StringBuilder few = new StringBuilder(); for (int i = 0; i < 4; i++) few.append(Rails.one(set, i, 4).name).append(' ');
        is("far away one locomotive, two cars and the last one", Rails.many(set, 0.07f) == 4 && few.toString().equals("alc42 am2coach am2coach vbag "), few);
        is("all of it in its real size", Rails.many(set, 1) == 11 && Math.abs(Rails.long1(set, 1) - meteor.metres) < 0.1, Rails.long1(set, 1));
        boolean grows = true; for (float k = 0.05f; k < 1; k += 0.01f) grows &= Rails.long1(set, k) <= Math.max(Rails.long1(set, 0), meteor.metres * k + 30) && Rails.many(set, k + 0.01f) >= Rails.many(set, k); is("in between as long as the real one", grows, "");
        // Keys.
        is("the same number on another day is the same watched train", Train.key("T5-31").equals(Train.key("T5-1")), Train.key("Tb5168-1"));
        file();
        System.out.println(bad == 0 ? "ALL OK" : bad + " WRONG");
        System.exit(bad == 0 ? 0 : 1);
    }

    static Rails.Way map(double x, double y, float heading) { try (InputStream in = new BufferedInputStream(new FileInputStream("assets/rails.bin"))) { return Lines.closest(in, x, y, Train.OFF, heading); } catch (IOException e) { throw new RuntimeException(e); } }

    /** What a newer livery file alone can bring: a railroad with its stations and track, its train, what is behind it, its platform, its stop on the tour. */
    static void file() throws IOException {
        String old = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("assets/liveries.txt")), "UTF-8");
        String more = "Xnewloco\t20\tNew locomotive\t[]\t[]\nYNew Rail\tNew Route\t*\tnewloco newloco\n".replace("YNew Rail\tNew Route\t*\tnewloco newloco", like(old, "Acela", "New Rail", "New Route", "newloco*2"))
            + "ZLq\tswamp\t[]\t[]\nZPnew\t12.5\tNew platform\t[]\t[]\nZRNW1\tNew\tnew*3\nZSNW1\tNew One\t40.00000\t-100.00000\nZSNW2\tNew Two\t40.00000\t-99.00000\nZTNW1\tNW2\t_gayF~nhtQ_ibE??_ibE\t0q\nZV\tNew Route\tNew Route\n";
        Rails n = new Rails(new ByteArrayInputStream((more + old).getBytes("UTF-8")));
        Rails.Station a = n.byCode.get("NW1"), b = n.byCode.get("NW2");
        is("a new station from the file", a != null && b != null && a.name.equals("New One"), a);
        is("a new track", n.way(a, b).known && n.way(a, b).land(1) == 'q', n.way(a, b).length());
        is("a new landscape and platform", n.lands.containsKey("q") && n.platforms.containsKey("new"), n.platforms.keySet());
        is("a new train of two new cars", n.look("New Rail", "New Route", "1") != null && n.look("New Rail", "New Route", "1").kinds.length == 2, Arrays.toString(n.look("New Rail", "New Route", "1").kinds) + n.kinds.containsKey("newloco"));
        is("a new stop of the world tour", n.fast.contains("New Route") && n.scenic.contains("New Route") && n.scenic.contains("California Zephyr"), n.fast);
    }

    /** The line of this route with other words in it. */
    private static String like(String file, String route, String rail, String name, String cars) {
        for (String l : file.split("\n")) if (l.startsWith("Y") && l.contains(route)) { String[] f = l.substring(1).split("\t", -1); f[0] = rail; f[1] = name; f[2] = "*"; f[3] = cars; return "Y" + String.join("\t", f); }
        return "";
    }
}
