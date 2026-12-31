package com.flightframe;

import java.util.List;

/**
 * Something the feed asks every so often, and whose turn it is. The one furthest behind goes first, counted in its own
 * rounds, so that while requests are refused none can keep the others waiting. The feed holds its lock around all of this.
 */
final class Question {
    final long every;        // Milliseconds between two of these.
    final long spareAfter;   // Without an answer for this long, adsb.lol is asked instead; 0 for never.
    String id;               // The followed aircraft, or
    Batch batch;             // what is watched, or
    double[] station;        // airports, as a circle {lat, lon, nm}, or
    String code;             // aircraft anywhere that send this code. Without any of them it is about the view.
    boolean inView;          // Of a batch: the last answer about the view had all of them.
    private int failures;    // In a row, of one that is given up for longer each time.
    private int hurries;     // How often it may still be tried again soon.
    private long due, answered, spared;

    Question(long every, long spareAfter, long now) {
        this.every = every; this.spareAfter = spareAfter; due = now; answered = now; spared = now - spareAfter;
    }

    private double behind(long now) { return (now - answered) / (double) every; }

    /** The one to ask now, or null. Of two that are equally far behind, the first. */
    static Question next(List<Question> all, long now) {
        Question best = null;
        for (Question q : all) if (now >= q.due && (best == null || q.behind(now) > best.behind(now))) best = q;
        return best;
    }

    /** While adsb.fi refuses: the one that can't wait for it any longer, or null. */
    static Question spare(List<Question> all, long now) {
        Question best = null;
        for (Question q : all) {
            if (q.spareAfter == 0 || now - q.answered < q.spareAfter || now - q.spared < q.spareAfter) continue;
            if (best == null || q.behind(now) > best.behind(now)) best = q;
        }
        return best;
    }

    /** wait: until it is asked again, if all goes well. */
    void asked(long now, long wait) { due = now + wait; }
    void askedSpare(long now, long wait) { due = now + wait; spared = now; }
    void refused() { due = 0; }
    void answered(long now) { answered = now; failures = hurries = 0; }

    /** No answer, and it can wait: it isn't behind for that, and is asked less and less often. most: the longest wait. */
    void gaveUp(long now, long most) {
        answered = now;
        due = now + Math.min(most, every << Math.min(5, failures++));
    }

    /** What the last answer said should be looked at again after this long, and then soon again if that is refused. */
    void confirm(long now, long wait) { due = now + wait; hurries = 3; }

    /** Refused because the house has asked enough for the moment. That says nothing about this question, and it can wait its usual time. */
    void putOff(long now) {
        answered = now;
        due = now + (hurries > 0 ? 15000 : every);
        if (hurries > 0) hurries--;
    }
    boolean dueBy(long when) { return when >= due; }
    void at(long when) { due = when; }

    /** Somebody is waiting for this one: it goes ahead of the others. */
    void hurry(long now) { answered = Math.min(answered, now - Math.max(spareAfter, every)); }
}
