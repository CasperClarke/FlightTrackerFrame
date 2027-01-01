"""Adds the landscape of every stretch to the track lines: z.txt -> out. Natural Earth (public domain) and Mapzen/AWS terrain tiles."""
import json, math, os, subprocess, sys
from PIL import Image
G = '/home/user/geo/'; E = G + 'e/'; Z = 8
polys = lambda g: g['coordinates'] if g['type'] == 'MultiPolygon' else [g['coordinates']]
class Zones:
    def __init__(s, items):
        s.grid = {}
        for k, poly in items:
            r = poly[0]; x = [p[0] for p in r]; y = [p[1] for p in r]; b = (min(x), max(x), min(y), max(y))
            if b[1] < -140 or b[0] > -50 or b[3] < 24 or b[2] > 60: continue
            for i in range(int(b[0]) - 1, int(b[1]) + 1):
                for j in range(int(b[2]), int(b[3]) + 1): s.grid.setdefault((i, j), []).append((k, b, r))
    def at(s, lon, lat):
        out = set()
        for k, b, r in s.grid.get((math.floor(lon), math.floor(lat)), ()):
            if k in out or not (b[0] <= lon <= b[1] and b[2] <= lat <= b[3]): continue
            c = False; px, py = r[-1][:2]
            for p in r:
                x, y = p[:2]
                if (y > lat) != (py > lat) and lon < (px - x) * (lat - y) / (py - y) + x: c = not c
                px, py = x, y
            if c: out.add(k)
        return out
load = lambda n: json.load(open(G + n + '.json'))['features']
prop = lambda f: {k.lower(): v for k, v in f['properties'].items()}
region = Zones((prop(f)['name'], p) for f in load('ne_10m_geography_regions_polys') for p in polys(f['geometry']) if prop(f)['featurecla'] not in ('Continent', 'Geoarea'))
urban = Zones(('u', p) for f in load('ne_10m_urban_areas') if prop(f)['area_sqkm'] > 90 for p in polys(f['geometry']))
shore = {}
def coast(line):
    for (x, y), (u, v) in zip([p[:2] for p in line], [p[:2] for p in line[1:]]):
        n = int(max(abs(u - x), abs(v - y)) / .01) + 1
        for i in range(n): a = x + (u - x) * i / n; b = y + (v - y) * i / n; shore.setdefault((math.floor(a * 20), math.floor(b * 20)), []).append((a, b))
for f in load('ne_10m_coastline'):
    g = f['geometry']
    for l in ([g['coordinates']] if g['type'] == 'LineString' else g['coordinates']):
        if any(-140 < p[0] < -50 and 24 < p[1] < 60 for p in l): coast(l)
for f in load('ne_10m_lakes'):
    if f['geometry'] and (prop(f).get('scalerank') or 9) <= 3:
        for p in polys(f['geometry']):
            if -140 < p[0][0][0] < -50: coast(p[0])
def near(lon, lat, km):
    k = math.cos(math.radians(lat)); i, j = math.floor(lon * 20), math.floor(lat * 20)
    return any(math.hypot((a - lon) * k, b - lat) * 111.2 < km for di in (-1, 0, 1) for dj in (-1, 0, 1) for a, b in shore.get((i + di, j + dj), ()))
