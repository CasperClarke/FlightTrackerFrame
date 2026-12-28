package com.flightframe;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Picks the flights that call at certain airports out of the full route list: 630,000 lines of Callsign,...,KORD-KDFW. */
final class Routes {
    private static final Charset ASCII = Charset.forName("US-ASCII");

    /** For each airport code, its flight numbers with all the airports they call at. */
    static List<Map<String, String[]>> naming(InputStream in, List<String> codes) throws IOException {
        List<Map<String, String[]>> out = new ArrayList<>();
        byte[][] want = new byte[codes.size()][];
        for (int i = 0; i < want.length; i++) { want[i] = codes.get(i).getBytes(ASCII); out.add(new HashMap<String, String[]>()); }
        byte[] part = new byte[65536], line = new byte[400];
        int n = 0, comma = -1, first = -1;
        for (int got; (got = in.read(part)) > 0; ) {
            for (int k = 0; k < got; k++) {
                byte b = part[k];
                if (b == '\r') continue;
                if (b != '\n') {
                    if (n == line.length) continue;
                    if (b == ',') { comma = n; if (first < 0) first = n; }
                    line[n++] = b;
                    continue;
                }
                for (int i = 0; i < want.length && first > 0; i++) {
                    if (names(line, comma + 1, n, want[i])) out.get(i).put(new String(line, 0, first, ASCII), new String(line, comma + 1, n - comma - 1, ASCII).split("-"));
                }
                n = 0;
                comma = first = -1;
            }
        }
        return out;
    }

    private static boolean names(byte[] line, int from, int to, byte[] code) {
        for (int at = from; at + code.length <= to; at++) {
            if (at > from && line[at - 1] != '-') continue;
            int same = 0;
            while (same < code.length && line[at + same] == code[same]) same++;
            if (same == code.length && (at + same == to || line[at + same] == '-')) return true;
        }
        return false;
    }

    private Routes() {}
}
