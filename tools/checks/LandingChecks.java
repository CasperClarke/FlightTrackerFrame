package com.flightframe;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

/** Checks of what is said about the last landing of a watched aircraft. See README.md for how to run it. */
public final class LandingChecks {
    private static int failed;
    private static final long H = 3600000, NOW = 1798566360000L;  // 2026-12-29 17:46 UTC, 12:46 PM at KFCI
    private static final Route.Clock CLOCK = t -> {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("h:mm a", java.util.Locale.US);
        return f.format(new java.util.Date((long) (t * 1000)));
    };

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static String flight(String to, String basis, String ended) {
        return "{\"destination\":" + (to == null ? "null" : "\"" + to + "\"") + ",\"destinationBasis\":\"" + basis + "\",\"ended\":" + (ended == null ? "null" : "\"" + ended + "\"") + "}";
    }

    private static Landings.Answer told(String seen, String... flights) throws Exception {
        Landings.Answer a = new Landings.Answer();
        Landings.newest("{\"aircraft\":[{\"hex\":\"a7397f\",\"activity\":{\"lastSeen\":\"" + seen + "\"}}]}", a);
        if (flights != null) Landings.flights("{\"flights\":[" + String.join(",", flights) + "]}", a);
        return a;
    }

    private static Landings.Landing own(String code, long at) {
        Landings.Landing l = new Landings.Landing();
        l.code = code; l.at = l.checked = at; l.own = true;
        return l;
    }

    private static String say(Landings.Landing l) { return l == null ? "-" : Landings.brief(l, NOW, CLOCK) + " | " + Landings.full(l, NOW, CLOCK); }

    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        java.util.Locale.setDefault(java.util.Locale.US);
        String fci = flight("KFCI", "recorded", "2026-12-29T02:14:38.707Z"), bct = flight("KBCT", "recorded", "2026-12-29T00:15:13.518Z");
        Landings.Landing l = Landings.merge(null, told("2026-12-29T02:14:38.707Z", fci, bct), NOW);
        is("landed yesterday", say(l), "KFCI \u00b7 yesterday | Landed KFCI, yesterday 9:14 PM");
        is("needn't be looked up again", l.checked, l.at);
        is("kept over a restart", say(Landings.unpack(Landings.pack(map("N565AB", l), Arrays.asList("N565AB"))).get("N565AB")), say(l));
        is("a tail off the list is forgotten", Landings.pack(map("N565AB", l), Arrays.asList("N1")), "");
        is("nothing known", say(Landings.merge(null, new Landings.Answer(), NOW)), "-");

        Landings.Answer days = told("2026-12-20T15:00:00.000Z", (String[]) null);
        is("parked too long", say(Landings.merge(null, days, NOW)), "Last seen Dec 20 | Last seen Dec 20");
        is("never heard", say(Landings.merge(l, new Landings.Answer(), NOW)), say(l));
        is("still parked days later", Landings.brief(Landings.merge(l, told("2026-12-29T02:14:38.707Z", (String[]) null), NOW + 100 * H), NOW + 100 * H, CLOCK), "KFCI \u00b7 Monday");
        is("flew while the frame was off for days", say(Landings.merge(own("KORD", days.seen - 30 * H), days, NOW)), "Last seen Dec 20 | Last seen Dec 20");

        Landings.Answer up = told("2026-12-29T17:40:00.000Z", flight(null, "filed", null), fci);
        is("in the air again: the last landing stands", say(Landings.merge(l, up, NOW)), say(l));
        is("and is asked about again", Landings.merge(l, up, NOW).checked, l.checked);
        is("list lags behind", Landings.merge(l, told("2026-12-29T17:00:00.000Z", fci), NOW).checked, l.checked);
        is("only heard on the ground", Landings.merge(l, told("2026-12-29T13:00:00.000Z", fci), NOW).checked > l.checked, true);
        is("landed, nobody knows where", say(Landings.merge(l, told("2026-12-29T16:00:00.000Z", flight("KORD", "filed", "2026-12-29T16:00:00.000Z"), fci), NOW)), "Last seen 11:00 AM | Last seen today 11:00 AM");

        long at = l.at + 180000;
        is("own time, their name", say(Landings.merge(own("FCI", at), told("2026-12-29T02:14:38.707Z", fci), NOW)), "KFCI \u00b7 yesterday | Landed KFCI, yesterday 9:17 PM");
        is("own sighting isn't undone by an older flight", say(Landings.merge(own("KRIC", at + 2 * H), told("2026-12-29T02:14:38.707Z", fci), NOW)), "KRIC \u00b7 yesterday | Landed KRIC, yesterday 11:17 PM");
        is("a short hop is a new landing", Landings.merge(own("KRIC", l.at - 20 * 60000), told("2026-12-29T02:14:38.707Z", fci), NOW).code, "KFCI");

        // Gone quiet in the air, or taken to be down near some field.
        Landings.Landing lost = own("", NOW - H), near = own("KSSI", NOW - H);
        lost.own = near.own = false; lost.guess = near.guess = true; lost.checked = near.checked = 0;
        String when = " | Last seen today ";
        is("gone quiet: not the landing before", say(Landings.merge(lost, told("2026-12-29T02:14:38.707Z", fci), NOW)).startsWith("Last seen") && say(lost).contains(when), true);
        is("a guess reads as one", say(near).replaceAll("[0-9:]+ [AP]M", "T"), "Near KSSI \u00b7 T | Probably landed near KSSI, today T");
        is("over a restart too", say(Landings.unpack(Landings.pack(map("N565AB", near), Arrays.asList("N565AB"))).get("N565AB")), say(near));
        Landings.Answer sure = new Landings.Answer();
        sure.read = true; sure.ended = sure.seen = near.at + 120000;
        is("they know the time only: still a guess", Landings.merge(near, sure, NOW).guess, true);
        sure.code = "KSSI";
        is("they know where: certain", Landings.merge(near, sure, NOW).code + " " + Landings.merge(near, sure, NOW).guess + " " + Landings.merge(lost, sure, NOW).code, "KSSI false KSSI");
        sure.code = "KBQK";
        is("it was the field next door", Landings.merge(near, sure, NOW).code + " " + Landings.merge(near, sure, NOW).guess, "KBQK false");
        System.out.println(failed == 0 ? "all right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static Map<String, Landings.Landing> map(String tail, Landings.Landing l) {
        Map<String, Landings.Landing> m = new HashMap<>();
        m.put(tail, l);
        return m;
    }
}
