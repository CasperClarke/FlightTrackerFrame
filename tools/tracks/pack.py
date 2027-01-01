"""Packs the rail map for the app: assets/rails.bin is tracks-main.bin as it is (format: version-next/trains/all-tracks/README.md), with the
passing sidings of half a mile and more behind it. Usage: pack.py tracks-main.bin sidings.json"""
import json, os, struct, sys
d = open(sys.argv[1], 'rb').read(); n = struct.unpack('<I', d[4:8])[0]
assert d[:4] == b'TRK1'
s = json.load(open(sys.argv[2]))
out = struct.pack('<I', len(s))
for lon, lat, lon2, lat2, side, metres, miles in s: out += struct.pack('<iiiib', *(round(v * 1e5) for v in (lon, lat, lon2, lat2)), 1 if side == 'R' else -1)
# TRK2: as TRK1, and after the number of squares where the sidings begin.
body = b''.join(d[8 + i * 12: 20 + i * 12] for i in range(n)); rest = d[8 + n * 12:]
off = min(struct.unpack('<hhII', d[8 + i * 12: 20 + i * 12])[2] for i in range(n))
base = 0 if off >= 8 + n * 12 else 8 + n * 12
new = b'TRK2' + struct.pack('<II', n, 12 + len(body) + len(rest))
for i in range(n):
    x, y, o, l = struct.unpack('<hhII', d[8 + i * 12: 20 + i * 12]); new += struct.pack('<hhII', x, y, o + base + 4, l)
new += rest + out
p = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'assets', 'rails.bin'); open(p, 'wb').write(new); print(len(new), 'bytes,', n, 'squares,', len(s), 'sidings, offsets from', 'the start' if base == 0 else 'the end of the table')
