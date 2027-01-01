package com.flightframe;
import java.util.*; import java.lang.reflect.*; import org.junit.*;
/** What somebody centers the map on keeps the zoom; after three minutes without a touch the map's own zoom comes back, and changes gently behind ships. */
public class KeepTest extends StayTest {
  float z() throws Exception { return Math.round((Float) f("zoom") * 10) / 10f; }
  void by(float d) throws Exception { Method m = MapView.class.getDeclaredMethod("step", float.class); m.setAccessible(true); map.onTouchEvent(android.view.MotionEvent.obtain(0, android.os.SystemClock.uptimeMillis(), 3, 0, 0, 0)); m.invoke(map, d); pass(2); }
  float to(float want) throws Exception { by(want - (Float) f("targetZoom")); return z(); }
  void crosshair() throws Exception { pass(1); press(1026, 50); pass(6); }
  String st() throws Exception { return "moved " + f("moved") + " visiting " + f("visiting") + " hand " + f("zoomedByHand") + " on " + on() + " open " + (tr.open != null) + " log " + f("log"); }
  boolean button() throws Exception { frame(); frame(); for (Object o : (List<?>) f("buttons")) { android.graphics.RectF r = ((MapView.Button) o).area; if (Math.abs(r.centerX() - 1026) < 6 && Math.abs(r.centerY() - 50) < 6) return true; } return false; }
  /** How many pixels the place is from where a followed one belongs. */
  boolean centered(double lat, double lon) { double s = map.scale(), x = (Geo.x(lon) - Geo.x(map.centerLon())) * s, y = (Geo.y(lat) - Geo.y(map.centerLat())) * s; boolean ok = Math.abs(x - 90) < 25 && Math.abs(y + 10) < 25; if (!ok) System.out.println("  is at " + x + " " + y); return ok; }
  void sail(double lat, double lon, float kt) throws Exception { ship.at = 0; ship.report(lat, lon, kt, 270, 270, 0, "", 0, System.currentTimeMillis(), null); Thread.sleep(1100); pass(1); }

