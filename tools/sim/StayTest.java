package com.flightframe;
import java.util.*; import android.graphics.*; import android.os.*; import android.view.*; import org.junit.*;
/** Closing what somebody looks at leaves the map where it is. */
public class StayTest extends Base {
  double[] at() throws Exception { return new double[] {map.centerLat(), map.centerLon(), (Float) f("zoom")}; }
  boolean same(double[] a, double[] b) { return Math.abs(a[0] - b[0]) < 0.02 && Math.abs(a[1] - b[1]) < 0.02 && Math.abs(a[2] - b[2]) < 0.05; }
  boolean near(double lat, double lon) throws Exception { double[] a = at(); return Math.abs(a[0] - lat) < 0.6 && Math.abs(a[1] - lon) < 0.6; }
  String on() { return tr.followed == null ? tr.guest.isEmpty() ? "home" : tr.guest : tr.followed.reg; }
  void pass(int s) throws Exception { for (int i = 0; i < s * 2; i++) { idle(500); if (i % 10 == 0) report(); frame(); } }
  void drag(float dx, float dy) throws Exception { long t = SystemClock.uptimeMillis(); for (int i = 0; i <= 11; i++) { int e = i == 0 ? 0 : i == 11 ? 1 : 2; float k = Math.min(i, 8) / 8f; MotionEvent m = MotionEvent.obtain(t, SystemClock.uptimeMillis(), e, 700 + dx * k, 400 + dy * k, 0); root.dispatchTouchEvent(m); m.recycle(); idle(60); } pass(3); }
  /** Presses the button of the card whose middle is here; y 0: the cross, wherever it is. */
  void press(float x, float y) throws Exception { frame(); frame(); for (Object o : (List<?>) f("buttons")) { RectF r = ((MapView.Button) o).area; if (Math.abs(r.centerX() - x) < 6 && (y == 0 ? r.centerY() > 100 : Math.abs(r.centerY() - y) < 12)) { touch(r.centerX(), r.centerY()); return; } } StringBuilder q = new StringBuilder(); for (Object o : (List<?>) f("buttons")) { RectF r = ((MapView.Button) o).area; q.append(" ").append(Math.round(r.centerX())).append(",").append(Math.round(r.centerY())); } bad++; System.out.println("WRONG no button at " + x + " " + y + ":" + q); }
  static final float CROSS = 386;
  Plane mine, other; Ship ship;
  void begin(boolean flying) throws Exception { start(0); wait_(500); mine = plane("a05ed9", "N123AB", "N123AB", "G280", "GULFSTREAM G280", 37.6, -122.3, 9000, 0, 60); other = plane("abcdef", "N1234", "N1234", "C172", "CESSNA 172", 41, -90, 3000, 0, 60); prefs().autoFollow = true; prefs().ships = true;
    for (Ship o : Ship.all) if (o.name.equals("Icon of the Seas")) ship = o; ship.report(24, -79, 0, 90, 90, 0, "BSNAS", 0, System.currentTimeMillis(), null); now.add(other); if (flying) now.add(mine); report(); pass(12); is("begins", on(), flying ? "N123AB" : "home"); }
  /** Closes and checks: still there after 30 s, back after the usual time. */
  void stays(String what, Closer c, String then) throws Exception { double[] was = at(); c.close(); pass(2); is(what + ": map stays", same(was, at()), true); is(what + ": closed, now " + then, on(), then); pass(30); is(what + ": still there after half a minute", same(was, at()), true);
    if (then.equals("home")) { pass(60); is(what + ": and after 90 seconds", same(was, at()), true); pass(45); } else pass(25); is(what + ": goes back by itself", near(37.6, -122.4), true); if (!near(37.6, -122.4)) System.out.println(Arrays.toString(at())); }
  interface Closer { void close() throws Exception; }
  void end(String n) { System.out.println(n + ": " + (bad == 0 ? "all right" : bad + " wrong")); Assert.assertEquals(0, bad); }

