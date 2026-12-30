package com.flightframe;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Checks of the connection to Alexa's relay, against one that is played here. See README.md for how to run it. */
public final class LineChecks {
    private static int failed;
    private static final BlockingQueue<String> heard = new LinkedBlockingQueue<>();

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static String next() throws InterruptedException { return heard.poll(5, TimeUnit.SECONDS); }

    private static Line to(int port, boolean safe) {
        Line l = new Line("127.0.0.1", port, safe, "k3y", new Line.Listener() {
            @Override public void onUp(Line l) { heard.add("up"); }
            @Override public void onMessage(Line l, String text) { heard.add(text); }
            @Override public void onDown(Line l, int why) { heard.add("down " + why); }
        });
        l.open();
        return l;
    }

    private static String head(DataInputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        while (b.indexOf("\r\n\r\n") < 0) b.append((char) in.readUnsignedByte());
        return b.toString();
    }

    private static String value(String head, String name) { return head.replaceAll("(?s).*\r\n" + name + ": ([^\r]*)\r\n.*", "$1"); }

    private static void say(OutputStream out, int kind, String text) throws IOException {
        byte[] t = text.getBytes(StandardCharsets.UTF_8);
        out.write(kind);
        if (t.length < 126) out.write(t.length); else { out.write(126); out.write(t.length >> 8); out.write(t.length); }
        out.write(t);
    }

    /** Kind and text of what the frame sent. */
    private static String read(DataInputStream in) throws IOException {
        int kind = in.readUnsignedByte(), n = in.readUnsignedByte();
        if (n < 128) return "not masked";
        n &= 127;
        if (n == 126) n = in.readUnsignedShort();
        byte[] mask = new byte[4], b = new byte[n];
        in.readFully(mask);
        in.readFully(b);
        for (int i = 0; i < n; i++) b[i] ^= mask[i & 3];
        return kind + " " + new String(b, StandardCharsets.UTF_8);
    }

    private static Socket up(ServerSocket server) throws Exception {
        Socket s = server.accept();
        s.setSoTimeout(5000);
        String head = head(new DataInputStream(s.getInputStream()));
        s.getOutputStream().write(("HTTP/1.1 101 Switching Protocols\r\nSEC-WebSocket-Accept: " + Line.accept(value(head, "Sec-WebSocket-Key")) + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        is("up", next(), "up");
        return s;
    }

    public static void main(String[] args) throws Exception {
        is("the example in RFC 6455", Line.accept("dGhlIHNhbXBsZSBub25jZQ=="), "s3pPLMBiTxaQ9kYGzzhZRbK+xOo=");
        try (ServerSocket server = new ServerSocket(0)) {
            server.setSoTimeout(5000);
            int port = server.getLocalPort();
            Line l = to(port, false);
            Socket s = up(server);
            DataInputStream in = new DataInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            StringBuilder big = new StringBuilder();
            for (int i = 0; i < 200; i++) big.append("\u00e9");
            l.send("Dad\u2019s");
            is("a text", read(in), "129 Dad\u2019s");
            l.send(big.toString());
            is("a longer one", read(in), "129 " + big);
            say(out, 129, big.toString());
            is("a longer one comes", next(), big);
            say(out, 1, "one "); say(out, 137, "x"); say(out, 0, "two "); say(out, 128, "three");
            is("in pieces", next(), "one two three");
            is("a ping between them is answered", read(in), "138 x");
            say(out, 129, "pong"); say(out, 129, "after");
            is("a pong is no message", next(), "after");
            l.send("last");
            l.finish();
            is("all is sent", read(in), "129 last");
            is("then goodbye", read(in).substring(0, 3), "136");
            is("closed", next(), "down " + Line.CLOSED);

            to(port, false);
            s = up(server);
            say(s.getOutputStream(), 136, "");
            is("closed by the relay", next(), "down " + Line.LOST);

            to(port, false);
            s = up(server);
            s.getOutputStream().write(new byte[] {(byte) 129, 127, 0, 0, 0, 0, 127, 0, 0, 0});
            is("far too long", next(), "down " + Line.LOST);

            String[] answers = {"HTTP/1.1 404 Not Found", "" + Line.NOT_RELAY, "HTTP/1.1 503 Busy", "" + Line.LOST, "HTTP/1.1 101 Switching Protocols", "" + Line.NOT_RELAY};
            for (int i = 0; i < answers.length; i += 2) {
                to(port, false);
                s = server.accept();
                String head = head(new DataInputStream(s.getInputStream()));
                if (i == 0) is("asks as it should", head.startsWith("GET /frame HTTP/1.1\r\nHost: 127.0.0.1:" + port + "\r\n") && value(head, "Authorization").equals("Bearer k3y"), true);
                s.getOutputStream().write((answers[i] + "\r\nContent-Length: 0\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                is(answers[i], next(), "down " + answers[i + 1]);
                s.close();
            }

            to(port, true);
            s = server.accept();
            s.getOutputStream().write("HTTP/1.1 400 Bad Request\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            is("not encrypted there", next(), "down " + Line.NOT_SAFE);
        }
        to(1, false);
        is("nobody there", next(), "down " + Line.NO_ANSWER);
        is("address", Alexa.address(" https://Flight-Frame.me.workers.dev/ "), "flight-frame.me.workers.dev");
        is("with a path", Alexa.address("flight-frame.me.workers.dev/alexa"), "flight-frame.me.workers.dev");
        is("the usual port", Alexa.port("a.b") + Alexa.host("a.b") + Alexa.safe("a.b"), "443a.btrue");
        is("nearby", Alexa.address("ws://192.168.1.2:8787") + Alexa.port("ws://1.2:8787") + Alexa.host("ws://1.2:8787") + Alexa.safe("ws://1.2:8787"), "ws://192.168.1.2:878787871.2false");
        is("not an address", "" + Alexa.address("workers") + Alexa.address("a b.c") + Alexa.address("") + Alexa.address("a.b:99999"), "nullnullnullnull");
        System.out.println(failed == 0 ? "all ok" : failed + " wrong");
        if (failed > 0) System.exit(1);
    }
}
