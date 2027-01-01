package com.flightframe;

import android.os.SystemClock;
import java.util.Arrays;
import org.junit.Assert;
import org.junit.Test;

/** Aircraft switched off and on again, and the one settings page that planes and airports share. */
public class PlanesTest extends Base {
    private Plane mine, other;

    private String on() { return tr.followed == null ? tr.guest.isEmpty() ? "home" : tr.guest : tr.followed.reg; }
    private boolean near(double lat, double lon) { return Math.abs(map.centerLat() - lat) < 0.6 && Math.abs(map.centerLon() - lon) < 0.6; }
    private boolean asking() throws Exception { return !(Boolean) get(tr.feed, Feed.class, "off"); }
    private void end(String n) { System.out.println(n + ": " + (bad == 0 ? "all right" : bad + " wrong")); Assert.assertEquals(0, bad); }

    private void pass(int seconds) throws Exception {
        for (int i = 0; i < seconds * 2; i++) { idle(500); if (i % 10 == 0) report(); frame(); }
    }

    private void begin() throws Exception {
        start(0);
        prefs().autoFollow = true;
        mine = plane("a05ed9", "N123AB", "N123AB", "G280", "GULFSTREAM G280", 37.6, -122.3, 9000, 200, 60);  // With none it would count as landed after two minutes.
        other = plane("abcdef", "N1234", "N1234", "C172", "CESSNA 172", 37.5, -122.5, 3000, 90, 60);
        now.add(mine);
        now.add(other);
        report();
        pass(8);
        is("begins with the plane on the list", on(), "N123AB");
    }

    private void flip(boolean to) throws Exception {
        a.openSettings();
        idle(300);
        tap("Aircraft");
        tap(to ? "Aircraft, off" : "Aircraft, on");
        wait_(800);
        is("switched " + (to ? "on" : "off"), prefs().planes, to);
        is("saved", new Prefs(a).planes, to);
    }

    /** Followed from the list, then off: nothing of it stays, whatever still comes in, and the lists are kept. */
    @Test public void followed() throws Exception {
        begin();
        flip(false);
        a.close();
        pass(8);  // Answers that were on their way are still handed over.
        is("lets go of the plane", on(), "home");
        is("no planes", tr.planes.size(), 0);
        is("none watched", tr.watches.size(), 0);
        is("not asked for", asking(), false);
        is("the lists are kept", prefs().tails + " " + prefs().airports, "[N123AB, N54321] [KSFO]");
        mine.squawk = "7700";
        for (int i = 0; i < 3; i++) { mine.fixAt = SystemClock.elapsedRealtime(); tr.onDistress("7700", Arrays.asList(mine)); idle(41000); }
        pass(2);
        is("no emergency either", on(), "home");
        mine.squawk = "";
        flip(true);
        a.close();
        is("asked for again", asking(), true);
        pass(10);
        is("follows it again", on(), "N123AB");
        end("followed");
    }

    @Test public void card() throws Exception {
        begin();
        tr.select(other);
        pass(2);
        flip(false);
        a.close();
        pass(3);
        is("the card is closed", tr.selected, null);
        flip(true);
        a.close();
        pass(8);
        Airports.Airport den = tr.airports.named("KDEN", 37, -122);
        map.visit(den, true);
        pass(6);
        is("an airport is open", tr.open != null, true);
        flip(false);
        a.close();
        pass(3);
        is("the airport is closed", tr.open, null);
        end("card");
    }

    /** What isn't an aircraft stays as it is. */
    @Test public void ship() throws Exception {
        begin();
        prefs().ships = true;
        for (int i = 0; i < 100 && Ship.all.isEmpty(); i++) wait_(100);
        Ship s = null;
        for (Ship o : Ship.all) if (o.name.equals("Icon of the Seas")) s = o;
        s.report(24, -79, 0, 90, 90, 0, "BSNAS", 0, System.currentTimeMillis(), null);
        map.pick(s.id());
        pass(8);
        float zoom = (Float) f("zoom");
        flip(false);
        a.close();
        pass(5);
        is("still at the ship", on() + near(24, -79), s.id() + "true");
        is("the zoom too", Math.abs((Float) f("zoom") - zoom) < 0.05, true);
        end("ship");
    }

    @Test public void tour() throws Exception {
        start(0);
        flip(false);
        prefs().tour = true;
        prefs().ships = false;
        prefs().trains = false;
        prefs().launches = false;
        for (int i = 0; i < 60; i++) {
            idle(10000);
            mine = plane("a00001", "N747BC", "GTI4361", "BLCF", "", 34.8, 137, 30000, 400, 90);
            mine.fixAt = SystemClock.elapsedRealtime();
            tr.tour.found(null, Arrays.asList(mine), tr.livery, tr.rare, mine.fixAt);
            frame();
        }
        is("the tour goes to no plane", tr.followed, null);
        end("tour");
    }

    /** One page for both lists, with an undo for each that doesn't take the other's. */
    @Test public void page() throws Exception {
        start(0);
        a.openSettings();
        idle(300);
        tap("Aircraft");
        is("no tab of its own", find("Airports") == null, true);
        is("planes and airports on one page", (says("Remove N123AB") != null) + " " + (says("Remove KSFO") != null), "true true");
        is("with a place for more", (find("+  Add a tail number") != null) + " " + (find("+  Add an airport") != null), "true true");
        tap("Remove KSFO");
        is("airport removed", prefs().airports + " " + prefs().tails, "[] [N123AB, N54321]");
        tap("Undo");
        is("and back", prefs().airports + " " + prefs().tails, "[KSFO] [N123AB, N54321]");
        is("undo is gone", find("Undo") == null, true);
        tap("Remove N123AB");
        is("plane removed", prefs().airports + " " + prefs().tails, "[KSFO] [N54321]");
        tap("Undo");
        is("and back in its place", prefs().airports + " " + prefs().tails, "[KSFO] [N123AB, N54321]");
        is("undo is gone again", find("Undo") == null, true);
        tap("Remove N123AB");
        tap("Remove KSFO");
        tap("Undo");
        is("the last one comes back", prefs().airports + " " + prefs().tails, "[KSFO] [N54321]");
        flip(false);
        is("off: only the switch", (find("+  Add a tail number") == null) + " " + (find("+  Add an airport") == null) + " " + (says("Aircraft, off") != null), "true true true");
        flip(true);
        is("on: all there again", (says("Remove N54321") != null) + " " + (says("Remove KSFO") != null), "true true");
        prefs().tails.clear();
        prefs().airports.clear();
        tap("Map");
        tap("Aircraft");
        is("empty lists", has("Add a tail number and the map will follow") + " " + has("Watch an airport to see its arrivals"), "true true");
        end("page");
    }
}
