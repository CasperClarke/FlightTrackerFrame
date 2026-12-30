package com.flightframe;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Checks of the connection to an MQTT broker, against one that is played here. See README.md for how to run it. */
public final class MqttChecks {
    private static int failed;
    private static final BlockingQueue<String> heard = new LinkedBlockingQueue<>();

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static String next() throws InterruptedException { return heard.poll(5, TimeUnit.SECONDS); }

    private static Mqtt to(int port, String user, String password) {
        Mqtt m = new Mqtt("127.0.0.1", port, "frame", user, password, "f/set/+", "f/status", "offline", new Mqtt.Listener() {
            @Override public void onUp(Mqtt m) { heard.add("up"); }
            @Override public void onMessage(Mqtt m, String topic, String text) { heard.add(topic + "=" + text); }
            @Override public void onDown(Mqtt m, int why) { heard.add("down " + why); }
        });
        m.open();
        return m;
    }

    /** One packet: its first byte, then the rest without the length. */
    private static byte[] read(DataInputStream in) throws IOException {
        int kind = in.readUnsignedByte(), n = 0, shift = 0, b;
        do { b = in.readUnsignedByte(); n |= (b & 127) << shift; shift += 7; } while (b > 127);
        byte[] all = new byte[n + 1];
        all[0] = (byte) kind;
        in.readFully(all, 1, n);
        return all;
    }

    private static byte[] message(int kind, String topic, String text) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] t = topic.getBytes(StandardCharsets.UTF_8), x = text.getBytes(StandardCharsets.UTF_8);
        int n = 2 + t.length + x.length;
        b.write(kind);
        do { b.write(n > 127 ? n & 127 | 128 : n); n >>= 7; } while (n > 0);
        b.write(t.length >> 8); b.write(t.length);
        b.write(t, 0, t.length);
        b.write(x, 0, x.length);
        return b.toByteArray();
    }

    private static String text(byte[] b) { return new String(b, StandardCharsets.ISO_8859_1).replaceAll("[^ -~]", "."); }

    public static void main(String[] args) throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            server.setSoTimeout(5000);
            Mqtt m = to(server.getLocalPort(), "me", "secret");
            Socket s = server.accept();
            s.setSoTimeout(5000);
            DataInputStream in = new DataInputStream(s.getInputStream());
            byte[] hello = read(in);
            is("says hello", text(hello), "...MQTT...<..frame..f/status..offline..me..secret");
            is("with name, password and last word", hello[8] & 255, 0xe6);
            s.getOutputStream().write(new byte[] {0x20, 2, 0, 0});
            is("up", next(), "up");
            byte[] listen = read(in);
            is("listens", (listen[0] & 255) + text(listen).substring(3), "130..f/set/+.");
            s.getOutputStream().write(new byte[] {(byte) 0x90, 3, 0, 1, 0});
            StringBuilder big = new StringBuilder();
            for (int i = 0; i < 3000; i++) big.append("\u00e9");
            m.send("f/config", big.toString());
            byte[] sent = read(in);
            is("a long message arrives whole", new String(sent, 11, sent.length - 11, StandardCharsets.UTF_8).equals(big.toString()), true);
            is("and is kept", sent[0], 0x31);
            s.getOutputStream().write(message(0x31, "f/set/follow", "old"));
            s.getOutputStream().write(message(0x30, "f/set/follow", "Dad\u2019s plane"));
            is("a kept command is left alone, a new one heard", next(), "f/set/follow=Dad\u2019s plane");
            byte[] two = message(0x30, "f/set/weather", "ON");
            s.getOutputStream().write(two, 0, 5);
            Thread.sleep(200);
            s.getOutputStream().write(two, 5, two.length - 5);
            is("one that comes in pieces", next(), "f/set/weather=ON");
            m.send("f/status", "");
            m.finish();
            is("an empty one is sent", read(in).length, 11);
            is("goodbye", read(in)[0] & 255, 0xe0);
            is("closed", next(), "down " + Mqtt.CLOSED);

            to(server.getLocalPort(), "me", "wrong");
            s = server.accept();
            read(new DataInputStream(s.getInputStream()));
            s.getOutputStream().write(new byte[] {0x20, 2, 0, 5});
            is("refused", next(), "down " + Mqtt.REFUSED);

            to(server.getLocalPort(), "", "");
            s = server.accept();
            is("without a user", read(new DataInputStream(s.getInputStream()))[8], 0x26);
            s.getOutputStream().write("HTTP/1.1 400 Bad Request\r\n".getBytes(StandardCharsets.US_ASCII));
            is("something else answers", next(), "down " + Mqtt.NOT_MQTT);

            to(server.getLocalPort(), "", "");
            s = server.accept();
            read(new DataInputStream(s.getInputStream()));
            s.getOutputStream().write(new byte[] {0x20, 2, 0, 0});
            is("up again", next(), "up");
            s.close();
            is("lost", next(), "down " + Mqtt.LOST);
        }
        to(1, "", "");
        is("nobody there", next(), "down " + Mqtt.NO_ANSWER);
        is("address", HomeAssistant.address(" MQTT://192.168.1.20:1884/ "), "192.168.1.20:1884");
        is("not an address", HomeAssistant.address("192.168.1.20:99999") + HomeAssistant.address("a b") + HomeAssistant.address(""), "nullnullnull");
        is("the usual port", HomeAssistant.port("ha") + HomeAssistant.host("ha:5"), "1883ha");
        System.out.println(failed == 0 ? "all ok" : failed + " wrong");
        if (failed > 0) System.exit(1);
    }
}
