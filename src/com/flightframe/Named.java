package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Cruise ships, ports, spacecraft and launches by name, for the search: by the beginning of any word, in the usual spellings, and with a small mistake
 * when nothing else fits. Only what the frame already has, nothing is asked for. Main thread, like the lists it reads.
 */
final class Named {
    /** A spacecraft, a launch, the list of launches, a train or its station. */
    static final class Thing {
        static final String LIST = "list";
        final String id, name, about;  // id: as the map follows it, or LIST.
        final String[] names;          // Others that it goes by.
        final String words;            // What else it may be asked for with: its maker, or "Spacecraft".
        Thing(String id, String name, String about, String words, String... names) { this.id = id; this.name = name; this.about = about; this.words = words; this.names = names; }
        boolean orbits() { return id.startsWith("S"); }
        boolean rails() { return Railway.mine(id); }
    }

    static final class Hit {
        final Ship ship;       // One of the three.
        final Ship.Port port;
        final Thing thing;
        final String also;     // The other name by which a port was found, or "".
        final int rank;
        Hit(Of o, String also, int rank) { ship = o.ship; port = o.port; thing = o.thing; this.also = also; this.rank = rank; }
        String id() { return ship != null ? ship.id() : port != null ? port.id : thing.id; }
        String name() { return ship != null ? ship.name : port != null ? port.name : thing.name; }
    }

    static final int WHOLE = 0, SHORT = 1, BEGINS = 2, OTHER = 3, INSIDE = 4, WORDS = 5, MISTAKE = 6;

