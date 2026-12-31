"""What ships usually do, for those that nobody hears: how long they stay in a port and where they go next. Lines Q usual of the livery file.

make() works them out from where ships really stopped, a file of this kind: {"ships": {number: {"stops": [[port, first seen, last seen, ...], ...]}}}.
A ship's trips repeat for a season, so newer ones count more. A leg on which a port nobody heard could be hidden is left out: one slower than SLOW.

usual.txt holds the result: number|steps, with ; between them:
  KYGEC 9.5 JMOCJ 17         from that port, after 9.5 hours, to the next, 17 hours away
  USMIA>KYGEC 9 MXCZM 20     the same when it came from the first one; written only when that makes a difference
  * 9.5 USMIA ~158           anywhere else: to its home port, where it is back 158 hours after it left; - instead when that varies or isn't known
Lines with the name of a cruise line instead of a number, and *: what most of its ships do from there, and most ships of all; for new ships, and ports where one hasn't been.
"""
import collections, datetime as D, json, math, os, statistics as S, sys
HERE = os.path.dirname(os.path.abspath(__file__))
SLOW, HALF, SEASON = 8, 45, 60  # In knots over the whole leg; after so many days a trip counts half; and in so many it stopped most often at its home port.


def lines():
    """The lines for the livery file, from usual.txt: (number, steps). Ports that the file doesn't have are an error."""
    from ship_ports import ports
    known = {p[0] for p in ports()} | {'*'}; out = []
    for l in open(os.path.join(HERE, 'usual.txt'), encoding='utf-8'):
        if l[0] == '#': continue
        n, all_ = l.strip().split('|')
        for s in all_.split(';'):
            at, stay, to, sails = s.split(' ')
            assert set(at.split('>')) | {to} <= known and 3 <= float(stay) <= 72, l
            if sails != '-': float(sails.lstrip('~'))
        out.append((n, all_))
    return out


def hours(t): return D.datetime.fromisoformat(t.replace('Z', '+00:00')).timestamp() / 3600


COMES, GOES = 1.6, 1.0  # A stop is seen in points two hours apart: it began that much before the first and ended that much after the last. In hours,
# typical of 1,065 arrivals and 980 departures of 2026 that were also recorded minute by minute. Other points need other numbers.


