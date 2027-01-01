"""Makes assets/boston.txt: the lines and stations of Boston's trains, from the MBTA's own timetable service.

  python tools/make_boston.py        asks api-v3.mbta.com six times, without a key

Run it again when a line or station opens. Data: MassDOT/MBTA, under the MassDOT Developers License Agreement, which wants them named.
Nothing of their logos or marks is taken. One thing a line, tab separated:

  L  route  name  kind  color      kind: s subway, t streetcar, c commuter rail. The colors are near those of the lines, light enough for the night map
  W  route  points                 a way its trains take, in direction 0, as an "encoded polyline" with five decimals
  P  color  kind  points           what is drawn: the same without what another way of that color has already
  S  code  name  lat  lon  kinds  ids   a station, and the ids of its platforms, as the live data names those
"""
import json, math, os, time, urllib.parse, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'assets', 'boston.txt')
COLORS = {'Red': '#f0544a', 'Mattapan': '#f0544a', 'Orange': '#f59a23', 'Blue': '#5b9bf0', 'Green': '#3dbd78', 'CR': '#c77fd0'}
KINDS = {0: 't', 1: 's', 2: 'c'}
EXACT = 10      # Meters that a line may be off after points were left out.
SAME = 35       # Meters within which two ways run along the same track.


def ask(path, **what):
    url = 'https://api-v3.mbta.com/%s?%s' % (path, urllib.parse.urlencode(what))
    with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'FlightFrame/1.0'}), timeout=60) as r: out = json.load(r)
    time.sleep(4)   # 20 a minute are allowed.
    return out


def decode(s):
    out, i, at = [], 0, [0, 0]
    while i < len(s):
        for k in (0, 1):
            v = shift = 0
            while True:
                b = ord(s[i]) - 63; i += 1
                v |= (b & 31) << shift; shift += 5
                if b < 32: break
            at[k] += ~(v >> 1) if v & 1 else v >> 1
        out.append((at[0] / 1e5, at[1] / 1e5))
    return out


def encode(points):
    out, was = '', (0, 0)
    for p in points:
        now = (round(p[0] * 1e5), round(p[1] * 1e5))
        for k in (0, 1):
            v = now[k] - was[k]; v = ~(v << 1) if v < 0 else v << 1
            while v >= 32: out += chr((32 | v & 31) + 63); v >>= 5
            out += chr(v + 63)
        was = now
    return out


def flat(p): return p[1] * 111320 * math.cos(math.radians(42.3)), p[0] * 110540   # Meters. Good enough within a city.


def off(p, a, b):
    """Meters from p to the line between a and b."""
    (px, py), (ax, ay), (bx, by) = flat(p), flat(a), flat(b)
    dx, dy = bx - ax, by - ay; long = dx * dx + dy * dy
    t = 0 if long == 0 else max(0, min(1, ((px - ax) * dx + (py - ay) * dy) / long))
    return math.hypot(ax + dx * t - px, ay + dy * t - py)


def simple(points):
    keep, todo = {0, len(points) - 1}, [(0, len(points) - 1)]
    while todo:
        a, b = todo.pop()
        if b - a < 2: continue
        far, k = max((off(points[i], points[a], points[b]), i) for i in range(a + 1, b))
        if far > EXACT: keep.add(k); todo += [(a, k), (k, b)]
    return [p for i, p in enumerate(points) if i in keep]


def fine(points, step=40):
    """With a point at least every so many meters, so that it can be told piece by piece what is drawn already."""
    out = [points[0]]
    for a, b in zip(points, points[1:]):
        (ax, ay), (bx, by) = flat(a), flat(b); n = max(1, math.ceil(math.hypot(bx - ax, by - ay) / step))
        out += [(a[0] + (b[0] - a[0]) * i / n, a[1] + (b[1] - a[1]) * i / n) for i in range(1, n + 1)]
    return out