    /** One way to write a name: without spaces, and where in it words begin. */
    private static final class Way {
        final String all, shown;
        final int[] starts;
        final int kind;        // 0 the name, 1 the short one, 2 another one.
        Way(String[] words, String shown, int kind) {
            this.shown = shown; this.kind = kind;
            starts = new int[words.length];
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < words.length; i++) { starts[i] = b.length(); b.append(words[i]); }
            all = b.toString();
        }
    }

    private static final class Of {
        Ship ship;
        Ship.Port port;
        Thing thing;
        final List<Way> ways = new ArrayList<>();
        String line = "";      // "|ROYAL|CARIBBEAN".

        void add(String name, String shown, int kind) {
            for (String s : spellings(name)) {
                boolean had = s.isEmpty();
                String all = s.replace(" ", "");
                for (Way w : ways) had |= w.all.equals(all);
                if (!had) ways.add(new Way(s.split(" "), shown, kind));
            }
        }
    }

    private static List<Of> index = Collections.emptyList(), space = Collections.emptyList();
    private static int version = -1;

    /** Capital letters, digits and single spaces; accents are left out. */
    static String plain(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) > 126) { s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD); break; }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = Character.toUpperCase(s.charAt(i));
            if (c >= 'A' && c <= 'Z' || c >= '0' && c <= '9') b.append(c);
            else if (c < 127 && c != '\'' && c != '.' && b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');  // "St." and "King's" are one word.
            else if (c == '.' && b.length() > 0 && i + 1 < s.length() && s.charAt(i + 1) != ' ') b.append(' ');
        }
        return b.toString().trim();
    }

    /** As it is written, and with St, Sint, Ft and Mt in full. */
    private static List<String> spellings(String s) {
        List<String> out = new ArrayList<>();
        String p = plain(s), full = (" " + p + " ").replace(" ST ", " SAINT ").replace(" SINT ", " SAINT ").replace(" FT ", " FORT ").replace(" MT ", " MOUNT ").trim();
        out.add(p);
        if (!full.equals(p)) out.add(full);
        return out;
    }

    /** Made anew only when another livery file came or a ship was added. */
    private static List<Of> index() {
        if (version == Ship.version) return index;
        List<Of> all = new ArrayList<>(space);
        for (Ship s : Ship.all) {
            Of o = new Of();
            o.ship = s;
            o.add(s.name, "", 0);
            String name = plain(s.name), line = plain(s.line), first = line.split(" ")[0], brief = name.replaceFirst(" OF THE SEAS$", "");
            if (!first.isEmpty() && brief.startsWith(first + " ")) brief = brief.substring(first.length() + 1);
            o.add(brief, "", 1);
            o.line = "|" + line.replace(' ', '|');
            all.add(o);
        }
        for (Ship.Port p : Ship.ports) {
            Of o = new Of();
            o.port = p;
            o.add(p.name, "", 0);
            for (String s : p.also) if (!code(s, p.code)) o.add(s, title(s), 2);
            all.add(o);
        }
        index = all;
        version = Ship.version;
        return all;
    }

    static void forget() { index = space = Collections.emptyList(); version = -1; }

    /** What there is in space just now. Kept until the search is closed. */
    static void space(List<Thing> things) {
        forget();
        space = new ArrayList<>();
        for (Thing t : things) {
            Of o = new Of();
            o.thing = t;
            o.add(t.name, "", 0);
            for (String s : t.names) o.add(s, "", 2);
            o.line = "|" + plain(t.words).replace(' ', '|');
            space.add(o);
        }
    }

    /** What crews send for a port, like BSCCI, and nobody would type or want to read. */
    private static boolean code(String s, String port) { return s.length() == 5 && s.indexOf(' ') < 0 && s.startsWith(port.substring(0, 2)); }

    /** "CHARLOTTE AMALIE" as it is written. Three letters stay large. */
    static String title(String s) {
        if (s.length() <= 3) return s;
        StringBuilder b = new StringBuilder();
        for (String w : s.toLowerCase(Locale.US).split(" ")) b.append(b.length() == 0 ? "" : " ").append(w.matches("de|la|of|a") && b.length() > 0 ? w : w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1));
        return b.toString();
    }

    /** The best first; ships, ports and spacecraft that fit equally well take turns. mistakes: whether one may be in what was typed. */
    static List<Hit> find(String typed, boolean mistakes) {
        List<Hit> out = new ArrayList<>();
        List<String> asked = new ArrayList<>();
        String[] words = plain(typed).split(" ");
        for (String s : spellings(typed)) asked.add(s.replace(" ", ""));
        if (asked.get(0).length() < 2) return out;
        List<List<Hit>> ranks = new ArrayList<>();
        for (int i = 0; i <= MISTAKE; i++) ranks.add(new ArrayList<Hit>());
        for (Of o : index()) { Hit h = fits(o, asked, words); if (h != null) ranks.get(h.rank).add(h); }
        for (List<Hit> r : ranks) turns(r, out);
        if (!out.isEmpty() || !mistakes) return out;
        String q = asked.get(asked.size() - 1);
        int allowed = q.length() < 5 ? 0 : q.length() < 9 ? 1 : 2;
        for (int k = 1; k <= allowed && out.isEmpty(); k++) {
            List<Hit> near = new ArrayList<>();
            for (Of o : index()) for (Way w : o.ways) if (near(q, w, k)) { near.add(new Hit(o, w.shown, MISTAKE)); break; }
            turns(near, out);
        }
        return out;
    }

    private static void turns(List<Hit> of, List<Hit> out) {
        List<Hit> ships = new ArrayList<>(), ports = new ArrayList<>(), things = new ArrayList<>();
        for (Hit h : of) (h.ship != null ? ships : h.port != null ? ports : things).add(h);
        for (int i = 0; i < Math.max(things.size(), Math.max(ships.size(), ports.size())); i++) {
            if (i < ports.size()) out.add(ports.get(i));
            if (i < ships.size()) out.add(ships.get(i));
            if (i < things.size()) out.add(things.get(i));
        }
    }

    private static Hit fits(Of o, List<String> asked, String[] words) {
        int best = MISTAKE;
        String also = "";
        for (Way w : o.ways) for (String q : asked) {
            int r = MISTAKE;
            if (w.all.equals(q)) r = w.kind == 1 ? SHORT : WHOLE;
            else if (w.all.startsWith(q)) r = w.kind == 0 ? BEGINS : OTHER;
            else for (int i = 1; i < w.starts.length; i++) if (w.all.startsWith(q, w.starts[i])) { r = INSIDE; break; }
            if (r < best) { best = r; also = w.shown; }
        }
        if (best < MISTAKE) return new Hit(o, also, best);
        if (o.port != null) return null;
        for (String q : words) if (!begins(o, q)) return null;  // "royal icon".
        return new Hit(o, "", WORDS);
    }

    private static boolean begins(Of o, String q) {
        if (o.line.contains("|" + q)) return true;
        for (Way w : o.ways) for (int s : w.starts) if (w.all.startsWith(q, s)) return true;
        return false;
    }

    /** Whether this differs in no more than so many letters from how the name, or its part from some word on, begins. */
    private static boolean near(String q, Way w, int most) {
        for (int s : w.starts) if (w.all.length() - s + most >= q.length() && far(q, w.all.substring(s, Math.min(w.all.length(), s + q.length() + most)), most) <= most) return true;
        return false;
    }

    /** Letters to change, add, leave out or swap until q is the beginning of t; more than most is only "too many". */
    private static int far(String q, String t, int most) {
        int n = t.length();
        int[] before = null, last = new int[n + 1], row = new int[n + 1];
        for (int j = 0; j <= n; j++) last[j] = j;
        for (int i = 1; i <= q.length(); i++) {
            int least = row[0] = i;
            for (int j = 1; j <= n; j++) {
                char a = q.charAt(i - 1), b = t.charAt(j - 1);
                int d = Math.min(Math.min(last[j], row[j - 1]) + 1, last[j - 1] + (a == b ? 0 : 1));
                if (before != null && j > 1 && a == t.charAt(j - 2) && q.charAt(i - 2) == b) d = Math.min(d, before[j - 2] + 1);
                row[j] = d;
                least = Math.min(least, d);
            }
            if (least > most) return least;
            int[] free = before == null ? new int[n + 1] : before;
            before = last; last = row; row = free;
        }
        int least = q.length();
        for (int d : last) least = Math.min(least, d);
        return least;
    }

    /** The one that is certainly meant when nothing more is typed, or null. exact: only by its whole name, or the short one if no other has it. */
    static Hit meant(List<Hit> hits, boolean exact) {
        if (hits.isEmpty()) return null;
        Hit h = hits.get(0);
        boolean alone = hits.size() == 1 || hits.get(1).rank > h.rank;
        return h.rank <= SHORT ? alone ? h : null : !exact && hits.size() == 1 && h.rank < MISTAKE ? h : null;
    }
}
