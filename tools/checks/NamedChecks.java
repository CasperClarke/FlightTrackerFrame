package com.flightframe;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** Checks of the search for cruise ships and ports, with those in the livery file, and for spacecraft. See README.md for how to run it. */
public final class NamedChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static String first(String typed) { List<Named.Hit> h = Named.find(typed, true); return h.isEmpty() ? "-" : h.get(0).name(); }

    private static boolean among(String typed, String name) { for (Named.Hit h : Named.find(typed, true)) if (h.name().equals(name)) return true; return false; }

    private static String meant(String typed) { Named.Hit h = Named.meant(Named.find(typed, true), false); return h == null ? "-" : h.name(); }

    public static void main(String[] args) throws IOException {
        List<String> ships = new ArrayList<>(), ports = new ArrayList<>(), hulls = new ArrayList<>();
        for (String l : Files.readAllLines(Paths.get("assets/liveries.txt"), StandardCharsets.UTF_8)) {
            if (l.isEmpty() || l.indexOf('\t') < 0) continue;
            (l.charAt(0) == 'B' ? ships : l.charAt(0) == 'D' ? ports : l.charAt(0) == 'W' ? hulls : new ArrayList<String>()).add(l.substring(1));
        }
        Ship.take(ships, ports, hulls);
        is("there are ships and ports", Ship.all.size() > 100 && Ship.ports.size() > 200, true);

        for (Ship s : Ship.all) if (!among(s.name, s.name) || Named.find(s.name, false).get(0).rank != Named.WHOLE) is("finds " + s.name, false, true);
        for (Ship.Port p : Ship.ports) if (!among(p.name, p.name)) is("finds " + p.name, false, true);

        String[][] spellings = {{"ST THOMAS", "Saint Thomas"}, {"st. thomas", "Saint Thomas"}, {"St.Thomas", "Saint Thomas"}, {"SAINT THOM", "Saint Thomas"}, {"CHARLOTTE AMALIE", "Saint Thomas"}, {"ST MAARTEN", "Sint Maarten"}, {"SINT MAARTEN", "Sint Maarten"},
                {"COCO CAY", "CocoCay"}, {"COCOCAY", "CocoCay"}, {"PERFECT DAY", "CocoCay"}, {"KEYWEST", "Key West"}, {"FT LAUDERDALE", "Fort Lauderdale"}, {"PORT EVERGLADES", "Fort Lauderdale"}, {"CANAVERAL", "Port Canaveral"}, {"ROME", "Civitavecchia"},
                {"ICON", "Icon of the Seas"}, {"MARDI", "Mardi Gras"}, {"MEIN SCHIFF 4", "Mein Schiff 4"}, {"QUEEN MARY 2", "Queen Mary 2"}, {"FREEPORT", "Freeport"}};
        for (String[] s : spellings) is(s[0], first(s[0]), s[1]);
        for (String[] s : spellings) is(s[0] + " is enough", meant(s[0]), s[1]);

        is("one letter says nothing", Named.find("C", true).size(), 0);
        is("several fit", meant("CARNIVAL"), "-");
        is("ships of a line", Named.find("ROYAL CARIBBEAN", true).size() > 20, true);
        is("line and name", first("ROYAL ICON"), "Icon of the Seas");
        is("both kinds for one word", among("VICTORIA", "Victoria") && among("VICTORIA", "Queen Victoria"), true);
        is("the port of that name", meant("VICTORIA"), "Victoria");
        is("codes of crews aren't offered", Named.find("BSCC", true).size(), 0);
        is("no mistakes unless asked", Named.find("KOZUMEL", false).size(), 0);
        String[][] mistakes = {{"KOZUMEL", "Cozumel"}, {"COZMUEL", "Cozumel"}, {"NASAU", "Nassau"}, {"GALVASTON", "Galveston"}, {"MARDY GRAS", "Mardi Gras"}, {"BARBADOES", "Barbados"}};
        for (String[] s : mistakes) { is(s[0], first(s[0]), s[1]); is(s[0] + " is asked about", meant(s[0]), "-"); }
        is("nonsense", Named.find("XQZWVK", true).size(), 0);
        for (String s : new String[] {"AA123", "DELTA 456", "N565AB", "N14544", "G-XLEA", "JA8089", "UAL12", "", " ", "-", "ISS"}) is("\"" + s + "\" is neither", Named.find(s, false).size(), 0);

        List<Named.Thing> space = new ArrayList<>();
        space.add(new Named.Thing("S25544", "Space Station", "", "Spacecraft", "ISS"));
        space.add(new Named.Thing("S25544", "Crew Dragon 13", "", "Spacecraft", "Crew-13"));
        space.add(new Named.Thing("Ua", "Starlink Group 6-1", "", "Rockets SpaceX X", "Falcon 9"));
        space.add(new Named.Thing("Ub", "NROL-159", "", "Rockets SpaceX X", "Falcon 9"));
        Named.space(space);
        String[][] there = {{"ISS", "Space Station"}, {"SPACE STATION", "Space Station"}, {"CREW DRAGON", "Crew Dragon 13"}, {"CREW 13", "Crew Dragon 13"}, {"STARLINK", "Starlink Group 6-1"}, {"NROL 159", "NROL-159"}, {"NASSAU", "Nassau"}, {"ICON", "Icon of the Seas"}};
        for (String[] s : there) is(s[0] + " with space", meant(s[0]), s[1]);
        is("two launches of a rocket", Named.find("FALCON 9", false).size() + meant("FALCON 9"), "2-");
        is("by the maker", Named.find("SPACE X", false).size(), 2);
        is("a mistake", first("CREW DRAGN"), "Crew Dragon 13");
        Named.forget();
        is("gone once the search is closed", Named.find("ISS", false).size(), 0);
        System.out.println(failed == 0 ? "All right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
