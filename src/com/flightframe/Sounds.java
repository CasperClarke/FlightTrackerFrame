package com.flightframe;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;

/**
 * A bing bong when a tracked aircraft takes off or lands or a train comes into a watched station or leaves it, a horn when a ship leaves port or comes in, and for a rocket a voice and the
 * engines. Only while the map can be seen, and not in the night hours. Main thread only.
 */
final class Sounds {
    static final String CHIME = "chime", HORN = "horn", ROCKET = "rocket";
    private static final float UNDER = 0.35f;  // How loud the engines are while the voice speaks.

    private final Context app;
    private final Prefs prefs;
    private final AudioManager audio;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Moves moves = new Moves();
    private final Announcer announcer = new Announcer();
    private final Player effect = new Player(), voice = new Player();
    private String next = "";                   // What the voice says after this.
    private String trying = "", about = "";     // trying: only to hear what it is like. about: the launch that is spoken of.
    private String picked = "";                 // The launch whose sound was turned on or off by hand, on its card.
    private boolean loud;                       // Which of the two.
    private boolean shown;

    Sounds(Context context, Prefs prefs) {
        app = context.getApplicationContext();
        this.prefs = prefs;
        audio = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
    }

    /** Whether the map can be seen. */
    void shown(boolean on) {
        shown = on;
        if (!on) stop();
    }

    /** Whether something that happens now can be heard. */
    boolean on() { return prefs.sounds && shown && !(prefs.nights() && prefs.atNight()); }

    // ------------------------------------------------------------ what happens

    void plane(Plane p, boolean looked, long now) {
        if (moves.plane(p.hex, p.airborne(), p.ground, p.above, p.climbFpm, looked, now) != Moves.NOTHING) play(CHIME);
    }

    /** A train has just left a watched station or come in. */
    void train() { play(CHIME); }

    /** A ship has just left port or come in. */
    void ship() { play(HORN); }

    /** About once a second: the launch the map follows, or null. drawn: seconds since its liftoff as the map shows them. real: by the planned time. */
    void launch(Launch l, double drawn, double real) {
        if (l == null && picked.equals("practice")) picked = "";  // The next one is tried out anew.
        boolean heard = l != null && hears(l);
        if (!about.isEmpty() && (!heard || !about.equals(l.id))) leave();
        if (!heard) return;
        about = l.id;
        for (Announcer.Line line : announcer.hear(l, drawn, real)) {
            if (line.name.isEmpty() || line.now && line.wait == 0 && !line.name.equals("liftoff")) quiet();  // Also what was about to be said.
            if (!line.name.isEmpty()) main.postAtTime(() -> { if (line.name.equals(Announcer.ENGINE)) effect.start(line.name); else say(line.name, line.now); }, this, SystemClock.uptimeMillis() + Math.round(line.wait * 1000));
        }
    }

    private void leave() {
        about = "";
        announcer.forget();
        stop();
    }

    /** Whether this launch can be heard: as anything else, unless somebody has turned its sound on or off. */
    boolean hears(Launch l) { return l.id.equals(picked) ? loud && shown : on(); }

    /** Turns the sound on or off for this launch alone. In the night hours, or with sounds switched off, it is off until then. */
    void turn(Launch l) {
        loud = !hears(l);
        picked = l.id;
        if (!loud && about.equals(l.id)) leave();
    }

    /** Whether somebody has turned the sound on for the launch on the map, and so wants to go on seeing it. */
    boolean wanted() { return loud && !about.isEmpty() && about.equals(picked); }

    /** The launch the map followed is over, by itself. word: the last thing to be said about it, or empty. */
    void over(String word) {
        picked = "";
        if (about.isEmpty()) return;
        about = "";
        announcer.forget();
        if (word.isEmpty()) return;
        stop();
        say(word, true);
    }

    /** What is playing goes on: two at once are only noise. */
    private void play(String name) { if (on() && about.isEmpty() && !effect.on() && !voice.on()) effect.start(name); }

    private void quiet() {
        main.removeCallbacksAndMessages(this);
        next = "";
        voice.stop();
    }

    private void say(String line, boolean now) {
        if (voice.on() && !now) { next = line; return; }
        next = "";
        voice.start("voice/" + line);
    }

    // ------------------------------------------------------------ settings

    /** Plays it, or stops it when it is playing. */
    void attempt(String name) {
        boolean same = trying.equals(name);
        stop();
        if (same) return;
        trying = name;
        if (!name.equals(ROCKET)) { effect.start(name); return; }
        say(Announcer.COUNT, true);
        long at = SystemClock.uptimeMillis();
        main.postAtTime(() -> effect.start(Announcer.ENGINE), this, at + 7000);
        main.postAtTime(() -> say("liftoff", true), this, at + 10000);
    }

    void enough() { if (!trying.isEmpty()) stop(); }

    /** The frame's own volume, from 0 to 1. Many frames have no buttons for it. */
    float volume() { return audio.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)); }

    void volume(float to) {
        int v = Math.round(to * audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        if (v == audio.getStreamVolume(AudioManager.STREAM_MUSIC)) return;
        try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0); } catch (SecurityException e) { Log.w("FlightFrame", "volume: " + e); }  // "Do not disturb" is on.
    }

    // ------------------------------------------------------------ playing

    void stop() {
        quiet();
        effect.stop();
        trying = "";
    }

    private void ended(Player p) {
        p.stop();
        if (p == voice && !next.isEmpty()) say(next, true);
        if (!effect.on() && !voice.on() && (!trying.equals(ROCKET) || p == effect)) trying = "";
    }

    /** One for the voice, and one for all else. */
    private final class Player {
        private MediaPlayer player;

        boolean on() { return player != null; }

        void start(String name) {
            stop();
            MediaPlayer p = new MediaPlayer();
            try (AssetFileDescriptor f = app.getAssets().openFd("sounds_" + name.replace('/', '_') + ".ogg")) {  // No folders in assets: aapt2 on Windows writes them with a backslash, and Android then finds nothing there.
                p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
                p.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
                p.setOnPreparedListener(x -> { if (x == player) x.start(); });
                p.setOnCompletionListener(x -> { if (x == player) ended(this); });
                p.setOnErrorListener((x, what, more) -> { Log.w("FlightFrame", "sound " + name + ": " + what + " " + more); if (x == player) ended(this); return true; });
                p.prepareAsync();
            } catch (IOException | RuntimeException e) {  // A frame without a speaker shows the same as ever.
                Log.w("FlightFrame", "sound " + name + ": " + e);
                p.release();
                return;
            }
            player = p;
            Log.i("FlightFrame", "sound " + name);
            balance();
        }

        void stop() {
            if (player == null) return;
            player.release();
            player = null;
            balance();
        }
    }

    private void balance() {
        if (effect.player == null) return;
        float v = voice.on() ? UNDER : 1;
        effect.player.setVolume(v, v);
    }
}
