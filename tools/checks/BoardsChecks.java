package com.flightframe;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TimeZone;

/** Tries out the reading of the harbor pilots' boards. The pages here are written like the real ones; whole saved pages can be given as arguments: Canaveral's, Miami's and "2026-12-31T15:41", when they were saved. */
public class BoardsChecks {
    private static int bad;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) bad++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static final long MIN = 60000, HOUR = 60 * MIN;
    private static long at(String s) { return LocalDateTime.parse(s).atZone(ZoneId.of("America/New_York")).toInstant().toEpochMilli(); }
    private static String clock(long t) { return t == 0 ? "-" : java.time.Instant.ofEpochMilli(t).atZone(ZoneId.of("America/New_York")).toLocalDateTime().toString(); }
    private static Ship ship(String name) { return new Ship(new long[] {1}, name, "", "", 2000); }

    private static Ship.Port port(String code) { return new Ship.Port(code, code, 27, -80, "", ""); }

    private static String of(String name) {
        StringBuilder b = new StringBuilder();
        for (Boards.Visit v : Boards.of(ship(name))) b.append(b.length() > 0 ? "; " : "").append(v.port.code).append(' ').append(v.berth).append(' ').append(clock(v.comes)).append(' ').append(clock(v.goes)).append(' ').append(new String[] {"planned", "in", "gone"}[v.state]).append(v.side == 0 ? "" : v.side == 1 ? " PS" : " SS");
        return b.toString();
    }

    private static String canaveral(String... rows) {
        StringBuilder b = new StringBuilder("<html><table id=\"ship-schedule\"><thead><tr><th>Status</th><th>Vessel</th><th>Arrival Berth</th>\n<th>Arrival Date</th><th>ETA Time</th><th>Arrival Draft</th><th>Departure Date</th><th>ETD Time</th><th>Cargo Type</th><!--th>Notes</th --></tr></thead><tbody>");
        for (String r : rows) {
            b.append("<tr class=\"x\" data-id=\"1\">");
            for (String c : r.split(",", -1)) b.append("\n<td>").append(c).append("</td>");
            b.append("</tr>");
        }
        return b + "</tbody></table></html>";
    }

    /** Rows as "DEPARTURE,15:30,NAME,CRUISE,P3 F,(SS)", or a day. */
    private static String miami(String asOf, String... rows) {
        StringBuilder b = new StringBuilder("<html><span>As of " + asOf + "</span><table>");
        for (String r : rows) {
            String[] f = r.split(",");
            if (f.length < 6) { b.append("<tr>\n<th class=\"day-title\" colspan=\"5\">").append(r).append("</th></tr>"); continue; }
            b.append("<tr class=\"service-row\">\n<td class=\"action-col\"><div class=\"bbp-service-badge-top bbp-bg\">\n<div>").append(f[0]).append("</div>\n<div class=\"time-in-badge\">").append(f[1]).append("</div></div><div class=\"bbp-service-badge-bottom\">CONFIRMED</div></td>\n<td class=\"service-time-col\">").append(f[1])
                .append("</td><td class=\"vessel-col\"><div class=\"text-truncate font-weight-bold w-100\">").append(f[2]).append("</div>\n<div class=\"vessel-type\">").append(f[3]).append("</div><span>").append(f[4]).append("</span></td><td class=\"location-col\"><div>\n<span>Loc:&nbsp;</span>\n<span>").append(f[4]).append("</span><span class=\"pl-1\">").append(f[5]).append("</span></div></td></tr>");
        }
        return b + "</table></html>";
    }

    private static void took(int board, String page, String when) { Boards.took(board, Boards.read(board, page, at(when)), at(when), at(when)); }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.US);
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"));  // The boards are in Florida's time, wherever the frame is.
        Ship.ports = java.util.Arrays.asList(port("USMIA"), port("USPCV"), port("USPEF"));
        final int C = Boards.CANAVERAL, M = Boards.MIAMI;

        // Canaveral.
        String head = "Departed,CARNIVAL GLORY,CT05,12/31/2026,05:00,27,12/31/2026,15:00,Passenger";
        String page = canaveral(head, "In Port,NORWEGIAN GETAWAY,CT06,12/31/2026,06:00,28,12/31/2026,16:15,Passenger", "Scheduled,CARNIVAL GLORY,CT05,1/4/2027,05:00,27,1/4/2027,15:00,Passenger",
                "In Port,SOME TANKER,CT01,12/31/2026,06:00,28,12/31/2026,16:15,Petroleum", "Waiting,ODD ONE,CT01,12/31/2026,06:00,28,12/31/2026,16:15,Passenger", "Confirmed,NO TIME,CT01,,,28,,,Passenger", "Confirmed,DISNEY &amp; CO,CT08,1/1/2027,04:00,28,,,Passenger");
        took(C, page, "2026-12-31T15:41");
        is("in port", of("Norwegian Getaway"), "USPCV CT06 2026-12-31T06:00 2026-12-31T16:15 in");
        is("gone, and back next year", of("Carnival Glory"), "USPCV CT05 2026-12-31T05:00 2026-12-31T15:00 gone; USPCV CT05 2027-01-04T05:00 2027-01-04T15:00 planned");
        is("not a cruise ship", of("Some Tanker"), "");
        is("a status nobody knows", of("Odd One"), "");
        is("without times", of("No Time"), "");
        is("without a departure", of("Disney & Co"), "USPCV CT08 2027-01-01T04:00 - planned");
        is("part of a name", of("Getaway"), "");
        is("when it was read", clock(Boards.read(port("USPCV"))), "2026-12-31T15:41");
        is("Miami not yet", Boards.read(port("USMIA")), 0);
        is("a port without a board", Boards.read(port("USPEF")), 0);
        is("no port", Boards.read(null), 0);

        // Pages that aren't what they should be.
        for (String p : new String[] {"", "<html>Maintenance</html>", page.replace("Vessel", "Ship"), page.replace("ship-schedule", "list"), canaveral(), page.replace("Passenger", "Cruise"), page.substring(0, 700)}) is("not a board: " + p.length(), Boards.read(C, p, at("2026-12-31T15:41")), null);
        is("a board of last month", Boards.read(C, page, at("2027-01-31T15:41")), null);
        is("times that aren't", Boards.read(C, canaveral("In Port,A,CT1,31/12/2026,06:00,2,12/31/2026,25:99,Passenger"), at("2026-12-31T15:41")), null);
        took(C, "<html>Maintenance</html>", "2026-12-31T18:00");
        is("one failure: what was known stays", of("Norwegian Getaway"), "USPCV CT06 2026-12-31T06:00 2026-12-31T16:15 in");
        is("with its old time", clock(Boards.read(port("USPCV"))), "2026-12-31T15:41");

        // Miami.
        took(M, miami("15:41, Thu, Dec 31, 2026", "Thu, Dec 31, 2026", "DEPARTURE,15:30,CARNIVAL CONQUEST,CRUISE,P3 F,(SS)", "DEPARTURE,16:00,A FREIGHTER,CONTAINER,X,(SS)", "ARRIVAL,16:30,ICON OF THE SEAS,CRUISE,PA,(PS)",
                "Fri, Jan 1, 2027", "DEPARTURE,02:00,ICON OF THE SEAS,CRUISE,PA,(PS)", "ARRIVAL,05:00,MSC WORLD AMERICA,CRUISE,AA (8),(XX)", "Mon, Jan 4, 2027", "ARRIVAL,05:00,CARNIVAL CONQUEST,CRUISE,P3 F,(PS)", "DEPARTURE,15:30,CARNIVAL CONQUEST,CRUISE,P3 F,(PS)"), "2026-12-31T15:42");
        is("in port, and again on Monday", of("Carnival Conquest"), "USMIA P3 F - 2026-12-31T15:30 in SS; USMIA P3 F 2027-01-04T05:00 2027-01-04T15:30 planned PS");
        is("over midnight and New Year", of("Icon of the Seas"), "USMIA PA 2026-12-31T16:30 2027-01-01T02:00 planned PS");
        is("no departure yet, side unknown", of("MSC World America"), "USMIA AA (8) 2027-01-01T05:00 - planned");
        is("not a cruise ship", of("A Freighter"), "");
        is("as old as the page says", clock(Boards.read(port("USMIA"))), "2026-12-31T15:41");
        is("Canaveral still there", of("Norwegian Getaway").isEmpty(), false);

        took(M, miami("17:05, Thu, Dec 31, 2026", "Fri, Jan 1, 2027", "DEPARTURE,02:00,ICON OF THE SEAS,CRUISE,PA,(PS)", "ARRIVAL,05:00,MSC WORLD AMERICA,CRUISE,AA (8),(XX)", "Mon, Jan 4, 2027", "ARRIVAL,05:00,CARNIVAL CONQUEST,CRUISE,P3 F,(PS)", "DEPARTURE,15:30,CARNIVAL CONQUEST,CRUISE,P3 F,(PS)"), "2026-12-31T17:05");
        is("its departure is off the board: gone", of("Carnival Conquest"), "USMIA P3 F - 2026-12-31T15:30 gone SS; USMIA P3 F 2027-01-04T05:00 2027-01-04T15:30 planned PS");
        is("its arrival is off the board: in port since then", of("Icon of the Seas"), "USMIA PA 2026-12-31T16:30 2027-01-01T02:00 in PS");
        String kept = Boards.text();

        took(M, miami("06:00, Fri, Jan 1, 2027", "Mon, Jan 4, 2027", "ARRIVAL,05:00,CARNIVAL CONQUEST,CRUISE,P3 F,(PS)", "DEPARTURE,15:30,CARNIVAL CONQUEST,CRUISE,P3 F,(PS)"), "2027-01-01T06:00");
        is("came, departure not known", of("MSC World America"), "USMIA AA (8) 2027-01-01T05:00 - in");
        is("left at night", of("Icon of the Seas"), "USMIA PA 2026-12-31T16:30 2027-01-01T02:00 gone PS");
        took(M, miami("07:00, Fri, Jan 1, 2027", "Fri, Jan 1, 2027", "DEPARTURE,16:00,MSC WORLD AMERICA,CRUISE,AA (8),(SS)"), "2027-01-01T07:00");
        is("and then known", of("MSC World America"), "USMIA AA (8) 2027-01-01T05:00 2027-01-01T16:00 in SS");
        is("called off", of("Carnival Conquest"), "USMIA P3 F - 2026-12-31T15:30 gone SS");
        took(M, miami("07:00, Fri, Jan 1, 2027", "Tue, Jan 5, 2027", "ARRIVAL,05:00,X,CRUISE,P3 F,(PS)"), "2027-01-05T04:00");
        is("a page that stands still gets old", clock(Boards.read(port("USMIA"))), "2027-01-01T07:00");
        is("Miami without its clock", Boards.read(M, miami("nothing", "Tue, Jan 5, 2027", "ARRIVAL,05:00,X,CRUISE,P3 F,(PS)"), at("2027-01-05T04:00")), null);
        is("Miami, cut off", Boards.read(M, miami("07:00, Fri, Jan 1, 2027", "Fri, Jan 1, 2027", "DEPARTURE,16:00,A,CRUISE,PA,(SS)").replace("</table></html>", ""), at("2027-01-01T07:00")), null);
        is("Miami, empty", Boards.read(M, miami("07:00, Fri, Jan 1, 2027"), at("2027-01-01T07:00")), null);

        // Left before its time, and a stop that was called off before it came.
        Boards.forget();
        took(M, miami("10:00, Fri, Jan 1, 2027", "Fri, Jan 1, 2027", "DEPARTURE,16:00,A,CRUISE,PA,(SS)", "Sat, Jan 2, 2027", "ARRIVAL,16:00,B,CRUISE,PA,(SS)", "ARRIVAL,17:00,C,CRUISE,PA,(SS)"), "2027-01-01T10:00");
        took(M, miami("14:00, Fri, Jan 1, 2027", "Sat, Jan 2, 2027", "ARRIVAL,17:00,C,CRUISE,PA,(SS)"), "2027-01-01T14:00");
        is("left early", of("A"), "USMIA PA - 2027-01-01T14:00 gone SS");
        is("never came", of("B"), "");

        // Over a restart.
        Boards.forget();
        is("nothing kept", of("Icon of the Seas"), "");
        Boards.open(kept);
        is("kept", of("Icon of the Seas"), "USMIA PA 2026-12-31T16:30 2027-01-01T02:00 in PS");
        is("the same text again", Boards.text().equals(kept), true);
        for (String broken : new String[] {"", "x", "1\t2\nx", "1\t2\n7\tA\tB\t1\t2\t1\t1\t1", kept.substring(0, kept.length() - 15)}) { Boards.forget(); Boards.open(broken); is("broken file", Boards.text().split("\n").length < 9, true); }
        List<Ship.Port> had = Ship.ports;
        Boards.forget(); Boards.open(kept);
        Ship.ports = Collections.emptyList();
        is("no ports known", of("Icon of the Seas"), "");
        Ship.ports = had;
        is("known again", of("Icon of the Seas").isEmpty(), false);

        // How often: a day of a frame that asks every minute whether it is time.
        for (int k = 0; k < 3; k++) {
            Boards.forget();
            Boards.on[1] = Boards.on[2] = false;  // PlansChecks has the others.
            int[] asked = new int[2];
            for (long t = 1; t < 24 * HOUR; t += MIN) {
                int b = Boards.due(at("2026-12-31T00:00") + t, t);
                if (b < 0) continue;
                asked[b]++;
                long now = at("2026-12-31T00:00") + t;
                Boards.Answer a = k == 2 ? null : Boards.read(b, b == M ? miamiAt(now, k == 0) : canaveral("Scheduled,A,CT1," + day(now + (k == 0 ? 48 : 1) * HOUR) + ",2,,,Passenger"), now);
                Boards.took(b, a, at("2026-12-31T00:00") + t, t);
            }
            is(k == 0 ? "calm: about hourly " + asked[0] + " " + asked[1] : k == 1 ? "ships come: every 20 minutes " + asked[0] + " " + asked[1] : "failing: seldom " + asked[0] + " " + asked[1],
                    asked[0] >= (k == 0 ? 21 : k == 1 ? 60 : 6) && asked[0] <= (k == 0 ? 27 : k == 1 ? 80 : 10) && asked[1] >= (k == 0 ? 21 : k == 1 ? 60 : 6) && asked[1] <= (k == 0 ? 27 : k == 1 ? 80 : 10), true);
        }
        Boards.forget(); Boards.open(kept);
        is("just read before a restart: not again", Boards.due(at("2026-12-31T17:10"), 5000), C);

        // Anything at all must not break it.
        Random r = new Random(1);
        String m = miami("15:41, Thu, Dec 31, 2026", "Thu, Dec 31, 2026", "DEPARTURE,15:30,CARNIVAL CONQUEST,CRUISE,P3 F,(SS)");
        for (int i = 0; i < 20000; i++) for (int b = 0; b < 2; b++) {
            StringBuilder s = new StringBuilder(b == 0 ? page : m);
            for (int j = r.nextInt(6); j >= 0; j--) { int p = r.nextInt(s.length() - 40); if (r.nextBoolean()) s.delete(p, p + r.nextInt(40)); else s.insert(p, "<>&\"/, :".charAt(r.nextInt(8))); }
            Boards.read(b, s.toString(), at("2026-12-31T15:41"));
        }
        is("20,000 damaged pages", "read", "read");

        if (args.length == 3) {
            Boards.forget();
            for (int b = 0; b < 2; b++) {
                String s = new String(Files.readAllBytes(Paths.get(args[b])), StandardCharsets.UTF_8);
                Boards.Answer a = Boards.read(b, s, at(args[2]));
                is("a real page " + b, a != null, true);
                Boards.took(b, a, at(args[2]), 1);
                System.out.println(Boards.text().split("\n").length - 1 + " visits");
            }
            for (String s : new String[] {"Norwegian Getaway", "Carnival Glory", "Carnival Conquest", "Norwegian Joy", "Disney Wish", "Utopia of the Seas"}) System.out.println("  " + s + ": " + of(s));
        }
        System.out.println(bad == 0 ? "all right" : bad + " WRONG");
        if (bad > 0) System.exit(1);
    }

    private static String day(long t) { LocalDateTime d = java.time.Instant.ofEpochMilli(t).atZone(ZoneId.of("America/New_York")).toLocalDateTime(); return d.getMonthValue() + "/" + d.getDayOfMonth() + "/" + d.getYear() + "," + String.format("%02d:%02d", d.getHour(), d.getMinute()); }

    private static String miamiAt(long t, boolean calm) {
        java.time.format.DateTimeFormatter d = java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US);
        LocalDateTime now = java.time.Instant.ofEpochMilli(t).atZone(ZoneId.of("America/New_York")).toLocalDateTime(), then = now.plusHours(calm ? 48 : 1);
        return miami(String.format("%02d:%02d, ", now.getHour(), now.getMinute()) + now.format(d), then.format(d), "ARRIVAL," + String.format("%02d:%02d", then.getHour(), then.getMinute()) + ",A,CRUISE,PA,(SS)");
    }
}
