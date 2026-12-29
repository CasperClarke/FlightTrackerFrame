package com.flightframe;

/** Tries out how airport weather is put into words. */
public final class ReportChecks {
    private static int bad;
    private static void is(String what, Object got, Object want) { if (!String.valueOf(want).equals(String.valueOf(got))) { bad++; System.out.println("WRONG " + what + ": " + got + ", not " + want); } }

    public static void main(String[] args) throws Exception {
        String[][] words = {{"", ""}, {"-RA BR", "Light rain, mist"}, {"-SHRA", "Light rain showers"}, {"+TSRA", "Thunderstorm with heavy rain"}, {"TS VCSH", "Thunderstorm, showers nearby"}, {"FZFG", "Freezing fog"}, {"BCFG BR", "Patchy fog, mist"},
                {"-RASN", "Light rain and snow"}, {"DRSN", "Drifting snow"}, {"-SN BLSN BR", "Light snow, blowing snow"}, {"VCTS", "Thunderstorm nearby"}, {"UP", "Rain or snow"}, {"XX", ""}, {"HZ", "Haze"}, {"-SHSN", "Light snow showers"}};
        for (String[] w : words) is(w[0], Report.words(w[0]), w[1]);
        Report r = Report.government("[{\"icaoId\":\"KFCI\",\"obsTime\":1798578900,\"temp\":11,\"wdir\":320,\"wspd\":10,\"wgst\":19,\"visib\":\"10+\",\"clouds\":[{\"cover\":\"SCT\",\"base\":900},{\"cover\":\"BKN\",\"base\":1200},{\"cover\":\"OVC\",\"base\":4300}]}]");
        is("first", r.first(true), "52\u00b0F \u00b7 Mostly cloudy");
        is("second", r.second(true), "Wind NW 12 mph, gusts 22 \u00b7 Mostly cloudy at 1,200 ft");
        is("metric", r.first(false) + "|" + r.second(false), "11\u00b0C \u00b7 Mostly cloudy|Wind NW 19 km/h, gusts 35 \u00b7 Mostly cloudy at 1,200 ft");
        is("time", r.at, 1798578900000L);
        is("old", r.old(r.at + 4 * 3600000L) + " " + r.old(r.at + 3600000), "true false");
        r = Report.freeFlight("{\"available\":true,\"observation\":{\"observed\":\"2026-12-29T21:00:00.000Z\",\"windDir\":\"VRB\",\"windKt\":3,\"gustKt\":null,\"visibilityMi\":0.25,\"weather\":\"FZFG\",\"clouds\":[{\"cover\":\"OVX\",\"baseFt\":200}],\"tempC\":-1}}");
        is("fog", r.first(true) + "|" + r.second(true), "30\u00b0F \u00b7 Freezing fog, visibility 0.3 mi|Wind 3 mph \u00b7 Sky hidden at 200 ft");
        is("none", Report.freeFlight("{\"available\":false,\"observation\":null}") + " " + Report.government("[]"), "null null");
        r = Report.government("[{\"obsTime\":1,\"temp\":null,\"wdir\":0,\"wspd\":0,\"visib\":\"10+\",\"clouds\":[{\"cover\":\"CLR\",\"base\":null}]}]");
        is("clear", r.first(true) + "|" + r.second(true), "Clear|No wind");
        Airports.Airport a = new Airports.Airport();
        a.code = "FCI"; a.lat = 37; a.lon = -77; is("small American field", Reports.station(a), "KFCI");
        a.lat = 52; a.lon = 5; is("small field abroad", Reports.station(a), null);
        a.code = "NY12"; is("private strip", Reports.station(a), null);
        System.out.println(bad == 0 ? "all right" : bad + " wrong");
        if (bad > 0) System.exit(1);
    }
}
