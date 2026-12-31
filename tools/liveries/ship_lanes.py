"""Which way ships really sail between two ports. Lines Q way of the livery file; lanes.txt holds them: PORT>PORT|lat,lon lat,lon ..., without the ports, the most sailed way first.

python tools/liveries/ship_lanes.py STOPS.json TRACKS [REPORTS]   writes lanes.txt anew
STOPS.json   as for ship_usual.py
TRACKS       a folder of tracks/<number>-<n>.json, one place in 2 hours over a year: tools/ports/year.py fetch
REPORTS      a folder of weather reports, *.csv with number,time,latitude,longitude: they fill the holes out at sea. `ship_lanes.py reports REPORTS CALLS.json` fetches them
             from NOAA, 20 days at a time and slowly (CALLS.json: {call sign: number}).

Of all sailings from one port to the next the one is taken that the others keep closest to; its holes are filled from others. Up to three ways, when a fair share takes another; one that sails
a fifth farther than the shortest only passes the time and doesn't count.
Then it is thinned to 2.5 km. Measured in December 2026 on sailings it wasn't made from: see docs/drawings/ports.md, "Sea lanes"."""
import collections, csv, glob, json, os, statistics as S, subprocess, sys, time, datetime as D
import math
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from ship_usual import hours, legs
NEAR, HOLE, DAYS = 15, 110, 400  # km from a port where a lane begins; a longer hole, in km, is filled


def km(a, b): return math.hypot(((b[1] - a[1] + 180) % 360 - 180) * math.cos(math.radians((a[0] + b[0]) / 2)), b[0] - a[0]) * 111.2


def beside(p, a, b):
    """How far p is from the line a-b, in km."""
    c = math.cos(math.radians(p[0])) * 111.2; f = lambda q: (((q[1] - p[1] + 180) % 360 - 180) * c, (q[0] - p[0]) * 111.2)
    (x, y), (u, v) = f(a), f(b); dx, dy = u - x, v - y; n = dx * dx + dy * dy
    k = 0 if n == 0 else max(0, min(1, -(x * dx + y * dy) / n)); return math.hypot(x + k * dx, y + k * dy)


def off(p, line): return min(beside(p, a, b) for a, b in zip(line, line[1:]))


def tracks(folder, reports=None):
    """number -> [(hours, lat, lon, whether it is from a weather report, which only knows the tenth of a degree)]"""
    out = collections.defaultdict(list); more = collections.defaultdict(list)
    for f in glob.glob(os.path.join(folder, '*.json')):
        try: d = json.load(open(f))
        except ValueError: continue
        if not d.get('geometry'): continue
        c = d['geometry']['coordinates']; c = [c] if d['geometry']['type'] == 'Point' else c
        out[str(d['properties']['mmsi'])] += [(hours(t), y, x) for t, (x, y) in zip(d['properties']['times'], c)]
    for f in glob.glob(os.path.join(reports, '*.csv')) if reports else []:
        for r in csv.reader(open(f)):
            if len(r) == 4 and r[0].isdigit(): more[r[0]].append((hours(r[1]), float(r[2]), float(r[3])))
    done = {}
    for m, a in out.items():  # A report in between, unless a ship couldn't have got there.
        x = []
        for t, y, z, rough in sorted([(*p, 0) for p in set(a)] + [(*p, 1) for p in set(more.get(m, []))]):
            if x:
                h = t - x[-1][0]; wild = km((y, z), x[-1][1:3]) > 48 * h + 12
                if rough and (h < 0.7 or wild): continue
                if wild and x[-1][3]: x.pop()
            x.append((t, y, z, rough))
        done[m] = x
    return done


def sailings(stops, at, tr):
    ports = list(at.items()); out = collections.defaultdict(list)
    for m, s in stops.items():
        for before, p, stay, q, sail, gone in legs(s, at):
            if p not in at or q not in at or km(at[p], at[q]) < 120: continue
            whole = [z for z in tr.get(m, []) if gone <= z[0] <= gone + sail and km(z[1:], at[p]) > NEAR and km(z[1:], at[q]) > NEAR]
            # One that lies still on the way has called somewhere that isn't in the list, or passes the time.
            if any(b[0] - a[0] > 1.2 and km(a[1:], b[1:]) < 9 * (b[0] - a[0]) for a, b in zip(whole, whole[1:]) if b[0] - a[0] < 9): continue
            x = [z[1:] for z in whole]
            if any(km(z, o) < 5 and not z[2] for z in x for n, o in ports if n != p and n != q and abs(o[0] - z[0]) < 0.05) and km(at[p], at[q]) > 700: continue
            x = clean(clean(x, at[p])[::-1], at[q])[::-1]
            if x: out[p, q].append((gone, m, x))
    for v in out.values(): v.sort()
    return out


def clean(x, port):
    """Near a port only what leads away from it: some wait or turn there. The chart finds the way round what is between."""
    last = max([i for i, z in enumerate(x) if km(z, port) < 100], default=-1); out = []; least = 1e9
    for z in x[:last + 1][::-1]:
        if km(z, port) < least - 3: least = km(z, port); out.append(z)
    x = out[::-1] + x[last + 1:]; i = 0
    while i < len(x):  # A round at sea, back to where it was.
        way = 0; j = i
        for k in range(i + 1, min(len(x), i + 25)):
            way += km(x[k - 1], x[k])
            if way > 50 and km(x[i], x[k]) < 0.5 * way: j = k
        del x[i + 1:j]; i += 1
    return x


