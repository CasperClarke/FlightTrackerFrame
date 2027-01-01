package com.flightframe;
import java.util.*; import android.graphics.*; import android.view.View; import org.junit.*;
/** Presses - and + as a finger does, wherever the map may be, and looks whether the zoom changes and stays changed. */
public class StepTest extends StayTest {
  float z() throws Exception { return (Float) f("zoom"); }
  /** The buttons leave after 8 seconds without a touch. This touch does nothing else. */
  void wake() throws Exception { android.view.MotionEvent m = android.view.MotionEvent.obtain(0, android.os.SystemClock.uptimeMillis(), 3, 5, 5, 0); map.onTouchEvent(m); m.recycle(); frame(); idle(50); frame(); }
  /** + is the first of the two round buttons at the bottom right, - the second, wherever exactly they are. */
  void press(int by) throws Exception { wake(); float u = (Float) f("unit"), w = (Float) f("w"), h = (Float) f("h"); List<RectF> two = new ArrayList<>();
    for (Object o : (List<?>) f("buttons")) { RectF r = ((MapView.Button) o).area; if (Math.round(r.width()) == 64 && (r.centerX() > w - 60 || Math.abs(r.centerX() - w + 334) < 2) && r.centerY() > h - 312 && r.centerY() < h - 140) two.add(r); }
    if (two.size() != 2) { bad++; System.out.println("WRONG " + two.size() + " zoom buttons"); return; }
    RectF r = two.get(by > 0 ? 0 : 1); touch(r.centerX() * u, r.centerY() * u); }
  String state() throws Exception { return String.format("zoom %.2f to %.2f, moved %s, by hand %s, on %s, open %s", z(), (Float) f("targetZoom"), f("moved"), f("zoomedByHand"), on(), tr.open == null ? "-" : tr.open.airport.code); }
  /** Each button once, watched for 12 seconds, then - four times quickly. */
  void both(String what) throws Exception {
    for (int by : new int[] {-1, 1}) { float was = z(); String s = state(); press(by); pass(2); float got = z() - was; pass(10); float kept = z() - was; boolean good = by * got > 0.4 && by * got < 1.6 && Math.abs(kept - got) < 0.1; if (!good) bad++;
      System.out.printf("%s %s %s: %.2f, after 12 s %.2f   [%s]%s%n", good ? "ok   " : "WRONG", what, by < 0 ? "-" : "+", got, kept, s, good ? "" : " now [" + state() + "]"); }
    float was = z(); for (int i = 0; i < 4; i++) { press(-1); frame(); } pass(4); boolean good = was - z() > 2.9 || z() < 2.3; if (!good) bad++; System.out.printf("%s %s four times -: %.2f to %.2f   [%s]%n", good ? "ok   " : "WRONG", what, was, z(), state()); }
  void sail(String name, double lat, double lon, String to) { for (Ship o : Ship.all) if (o.name.equalsIgnoreCase(name)) { o.at = 0; o.report(lat, lon, 0, 90, 90, 0, to, 0, System.currentTimeMillis(), null); return; } System.out.println("no ship " + name); }
  Ship named(String n) { for (Ship o : Ship.all) if (o.name.equalsIgnoreCase(n)) return o; return null; }
  void port(String code, boolean flying) throws Exception { begin(flying); Ship.Port p = Ship.port(code); sail("Icon of the Seas", p.lat, p.lon, code); sail("Carnival Celebration", p.lat, p.lon, code); pass(5);
    map.pick("D" + code); pass(8); both(code + " picked"); tr.stopGuest(); pass(2);
    map.pick("D" + code); pass(8); Ship s = named("Icon of the Seas"); map.pick(s.id()); pass(8); both(code + ", its ship picked"); tr.stopGuest(); map.goHome(false); pass(12);
    map.pick(s.id()); pass(8); both(code + ", the ship by itself"); drag(-60, 40); both(code + ", then dragged"); end(code); }
  @Test public void cozumel() throws Exception { port("MXCZM", false); }
  @Test public void miami() throws Exception { port("USMIA", false); }
  @Test public void follow() throws Exception { begin(true); both("following"); map.goHome(false); now.clear(); now.add(mine = plane("a05ed9", "N123AB", "N123AB", "G280", "GULFSTREAM G280", 37.6, -122.3, 39000, 480, 90)); report(); pass(8); both("at cruise"); end("follow"); }

