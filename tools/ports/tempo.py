"""How fast real cruise ships leave and arrive: python3 tempo.py FOLDER   (about an hour, 12 questions a minute are allowed)

Takes two weeks of tracks of the ships in the livery file from Open Waters (no key), finds their calls at ports, takes those again minute by
minute, and prints the middle, slowest and fastest tenth of the speeds by the distance from the berth. AWAY, OPEN and HOME in Sea.java
come from this: 114 departures and arrivals of 31 ships at 33 places, December 2026. A second run goes on where the first ended.

Then it writes the lines of single ports into tools/liveries/ship_paces.py (MEASURED): every port with 3 calls, or 2 of different ships. The
fewer there are, the closer it stays to the usual speeds. With -n it asks for nothing and only uses what is in FOLDER; then all in it counts,
also what is older than two weeks, so keep the folder from month to month. At the end it tries every call against a table made from the calls of
other ships: "own" has to be smaller than "usual", or the new lines are no better than none.
"""
import datetime as D, glob, json, math, os, statistics as S, subprocess, sys, time
HERE = os.path.dirname(os.path.abspath(__file__))
BINS = [.05, .1, .25, .5, 1, 1.5, 2, 3, 5, 8, 12, 20, 30]

def km(a, b): return math.hypot((b[0] - a[0]) * math.cos(math.radians((a[1] + b[1]) / 2)), b[1] - a[1]) * 111.2
def clock(s): return D.datetime.fromisoformat(s.replace('Z', '+00:00')).timestamp()
def iso(t): return D.datetime.fromtimestamp(t, D.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')

def track(to, mmsi, query):
    if not os.path.exists(to):
        r = subprocess.run(['curl', '-sS', '-m', '40', '-A', 'FlightFrame/1.0', '-w', '%{http_code}', '-o', to + '.part', f'https://ais.openwaters.io/v1/vessels/{mmsi}/track?limit=1000&{query}'], capture_output=True, text=True)
        time.sleep(5.3)
        if r.stdout != '200': return []
        os.rename(to + '.part', to)
    d = json.load(open(to)); g, q = d['geometry'], d['properties']
    if not g or g['type'] != 'LineString': return []
    return [(clock(t), c, s) for t, c, s in zip(q['times'], g['coordinates'], q['sog']) if s is not None]

def saved(f):
    d = json.load(open(f)); g, q = d['geometry'], d['properties']
    return [(clock(t), c, s) for t, c, s in zip(q['times'], g['coordinates'], q['sog']) if s is not None] if g and g['type'] == 'LineString' else []

def calls(p):
    i = 0
    while i < len(p):
        j = i
        while p[i][2] < 0.6 and j + 1 < len(p) and km(p[i][1], p[j + 1][1]) < 0.12: j += 1
        if 2 * 3600 < p[j][0] - p[i][0] < 40 * 3600: yield p[i][0], p[j][0]
        i = j + 1

def minutes(p):
    """[(km from the berth along its way, minutes since it began to move)]; None with gaps. p begins at the berth."""
    m = next((k for k in range(1, len(p)) if km(p[k][1], p[0][1]) > 0.03), None)
    if m is None: return None
    d = km(p[m][1], p[0][1])  # The last report from the berth can be half an hour old: when it cast off follows from the first one after.
    out, far, begun = [(0, 0), (d, min(abs(p[m][0] - p[0][0]) / 60, max(1, d * 2 / max(0.8, p[m][2]) / 1.852 * 60)))], d, None
    for a, b in zip(p[m:], p[m + 1:]):
        dt = abs(b[0] - a[0]) / 60
        if dt > 6 and far < 8: return None
        far += km(a[1], b[1]); out.append((far, out[-1][1] + dt))
    return out if far > 10 else None

def ends(p, came, left):
    """Leaving and coming in, of a call from came to left; minutes() of each."""
    still = [k for k in range(len(p)) if came - 600 <= p[k][0] <= left + 600 and p[k][2] < 1]
    return (p[still[-1]][1], minutes(p[still[-1]:]), minutes(p[:still[0] + 1][::-1])) if still else None

def at(c, k):
    for (a, s), (b, t) in zip(c, c[1:]):
        if b >= k: return s + (t - s) * (k - a) / (b - a) if b > a else t

STEPS = [0, .1, .25, .5, 1, 1.5, 2, 3, 5, 8, 12, 16, 20, 30]  # Pieces of the way for a port's own table, in km from the berth.
sys.path.insert(0, HERE + '/../liveries')

def usual():
    from ship_paces import PACES
    return {f[2]: [tuple(map(float, q.split(','))) for q in f[3].split(' ')] for f in (l.split('|') for l in PACES.strip().split('\n')) if f[0] == '*' and f[2] != 'turn'}

def value(t, k):
    for (a, x), (b, y) in zip(t, t[1:]):
        if k <= b: return x + (y - x) * max(0, k - a) / (b - a)
    return 99

def normal(g, way, a, b, far):
    """The usual speed between a and b km from the berth, at 17 knots at sea, where the way in is far km long."""
    k = [a + (b - a) * (i + .5) / 40 for i in range(40)]
    return 40 / sum(1 / min(17, value(g['home'], q) if way == 'coming' else min(value(g['away'], q), value(g['open'], q - far))) for q in k)

def own(cs, g, way, far):
    """Speeds piece by piece from real calls. One call counts half, three count three quarters, the rest is what is usual."""
    out = []
    for a, b in zip(STEPS, STEPS[1:]):
        v = [(b - a) / (y - x) * 60 / 1.852 for x, y in ((at(c, a), at(c, b)) for c in cs) if x is not None and y is not None and y > x]
        n = normal(g, way, a, b, far); out.append(n * (S.median(v) / n) ** (len(v) / (len(v) + 1)) if v else n)
    return out

def takes(v, k): return sum((min(b, k) - a) / 1.852 / q * 60 for a, b, q in zip(STEPS, STEPS[1:], v) if a < k)

def ports(to):
    """{port: {way: [(ship, minutes())]}} of everything in the folder, and how long the way in of each port is, in km."""
    from ship_ports import PORTS; from ship_tracks import TRACKS
    P = [(f[0], float(f[3]), float(f[2])) for f in (l.split('|') for l in PORTS.strip().split('\n'))]; found, far = {}, {}
    for l in TRACKS.strip().split('\n'):
        c, _, w = l.split('|'); w = [tuple(map(float, q.split(',')))[::-1] for q in w.split(' ')]; far.setdefault(c, []).append(sum(km(a, b) for a, b in zip(w, w[1:])))
    for f in sorted(glob.glob(f'{to}/*-*.json')):
        u, came = os.path.basename(f)[:-5].split('-'); p = saved(f)
        stay = [c for c in calls(p) if abs(c[0] - int(came)) < 1800] or ([c for c in calls(saved(f'{to}/{u}.json')) if int(c[0]) == int(came)] if os.path.exists(f'{to}/{u}.json') else [])
        e = ends(p, *stay[0]) if stay else None
        if not e: continue
        k = min(P, key=lambda q: km(e[0], q[1:]))
        if km(e[0], k[1:]) > 14 or k[0] not in far: continue
        for way, c in zip(('leaving', 'coming'), e[1:]):
            if c: found.setdefault(k[0], {}).setdefault(way, []).append((u, c))
    return found, {k: S.median(v) for k, v in far.items()}

def write(to):
    found, far = ports(to); g = usual(); out = []; mid = [(a + b) / 2 for a, b in zip(STEPS, STEPS[1:])]
    text = lambda t: ' '.join(f'{k:g},{v:.1f}'.replace('.0 ', ' ') for k, v in t)
    for k in sorted(found):
        kinds = []
        for way, cs in found[k].items():
            if len(cs) < 3 and len({u for u, _ in cs}) < 2: continue
            v = [min(26, max(.5, q)) for q in own([c for _, c in cs], g, way, far[k])]; t = [(0, min(.8, v[0]))] + list(zip(mid, v)); kinds.append(way)
            if way == 'leaving':
                out.append(f'{k}||away|{text(t)}')  # It counts from the berth to 25 km out, so nothing else may hold the ship back there, but in a longer channel it goes on like that.
                out.append(f'{k}||open|' + ('0,26 1,26' if far[k] < 28 else text([(0, v[-1]), (5, min(26, v[-1] + 3)), (15, 26)])))
            else: out.append(f'{k}||home|' + text(t + ([(45, 26)] if far[k] < 40 else [(min(85, far[k]), v[-1]), (min(85, far[k]) + 15, 26)])))
        if len(kinds) == 2: out.append(f'{k}||turn|3')  # Part of it is in the speeds already. Any less, and a ship spins (look.sh ways).
    p = HERE + '/../liveries/ship_paces.py'; s = open(p, encoding='utf-8').read(); i = s.index('MEASURED = """') + 14
    open(p, 'w', encoding='utf-8').write(s[:i] + '\n' + '\n'.join(out) + '\n' + s[s.index('"""', i):])
    print(len({l[:5] for l in out}), 'ports with lines of their own')
    off = {'usual': [], 'own': []}
    for k, ways in found.items():
        for way, cs in ways.items():
            for u, c in cs:
                o = [q for w, q in cs if w != u]
                if len(o) < 2: continue
                for name, v in ('usual', [normal(g, way, a, b, far[k]) for a, b in zip(STEPS, STEPS[1:])]), ('own', own(o, g, way, far[k])):
                    off[name] += [abs(takes(v, q) / at(c, q) - 1) for q in (1, 2, 3, 5, 8, 12) if at(c, q)]
    print('time to and from the berth is off by, in the middle:', ', '.join(f'{n} {S.median(v):.0%}' for n, v in off.items() if v))

if __name__ == '__main__':
    to = sys.argv[1]
    if '-n' in sys.argv: write(to); sys.exit()
    os.makedirs(to, exist_ok=True); now = time.time(); found = {'leaving': [], 'coming': []}
    ships = [l[1:].split('\t')[0].split(',')[0] for l in open(os.path.join(HERE, '..', '..', 'assets', 'liveries.txt'), encoding='utf-8') if l[0] == 'B']
    for u in ships:
        for came, left in calls(track(f'{to}/{u}.json', u, 'from=' + iso(now - 14 * 86400))):
            p = track(f'{to}/{u}-{int(came)}.json', u, f'from={iso(came - 3 * 3600)}&to={iso(min(now, left + 3.5 * 3600))}&interval=60s')
            e = ends(p, came, left)
            if e: found['leaving'].append(e[1]); found['coming'].append(e[2])
    for way, all in found.items():
        all = [c for c in all if c]; print(way, len(all))
        for a, b in zip(BINS, BINS[1:]):
            v = [(b - a) / (y - x) * 60 / 1.852 for x, y in ((at(c, a), at(c, b)) for c in all) if x is not None and y is not None and y > x]
            if len(v) > 4: q = S.quantiles(v, n=10); print(f'  {a:5} to {b:<4} km  {len(v):4} ships  {q[4]:5.1f} knots, {q[0]:.1f} to {q[8]:.1f}')
    write(to)
