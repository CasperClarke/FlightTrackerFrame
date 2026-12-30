package com.flightframe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.MotionEvent;
import android.view.View;
import java.util.Date;

/** The time on a black screen, for the night. It is drawn once a minute, and nothing else runs behind it. */
final class NightClock extends View {
    private final Prefs prefs;
    private final Runnable touched, again = this::invalidate;
    private final Typeface light, regular;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    NightClock(Context context, Prefs prefs, Runnable touched) {
        super(context);
        this.prefs = prefs; this.touched = touched;
        light = Typeface.createFromAsset(context.getAssets(), "Figtree-Light.ttf");
        regular = Typeface.createFromAsset(context.getAssets(), "Figtree-Regular.ttf");
        setBackgroundColor(0xff000000);
    }

    /** The touch only brings the map back: it isn't one on the map. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) touched.run();
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        float unit = Math.min(getWidth(), getHeight()) / 800f, w = getWidth() / unit, h = getHeight() / unit;
        long clock = System.currentTimeMillis();
        Date now = new Date(clock);
        String time = DateFormat.format(prefs.wholeDay ? "HH:mm" : "h:mm", now).toString(), half = prefs.wholeDay ? "" : DateFormat.format("a", now).toString();
        c.save();
        c.scale(unit, unit);
        // A little elsewhere each minute, so that no spot of the screen shines all night.
        long minute = clock / 60000;
        c.translate(minute % 7 * 8 - 24, minute % 5 * 8 - 16);
        float size = w > h ? 300 : 230;
        paint.setTypeface(light);
        paint.setTextSize(size);
        float wide = paint.measureText(time);
        paint.setTypeface(regular);
        paint.setTextSize(44);
        float after = half.isEmpty() ? 0 : paint.measureText(half) + 18, x = (w - wide - after) / 2, y = h / 2 + size * 0.28f;
        paint.setColor(0xffa89a88);  // Warm, which bothers sleepers less.
        c.drawText(half, x + wide + 18, y, paint);
        paint.setTypeface(light);
        paint.setTextSize(size);
        c.drawText(time, x, y, paint);
        paint.setTypeface(regular);
        paint.setTextSize(30);
        paint.setColor(0xff786e62);
        String day = DateFormat.format("EEEE, MMMM d", now) + " \u00b7 " + prefs.here().name(clock);
        c.drawText(day, (w - paint.measureText(day)) / 2, y + 76, paint);
        c.restore();
        removeCallbacks(again);
        postDelayed(again, 60000 - clock % 60000 + 20);
    }
}