  @Test public void ships() throws Exception { begin(true); map.pick(ship.id()); pass(8); is("at the ship", near(24, -79), true); stays("ship", () -> press(315, 716), "N123AB");
    map.pick(ship.id()); pass(8); press(315, 716); pass(3); is("away button", near(24, -79), true); touch(1026, 50); pass(8); is("the crosshair goes back at once", near(37.6, -122.4), true);
    map.pick(ship.id()); pass(8); drag(-200, 100); stays("ship, dragged", () -> press(315, 716), "N123AB"); end("ships"); }
  @Test public void port() throws Exception { begin(true); String p = "D" + Ship.port("USMIA").code; map.pick(p); pass(8); is("at the port", near(25.8, -80.2), true); stays("port", () -> press(CROSS, 0), "N123AB");
    map.pick(p); pass(8); drag(-300, 150); double[] was = at(); tr.select(other); pass(100); is("the card of another aircraft is open: not back to the port", same(was, at()) + " " + (tr.selected == other), "true true"); tr.select(null); pass(5); is("closed: back to it", near(25.8, -80.2), true);
    map.pick(p); reads("port"); Airports.Airport d = tr.airports.named("KDEN", 37, -122); map.visit(d, true); reads("airport"); end("port"); }
  /** Zoomed out with the button, not dragged, and another aircraft tapped: three minutes later the map still showed the closest view of where it had been sent. */
  void reads(String what) throws Exception { pass(8); java.lang.reflect.Method by = MapView.class.getDeclaredMethod("step", float.class); by.setAccessible(true); by.invoke(map, -3f); pass(5); tr.select(other); double[] was = at(); is(what + ": not moved", f("moved"), false); pass(200); is(what + ": zoom stays with the card open", same(was, at()) + " " + (tr.selected == other), "true true"); tr.select(null); pass(8); is(what + ": closed, zoom goes back", same(was, at()), false); }
  @Test public void rocket() throws Exception { begin(true); map.rehearse("LAUNCH"); pass(8); String g = tr.guest; is("practice launch", g, "Lpractice"); double[] was = at(); press(193, 716); pass(20); is("launch: map stays", same(was, at()), true); is("back to the plane", on(), "N123AB"); pass(30); is("goes back", near(37.6, -122.4), true); end("rocket"); }
  @Test public void airport() throws Exception { begin(true); Airports.Airport a = tr.airports.named("KDEN", 37, -122); map.visit(a, true); pass(8); is("at Denver", near(39.86, -104.7), true); stays("airport", () -> press(CROSS, 0), "N123AB");
    drag(-300, 150); double[] was = at(); map.visit(a, false); pass(2); touch(800, 600); pass(3); is("tap beside an airport's card closes it, map stays", (tr.open == null) + " " + same(was, at()), "true true"); end("airport"); }
  @Test public void plane() throws Exception { begin(true); java.lang.reflect.Method l = MapView.class.getDeclaredMethod("look", Plane.class); l.setAccessible(true); l.invoke(map, other); pass(8); is("at the other plane", near(41, -90), true); stays("plane", () -> press(CROSS, 0), "N123AB");
    l.invoke(map, other); pass(8); stays("tap beside it", () -> touch(900, 650), "N123AB");
    Airports.Airport a = tr.airports.named("KDEN", 37, -122); map.visit(a, true); pass(8); l.invoke(map, other); pass(8); press(CROSS, 0); pass(8); is("from an airport's card: back to the airport", near(39.86, -104.7) + " " + (tr.open != null), "true true"); end("plane"); }
  @Test public void search() throws Exception { begin(false); tr.goTo("N1234", other); pass(8); is("found", on() + near(41, -90), "N1234true"); stays("search result", () -> press(132.5f, 713), "home"); end("search"); }
  @Test public void takeoff() throws Exception { begin(false); map.pick(ship.id()); pass(8); press(315, 716); pass(5); is("stays at the ship", near(24, -79) + on(), "truehome"); now.add(mine); report(); pass(8); is("a takeoff takes the map at once", on() + near(37.6, -122.3), "N123ABtrue"); press(113.6f, 713); pass(5); map.pick(ship.id()); pass(8); press(315, 716); pass(5); is("a launch too", tr.guests("Lx", false), true); is("not held", f("moved"), false); end("takeoff"); }
  @Test public void panel() throws Exception { begin(true); drag(-300, 150); double[] was = at(); a.openSearch(); idle(500); for (int i = 0; i < 10; i++) { idle(8000); a.onUserInteraction(); } a.close(); pass(20); is("80 s in the search and out: map stays", same(was, at()), true); pass(35); is("then goes back", near(37.6, -122.4), true);
    a.openSettings(); idle(60000); a.close(); pass(3); is("not moved: follows on", near(37.6, -122.4) + " " + f("moved"), "true false"); 
    map.pick(ship.id()); pass(8); press(315, 716); pass(2); map.leave(); pass(8); is("Home from outside", near(37.55, -122.45) + on(), "truehome"); end("panel"); }
}
