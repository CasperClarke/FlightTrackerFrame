package com.flightframe;
import java.util.*; import android.view.*; import android.widget.*; import org.junit.*;
/** Planes and airports share a page in the settings: what is added, removed and brought back stays on its own list. */
public class ListTest extends Base {
  void open() throws Exception { start(1); a.openSettings(); idle(300); frame(); }
  /** The same letters on both lists: the one that was removed comes back, not the other. */
  @Test public void lists() throws Exception { open(); Prefs p = prefs(); p.tails.clear(); p.tails.add("KSFO"); p.tails.add("N54321"); a.openSettings(); tap("Ships"); tap("Aircraft");
    is("no page of its own", find("Airports"), null); is("both on one page", (says("Remove KSFO") != null) + " " + (find("+  Add an airport") != null) + " " + (find("Landing and takeoff alerts") != null), "true true true");
    p.airports.remove("KSFO"); p.airports.add("KDEN"); tap("Ships"); tap("Aircraft"); tap("Remove KDEN"); is("airport gone", p.airports + " " + p.tails, "[] [KSFO, N54321]"); is("without one: no alerts", find("Landing and takeoff alerts"), null);
    tap("Undo"); is("airport back", p.airports + " " + p.tails, "[KDEN] [KSFO, N54321]"); is("nothing left to bring back", find("Undo"), null);
    tap("Remove KSFO"); is("plane gone", p.airports + " " + p.tails, "[KDEN] [N54321]"); tap("Undo"); is("plane back in its place", p.airports + " " + p.tails, "[KDEN] [KSFO, N54321]");
    for (String s : new String[] {"KORD", "KJFK", "KMIA"}) { tap("+  Add an airport"); type(s); tap("Add"); } is("four airports", p.airports, "[KDEN, KORD, KJFK, KMIA]"); is("no more than four", find("+  Add an airport"), null); is("back on the page", find("Landing and takeoff alerts") != null, true);
    boolean was = p.airportAlerts; tap("Landing and takeoff alerts"); is("switch", p.airportAlerts, !was); end(); }
  @Test public void empty() throws Exception { open(); Prefs p = prefs(); p.tails.clear(); p.airports.clear(); tap("Ships"); tap("Aircraft"); is("both can be added", (find("Add a tail number") != null) + " " + (find("+  Add an airport") != null), "true true");
    tap("+  Add an airport"); type("KDEN"); tap("Add"); is("added", p.airports + " " + p.tails, "[KDEN] []"); end(); }
  /** The longest page there can be: down to its last switch, and still there after a change. */
  @Test public void longest() throws Exception { open(); Prefs p = prefs(); p.tails.clear(); for (int i = 0; i < Prefs.MAX_TAILS; i++) p.tails.add("N10" + i + "AB"); p.airports.clear(); p.airports.addAll(Arrays.asList("KSFO", "KDEN", "KJFK", "KMIA")); tap("Ships"); tap("Aircraft"); frame();
    Object panel = get(a, MainActivity.class, "panel"); ScrollView s = (ScrollView) get(panel, SettingsPanel.class, "scroll"); int most = s.getChildAt(0).getHeight() - s.getHeight(); is("longer than the screen", most > 0, true); s.scrollTo(0, most); idle(100);
    View last = find("Landing and takeoff alerts"); int[] at = new int[2]; last.getLocationInWindow(at); is("its end can be reached", at[1] + last.getHeight() <= 800, true); tap("Landing and takeoff alerts"); frame(); idle(300); frame();
    is("stays down there", Math.abs(((ScrollView) get(get(a, MainActivity.class, "panel"), SettingsPanel.class, "scroll")).getScrollY() - most) < 3, true); end(); }
  void end() { System.out.println(bad == 0 ? "ALL OK" : bad + " WRONG"); Assert.assertEquals(0, bad); }
}
