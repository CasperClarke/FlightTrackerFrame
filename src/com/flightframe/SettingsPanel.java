package com.flightframe;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Settings, drawn over the map. It has its own on-screen keyboard because some photo frames ship without one.
 */
final class SettingsPanel extends FrameLayout {
    interface Host {
        void homeChanged();
        void brightnessChanged();
        void homeZoomChanged();
        void tailsChanged();
        void settingsChanged();
        void airportsChanged();
        boolean airportsReady();
        /** The airport with this code, or null. */
        Airports.Airport airport(String typed);
        /** What a watched tail is doing, in a few words. */
        String tailState(String tail);
        void close();
    }

    private interface Submit { void run(String text); }

    private static final int TEXT = 0xffffffff, SOFT = 0xffd3d9d8, INK = 0xff0a1410, WARN = 0xffffc070;
    static final int WATCHING = 0, AIRPORTS = 1, MAP = 2, FRAME = 3;
    private final int accent, pressedAccent;  // The highlight color the map has just now.
    private final Activity activity;
    private final Prefs prefs;
    private final Host host;
    private final Typeface regular, medium;
    private final float unit;
    private final LinearLayout box;
    private final View back;  // The glass behind the box.
    private static final int EDGE = 18;  // Room around it for its shadow.
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView field, note;
    private LinearLayout results;
    private int tab;
    private String removed;  // The tail just removed, while it can still be brought back.
    private int removedAt;   // Where it was: the order is the priority.
    private String typed = "", hint = "";
    private int caret;  // Where in typed the next letter goes.
    private int search;  // Goes up with each search, so late answers to old ones are ignored.
    private boolean typing;

    SettingsPanel(Activity activity, Prefs prefs, int tab, final Glass glass, int accent, Host host) {
        super(activity);
        this.accent = accent;
        pressedAccent = accent == 0xffffffff ? 0xffc9d0ce : (Integer) new android.animation.ArgbEvaluator().evaluate(0.4f, accent, 0xffffffff);
        this.tab = tab;
        this.activity = activity; this.prefs = prefs; this.host = host;
        regular = Typeface.createFromAsset(activity.getAssets(), "Figtree-Regular.ttf");
        medium = Typeface.createFromAsset(activity.getAssets(), "Figtree-Medium.ttf");
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(m);
        unit = Math.min(m.widthPixels, m.heightPixels) / 800f;
        setBackgroundColor(0x40000000);
        setOnClickListener(v -> { if (!typing) host.close(); });  // A stray tap beside the keyboard loses nothing.
        box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(30), px(26), px(30), px(30));
        // Made by the graphics chip and kept as a finished picture. Laying it down in memory instead took a weak frame
        // longer than the rest of the page, each time a page of another height came up.
        back = new View(activity) {
            private final android.graphics.Paint shade = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.RectF area = new android.graphics.RectF();
            @Override protected void onDraw(android.graphics.Canvas c) {
                int edge = px(EDGE);
                c.translate(edge, edge);
                area.set(0, 0, getWidth() - 2 * edge, getHeight() - 2 * edge);
                glass.panel(c, area, 36 * unit, box.getLeft(), box.getTop(), unit);
                shade.setColor(0x40000000);  // More to read here than on the map.
                c.drawRoundRect(area, 36 * unit, 36 * unit, shade);
            }
        };
        back.setLayerType(LAYER_TYPE_HARDWARE, null);
        addView(back, new LayoutParams(0, 0));
        box.setClickable(true);
        // Hung from a fixed height, so the tabs stay put when a page is longer or shorter.
        LayoutParams place = new LayoutParams(px(740), LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        place.topMargin = px(m.heightPixels > m.widthPixels ? 170 : 28);
        addView(box, place);
        if (prefs.hasHome) showMain(); else showHome();
    }

    /** The map behind has changed. */
    void glassChanged() { back.invalidate(); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int edge = px(EDGE);
        back.layout(box.getLeft() - edge, box.getTop() - edge, box.getRight() + edge, box.getBottom() + edge);
    }

