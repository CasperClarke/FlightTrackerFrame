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
  void boston() throws Exception { start(0); Prefs p = prefs(); p.metro = true; p.setHome(42.3655, -71.06, "Boston"); p.homeZoom = 13; java.util.concurrent.Executor now = Runnable::run; set(tube(), MetroScene.class, "worker", now); 
    City c; Metro m; try (InputStream in = a.getAssets().open("boston.txt")) { c = new City(in); } try (InputStream in = a.getAssets().open("liveries.txt")) { m = new Metro(in); } set(sub(), Subway.class, "from", Transit.ALL[0]); set(sub(), Subway.class, "city", c); set(sub(), Subway.class, "metro", m); set(sub(), Subway.class, "metroOf", tr.livery.era); set(sub(), Subway.class, "seenAt", android.os.SystemClock.elapsedRealtime()); set(sub(), Subway.class, "askAt", Long.MAX_VALUE); }
  @Test public void card() throws Exception { boston(); City.Car c = train("Red", "1938 1939 1940 1941 1963 1962", "70061", false); map.pick("Mx"); wait_(4000); is("followed", tr.guest, "Mx"); is("the picture shows", map.scene.getVisibility(), View.VISIBLE); is("six cars and what is behind", pictures(), 8);
    is("it moves", draw(), 0L); double was = (Double) of("gone"); wait_(1500); is("the tunnel slides", (Double) of("gone") > was, true); String tunnel = (String) of("have");
    train("Red", "1938 1939 1940 1941 1963 1962", "70061", true); wait_(6000); is("another picture at the station", of("have").equals(tunnel), false); is("with its name", ((String) of("have")).contains("Alewife"), true); is("stopped: once a second", draw(), 1000L); was = (Double) of("gone"); wait_(1000); is("nothing slides", (Double) of("gone") == was, true);
    train("Red", "", "70061", false); wait_(4000); is("nobody says which cars: as usual", ((Metro.Coach) ((List<?>) of("coaches")).get(0)).kind.name, "red3");
    tr.stopGuest(); wait_(3000); is("closed: the picture is gone", pictures(), 0); System.out.println("card: " + bad + " wrong"); Assert.assertEquals(0, bad); }
  /** Takes a livery file as in the night. What came of it. */
  String night(long number, String text) throws Exception { File part = new File(a.getFilesDir(), "part"), to = LiveryFile.file(a); try (Writer w = new OutputStreamWriter(new FileOutputStream(part), "UTF-8")) { w.write("V 1 " + number + text); }
    try { tr.livery.adopt(part, () -> { if (!part.renameTo(to)) throw new IOException("not kept"); a.getSharedPreferences("liveries", 0).edit().putLong("number", number).commit(); }); return "taken"; } catch (Exception e) { return "refused: " + e.getMessage(); } }
  String first() throws Exception { return ((Metro.Coach) ((List<?>) of("coaches")).get(0)).kind.name; }
  /** New subway cars with the livery file, while a card is open; one without any; and spoiled ones. */
  @Test public void files() throws Exception { boston(); for (int i = 0; i < 100 && tr.livery.book() == null; i++) wait_(200); set(sub(), Subway.class, "metroOf", tr.livery.era);
    ByteArrayOutputStream o = new ByteArrayOutputStream(); try (InputStream in = a.getAssets().open("liveries.txt")) { byte[] b = new byte[65536]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); } String all = o.toString("UTF-8"), rest = all.substring(all.indexOf('\n')); long n = LiveryFile.number(all.substring(0, all.indexOf('\n')));
    train("Red", "", "70061", false); map.pick("Mx"); wait_(3000); is("as in the app", first(), "red3"); Object was = get(sub(), Subway.class, "metro");
    is("without a background", night(n + 1, rest.replaceAll("\nmB\ts[^\n]*", "")).startsWith("refused"), true); is("a drawing that is cut off", night(n + 1, rest.replaceFirst("(\nmV\tred4\t[^\n]{200})[^\n]*", "$1")).startsWith("refused"), true);
    is("without most of them", night(n + 1, rest.replaceAll("\nmF[^\n]*", "").replaceAll("\nmV\t[^\n]*\\.r\t[^\n]*", "")).startsWith("refused"), true); is("none of them is used", get(sub(), Subway.class, "metro") == was, true);
    is("another car for the Red Line", night(n + 2, rest.replace("\nmD\tRed\t6\tred3\t", "\nmD\tRed\t6\tred4\t")), "taken"); wait_(9000); is("on the open card", first(), "red4"); is("and painted", pictures() > 2, true);
    is("a file from before the subway", night(n + 3, rest.replaceAll("\nm[^\n]*", "")), "taken"); wait_(9000); is("the app's own are back", first(), "red3"); System.out.println("files: " + bad + " wrong"); Assert.assertEquals(0, bad); }
  /** Every line, standing and moving, on the frame's screen: none has an empty picture. */
  @Test public void lines() throws Exception { boston(); String[][] t = {{"Orange", "1432 1433", "70036"}, {"Blue", "0713 0712", "70059"}, {"Green-D", "3716 3821", "70202"}, {"Green-E", "3904", "70202"}, {"Mattapan", "3265", "70276"}, {"Orange", "9999", "70036"}};
    for (String[] o : t) for (boolean stands : new boolean[] {false, true}) { train(o[0], o[1], o[2], stands); map.pick("Mx"); wait_(3000); is(o[0] + (stands ? " stands" : " moves"), of("far") != null && !((Map<?, ?>) of("pictures")).isEmpty() && !((Map<?, ?>) of("pictures")).containsValue(null), true); }
    train("CR-Providence", "1938", "NEC-2276", false); map.pick("Mx"); wait_(2500); is("a commuter train has its card without a picture", tr.guest + " " + pictures(), "Mx 0"); System.out.println("lines: " + bad + " wrong"); Assert.assertEquals(0, bad); }
  /** The service or the Wi-Fi is down: its trains don't stand on the map until it is back. */
  @Test public void silent() throws Exception { boston(); train("Red", "", "70061", false); map.pick("Mx"); wait_(3000); is("followed", tr.guest, "Mx"); set(sub(), Subway.class, "tookAt", android.os.SystemClock.elapsedRealtime() - 4 * 60000); wait_(3000); is("four minutes without an answer", tr.guest, "Mx");
    set(sub(), Subway.class, "tookAt", android.os.SystemClock.elapsedRealtime() - 5 * 60000); wait_(3000); is("five: gone", ((List<?>) get(sub(), Subway.class, "cars")).size() + tr.guest, "0"); is("and it says why", get(map, MapView.class, "messageTitle"), "No word from Boston's trains"); System.out.println("silent: " + bad + " wrong"); Assert.assertEquals(0, bad); }
}
