package com.flightframe;
import java.util.*; import java.time.Duration; import android.app.*; import android.content.*; import android.graphics.*; import android.os.*; import android.view.*; import android.widget.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.android.controller.ActivityController; import org.robolectric.shadows.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk = 23, application = Application.class, qualifiers = "w1280dp-h800dp-land-mdpi") @GraphicsMode(GraphicsMode.Mode.LEGACY) @LooperMode(LooperMode.Mode.PAUSED)
public abstract class Base {
  static int bad; static void is(String w, Object g, Object want) { boolean ok = String.valueOf(want).equals(String.valueOf(g)); if (!ok) bad++; System.out.println((ok ? "ok    " : "WRONG ") + w + (ok ? "" : ": " + g + ", not " + want)); }
  static Object get(Object o, Class<?> k, String f) throws Exception { java.lang.reflect.Field x = k.getDeclaredField(f); x.setAccessible(true); return x.get(o); }
  static void set(Object o, Class<?> k, String f, Object v) throws Exception { java.lang.reflect.Field x = k.getDeclaredField(f); x.setAccessible(true); x.set(o, v); }
  MainActivity a; View root; MapView map; Tracker tr;
  void idle(long ms) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); }
  void wait_(long ms) throws Exception { for (int i = 0; i < ms / 100; i++) { Thread.sleep(40); idle(100); frame(); } }
  void frame() { Bitmap b = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888); Eye.draw(root, new Canvas(b)); last = b; } Bitmap last;
  void all(View v, List<View> o) { o.add(v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) all(((ViewGroup) v).getChildAt(i), o); }
  View find(String s) { List<View> o = new ArrayList<>(); all(root, o); for (View v : o) if (v instanceof TextView && ((TextView) v).getText().toString().equals(s)) return v; return null; }
  View says(String s) { List<View> o = new ArrayList<>(); all(root, o); for (View v : o) if (v.getContentDescription() != null && s.equals(v.getContentDescription().toString())) return v; return null; }
  boolean has(String s) { List<View> o = new ArrayList<>(); all(root, o); for (View v : o) if (v instanceof TextView && ((TextView) v).getText().toString().contains(s)) return true; return false; }
  void tap(String s) { View v = find(s); if (v == null) v = says(s); if (v == null) { bad++; System.out.println("WRONG nothing says " + s); return; } while (!v.hasOnClickListeners()) v = (View) v.getParent(); v.performClick(); idle(250); }
  void type(String s) { for (char c : s.toCharArray()) { String k = c == ' ' ? "space" : "" + c; if (find(k) == null) tap(find("shift") != null ? "shift" : "Shift"); if (find(k) == null) tap("CAPS"); tap(k); } }
  Prefs prefs() throws Exception { return (Prefs) get(a, MainActivity.class, "prefs"); }
  void touch(float x, float y) { long t = SystemClock.uptimeMillis(); a.onUserInteraction(); for (int e = 0; e < 2; e++) { MotionEvent m = MotionEvent.obtain(t, SystemClock.uptimeMillis(), e, x, y, 0); root.dispatchTouchEvent(m); m.recycle(); idle(60); } idle(400); }
  static Plane plane(String hex, String reg, String call, String type, String desc, double lat, double lon, int alt, int kt, int trk) throws Exception {
    return Feed.parse(("{\"ac\":[{\"hex\":\"" + hex + "\",\"r\":\"" + reg + "\",\"flight\":\"" + call + "\",\"t\":\"" + type + "\",\"desc\":\"" + desc + "\",\"ownOp\":\"\",\"lat\":" + lat + ",\"lon\":" + lon + ",\"alt_baro\":" + (alt == 0 ? "\"ground\"" : "" + alt) + ",\"gs\":" + kt + ",\"track\":" + trk + ",\"baro_rate\":0}]}").getBytes("UTF-8"), null, 0).get(0); }
  /** What was written on the panels: from the map's own list of buttons there is no text, so look at the fields. */
  Object f(String n) throws Exception { return get(map, MapView.class, n); }
  void start(int night) throws Exception {
    Application c = RuntimeEnvironment.getApplication(); TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
    Prefs p = new Prefs(c); p.setHome(37.55, -122.45, "San Francisco Bay"); p.homeZoom = 8; p.zone = "America/New_York"; p.tails.add("N123AB"); p.tails.add("N54321"); p.airports.add("KSFO"); p.dims = night != Prefs.USUAL; p.clock = night == Prefs.CLOCK; p.save();
    ActivityController<MainActivity> k = Robolectric.buildActivity(MainActivity.class).create(); a = k.get(); quiet(); k.start().resume().visible(); root = (View) get(a, MainActivity.class, "root"); quiet(); map = (MapView) get(a, MainActivity.class, "map"); tr = (Tracker) get(a, MainActivity.class, "tracker"); for (int i = 0; i < 100 && (tr.airports == null || tr.livery.book() == null); i++) { Thread.sleep(50); idle(20); } wait_(500); }
  /** A ship is heard, as the app's own answers do it: only with a new version does the map put it in its place at once, else up to ten real seconds later. */
  void heard(Ship s, double lat, double lon, float kt, float course, float bow, int status, String to, long due, long at) throws Exception { s.report(lat, lon, kt, course, bow, status, to, due, at, null); Object from = get(get(map, MapView.class, "harbor"), Harbor.class, "source"); set(from, Ships.class, "version", (Integer) get(from, Ships.class, "version") + 1); }
  /** No requests: the pretend answers are put in by hand. */
  void quiet() throws Exception { Tracker t = (Tracker) get(a, MainActivity.class, "tracker"); t.feed.setPaused(true); for (String f : new String[] {"extras", "quick", "lists", "paths", "sweeps", "tables", "reports"}) { ((java.util.concurrent.ExecutorService) get(t.feed, Feed.class, f)).shutdownNow(); set(t.feed, Feed.class, f, nobody()); } set(t.log, FlightLog.class, "nextAt", Long.MAX_VALUE / 2); ((Tiles) get(a, MainActivity.class, "tiles")).setPaused(true); ((Weather) get(a, MainActivity.class, "weather")).setPaused(true); }
  static java.util.concurrent.ExecutorService nobody() { return new java.util.concurrent.AbstractExecutorService() { public void execute(Runnable r) {} public void shutdown() {} public List<Runnable> shutdownNow() { return new ArrayList<>(); } public boolean isShutdown() { return false; } public boolean isTerminated() { return false; } public boolean awaitTermination(long t, java.util.concurrent.TimeUnit u) { return true; } }; }
  List<Plane> now = new ArrayList<>(); void report() { for (Plane p : now) p.fixAt = SystemClock.elapsedRealtime(); tr.onNearby(new ArrayList<>(now)); }

}
