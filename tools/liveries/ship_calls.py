"""When ships call where, lines Q calls. From calls.txt, which tools/look/calendars.py makes from the calendars that ports publish.

    Q calls <tab> MMSI <tab> first day <tab> PORT day arrives leaves hours;PORT day arrives leaves hours;...

The MMSI is the first one of the ship's line B. day counts from the first day, 20261230. Times are local ones of the port, 0830; with +1
when it leaves a day later; - when the calendar has none. hours is how far that port's clock is from UTC then. A ~ in front of the
port: no calendar of its own, but the next or last port's calendar says that the ship comes from there or goes there, and it is
close enough to be the day before or after.

From the day the file is made on, four months. Used from version 1.14.0 on.
"""
import datetime as D, difflib, math, os, re, zoneinfo
DAYS, KNOT = 122, 1.852
HERE = os.path.dirname(os.path.abspath(__file__))
ZONES = [('USSJU|VI|VG|AG|DM|KN|SX|AW|LC|BB|CW|BQ|DO|GP|MQ|GD|MS|AI', 'America/Puerto_Rico'), ('USJNU|USKTN|USSGY|USSIT|USICY|USWHT|USSWD', 'America/Anchorage'), ('USSEA|USAST|USSFO|USSAN|USLAX|USLGB|CAV|CAPRR|MXENS', 'America/Los_Angeles'),
         ('BS', 'America/Nassau'), ('TC', 'America/Grand_Turk'), ('USMIA|USPEF|USPCV|USTPA|USJAX|USNYC|USBYC|USBKN|USBAL|USBOS|USEYW|USORF|USCHS', 'America/New_York'), ('USGLS|USMSY|USMOB', 'America/Chicago'), ('JM', 'America/Jamaica'), ('KY', 'America/Cayman')]
# How the calendars call ships and ports, where that isn't what the lists here call them.
SHIPS = {'^NCL ': 'NORWEGIAN ', '^NG ': 'NATIONAL GEOGRAPHIC ', '^POESIA$': 'MSC POESIA', '^OCEANIA ': '', '^(BEACHCOMBER|ISLANDER|PARADISE)$': r'MARGARITAVILLE AT SEA \1', '^MARGARITAVILLE (?!AT)': 'MARGARITAVILLE AT SEA ', '/SEAS': ' OF THE SEAS', 'QUEEN MARY II': 'QUEEN MARY 2'}
NEAR = dict(ANT='AGSJO', PR='USSJU', SXM='SXPHI', SK='KNBAS', STT='VISTT', DOM='DMRSU', BVI='VGTOV', FL='', NV='', BIMINI='BSBIM')


def plain(s): return re.sub('[^A-Z0-9]', '', s.upper())


