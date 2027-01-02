package com.flightframe;
import java.util.*; import android.os.*; import org.junit.*;
/** What the tests of the world tour share. No tests in here: a class would run those of the one it extends once more. */
abstract class TourBase extends Base {
  String msg() throws Exception { return String.valueOf(f("messageTitle")); }
  String det() throws Exception { return String.valueOf(f("messageDetail")); }
  String on() { return tr.followed == null ? tr.guest.isEmpty() ? "home" : tr.guest : tr.followed.reg; }
  static Plane at(String hex, String reg, String call, String type, String desc, double lat, double lon, int alt) throws Exception { return plane(hex, reg, call, type, desc, lat, lon, alt, 400, 90); }
  void begin(boolean on) throws Exception { start(0); tr.planes.clear(); for (Tracker.Watch w : tr.watches) w.plane = null; if (tr.followed != null) tr.stopFollowing(false); set(map, MapView.class, "messageTitle", null); tr.tour.random = new Random(5); prefs().tour = on; prefs().autoFollow = true; set(tr, Tracker.class, "toured", on); idle(500000); tr.tour.tails(tr.livery.book(), tr.rare); wait_(1500); }
  /** What the services would answer. */
  void world(Plane... all) throws Exception { long n = SystemClock.elapsedRealtime(); for (Plane p : all) p.fixAt = n; tr.tour.found(null, Arrays.asList(all), tr.livery, tr.rare, n); }
  Plane lcf() throws Exception { return at("a00001", "N747BC", "GTI4361", "BLCF", "BOEING 747-400LCF Dreamlifter", 34.8, 137, 30000); }
  Plane big() throws Exception { return at("896101", "A6-EDA", "UAE1", "A388", "AIRBUS A-380-800", 25, 55, 30000); }
  Plane cat() throws Exception { return at("a00003", "N236FR", "FFT12", "A20N", "AIRBUS A-320neo", 40, -105, 30000); }
  Plane mine(int alt) throws Exception { return plane("a05ed9", "N123AB", "N123AB", "G280", "GULFSTREAM G280", 37.6, -122.3, alt, alt == 0 ? 0 : 300, 60); }
  void pass(int seconds) throws Exception { for (int i = 0; i < seconds / 10; i++) { idle(10000); List<Plane> l = new ArrayList<>(); if (tr.followed != null && !gone) { tr.followed.fixAt = SystemClock.elapsedRealtime(); l.add(tr.followed); } tr.onNearby(l); if (feeding) world(lcf(), big(), cat(), at("a00005", "82-8000", "AF1", "B742", "", 38, -80, 30000), at("a00006", "N76", "N76", "V22", "", 32, -117, 6000), at("a00007", "B-919A", "CES1", "C919", "", 31, 121, 20000), at("a00008", "N1", "N1", "A20N", "", 31, -90, 20000)); frame(); } wait_(1300); }
  /** Ships are on, and the first 25 seconds after a start are over, in which they aren't on the map. The app looks once in each real second. */
  void sea() throws Exception { prefs().ships = true; Object h = get(map, MapView.class, "harbor"); set(get(h, Harbor.class, "source"), Ships.class, "startedAt", SystemClock.elapsedRealtime() - Ships.FIRST); for (int i = 0; i < 40 && !tr.sailing; i++) wait_(100); is("ships are on the map", tr.sailing, true); }
  boolean gone, feeding;
  void end(String n) { System.out.println(n + ": " + (bad == 0 ? "all right" : bad + " wrong")); Assert.assertEquals(0, bad); }
  /** To a new stop, with nothing left of the last one. */
  Plane stop() throws Exception { tr.guest = ""; if (tr.followed != null) tr.stopFollowing(false); prefs().trips.clear(); prefs().tails.retainAll(Arrays.asList("N123AB", "N54321")); tr.tailsChanged(); set(tr, Tracker.class, "tourFrom", 0L); set(tr, Tracker.class, "touchedAt", -9999999L); pass(20); is("on tour", tr.touring && tr.followed != null, true); return tr.followed; }
  void keeps(String how, String who) throws Exception { is(how, on() + tr.touring + tr.feed.touring, who + "falsefalse"); pass(1300); is(how + ": there after 21 minutes", on(), who); }
  static int asks; 
  static String one(String hex, String reg, String type, double lat, double lon) { return "{\"hex\":\"" + hex + "\",\"r\":\"" + reg + "\",\"flight\":\"X\",\"t\":\"" + type + "\",\"lat\":" + lat + ",\"lon\":" + lon + ",\"alt_baro\":30000,\"gs\":400,\"track\":90,\"baro_rate\":0,\"seen_pos\":1}"; }
  void fresh() throws Exception { ((Map) get(tr.tour, Tour.class, "been")).clear(); }
  // ---- The button on the map, at the top next to the search.
  void globe() throws Exception { map.message("", "", false); touch(1094, 50); wait_(400); }
  /** Time goes by with those on the list in "now" also reported. */
  void with(int seconds) throws Exception { for (int i = 0; i < seconds / 10; i++) { idle(10000); List<Plane> l = new ArrayList<>(now); boolean had = tr.followed == null; for (Plane p : l) had |= tr.followed != null && p.hex.equals(tr.followed.hex); if (!had) l.add(tr.followed); for (Plane p : l) p.fixAt = SystemClock.elapsedRealtime(); tr.onNearby(l); world(lcf(), big(), cat(), at("a00005", "82-8000", "AF1", "B742", "", 38, -80, 30000), at("a00006", "N76", "N76", "V22", "", 32, -117, 6000), at("a00007", "B-919A", "CES1", "C919", "", 31, 121, 20000)); frame(); } wait_(1300); }
  boolean list() { return on().equals("N123AB") || on().equals("N54321") || on().equals("home"); }
  void on(boolean button) throws Exception { if (button) { fresh(); globe(); } else prefs().tour = true; with(20); is("on tour", tr.touring + " " + list(), "true false"); }
  void call(String n, Class<?>[] k, Object... v) throws Exception { java.lang.reflect.Method m = MapView.class.getDeclaredMethod(n, k); m.setAccessible(true); m.invoke(map, v); }
  /** Every request the tour makes is written down and answered: "all" for a look around, "few" for some that are known, "one" for the next one. */
  final List<String> said = new ArrayList<>(); final Set<String> down = new HashSet<>(); boolean mute;
  void services() throws Exception {
    java.net.URL.setURLStreamHandlerFactory(p -> !p.startsWith("http") ? null : new java.net.URLStreamHandler() { protected java.net.URLConnection openConnection(java.net.URL u) { return new java.net.HttpURLConnection(u) { public void connect() {} public void disconnect() {} public boolean usingProxy() { return false; }
      String kind() { String q = u.getPath(); return q.contains("/type/") ? "list" : q.contains("/registration/") && q.length() > 200 ? "all" : q.contains("/traces/") ? "path" : q.contains("/hex/") && u.getHost().contains("adsb.fi") ? q.contains(",") ? "few" : "one" : ""; }
      public int getResponseCode() throws java.io.IOException { String k = kind(); if (!k.isEmpty()) synchronized (said) { said.add(k + (k.equals("one") ? u.getPath().substring(u.getPath().lastIndexOf('/')) : "")); } if (mute && !k.isEmpty()) throw new java.io.IOException("reset"); return !k.isEmpty() && !k.equals("path") ? 200 : 404; }
      public java.io.InputStream getInputStream() { StringBuilder b = new StringBuilder("{\"ac\":["); String[] t = {"A388", "B748", "C17", "C919", "V22", "MD11", "AN12", "IL76"}; for (int i = 0; i < 40; i++) { String x = String.format("8961%02x", i); boolean in; synchronized (said) { in = !down.contains(x) && (!u.getPath().contains("/hex/") || u.getPath().contains(x)); } if (in) b.append(b.length() > 7 ? "," : "").append("{\"hex\":\"" + x + "\",\"r\":\"X-" + i + "\",\"flight\":\"X" + i + "\",\"t\":\"" + t[i % 8] + "\",\"lat\":" + (i - 20) + ",\"lon\":" + (8 * i - 150) + ",\"alt_baro\":30000,\"gs\":400,\"track\":90,\"baro_rate\":0,\"seen_pos\":1}"); } return new java.io.ByteArrayInputStream(b.append("]}").toString().getBytes()); } }; } });
    begin(false); for (String x : new String[] {"sweeps", "paths"}) set(tr.feed, Feed.class, x, java.util.concurrent.Executors.newSingleThreadExecutor()); }
  Object t(String n) throws Exception { java.lang.reflect.Field q = Tracker.class.getDeclaredField(n); q.setAccessible(true); return q.get(tr); }
  Tour.Stop next() throws Exception { return (Tour.Stop) t("next"); }
  /** The followed one keeps being heard. */
  void go(double seconds) throws Exception { for (int i = 0; i < seconds * 2; i++) { idle(500); if (tr.followed != null) { tr.followed.fixAt = SystemClock.elapsedRealtime(); if (i % 10 == 0) tr.onNearby(Arrays.asList(tr.followed)); } if (i % 4 == 0) frame(); Thread.sleep(2); } Thread.sleep(80); idle(50); }
  void arrive() throws Exception { fresh(); globe(); for (int i = 0; i < 60 && !tr.touring; i++) { Thread.sleep(30); go(1); } is("on tour", tr.touring, true); synchronized (said) { said.clear(); } }
  String asked() { synchronized (said) { String s = said.toString(); said.clear(); return s; } }
  void press() throws Exception { map.message("", "", false); wait_(300); touch(1016, 50); for (int i = 0; i < 20; i++) { Thread.sleep(20); idle(50); } }
  Object m(String n) throws Exception { java.lang.reflect.Field q = MapView.class.getDeclaredField(n); q.setAccessible(true); return q.get(map); }
  Plane jumbo(int alt, int climb) throws Exception { Plane p = at("71be01", "HL7601", "KAL82", "B748", "BOEING 747-8", 40.9, -73.9, alt); p.climbFpm = climb; p.fixAt = SystemClock.elapsedRealtime(); if (alt == 0) p.speedKt = 5; return p; }
  /** One that rolls after it has stood for long: the map goes there, sees it off, or goes on after 10 minutes. */
  void rolls(boolean off) throws Exception { begin(true); long t = SystemClock.elapsedRealtime(); Plane p = null; while (on().equals("home") && SystemClock.elapsedRealtime() - t < 70 * 60000) { boolean go = SystemClock.elapsedRealtime() - t > 46 * 60000; p = jumbo(0, 0); p.ground = true; p.speedKt = go ? 12 : 0; world(p); idle(5000); frame(); wait_(5); }
    is("there", on(), "HL7601"); System.out.println("  after " + (SystemClock.elapsedRealtime() - t) / 60000 + " min: " + msg() + " | " + det()); is("says so", det().startsWith("It is taxiing and may take off soon. "), true); world(lcf()); long at = SystemClock.elapsedRealtime(); int min = 0;
    for (int i = 0; i < 200 && on().equals("HL7601"); i++) { idle(5000); int s = i * 5 - 240; p = jumbo(off && s > 0 ? Math.min(30000, s * 30) : 0, off && s > 0 ? 1800 : 0); if (off && s > 0) p.speedKt = 200; else { p.ground = true; p.speedKt = 9; } tr.onNearby(Arrays.asList(p)); world(lcf()); frame(); wait_(3); min = (int) ((SystemClock.elapsedRealtime() - at) / 60000); }
    System.out.println("  stayed " + min + " min"); is("how long", off ? min >= 14 && min <= 16 : min >= 9 && min <= 11, true); wait_(1000); is("then another", on(), "N747BC"); }
}
