package com.flightframe;
import android.view.*; import android.graphics.*;
/** Since 1.16 the chip draws the map by itself, so View.draw() no longer moves anything on it. This does both. */
class Eye {
  static MapView map(View v) { if (v instanceof MapView) return (MapView) v; if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { MapView m = map(g.getChildAt(i)); if (m != null) return m; } } return null; }
  static java.lang.reflect.Method d;
  static void draw(View v, Canvas c) { MapView m = map(v); if (m != null && m.ground != null && !m.ground.broken) try { if (d == null) { d = MapView.class.getDeclaredMethod("draw", Canvas.class, boolean.class); d.setAccessible(true); } d.invoke(m, null, true); } catch (Exception e) { throw new RuntimeException(e.getCause() == null ? e : e.getCause()); } v.draw(c); }
}