def lines(today=None, say=print):
    from ship_fleet import fleet
    from ship_ports import ports
    today = today or D.date.today()
    spots = {p[0]: (float(p[2]), float(p[3])) for p in ports()}
    words = {plain(w): p[0] for p in ports() for w in [p[1]] + p[4].split(',') if w}
    ids = {plain(f[1]): f[0].split(',')[0] for f in fleet()}

    def km(a, b):
        (a, b), (c, d) = ((math.radians(v) for v in spots[p]) for p in (a, b))
        return 12742 * math.asin(math.sqrt(math.sin((c - a) / 2) ** 2 + math.cos(a) * math.cos(c) * math.sin((d - b) / 2) ** 2))

    def hours(port, day):
        z = next((z for p, z in ZONES if re.match(p, port)), None)
        return z and zoneinfo.ZoneInfo(z).utcoffset(D.datetime.combine(day, D.time(12))).total_seconds() / 3600

    def port(name):
        if name in NEAR: return NEAR[name]
        for n in [name, name.split(',')[0]] + name.split(','):
            if plain(n) in words: return words[plain(n)]
        return next((c for w, c in words.items() if len(w) > 5 and w in plain(name)), '')

    def when(day, t, zone, other):  # In hours, UTC.
        n = (day - today).days * 24 - zone
        return n + (int(t[:2]) + int(t[2:4]) / 60 + 24 * int(t[5:] or 0) if t != '-' else other)

    ships, unknown = {}, set()
    with open(os.path.join(HERE, 'calls.txt'), encoding='utf-8') as f: rows = [l.rstrip('\n').split('|') for l in f if l[0] != '#']
    for cal, code, day, a, b, ship, before, after in rows:
        for x, y in SHIPS.items(): ship = re.sub(x, y, ship)
        day = D.date.fromisoformat(day)
        if not 0 <= (day - today).days < DAYS: continue
        if plain(ship) not in ids:  # Cut or lengthened names count when only one ship fits.
            fits = {i for n, i in ids.items() if len(plain(ship)) > 9 and (n.startswith(plain(ship)) or plain(ship).startswith(n))}
            if not fits: fits = {ids[n] for n in difflib.get_close_matches(plain(ship), ids, 2, .93)}  # "Carniva Legend".
            if len(fits) != 1: unknown.add(ship); continue
            mmsi = fits.pop()
        else: mmsi = ids[plain(ship)]
        assert code in spots and hours(code, day) is not None, code
        ships.setdefault(mmsi, []).append([day, code, a, b, before, after, cal])
    out, calls, guessed, dropped = [], 0, 0, []
    for mmsi, c in sorted(ships.items()):
        c.sort(key=lambda x: (x[0], x[2] if x[2] != '-' else x[3], x[1]))
        some = []
        for x in c:  # An evening one day and a morning the next, in two lines, are one call; the same call twice is one too.
            y = some[-1] if some else None
            if y and y[1] == x[1] and y[3] == '-' and x[2] == '-' and x[3] != '-' and (x[0] - y[0]).days == 1: y[3] = x[3] + '+1'
            elif not (y and y[1] == x[1] and y[0] == x[0] and (y[2] == x[2] or '-' in (y[2], x[2]))): some.append(x)
        bad = set()
        for i, (x, y) in enumerate(zip(some, some[1:])):  # Two that no ship can manage: neither is to be trusted.
            gap = when(y[0], y[2], hours(y[1], y[0]), 24) - when(x[0], x[3], hours(x[1], x[0]), 0)
            if x[1] != y[1] and km(x[1], y[1]) > max(gap, 0) * 27 * KNOT + 5 or x[1] == y[1] and gap < 0: bad |= {i, i + 1}; dropped.append('%s %s %s / %s %s' % (x[5 + 1], x[0], x[1], y[0], y[1]) + ' ' + mmsi)
        some = [x for i, x in enumerate(some) if i not in bad]
        more = []
        for i, x in enumerate(some):
            for name, step in ((x[4], -1), (x[5], 1)):
                p = port(name) if name else ''
                if not p or p == x[1] or x[2] == '-' or x[3] == '-' or hours(p, x[0]) is None: continue
                room = 7 + int(x[2][:2]) if step < 0 else 24 - int(x[3][:2]) + 9  # As if it had left the port before at 5 PM, or comes to the next one by 9 AM.
                day = x[0] + D.timedelta(step)
                if '+' in x[3] or km(p, x[1]) > room * 20 * KNOT or not 0 <= (day - today).days < DAYS: continue
                if any(z[0] <= day <= z[0] + D.timedelta('+' in z[3]) for z in some + more): continue
                more.append([day, '~' + p, '-', '-', '', '', ''])
        guessed += len(more); calls += len(some)
        text = ';'.join('%s %d %s %s %g' % (p, (d - today).days, a, b, hours(p.strip('~'), d)) for d, p, a, b, *_ in sorted(some + more, key=lambda x: (x[0], x[2])))
        if text: out.append('Q calls\t%s\t%s\t%s' % (mmsi, today.strftime('%Y%m%d'), text))
    say('%d ships with %d calls and %d likely ones, %d KB; dropped as impossible: %d%s' % (len(out), calls, guessed, sum(map(len, out)) / 1024, len(dropped), ''.join('\n  ' + d for d in dropped)))
    say('no drawing: ' + ', '.join(sorted(unknown)))
    return out


if __name__ == '__main__': print('\n'.join(lines()[:3]))