  static final Object[][] THERE = {{311001178, 20.482561666666665, -86.97594166666666, 0.0, 267.1, 357.0, "MX CZM"}, {309436000, 20.727333333333334, -86.86425, 22.3, 40.8, 39.0, "USGLS"}, {311263000, 20.293566666666667, -87.08193166666666, 9.7, 182.0, 182.0, "MXCOM"}, {311733000, 20.354205, -87.06836333333334, 17.8, 187.8, 188.0, "MX COM"}, {311493000, 20.729813333333333, -86.81679166666666, 17.9, 53.1, 52.0, "KY GCM"}, {354842000, 20.475986666666664, -86.97869833333333, 0.0, 264.9, 170.0, "MXPGR"}, {311001094, 20.75702, -86.77973833333334, 16.3, 46.1, 43.0, "MXCZM>JMOCJ"}, {215325000, 20.50930333333333, -86.95744833333333, 0.0, 169.5, 200.0, "MXCZM"}, {256059000, 20.255621666666666, -87.25141, 12.3, 214.4, 214.0, "MXCOM"}, {311001781, 20.479516666666665, -86.97793499999999, 0.0, 148.8, 357.0, "COZUMEL, MEXICO"}, {311001127, 20.31176, -87.06616666666667, 19.5, 189.8, 189.0, "ROATAN ISLAND, HONDU"}, {311050800, 20.301386666666666, -87.07432999999999, 20.3, 174.5, 174.0, "HNRTB"}, {311001221, 20.614091666666663, -86.912095, 18.8, 43.2, 41.0, "MXCZM->KYGEC"}, {215808000, 20.721245, -86.81561166666667, 9.7, 43.3, 36.0, "KY GEC"}, {248939000, 20.480028333333333, -86.97520333333334, 0.0, 269.9, 177.0, "BS BIM"}, {310841000, 20.281466666666667, -87.08126, 17.2, 180.5, 180.0, "BZ BZE"}};
  /** The ships that really were around Cozumel on December 30, one of them watched, and taps on the map itself. */
  void fleet() throws Exception { int n = 0; for (Object[] o : THERE) for (Ship s : Ship.all) for (long id : s.ids) if (id == (Integer) o[0]) { s.at = 0; s.report((Double) o[1], (Double) o[2], ((Double) o[3]).floatValue(), ((Double) o[4]).floatValue(), ((Double) o[5]).floatValue(), 0, (String) o[6], 0, System.currentTimeMillis(), null); n++; } System.out.println("  " + n + " ships"); }
  void tapShip(String name) throws Exception { Ship s = named(name); Ship.Place p = map.harbor.place(s); float u = (Float) f("unit"), x = map.sx(p.x(), p.y()) * u, y = map.sy(p.x(), p.y()) * u; System.out.println("  tap " + name + " at " + x + " " + y); touch(x, y); pass(6); }
  void crowd(boolean flying) throws Exception { begin(flying); fleet(); prefs().sail(named("Norwegian Luna"), true); pass(4); map.pick("DMXCZM"); pass(8); System.out.println("  " + state()); both("port"); map.pick("DMXCZM"); pass(8); tapShip("Icon of the Seas"); both("ship tapped on the map"); tr.stopGuest(); pass(3);
    map.pick("DMXCZM"); pass(8); frame(); frame(); tapShip("Carnival Breeze"); both("another tapped"); map.goHome(false); tr.stopGuest(); pass(20); map.pick("DMXCZM"); pass(8); tr.stopGuest(); pass(2); both("closed, map still there"); tapShip("Icon of the Seas"); both("tapped after closing");
    map.harbor.open(named("MSC Grandiosa").id()); pass(8); both("by search"); }
  @Test public void crowd() throws Exception { crowd(false); end("crowd"); }
  @Test public void tour() throws Exception { begin(false); fleet(); set(tr, Tracker.class, "exploring", true); java.lang.reflect.Method m = Tracker.class.getDeclaredMethod("followGuest", String.class, boolean.class); m.setAccessible(true); m.invoke(tr, named("Icon of the Seas").id(), false); java.lang.reflect.Method t = Tracker.class.getDeclaredMethod("touring", boolean.class); t.setAccessible(true); t.invoke(tr, true); pass(8); System.out.println("  touring " + tr.touring); both("tour's ship"); end("tour"); }

