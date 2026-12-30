package com.flightframe;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.LinkedBlockingQueue;

/** One connection to the relay that Alexa's words come through: a WebSocket (RFC 6455) for short texts, kept open for as long as it lasts. */
final class Line {
    interface Listener {
        void onUp(Line l);
        void onMessage(Line l, String text);
        /** Over, also when it never came up. why: one of those below. */
        void onDown(Line l, int why);
    }

    static final int NO_ANSWER = 0, NOT_RELAY = 1, NOT_SAFE = 2, LOST = 3, CLOSED = 4;
    private static final int WAIT_MS = 10000, QUIET_MS = 45000, LARGEST = 16 * 1024;
    private static final byte[] END = new byte[0];
    private static final SecureRandom random = new SecureRandom();

    private final String host, key;
    private final int port;
    private final boolean safe;
    private final Listener listener;
    private final LinkedBlockingQueue<byte[]> out = new LinkedBlockingQueue<>(50);
    private volatile Socket socket;
    private volatile boolean closed;

    /** safe: encrypted. Without it only for a relay that is tried out on a computer nearby. */
    Line(String host, int port, boolean safe, String key, Listener listener) { this.host = host; this.port = port; this.safe = safe; this.key = key; this.listener = listener; }

    void open() { thread(this::run, "alexa"); }

    private static void thread(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
    }

    void send(String text) { if (!out.offer(frame(1, text.getBytes(StandardCharsets.UTF_8)))) drop(); }

    /** Closes once all is sent. */
    void finish() {
        if (!out.offer(frame(8, new byte[] {3, (byte) 0xe8})) || !out.offer(END)) drop();
        thread(() -> {  // Whatever the relay does.
            try { Thread.sleep(5000); } catch (InterruptedException e) { }
            drop();
        }, "alexa end");
    }

    void drop() {
        closed = true;
        out.offer(END);
        final Socket s = socket;
        // Closing says goodbye over the network when the line is encrypted, which the main thread may not do.
        if (s != null) thread(() -> { try { s.close(); } catch (IOException e) { } }, "alexa close");
    }

    private void run() {
        int why = NO_ANSWER;
        try {
            Socket s = Net.socket(host, port, safe, WAIT_MS);
            socket = s;
            if (closed) throw new IOException("closed");
            s.setSoTimeout(WAIT_MS);
            why = NOT_RELAY;
            byte[] nonce = new byte[16];
            random.nextBytes(nonce);
            String mine = base64(nonce);
            s.getOutputStream().write(("GET /frame HTTP/1.1\r\nHost: " + host + (port == (safe ? 443 : 80) ? "" : ":" + port) + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: " + mine
                    + "\r\nAuthorization: Bearer " + key + "\r\nUser-Agent: FlightFrame/1.0\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            String first = line(in), accept = "";
            for (String l = line(in); !l.isEmpty(); l = line(in)) if (l.toLowerCase(java.util.Locale.US).startsWith("sec-websocket-accept:")) accept = l.substring(l.indexOf(':') + 1).trim();
            if (first.matches("HTTP/1.1 (429|5[0-9]{2}).*")) why = LOST;  // Busy, or being changed.
            if (!first.startsWith("HTTP/1.1 101") || !accept.equals(accept(mine))) throw new IOException("not the relay: " + first);
            why = LOST;
            thread(this::write, "alexa out");
            listener.onUp(this);
            listen(in, s);
        } catch (javax.net.ssl.SSLException e) {
            if (why == NO_ANSWER) why = NOT_SAFE;
        } catch (IOException | RuntimeException e) {
            // As why says.
        } finally {
            if (closed) why = CLOSED;
            drop();
            listener.onDown(this, why);
        }
    }

    private void write() {
        try {
            for (byte[] b = out.take(); b != END; b = out.take()) socket.getOutputStream().write(b);
        } catch (IOException | InterruptedException e) { }
        drop();
    }

    private static String line(DataInputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c = in.readUnsignedByte(); c != '\n'; c = in.readUnsignedByte()) {
            if (c != '\r') b.append((char) c);
            if (b.length() > 8192) throw new IOException("too long");
        }
        return b.toString();
    }

    private void listen(DataInputStream in, Socket s) throws IOException {
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        boolean asked = false;
        while (true) {
            int kind;
            s.setSoTimeout(asked ? WAIT_MS : QUIET_MS);
            try {
                kind = in.readUnsignedByte();
            } catch (SocketTimeoutException e) {
                if (asked) throw e;
                asked = true;
                send("ping");  // The relay answers this one in its sleep.
                continue;
            }
            asked = false;
            s.setSoTimeout(WAIT_MS);
            int length = in.readUnsignedByte();
            if (length > 127) throw new IOException("masked");
            if (length == 126) length = in.readUnsignedShort();
            else if (length == 127) throw new IOException("too long");
            if (length + text.size() > LARGEST) throw new IOException("too long");
            byte[] body = new byte[length];
            in.readFully(body);
            switch (kind & 15) {
                case 0: case 1:
                    text.write(body, 0, length);
                    if ((kind & 128) == 0) break;
                    String whole = new String(text.toByteArray(), StandardCharsets.UTF_8);
                    text.reset();
                    if (!whole.equals("pong")) listener.onMessage(this, whole);
                    break;
                case 8: throw new IOException("closed there");
                case 9: if (!out.offer(frame(10, body))) throw new IOException("stuck"); break;
                default:
            }
        }
    }

    /** What is sent has to be scrambled with a few random bytes, which come with it. */
    private static byte[] frame(int kind, byte[] body) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(128 | kind);
        if (body.length < 126) b.write(128 | body.length);
        else { b.write(128 | 126); b.write(body.length >> 8); b.write(body.length); }
        byte[] mask = new byte[4];
        random.nextBytes(mask);
        b.write(mask, 0, 4);
        for (int i = 0; i < body.length; i++) b.write(body[i] ^ mask[i & 3]);
        return b.toByteArray();
    }

    static String accept(String key) {
        try {
            return base64(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Android has its own from version 8. */
    private static String base64(byte[] b) {
        String signs = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < b.length; i += 3) {
            int left = b.length - i, n = (b[i] & 255) << 16 | (left > 1 ? (b[i + 1] & 255) << 8 : 0) | (left > 2 ? b[i + 2] & 255 : 0);
            s.append(signs.charAt(n >> 18)).append(signs.charAt(n >> 12 & 63)).append(left > 1 ? signs.charAt(n >> 6 & 63) : '=').append(left > 2 ? signs.charAt(n & 63) : '=');
        }
        return s.toString();
    }
}
