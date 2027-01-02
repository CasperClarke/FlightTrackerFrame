package com.flightframe;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tries out the reading of the schedule sites and of Cruise Port Live. The pages here are written like the real ones. */
public class PlansChecks {
    private static int bad;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) bad++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static final long HOUR = 3600000, DAY = 24 * HOUR;
    private static long at(String s) { return java.time.Instant.parse(s).toEpochMilli(); }
    private static Ship ship(long id, String name) { return new Ship(new long[] {id}, name, "", "", 2000); }
    private static Ship.Port port(String code, String name, double lat, double lon, String more) { return new Ship.Port(code, name, lat, lon, more, ""); }

    private static String trip(String from, String stops) { return "From <b>" + from + "</b><br>\n(To Sat)<br><b>7 Night</b> <b>Cruise Itinerary</b>: \n" + stops.replace("[", "<a class=red href='x.html'>").replace("]", "</a>  ") + "\n<a style='width:73px;'>&gt;&gt;port loads</a>\n</div>"; }
    private static String times(String... trips) { return "<html><div id=\"idContent\">" + String.join("<div>", trips) + "</html>"; }

    private static String table(String... rows) {
        StringBuilder b = new StringBuilder("<html><table class=\"min-w\"><thead><tr><th class=\"a\">Date</th><th>Ship</th><th>Cruise Line</th><th>Arrival</th><th>Departure</th><th>Notes</th></tr></thead><tbody>");
        for (String r : rows) { b.append("<tr>"); for (String c : r.split(",", -1)) b.append("<td class=\"x\"><span class=\"y\">").append(c).append("</span></td>"); b.append("</tr>"); }
        return b + "</tbody></table></html>";
    }

    private static String of(Ship s) {
        StringBuilder b = new StringBuilder();
        for (Calls.Call c : Plans.of(s)) b.append(b.length() > 0 ? "; " : "").append(c.port.code).append(' ').append(LocalDate.ofEpochDay(c.day)).append(' ').append(clock(c.arrives, c)).append(' ').append(clock(c.leaves, c));
        return b.toString();
    }
    private static String calls(Ship s) {
        StringBuilder b = new StringBuilder();
        for (Calls.Call c : Calls.of(s)) b.append(b.length() > 0 ? "; " : "").append(c.likely ? "~" : "").append(c.port.code).append(' ').append(LocalDate.ofEpochDay(c.day)).append(' ').append(clock(c.arrives, c)).append(' ').append(clock(c.leaves, c));
        return b.toString();
    }
    private static String clock(long t, Calls.Call c) { return t == 0 ? "-" : java.time.Instant.ofEpochMilli(t + c.zone).toString().substring(8, 16); }

    private static Plans.Page page(int source, String of, int month) { return new Plans.Page(source, of, month, ""); }
    private static void took(Plans.Page g, String text, long now) { Plans.took(g, Plans.read(g, text), false, now, now); }

    private static String crew(String... rows) {
        StringBuilder b = new StringBuilder("<html>Itinerary<table><tr><td>Date</td><td>Port</td><td>Arrival</td><td>Departure</td><td>Ships in Port</td></tr>");
        for (String r : rows) {
            String[] f = r.split(",");
            String port = String.join(",", Arrays.copyOfRange(f, 1, f.length - 2));
            b.append("<tr style=\"height:14.5pt;\" height=\"19\"><td class=\"xl67\"><p>").append(f[0]).append("</p></td><td class=\"xl68\">").append(port).append("</td><td>").append(f[f.length - 2]).append("</td><td>").append(f[f.length - 1]).append("</td><td>&nbsp;</td></tr>");
        }
        return b + "</table></html>";
    }

    private static String cozumel(String... rows) {
        StringBuilder b = new StringBuilder("<html><table><tr height=\"50\">   <td colspan=\"8\">Thursday</td><tr>");
        for (String r : rows) {
            String[] f = r.split(",");
            b.append("<tr>\t<td data-title=\"PUERTO\"><div>TERMINAL SSA MEXICO</div></td>\t<td data-title=\"PAIS\"><div> <img src=\"x.png\"> - <span>PANAMA</span> </div></td>\t<td data-title=\"CRUCERO\">").append(f[0]);
            String[] n = {"FECHA", "ETA", "FECHA", "ETD"};
            for (int i = 0; i < 4; i++) b.append("</td>\t<td data-title=\"").append(n[i]).append("\">").append(f[i + 1]);
            b.append("</td>\t<td data-title=\"ESTATUS\"><div class='indicador'><img src='assets/images/icon/circle_").append(f[5]).append(".png' /></div></td></tr>");
        }
        return b + "</table></html>";
    }

    private static String row(String... f) { StringBuilder b = new StringBuilder("<div class=\"dep\">"); for (String c : f) b.append("<span class=\"n\">").append(c).append("</span>"); return b + "</div>"; }

    private static String live(String made, String... ships) {
        StringBuilder b = new StringBuilder("{\n \"port\": {\n  \"id\": \"miami\",\n  \"timezone\": \"America/New_York\"\n },\n \"date\": \"2026-12-31\",\n \"generated_at\": \"" + made + "\",\n \"departures\": [");
        for (String r : ships) {
            String[] f = r.split(",");
            b.append(b.charAt(b.length() - 1) == '}' ? "," : "").append("\n  {\n   \"ship\": \"").append(f[0]).append("\",\n   \"imo\": 1,\n   \"terminal\": \"F\",\n   \"status\": \"in_port\"");
            String[] n = {"scheduled_arrival", "arrived_at", "scheduled_departure", "departed_at"};
            for (int i = 0; i < 4; i++) b.append(",\n   \"").append(n[i]).append("\": ").append(f[i + 1].equals("-") ? "null" : "\"" + f[i + 1] + "\"");
            b.append(",\n   \"next_port\": \"Nassau, Bahamas\"\n  }");
        }
        return b + "\n ],\n \"terms\": \"x\"\n}";
    }

    private static String boards(String name) {
        StringBuilder b = new StringBuilder();
        for (Boards.Visit v : Boards.of(ship(1, name))) b.append(b.length() > 0 ? "; " : "").append(v.board).append(' ').append(v.port.code).append(' ').append(v.comes == 0 ? "-" : java.time.Instant.ofEpochMilli(v.comes).toString().substring(8, 16)).append(' ').append(v.goes == 0 ? "-" : java.time.Instant.ofEpochMilli(v.goes).toString().substring(8, 16)).append(' ').append(new String[] {"planned", "in", "gone"}[v.state]).append(v.next == null ? "" : " to " + v.next.name);
        return b.toString();
    }

    public static void main(String[] args) throws Exception {
        java.lang.reflect.Field map = Times.class.getDeclaredField("map");
        map.setAccessible(true);
        map.set(null, Times.read(ByteBuffer.wrap(Files.readAllBytes(Paths.get(args[0])))));
        Ship.ports = Arrays.asList(port("USPCV", "Port Canaveral", 28.411, -80.625, "CANAVERAL"), port("BSNAS", "Nassau", 25.08, -77.34, ""), port("BSHMC", "Half Moon Cay", 24.57, -75.97, "HALF MOON CAY"), port("DOPOP", "Puerto Plata", 19.8, -70.69, "AMBER COVE"),
            port("USMIA", "Miami", 25.77, -80.17, ""), port("NLAMS", "Amsterdam", 52.38, 4.9, ""), port("MXCZM", "Cozumel", 20.48, -86.97, ""), port("SCVIC", "Victoria", -4.6, 55.45, ""), port("PTFNC", "Funchal", 32.64, -16.91, ""));
        Ship gras = ship(1, "Mardi Gras"), joy = ship(2, "Norwegian Joy"), marina = ship(3, "Marina");
        Ship.all = Arrays.asList(gras, joy, marina);
        long now = at("2027-01-04T15:00:00Z");
        int jan = 2027 * 12;
        is("CruiseTimetables.com and Crew Center are off: they refuse", Arrays.toString(Plans.on), "[true, false, true, false, true, true]");
        Plans.forget();

        // ---- CruiseTimetables.com
        String gone = "(Jan 2 dep 3:30pm); [Nassau, Bahamas](Jan 3 10am-6pm); [Half Moon Cay, Bahamas](Jan 4 8am-5pm); [Puerto Plata/Amber Cove, Dominican Republic](Jan 6 8am-5pm); [Port Canaveral, Florida](Jan 9 arr 8am)";
        String all = times(trip("Sat, Jan 2, 2027", "[Port Canaveral, Florida]" + gone), trip("Sat, Jan 9, 2027", "[Port Canaveral, Florida](Jan 9 dep 3:30pm); [Cozumel, Mexico](Jan 13 noon-2am); [Port Canaveral, Florida](Jan 16 arr 8am)"));
        took(page(1, "MARDIGRAS", jan), all, now);
        String want = "USPCV 2027-01-02 - 02T15:30; BSNAS 2027-01-03 03T10:00 03T18:00; BSHMC 2027-01-04 04T08:00 04T17:00; DOPOP 2027-01-06 06T08:00 06T17:00; USPCV 2027-01-09 09T08:00 09T15:30; MXCZM 2027-01-13 13T12:00 14T02:00; USPCV 2027-01-16 16T08:00 -";
        is("a ship's month, the turnaround day as one call", of(gras), want);
        is("the site that a call is from", Plans.source(gras, Plans.of(gras).get(1)), 1);
        took(page(1, "MARDIGRAS", jan), all, now);
        is("the same page twice changes nothing", of(gras), want);
        took(page(1, "MARDIGRAS", jan - 1), times(trip("Sat, Dec 26, 2026", "[Port Canaveral, Florida](Dec 26 dep 3:30pm); [Nassau, Bahamas](Dec 31 8am-5pm); [Port Canaveral, Florida](Jan 2 arr 8am)")), now);
        is("two months meet on one day, over New Year", of(gras).substring(0, 100), "USPCV 2026-12-26 - 26T15:30; BSNAS 2026-12-31 31T08:00 31T17:00; USPCV 2027-01-02 02T08:00 02T15:30;");
        took(page(1, "MARDIGRAS", jan), all.replace(all.substring(all.indexOf("From"), all.indexOf("From", 60)), ""), now + 5 * DAY);
        is("the site drops a cruise that has begun: its calls stay", of(gras).contains("BSHMC 2027-01-04 04T08:00 04T17:00; DOPOP 2027-01-06") && of(gras).contains("MXCZM 2027-01-13"), true);
        String kept = Plans.text(Plans.keep()), before = of(gras);
        is("cut off", Plans.read(page(1, "MARDIGRAS", jan), all.replace("</html>", "")), null);
        is("changed so that no time is understood", Plans.read(page(1, "MARDIGRAS", jan), all.replace("(Jan", "[Januar")), null);
        is("another page", Plans.read(page(1, "MARDIGRAS", jan), "<html>Access denied</html>"), null);
        is("no cruises that month", Plans.read(page(1, "MARDIGRAS", jan), times()).size(), 0);
        Plans.took(page(1, "MARDIGRAS", jan), null, false, now, now);
        is("a failure leaves what is known", of(gras), before);
        Plans.forget();
        Plans.open(Plans.parse(kept));
        is("over a restart", of(gras), before);
        is("a broken file", Plans.parse("1\nS\tx\ty"), null);
        Plans.forget();
        took(page(1, "MARDIGRAS", jan), times(trip("Sat, Jan 2, 2027", "[Miami, Florida](Jan 2 dep 4pm); [Victoria, British Columbia](Jan 3 8am-5pm); [Nassau, Bahamas](Jan 4 arr 8am); [Nassau, Bahamas](Jan 5 dep 6pm); [Miami, Florida](Jan 6 arr 7am)")), now);
        is("a port of the same name elsewhere is left out, a night in port is one call", of(gras), "USMIA 2027-01-02 - 02T16:00; BSNAS 2027-01-04 04T08:00 05T18:00; USMIA 2027-01-06 06T07:00 -");

        // ---- the Caribbean site
        Plans.forget();
        took(page(0, "BSNAS", jan), table("2027-01-05,Mardi Gras,Carnival,10:00,18:00,n/a", "2027-01-07,NCL Joy,Norwegian,20:00,01:00,n/a", "2027-01-08,Unheard Of,X,08:00,17:00,n/a", "2027-01-09,Oceania Marina,Oceania,-,17:00,n/a"), now);
        is("a port's month", of(gras) + " | " + of(joy) + " | " + of(marina), "BSNAS 2027-01-05 05T10:00 05T18:00 | BSNAS 2027-01-07 07T20:00 08T01:00 | BSNAS 2027-01-09 - 09T17:00");
        took(page(1, "MARDIGRAS", jan), times(trip("Mon, Jan 4, 2027", "[Miami, Florida](Jan 4 dep 4pm); [Half Moon Cay, Bahamas](Jan 5 8am-5pm)")), now);
        is("both have that day: the ship's own page wins", of(gras), "USMIA 2027-01-04 - 04T16:00; BSHMC 2027-01-05 05T08:00 05T17:00");
        Plans.on[1] = false; Plans.took(page(0, "BSCOC", jan), new ArrayList<Plans.Stop>(), false, now, now);
        is("one site switched off", of(gras), "BSNAS 2027-01-05 05T10:00 05T18:00");
        took(page(0, "BSNAS", jan), table("2027-01-06,Mardi Gras,Carnival,10:00,18:00,n/a"), now);
        is("a new page replaces the old one", of(gras) + "|" + of(joy), "BSNAS 2027-01-06 06T10:00 06T18:00|");
        is("a table with other columns", Plans.read(page(0, "BSNAS", jan), table("2027-01-06,Mardi Gras,C,1,2,3").replace("Arrival", "In")), null);
        is("no table", Plans.read(page(0, "BSNAS", jan), "<html></html>"), null);

        // ---- what to read
        Plans.forget();
        long t = now, real = 1000;
        int[] pages = new int[3];
        java.util.TimeZone was = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"));
        boolean quiet = true;
        String first = null;
        List<String> asked = new ArrayList<>();
        for (int i = 0; i < 24 * 60 * 4; i++, t += 60000 / 4, real += 60000 / 4) {
            if (!Plans.ready(t, real)) continue;
            Plans.Page g = Plans.due(many(30), t, real);
            if (g == null) continue;
            pages[g.source]++;
            int hour = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.of("America/New_York")).getHour();
            if (t > now + 3 * HOUR && (hour < 1 || hour > 8)) quiet = false;
            if (g.source == 1 && first == null) first = g.url;
            asked.add(g.url);
            Plans.took(g, new ArrayList<Plans.Stop>(), false, t, real);
        }
        is("pages from now to the next afternoon: the first look at once, the next at night", pages[0] + " " + pages[1] + " " + pages[2], "28 30 1");
        is("and nothing between", quiet, true);
        is("addresses", asked.get(1) + " " + first, "https://caribbeanshoreexcursion.com/ship-schedules/nassau/january-2027/ https://www.cruisetimetables.com/cruisesonship0-jan2027.html");
        is("each at most once a night", asked.size() - new java.util.HashSet<>(asked).size(), 14);
        Plans.forget();
        pages = new int[3];
        t = now; real = 1000;
        for (int i = 0; i < 24 * 60 * 4; i++, t += 60000 / 4, real += 60000 / 4) { Plans.Page g = Plans.ready(t, real) ? Plans.due(many(30), t, real) : null; if (g != null) { pages[g.source]++; Plans.took(g, null, false, t, real); } }
        is("a day of failures: few tries " + Arrays.toString(pages), pages[0] <= 6 && pages[1] <= 6 && pages[2] <= 6 && pages[1] >= 3, true);
        Plans.forget();
        java.util.TimeZone.setDefault(was);
        Plans.on[0] = Plans.on[2] = Plans.on[3] = false;
        Plans.Page g = Plans.due(Arrays.asList(gras), now, 1);
        is("this month first", g.key(), "1 MARDIGRAS " + jan);
        Plans.took(g, Plans.read(g, times(trip("Sat, Jan 9, 2027", "[Miami, Florida](Jan 9 dep 4pm); [Nassau, Bahamas](Jan 10 8am-5pm)"))), false, now, 1);
        is("then the month before, for the cruise it is on", Plans.due(Arrays.asList(gras), now, 200000).key(), "1 MARDIGRAS " + (jan - 1));

        // ---- ten nights for 290 ships: each every five nights, a few pages every few minutes
        Plans.forget();
        Plans.on[0] = Plans.on[2] = false;
        List<Ship> big = many(290);
        t = now; real = 1000;
        Map<String, Integer> times = new HashMap<>();
        long busiest = 0;
        List<Long> at = new ArrayList<>();
        for (int i = 0; i < 24 * 360 * 10; i++, t += 10000, real += 10000) {
            Plans.Page p = Plans.ready(t, real) ? Plans.due(big, t, real) : null;
            if (p == null) continue;
            at.add(t);
            int n = 0;
            for (long o : at) if (t - o < 10 * 60000) n++;
            busiest = Math.max(busiest, n);
            times.put(p.key(), 1 + (times.containsKey(p.key()) ? times.get(p.key()) : 0));
            Plans.took(p, new ArrayList<Plans.Stop>(), false, t, real);
        }
        int[] night = new int[10];
        for (long o : at) night[(int) ((o - now) / (24 * HOUR))]++;
        is("every ship, at most 6 pages in ten minutes; by day " + Arrays.toString(night) + ", " + times.size() + " pages", times.size() >= 290 && busiest <= 6 && night[0] <= 125 && night[1] <= 70 && night[4] + night[5] > 0, true);  // By chance the first round ends a day early, and the next begins on the sixth.
        int seldom = 9, often = 0;
        for (Map.Entry<String, Integer> e : times.entrySet()) if (e.getKey().endsWith(String.valueOf(jan))) { seldom = Math.min(seldom, e.getValue()); often = Math.max(often, e.getValue()); }
        is("each every five nights", seldom + " " + often, "2 2");
        Plans.forget();
        Plans.on[0] = Plans.on[2] = false;
        Plans.took(new Plans.Page(1, "SHIP0", jan, ""), new ArrayList<Plans.Stop>(), false, now, 1);
        Plans.took(new Plans.Page(1, "SHIP1", jan, ""), new ArrayList<Plans.Stop>(), false, now - 2 * 24 * HOUR, 1);
        is("the oldest first", Plans.due(many(2), now + 5 * 24 * HOUR, 1000000).key(), "1 SHIP1 " + jan);
        long day = 24 * HOUR, when = now + 5 * day;
        Plans.refused(1, when);
        is("refused: not before the next night", Plans.due(many(2), when + 11 * HOUR, 1000000 + 11 * HOUR) + " " + (Plans.due(many(2), when + 13 * HOUR, 1000000 + 13 * HOUR) != null), "null true");
        Plans.refused(1, when += day);
        Plans.refused(1, when += 2 * day);
        String shut = Plans.text(Plans.keep());
        Plans.forget();
        Plans.on[0] = Plans.on[2] = false;
        Plans.open(Plans.parse(shut));
        is("the third time in a row for four nights, over a restart too", Plans.due(many(2), when + 3 * day, 9 * day) + " " + (Plans.due(many(2), when + 4 * day, 10 * day) != null), "null true");
        Plans.took(new Plans.Page(1, "SHIP0", jan, ""), new ArrayList<Plans.Stop>(), false, when += 4 * day, 10 * day);
        Plans.refused(1, when);
        is("one that answered again begins anew", Plans.due(many(2), when + 13 * HOUR, 12 * day) != null, true);

        // ---- Crew Center: a row per call, four months on one page
        Plans.forget();
        Plans.on[0] = Plans.on[1] = Plans.on[2] = false;
        Tables.take(Arrays.asList("page\t" + gras.ids[0] + "\tcrew\tcarnival-mardi-gras-itinerary"));
        Plans.Page c = Plans.due(Arrays.asList(joy, gras), now, 1);
        is("the ship's page", c.url, "https://crew-center.com/carnival-mardi-gras-itinerary");
        String crew = crew("2-Jan-27,Port Canaveral,06:00,15:30", "3-Jan-27,Nassau Bahamas,10:00,18:00", "6-Jan-27,Cozumel, Mexico, Riviera Maya,09:00,00:00", "7-Jan-27,Cozumel, Mexico, Riviera Maya,00:00,17:00", "8-Jan-27,Nowhere Bay,08:00,17:00", "9-Jan-27,Victoria,08:00,17:00", "10-Jan-27,Miami,00:00,16:00");
        Plans.took(c, Plans.read(c, crew), false, now, 1);
        is("a night in port is one call, an unknown port and one of that name elsewhere are left out", of(gras), "USPCV 2027-01-02 02T06:00 02T15:30; BSNAS 2027-01-03 03T10:00 03T18:00; MXCZM 2027-01-06 06T09:00 07T17:00; USMIA 2027-01-10 - 10T16:00");
        is("whole: the days between are at sea", Arrays.toString(Plans.whole(gras)), "[20820, 20828]");
        is("a page without days, something else, or cut off", Plans.read(c, crew()).size() + " " + Plans.read(c, "<html>Sorry</html>") + " " + Plans.read(c, crew.substring(0, crew.length() - 9)), "0 null null");
        Plans.took(c, Plans.read(c, "<html>Itinerary<table><tr><td>Mardi Gras</td><td>2-Jan-27</td><td>Port Canaveral</td><td>Icon of the Seas</td></tr><tr><td>2027-01-03</td><td>Nassau</td><td>10:00</td><td>18:00</td><td></td></tr></table></html>"), false, now, 1);
        is("the other two kinds of tables", of(gras), "USPCV 2027-01-02 - -; BSNAS 2027-01-03 03T10:00 03T18:00");
        is("not again before five nights", Plans.due(Arrays.asList(gras), now + 4 * 24 * HOUR, 9 * HOUR) + " " + (Plans.due(Arrays.asList(gras), now + 5 * 24 * HOUR, 9 * HOUR) != null), "null true");
        Tables.take(new ArrayList<String>());

        // ---- OnShore and Schiffsradar24: a page per ship
        Plans.forget();
        Plans.on[0] = Plans.on[1] = Plans.on[2] = false;
        List<Ship.Port> few = Ship.ports;
        Ship.ports = new ArrayList<>(few);
        Ship.ports.addAll(Arrays.asList(port("JMOCJ", "Ocho Rios", 18.41, -77.11, ""), port("CWWIL", "Curacao", 12.11, -68.94, ""), port("AWORJ", "Aruba", 12.52, -70.04, ""), port("ESPMI", "Palma", 39.55, 2.63, "PALMA DE MALLORCA"), port("ITSPE", "La Spezia", 44.1, 9.84, ""),
            port("ESBCN", "Barcelona", 41.36, 2.18, ""), port("ESSPC", "La Palma", 28.675, -17.766, "SANTA CRUZ DE LA PALMA"), port("ESSCT", "Tenerife", 28.47, -16.24, "SANTA CRUZ")));
        Tables.take(Arrays.asList("page\t" + gras.ids[0] + "\tshore\tcarnival/mardi-gras", "page\t" + joy.ids[0] + "\tradar\taida/aidanova"));
        Plans.Page shore = Plans.due(Arrays.asList(gras, joy), now, 1);
        is("OnShore's page", shore.url, "https://www.onshoreday.com/carnival/mardi-gras");
        String ashore = shore("Leaves <a href=\"/x\">Miami</a>,Sat; Jan 2; 2027 | home port", "Nassau,Sun; Jan 3; 2027 | 9:00 AM to 5:30 PM | Berth 3", "Jamaica,Tue; Jan 5; 2027 | 8:00 AM to 12:00 AM next day | Ocho Rios", "Jamaica,Wed; Jan 6; 2027 | 12:01 AM to 5:00 PM | Ocho Rios",
            "Cura\u00e7ao,Fri; Jan 8; 2027 | docks 8:00 AM, sailing time not published | x", "Aruba,Sat; Jan 9; 2027 | 7:00 PM to 7:00 PM next day | x", "Back at Miami,Tue; Jan 12; 2027 | its other days are at sea", "Leaves Miami,Tue; Jan 12; 2027 | home port", "Nowhere,Wed; Jan 13; 2027 | 9:00 AM to 5:30 PM | x");
        Plans.took(shore, Plans.read(shore, ashore), false, now, 1);
        is("its calls", of(gras), "USMIA 2027-01-02 - -; BSNAS 2027-01-03 03T09:00 03T17:30; JMOCJ 2027-01-05 05T08:00 06T17:00; CWWIL 2027-01-08 08T08:00 -; AWORJ 2027-01-09 - -; USMIA 2027-01-12 - -");
        is("it leaves ports out, so it doesn't say that a ship is at sea", Plans.whole(gras), null);
        is("something else, or cut off", Plans.read(shore, "<html>Sorry</html>") + " " + Plans.read(shore, ashore.substring(0, ashore.length() - 9)), "null null");
        Plans.Page radar = Plans.due(Arrays.asList(gras, joy), now, 1);
        is("Schiffsradar24's page", radar.url, "https://schiffsradar24.de/kreuzfahrtschiffe/aida/aidanova/");
        String german = "<html>schiffsradar24<ol class=\"sr24b-route\">" + leg("Palma (Mallorca)", null, "2026-12-27 22:00") + leg("La Spezia", "2026-12-29 07:00", "2026-12-29 17:00") + leg("Barcelona", "2026-12-31 07:00", "2027-01-01 17:00") + leg("Palma (Mallorca)", "2027-01-03 04:00", null) + "</ol></html>";
        Plans.took(radar, Plans.read(radar, german), false, now, 1);
        is("a cruise, one night in port", of(joy), "ESPMI 2026-12-27 - 27T22:00; ITSPE 2026-12-29 29T07:00 29T17:00; ESBCN 2026-12-31 31T07:00 01T17:00; ESPMI 2027-01-03 03T04:00 -");
        String other = "<html>schiffsradar24<ol class=\"sr24rk-verlauf\"><li class=\"sr24rk-v sr24rk-v--start\" data-von=\"2026-12-27\" data-bis=\"2026-12-27\"><span class=\"sr24rk-v-tag\">Tag 1</span> &middot; So 27.12. &middot; <span class=\"sr24rk-v-ort\">Palma de Mallorca</span> &middot; ab 22:00</li>"
            + "<li data-von=\"2026-12-28\" data-bis=\"2026-12-28\"><span class=\"sr24rk-v-ort\">Seetag</span></li><li class=\"sr24rk-v\" data-von=\"2026-12-31\" data-bis=\"2027-01-01\"><span class=\"sr24rk-v-ort\">Barcelona</span> &middot; an 08:00, ab 07:00 (01.01.)</li></ol></html>";
        Plans.took(radar, Plans.read(radar, other), false, now, 1);
        is("the other kind of list", of(joy), "ESPMI 2026-12-27 - 27T22:00; ESBCN 2026-12-31 31T08:00 01T07:00");
        is("two places of one name", port(leg("Santa Cruz (La Palma)", "2027-01-03 08:00", null), radar) + " " + port(leg("Santa Cruz (Teneriffa)", "2027-01-03 08:00", null), radar), "ESSPC ESSCT");
        is("no cruise on the page, something else", Plans.read(radar, "<html>schiffsradar24</html>").size() + " " + Plans.read(radar, "<html>Sorry</html>"), "0 null");
        is("the next night again, OnShore after five", Plans.due(Arrays.asList(gras, joy), now + 24 * HOUR, 9 * HOUR).url, radar.url);
        Ship.ports = few;
        Tables.take(new ArrayList<String>());

        // ---- the livery file's plans, for days that no page of its own covers
        Plans.forget();
        Tables.take(Arrays.asList("plan\t" + gras.ids[0] + "\t20270101\tBSNAS 1 480 1020;MXCZM 9 420 -1;NOWHERE 11 1 2;x", "plan\t" + marina.ids[0] + "\t20270101\t-"));
        is("from the file", of(gras), "BSNAS 2027-01-02 02T08:00 02T17:00; MXCZM 2027-01-10 10T07:00 -");
        is("a ship without", of(marina), "");
        Plans.took(new Plans.Page(1, "MARDIGRAS", jan, ""), Plans.read(new Plans.Page(1, "MARDIGRAS", jan, ""), times(trip("Sat, Jan 9, 2027", "[Miami, Florida](Jan 9 dep 4pm); [Nassau, Bahamas](Jan 11 8am-5pm)"))), false, now, 1);
        is("its own page goes first, and has a day at sea", of(gras), "BSNAS 2027-01-02 02T08:00 02T17:00; USMIA 2027-01-09 - 09T16:00; BSNAS 2027-01-11 11T08:00 11T17:00");
        Tables.take(new ArrayList<String>());

        // ---- a ship's page of Cruise Port Live
        Plans.forget();
        String route = "{\"ship\":\"Mardi Gras\",\"date\":\"2027-01-09\",\"itin\":{\"from\":{\"code\":\"USPCV\",\"name\":\"Port Canaveral, FL\",\"short\":\"Port Canaveral\",\"lat\":28.41,\"lon\":-80.61,\"date\":\"2027-01-09\",\"depart\":\"15:30\"},\"stops\":["
            + "{\"code\":\"BSNAS\",\"name\":\"Nassau, Bahamas\",\"short\":\"Nassau\",\"lat\":25.08,\"lon\":-77.34,\"date\":\"2027-01-10\",\"arrive\":\"10:00\",\"depart_date\":\"2027-01-11\",\"depart\":\"01:00\"},{\"code\":\"GSC\",\"name\":\"Somewhere\",\"short\":\"X\",\"lat\":1,\"lon\":1,\"date\":null,\"arrive\":null},"
            + "{\"code\":\"DOAMB\",\"name\":\"Unknown Bay\",\"short\":\"Bay\",\"lat\":19.8,\"lon\":-70.74,\"date\":\"2027-01-13\",\"arrive\":\"08:00\",\"depart_date\":\"2027-01-13\",\"depart\":\"17:00\"}],\"back\":{\"date\":\"2027-01-16\",\"code\":\"USPCV\",\"short\":\"Port Canaveral\"},\"generated_at\":\"2027-01-04T10:22:08.860Z\"}}";
        String old = "<html><main><figure data-route=\"" + route.replace("\"", "&quot;") + "\"></figure><h2>Published port calls</h2>" + row("Tue, Jan 5", "Nassau, Bahamas", "7:30 AM", "5:00 PM", "x") + "<h2>Upcoming departures</h2>" + row("Sat, Jan 9", "Port Canaveral", "3:30 PM", "Nassau, Bahamas", "3")
            + row("Mon, Jan 18", "PortMiami", "—", "Cozumel, Mexico", "") + "<h2>Recent departures</h2>" + row("Sat, Jan 2", "Port Canaveral", "<i>scheduled </i>3:30 PM", "<i>sailed </i><b>4:18 PM</b>", "+48") + row("Thu, Dec 31", "PortMiami", "<i>scheduled </i>3:30 PM", "not recorded", "") + "</main></html>";
        took(page(2, "MARDIGRAS", 0), old, now);
        want = "USMIA 2026-12-31 - 31T15:30; USPCV 2027-01-02 - 02T16:18; BSNAS 2027-01-05 05T07:30 05T17:00; USPCV 2027-01-09 - 09T15:30; BSNAS 2027-01-10 10T10:00 11T01:00; DOPOP 2027-01-13 13T08:00 13T17:00; USPCV 2027-01-16 - -; USMIA 2027-01-18 - -";
        is("the next cruise and the tables", of(gras), want);
        took(page(1, "MARDIGRAS", jan), times(trip("Sat, Jan 9, 2027", "[Port Canaveral, Florida](Jan 9 7am-4pm); [Half Moon Cay, Bahamas](Jan 10 8am-5pm)"), trip("Sat, Jan 9, 2027", "[Port Canaveral, Florida](Jan 9 dep 4pm); [Half Moon Cay, Bahamas](Jan 14 8am-5pm)")), now);
        is("another site fills in a missing time and a day without a call", of(gras).contains("USPCV 2027-01-09 09T07:00 09T15:30; BSNAS 2027-01-10 10T10:00 11T01:00; DOPOP 2027-01-13 13T08:00 13T17:00; BSHMC 2027-01-14"), true);
        String then = route.replace("2027-01-09", "2027-01-16").replace("2027-01-10", "2027-01-17").replace("2027-01-11", "2027-01-18").replace("2027-01-13", "2027-01-20").replace("2027-01-16\",\"code", "2027-01-23\",\"code").replace("2027-01-04T", "2027-01-09T");
        took(page(2, "MARDIGRAS", 0), "<html><main><figure data-route=\"" + then.replace("\"", "&quot;") + "\"></figure><h2>Upcoming departures</h2>" + row("Sat, Jan 16", "Port Canaveral", "3:30 PM", "x", "3") + "</main></html>", now + 6 * DAY);
        Plans.on[1] = false; Plans.took(page(0, "BSCOC", jan), new ArrayList<Plans.Stop>(), false, now, now);
        is("once it sailed the page has the next one, and the cruise it is on stays", of(gras).contains("BSNAS 2027-01-05 05T07:30 05T17:00; USPCV 2027-01-09 - 09T15:30; BSNAS 2027-01-10 10T10:00 11T01:00; DOPOP 2027-01-13 13T08:00 13T17:00; USPCV 2027-01-16 - 16T15:30; BSNAS 2027-01-17"), true);
        is("that page cut off", Plans.read(page(2, "MARDIGRAS", 0), old.substring(0, old.length() - 9)), null);
        is("another page there", Plans.read(page(2, "MARDIGRAS", 0), "<html><main>Page not found</main></html>"), null);
        kept = Plans.text(Plans.keep()); before = of(gras); Plans.forget(); Plans.on[1] = false; Plans.open(Plans.parse(kept));
        is("kept over a restart too", of(gras), before);

        // ---- Cruise Port Live
        Boards.forget();
        long soon = at("2026-12-31T21:26:00Z");
        String feed = live("2026-12-31T21:25:06.709Z", "Mardi Gras,06:00,05:37,15:30,15:41", "Norwegian Joy,06:15,07:24,16:30,-", "Marina,06:15,-,16:30,-");
        Boards.took(2, Boards.read(2, feed, soon), soon, soon);
        is("left", boards("Mardi Gras"), "2 USMIA 31T10:37 31T20:41 gone to Nassau");
        is("in port", boards("Norwegian Joy"), "2 USMIA 31T12:24 31T21:30 in to Nassau");
        is("only planned: stays a plan", boards("Marina"), "2 USMIA 31T11:15 31T21:30 planned to Nassau");
        is("says nothing about the days to come", Boards.read(Ship.port("USMIA")) + " " + Boards.absent(gras, Ship.port("USMIA"), soon + 2 * DAY), "0 false");
        String had = Boards.text();
        long late = soon + 6 * HOUR;
        Boards.took(2, Boards.read(2, live("2027-01-01T03:25:06.709Z", "Norwegian Joy,06:15,07:24,16:30,-"), late), late, late);
        is("never heard leaving: not in port for ever", (Boards.of(joy).get(0).read - soon) / HOUR, 2);
        is("one that left stays known", boards("Mardi Gras"), "2 USMIA 31T10:37 31T20:41 gone to Nassau");
        is("a feed that has stopped", Boards.read(2, feed, soon + DAY), null);
        is("a feed that is cut off", Boards.read(2, feed.substring(0, feed.length() - 40), soon), null);
        is("something else", Boards.read(2, "<html></html>", soon), null);
        is("no ships today", Boards.read(3, live("2026-12-31T21:25:06.709Z"), soon).visits.size(), 0);
        Boards.forget();
        Boards.open(had);
        is("kept over a restart", boards("Norwegian Joy"), "2 USMIA 31T12:24 31T21:30 in to Nassau");
        Boards.Answer a = new Boards.Answer();
        a.read = soon;
        String pilots = "<html><span>As of 16:20, Thu, Dec 31, 2026</span><table><tr><th class=\"day-title\">Thu, Dec 31, 2026</th></tr><tr><td><div class=\"bbp-service-badge-top\"><div>DEPARTURE</div></div></td><td class=\"service-time-col\">17:00</td><td><div class=\"font-weight-bold\">NORWEGIAN JOY</div><div class=\"vessel-type\">CRUISE</div></td><td class=\"location-col\"></td></tr></table></html>";
        Boards.took(1, Boards.read(1, pilots, soon), soon, soon);
        is("the pilots go first, one call, with what only the other knows", boards("Norwegian Joy"), "1 USMIA 31T12:24 31T22:00 in to Nassau");
        Boards.took(2, Boards.read(2, live("2026-12-31T21:25:06.709Z", "Norwegian Joy,06:15,07:24,17:00,16:20"), soon), soon, soon);
        is("one that was seen leaving is gone, whatever the pilots' board says", boards("Norwegian Joy"), "1 USMIA 31T12:24 31T21:20 gone to Nassau");
        Boards.took(2, Boards.read(2, feed, soon), soon, soon);
        Boards.on[0] = false; Boards.took(3, new Boards.Answer(), soon, soon);
        is("without the pilots", boards("Norwegian Joy"), "2 USMIA 31T12:24 31T21:30 in to Nassau");
        Boards.on[0] = true; Boards.on[1] = false; Boards.took(3, new Boards.Answer(), soon, soon);
        is("without Cruise Port Live", boards("Mardi Gras"), "");
        // ---- Cozumel
        Boards.forget();
        String coz = cozumel("M/S NORWEGIAN JOY,31/12/2026,09:30,31/12/2026,21:00,green", "MARDI GRAS ,31/12/2026,07:00,31/12/2026,16:00,green", "M/V MARINA,1/01/2027,07:00,1/01/2027,18:00,yellow", "NORWEGIAN JOY,2/01/2027,07:00,2/01/2027,18:00,red");
        Boards.took(8, Boards.read(8, coz, soon), soon, soon);
        is("arrived and still there", boards("Norwegian Joy") + " " + (soon - Boards.of(joy).get(0).read), "8 MXCZM 31T14:30 01T02:00 in 0");
        is("arrived, and by now past its time to leave", (Boards.of(gras).get(0).goes - Boards.of(gras).get(0).read) / 60000, 30);
        is("expected", boards("Marina"), "8 MXCZM 01T12:00 01T23:00 planned");
        Ship.Port there = Ship.port("MXCZM");
        is("called off", Boards.off(joy, there, soon + 38 * HOUR) + " " + Boards.off(joy, there, soon) + " " + Boards.off(marina, there, soon + 38 * HOUR), "true false false");
        had = Boards.text(); Boards.forget(); Boards.open(had);
        is("over a restart", Boards.off(joy, there, soon + 38 * HOUR) + " " + boards("Marina"), "true 8 MXCZM 01T12:00 01T23:00 planned");
        is("cut off", Boards.read(8, coz.substring(0, coz.length() - 9), soon), null);
        is("an old list", Boards.read(8, coz, soon + 10 * DAY), null);
        is("without the lights", Boards.read(8, coz.replace("circle_", "ring_"), soon), null);

        // ---- how boards and plans come together
        Plans.forget(); Boards.forget();
        took(page(1, "NORWEGIANJOY", jan - 1), times(trip("Thu, Dec 31, 2026", "[Miami, Florida](Dec 31 dep 4pm); [Nassau, Bahamas](Jan 1 8am-5pm); [Miami, Florida](Jan 4 arr 7am)")), soon);
        is("only a plan", calls(joy), "USMIA 2026-12-31 - 31T16:00; BSNAS 2027-01-01 01T08:00 01T17:00; USMIA 2027-01-04 04T07:00 -");
        Boards.took(2, Boards.read(2, feed, soon), soon, soon);
        is("today's list has that call: it goes first, and the plan has the rest", calls(joy), "USMIA 2026-12-31 31T07:24 31T16:55; BSNAS 2027-01-01 01T08:00 01T17:00; USMIA 2027-01-04 04T07:00 -");
        System.out.println(bad == 0 ? "all right" : bad + " wrong");
        System.exit(bad == 0 ? 0 : 1);
    }

    private static List<Ship> many(int n) { List<Ship> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(ship(100 + i, "Ship " + i)); return l; }

    private static String shore(String... calls) {
        StringBuilder b = new StringBuilder("<html>onshoreday.com<ol>");
        for (String c : calls) { int i = c.indexOf(','); b.append("<li><b>").append(c.substring(0, i)).append("</b><small class=\"cd-small\">").append(c.substring(i + 1).replace(';', ',').replace(" | ", "<!-- --> \u00b7 ")).append("</small></li>"); }
        return b + "</ol></html>";
    }

    private static String leg(String port, String comes, String goes) {
        return "<li><b>" + port + "</b> <span>" + (comes == null ? "" : "an <time data-ts=\"1\" data-lokal=\"" + comes + "\"><span>x</span></time>" + (goes == null ? "" : ", ")) + (goes == null ? "" : "ab <time data-ts=\"1\" data-lokal=\"" + goes + "\"><span>x</span></time>") + "</span></li>";
    }

    private static String port(String leg, Plans.Page g) { return Plans.read(g, "<html>schiffsradar24<ol class=\"sr24b-route\">" + leg + "</ol></html>").get(0).port; }
}