  /** Pressed while the map is still on its way to something that was just picked, upright too. */
  void way(boolean upright) throws Exception { begin(false); fleet(); if (upright) { root.measure(View.MeasureSpec.makeMeasureSpec(800, 1073741824), View.MeasureSpec.makeMeasureSpec(1280, 1073741824)); root.layout(0, 0, 800, 1280); }
    Ship s = named("MSC Grandiosa"); int n = 0;
    for (int what = 0; what < 4; what++) for (int late : new int[] {60, 250, 600, 1200, 2500}) for (int by : new int[] {-1, 1}) {
      if (!tr.guest.isEmpty()) tr.stopGuest(); tr.select(null); map.goHome(false); pass(6); wake();
      if (what == 0) map.pick("DMXCZM"); else if (what == 1) map.harbor.open(s.id()); else if (what == 2) map.visit(tr.airports.named("KDEN", 37, -122), true); else tr.follow(other);
      for (int t = 0; t < late; t += 60) { idle(60); frame(); }
      float was = z(); String st = state(); if (by > 0 && was > 12.4f) continue; press(by); pass(3); float got = z() - was; n++;
      if (by * got < 0.4) { bad++; System.out.printf("WRONG %s after %d ms, press %s gave %.2f [%s] now [%s]%n", new String[] {"port", "ship", "airport", "plane"}[what], late, by, got, st, state()); } }
    System.out.println("- : " + n + " presses on the way" + (upright ? ", upright" : "")); end("way"); }
  @Test public void way() throws Exception { way(false); }
  @Test public void upright() throws Exception { begin(true); fleet(); root.measure(View.MeasureSpec.makeMeasureSpec(800, 1073741824), View.MeasureSpec.makeMeasureSpec(1280, 1073741824)); root.layout(0, 0, 800, 1280); tr.follow(mine); pass(8); both("upright plane"); map.pick("DMXCZM"); pass(8); both("upright port"); map.harbor.open(named("MSC Grandiosa").id()); pass(8); both("upright ship"); end("upright"); }
  /** With lists as long as they get, no zoom button lies on them or on the legend, both ways up. */
  void lists(boolean upright) throws Exception { begin(true); fleet(); if (upright) { root.measure(View.MeasureSpec.makeMeasureSpec(800, 1073741824), View.MeasureSpec.makeMeasureSpec(1280, 1073741824)); root.layout(0, 0, 800, 1280); }
    tr.follow(mine); for (int n = 0; n < 14; n++) { if (n > 0 && n < 7) for (Ship s : Ship.all) if (!prefs().sails(s)) { prefs().sail(s, true); break; }
        if (n >= 7 && n < 11) prefs().ports.add(new String[] {"DMXCZM", "DUSMIA", "DBSNAS", "DUSPCV"}[n - 7]); if (n >= 11) for (int k = 0; k < 2; k++) prefs().airports.add(new String[] {"KJFK", "KDEN", "KORD", "KATL", "KLAX", "KSEA"}[(n - 11) * 2 + k]);
        pass(3); wake(); float w = (Float) f("w"), h = (Float) f("h"); List<RectF> hud = new ArrayList<>((List<RectF>) f("hud")); int on = 0; String list = "";
        for (Object o : (List<?>) f("buttons")) { RectF r = ((MapView.Button) o).area; if (Math.round(r.width()) == 64 && r.centerY() > h - 312 && r.centerY() < h - 140) { on++; for (RectF b : hud) if (b.left > w / 2 - 60 && RectF.intersects(b, r)) { bad++; System.out.println("WRONG button " + r + " on " + b); } } }
        for (RectF b : hud) if (b.left > w / 2 - 60 && b.top > 90 && b.right < w) list += " to " + b.bottom; is("two buttons", on, 2);
        System.out.println("- : " + n + (upright ? " upright" : "") + " lists" + list); }
    both("long lists"); end("lists"); }
  @Test public void lists() throws Exception { lists(false); }
}
