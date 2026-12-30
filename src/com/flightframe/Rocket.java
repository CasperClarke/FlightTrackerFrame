package com.flightframe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a kind of rocket looks like and how it flies, roughly: sizes in meters and times in seconds after liftoff. The
 * times only count where the launch list has none for a launch. The livery file can bring newer ones, see
 * tools/liveries/rockets.py; the table here is for when it has none.
 */
final class Rocket {
    static final char FAIRING = 'F', DRAGON = 'D', STARLINER = 'B', ORION = 'O', SHIP = 'S', TOWER = 'T', BLUNT = 'N';  // What is on top.
    static final char KEROSENE = 'K', METHANE = 'M', HYDROGEN = 'H', SOLID = 'S', STORABLE = 'Y';                       // What the flame looks like.

    // As the launch list calls them; the longest name that fits counts.
    // Then: first stage | second stage | top | boosters: how many, or # for a digit of the name | fuel | boosters off, first stage off, in orbit | the rest
    // Stage: width, length, color. rest: L lands on legs, C is caught, X black band between the stages, W has wings and drops from an airplane, P boosters like cones, Z two-tone.
    private static final String[] ALL = {
        // American
        "Falcon 9|3.7,42,f2f2f0|3.7,14,f2f2f0|F,5.2,13.2,f2f2f0||K|0,146,519|LX",
        "Falcon Heavy|3.7,42,f2f2f0|3.7,14,f2f2f0|F,5.2,13.2,f2f2f0|2,3.7,44,f2f2f0|K|147,231,520|LX",
        "Starship|9,72,b9bec3|9,1,b9bec3|S,9,51,b9bec3||M|0,140,490|C",
        "Super Heavy|9,72,b9bec3|9,1,b9bec3|S,9,51,b9bec3||M|0,140,490|C",
        "New Glenn|7,57,f0f2f5|7,16,f0f2f5|F,7,22,f0f2f5||M|0,190,780|L",
        "Vulcan|5.4,33,f3f1ee|5.4,12,f3f1ee|F,5.4,16,f3f1ee|#,1.6,22,f3f1ee|M|110,295,640|R",
        "Atlas V|3.8,32,b5713a|3.1,11,f0f0f0|F,5.4,20,f0f0f0|5,1.6,17,f0f0f0|K|105,262,720|",
        "Atlas V N|3.8,32,b5713a|3.1,11,f0f0f0|B,4.6,7,d9dde0|2,1.6,17,f0f0f0|K|140,268,715|",
        "Space Launch System|8.4,65,d07a35|5.1,12,f0f0f0|O,5,20,f0f0f0|2,3.7,54,f0f0f0|H|132,485,490|",
        "Electron|1.2,12.1,1c1e22|1.2,2.6,1c1e22|F,1.2,2.6,1c1e22||K|0,146,555|",
        "Neutron|7,28,3a3634|6,4,3a3634|N,6,11,3a3634||M|0,150,520|L",
        "Firefly Alpha|1.8,18,2a2c30|1.8,6,2a2c30|F,2.2,5.5,f2f3f3||K|0,163,480|",
        "Minotaur|2.3,14,e9e9e4|2.3,4,e9e9e4|F,2.3,6,e9e9e4||S|0,60,900|",
        "Minotaur IV|2.3,14,e9e9e4|2.3,4,e9e9e4|F,2.3,6,e9e9e4||S|0,60,900|",
        "Minotaur I|1.7,11,e8b81e|1.3,3,e9e9e4|F,1.3,5,e9e9e4||S|0,61,700|",
        "Minotaur-C|2.3,13,e9e9e4|1.3,9,e9e9e4|F,2.3,7,e9e9e4||S|0,80,800|",
        "Pegasus|1.3,9,f2f2f0|1.3,4,f2f2f0|F,1.3,3,f2f2f0||S|0,77,560|W",
        "Astra Rocket|1.8,14,b9b7b0|1.8,2,b9b7b0|F,1.8,3,ececec||K|0,170,520|",
        "Nova|4.2,26,b4b7b9|4.2,5,f0f1f1|F,4.2,9,f0f1f1||M|0,150,520|L",
        "Terran R|5.5,49,f0f0f0|5.5,14,f0f0f0|F,5.5,20,f0f0f0||M|0,160,540|L",
        // Elsewhere
        "Ariane 6|5.4,31,f1efe9|5.4,11,f1efe9|F,5.4,20,f1efe9|#,3.4,14,f1efe9|H|137,470,1080|",
        "Vega|3.4,12,f1efe9|2.4,12,f1efe9|F,3.3,9.5,f1efe9||S|0,142,900|",
        "Soyuz|2.9,28,c98a4b|2.7,7,8b9a86|F,3.9,11,eeeeea|4,2.6,19,8b9a86|K|118,287,528|P",
        "Soyuz 2.1b|2.9,28,c98a4b|2.7,7,8b9a86|F,3.9,11,eeeeea|4,2.6,19,8b9a86|K|118,287,528|P",
        "Soyuz-5|4.1,40,f0f0f0|4.1,11,f0f0f0|F,4.1,11,f0f0f0||K|0,170,560|",
        "Angara 1|2.9,26,f0f0f0|2.7,7,f0f0f0|F,2.9,9,f0f0f0||K|0,235,560|",
        "Angara A5|2.9,26,f0f0f0|3.6,14,f0f0f0|F,4.4,14,f0f0f0|4,2.9,25,f0f0f0|K|214,325,750|",
        "Proton|6.6,21,d3d6d9|4.1,21,eceeec|F,4.4,15,eceeec||Y|0,122,585|",
        "Long March|3.35,28,f0f0f0|3.35,12,f0f0f0|F,3.4,8,f0f0f0||Y|0,155,600|",
        "Long March 2F|3.35,28,f0f0f0|3.35,14,f0f0f0|T,3.4,8,f0f0f0|4,2.25,15,f0f0f0|Y|155,160,585|",
        "Long March 3B|3.35,26,f0f0f0|3.35,20,f0f0f0|F,4,9.5,f0f0f0|4,2.25,16,f0f0f0|Y|140,158,620|",
        "Long March 3C|3.35,26,f0f0f0|3.35,20,f0f0f0|F,4,9.5,f0f0f0|2,2.25,16,f0f0f0|Y|127,146,620|",
        "Long March 5|5,33,f0f0f0|5,12,f0f0f0|F,5.2,14,f0f0f0|4,3.35,27,f0f0f0|H|175,465,760|",
        "Long March 5B|5,33,f0f0f0|5,1,f0f0f0|F,5.2,20,f0f0f0|4,3.35,27,f0f0f0|H|175,480,490|",
        "Long March 6|3.35,15,f0f0f0|2.25,8,f0f0f0|F,2.6,6,f0f0f0||K|0,155,900|",
        "Long March 6A|3.35,28,f0f0f0|3.35,10,f0f0f0|F,4.2,12,f0f0f0|4,2,14,f0f0f0|K|115,180,620|",
        "Long March 7|3.35,28,f0f0f0|3.35,11,f0f0f0|F,4.2,13,f0f0f0|4,2.25,27,f0f0f0|K|175,186,600|",
        "Long March 8|3.35,28,f0f0f0|3.35,10,f0f0f0|F,4.2,12,f0f0f0|2,2.25,27,f0f0f0|K|160,175,600|",
        "Long March 8A|3.35,28,f0f0f0|3.35,12,f0f0f0|F,5.2,12,f0f0f0|2,2.25,27,f0f0f0|K|160,175,600|",
        "Long March 10|5,43,f0f0f0|5,22,f0f0f0|T,5,16,f0f0f0|2,5,46,f0f0f0|K|155,185,600|",
        "Long March 10A|5,43,f0f0f0|5,14,f0f0f0|F,5,12,f0f0f0||K|0,170,560|L",
        "Long March 10B|5,43,f0f0f0|5,14,f0f0f0|F,5,12,f0f0f0||K|0,170,560|L",
        "Long March 11|2,14,f0f0f0|2,4,f0f0f0|F,2,4,f0f0f0||S|0,71,700|",
        "Long March 12|3.8,40,f0f0f0|3.8,11,f0f0f0|F,5.2,12,f0f0f0||K|0,170,560|",
        "Kuaizhou|1.4,13,f0f0f0|1.4,4,f0f0f0|F,1.4,4,f0f0f0||S|0,65,800|",
        "Kinetica 1|2.65,18,f0f0f0|2.65,6,f0f0f0|F,2.65,7,f0f0f0||S|0,80,800|",
        "Kinetica 2|3.35,33,f0f0f0|3.35,9,f0f0f0|F,4.2,11,f0f0f0|2,3.35,33,f0f0f0|K|160,190,560|",
        "Ceres|1.4,12,f0f0f0|1.4,4,f0f0f0|F,1.4,4,f0f0f0||S|0,75,750|",
        "Smart Dragon|2.65,18,f0f0f0|2.65,6,f0f0f0|F,3.3,8,f0f0f0||S|0,80,800|",
        "Zhuque-2|3.35,34,f0f0f0|3.35,8,f0f0f0|F,3.35,8,f0f0f0||M|0,170,620|",
        "Zhuque-3|4.5,45,aeb8c0|4.5,9,8795a0|F,4.5,12,c3c7cb||M|0,150,560|L",
        "Tianlong|3.8,45,f0f0f0|3.8,11,f0f0f0|F,4.2,14,f0f0f0||K|0,160,560|",
        "H3|5.3,37,d9963c|5.3,11,b6ac5e|F,5.2,14,f0f0f0|#,2.5,14.6,f0f0f0|H|116,300,1000|",
        "Epsilon|2.6,14,f0f0f0|2.5,5,f0f0f0|F,2.6,8,f0f0f0||S|0,110,900|",
        "Kii|1.35,11,f0f0f0|1.35,3,f0f0f0|F,1.5,4,f0f0f0||S|0,95,900|",
        "PSLV|2.8,20,f1ece2|2.8,15,8c2f2c|F,3.2,8.3,f0f0f0|6,1,12,f0f0f0|S|92,110,1000|",
        "GSLV|2.8,20,f1ece2|2.8,19,f1ece2|F,4,8.6,f0f0f0|4,2.1,20,f0f0f0|Y|150,152,1050|",
        "Launch Vehicle Mark-3|4,22,efe9de|4,14,2b2b2d|F,5,10.7,f0f0f0|2,3.2,26,efe9de|Y|134,315,970|",
        "SSLV|2,19,f0f0f0|2,8,f0f0f0|F,2,6,f0f0f0||S|0,110,750|",
        "Vikram|1.7,12,f0f2f4|1.7,6,f0f0f0|F,1.7,4,f0f0f0||S|0,80,700|",
        "KSLV-2|3.5,22,f0f0f0|2.6,16,f0f0f0|F,2.6,9,f0f0f0||K|0,127,970|",
        "Spectrum|2,18,26292c|2,5,26292c|F,2,5,f0f0f0||K|0,155,550|",
        "Eris|2,16,f0f0f0|1.5,4,f0f0f0|F,1.5,5,f0f0f0||K|0,160,550|"};
    private static final String ANY = "|3,28,eeeeee|3,10,eeeeee|F,3.2,9,eeeeee||K|0,155,560|";

