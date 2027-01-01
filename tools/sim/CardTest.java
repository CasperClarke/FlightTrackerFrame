package com.flightframe;
import java.util.*; import android.view.*; import org.junit.*;
/** The moving picture on a plane's card: where it is, how often it is drawn, that its pictures go when the card closes. */
public class CardTest extends Base {
  PlaneScene air() throws Exception { return (PlaneScene) f("air"); }
  Object of(String n) throws Exception { return get(air(), PlaneScene.class, n); }
  int kept() throws Exception { return ((Scenery) of("scenery")).kilobytes(); }
  void pass(int s) throws Exception { for (int i = 0; i < s * 5; i++) { Thread.sleep(15); idle(200); if (i % 25 == 0) report(); frame(); } }
  Plane at(int alt, int kt, int climb) throws Exception { Plane p = plane("a05ed9", "N123AB", "N123AB", "G280", "GULFSTREAM G280", 37.62, -122.38, alt, kt, 280); p.climbFpm = climb; now.clear(); now.add(p); report(); return p; }
  /** How many milliseconds the picture may stay as it is, where it is drawn now. */
  long rest() throws Exception { android.graphics.Canvas c = new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(400, 300, android.graphics.Bitmap.Config.ARGB_8888)); return air().draw(c, Scene.HIGH - (Float) get(map.scene, Scene.class, "less"), 0.5, 0); }
  void end(String n) { System.out.println(n + ": " + (bad == 0 ? "all right" : bad + " wrong")); Assert.assertEquals(0, bad); }

  @Test public void picture() throws Exception { start(0); prefs().autoFollow = true; map.forecast.source = u -> { throw new java.io.IOException("none"); }; at(3000, 220, 1500); pass(12); is("followed", tr.followed == null ? null : tr.followed.reg, "N123AB");
    is("the picture shows", map.scene.getVisibility(), View.VISIBLE); is("as far from the left as on a ship's card", Math.round(map.scene.getTranslationX() / map.unit), 22 + (404 - Scene.WIDE) / 2); is("it flies: drawn with each step", rest(), 0L); is("strips kept", kept() > 0, true);
    double was = (Double) of("near"); pass(2); is("the ground slides", (Double) of("near") > was, true);
    at(13, 0, 0).ground = true; now.get(0).altFt = 0; report(); pass(100); is("parked", Stage.of(tr.followed == null ? now.get(0) : tr.followed, tr.airports), Stage.PARKED); is("on the ground", of("height"), 0f); is("parked: once a second", rest(), 1000L); is("at the large airport", ((Airports.Airport) of("field")).code, "KSFO");
    was = (Double) of("near"); pass(2); is("nothing slides", (Double) of("near") == was, true);
    Ship s = null; for (Ship o : Ship.all) if (o.name.equals("Icon of the Seas")) s = o; s.report(24, -79, 0, 90, 90, 0, "BSNAS", 0, System.currentTimeMillis(), null); prefs().ships = true; float left = map.scene.getTranslationX(); map.pick(s.id()); pass(8);
    is("a ship's picture is at the same place", map.scene.getTranslationX(), left); is("the plane's pictures are gone", kept(), 0); end("picture"); }
  /** What the weather does to the picture at a height: gray sky, and how dull it is far away. Both 0: none of it is there. */
  String weather(int alt, int climb) throws Exception { at(alt, alt == 0 ? 0 : 300, climb).ground = alt == 0; report(); set(air(), PlaneScene.class, "of", ""); pass(3); rest(); Skies s = (Skies) of("skies"); return (s.gray() > 0) + " " + (s.dull() > 0); }
  @Test public void heights() throws Exception { start(0); prefs().autoFollow = true; at(3000, 220, 1500); pass(12); for (int code : new int[] {63, 75, 45, 95}) { final int k = code; map.forecast.source = u -> ("{\"current\":{\"weather_code\":" + k + ",\"cloud_cover\":100,\"wind_speed_10m\":12,\"wind_direction_10m\":250}}").getBytes("UTF-8");
      set(map.forecast, Forecast.class, "worker", (java.util.concurrent.Executor) Runnable::run); ((List<?>) get(map.forecast, Forecast.class, "known")).clear(); set(map.forecast, Forecast.class, "nextAt", 0L); set(map.forecast, Forecast.class, "asking", false);
      is(code + " parked", weather(0, 0), "true true"); is(code + " taking off", weather(400, 1500), "true true"); is(code + " low", weather(5000, 0), "true true"); is(code + " above the clouds", weather(20000, 0), "false false"); is(code + " at cruise", weather(36000, 0), "false false"); is(code + " at cruise: clouds below", get(of("deck"), of("deck").getClass(), "now"), "Udeck"); } end("heights"); }
  @Test public void lost() throws Exception { start(0); prefs().autoFollow = true; map.forecast.source = u -> { throw new java.io.IOException("none"); }; Plane p = at(3000, 220, 0); p.altFt = p.speedKt = p.trackDeg = p.climbFpm = Float.NaN; report(); map.pick(p.hex); pass(5); java.lang.reflect.Method l = MapView.class.getDeclaredMethod("look", Plane.class); l.setAccessible(true); l.invoke(map, p); pass(5); is("no height, speed or course: still drawn", map.scene.getVisibility(), View.VISIBLE); is("a height", Float.isNaN((Float) of("height")) || Double.isNaN((Double) of("middle")), false); end("lost"); }
}