def px(lon, lat): s = 256 * 2 ** Z; r = math.radians(lat); return (lon + 180) / 360 * s, (1 - math.asinh(math.tan(r)) / math.pi) / 2 * s
tiles = {}
def high(x, y):
    t = (int(x) // 256, int(y) // 256)
    if t not in tiles: tiles[t] = Image.open(E + '%d_%d.png' % t).convert('RGB').load()
    r, g, b = tiles[t][int(x) % 256, int(y) % 256]; return r * 256 + g + b / 256 - 32768
def relief(lon, lat):
    x, y = px(lon, lat); step = 7000 / (156543 * math.cos(math.radians(lat)) / 2 ** Z) / 3
    h = [max(0, high(x + i * step, y + j * step)) for i in range(-3, 4) for j in range(-3, 4) if i * i + j * j <= 9]; h.sort()
    return h[-3] - h[2]
WOODS = {'APPALACHIAN MTS.', 'LES LAURENTIDES', 'CANADIAN SHIELD', 'Superior Upland', 'CASCADE RANGE', 'COAST MOUNTAINS', 'COAST RANGES', 'COLUMBIA MTS.', 'Klamath Mts.', 'Adirondack Mts.', 'FRASER PLATEAU', 'Ouachita Mts.', 'CUMBERLAND PLAT.', 'Nova Scotia', 'Blue Ridge', 'Gaspé Peninsula'}
DRY = {'GREAT BASIN', 'CHIHUAHUAN DESERT', 'SONORAN DESERT', 'COLORADO PLATEAU', 'Black Rock Desert', 'Big Bend', 'Great Salt Lake Desert', 'Mogollon Rim'}
def kind(lon, lat):
    if urban.at(lon, lat): return 'u'
    if near(lon, lat, 2): return 'c'
    z = region.at(lon, lat); r = relief(lon, lat)
    dry = z & DRY or -117.6 < lon < -114 and 33 < lat < 37 or -109 < lon < -104.8 and 31 < lat < 36
    if r > (900 if dry else 420): return 'm'
    if dry: return 'd'
    if z & WOODS and not (lat < 40 and lon < -119 and r < 150): return 'f'
    if r > 110: return 'h'
    return 'f' if 'COASTAL PLAIN' in z and lat < 37.5 and lon > -94 else 'p'
def decode(s):
    at = lat = lon = 0; out = []
    while at < len(s):
        v = []
        for _ in 'ab':
            n = k = 0
            while 1:
                b = ord(s[at]) - 63; at += 1; n |= (b & 31) << k; k += 5
                if b < 32: break
            v.append(~(n >> 1) if n & 1 else n >> 1)
        lat += v[0]; lon += v[1]; out.append((lat / 1e5, lon / 1e5))
    return out
def km(a, b): return math.hypot((a[1] - b[1]) * math.cos(math.radians((a[0] + b[0]) / 2)), a[0] - b[0]) * 111.2
def samples(p, step=2):
    out = [(0, p[0])]; far = 0
    for a, b in zip(p, p[1:]):
        d = km(a, b)
        while out[-1][0] + step <= far + d: k = (out[-1][0] + step - far) / d; out.append((out[-1][0] + step, (a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k)))
        far += d
    return out
if __name__ == '__main__':
    L = open(sys.argv[1], encoding='utf-8').read().split('\n'); need = set(); S = {}
    for i, l in enumerate(L):
        if l.startswith('ZT'):
            S[i] = samples(decode(l.split('\t')[2]))
            for _, (la, lo) in S[i]:
                x, y = px(lo, la); need |= {(int(x + a) // 256, int(y + b) // 256) for a in (-20, 20) for b in (-20, 20)}
    need = [t for t in need if not os.path.exists(E + '%d_%d.png' % t)]; print(len(need), 'tiles')
    if need:
        open('/tmp/tiles.txt', 'w').write('\n'.join('url = "https://elevation-tiles-prod.s3.amazonaws.com/terrarium/%d/%d/%d.png"\noutput = "%s%d_%d.png"' % (Z, *t, E, *t) for t in need))
        subprocess.run(['curl', '-s', '-Z', '--parallel-max', '12', '-K', '/tmp/tiles.txt'], check=True)
    from collections import Counter
    c = Counter()
    for i, s in S.items():
        k = [kind(lo, la) for _, (la, lo) in s]
        k = [max(set(w), key=lambda v: (w.count(v), v == k[n])) for n in range(len(k)) for w in [k[max(0, n - 2):n + 3]]]
        runs = []
        for (f, _), v in zip(s, k):
            c[v] += 1
            if not runs or runs[-1][1] != v: runs.append((f, v))
        L[i] = '\t'.join(L[i].split('\t')[:3]) + '\t' + ','.join('%d%s' % r for r in runs)
    open(sys.argv[2], 'w', encoding='utf-8').write('\n'.join(L)); print(c, sum(len(l.split('\t')[3]) for l in L if l.startswith('ZT')), 'bytes')