def new(points, drawn):
    """The pieces of a way that no line drawn before covers."""
    cells = {}
    for line in drawn:
        for p in fine(line): cells.setdefault((int(flat(p)[0] // 80), int(flat(p)[1] // 80)), []).append(flat(p))
    def had(p):
        x, y = flat(p); cx, cy = int(x // 80), int(y // 80)
        return any(math.hypot(q[0] - x, q[1] - y) < SAME for i in (-1, 0, 1) for j in (-1, 0, 1) for q in cells.get((cx + i, cy + j), ()))
    points = fine(points); known = [had(p) for p in points]; out, now = [], []
    for i, p in enumerate(points):
        if not known[i]:
            if not now and i: now.append(points[i - 1])   # From where it leaves the other.
            now.append(p)
        elif now: out.append(now + [p]); now = []
    if now: out.append(now)
    return [o for o in out if len(o) > 3]


def main():
    routes = [r for r in ask('routes', **{'filter[type]': '0,1,2'})['data'] if r['attributes'].get('listed_in_gtfs', True)]
    ids = [r['id'] for r in routes]
    got = ask('route_patterns', **{'filter[route]': ','.join(ids), 'include': 'representative_trip.shape'})
    trips = {i['id']: i for i in got['included'] if i['type'] == 'trip'}
    shapes = {i['id']: i['attributes']['polyline'] for i in got['included'] if i['type'] == 'shape'}
    ways = {}
    for p in sorted(got['data'], key=lambda p: p['attributes']['sort_order']):
        a = p['attributes']; route = p['relationships']['route']['data']['id']
        if route not in ids or a['direction_id'] != 0 or a['typicality'] not in (1, 2, 3, 5): continue   # 4 is for detours.
        shape = trips[p['relationships']['representative_trip']['data']['id']]['relationships']['shape']['data']
        if shape: ways.setdefault(route, {})[shape['id'].replace('canonical-', '')] = simple(decode(shapes[shape['id']]))
    out, drawn = ['# The lines and stations of Boston\'s trains. Data: MassDOT/MBTA. Made by tools/make_boston.py'], {}
    for r in routes:
        a = r['attributes']
        if r['id'] not in ways: continue
        color = COLORS[r['id'].split('-')[0]]; kind = KINDS[a['type']]
        out.append('\t'.join(('L', r['id'], a['long_name'], kind, color)))
        have = []
        for w in sorted(ways[r['id']].values(), key=lambda w: -sum(math.dist(flat(x), flat(y)) for x, y in zip(w, w[1:]))):
            if all(any(off(p, x, y) < SAME for v in have for x, y in zip(v, v[1:])) for p in fine(w, 200)) and have and inside(w, have): continue
            have.append(w); out.append('\t'.join(('W', r['id'], encode(w))))
            for piece in new(w, drawn.setdefault(color, [])): drawn[color].append(piece); out.append('\t'.join(('P', color, kind, encode(simple(piece)))))
    got = ask('stops', **{'filter[route_type]': '0,1,2', 'include': 'parent_station'})
    homes = {i['id']: i for i in got.get('included', []) if i['type'] == 'stop'}; stations = {}
    for s in got['data']:
        up = s['relationships']['parent_station']['data']; home = homes.get(up['id']) if up else s
        if s['attributes']['location_type'] != 0 or s['attributes']['vehicle_type'] not in KINDS or home is None: continue
        one = stations.setdefault(home['id'], (home['attributes'], set(), []))
        one[1].add(KINDS[s['attributes']['vehicle_type']]); one[2].append(s['id'])
    codes = sorted(stations)   # Some platforms, above all at the ends of lines, are only told of by their station.
    for i in range(0, len(codes), 100):
        for c in ask('stops', **{'filter[id]': ','.join(codes[i:i + 100]), 'include': 'child_stops'}).get('included', []):
            a, up = c['attributes'], c['relationships'].get('parent_station', {}).get('data')
            if up and up['id'] in stations and a['location_type'] == 0 and a['vehicle_type'] in KINDS and c['id'] not in stations[up['id']][2]: stations[up['id']][2].append(c['id'])
    for code, (a, kinds, platforms) in sorted(stations.items()):
        out.append('\t'.join(('S', code, a['name'], '%.5f' % a['latitude'], '%.5f' % a['longitude'], ''.join(sorted(kinds)), ','.join(sorted(platforms)))))
    for l in out: assert '\n' not in l
    with open(OUT, 'w', encoding='utf-8', newline='\n') as f: f.write('\n'.join(out) + '\n')
    print({k: sum(l[0] == k for l in out) for k in 'LWPS'}, os.path.getsize(OUT), 'bytes')


def inside(w, have):
    """Whether one of those ways goes all along this one, not only several together."""
    return any(all(any(off(p, x, y) < SAME for x, y in zip(v, v[1:])) for p in fine(w, 200)) for v in have)


if __name__ == '__main__': main()
