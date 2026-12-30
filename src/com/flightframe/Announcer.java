package com.flightframe;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the voice says about the launch the map follows, and when. It goes by what the launch list says at that moment, so a hold, a
 * new time or a failure is said as it comes. Whether a real rocket has left is only known some moments after the planned time: until then
 * the voice says that it waits. What comes later is only known from the plan, and is said that way. For Sounds.
 */
final class Announcer {
    static final String COUNT = "count", ENGINE = "engine";
    static final String[] LINES = {COUNT, "min3", "min2", "min1", "sec30", "hold", "resume", "moved", "late", "standby", "noword", "liftoff", "sides", "stage", "boostback", "entry", "landing", "touchdown", "landed", "lost", "orbit", "success", "failure"};

    /** Something to be heard, so many seconds from now. at once: whatever is being said ends for it. */
    static final class Line {
        final String name;
        final double wait;
        final boolean now;
        Line(String name, double wait, boolean now) { this.name = name; this.wait = wait; this.now = now; }
    }

    private static final double AHEAD = 1.2;  // It is asked about once a second.
    private static final int MOVED_MS = 20000;

    private final Set<String> said = new HashSet<>();
    private final List<Line> out = new ArrayList<>();
    private String id = "";
    private long net;
    private int status;

    void forget() { id = ""; said.clear(); }

    /** drawn: seconds since the liftoff as the map shows them. real: by the clock and the planned time. */
    List<Line> hear(Launch l, double drawn, double real) {
        out.clear();
        if (!l.id.equals(id)) { forget(); id = l.id; net = l.net; status = l.status; }
        boolean held = status == Launch.HOLD, left = l.up() || l.practice && l.status == Launch.GO;
        if (!l.up() && (status != l.status || net != l.net)) {
            said.clear();  // Each minute may come again.
            if (l.status == Launch.HOLD) { if (!held) say("hold"); }
            else if (held) say("resume");
            else if (Math.abs(net - l.net) >= MOVED_MS) say("moved");
            else out.add(new Line("", 0, true));  // Only a few seconds: a count under way begins anew, or not at all.
        }
        net = l.net;
        status = l.status;
        if (!l.up() && l.status != Launch.HOLD) {
            at("min3", real, -180, 4);
            at("min2", real, -120, 4);
            at("min1", real, -60, 4);
            at("sec30", real, -30, 4);
            at(COUNT, real, -10, 0);
            if (!left) at("standby", real, 2, 10);
        }
        if (!left) return out;
        at(ENGINE, drawn, -3, 2);
        at("liftoff", drawn, 0, 6);
        if (l.kind.boosters > 0 && l.apart > 0) at("sides", drawn, l.apart, 6);
        if (l.burnt < l.inOrbit - 10) at("stage", drawn, l.split, 6);
        Launch.Return r = null;  // Those that come back do the same at nearly the same time: the first will do.
        for (Launch.Return x : l.returns) if (r == null || x.lands < r.lands) r = x;
        if (r != null) {
            if (r.boost > 0) at("boostback", drawn, r.boost, 6);
            if (r.brake > 0) at("entry", drawn, r.brake, 6);
            at("landing", drawn, r.lights, 4);
            if (r.landed == null && !l.practice) at("touchdown", drawn, r.lands, 10);
            else if (drawn >= r.lands) at(r.landed == null || r.landed ? "landed" : "lost", drawn, r.lands, 60);
        }
        if (l.practice || l.status == Launch.SUCCESS || l.status == Launch.DEPLOYED) at("success", drawn, l.inOrbit, 60);
        else at("orbit", drawn, l.inOrbit, 10);
        return out;
    }

    private void say(String name) { out.add(new Line(name, 0, true)); }

    /** Once, at this second, or up to so much later when the clock has jumped over it. */
    private void at(String name, double t, double when, double late) {
        if (t < when - AHEAD || t > when + late || !said.add(name)) return;
        out.add(new Line(name, Math.max(0, when - t), name.equals("liftoff") || name.equals(COUNT)));
    }
}
