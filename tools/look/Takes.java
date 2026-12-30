package com.flightframe;

import android.content.Context;
import android.graphics.Typeface;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Whether a frame with this version of the app, on Android 6, downloads and takes assets/liveries.txt, and leaves alone one that is spoiled. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 23, application = android.app.Application.class)
public class Takes {
    private final Map<String, byte[]> web = new HashMap<>();
    private Context app;
    private Livery livery;
    private String from;

    private void publish(long number, String text) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try (GZIPOutputStream z = new GZIPOutputStream(o)) { z.write(text.getBytes("UTF-8")); }
        StringBuilder sum = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(o.toByteArray())) sum.append(String.format("%02x", b & 255));
        web.clear();
        web.put("/" + number + ".txt.gz", o.toByteArray());
        web.put("/latest.json", ("{\"number\":" + number + ",\"file\":\"" + number + ".txt.gz\",\"sha256\":\"" + sum + "\"}").getBytes("UTF-8"));
    }

    private String look() {
        try { LiveryFile.look(app, livery, from); return "taken"; } catch (Throwable e) { return e.getClass().getSimpleName() + " " + e.getMessage(); }
    }

    private void settle() throws Exception { for (int i = 0; i < 40; i++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); } }

    @Test public void takes() throws Exception {
        String repo = System.getProperty("repo"), text = new String(Files.readAllBytes(Paths.get(repo, "assets/liveries.txt")), "UTF-8"), rest = text.substring(text.indexOf('\n'));
        long number = LiveryFile.number(text.substring(0, text.indexOf('\n')));
        app = RuntimeEnvironment.getApplication();
        File kept = new File(app.getFilesDir(), "liveries.txt");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", x -> { byte[] b = web.get(x.getRequestURI().getPath()); x.sendResponseHeaders(b == null ? 404 : 200, b == null ? -1 : b.length); if (b != null) x.getResponseBody().write(b); x.close(); });
        server.start();
        from = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
        livery = new Livery(app, Typeface.createFromFile(repo + "/assets/Figtree-Medium.ttf"), () -> { });
        settle();

        int cut = rest.indexOf("\nA ") + (rest.lastIndexOf("\nA ") - rest.indexOf("\nA ")) / 2;
        publish(number + 1, "V 1 " + (number + 1) + rest.substring(0, cut));
        String said = look();
        boolean refused = !said.equals("taken") && !kept.exists();
        System.out.println(refused ? "say   leaves half a file alone" : "WRONG takes half a file");

        publish(number + 2, "V 1 " + (number + 2) + rest);
        said = look();
        settle();
        boolean taken = said.equals("taken") && kept.exists();
        System.out.println(taken ? "say   takes this file" : "WRONG doesn't take it: " + said);

        livery = new Livery(app, Typeface.createFromFile(repo + "/assets/Figtree-Medium.ttf"), () -> { });
        settle();
        boolean used = livery.book() != null && kept.exists();
        System.out.println(used ? "say   and uses it after a restart" : "WRONG doesn't use it after a restart");
        server.stop(0);
        Assert.assertTrue(refused && taken && used);
    }
}
