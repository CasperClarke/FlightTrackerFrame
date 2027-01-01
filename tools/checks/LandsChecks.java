package com.flightframe;

import java.io.FileInputStream;

/** The land behind an aircraft on its card: what the map of it says about well-known places. Run in the repository's folder. */
public class LandsChecks {
    public static void main(String[] args) throws Exception {
        Lands l = new Lands(new FileInputStream("assets/lands.bin"));
        Object[][] places = {{"the Atlantic", 40, -40, "w"}, {"Lake Superior", 47.7, -88, "w"}, {"Chicago", 41.9, -87.8, "u"}, {"Nebraska", 41.2, -99.5, "p"}, {"the Rockies", 39.6, -105.8, "m"}, {"the Alps", 46.5, 8.4, "m"},
            {"Nevada", 38.6, -116.1, "dm"}, {"the Sahara", 24, 10, "d"}, {"the Amazon", -5, -62, "f"}, {"Georgia's woods", 32.5, -83, "f"}, {"Outer Banks", 35.6, -75.6, "cw"}, {"Greenland", 72, -40, "i"}, {"the South Pole", -90, 0, "i"}, {"the North Pole", 90, 180, "w"},
            {"Australia's middle", -25, 133, "d"}, {"Paris", 48.85, 2.35, "u"}, {"across the date line", 0, 180.1, "w"}};
        int bad = 0;
        for (Object[] p : places) {
            char got = l.at(((Number) p[1]).doubleValue(), ((Number) p[2]).doubleValue());
            boolean ok = ((String) p[3]).indexOf(got) >= 0;
            if (!ok) bad++;
            System.out.println((ok ? "ok    " : "WRONG ") + p[0] + (ok ? "" : ": " + got + ", not " + p[3]));
        }
        for (double lat = -90; lat <= 90; lat += 0.25) for (double lon = -180; lon <= 180; lon += 0.25) l.at(lat, lon);  // Every row ends where it should.
        System.out.println(bad == 0 ? "All right." : bad + " wrong.");
        if (bad > 0) System.exit(1);
    }
}
