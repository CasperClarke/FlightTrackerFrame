package com.flightframe;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Turns a tail or flight number as it is said, "November five six five Alpha Bravo", into how it is written. */
final class Spoken {
    private static final Map<String, String> LETTERS = new HashMap<>(), DIGITS = new HashMap<>();
    static {
        for (String w : ("alpha alfa bravo charlie delta echo foxtrot golf hotel india juliet juliett kilo lima mike november oscar papa quebec romeo sierra "
                + "tango uniform victor whiskey whisky xray yankee zulu").split(" ")) LETTERS.put(w, w.substring(0, 1).toUpperCase(Locale.US));
        String[] digits = {"zero oh", "one won", "two", "three tree", "four fower", "five fife", "six", "seven", "eight ait", "nine niner"};
        for (int i = 0; i < digits.length; i++) for (String w : digits[i].split(" ")) DIGITS.put(w, String.valueOf(i));
        String[] tens = {"twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
        for (int i = 0; i < tens.length; i++) DIGITS.put(tens[i], (i + 2) + "0");
        String[] teens = {"ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
        for (int i = 0; i < teens.length; i++) DIGITS.put(teens[i], String.valueOf(10 + i));
    }

    /** What to look up. Anything that isn't spelled out stays as it is. */
    static String written(String said) {
        String s = said.trim().replaceAll("\\s+", " ");
        List<String> words = Arrays.asList(s.toLowerCase(Locale.US).replaceAll("x[- ]ray", "xray").replaceAll("[-.,]", " ").trim().split("\\s+"));
        boolean all = true, digits = false;
        int names = 0;
        for (String w : words) {
            boolean name = LETTERS.containsKey(w);
            if (name) names++;
            digits |= DIGITS.containsKey(w) || w.matches("[0-9]+");
            all &= name || DIGITS.containsKey(w) || w.matches("[a-z]|[0-9]{1,5}[a-z]{0,2}");
        }
        // "Delta 4 5 6" is the airline: one letter's name at the front is only a letter when it is November.
        if (all && words.size() > 1 && (words.get(0).equals("november") || names != 1 || !LETTERS.containsKey(words.get(0)))) return join(words, true).replaceFirst("^([CDFGI])([A-Z]{4})$", "$1-$2");  // Canadian, German and other tails are looked up with their dash.
        // An airline's name, then the number: "United one twenty three".
        int from = words.size();
        while (from > 1 && (DIGITS.containsKey(words.get(from - 1)) || words.get(from - 1).matches("[0-9]+"))) from--;
        if (!digits || from == words.size()) return s;
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < from; i++) name.append(words.get(i)).append(' ');
        return name.toString().toUpperCase(Locale.US) + join(words.subList(from, words.size()), false);
    }

    private static String join(List<String> words, boolean letters) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i), d = DIGITS.get(w), next = i + 1 < words.size() ? DIGITS.get(words.get(i + 1)) : null;
            if (next == null && i + 1 < words.size() && words.get(i + 1).matches("[1-9]")) next = words.get(i + 1);
            // Twenty three is 23, and twenty on its own 20.
            if (d != null && d.length() == 2 && d.charAt(0) > '1' && d.charAt(1) == '0' && next != null && next.length() == 1 && !next.equals("0")) b.append(d.charAt(0));
            else b.append(d != null ? d : letters && LETTERS.containsKey(w) ? LETTERS.get(w) : w.toUpperCase(Locale.US));
        }
        return b.toString();
    }

    private Spoken() {}
}
