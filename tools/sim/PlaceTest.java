package com.flightframe;
import java.util.*; import android.os.*; import org.junit.*;
/** A ship at places worth seeing: its card has the place behind it, and the weather there. */
public class PlaceTest extends StayTest {
  Scenic.Scene sight() throws Exception { return (Scenic.Scene) get(map.scene, Scene.class, "sight"); }
  String shown() throws Exception { Scenic.Scene s = sight(); return s == null ? "-" : s.id; }
  /** There at once: a ship that moved that far would first sail over. */
  void at(double lat, double lon, float knots, float course) throws Exception {
    Ship old = ship; do ship = Ship.all.get(next++ % Ship.all.size()); while (ship == old);
    ship.report(lat, lon, knots, course, course, 0, "CRPAS", 0, System.currentTimeMillis(), null);
    for (String f : new String[] {"glides", "places"}) ((Map<?, ?>) get(map.harbor, Harbor.class, f)).clear(); map.pick(ship.id()); }
  private int next;
  /** Until its picture is painted, which takes real time, and a few seconds of what moves in it. */
  void drawn(int s) throws Exception { String id = ship.id(); for (int i = 0; i < 100 && !id.equals(get(map.scene, Scene.class, "shown")); i++) wait_(200); is("drawn", get(map.scene, Scene.class, "shown"), id); pass(s); }
  void weather(int kind) throws Exception { sky = "{\"current\":{\"weather_code\":" + new int[] {3, 65, 75, 45, 95}[kind] + ",\"cloud_cover\":100,\"wind_speed_10m\":20,\"wind_direction_10m\":90}}"; set(map.forecast, Forecast.class, "nextAt", 0L); ((List<?>) get(map.forecast, Forecast.class, "known")).clear(); }
  String sky; int asked;
  @Test public void canal() throws Exception { begin(false); set(map.forecast, Forecast.class, "worker", (java.util.concurrent.Executor) Runnable::run); map.forecast.source = u -> { asked++; if (sky == null) throw new java.io.IOException("down"); return sky.getBytes(); }; map.pick(ship.id()); pass(8); is("open sea", shown(), "-");
    at(9.2725, -79.918, 1, 170); pass(8); drawn(2); is("locks", shown(), "gatun"); is("the card is open", map.scene.wanted, true);
    for (int k = 0; k < 5; k++) { weather(k); pass(3); is("weather " + k, ((Skies.Now) get(get(map.scene, Scene.class, "skies"), Skies.class, "now")).kind, k); }
    is("asked once each, and once in vain", asked, 6); asked = 0; pass(200); is("not again soon", asked, 0);
    pass(40);  // All of the lock's movement, and lightning.
    at(9.17, -79.83, 8, 150); pass(8); is("lake", shown(), "gatun-lake");
    at(9.06, -79.66, 6, 150); pass(8); is("cut", shown(), "cut");
    at(8.945, -79.566, 8, 150); pass(8); is("bridge", shown(), "bridge");
    at(24, -79, 15, 90); pass(8); is("open sea again", shown(), "-"); is("no old place behind it", get(map.scene, Scene.class, "land"), null);
    // In a lock it lies still, a few miles from the piers of Balboa.
    at(8.9965, -79.6005, 0, 150); pass(8); is("not docked in the lock", shown(), "miraflores");
    end("canal"); }
  /** Each place once, all its movements, by day and by night. */
  @Test public void places() throws Exception { begin(false); map.pick(ship.id()); pass(8); int n = 0;
    for (String[] f : Tables.of("scene")) { Scenic.Scene s = new Scenic.Scene(f); String[] w = f[3].split(" ")[0].split(","); double lat = Double.parseDouble(w[0]), lon = Double.parseDouble(w[1]);
      Scenic.Scene want = Scenic.at(lat, lon); at(lat, lon, 8, 150); pass(3); drawn(12); is(s.name, shown(), want.id); n++; }
    is("places", n, Tables.of("scene").size()); end("places"); }
}