    static final class Part {
        final float wide, tall;
        final int color;
        Part(String s) { String[] f = s.split(","); int n = f.length; wide = Float.parseFloat(f[n - 3]); tall = Float.parseFloat(f[n - 2]); color = 0xff000000 | Integer.parseInt(f[n - 1], 16); }
    }

    final Part first, second, top, booster;  // booster: null without any.
    final int boosters;
    final char nose, fuel, above;  // above: the fuel of the stages above the first.
    final int apart, burnt, orbit;  // Boosters off, first stage off, in orbit.
    final boolean legs, caught, band, wings, cones, flame;
    final String kind;           // As in the table.
    final String pad, pieces;    // What stands beside it, and whose further pieces belong to it.
    final float[] moves;         // Numbers for the way the pad moves, or none for the usual way.

    String mission = "";         // What it carries, as the launch list calls it.
    private String load = "";
    private Object looked;       // The livery file that load is from.

    /** The cargo or crew ship it carries, from the name of the mission: any that the livery file draws with "load" or "up", such as Dragon for Dragon CRS-2 SpX-35. */
    String load() {
        if (looked != Craft.mark()) { looked = Craft.mark(); load = Craft.named(mission, "load", false); if (load.isEmpty()) load = Craft.named(mission, "up", false); }
        return load;
    }

