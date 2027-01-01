"""Makes assets/roads.txt: the interstates and other major roads of the United States, for Roads.java.

  python tools/make_roads.py FOLDER [assets/roads.txt]

FOLDER has TIGER/Line of the US Census Bureau: tl_2025_NN_prisecroads.zip of every state as NN.zip, from https://www2.census.gov/geo/tiger/TIGER2025/PRISECROADS/
(360 MB; ask for one after the other). It isn't copyrighted, but the Bureau has to be named as the source: the app does so on the map. One road a line, tab separated:

  R  I or U  points       an interstate, or another freeway or US highway. The points are an "encoded polyline" with five decimals, as in assets/boston.txt

Both sides of a divided road become one line: on the map they lie on top of each other until zoom 13 or so.
"""
import glob, math, os, struct, sys, zipfile


def records(path):
    """The names and lines of a zipped shapefile: (kind, name, class, [(lat, lon), ...]) for each part."""
    with zipfile.ZipFile(path) as z:
        base = [n for n in z.namelist() if n.endswith('.shp')][0][:-4]
        shp, dbf = z.read(base + '.shp'), z.read(base + '.dbf')
    count, head, size = struct.unpack('<IHH', dbf[4:12])
    fields, at, off = {}, 32, 1
    while dbf[at] != 13:
        fields[dbf[at:at + 11].split(b'\0')[0].decode()] = (off, dbf[at + 16]); off += dbf[at + 16]; at += 32
    def field(i, name):
        o, n = fields[name]; o += head + i * size
        return dbf[o:o + n].decode('utf-8', 'replace').strip()
    at = 100
    for i in range(count):
        words = struct.unpack('>I', shp[at + 4:at + 8])[0]; r = at + 8; at = r + words * 2
        if struct.unpack('<I', shp[r:r + 4])[0] != 3: continue
        parts, points = struct.unpack('<II', shp[r + 36:r + 44])
        starts = list(struct.unpack('<%dI' % parts, shp[r + 44:r + 44 + 4 * parts])) + [points]
        xy = struct.unpack('<%dd' % (2 * points), shp[r + 44 + 4 * parts:r + 44 + 4 * parts + 16 * points])
        for a, b in zip(starts, starts[1:]):
            yield field(i, 'RTTYP'), field(i, 'FULLNAME'), field(i, 'MTFCC'), [(xy[2 * k + 1], xy[2 * k]) for k in range(a, b)]


def metres(p): return p[1] * 111320 * math.cos(math.radians(p[0])), p[0] * 110540


def simple(points, exact):
    """Douglas and Peucker: no point left out is farther off than so many meters."""
    flat = [metres((points[0][0], p[1])) [:1] + metres(p)[1:] for p in points]  # One scale for the whole line, or long ones would bend.
    keep, todo = {0, len(points) - 1}, [(0, len(points) - 1)]
    while todo:
        a, b = todo.pop()
        if b - a < 2: continue
        (ax, ay), (bx, by) = flat[a], flat[b]; dx, dy = bx - ax, by - ay; long = dx * dx + dy * dy; far = k = -1
        for i in range(a + 1, b):
            px, py = flat[i]; t = 0 if long == 0 else max(0, min(1, ((px - ax) * dx + (py - ay) * dy) / long))
            d = math.hypot(ax + dx * t - px, ay + dy * t - py)
            if d > far: far, k = d, i
        if far > exact: keep.add(k); todo += [(a, k), (k, b)]
    return [points[i] for i in sorted(keep)]


def fine(points, step):
    out = [points[0]]
    for a, b in zip(points, points[1:]):
        (ax, ay), (bx, by) = metres(a), metres(b); n = max(1, math.ceil(math.hypot(bx - ax, by - ay) / step))
        out += [(a[0] + (b[0] - a[0]) * i / n, a[1] + (b[1] - a[1]) * i / n) for i in range(1, n + 1)]
    return out


def length(points): return sum(math.dist(metres(a), metres(b)) for a, b in zip(points, points[1:]))


