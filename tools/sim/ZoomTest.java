package com.flightframe;
import java.util.*; import org.junit.*;
/** The map goes wide behind a followed aircraft that is high and fast, and back in as it comes down. */
public class ZoomTest extends Base {
  double lon = -122.3, lat = 37.6;
  float z() throws Exception { return Math.round((Float) f("zoom") * 10) / 10f; }
  void fly(int alt, int kt, int s) throws Exception { for (int i = 0; i < s; i += 5) { now.clear(); lon += kt * 1.852 / 3600 * 5 / 88; now.add(plane("a05ed9", "N123AB", "N123AB", "G280", "GULFSTREAM G280", lat, lon, alt, kt, 90)); report(); for (int k = 0; k < 10; k++) { idle(500); frame(); } } }
  void end(String n) { System.out.println(n + ": " + (bad == 0 ? "all right" : bad + " wrong")); Assert.assertEquals(0, bad); }
  void begin(int alt, int kt) throws Exception { start(0); prefs().autoFollow = true; fly(alt, kt, 15); is("followed", tr.followed == null ? null : tr.followed.reg, "N123AB"); }
  void by(float d) throws Exception { java.lang.reflect.Method m = MapView.class.getDeclaredMethod("step", float.class); m.setAccessible(true); m.invoke(map, d); }
  String feed() { return "lean " + tr.feed.lean + ", wide " + tr.wideView; }
  static final String LEAN = "lean true, wide false", USUAL = "lean false, wide false", WIDE = "lean false, wide true";
  @Test public void flight() throws Exception { begin(1500, 160); is("after takeoff", z(), 11.2f); fly(20000, 380, 20); is("climbing", z(), 8.8f); fly(27900, 440, 10); is("just below", z(), 8.2f); is("asks as ever", feed(), USUAL); fly(28100, 440, 10); is("cruise", z(), 6.5f); is("asks little", feed(), LEAN);
    fly(43000, 480, 10); is("higher", z(), 6.5f); fly(27000, 440, 10); is("a little lower: stays wide", z(), 6.5f); fly(28200, 440, 10); is("and up again", z(), 6.5f); fly(25900, 440, 15); is("descending", z(), 8.4f); is("asks as ever again", feed(), USUAL); fly(27000, 440, 10); is("a little higher: stays in", z(), 8.3f); fly(9000, 250, 10); is("lower", z(), 9.7f); fly(1000, 140, 10); is("landing", z(), 11.2f); end("flight"); }
  @Test public void speed() throws Exception { begin(31000, 280); is("high but slow", z(), 8.2f); fly(31000, 340, 10); is("not fast enough", z(), 8.2f); fly(31000, 360, 10); is("fast", z(), 6.5f); fly(31000, 320, 10); is("a little slower: stays wide", z(), 6.5f); fly(31000, 290, 10); is("slow", z(), 8.2f); fly(8000, 400, 10); is("fast but low", z() > 9, true); end("speed"); }
  @Test public void hand() throws Exception { begin(39000, 470); is("found in cruise", z(), 6.5f); by(2f); fly(39000, 470, 60); is("a zoom by hand stays", z(), 8.5f); is("closer: asks as ever", feed(), USUAL); by(-3f); fly(39000, 470, 5); is("out further by hand: a wide view", feed(), WIDE); map.goHome(false); fly(39000, 470, 10); is("the crosshair: cruise again", z(), 6.5f); is("and little is asked", feed(), LEAN);
    tr.followed.speedKt = Float.NaN; tr.followed.altFt = Float.NaN; for (int i = 0; i < 6; i++) { idle(300); frame(); } is("nothing known for a moment: stays", z(), 6.5f); fly(39000, 470, 5);
    tr.stopFollowing(true); for (int i = 0; i < 20; i++) { idle(500); frame(); } is("let go", f("cruising") + ", " + feed(), "false, " + USUAL); end("hand"); }
  @Test public void north() throws Exception { lat = 60; begin(39000, 470); is("as many miles far north", z(), 5.8f); is("lean there", feed(), LEAN); lat = 5; lon = -77; fly(39000, 470, 15); is("and at the equator", z(), 6.8f); is("lean", feed(), LEAN); end("north"); }
}
