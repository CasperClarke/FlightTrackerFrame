"""The lines and stations of a city whose live data is GTFS-realtime: assets/denver.txt, out of its published timetable.

  python tools/make_city.py denver              downloads the timetable, about 20 MB, and writes the file
  python tools/make_city.py denver gtfs.zip     the same from a file that is there already
  python tools/make_city.py pittsburgh          writes build/pittsburgh.txt, for comparing it with what the app makes

Pittsburgh's file never goes into the repository or the app: its license wants everybody who gets the data to agree first. Each frame makes its own, in
Timetable.java, which has to do the same as this script. tools/checks/run.sh CitiesChecks says how to compare them.

Run it again when the city opens, closes or renames something, above all after a new timetable (Denver: January, May and August or September).
Boston has its own script, make_boston.py: the MBTA's interface knows more than a timetable. The formats are the same, tab separated:

  L  route  name  kind  color  km/h  meters           a line. kind: t light rail, c commuter rail. How fast it goes between stations, how long a train is
  T  route  direction  usual  stations               where its trains end, the most common first. usual: 1 when nearly all end at that one, else 0
  W  route  encoded polyline                         where its trains run, toward the end of direction 0
  P  color  kind  encoded polyline  side             a piece to draw. side: how many widths beside the track, where several lines share it
  S  code  name  lat  lon  kinds  platforms          a station. u among its kinds: it is below ground
"""
import collections, csv, io, math, os, re, sys, urllib.request, zipfile
sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_boston import decode, encode, flat, fine, simple, off, SAME

CITIES = {
    'denver': {
        'gtfs': 'https://www.rtd-denver.com/files/gtfs/google_transit.zip',
        'head': ["The lines and stations of Denver's trains. Data: Regional Transportation District (RTD), Denver, under its license for open data. Made by tools/make_city.py"],
        # The published colors, lighter where they are too dark to see on a satellite picture.
        'lines': {'101C': ('C Line', 't', '#f79239'), '101D': ('D Line', 't', '#2fae74'), '101E': ('E Line', 't', '#a07fd8'), '101T': ('T Line', 't', '#e0574f'), '101H': ('H Line', 't', '#5b8fe0'), '101L': ('L Line', 't', '#f2d23c'),
                  '103W': ('W Line', 't', '#27b9c9'), '107R': ('R Line', 't', '#c4d600'), '113B': ('B Line', 'c', '#6cc04a'), '113G': ('G Line', 'c', '#f6b221'), '117N': ('N Line', 'c', '#c565d8'), 'A': ('A Line', 'c', '#57c1e9')},
        'pace': {'t': (40, 50), 'c': (60, 52)}, 'below': (),
    },
    'pittsburgh': {
        'gtfs': 'https://www.rideprt.org/developerresources/gtfs.zip',
        # The license wants exactly this on whatever is made of the data.
        'head': ["The lines and stations of Pittsburgh's light rail. Made by tools/make_city.py",
                 'Reproduced with permission granted by Pittsburgh Regional Transit (PRT). The information has been provided by means of a nonexclusive, limited, and revocable license granted by PRT. PRT does not guarantee the accuracy, adequacy, completeness, or usefulness of any information. PRT provides this information "as is" without warranty of any kind, express or implied, including, but not limited to, warranties of merchantability or fitness for a particular purpose and assumes no responsibility for anyone\'s use of the information.',
                 'Whoever takes this file has to agree to https://www.rideprt.org/policies/developer-license-agreement/'],
        'lines': {'RED': ('Red Line', 't', '#f0544a'), 'BLUE': ('Blue Line', 't', '#35c5f0'), 'SLVR': ('Silver Line', 't', '#d3d7da')},
        'pace': {'t': (30, 27)}, 'below': ('Gateway', 'Wood Street', 'Steel Plaza', 'North Side'),
    },
}
RARE = 0.03      # A way that fewer of a line's trains take is left out: to the yard, or around works.
SURE = 0.85      # When so many trains of a direction end at the same station, one of which nobody knows more is said to go there.
SHORT = 6        # Points of 40 m: a shorter piece that fewer or more lines share isn't drawn apart.


def name(s):
    """As people write it: without Station, platforms and capitals."""
    s = re.sub(r'\s+', ' ', re.sub(r'\s+((Track|Gate|Platform)\s+\w+|[NSEW]-Bound)$', '', s.strip()))
    if s.upper() == s: s = re.sub(r"[A-Z][A-Z']*", lambda w: w[0][0] + w[0][1:].lower(), s)
    s = re.sub(r'^St\b(?!\.)', 'St.', re.sub(r'\bMt\b(?!\.)', 'Mt.', s))
    s = re.sub(r'\bAt\b', 'at', s).replace('Mclaughlin', 'McLaughlin').replace('Mcneilly', 'McNeilly')
    return s if s in ('Union Station',) else re.sub(r'\s+(Station|Stn)$', '', s)


def length(w): return sum(math.dist(flat(a), flat(b)) for a, b in zip(w, w[1:]))