    private Rocket(String line, String name, boolean ship) {
        String[] f = line.split("\\|", -1), p = (f.length > 8 ? f[8] : "").split("\\+", 2), m = p[0].split(":", 2);
        kind = f[0];
        pad = m[0];
        pieces = p.length > 1 ? p[1] : "";
        moves = numbers(m.length > 1 ? m[1] : "");
        first = new Part(f[1]);
        second = new Part(f[2]);
        boolean dragon = ship && f[0].equals("Falcon 9"), tower = ship && f[0].equals("Soyuz");
        top = dragon ? new Part("D,4,8.1,f4f4f4") : new Part(f[3]);
        nose = dragon ? DRAGON : tower ? TOWER : f[3].charAt(0);
        int n = 0;
        if (!f[4].isEmpty()) {
            String many = f[4].substring(0, f[4].indexOf(','));
            n = many.equals("#") ? digit(f[0], name) : Integer.parseInt(many);
            // Atlas V 551: the middle digit is the number of boosters.
            if (f[0].equals("Atlas V") && name.matches("Atlas V \\d\\d\\d.*")) n = name.charAt(9) - '0';
        }
        boosters = n;
        booster = n == 0 ? null : new Part(f[4]);
        fuel = f[5].charAt(0);
        above = f[5].length() > 1 ? f[5].charAt(1) : f[0].matches("(Atlas|Vulcan|New Glenn|Space Launch|Ariane|H3|Long March (3|5|8)|Launch Vehicle).*") || name.startsWith("Long March 7A") || name.startsWith("Delta") ? HYDROGEN : fuel;
        String[] t = f[6].split(",");
        apart = Integer.parseInt(t[0]); burnt = Integer.parseInt(t[1]); orbit = Integer.parseInt(t[2]);
        String rest = f[7];
        legs = rest.contains("L"); caught = rest.contains("C"); band = rest.contains("X"); wings = rest.contains("W"); cones = rest.contains("P"); flame = rest.contains("R");
    }

