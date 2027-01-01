package com.flightframe;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

public final class MainActivity extends Activity implements Tracker.Host, SettingsPanel.Host, MapView.Actions, Commands.Host {
    private Prefs prefs;
    private Tracker tracker;
    private Tiles tiles;
    private Weather weather, clouds;
    private World world;
    private MapView map;
    private HomeAssistant assistant;
    private Alexa alexa;
    private FrameLayout root;
    private SettingsPanel panel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable brightness = this::applyBrightness, chores = this::doChores, leave = this::leaveSettings;
    private static final long LEFT_OPEN_MS = 3 * 60000;
    private long touched = android.os.SystemClock.elapsedRealtime();

    /** Opens the map. As the home screen it has to be asked for as that, or Android starts a second one beside it. */
    static Intent opener(android.content.Context context) {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        android.content.pm.ResolveInfo now = context.getPackageManager().resolveActivity(home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        boolean ours = now != null && now.activityInfo != null && context.getPackageName().equals(now.activityInfo.packageName);
        return (ours ? home.setPackage(context.getPackageName()) : new Intent(context, MainActivity.class)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private static java.lang.ref.WeakReference<MainActivity> current = new java.lang.ref.WeakReference<>(null);

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        MainActivity other = current.get();
        if (other != null && !other.isFinishing()) other.finish();  // Never two maps at once: opened by install.ps1, say.
        current = new java.lang.ref.WeakReference<>(this);
        restartAfterCrash();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        Net.init(getApplicationContext());
        Wifi.steady(this);
        Times.load(getAssets());
        prefs = new Prefs(this);
        if (saved == null) applyExtras(getIntent());  // Else Android is bringing the map back, and they were used long ago.
        root = new FrameLayout(this) {
            /** With nothing on it Android can leave this window out, which spares the graphics chip a sixth of its work. */
            @Override public boolean gatherTransparentRegion(android.graphics.Region r) {
                boolean empty = map != null && panel == null && clock == null && map.bare();
                if (r != null) if (empty) r.set(0, 0, getWidth(), getHeight()); else r.setEmpty();  // Android's own frame around this has already taken all of it for itself.
                return !empty;
            }
        };
        build();
        if (map.ground != null) getWindow().setBackgroundDrawable(null);  // Else Android takes the whole window to be painted.
        setContentView(root);
        zoneChanged();
        if (!prefs.hasHome) map.postDelayed(this::hideBars, 500);
        handler.postDelayed(chores, 60000);
    }

    /** The map and all that feeds it, from the settings. */
    private void build() {
        tracker = new Tracker(prefs, this);
        tracker.sounds = new Sounds(this, prefs);
        tracker.feed.folder = getFilesDir();
        tracker.feed.airports(getAssets());
        tracker.log.open(new java.io.File(getFilesDir(), "flights.json"), 60 + Overnight.slot(this, false));
        tracker.ways.open(new java.io.File(getFilesDir(), "ways.txt"));
        try { tracker.rare = new Rare(getAssets().open("rare.txt"), "rare"); tracker.tour.more = new Rare(getAssets().open("tour.txt"), "tour"); } catch (java.io.IOException e) { Log.w("FlightFrame", "rare aircraft: " + e); }
        world = new World(getAssets(), () -> { if (map != null) map.refresh(); });
        tiles = new Tiles(this, () -> { if (map != null) map.refresh(); });
        weather = new Weather(false, () -> { if (map != null) map.refresh(); });
        clouds = new Weather(true, () -> { if (map != null) map.refresh(); });
        Shapes shapes = new Shapes(this, prefs);
        Log.i("FlightFrame", shapes.count() + " aircraft shapes");
        map = new MapView(this, prefs, tracker, tiles, weather, clouds, world, shapes, this);
        if (map.ground != null) root.addView(map.ground);
        root.addView(map);
        root.addView(map.crowd);
        for (View ring : map.rings) root.addView(ring);
        root.addView(map.panes);
        root.addView(map.panels);
        Commands commands = new Commands(prefs, tracker, map, this);
        assistant = new HomeAssistant(this, prefs, tracker, commands);
        assistant.start();
        alexa = new Alexa(prefs, tracker, commands);
        alexa.start();
        root.addView(map.scene);
        map.space.source.folder = getFilesDir();
        map.harbor.source.folder = getFilesDir();
    }

    private void stop() {
        assistant.stop();
        alexa.stop();
        tracker.sounds.stop();
        tracker.feed.close();
        tracker.log.close();
        tiles.close();
        weather.close();
        clouds.close();
        world.close();
        if (tracker.livery != null) tracker.livery.close();
        if (map != null) { map.harbor.art.close(); map.painter.close(); }
    }

    /** Back to the welcome, as on the first day. The version and the liveries stay, and without wifiToo the saved pictures of the map. */
    @Override public void startOver(boolean wifiToo) {
        close();
        assistant.leave();
        alexa.leave();
        stop();
        tracker.log.forget();
        tracker.ways.forget();
        tiles.trim(true);  // Makes room for the new ones.
        weather.trim(true);
        clouds.trim(true);
        world.trim();
        root.removeAllViews();
        prefs.reset();
        if (wifiToo) {  // The map would show where it has been.
            Tiles.forget(this, () -> tell("Some saved maps couldn't be deleted. Clear this app's cache in Android settings"));
            Networks.forgetAll(this, kept -> { if (kept > 0) tell("The Wi-Fi couldn't be forgotten. Remove it in Android settings"); });
        }
        prefs = new Prefs(this);
        build();
        rest();
        applyBrightness();
        Log.i("FlightFrame", "started over");
    }

    private void tell(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); }

    /** Every minute, also while another app is in front. */
    private void doChores() {
        Wireless.tick();
        Wifi.steady(this);
        Networks.rescue(this);
        zoneChanged();
        boolean idle = panel == null && android.os.SystemClock.elapsedRealtime() - touched > 10 * 60000;
        if (prefs.autoUpdate) Updates.tick(this, idle);
        if (prefs.autoUpdate && tracker.livery != null) tracker.livery.tick(idle);
        Plans.quiet = idle && !Updates.busy() && !LiveryFile.busy();
        map.letGo();
        handler.postDelayed(chores, 60000);
    }

    @Override public void onUserInteraction() {
        touched = android.os.SystemClock.elapsedRealtime();
        if (clock == null) wokenAt = touched;
        if (panel != null) { awaitLeaving(); map.busy(); }
    }

    /** Settings left open would keep the map standing still, and updates waiting. */
    private void awaitLeaving() { handler.removeCallbacks(leave); handler.postDelayed(leave, LEFT_OPEN_MS); }

    private void leaveSettings() {
        if (panel == null) return;
        if (prefs.hasHome && !Updates.busy()) close(); else awaitLeaving();
    }

    /** Lets install.ps1 set things up from a computer: --es home "41.97,-87.90,Chicago" --es watch "N14544,N123AB" --es airports "ORD,MDW". */
    private boolean applyExtras(Intent intent) {
        if (intent.getBooleanExtra("release", false)) Admin.release(this);  // install.ps1 -Undo
        String home = intent.getStringExtra("home"), watch = intent.getStringExtra("watch"), airports = intent.getStringExtra("airports");
        if (home != null) {
            String[] p = home.split(",", 3);
            try {
                double lat = Double.parseDouble(p[0].trim()), lon = Double.parseDouble(p[1].trim());
                if (Math.abs(lat) <= 85 && Math.abs(lon) <= 180) prefs.setHome(lat, lon, p.length > 2 ? p[2].trim() : p[0].trim() + ", " + p[1].trim());
            } catch (RuntimeException e) {
                Log.w("FlightFrame", "bad home: " + home);
            }
        }
        if (watch != null) {
            prefs.tails.clear();
            for (String t : watch.split(",")) {
                String tail = Prefs.cleanTail(t);
                if (tail != null && !prefs.watches(tail) && prefs.tails.size() < Prefs.MAX_TAILS) prefs.tails.add(tail);
            }
            prefs.save();
        }
        if (airports != null) {
            prefs.airports.clear();
            for (String a : airports.toUpperCase(java.util.Locale.US).split(",")) {
                if (a.trim().matches("[A-Z0-9]{3,4}") && prefs.airports.size() < Prefs.MAX_AIRPORTS) prefs.airports.add(a.trim());
            }
            prefs.save();
        }
        return home != null || watch != null || airports != null;
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (applyExtras(intent)) {
            tracker.tailsChanged();
            tracker.airportsChanged();
            map.goHome(true);
            zoneChanged();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        rest();
        wayBack(false);
        brightness.run();
    }

    @Override protected void onStop() {
        started = false;
        rest();
        handler.removeCallbacks(brightness);
        wayBack(true);
        super.onStop();
    }

    private boolean started;
    private NightClock clock;  // Over the map during the night hours, or null.
    private static final long AWAKE_MS = 5 * 60000;
    private long wokenAt = -AWAKE_MS;

    /** Nothing is asked for while the map can't be seen. */
    private void rest() {
        boolean none = !started || clock != null;
        tracker.setPaused(none);
        tracker.sounds.shown(!none);
        tracker.feed.setPaused(none);
        tiles.setPaused(none);
        weather.setPaused(none);
        clouds.setPaused(none);
        if (map.ground != null) if (started) map.ground.onResume(); else map.ground.onPause();
    }

    /** Puts the clock over the map or takes it away. A map that isn't seen isn't drawn, so nothing runs behind the clock. */
    private void showClock(boolean on) {
        if (on == (clock != null)) return;
        if (on) root.addView(clock = new NightClock(this, prefs, () -> { wokenAt = android.os.SystemClock.elapsedRealtime(); applyBrightness(); }));
        else { root.removeView(clock); clock = null; }
        map.setVisibility(on ? View.INVISIBLE : View.VISIBLE);
        if (map.ground != null) map.ground.setVisibility(map.getVisibility());
        for (View v : new View[] {map.panes, map.panels}) v.setVisibility(on ? View.INVISIBLE : View.VISIBLE);
        if (on) { map.crowd.setVisibility(View.INVISIBLE); map.scene.setVisibility(View.INVISIBLE); for (View ring : map.rings) ring.setVisibility(View.INVISIBLE); }
        else map.awake();
        rest();
    }

    /** Giving some back in time keeps Android from closing the app. */
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level < TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_UI_HIDDEN || map == null) return;
        boolean away = level >= TRIM_MEMORY_BACKGROUND;
        Log.i("FlightFrame", "short of memory: " + level);
        tiles.trim(away);
        weather.trim(away);
        clouds.trim(away);
        map.trim();
        if (away) world.trim();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(chores);
        handler.removeCallbacks(leave);
        if (panel != null) panel.closed();
        stop();
        wayBack(false);
        super.onDestroy();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) hideBars();
    }

    private void hideBars() {
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private android.widget.TextView back;

    /**
     * A button over other apps that leads back to the map. Many frames have no Back or Home button at all, so without it
     * the frame's settings are a dead end. Needs "draw over other apps", which install.ps1 grants.
     */
    private void wayBack(boolean show) {
        WindowManager windows = getWindowManager();
        if (back != null) { try { windows.removeViewImmediate(back); } catch (RuntimeException e) { Log.w("FlightFrame", "button: " + e); } back = null; }
        if (!show || isFinishing() || isChangingConfigurations() || !android.provider.Settings.canDrawOverlays(this)) return;
        float u = Math.min(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels) / 800f;
        back = new android.widget.TextView(getApplicationContext());
        back.setText("Map");
        back.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 20 * u);
        back.setTextColor(0xffffffff);
        back.setTypeface(android.graphics.Typeface.createFromAsset(getAssets(), "Figtree-Medium.ttf"));
        back.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xe61a2022);
        d.setCornerRadius(28 * u);
        d.setStroke(Math.max(1, Math.round(1.3f * u)), 0x66ffffff);
        back.setBackground(d);
        back.setOnClickListener(v ->  // Asking for the home screen isn't enough: the photo app counts as one too, and stays in front.
                ((android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE)).moveTaskToFront(getTaskId(), 0));
        WindowManager.LayoutParams at = new WindowManager.LayoutParams(Math.round(96 * u), Math.round(56 * u),
                android.os.Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, android.graphics.PixelFormat.TRANSLUCENT);
        at.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.START;
        at.x = at.y = Math.round(24 * u);
        try { windows.addView(back, at); } catch (RuntimeException e) { back = null; Log.w("FlightFrame", "button: " + e); }
    }

    private void applyBrightness() {
        long now = android.os.SystemClock.elapsedRealtime();
        boolean night = prefs.nights() && prefs.atNight() && panel == null, clocked = night && prefs.clock, trying = panel != null && now < tryUntil;
        // Not before there is a place, nor while the frame doesn't know the time.
        showClock(clocked && prefs.hasHome && !Updates.settling() && now - wokenAt >= AWAKE_MS && !tracker.sounds.wanted() && System.currentTimeMillis() > 1735689600000L);
        if (map.dim != night) { map.dim = night; map.refresh(); }
        float day = prefs.brightness < 0 ? Prefs.eye(system()) : prefs.brightness, dimmed = prefs.dimmed(day, System.currentTimeMillis(), panel == null);
        if (trying) dimmed = Math.min(day, prefs.faint);
        float want = dimmed < day || prefs.brightness >= 0 ? Prefs.light(dimmed) : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        if (clock != null && prefs.dims) want = Math.max(Prefs.light(0), (want < 0 ? system() : want) / 2);  // Its digits are easier to see than a map.
        if (prefs.brightness < 0 && want > 0) want = Math.min(want, system());
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        if (Math.round(lp.screenBrightness * 255) != Math.round(want * 255)) { lp.screenBrightness = want; getWindow().setAttributes(lp); }  // The screen has no finer steps.
        handler.removeCallbacks(brightness);
        // As the minute begins, and often enough in between that a fade shows no steps.
        long minute = 60000 - System.currentTimeMillis() % 60000 + 100, wait = clock != null ? minute : Math.min(minute, FADE_MS);
        if (trying) wait = Math.min(wait, tryUntil - now + 50);
        handler.postDelayed(brightness, clock == null && clocked && now - wokenAt < AWAKE_MS ? Math.min(wait, AWAKE_MS - (now - wokenAt) + 50) : wait);
    }

    private static final long FADE_MS = 10000;
    private long tryUntil;  // Until then the settings are as dim as the night will be.

    /** The frame's own setting, from 0 to 1. */
    private float system() { return Math.max(1, Math.min(255, android.provider.Settings.System.getInt(getContentResolver(), android.provider.Settings.System.SCREEN_BRIGHTNESS, 255))) / 255f; }

    /** A wall display has nobody to reopen it, so it reopens itself. */
    private void restartAfterCrash() {
        final android.content.Context app = getApplicationContext();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                Log.e("FlightFrame", "crashed", error);
                Ground.crashed(app, thread, error);
                PendingIntent again = PendingIntent.getActivity(app, 0, opener(app),
                        PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE);
                AlarmManager alarms = (AlarmManager) app.getSystemService(ALARM_SERVICE);
                alarms.set(AlarmManager.RTC, System.currentTimeMillis() + 5000, again);
            } finally {
                // Not handed on to Android: its "has stopped" box keeps the crashed app on the screen until someone taps it.
                android.os.Process.killProcess(android.os.Process.myPid());
                System.exit(10);
            }
        });
    }

    @Override public void onBackPressed() {
        if (panel == null) return;  // Nothing behind the map to go back to.
        if (!panel.back()) close();
    }

    // Tracker
    @Override public void onFollowChanged() { if (map != null) map.followChanged(); }
    @Override public boolean onRest(Airports.Airport a) { return map != null && map.rest(a); }
    @Override public void onMakeRoom() { if (map != null) map.visit(null, false); }
    @Override public void onClosed() { if (map != null) map.linger(); }
    @Override public void onAirportNews(Airports.Airport a, String title, String detail) { if (map != null) map.news(a, title, detail); }
    @Override public void onMessage(String title, String detail, boolean important) { if (map != null) map.message(title, detail, important); }
    @Override public boolean onReading() { return map != null && map.reading(); }
    @Override public boolean onRare(Plane p, String title, String detail) { return map != null && map.rare(p, title, detail); }

    @Override public boolean onDim() { return map != null && map.dim; }
    @Override public boolean onBusy() { return map == null || map.busyNow(); }

    // Commands from elsewhere
    @Override public void told() { settingsChanged(); if (panel != null) panel.told(); }
    @Override public void wake() { if (clock != null) { wokenAt = android.os.SystemClock.elapsedRealtime(); applyBrightness(); } }
    @Override public float systemBrightness() { return Prefs.eye(system()); }
    @Override public HomeAssistant assistant() { return assistant; }
    @Override public Alexa alexa() { return alexa; }
    @Override public Sounds sounds() { return tracker.sounds; }

    // Settings
    @Override public void openSettings() { open(SettingsPanel.WATCHING); }
    @Override public void openWatching() { open(SettingsPanel.WATCHING); }

    @Override public void openSearch() { open(SettingsPanel.FIND); }

    @Override public void openWifi() { open(SettingsPanel.WIFI); }

    private void open(int tab) {
        if (panel != null) return;
        panel = new SettingsPanel(this, prefs, tab, map.glass, map.tint(), this);
        root.addView(panel);
        map.onGlass(panel::glassChanged);
        applyBrightness();
        awaitLeaving();
    }
    @Override public void close() {
        if (panel != null) { panel.closed(); root.removeView(panel); }
        panel = null;
        tryUntil = 0;
        handler.removeCallbacks(leave);
        Updates.watch(null);
        map.onGlass(null);
        applyBrightness();
    }
    @Override public void brightnessChanged() { applyBrightness(); }
    /** Shows the night's brightness while a finger sets it and a moment longer. Otherwise the settings are as bright as by day, so that they can always be read. */
    @Override public void tryNight(boolean held) { tryUntil = android.os.SystemClock.elapsedRealtime() + (held ? 60000 : 2500); applyBrightness(); }
    @Override public void homeChanged() { map.goHome(false); zoneChanged(); }
    @Override public void zoneChanged() { Zones.tick(this, prefs, () -> { map.refresh(); if (clock != null) clock.invalidate(); if (panel != null) panel.zoneChanged(); }); }
    @Override public void tailsChanged() { tracker.tailsChanged(); }
    @Override public void airportsChanged() { tracker.airportsChanged(); }
    @Override public boolean airportsReady() { return tracker.airports != null; }
    @Override public Airports.Airport airport(String typed) { return tracker.airports == null ? null : tracker.airports.named(typed, prefs.homeLat, prefs.homeLon); }
    @Override public void settingsChanged() { tracker.aircraft(); map.refresh(); map.panels.invalidate(); }
    @Override public boolean inTheAir(Plane p) { return tracker.inTheAir(p); }
    @Override public void homeZoomChanged() { map.previewHome(); }
    @Override public String tailState(String tail) {
        for (Tracker.Watch w : tracker.watches) if (w.tail.equals(tail)) {
            String lands = tracker.lands(w);
            return w.shows() ? w.state(tracker.followed, tracker.airports) + (lands.isEmpty() ? "" : ", l" + lands.substring(1)) : tracker.parked(w, false);
        }
        return "";
    }
    @Override public Livery livery() { return tracker.livery; }
    @Override public void santa() { map.practice(); }
    @Override public void drill() { map.drill(); }
    @Override public void space(String word) { map.rehearse(word); }
    @Override public Space space() { return map.space; }
    @Override public Railway railway() { return map.railway; }
    @Override public Permit permit() { return map.subway.permit; }
    @Override public void terms(final SettingsPanel.Terms then) {
        tracker.feed.askTrains(() -> {
            String s = null;
            try { s = Permit.terms(new String(Net.small(Permit.TERMS), "UTF-8")); } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("FlightFrame", "terms: " + e); }
            final String text = s;
            map.post(() -> then.are(text));
        });
    }
    @Override public void train(String id) { map.railway.open(id); map.panels.invalidate(); }
    @Override public void ship(Ship s) { map.harbor.open(s.id()); map.panels.invalidate(); }
    @Override public void port(Ship.Port p) { map.pick(p.id); map.panels.invalidate(); }
    @Override public String portState(Ship.Port p) { return map.harbor.state(p); }
    @Override public String watchedPort(Ship.Port p) { String s = map.harbor.state(p); return s.isEmpty() ? map.harbor.busy(p) : s; }
    @Override public String shipState(Ship s) { return map.harbor.state(s, true); }
    @Override public void watch(Trip t, Plane p) { tracker.add(t, p); }
    @Override public void goTo(String tail, Plane p) { tracker.goTo(tail, p); }
    @Override public void unwatch(Trip t) { tracker.remove(t); }
}
