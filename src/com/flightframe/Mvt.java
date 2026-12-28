package com.flightframe;

import android.graphics.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads Mapbox Vector Tiles (protobuf), only the layers asked for. */
final class Mvt {
    static final int POINT = 1, LINE = 2, POLYGON = 3;

    static final class Feature {
        int type;
        final Map<String, Object> tags = new HashMap<>();
        private byte[] data;
        private int geomStart, geomEnd, extent;

        String str(String key) { Object v = tags.get(key); return v == null ? "" : v.toString(); }

        int num(String key, int fallback) {
            Object v = tags.get(key);
            return v instanceof Number ? ((Number) v).intValue() : fallback;
        }

        /** The first point, 0..1 across the tile. */
        float[] point() {
            Reader r = new Reader(data, geomStart, geomEnd);
            if (r.done()) return null;
            r.varint();
            return new float[] {(float) zigzag(r.varint()) / extent, (float) zigzag(r.varint()) / extent};
        }

        Path path(float size) {
            Path p = new Path();
            p.setFillType(Path.FillType.EVEN_ODD);
            Reader r = new Reader(data, geomStart, geomEnd);
            float k = size / extent;
            long x = 0, y = 0;
            while (!r.done()) {
                long cmd = r.varint();
                int id = (int) (cmd & 7), n = (int) (cmd >> 3);
                if (id == 7) { p.close(); continue; }
                for (int i = 0; i < n && !r.done(); i++) {
                    x += zigzag(r.varint());
                    y += zigzag(r.varint());
                    if (id == 1) p.moveTo(x * k, y * k); else p.lineTo(x * k, y * k);
                }
            }
            return p;
        }
    }

    static Map<String, List<Feature>> read(byte[] data, Set<String> wanted) {
        Map<String, List<Feature>> layers = new HashMap<>();
        Reader r = new Reader(data, 0, data.length);
        while (!r.done()) {
            int key = (int) r.varint();
            if (key == ((3 << 3) | 2)) {
                int len = (int) r.varint();
                layer(data, r.pos, r.pos + len, wanted, layers);
                r.pos += len;
            } else {
                r.skip(key & 7);
            }
        }
        return layers;
    }

    private static void layer(byte[] d, int start, int end, Set<String> wanted, Map<String, List<Feature>> out) {
        String name = "";
        int extent = 4096;
        List<int[]> features = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        Reader r = new Reader(d, start, end);
        while (!r.done()) {
            int key = (int) r.varint(), field = key >> 3;
            if ((key & 7) == 2) {
                int len = (int) r.varint();
                if (field == 1) {
                    name = r.string(len);
                    if (!wanted.contains(name)) return;
                    continue;
                }
                if (field == 3) { keys.add(r.string(len)); continue; }
                if (field == 2) features.add(new int[] {r.pos, r.pos + len});
                if (field == 4) values.add(value(new Reader(d, r.pos, r.pos + len)));
                r.pos += len;
            } else if (field == 5) {
                extent = (int) r.varint();
            } else {
                r.skip(key & 7);
            }
        }
        List<Feature> list = new ArrayList<>(features.size());
        for (int[] span : features) {
            Feature f = new Feature();
            f.data = d;
            f.extent = extent;
            Reader q = new Reader(d, span[0], span[1]);
            while (!q.done()) {
                int key = (int) q.varint(), field = key >> 3;
                if ((key & 7) == 2) {
                    int len = (int) q.varint(), stop = q.pos + len;
                    if (field == 2) {
                        Reader t = new Reader(d, q.pos, stop);
                        while (!t.done()) {
                            int k = (int) t.varint(), v = (int) t.varint();
                            if (k < keys.size() && v < values.size()) f.tags.put(keys.get(k), values.get(v));
                        }
                    } else if (field == 4) {
                        f.geomStart = q.pos;
                        f.geomEnd = stop;
                    }
                    q.pos = stop;
                } else if (field == 3) {
                    f.type = (int) q.varint();
                } else {
                    q.skip(key & 7);
                }
            }
            list.add(f);
        }
        out.put(name, list);
    }

    private static Object value(Reader r) {
        Object v = "";
        while (!r.done()) {
            int key = (int) r.varint();
            switch (key >> 3) {
                case 1: v = r.string((int) r.varint()); break;
                case 2: v = Float.intBitsToFloat((int) r.fixed(4)); break;
                case 3: v = Double.longBitsToDouble(r.fixed(8)); break;
                case 4: case 5: v = r.varint(); break;
                case 6: v = zigzag(r.varint()); break;
                case 7: v = r.varint(); break;  // Booleans read as 0 or 1.
                default: r.skip(key & 7);
            }
        }
        return v;
    }

    static long zigzag(long n) { return (n >>> 1) ^ -(n & 1); }

    static final class Reader {
        final byte[] d;
        int pos;
        final int end;

        Reader(byte[] d, int pos, int end) {
            if (pos < 0 || end < pos || end > d.length) throw new IllegalArgumentException("bad tile");
            this.d = d; this.pos = pos; this.end = end;
        }

        boolean done() { return pos >= end; }

        long varint() {
            long v = 0;
            for (int shift = 0; shift < 64; shift += 7) {
                if (pos >= end) throw new IllegalArgumentException("bad tile");
                byte b = d[pos++];
                v |= (long) (b & 0x7f) << shift;
                if (b >= 0) return v;
            }
            throw new IllegalArgumentException("bad tile");
        }

        long fixed(int bytes) {
            long v = 0;
            for (int i = 0; i < bytes; i++) v |= (d[pos++] & 0xffL) << (8 * i);
            return v;
        }

        String string(int len) {
            if (len < 0 || pos + len > end) throw new IllegalArgumentException("bad tile");
            String s = new String(d, pos, len, java.nio.charset.StandardCharsets.UTF_8);
            pos += len;
            return s;
        }

        void skip(int wire) {
            if (wire == 0) varint();
            else if (wire == 1) pos += 8;
            else if (wire == 5) pos += 4;
            else if (wire == 2) { int n = (int) varint(); pos += n; }
            else throw new IllegalArgumentException("bad tile");
        }
    }

    private Mvt() {}
}
