package com.flightframe;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * One connection to an MQTT broker, version 3.1.1, as much of it as Home Assistant needs: messages that are sent once,
 * and a last word the broker says when the connection breaks. Not encrypted. For the home network only.
 */
final class Mqtt {
    interface Listener {
        /** Connected and listening. */
        void onUp(Mqtt m);
        void onMessage(Mqtt m, String topic, String text);
        /** Over, also when it never came up. why: one of those below. */
        void onDown(Mqtt m, int why);
    }

    static final int NO_ANSWER = 0, NOT_MQTT = 1, REFUSED = 2, LOST = 3, CLOSED = 4;
    private static final int ALIVE_S = 60, WAIT_MS = 10000, LARGEST = 64 * 1024;

    private final String host, id, user, password, listenTo, willTopic, will;
    private final int port;
    private final Listener listener;
    private final Socket socket = new Socket();
    private final LinkedBlockingQueue<byte[]> out = new LinkedBlockingQueue<>(200);
    private static final byte[] END = new byte[0];
    private volatile boolean closed;

    /** listenTo: the topics to hear. An empty user means none. */
    Mqtt(String host, int port, String id, String user, String password, String listenTo, String willTopic, String will, Listener listener) {
        this.host = host; this.port = port; this.id = id; this.user = user; this.password = password;
        this.listenTo = listenTo; this.willTopic = willTopic; this.will = will; this.listener = listener;
    }

    void open() { thread(this::run, "mqtt"); }

    private static void thread(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
    }

    /** Sends it when its turn comes. The broker keeps the last one for whoever comes later, and an empty one makes it forget. */
    void send(String topic, String text) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        put(b, topic);
        byte[] t = text.getBytes(StandardCharsets.UTF_8);
        b.write(t, 0, t.length);
        if (!out.offer(packet(0x31, b.toByteArray()))) drop();  // The broker has stopped taking anything.
    }

    /** Says goodbye once all is sent. The broker then doesn't say the last word. */
    void finish() {
        if (!out.offer(packet(0xe0, new byte[0])) || !out.offer(END)) drop();
        thread(() -> {  // Whatever the broker does.
            try { Thread.sleep(5000); } catch (InterruptedException e) { }
            drop();
        }, "mqtt end");
    }

    /** Without a word: the broker says the last one. */
    void drop() {
        closed = true;
        try { socket.close(); } catch (IOException e) { }
        out.offer(END);
    }

    private void run() {
        int why = NO_ANSWER;
        try {
            socket.connect(new InetSocketAddress(host, port), WAIT_MS);
            socket.setSoTimeout(WAIT_MS);
            socket.setTcpNoDelay(true);
            why = LOST;
            socket.getOutputStream().write(hello());
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            if (in.readUnsignedByte() != 0x20 || in.readUnsignedByte() != 2) { why = NOT_MQTT; throw new IOException("not a broker"); }
            in.readUnsignedByte();
            int answer = in.readUnsignedByte();
            if (answer != 0) { if (answer == 4 || answer == 5) why = REFUSED; throw new IOException("refused: " + answer); }
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            b.write(0); b.write(1);
            put(b, listenTo);
            b.write(0);
            socket.getOutputStream().write(packet(0x82, b.toByteArray()));
            thread(this::write, "mqtt out");
            listener.onUp(this);
            listen(in);
        } catch (IOException | RuntimeException e) {  // A host name with odd characters throws the latter.
            if (closed) why = CLOSED;
        } finally {
            drop();
            listener.onDown(this, why);
        }
    }

    private void write() {
        try {
            for (byte[] p = out.take(); p != END; p = out.take()) socket.getOutputStream().write(p);
        } catch (IOException | InterruptedException e) { }
        drop();
    }

    private void listen(DataInputStream in) throws IOException {
        socket.setSoTimeout(ALIVE_S * 500);
        boolean asked = false;
        while (true) {
            int kind;
            try {
                kind = in.readUnsignedByte();
            } catch (SocketTimeoutException e) {
                if (asked) throw e;
                asked = true;
                out.offer(packet(0xc0, new byte[0]));
                continue;
            }
            asked = false;
            int length = 0, shift = 0, b;
            do {
                b = in.readUnsignedByte();
                length |= (b & 127) << shift;
                shift += 7;
            } while (b > 127 && shift < 28);
            if (b > 127 || length > LARGEST) throw new IOException("too long");
            byte[] body = new byte[length];
            in.readFully(body);
            // What the broker kept from earlier was meant for then: a plane that was asked for last week, say.
            if (kind >> 4 != 3 || (kind & 1) != 0 || length < 2) continue;
            int topic = (body[0] & 255) << 8 | body[1] & 255, from = 2 + topic + ((kind & 6) != 0 ? 2 : 0);
            if (from > length) throw new IOException("bad message");
            listener.onMessage(this, new String(body, 2, topic, StandardCharsets.UTF_8), new String(body, from, length - from, StandardCharsets.UTF_8));
        }
    }

    private byte[] hello() {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        put(b, "MQTT");
        b.write(4);
        b.write(2 | 4 | 32 | (user.isEmpty() ? 0 : 128 | (password.isEmpty() ? 0 : 64)));  // A fresh start, and a last word that is kept.
        b.write(0); b.write(ALIVE_S);
        put(b, id);
        put(b, willTopic);
        put(b, will);
        if (!user.isEmpty()) { put(b, user); if (!password.isEmpty()) put(b, password); }
        return packet(0x10, b.toByteArray());
    }

    private static void put(ByteArrayOutputStream b, String s) {
        byte[] t = s.getBytes(StandardCharsets.UTF_8);
        b.write(t.length >> 8); b.write(t.length);
        b.write(t, 0, t.length);
    }

    private static byte[] packet(int kind, byte[] body) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(kind);
        int n = body.length;
        do { b.write(n > 127 ? n & 127 | 128 : n); n >>= 7; } while (n > 0);
        b.write(body, 0, body.length);
        return b.toByteArray();
    }
}