def real(stops):
    """The same stops with the times when the ship is likely to have tied up and left, but never into the one before or after."""
    out = []; at = [(hours(x[1]), hours(x[2])) for x in stops]
    f = lambda h: D.datetime.fromtimestamp(h * 3600, D.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')
    for i, x in enumerate(stops):
        a, b = at[i]; before = a - at[i - 1][1] if i else 99; after = at[i + 1][0] - b if i + 1 < len(at) else 99
        out.append([x[0], f(a - min(COMES, max(0, before) * 0.3)), f(b + min(GOES, max(0, after) * 0.3)), *x[3:]])
    return out


def km(a, b): return math.hypot(((b[1] - a[1] + 180) % 360 - 180) * math.cos(math.radians((a[0] + b[0]) / 2)), b[0] - a[0]) * 111.2


def legs(stops, at):
    """(port before or None, port, hours there, next, hours to it, when) for every leg without a hole. at: port -> place."""
    out = []; before = None
    for a, b in zip(stops, stops[1:]):
        p, q, gone = a[0], b[0], hours(b[1]) - hours(a[2]); far = km(at[p], at[q]) / 1.852 if p in at and q in at else 0
        whole = p != q and far and gone > 0 and far / gone > SLOW
        if whole: out.append((before, p, hours(a[2]) - hours(a[1]), q, gone, hours(a[2])))
        before = p if whole else None
    return out


def steps(ls, now, stops=()):
    """The steps of one ship as text."""
    if not ls: return ''
    w = lambda l: 0.5 ** ((now - l[5]) / 24 / HALF)
    def best(some):
        c = collections.Counter()
        for l in some: c[l[3]] += w(l)
        to = c.most_common(1)[0][0]; its = [l for l in some if l[3] == to]
        stay = [l[2] for l in some if 3 <= l[2] <= 72]
        return to, S.median(stay) if stay else 9.5, S.median(l[4] for l in its), c[to]
    f = lambda x: f'{x:.1f}'.rstrip('0').rstrip('.')
    out = []; by = collections.defaultdict(list); pair = collections.defaultdict(list)
    for l in ls: by[l[1]].append(l); pair[l[0], l[1]].append(l)
    for p, some in sorted(by.items()):
        any_ = best(some)
        for (b, q), few in sorted(pair.items(), key=str):
            if q != p or b is None: continue
            x = best(few)
            if x[0] != any_[0]: out.append(f'{b}>{p} {f(x[1])} {x[0]} {f(x[2])}')
        out.append(f'{p} {f(any_[1])} {any_[0]} {f(any_[2])}')
    home = collections.Counter(x[0] for x in stops if x[0] != '?' and now - hours(x[2]) < SEASON * 24)
    if not home: return ';'.join(out)
    h = home.most_common(1)[0][0]
    trips = [t for t in (hours(b[1]) - hours(a[2]) for a, b in zip(*[[x for x in stops if x[0] == h][i:] for i in (0, 1)])) if 40 < t < 400][-12:]
    out.append(f'* 9.5 {h} ' + ('~%d' % S.median(trips) if len(trips) > 2 else '-'))
    return ';'.join(out)


def lines_():
    """number -> its cruise line"""
    from ship_fleet import fleet
    return {n: s[2] for s in fleet() for n in s[0].split(',')}


def common(stops, at, now, line):
    """The same for each cruise line, and for all as *: where most go next, for a line from ports with at least four calls."""
    all_ = collections.defaultdict(lambda: collections.defaultdict(list)); out = {}
    for n, s in stops.items():
        for l in legs(s, at):
            if 0 <= now - l[5] < 100 * 24:
                for who in {line.get(n, '*'), '*'}: all_[who][l[1]].append(l)
    f = lambda x: f'{x:.1f}'.rstrip('0').rstrip('.')
    for who, by in all_.items():
        o = []
        for p, some in sorted(by.items()):
            if len(some) < (4 if who != '*' else 1): continue
            c = collections.Counter()
            for l in some: c[l[3]] += 0.5 ** ((now - l[5]) / 24 / HALF)
            to = c.most_common(1)[0][0]; stay = [l[2] for l in some if 3 <= l[2] <= 72]
            o.append(f'{p} {f(S.median(stay) if stay else 9.5)} {to} {f(S.median(l[4] for l in some if l[3] == to))}')
        if o: out[who] = ';'.join(o)
    return out


def main(file):
    """python tools/liveries/ship_usual.py STOPS.json   writes usual.txt anew. Ships without a stop in the file keep their line."""
    from ship_ports import ports
    at = {p[0]: (float(p[2]), float(p[3])) for p in ports()}
    ships = json.load(open(file, encoding='utf-8'))['ships']
    stops = {n: real([x if x[0] in at else ['?'] + x[1:] for x in s['stops']]) for n, s in ships.items()}
    now = max(hours(x[2]) for s in stops.values() for x in s)
    to = os.path.join(HERE, 'usual.txt')
    old = dict(l.strip().split('|') for l in open(to, encoding='utf-8') if l[0] != '#') if os.path.exists(to) else {}
    all_ = {**{n: s for n, s in old.items() if n.isdigit()}, **make(stops, at, now), **common(stops, at, now, lines_())}
    with open(to, 'w', encoding='utf-8') as f:
        f.write('# What ships usually do, made by ship_usual.py, which explains it. Seen until %s.\n' % D.datetime.fromtimestamp(now * 3600, D.timezone.utc).date())
        for n in sorted(all_): f.write(n + '|' + all_[n] + '\n')
    print(sum(n.isdigit() for n in all_), 'ships')


def make(stops, at, now):
    """number -> steps"""
    out = {}
    for n, s in stops.items():
        t = steps([l for l in legs(s, at) if now - l[5] < 100 * 24], now, s)
        if t: out[n] = t
    return out


if __name__ == '__main__': main(sys.argv[1])
