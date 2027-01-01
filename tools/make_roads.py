"""Makes a compact file of interstates and major roads. A trial for docs/roads-feasibility.md: no app reads it yet, and it writes only where it is told.

  python tools/make_roads.py OUT.txt tl_2025_us_primaryroads.zip --kinds I --exact 60
  python tools/make_roads.py OUT.txt tl_2025_25_prisecroads.zip --kinds IUS --exact 15 --box 42.1,-71.5,42.7,-70.7

The zip files are TIGER/Line of the US Census Bureau, not copyrighted, but the Bureau has to be named as the source. From https://www2.census.gov/geo/tiger/TIGER2025/ (PRIMARYROADS for the whole
country, PRISECROADS for a state). Kinds: I interstate, U US highway, S state highway, M other names. One thing a line, tab separated:

  R  kind  name  points       as an "encoded polyline" with five decimals, as in assets/boston.txt

Both sides of a divided road become one line: on the map they lie on top of each other until zoom 13 or so.
"""
import argparse, math, os, struct, zipfile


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


def roads(paths, kinds, exact, box=None, same=120):
    named = {}
    for path in paths:
        for kind, name, _, points in records(path):
            if kind not in kinds or not name: continue
            if box:
                run, runs = [], []
                for p in points:
                    if box[0] <= p[0] <= box[2] and box[1] <= p[1] <= box[3]: run.append(p)
                    else: runs.append(run); run = []
                runs.append(run)
            else: runs = [points]
            # "I- 95", "I- 95 Exp", "I- 95 Hov": express lanes lie beside the road.
            base = ' '.join(w for w in name.replace('- ', '-').split() if w not in ('Exp', 'Express', 'Hov', 'Spur', 'Bus', 'Byp', 'Alt'))
            named.setdefault((kind, base), []).extend(r for r in runs if len(r) > 1)
    out = []
    for (kind, name), lines in sorted(named.items()):
        for l in joined(once(sorted([simple(l, 5) for l in lines], key=length, reverse=True), same)): out.append((kind, name, l))
    # Roads that share their asphalt: the interstate's number wins, and names without a number come last.
    out.sort(key=lambda r: ('IUSCMO'.find(r[0]), -length(r[2])))
    done, rest = [], once([l for _, _, l in out], same)
    named = {}
    for kind, name, l in reversed(out):
        for p in fine(l, same / 2): named[cell(p, same / 2)] = kind, name
    for l in rest:
        middle = fine(l, same / 2); kind, name = named.get(cell(middle[len(middle) // 2], same / 2), ('O', ''))
        l = simple(l, exact)
        if length(l) > 300: done.append((kind, name, l))
    return done


if __name__ == '__main__':
    a = argparse.ArgumentParser()
    a.add_argument('out'); a.add_argument('zips', nargs='+'); a.add_argument('--kinds', default='I'); a.add_argument('--exact', type=float, default=60); a.add_argument('--box')
    a = a.parse_args()
    found = roads(a.zips, a.kinds, a.exact, [float(v) for v in a.box.split(',')] if a.box else None)
    with open(a.out, 'w', encoding='utf-8', newline='\n') as f:
        f.write('# US Census Bureau, TIGER/Line. Made by tools/make_roads.py\n')
        for kind, name, l in found: f.write('R\t%s\t%s\t%s\n' % (kind, name, encode(l)))
    print('%d lines, %d points, %.0f km, %d bytes' % (len(found), sum(len(l) for _, _, l in found), sum(length(l) for _, _, l in found) / 1000, os.path.getsize(a.out)))
