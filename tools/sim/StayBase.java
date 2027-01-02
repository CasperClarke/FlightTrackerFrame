package com.flightframe;
import java.util.*; import android.graphics.*; import android.os.*; import android.view.*; import org.junit.*;
/** What the tests about where the map goes share. No tests in here: a class would run those of the one it extends once more. */
abstract class StayBase extends Base {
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
    for (Ship o : Ship.all) if (o.name.equals("Icon of the Seas")) ship = o; heard(ship, 24, -79, 0, 90, 90, 0, "BSNAS", 0, System.currentTimeMillis()); now.add(other); if (flying) now.add(mine); report(); pass(12); is("begins", on(), flying ? "N123AB" : "home"); }
  /** Closes and checks: still there after 30 s, back after the usual time. */
  void stays(String what, Closer c, String then) throws Exception { double[] was = at(); c.close(); pass(2); is(what + ": map stays", same(was, at()), true); is(what + ": closed, now " + then, on(), then); pass(30); is(what + ": still there after half a minute", same(was, at()), true);
    if (then.equals("home")) { pass(60); is(what + ": and after 90 seconds", same(was, at()), true); pass(45); } else pass(25); is(what + ": goes back by itself", near(37.6, -122.4), true); if (!near(37.6, -122.4)) System.out.println(Arrays.toString(at())); }
  interface Closer { void close() throws Exception; }
  void end(String n) { System.out.println(n + ": " + (bad == 0 ? "all right" : bad + " wrong")); Assert.assertEquals(0, bad); }
}