    private static int digit(String kind, String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(kind.equals("Vulcan") ? "VC(\\d)" : kind.equals("H3") ? "H3-\\d(\\d)" : "6(\\d)").matcher(name);
        return m.find() ? m.group(1).charAt(0) - '0' : kind.equals("H3") ? 0 : 2;
    }

    /** name: as the launch list has it. ship: a capsule is on top. */
    static Rocket of(String name, boolean ship) {
        String best = ANY;
        int most = 0;
        List<String> all = new ArrayList<>(newer.values());
        for (String l : ALL) if (!newer.containsKey(l.substring(0, l.indexOf('|')))) all.add(l);
        for (String l : all) {
            int n = l.indexOf('|');
            // Not Long March 1 for Long March 10, nor 3B for 3.
            if (n > most && name.startsWith(l.substring(0, n)) && !(name.length() > n && Character.isDigit(l.charAt(n - 1)) && Character.isDigit(name.charAt(n)) && !l.startsWith("Ariane"))) { best = l; most = n; }
        }
        return new Rocket(best, name, ship);
    }

    // ------------------------------------------------------------ from the livery file

    /** Something more to draw on a rocket or its pad. */
    static final class Piece {
        final String owner, path;    // owner: the kind of a rocket, or the name after the + of its pad.
        final char layer;            // b behind the rocket, f in front of it; 1 on its first stage, 2 on what is above, both moving with it.
        final int color;
        final float x, y;            // What it turns around.
        final float[][] moves;       // Each: degrees, meters to the right, meters down, from and until which second after liftoff.
        android.graphics.Path made;

