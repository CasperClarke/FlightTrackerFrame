package com.flightframe;
import java.io.*; import java.util.*; import org.junit.*;
/** Interstates and major roads: off until somebody turns them on, on a page of their own, and no more lines than a frame can take. */
public class RoadsTest extends Base {
  Roads roads() throws Exception { return (Roads) f("roads"); }
  Object all() throws Exception { return get(roads(), Roads.class, "all"); }
  @Test public void settings() throws Exception { start(1); Prefs p = prefs(); is("off as it comes", p.roads, false); wait_(1500); is("and not read", all(), null); a.openSettings(); tap("Roads"); tap("Major roads"); is("on", p.roads, true); is("kept", new Prefs(a).roads, true); for (int i = 0; i < 100 && all() == null; i++) wait_(200); is("read", all() != null, true);
    tap("Major roads"); wait_(500); is("off again", p.roads + " " + all(), "false null"); end(); }
  /** From the whole country to one town, at the places with the most roads. */
  @Test public void lines() throws Exception { start(0); Prefs p = prefs(); p.roads = true; wait_(300); for (int i = 0; i < 100 && all() == null; i++) wait_(200); double[][] at = {{39.5, -98}, {40.7, -74.1}, {42.36, -71.06}, {34.05, -118.25}, {41.88, -87.63}, {33.75, -84.39}}; int most = 0;
    for (double[] o : at) for (float z = 3.5f; z <= 13; z += 0.25f) { p.setHome(o[0], o[1], "There"); p.homeZoom = z; set(map, MapView.class, "cx", Geo.x(o[1])); set(map, MapView.class, "cy", Geo.y(o[0])); set(map, MapView.class, "zoom", z); roads().draw(new android.graphics.Canvas()); int n = roads().drawn; most = Math.max(most, n); if (o == at[1] || o == at[0]) System.out.println("  " + o[0] + " at " + z + ": " + n); if (z < 4) is("none from space", n, 0); else if (z > 5.5 && n == 0 && o != at[0]) is("some at " + o[0] + " " + z, n, "more"); }
    System.out.println("  at most " + most); is("not too many", most < 3000, true); set(map, MapView.class, "cx", Geo.x(2.3)); set(map, MapView.class, "cy", Geo.y(48.8)); roads().draw(new android.graphics.Canvas()); is("none in Paris, and no credit", roads().drawn + roads().credit(), "0"); end(); }
  void end() { System.out.println(bad == 0 ? "ALL OK" : bad + " WRONG"); Assert.assertEquals(0, bad); }
}