    private int px(float v) { return Math.round(v * unit); }

    private GradientDrawable round(int color, float radius, int edge) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius * unit);
        if (edge != 0) d.setStroke(Math.max(1, px(1)), edge);
        return d;
    }

    private TextView label(String s, float size, int color, Typeface face) {
        TextView t = new TextView(activity);
        t.setText(s);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * unit);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    /** A rounded shape that lights up while touched. */
    private StateListDrawable touchable(int color, int down, float radius) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[] {android.R.attr.state_pressed}, round(down, radius, 0));
        d.addState(new int[0], round(color, radius, 0));
        return d;
    }

    private TextView button(String s, boolean strong, OnClickListener action) {
        TextView t = label(s, 18, strong ? INK : TEXT, medium);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine();
        t.setMinHeight(px(50));
        t.setPadding(px(22), 0, px(22), 0);
        t.setBackground(strong ? touchable(accent, pressedAccent, 25) : touchable(0x33ffffff, 0x66ffffff, 25));
        t.setOnClickListener(action);
        return t;
    }

    /** Back: from the keyboard to the settings list, and from the list to the map. */
    boolean back() {
        if (typing && prefs.hasHome) { showMain(); return true; }
        return false;
    }

    private void header(String title, String action, OnClickListener onAction) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label(title, 27, Color.WHITE, medium), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (action != null) row.addView(button(action, false, onAction));
        box.addView(row);
    }

    // ------------------------------------------------------------ the three pages

    private void showMain() {
        typing = false;
        search++;
        box.removeAllViews();
        header("Settings", "Done", v -> host.close());
        segments(box, new String[] {"Aircraft", "Airports", "Map", "Frame"}, tab, 22, i -> { tab = i; removed = null; showMain(); });
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        box.addView(page);
        if (tab == WATCHING) watchingPage(page); else if (tab == AIRPORTS) airportsPage(page); else if (tab == MAP) mapPage(page); else framePage(page);
    }

    private void watchingPage(LinearLayout page) {
        int n = prefs.tails.size();
        if (n == 0) {
            LinearLayout empty = group(page);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(px(24), px(34), px(24), px(34));
            empty.addView(label("No tail numbers yet", 22, TEXT, medium));
            TextView t = label("Add an aircraft, and the map will follow it whenever it flies.", 17, SOFT, regular);
            t.setPadding(0, px(6), 0, px(20));
            empty.addView(t);
            empty.addView(button("Add a tail number", true, v -> showTail()));
        } else {
            for (int i = 0; i < n; i += 2) {
                LinearLayout line = new LinearLayout(activity);
                line.addView(tail(i), cell(false));
                line.addView(i + 1 < n ? tail(i + 1) : n < Prefs.MAX_TAILS ? add("+  Add a tail number", this::showTail) : new View(activity), cell(true));
                page.addView(line, spaced(i == 0 ? 0 : 10));
            }
            if (n % 2 == 0 && n < Prefs.MAX_TAILS) {
                LinearLayout line = new LinearLayout(activity);
                line.addView(add("+  Add a tail number", this::showTail), cell(false));
                line.addView(new View(activity), cell(true));
                page.addView(line, spaced(10));
            }
        }
        if (removed != null) {
            final String tail = removed;
            undo(page, tail, () -> {
                if (!prefs.watches(tail) && prefs.tails.size() < Prefs.MAX_TAILS) prefs.tails.add(Math.min(removedAt, prefs.tails.size()), tail);
                prefs.save();
                host.tailsChanged();
            });
        }
        LinearLayout g = group(page);
        toggle(g, "Follow automatically", n > 1 ? "With several in the air, the lowest number comes first" : "Move the map when a watched aircraft is flying", prefs.autoFollow, true, () -> prefs.autoFollow = !prefs.autoFollow);
        if (prefs.autoFollow) toggle(g, "Only near home", "Within " + prefs.distance(Tracker.NEAR_KM), prefs.nearOnly, () -> prefs.nearOnly = !prefs.nearOnly);
    }

    private void undo(LinearLayout page, String name, final Runnable bring) {
        LinearLayout line = new LinearLayout(activity);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(label(name + " removed", 17, SOFT, regular), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        line.addView(button("Undo", false, v -> { removed = null; bring.run(); showMain(); }));
        page.addView(line, spaced(10));
    }

    private void airportsPage(LinearLayout page) {
        int n = prefs.airports.size();
        if (n == 0) {
            LinearLayout empty = group(page);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(px(24), px(34), px(24), px(34));
            empty.addView(label("No airports yet", 22, TEXT, medium));
            TextView t = label("Add one, or tap any airport on the map, to see what is landing and leaving.", 17, SOFT, regular);
            t.setPadding(0, px(6), 0, px(20));
            empty.addView(t);
            empty.addView(button("Add an airport", true, v -> showAirport()));
        }
        for (int i = 0; i < n || (i == n && n > 0 && n < Prefs.MAX_AIRPORTS); i += 2) {
            LinearLayout line = new LinearLayout(activity);
            for (int j = i; j < i + 2; j++) {
                line.addView(j < n ? airport(prefs.airports.get(j)) : j == n && n < Prefs.MAX_AIRPORTS ? add("+  Add an airport", this::showAirport) : new View(activity), cell(j > i));
            }
            page.addView(line, spaced(i == 0 ? 0 : 10));
        }
        if (removed != null) {
            final String code = removed;
            Airports.Airport a = host.airport(code);
            undo(page, a == null ? code : a.shown(), () -> {
                if (!prefs.airports.contains(code) && prefs.airports.size() < Prefs.MAX_AIRPORTS) prefs.airports.add(code);
                prefs.save();
                host.airportsChanged();
            });
        }
        if (n > 0) toggle(group(page), "Notify on the map", "When a plane is landing or has just left", prefs.airportAlerts, () -> prefs.airportAlerts = !prefs.airportAlerts);
    }

    private View airport(final String code) {
        Airports.Airport a = host.airport(code);
        return chip(a == null ? code : a.shown(), a == null ? "" : a.place, () -> {
            prefs.airports.remove(code);
            prefs.save();
            removed = code;
            host.airportsChanged();
        });
    }

    private LinearLayout.LayoutParams cell(boolean second) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(66), 1);
        lp.leftMargin = second ? px(10) : 0;
        return lp;
    }

    private LinearLayout.LayoutParams spaced(float top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(top);
        return lp;
    }

    /** The list is in order of priority, so each one but the first can be moved up. */
    private View tail(final int at) {
        final String tail = prefs.tails.get(at);
        boolean several = prefs.tails.size() > 1;
        LinearLayout t = chip(several ? at + 1 + ".  " + tail : tail, host.tailState(tail), () -> {
            prefs.tails.remove(tail);
            prefs.save();
            removed = tail;
            removedAt = at;
            host.tailsChanged();
        });
        if (at > 0) t.addView(small("\u2191", "Move " + tail + " up", () -> {
            java.util.Collections.swap(prefs.tails, at, at - 1);
            prefs.save();
            removed = null;
            host.tailsChanged();
        }), 1, new LinearLayout.LayoutParams(px(50), px(50)));
        return t;
    }

    private LinearLayout chip(String name, String detail, final Runnable remove) {
        LinearLayout t = new LinearLayout(activity);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(20), 0, px(8), 0);
        t.setBackground(round(0x1fffffff, 22, 0));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(label(name, 20, TEXT, medium));
        TextView d = label(detail, 14, SOFT, regular);
        d.setSingleLine();
        d.setEllipsize(TextUtils.TruncateAt.END);
        words.addView(d);
        t.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        t.addView(small("\u2715", "Remove " + name, remove), new LinearLayout.LayoutParams(px(50), px(50)));
        return t;
    }

    private TextView small(String sign, String says, final Runnable action) {
        TextView x = label(sign, 18, SOFT, regular);
        x.setGravity(Gravity.CENTER);
        x.setContentDescription(says);
        x.setBackground(touchable(0, 0x4dffffff, 25));
        x.setOnClickListener(v -> { action.run(); showMain(); });
        return x;
    }

    private View add(String words, final Runnable action) {
        TextView t = label(words, 18, TEXT, medium);
        t.setGravity(Gravity.CENTER);
        t.setBackground(touchable(0x33ffffff, 0x66ffffff, 22));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    private void mapPage(LinearLayout page) {
        LinearLayout g = group(page);
        row(g, "Home", prefs.homeName).addView(button("Change", false, v -> showHome()));

        final TextView size = label(across(), 17, TEXT, medium);
        size.setGravity(Gravity.CENTER);
        LinearLayout step = row(g, "Home view", "How much of the map shows at rest");
        step.addView(round("\u2212", v -> zoomHome(-0.5f, size)));
        step.addView(size, new LinearLayout.LayoutParams(px(130), ViewGroup.LayoutParams.WRAP_CONTENT));
        step.addView(round("+", v -> zoomHome(0.5f, size)));

        toggle(g, "Night map", "City lights wherever the sun has set", prefs.nightMap, () -> prefs.nightMap = !prefs.nightMap);
        toggle(g, "Weather", "Rain, snow and storms, where there is radar", prefs.weather, () -> prefs.weather = !prefs.weather);

        LinearLayout look = row(g, "Aircraft", new String[] {"In their paint, with altitude around the edge", "In their paint only", "One color each, by altitude"}[prefs.look]);
        LinearLayout looks = new LinearLayout(activity);
        segments(looks, new String[] {"Edge", "Paint", "Classic"}, prefs.look, 0, i -> { prefs.look = i; changed(); });
        look.addView(looks, new LinearLayout.LayoutParams(px(290), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout units = row(g, "Units", null);
        LinearLayout pick = new LinearLayout(activity);
        segments(pick, new String[] {"Miles", "Kilometers"}, prefs.miles ? 0 : 1, 0, i -> { prefs.miles = i == 0; changed(); });
        units.addView(pick, new LinearLayout.LayoutParams(px(290), ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private String across() {
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(m);
        return prefs.distance(Geo.kmPerPx(prefs.homeLat, prefs.homeZoom) * m.widthPixels / unit) + " wide";
    }

    private void zoomHome(float by, TextView size) {
        prefs.homeZoom = Math.max(5, Math.min(12, Math.round((prefs.homeZoom + by) * 2) / 2f));
        prefs.save();
        size.setText(across());
        host.homeZoomChanged();
    }

    private View round(String s, OnClickListener action) {
        TextView t = label(s, 26, TEXT, regular);
        t.setGravity(Gravity.CENTER);
        t.setBackground(touchable(0x33ffffff, 0x66ffffff, 25));
        t.setContentDescription(s.equals("+") ? "Closer" : "Wider");
        t.setOnClickListener(action);
        t.setLayoutParams(new LinearLayout.LayoutParams(px(50), px(50)));
        return t;
    }

    private void framePage(LinearLayout page) {
        LinearLayout g = group(page);
        row(g, "Brightness", null).addView(new Slider(), new LinearLayout.LayoutParams(px(330), px(60)));
        toggle(g, "Dim at night", "Lower brightness from 10 PM to 7 AM", prefs.nightDim, () -> prefs.nightDim = !prefs.nightDim);
        row(g, "Wi-Fi and system", "The frame's own settings").addView(button("Open", false, v -> {
            try {
                activity.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
            } catch (RuntimeException e) {
                android.widget.Toast.makeText(activity, "This frame has no settings app", android.widget.Toast.LENGTH_LONG).show();
            }
        }));

        LinearLayout u = group(page);
        LinearLayout version = row(u, "Version " + Updates.version(activity), Updates.detail(activity));
        if (!Updates.busy()) version.addView(button(Updates.ready() != null ? "Install" : "Check", Updates.ready() != null, v -> Updates.press(activity)));
        Updates.watch(() -> { if (tab == FRAME && !typing) showMain(); });
        if (Admin.owner(activity)) toggle(u, "Update by itself", "Overnight, while nobody is using it", prefs.autoUpdate, () -> prefs.autoUpdate = !prefs.autoUpdate);
        final boolean on = Wireless.on();
        toggle(u, "Wireless debugging", Wireless.detail(), on, true, () -> {
            if (!Wireless.set(!on)) android.widget.Toast.makeText(activity, "This frame doesn't allow it", android.widget.Toast.LENGTH_LONG).show();
        });
    }

    private void changed() { prefs.save(); host.settingsChanged(); showMain(); }

    private interface Pick { void run(int index); }

    /** A row of choices with the current one filled in. */
    private void segments(LinearLayout into, String[] names, int current, float top, final Pick pick) {
        LinearLayout bar = new LinearLayout(activity);
        bar.setPadding(px(4), px(4), px(4), px(4));
        bar.setBackground(round(0x26ffffff, 27, 0));
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView t = label(names[i], 18, i == current ? INK : TEXT, medium);
            t.setGravity(Gravity.CENTER);
            t.setBackground(i == current ? round(accent, 23, 0) : touchable(0, 0x33ffffff, 23));
            t.setOnClickListener(v -> { if (index != current) pick.run(index); });
            bar.addView(t, new LinearLayout.LayoutParams(0, px(46), 1));
        }
        LinearLayout.LayoutParams lp = spaced(top);
        lp.bottomMargin = px(top == 0 ? 0 : 20);
        into.addView(bar, lp);
    }

    /** A rounded block that holds related rows. */
    private LinearLayout group(LinearLayout page) {
        LinearLayout g = new LinearLayout(activity);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(round(0x1fffffff, 22, 0));
        g.setPadding(px(22), px(4), px(14), px(4));
        page.addView(g, spaced(page.getChildCount() == 0 ? 0 : 16));
        return g;
    }

    private LinearLayout row(LinearLayout group, String title, String detail) {
        if (group.getChildCount() > 0) {
            View rule = new View(activity);
            rule.setBackgroundColor(0x26ffffff);
            group.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, px(1))));
        }
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(78));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(0, 0, px(14), 0);
        words.addView(label(title, 20, TEXT, medium));
        if (detail != null && !detail.isEmpty()) {
            TextView d = label(detail, 16, SOFT, regular);
            d.setSingleLine();
            d.setEllipsize(TextUtils.TruncateAt.END);
            words.addView(d);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        group.addView(row);
        return row;
    }

    private void toggle(LinearLayout group, String title, String detail, boolean on, Runnable flip) { toggle(group, title, detail, on, false, flip); }

    /** With remake, the rest of the page depends on it and is put together again. */
    private void toggle(LinearLayout group, String title, String detail, boolean on, boolean remake, Runnable flip) {
        LinearLayout row = row(group, title, detail);
        final Switch s = new Switch(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(62), px(36));
        lp.rightMargin = px(8);
        row.addView(s, lp);
        row.setContentDescription(title + (on ? ", on" : ", off"));
        final boolean[] now = {on};
        row.setOnClickListener(v -> {
            row.setClickable(false);
            s.slide(() -> {
                flip.run();
                if (remake || !row.isAttachedToWindow()) { changed(); return; }  // Or the page was put together meanwhile, with the old setting.
                prefs.save();
                host.settingsChanged();
                now[0] = !now[0];
                row.setContentDescription(title + (now[0] ? ", on" : ", off"));
                row.setClickable(true);
            });
        });
    }

    /** The screen's brightness. The app has its own because Android's crashes on some frames. */
    private final class Slider extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private float at;
        private long setAt;

        Slider() {
            super(activity);
            at = prefs.brightness;
            if (at < 0) at = (float) Math.sqrt(android.provider.Settings.System.getInt(activity.getContentResolver(), android.provider.Settings.System.SCREEN_BRIGHTNESS, 255) / 255f);
            at = Math.min(1, at);
            setContentDescription("Brightness");
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            int what = e.getActionMasked();
            if (what == android.view.MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (what == android.view.MotionEvent.ACTION_CANCEL) { prefs.save(); return true; }
            float r = px(15);
            at = Math.max(0, Math.min(1, (e.getX() - r) / (getWidth() - 2 * r)));
            prefs.brightness = at;
            // Android lays out the whole window again for each change, which is too much for every step of a finger.
            if (what != android.view.MotionEvent.ACTION_MOVE || android.os.SystemClock.uptimeMillis() - setAt > 120) {
                setAt = android.os.SystemClock.uptimeMillis();
                host.brightnessChanged();
            }
            invalidate();
            if (what == android.view.MotionEvent.ACTION_UP) prefs.save();
            return true;
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float r = px(15), y = getHeight() / 2f, x = r + (getWidth() - 2 * r) * at, half = px(4);
            paint.setColor(0x40ffffff);
            c.drawRoundRect(r - half, y - half, getWidth() - r + half, y + half, half, half, paint);
            paint.setColor(accent);
            c.drawRoundRect(r - half, y - half, x, y + half, half, half, paint);
            paint.setColor(0xffffffff);
            c.drawCircle(x, y, r, paint);
        }
    }

    private final class Switch extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private float at;

        private int to;  // Not from where it is: a slow frame may not have drawn the last step yet.

        Switch(boolean on) { super(activity); at = to = on ? 1 : 0; }

        void slide(final Runnable then) {
            to = 1 - to;
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(at, to);
            a.setDuration(140);
            a.addUpdateListener(v -> { at = (Float) v.getAnimatedValue(); invalidate(); });
            a.start();
            main.postDelayed(then, 170);
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float h = getHeight(), w = getWidth(), r = h / 2;
            paint.setColor((Integer) new android.animation.ArgbEvaluator().evaluate(at, 0x40ffffff, accent));
            c.drawRoundRect(0, 0, w, h, r, r, paint);
            paint.setColor((Integer) new android.animation.ArgbEvaluator().evaluate(at, 0xffffffff, INK));
            c.drawCircle(r + (w - h) * at, r, r - px(4), paint);
        }
    }

    // ------------------------------------------------------------ typing

    private void showTail() {
        keyboard("Add a tail number", "The registration painted on the aircraft, like N14544", false, "Add", s -> {
            String tail = Prefs.cleanTail(s);
            if (tail == null) { warn("That doesn't look like a tail number."); return; }
            if (prefs.watches(tail)) { warn(tail + " is already on the list."); return; }
            prefs.tails.add(tail);
            prefs.save();
            removed = null;
            host.tailsChanged();
            showMain();
        });
    }

    private void showAirport() {
        keyboard("Add an airport", "The airport's code, like ORD or KFCI", false, "Add", s -> {
            if (!host.airportsReady()) { warn("Still reading the airport list. Try again in a moment."); return; }
            Airports.Airport a = host.airport(s);
            if (a == null) { warn("No airport with that code."); return; }
            if (prefs.airports.contains(a.code)) { warn(a.shown() + " is already on the list."); return; }
            prefs.airports.add(a.code);
            prefs.save();
            removed = null;
            host.airportsChanged();
            showMain();
        });
    }

    private void showHome() {
        keyboard("Your location", "Town and state, ZIP code, airport code, or coordinates", true, "Search", this::findPlace);
    }

    private void findPlace(final String s) {
        if (s.trim().length() < 2) { warn("Type a place first."); return; }
        final int mine = ++search;
        note.setTextColor(SOFT);
        note.setText("Searching\u2026");
        results.removeAllViews();
        new Thread(() -> {
            List<Places.Place> found = new ArrayList<>();
            String problem = null;
            try {
                found = Places.search(s);
                if (found.isEmpty()) problem = "Nothing found. Try the nearest larger town.";
            } catch (IOException e) {
                problem = "Couldn't search. Check the frame's Wi-Fi.";
            }
            final List<Places.Place> list = found;
            final String text = problem;
            main.post(() -> {
                if (mine != search) return;
                if (text != null) { warn(text); return; }
                note.setText("Choose your location");
                for (final Places.Place p : list.subList(0, Math.min(4, list.size()))) {
                    TextView b = button(p.name, false, v -> {
                        prefs.setHome(p.lat, p.lon, p.name);
                        host.homeChanged();
                        host.close();
                    });
                    b.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.topMargin = px(6);
                    results.addView(b, lp);
                }
            });
        }).start();
    }

    private void keyboard(String title, String hint, boolean words, String go, final Submit submit) {
        typing = true;
        typed = "";
        caret = 0;
        search++;
        box.removeAllViews();
        header(title, "Cancel", v -> { if (prefs.hasHome) showMain(); else host.close(); });
        this.hint = hint;
        note = label(hint, 16, SOFT, regular);
        field = label("|", 30, Color.WHITE, medium);
        field.setSingleLine();
        field.setOnTouchListener((v, e) -> {  // Touch or slide to move the cursor.
            int at = field.getOffsetForPosition(e.getX(), e.getY());
            caret = Math.max(0, Math.min(typed.length(), at > caret ? at - 1 : at));
            showTyped();
            return true;
        });
        field.setPadding(px(18), px(12), px(18), px(12));
        field.setBackground(round(0x59000000, 20, 0x80ffffff));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.topMargin = px(14);
        fp.bottomMargin = px(8);
        box.addView(field, fp);
        box.addView(note);
        results = new LinearLayout(activity);
        results.setOrientation(LinearLayout.VERTICAL);
        box.addView(results);
        String[] rows = {"1234567890", "QWERTYUIOP", "ASDFGHJKL-", words ? "ZXCVBNM,." : "ZXCVBNM"};
        for (int i = 0; i < rows.length; i++) {
            LinearLayout line = new LinearLayout(activity);
            for (char k : rows[i].toCharArray()) {
                final String s = String.valueOf(k);
                key(line, s, 1, false, v -> type(s));
            }
            if (i == 3) key(line, "\u232b", words ? 1 : 3, false, v -> { if (caret > 0) { typed = typed.substring(0, caret - 1) + typed.substring(caret); caret--; type(""); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(60));
            lp.topMargin = i == 0 ? px(12) : 0;
            box.addView(line, lp);
        }
        LinearLayout last = new LinearLayout(activity);
        if (words) key(last, "space", 6, false, v -> type(" "));
        key(last, go, words ? 4 : 1, true, v -> submit.run(typed));
        box.addView(last, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(64)));
        type("");
    }

    private void warn(String s) { note.setTextColor(WARN); note.setText(s); }

    private void showTyped() {
        field.setText(typed.substring(0, caret) + "|" + typed.substring(caret));
        final int at = caret;
        field.post(() -> {  // Keeps the cursor in view when there is more than fits.
            android.text.Layout l = field.getLayout();
            if (l == null || at > field.length()) return;
            int room = field.getWidth() - field.getPaddingLeft() - field.getPaddingRight(), x = (int) l.getPrimaryHorizontal(at), from = field.getScrollX();
            if (x > from + room - px(20)) from = x - room + px(20); else if (x < from + px(20)) from = Math.max(0, x - px(20));
            field.scrollTo(Math.min(from, Math.max(0, (int) l.getLineWidth(0) - room)), 0);
        });
    }

    private void type(String s) {
        if (typed.length() < 60) { typed = typed.substring(0, caret) + s + typed.substring(caret); caret += s.length(); }
        showTyped();
        note.setTextColor(SOFT);
        if (results.getChildCount() == 0) note.setText(hint);  // Clears the last problem.
    }

    private void key(LinearLayout line, String s, float weight, boolean strong, OnClickListener action) {
        TextView t = label(s, 22, strong ? INK : TEXT, medium);
        t.setGravity(Gravity.CENTER);
        t.setBackground(strong ? touchable(accent, pressedAccent, 16) : touchable(0x2effffff, 0x73ffffff, 16));
        t.setOnClickListener(action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight);
        lp.setMargins(px(3), px(3), px(3), px(3));
        line.addView(t, lp);
    }
}
