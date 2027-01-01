package com.flightframe;
import java.io.*; import java.util.*; import android.view.*; import org.junit.*;
/** The moving picture on the card of a subway train: its cars, the tunnel and the station, and that its pictures go when the card closes. */
public class MetroTest extends Base {
  Subway sub() throws Exception { return (Subway) f("subway"); }
  MetroScene tube() throws Exception { return (MetroScene) get(sub(), Subway.class, "scene"); }
  Object of(String n) throws Exception { return get(tube(), MetroScene.class, n); }
  int pictures() throws Exception { return ((Map<?, ?>) of("pictures")).size() + (of("far") == null ? 0 : 2); }
  /** cars: numbers with a space between. */
  City.Car train(String route, String cars, String stop, boolean stands) throws Exception { City city = (City) get(sub(), Subway.class, "city"); City.Car c = new City.Car(); c.id = "Mx"; c.trip = "t"; c.to = "Alewife"; c.route = city.routes.get(route); c.stop = city.byId.get(stop); c.stands = stands; c.speed = -1; c.at = System.currentTimeMillis();
    c.cars = cars.isEmpty() ? new String[0] : cars.split(" "); c.rx = c.stop.x; c.ry = c.stop.y; java.lang.reflect.Method m = Subway.class.getDeclaredMethod("took", List.class); m.setAccessible(true); m.invoke(sub(), new ArrayList<>(Collections.singletonList(c))); map.refresh(); return c; }
  long draw() throws Exception { return tube().draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(400, 300, android.graphics.Bitmap.Config.ARGB_8888)), Scene.WIDE, 1, 0); }
  void boston() throws Exception { start(0); Prefs p = prefs(); p.boston = true; p.setHome(42.3655, -71.06, "Boston"); p.homeZoom = 13; java.util.concurrent.Executor now = Runnable::run; set(tube(), MetroScene.class, "worker", now); 
    City c; Metro m; try (InputStream in = a.getAssets().open("boston.txt")) { c = new City(in); } try (InputStream in = a.getAssets().open("metros.txt")) { m = new Metro(in); } set(sub(), Subway.class, "city", c); set(sub(), Subway.class, "metro", m); set(sub(), Subway.class, "seenAt", android.os.SystemClock.elapsedRealtime()); set(sub(), Subway.class, "askAt", Long.MAX_VALUE); }
  @Test public void card() throws Exception { boston(); City.Car c = train("Red", "1938 1939 1940 1941 1963 1962", "70061", false); map.pick("Mx"); wait_(4000); is("followed", tr.guest, "Mx"); is("the picture shows", map.scene.getVisibility(), View.VISIBLE); is("six cars and what is behind", pictures(), 8);
    is("it moves", draw(), 0L); double was = (Double) of("gone"); wait_(1500); is("the tunnel slides", (Double) of("gone") > was, true); String tunnel = (String) of("have");
    train("Red", "1938 1939 1940 1941 1963 1962", "70061", true); wait_(6000); is("another picture at the station", of("have").equals(tunnel), false); is("with its name", ((String) of("have")).contains("Alewife"), true); is("stopped: once a second", draw(), 1000L); was = (Double) of("gone"); wait_(1000); is("nothing slides", (Double) of("gone") == was, true);
    train("Red", "", "70061", false); wait_(4000); is("nobody says which cars: as usual", ((Metro.Coach) ((List<?>) of("coaches")).get(0)).kind.name, "red3");
    tr.stopGuest(); wait_(3000); is("closed: the picture is gone", pictures(), 0); System.out.println("card: " + bad + " wrong"); Assert.assertEquals(0, bad); }
  /** Every line, standing and moving, on the frame's screen: none has an empty picture. */
  @Test public void lines() throws Exception { boston(); String[][] t = {{"Orange", "1432 1433", "70036"}, {"Blue", "0713 0712", "70059"}, {"Green-D", "3716 3821", "70202"}, {"Green-E", "3904", "70202"}, {"Mattapan", "3265", "70276"}, {"Orange", "9999", "70036"}};
    for (String[] o : t) for (boolean stands : new boolean[] {false, true}) { train(o[0], o[1], o[2], stands); map.pick("Mx"); wait_(3000); is(o[0] + (stands ? " stands" : " moves"), of("far") != null && !((Map<?, ?>) of("pictures")).isEmpty() && !((Map<?, ?>) of("pictures")).containsValue(null), true); }
    train("CR-Providence", "1938", "NEC-2276", false); map.pick("Mx"); wait_(2500); is("a commuter train has its card without a picture", tr.guest + " " + pictures(), "Mx 0"); System.out.println("lines: " + bad + " wrong"); Assert.assertEquals(0, bad); }
}
