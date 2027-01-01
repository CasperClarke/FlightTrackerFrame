package com.flightframe;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.List;

/**
 * Who runs a city's own trains, and how they are asked where these are: free, without a key, and allowed by their terms (README.md). Subway shows
 * them, City keeps them. Another city is one more row in ALL, a file with its lines (tools/make_city.py), and its cars (docs/drawings/metros.md).
 * All asking is done on a worker, one question at a time.
 */
abstract class Transit {
    static final int MOST = 4 * 1024 * 1024;

    final String name, file, credit;
    final String tag;                 // Before the ids of its lines in the livery file, where lines of several cities would begin alike.
    final long card;                  // So often the times on an open card are asked for, in ms.
    final double lat, lon, high, wide;  // Roughly where it is, in degrees from its middle: for before its file was read.

    Transit(String name, String file, String tag, String credit, long card, double lat, double lon, double high, double wide) {
        this.name = name; this.file = file; this.tag = tag; this.credit = credit; this.card = card; this.lat = lat; this.lon = lon; this.high = high; this.wide = wide;
    }

    volatile boolean there = true;    // Whether the frame has its lines, and may ask for its trains. Of Pittsburgh only after somebody agreed: Permit.

    /** Its lines and stations. Worker. */
    java.io.InputStream open(android.content.Context c) throws IOException { return this == PITTSBURGH ? new java.io.FileInputStream(new java.io.File(c.getFilesDir(), file)) : c.getAssets().open(file); }

    /** All trains. */
    abstract List<City.Car> cars(City c) throws IOException;
    /** The stations ahead of one train, and when it comes there. */
    abstract List<City.Due> ahead(City c, String trip) throws IOException;
    /** The next trains that leave a station. */
    abstract List<City.Due> leaving(City c, City.Stop s) throws IOException;
    /** Whether it knows the times of all trains already, and need not ask for those of another one. */
    boolean holds() { return false; }
    /** The map went elsewhere. */
    void forget() { }

    /** Its license doesn't let us pass its data on, so its lines don't come with the app. */
    static final Transit PITTSBURGH = new Gtfs("Pittsburgh", "pittsburgh.txt", "pit:", ", Pittsburgh Regional Transit", Subway.MINUTE, 40.35, -80.03, 0.17, 0.2,
        "https://truetime.rideprt.org/gtfsrt-train/vehicles", "https://truetime.rideprt.org/gtfsrt-train/trips", true);
    static { PITTSBURGH.there = false; }

    static final Transit[] ALL = {
        new Mbta(),
        // Only these files have the times of all buses too. They aren't packed, so an open card costs 350 KB each time.
        new Gtfs("Denver", "denver.txt", "den:", ", RTD Denver", 2 * Subway.MINUTE, 39.72, -104.93, 0.36, 0.42,
            "https://open-data.rtd-denver.com/files/gtfs-rt/rtd/VehiclePosition.pb", "https://open-data.rtd-denver.com/files/gtfs-rt/rtd/TripUpdate.pb", false),
        PITTSBURGH,
    };

    /** What a station is called where it is followed or watched: M@den:33727. */
    static String id(Transit t, String code) { return "M@" + t.tag + code; }
    /** Whose station that is. */
    static Transit of(String id) { for (Transit t : ALL) if (!t.tag.isEmpty() && id.startsWith("M@" + t.tag)) return t; return ALL[0]; }

    /** The one on this part of the map, in the units of Geo, or null. They are far enough apart that there is never a second one. */
    static Transit at(double x, double y, double halfWide, double halfHigh) {
        for (Transit t : ALL) if (t.there && x + halfWide > Geo.x(t.lon - t.wide) && x - halfWide < Geo.x(t.lon + t.wide) && y + halfHigh > Geo.y(t.lat + t.high) && y - halfHigh < Geo.y(t.lat - t.high)) return t;
        return null;
    }

    /**
     * Boston. The MBTA answers without a key, 20 questions a minute for everybody behind one internet connection. So all trains come in one answer,
     * 11 KB, and the one on the card adds one a minute.
     */
    private static final class Mbta extends Transit {
        private static final String SITE = "https://api-v3.mbta.com/";
        private static final String EVERY = SITE + "vehicles?filter%5Broute_type%5D=0,1,2&include=trip&fields%5Bvehicle%5D=latitude,longitude,bearing,speed,current_status,updated_at,direction_id,carriages&fields%5Btrip%5D=headsign,name";
        private static final String ONE = SITE + "predictions?fields%5Bprediction%5D=arrival_time,departure_time&filter%5Btrip%5D=";
        private static final String HERE = SITE + "predictions?fields%5Bprediction%5D=arrival_time,departure_time&fields%5Btrip%5D=headsign,name&include=trip&sort=departure_time&page%5Blimit%5D=60&filter%5Broute_type%5D=0,1,2&filter%5Bstop%5D=";

        Mbta() { super("Boston", "boston.txt", "", ", MassDOT/MBTA", Subway.MINUTE, 42.2, -71.2, 0.7, 0.7); }
        List<City.Car> cars(City c) throws IOException { return Net.read(EVERY, MOST, c::cars); }
        List<City.Due> ahead(City c, String trip) throws IOException { return Net.read(ONE + URLEncoder.encode(trip, "UTF-8"), MOST, c::dues); }
        List<City.Due> leaving(City c, City.Stop s) throws IOException { return Net.read(HERE + URLEncoder.encode(s.code, "UTF-8"), MOST, c::leaving); }
    }
}