class Near:
    """Whether a point is near some way, asked for thousands of points."""
    def __init__(self, ways):
        self.cells = collections.defaultdict(list)
        for w in ways:
            for p in fine(w, 20): x, y = flat(p); self.cells[int(x // 80), int(y // 80)].append((x, y))
    def has(self, p, metres=SAME):
        x, y = flat(p); a, b = int(x // 80), int(y // 80)
        return any(math.hypot(u - x, v - y) < metres for i in (-1, 0, 1) for j in (-1, 0, 1) for u, v in self.cells.get((a + i, b + j), ()))


def runs(ways, order):
    """All track once, cut where other lines join or leave: what lines run on it, and the points."""
    near = {r: Near(ways[r]) for r in order}; out, done = [], []
    for r in order:
        for w in ways[r]:
            had, points = Near(done), fine(w); what = [None if had.has(p) else tuple(o for o in order if near[o].has(p)) for p in points]
            i = 0
            while i < len(what):        # Short ones belong to what is before them.
                j = i
                while j < len(what) and what[j] == what[i]: j += 1
                if j - i < SHORT and i: what[i:j] = [what[i - 1]] * (j - i)
                i = j
            i = 0
            while i < len(what):
                j = i
                while j < len(what) and what[j] == what[i]: j += 1
                if what[i] and j - i > 2: out.append((what[i], points[max(0, i - 1):j + 1]))
                i = j
            done.append(w)
    return out


def main(city, path=None):
    c = CITIES[city]
    if path is None: path = io.BytesIO(urllib.request.urlopen(urllib.request.Request(c['gtfs'], headers={'User-Agent': 'FlightFrame/1.0'}), timeout=300).read())
    z = zipfile.ZipFile(path)
    table = lambda n: csv.DictReader(io.TextIOWrapper(z.open(n), 'utf-8-sig'))
    rail = {r['route_id']: r for r in table('routes.txt') if r['route_type'] in ('0', '1', '2')}
    for r in rail: assert r in c['lines'], 'a new line: %s' % rail[r]
    trips = {t['trip_id']: t for t in table('trips.txt') if t['route_id'] in rail}
    order = [r for r in c['lines'] if any(t['route_id'] == r for t in trips.values())]
    wanted = collections.Counter((t['route_id'], t['direction_id'], t['shape_id']) for t in trips.values()); shapes = collections.defaultdict(list)
    for s in table('shapes.txt'):
        if any(s['shape_id'] == k[2] for k in wanted): shapes[s['shape_id']].append((int(s['shape_pt_sequence']), float(s['shape_pt_lat']), float(s['shape_pt_lon'])))
    shapes = {k: [p[1:] for p in sorted(v)] for k, v in shapes.items()}
    platforms, ends = set(), {}
    for s in table('stop_times.txt'):
        if s['trip_id'] not in trips: continue
        platforms.add(s['stop_id']); ends[s['trip_id']] = max(ends.get(s['trip_id'], (0, '')), (int(s['stop_sequence']), s['stop_id']))

    # Where its trains run. Those of the other direction only where they have a track of their own, a block away.
    ways = {}
    for r in order:
        many = sum(n for k, n in wanted.items() if k[0] == r); have = []
        for way in ('0', '1'):
            for (_, _, s), n in sorted(((k, n) for k, n in wanted.items() if k[0] == r and k[1] == way), key=lambda k: -length(shapes[k[0][2]])):
                w = shapes[s] if way == '0' else shapes[s][::-1]
                if n < RARE * many: continue
                if any(all(near.has(p, 2 * SAME) for p in fine(w, 200)) for near in [Near([h]) for h in have]): continue
                have.append(simple(w))
        ways[r] = have

    # Platforms of one station: those with the same parent, or the same name close by.
    stops = {s['stop_id']: s for s in table('stops.txt')}; stations = {}
    for p in sorted(platforms, key=lambda p: (len(p), p)):
        s = stops[p]; up = s.get('parent_station') or ''; at = (float(s['stop_lat']), float(s['stop_lon']))
        label = name(s['stop_name'])
        code = up or next((k for k, v in stations.items() if v[0] == label and math.dist(flat(v[1][0]), flat(at)) < 300), p)
        stations.setdefault(code, (label, [], [], set()))
        one = stations[code]; one[1].append(at); one[2].append(p)
        one[3].update(c['lines'][r][1] for r in order if Near(ways[r]).has(at, 120))
    last = {p: code for code, one in stations.items() for p in one[2]}

    out = ['# ' + h for h in c['head']]
    for r in order:
        label, kind, color = c['lines'][r]
        out.append('\t'.join(('L', r, label, kind, color, *map(str, c['pace'][kind]))))
        for way in ('0', '1'):
            n = collections.Counter(last[ends[i][1]] for i, t in trips.items() if t['route_id'] == r and t['direction_id'] == way)
            if n: out.append('\t'.join(('T', r, way, str(int(n.most_common(1)[0][1] >= SURE * sum(n.values()))), ','.join(k for k, _ in n.most_common()))))
        out += ['\t'.join(('W', r, encode(w))) for w in ways[r]]
    drawn = 0
    for lines, points in runs(ways, order):
        for i, r in enumerate(lines):
            out.append('\t'.join(('P', c['lines'][r][2], c['lines'][r][1], encode(simple(points)), '%g' % (i - (len(lines) - 1) / 2)))); drawn += len(simple(points))

    for code, (label, at, ids, kinds) in sorted(stations.items()):
        assert kinds, label + ' is on no line'
        out.append('\t'.join(('S', code, label, '%.5f' % (sum(a[0] for a in at) / len(at)), '%.5f' % (sum(a[1] for a in at) / len(at)), ''.join(sorted(kinds)) + ('u' if label in c['below'] else ''), ','.join(ids))))
    for b in c['below']: assert any(s[0] == b for s in stations.values()), b
    for l in out: assert '\n' not in l and l.isascii(), l
    to = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'build' if city == 'pittsburgh' else 'assets', city + '.txt')
    os.makedirs(os.path.dirname(to), exist_ok=True)
    with open(to, 'w', encoding='utf-8', newline='\n') as f: f.write('\n'.join(out) + '\n')
    print(city, {k: sum(l[0] == k for l in out) for k in 'LTWPS'}, drawn, 'points', os.path.getsize(to), 'bytes')
    print('  ' + ', '.join(s[0] for s in stations.values()))
    print('\n'.join('  ' + l for l in out if l[0] in 'LT'))


if __name__ == '__main__': main(*sys.argv[1:])