  @Test public void planes() throws Exception { begin(true); is("a watched one: its own zoom", z(), 9.7f); is("zoomed by hand", to(12), 12f); is("no button while centered", button(), false);
    drag(-250, 100); is("dragged away", button(), true); crosshair(); is("the button centers", centered(37.6, -122.3), true); is("and keeps the zoom", z(), 12f); is("button gone", button(), false);
    drag(-250, 100); pass(50); is("back by itself", centered(37.6, -122.3), true); is("with the zoom", z(), 12f); pass(105); is("still", z(), 12f); pass(40); is("after three minutes its own again", z(), 9.7f);
    to(7); tr.follow(other); pass(8); is("another is picked", on() + centered(41, -90), "N1234true"); is("keeps the zoom", z(), 7f); pass(200); is("then its own", z(), 11.1f); end("planes"); }
  @Test public void home() throws Exception { begin(false); is("home", z(), 8f); to(9.5f); tr.follow(other); pass(8); is("from home", z() + " " + centered(41, -90), "9.5 true"); press(132.5f, 713); pass(3); to(6); tr.follow(other); pass(8); is("let go, zoomed, followed again", z(), 6f);
    press(132.5f, 713); pass(3); drag(-100, 0); crosshair(); is("with nothing followed it goes home", z() + " " + near(37.55, -122.45), "8.0 true"); is("no button at home", button(), false);
    to(10); now.add(mine); report(); pass(8); is("a watched one that takes off has its own zoom", on() + z(), "N123AB9.7"); end("home"); }
  @Test public void places() throws Exception { begin(true); to(7.5f); Airports.Airport a = tr.airports.named("KDEN", 37, -122); map.visit(a, true); pass(8); is("airport", (Math.abs(map.centerLat() - 39.86) < 0.6 && Math.abs(map.centerLon() + 104.7) < 2) + " " + z(), "true 7.5"); crosshair(); is("from there back to the plane", centered(37.6, -122.3) + " " + z(), "true 7.5");
    map.visit(a, true); pass(8); pass(200); is("left there: the airport's own zoom", z(), 9.2f);
    to(6); String p = "D" + Ship.port("USMIA").code; map.pick(p); pass(8); is("a port is shown whole", z() > 9.4 && near(25.8, -80.2), true); to(6); map.rehearse("LAUNCH"); pass(8); is("a launch too", tr.guest + (z() != 6), "Lpracticetrue"); System.out.println("  launch at " + z());
    tr.stopGuest(); pass(2); to(10); tr.followGuest("S25544"); is("a station: not closer than 7", f("targetZoom") + " " + f("zoomedByHand"), "7.0 true"); end("places"); }
  @Test public void sea() throws Exception { begin(false); to(9); map.pick(ship.id()); pass(8); is("a ship keeps the zoom", z() + " " + centered(24, -79), "9.0 true"); to(11.5f); pass(4); is("and stays centered closer in", z() + " " + centered(24, -79), "11.5 true"); map.pick(ship.id()); pass(3); is("tapped again", z(), 11.5f); pass(150); is("two and a half minutes", z(), 11.5f);
    float was = (Float) f("zoom"), most = 0; int n = 0; for (int i = 0; i < 300; i++) { idle(200); frame(); float v = (Float) f("zoom"); if (v != was) n++; most = Math.max(most, Math.abs(v - was)); was = v; } is("then gently to its own", most < 0.06 && n > 20 && z() < 10.4, true); System.out.println("  " + most + " at a time in " + n + " steps to " + z()); end("sea"); }
  @Test public void coast() throws Exception { begin(false); set(map.harbor, Harbor.class, "chart", new Sea(a.getAssets().open("coast.bin"), Harbor.lanes(a))); sail(27, -65, 20); map.pick(ship.id()); pass(8); pass(190); is("open sea", z(), 7f); is("one request does", tr.wideView, false); double miles = Geo.kmPerPx(27, (Float) f("zoom")) * 1280 / 1.609; is("about 430 miles", Math.round(miles / 10), 43L);
    double[] lons = {-77, -78.5, -79.3, -79.9, -80.2, -80.4, -80.5}; float before = z(); StringBuilder s = new StringBuilder();
    for (double lon : lons) { sail(28.41, lon, 18); pass(40); s.append(" ").append(Math.round(Geo.km(28.41, lon, 28.41, -80.63))).append(" km ").append(z()); is("closer at " + lon, z() >= before, true); before = z(); } System.out.println("  Port Canaveral," + s); is("near the port", z() >= 10, true);
    Method m = Harbor.class.getDeclaredMethod("sailing", Ship.class, Ship.Place.class); m.setAccessible(true); Ship.Port mia = Ship.port("USMIA"); s = new StringBuilder(); before = 12.2f; double[] kms = {7, 5, 3, 2, 1, 0.5}; float[] kn = {11, 10, 8, 6, 4, 1};
    for (int i = 0; i < 6; i++) { Ship.Place p = new Ship.Place(); p.lat = mia.lat; p.lon = mia.lon + kms[i] / 100.2; p.inside = true; p.knots = kn[i]; float v = (Float) m.invoke(map.harbor, ship, p); s.append(" ").append(kms[i]).append(" km ").append(v); is("channel " + kms[i], v >= before && v <= 14.6f, true); before = v; } System.out.println("  channel," + s); is("at the pier", before, 14.6f);
    sail(25.76, -79.4, 20); pass(35); float fast = z(); sail(25.76, -79.4, 3); pass(35); is("slow is closer than fast", z() > fast + 0.5, true); System.out.println("  fast " + fast + " slow " + z());
    sail(27, -65, 3); pass(40); is("slow on the open sea: wide", z(), 7f); end("coast"); }
}