def cell(p, size): return int(p[0] * 110540 // size), int(p[1] * 111320 * math.cos(math.radians(round(p[0], 1))) // size)


def once(lines, same):
    """Without what runs beside a line that is there already: the other side of the road, or another number of the same one. Earlier lines stay whole."""
    seen, out = {}, []
    for number, points in enumerate(lines):
        points = fine(points, same / 2)
        beside = [any(seen.get((c[0] + i, c[1] + j), number) != number for i in (-1, 0, 1) for j in (-1, 0, 1)) for c in (cell(p, same) for p in points)]
        runs, start = [], 0   # [from, to, beside]. Where roads only cross or meet they are beside each other for a moment: that stays.
        for i in range(1, len(points) + 1):
            if i == len(points) or beside[i] != beside[start]: runs.append([start, i, beside[start] and i - start > 12 or beside[start] and i - start == len(points)]); start = i
        whole = []
        for r in runs:
            if whole and whole[-1][2] == r[2]: whole[-1][1] = r[1]
            else: whole.append(r)
        for p in points: seen.setdefault(cell(p, same), number)
        out += [points[max(0, a - 1):b + 1] for a, b, gone in whole if not gone and length(points[a:b]) > 2 * same]
    return out


def joined(lines):
    """Ends that meet become one line: fewer first points to spell out, and fewer calls to draw."""
    lines = [list(l) for l in lines]; key = lambda p: (round(p[0], 4), round(p[1], 4)); ends = {}
    for l in lines: ends.setdefault(key(l[0]), []).append(l); ends.setdefault(key(l[-1]), []).append(l)
    gone, out = set(), []
    for l in lines:
        if id(l) in gone: continue
        gone.add(id(l)); line = l[:]
        for _ in (0, 1):
            while True:
                more = next((m for m in ends.get(key(line[-1]), []) if id(m) not in gone), None)
                if more is None: break
                gone.add(id(more)); line += (more if key(more[0]) == key(line[-1]) else more[::-1])[1:]
            line.reverse()
        out.append(line)
    return out


def encode(points):
    out, was = [], (0, 0)
    for p in points:
        now = (round(p[0] * 1e5), round(p[1] * 1e5))
        for k in (0, 1):
            v = now[k] - was[k]; v = ~(v << 1) if v < 0 else v << 1
            while v >= 32: out.append(chr((32 | v & 31) + 63)); v >>= 5
            out.append(chr(v + 63))
        was = now
    return ''.join(out)


EXACT = {'I': 30, 'U': 60}   # So many meters a line may be off. A pixel is 60 m at zoom 11.
SHORT = {'I': 800, 'U': 2500}  # Shorter pieces are ramps, and ends that lie beside another road.


def major(kind, cls):
    """Interstates, and what else people drive far on: freeways by any name, and US highways."""
    return 'I' if kind == 'I' else 'U' if kind == 'U' or cls == 'S1100' else ''


def state(path, same=120):
    """Of one state: (I or U, name, points), no road beside another."""
    named = {}
    for kind, name, cls, points in records(path):
        what = major(kind, cls)
        if not what or not name or len(points) < 2: continue
        # "I- 95", "I- 95 Exp", "I- 95 Hov": express lanes lie beside the road. Business routes are streets in a town.
        words = name.replace('- ', '-').split()
        if 'Bus' in words or 'Spur' in words: continue
        named.setdefault((what, ' '.join(w for w in words if w not in ('Exp', 'Express', 'Hov', 'Byp', 'Alt'))), []).append(points)
    out = []
    for (what, name), lines in sorted(named.items()):
        for l in joined(once(sorted([simple(l, 5) for l in lines], key=length, reverse=True), same)): out.append((what, name, l))
    out.sort(key=lambda r: (r[0], -length(r[2])))  # Roads that share their asphalt: interstates win.
    done = []
    for what in 'IU':
        before = [l for w, _, l in out if w == 'I'] if what == 'U' else []
        mine = [l for w, _, l in out if w == what]
        names = {}
        for w, name, l in out:
            if w == what:
                for p in fine(l, same / 2): names.setdefault(cell(p, same / 2), name)
        skip = len(once(before, same)) if before else 0
        for l in once(before + mine, same)[skip:]:
            middle = fine(l, same / 2); done.append((what, names.get(cell(middle[len(middle) // 2], same / 2), ''), l))
    return done


if __name__ == '__main__':
    named = {}
    for path in sorted(glob.glob(os.path.join(sys.argv[1], '[0-9][0-9].zip'))):
        for what, name, l in state(path): named.setdefault((what, name), []).append(l)
        print(os.path.basename(path), flush=True)
    out, to = [], sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'assets', 'roads.txt')
    for (what, name), lines in sorted(named.items()):
        for l in joined(lines):   # Across the borders of states.
            if length(l) > SHORT[what]: out.append((what, simple(l, EXACT[what])))
    with open(to, 'w', encoding='utf-8', newline='\n') as f:
        f.write('# Interstates and major roads. Source: US Census Bureau, TIGER/Line 2025. Made by tools/make_roads.py\n')
        for what, l in out: f.write('R\t%s\t%s\n' % (what, encode(l)))
    for w in 'IU': print(w, '%d lines, %d points, %.0f km' % (sum(a == w for a, _ in out), sum(len(l) for a, l in out if a == w), sum(length(l) for a, l in out if a == w) / 1000))
    print(os.path.getsize(to), 'bytes')