def lane(a, b, some):
    """The sailing that the others keep closest to, with its holes filled from others. (points, longest hole left in km)"""
    a, b = (*a, 0), (*b, 0); all_ = [([a] + x + [b], x) for _, _, x in some[-40:]]; best = None
    for i, (line, x) in enumerate(all_):
        d = [min(40, off(z, line)) for j, o in enumerate(all_) if j != i for z in o[1][::max(1, len(o[1]) // 12)]]
        c = (S.mean(d) if d else 0) + 4 * S.mean(z[2] for z in x) + max(0, max(map(km, line, line[1:])) - 90) / 12
        if best is None or c < best[0]: best = (c, i)
    line = all_[best[1]][0]; out = [line[0]]
    for p, q in zip(line, line[1:]):
        if km(p, q) > HOLE:
            fill = []
            for j, (l, x) in enumerate(all_):
                if j == best[1] or off(p, l) > 25 or off(q, l) > 25: continue
                on = [z for z in x if 12 < km(z, p) < km(p, q) and 12 < km(z, q) < km(p, q)]
                if len(on) > len(fill): fill = on
            out += sorted(fill, key=lambda z: km(z, p) - km(z, q))
        out.append(q)
    out = [a] + clean(clean(out[1:-1], a)[::-1], b)[::-1] + [b]
    for _ in range(2):  # Tenths of a degree make stairs.
        out = [out[0]] + [((x[0] + 2 * y[0] + z[0]) / 4, (x[1] + 2 * y[1] + z[1]) / 4, 1) if y[2] and km(x, z) < 140 and abs(x[1] - z[1]) < 90 else y for x, y, z in zip(out, out[1:], out[2:])] + [out[-1]]
    return thin(out, 2.5), max(map(km, out, out[1:]))


def length(l): return sum(map(km, l, l[1:]))


def lanes(a, b, some):
    long = [sum(map(km, [a] + x, x + [b])) for _, _, x in some]; least = min(long)
    left = [s for s, l in zip(some, long) if l < 1.2 * least]; out = []; near = max(18, 0.025 * km(a, b))
    while left and len(out) < 3 and (not out or len(left) >= 3):
        l, hole = lane(a, b, left); mine = [s for s in left if S.mean(off(z, l) for z in s[2]) <= near]
        if out and (len(mine) < max(3, 0.15 * len(some)) or length(l) > 1.12 * length(out[0][1])): break
        out.append((len(mine), l, hole)); left = [s for s in left if s not in mine]
        if not mine: break
    return sorted(out, key=lambda o: -o[0])


def thin(l, most):
    if len(l) < 3: return l
    far = lambda z: beside(z, l[0], l[-1]) - 3 * z[2]; i = max(range(1, len(l) - 1), key=lambda i: far(l[i]))
    return thin(l[:i + 1], most)[:-1] + thin(l[i:], most) if far(l[i]) > most else [l[0], l[-1]]


def make(stops, at, tr):
    out = []
    for (p, q), some in sorted(sailings(stops, at, tr).items()):
        for n, l, hole in lanes(at[p], at[q], some):
            # One seen a single time counts only without a long hole: nothing says that it isn't a detour.
            if len(some) < 3 and hole > 200 or len(l) < 3: continue
            out.append((f'{p}>{q}', ' '.join(f'{y:.2f},{x:.2f}' for y, x, _ in l[1:-1])))
    return out


def lines():
    """(ports, places) for the livery file. Ports that the file doesn't have are an error."""
    from ship_ports import ports
    known = {p[0] for p in ports()}; out = []
    for l in open(os.path.join(HERE, 'lanes.txt'), encoding='utf-8'):
        if l[0] == '#': continue
        who, way = l.strip().split('|')
        assert set(who.split('>')) <= known and all(abs(float(a)) <= 80 for a in way.replace(',', ' ').split(' ')[::2]), l
        out.append((who, way))
    return out


def reports(folder, calls):
    calls = {k: v for k, v in json.load(open(calls)).items() if k and k.isalnum()}; os.makedirs(folder, exist_ok=True); day = D.date.today()
    for i in range(9):
        a, b = day - D.timedelta(20 * i + 20), day - D.timedelta(20 * i); to = os.path.join(folder, f'{a}.csv')
        r = subprocess.run(['curl', '-s', '-f', '--compressed', '-m', '300', '-A', 'FlightFrame/1.0', 'https://osmc.noaa.gov/erddap/tabledap/OSMC_flattened.csv0?platform_code,time,latitude,longitude'
                            f'&time%3E={a}T00:00:00Z&time%3C={b}T00:00:00Z&platform_code=~%22{"%7C".join(calls)}%22'], capture_output=True, text=True)
        rows = [x.split(',') for x in r.stdout.splitlines()]
        with open(to, 'w') as f: f.writelines(','.join([calls[x[0]]] + x[1:]) + '\n' for x in rows if len(x) == 4 and x[0] in calls)
        print(a, len(rows)); time.sleep(3)


def main(stops, folder, more=None):
    from ship_ports import ports
    at = {p[0]: (float(p[2]), float(p[3])) for p in ports()}
    stops = {n: [x if x[0] in at else ['?'] + x[1:] for x in s['stops']] for n, s in json.load(open(stops, encoding='utf-8'))['ships'].items()}
    out = make(stops, at, tracks(folder, more))
    with open(os.path.join(HERE, 'lanes.txt'), 'w', encoding='utf-8') as f:
        f.write('# Which way ships really sail, made by ship_lanes.py, which explains it.\n')
        f.writelines(a + '|' + b + '\n' for a, b in out)
    print(len(out), 'ways,', sum(len(a) + len(b) + 7 for a, b in out) // 1024, 'KB')


if __name__ == '__main__':
    if sys.argv[1] == 'reports': reports(*sys.argv[2:])
    else: main(*sys.argv[1:])
