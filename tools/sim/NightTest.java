package com.flightframe;
import java.util.*; import android.content.*; import android.os.*; import android.view.*; import org.junit.*; import org.robolectric.*;
/** What the frame does at night: dimming and the clock, each without the other, and the slider that says how dim. */
public class NightTest extends Base {
  /** The night began an hour ago and ends in three. */
  void night(boolean dims, boolean clock) throws Exception { Calendar c = Calendar.getInstance(); int m = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); Prefs p = prefs(); p.brightness = 1; p.dims = dims; p.clock = clock; p.nightFrom = (m + 1380) % 1440; p.nightUntil = (m + 180) % 1440; a.brightnessChanged(); idle(50); }
  String seen() throws Exception { return Math.round(a.getWindow().getAttributes().screenBrightness * 100) + (get(a, MainActivity.class, "clock") == null ? " map" : " clock"); }
  View slider() { return says("Night brightness"); }
  void finger(int what, double x) { View v = slider(); a.onUserInteraction(); long t = SystemClock.uptimeMillis(); MotionEvent m = MotionEvent.obtain(t, t, what, (float) (15 + (v.getWidth() - 30) * x), 20, 0); v.dispatchTouchEvent(m); m.recycle(); idle(150); }
  boolean bright() { return a.getWindow().getAttributes().screenBrightness > 0.6f; }

  @Test public void each() throws Exception { start(0);
    night(false, false); is("neither", seen(), "100 map"); night(true, false); is("dim, as dim as before", seen(), "6 map"); night(false, true); is("clock alone", seen(), "100 clock"); night(true, true); is("both, as before", seen(), "3 clock");
    touch(600, 400); is("a tap brings the map back", seen(), "6 map"); idle(5 * 60000 + 1000); is("and the clock later", seen(), "3 clock");
    prefs().faint = Prefs.eye(0.4f); a.brightnessChanged(); is("the clock follows the slider", seen(), "20 clock"); prefs().faint = 0; a.brightnessChanged(); is("never off", seen(), "3 clock"); touch(600, 400); is("nor the map", seen(), "3 map");
    prefs().brightness = 0.3f; prefs().faint = 1; a.brightnessChanged(); is("never brighter than by day", a.getWindow().getAttributes().screenBrightness <= Prefs.light(0.3f) + 0.001f, true); end(); }

  @Test public void sliding() throws Exception { start(0); night(true, false); a.openSettings(); tap("Frame"); frame(); is("settings are bright", bright(), true);
    finger(0, 0.5); is("shows it at once", seen(), Math.round(100 * Prefs.light(0.5f)) + " map"); finger(2, 0); is("down to the end", seen(), "3 map"); idle(20000); is("as long as it is held", seen(), "3 map"); finger(1, 0); is("a moment longer", seen(), "3 map"); idle(3000); is("bright again", bright(), true);
    is("kept", new Prefs(RuntimeEnvironment.getApplication()).faint, 0.0f); a.close(); is("in use", seen(), "3 map"); a.openSettings(); is("found again", bright(), true); tap("Frame"); frame();
    finger(0, 0.4); finger(3, 0.4); idle(3000); is("a finger taken away by a scroll", bright(), true); finger(0, 0.4); a.close(); a.openSettings(); is("closed meanwhile", bright(), true); end(); }

  @Test public void switches() throws Exception { start(1); a.openSettings(); tap("Frame"); Prefs p = prefs(); is("dim", (slider() != null) + " " + (find("Starts at") != null), "true true");
    tap("Night clock"); idle(400); is("clock too", p.dims + " " + p.clock, "true true"); tap("Dim at night"); idle(400); is("clock alone", p.dims + " " + p.clock + " " + (slider() != null) + " " + (find("Starts at") != null), "false true false true");
    Prefs q = new Prefs(RuntimeEnvironment.getApplication()); is("after a restart", q.dims + " " + q.clock, "false true"); tap("Night clock"); idle(400); is("neither", p.nights() + " " + (find("Starts at") != null), "false false"); end(); }

  /** What frames with 1.21 and before have saved. */
  @Test public void old() throws Exception { SharedPreferences s = RuntimeEnvironment.getApplication().getSharedPreferences("settings", Context.MODE_PRIVATE);
    for (int i = -1; i < 3; i++) { s.edit().clear().commit(); if (i >= 0) s.edit().putInt("night", i).commit(); Prefs p = new Prefs(RuntimeEnvironment.getApplication()); is("night " + i, p.dims + " " + p.clock + " " + Math.round(100 * Prefs.light(p.faint)), (i != 0) + " " + (i == 2) + " 6"); p.save(); is("and back for 1.21", s.getInt("night", -1), i < 0 ? 1 : i); }
    s.edit().clear().putBoolean("nightDim", false).commit(); is("older still", new Prefs(RuntimeEnvironment.getApplication()).nights(), false); end(); }

  @Test public void said() throws Exception { start(0); Commands c = (Commands) get(a.alexa(), Alexa.class, "commands"); String all = ""; for (String n : new String[] {"clock", "dim", "normal"}) { c.night(n); all += c.night() + " " + prefs().dims + " " + prefs().clock + "; "; } is("by voice", all, "Clock true true; Dim true false; Normal false false; "); end(); }
  void end() { System.out.println(bad == 0 ? "ALL OK" : bad + " WRONG"); Assert.assertEquals(0, bad); }
}