        Piece(String line) {
            String[] f = line.split("\\|", -1);
            owner = f[0]; layer = f[1].charAt(0); color = 0xff000000 | Integer.parseInt(f[2], 16); path = f[3];
            float[] at = numbers(f[4]);
            x = at.length > 1 ? at[0] : 0; y = at.length > 1 ? at[1] : 0;
            String[] m = f.length < 6 || f[5].isEmpty() ? new String[0] : f[5].split(";");
            moves = new float[m.length][];
            for (int i = 0; i < m.length; i++) { moves[i] = numbers(m[i]); if (moves[i].length != 5 || !(moves[i][4] > moves[i][3])) throw new IllegalArgumentException(line); }
            if (owner.isEmpty() || "bf12".indexOf(layer) < 0 || !path.startsWith("M") || path.length() > 4000) throw new IllegalArgumentException(line);
        }
    }

    private static volatile Map<String, String> newer = new HashMap<>();
    static volatile List<Piece> more = new ArrayList<>();

    private static float[] numbers(String s) {
        if (s.isEmpty()) return new float[0];
        String[] f = s.split(",");
        float[] out = new float[f.length];
        for (int i = 0; i < f.length; i++) { out[i] = Float.parseFloat(f[i]); if (!(Math.abs(out[i]) < 10000)) throw new IllegalArgumentException(s); }
        return out;
    }

    private static boolean fits(Part p, float least) { return p.wide > 0.3f && p.wide < 20 && p.tall >= least && p.tall < 200; }

    /** Lines of a livery file: rockets after K, pieces after J. One that is no good is left out, and the app's own rocket stays. Returns how many were taken. */
    static int take(List<String> rockets, List<String> pieces) {
        Map<String, String> found = new HashMap<>();
        List<Piece> some = new ArrayList<>();
        for (String l : rockets) try {
            String name = l.substring(0, l.indexOf('|'));
            Rocket k = new Rocket(l, name, false);
            if (name.length() < 2 || !fits(k.first, 3) || !fits(k.second, 0) || !fits(k.top, 1) || k.booster != null && !fits(k.booster, 3) || k.boosters > 9 || k.burnt < 20 || k.orbit <= k.burnt || k.orbit > 2400 || k.apart > k.burnt || k.apart < 0
                    || !k.steady() || "FDBOSTN".indexOf(k.nose) < 0 || "KMHSY".indexOf(k.fuel) < 0 || "KMHSY".indexOf(k.above) < 0) throw new IllegalArgumentException("odd");
            found.put(name, l);
        } catch (RuntimeException e) { android.util.Log.w("FlightFrame", "rocket left out: " + l); }
        for (String l : pieces) try { if (some.size() < 200) some.add(new Piece(l)); } catch (RuntimeException e) { android.util.Log.w("FlightFrame", "piece left out: " + l); }
        newer = found;
        more = some;
        return found.size() + some.size();
    }

    /** No move of its pad takes no time at all. */
    private boolean steady() {
        for (int i : pad.equals("strongback") ? new int[] {2, 4} : new int[] {1}) if (i < moves.length && !(moves[i] > 0)) return false;
        return true;
    }

    boolean known() { return this.first.color != 0xffeeeeee; }

    /** From the ground to the tip. */
    float tall() { return first.tall + second.tall + top.tall; }
}
