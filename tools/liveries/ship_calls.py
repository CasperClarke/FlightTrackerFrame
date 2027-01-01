"""When ships call where, lines Q calls. From calls.txt, which tools/look/calendars.py makes from the calendars that ports publish.

    Q calls <tab> MMSI <tab> first day <tab> PORT day arrives leaves hours;PORT day arrives leaves hours;...

The MMSI is the first one of the ship's line B. day counts from the first day, 20261230. Times are local ones of the port, 0830; with +1
when it leaves a day later; - when the calendar has none. hours is how far that port's clock is from UTC then. A ~ in front of the
port: no calendar of its own, but the next or last port's calendar says that the ship comes from there or goes there, and it is
close enough to be the day before or after. Or the ship has been coming to that port every week or two, and no calendar says otherwise
(rhythm.txt, from ship_rhythm.py, five weeks at most).

    Q listed <tab> PORT <tab> day      until then that port's calendar has every ship that comes (from version 1.19.0 on)

From the day the file is made on, four months. Used from version 1.14.0 on.
"""
import datetime as D, difflib, math, os, re, zoneinfo
DAYS, KNOT = 122, 1.852
HERE = os.path.dirname(os.path.abspath(__file__))
ZONES = [('USJNU|USKTN|USSGY|USSIT|USICY|USWHT|USSWD', 'America/Anchorage'), ('USHNL|USITO|USKOA|USNWW|USOGG|USLHN', 'Pacific/Honolulu'), ('USSEA|USAST|USSFO|USSAN|USLAX|USLGB|USSBA|USAVX|CAV|CAPRR|MXESE', 'America/Los_Angeles'),
         ('USMIA|USPEF|USPCV|USTPA|USJAX|USNYC|USBYC|USBKN|USBAL|USBOS|USEYW|USORF|USCHS', 'America/New_York'), ('USGLS|USMSY|USMOB', 'America/Chicago'), ('USSJU|VI|VG|AG|DM|KN|SX|AW|LC|BB|CW|BQ|DO|GP|MQ|GD|MS|AI|TT', 'America/Puerto_Rico'),
         ('MXCZM|MXCTM', 'America/Cancun'), ('MXCSL|MXMZT|MXLAP', 'America/Mazatlan'), ('MXPVR|MXZLO|MXACA|MXHUX|MXPGO', 'America/Mexico_City'), ('BS', 'America/Nassau'), ('TC', 'America/Grand_Turk'), ('JM', 'America/Jamaica'), ('KY', 'America/Cayman'),
         ('PA', 'America/Panama'), ('COCTG|COSMR', 'America/Bogota'), ('BZ', 'America/Belize'), ('HN', 'America/Tegucigalpa'), ('BRSSZ|BRRIO', 'America/Sao_Paulo'), ('ESLPA|ESSCT|ESFUE|ESACE|ESSPC', 'Atlantic/Canary'), ('PTLIS|PTFNC', 'Europe/Lisbon'), ('GB', 'Europe/London'),
         ('ES|FR(AJA|BES|BIA|BOD|CEQ|CER|LEH|LVE|MRS|NCE|TLN|VFM)|IT|MC|MT|BE|NL|DE|DK|NO|SE', 'Europe/Paris'), ('GR', 'Europe/Athens'), ('TR', 'Europe/Istanbul'), ('HK', 'Asia/Hong_Kong'), ('SG', 'Asia/Singapore'), ('VN', 'Asia/Ho_Chi_Minh')]
# How the calendars call ships and ports, where that isn't what the lists here call them.
SHIPS = {'^NCL ': 'NORWEGIAN ', '^NG ': 'NATIONAL GEOGRAPHIC ', '^POESIA$': 'MSC POESIA', '^BLISS$': 'NORWEGIAN BLISS', '^OCEANIA ': '', '^(BEACHCOMBER|ISLANDER|PARADISE)$': r'MARGARITAVILLE AT SEA \1', '^MARGARITAVILLE (?!AT)': 'MARGARITAVILLE AT SEA ', '/SEAS': ' OF THE SEAS', 'QUEEN MARY II': 'QUEEN MARY 2'}
LISTED = {'galveston': 'USGLS', 'nassau': 'BSNAS', 'san_juan': 'USSJU', 'aruba': 'AWORJ', 'san_diego': 'USSAN', 'san_francisco': 'USSFO', 'cozumel': 'MXCZM'}  # These calendars have every ship that comes, until the day before their last, which may still be filling up.
WEST = 'USJNU|USKTN|USSGY|USSIT|USICY|USWHT|USSWD|USSEA|USAST|USSFO|USSAN|USLAX|USLGB|USSBA|USAVX|CAV|CAPRR|MX(ESE|CSL|MZT|LAP|PVR|ZLO|ACA|HUX)|USHNL|USITO|USKOA|USNWW|USOGG'  # From the Atlantic it is a week more, through Panama.
NEAR = dict(ANT='AGSJO', PR='USSJU', SXM='SXPHI', SK='KNBAS', STT='VISTT', DOM='DMRSU', BVI='VGTOV', FL='', NV='', BIMINI='BSBIM')


def plain(s): return re.sub('[^A-Z0-9]', '', s.upper())


def known(ship, ids):
    """The MMSI of a ship that a calendar calls so, or None. ids: MMSI by plain(name)."""
    for x, y in SHIPS.items(): ship = re.sub(x, y, ship)
    if plain(ship) in ids: return ids[plain(ship)]
    # Cut or lengthened names count when only one ship fits.
    fits = {i for n, i in ids.items() if len(plain(ship)) > 9 and (n.startswith(plain(ship)) or plain(ship).startswith(n))}
    if not fits: fits = {ids[n] for n in difflib.get_close_matches(plain(ship), ids, 2, .93)}  # "Carniva Legend".
    return fits.pop() if len(fits) == 1 else None


def sights(until, today=None):
    """Visits to ice and the like that calendars have until that day, as rows of plans.txt: MMSI, *pass, day, comes, goes."""
    from ship_fleet import fleet
    today = today or D.date.today()
    ids = {plain(f[1]): f[0].split(',')[0] for f in fleet()}
    out = {}
    with open(os.path.join(HERE, 'calls.txt'), encoding='utf-8') as f: rows = [l.split('|') for l in f if l[0] != '#' and '|*' in l]
    for cal, code, day, a, b, ship, *_ in rows:
        mmsi = known(ship, ids)
        if not mmsi or not str(today) <= day <= str(until) or '-' in (a, b): continue
        comes, goes = (int(t[:2]) * 60 + int(t[2:4]) for t in (a, b))
        if goes < comes: goes += 1440
        if goes - comes >= 90: out[mmsi, code, day] = [mmsi, code, day, str(comes), str(goes)]  # In half an hour it only lets a tour boat off.
    return list(out.values())


def lines(today=None, say=print):
    from ship_fleet import fleet
    from ship_ports import ports
    from ship_rhythm import calls as regular
    today = today or D.date.today()
    spots = {p[0]: (float(p[2]), float(p[3])) for p in ports()}
    words = {plain(w): p[0] for p in ports() for w in [p[1]] + p[4].split(',') if w}
    ids = {plain(f[1]): f[0].split(',')[0] for f in fleet()}

    def km(a, b):
        (a, b), (c, d) = ((math.radians(v) for v in spots[p]) for p in (a, b))
        return 12742 * math.asin(math.sqrt(math.sin((c - a) / 2) ** 2 + math.cos(a) * math.cos(c) * math.sin((d - b) / 2) ** 2))

    def far(a, b): return km(a, b) + 6000 * (bool(re.match(WEST, a)) != bool(re.match(WEST, b)))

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

    ships, unknown, nowhere, until = {}, set(), set(), {}
    with open(os.path.join(HERE, 'calls.txt'), encoding='utf-8') as f: rows = [l.rstrip('\n').split('|') for l in f if l[0] != '#']
    for cal, code, day, a, b, ship, before, after in rows:
        if code[0] == '*': continue  # Ice, no port: sights().
        day = D.date.fromisoformat(day)
        if cal in LISTED: until[LISTED[cal]] = max(day - D.timedelta(1), until.get(LISTED[cal], day - D.timedelta(1)))
        if not 0 <= (day - today).days < DAYS: continue
        mmsi = known(ship, ids)
        if not mmsi: unknown.add(ship); continue
        assert code in spots and hours(code, day) is not None, code
        ships.setdefault(mmsi, []).append([day, code, a, b, before, after, cal])
    out, calls, guessed, weekly, dropped, twice, often = [], 0, 0, 0, [], [], regular()
    for mmsi in sorted(set(ships) | {i for i in often if i in ids.values()}):
        c = ships.get(mmsi, [])
        c.sort(key=lambda x: (x[0], x[2] if x[2] != '-' else x[3], x[1]))
        some = []
        for x in c:  # An evening one day and a morning the next, in two lines, are one call; the same call twice is one too.
            y = some[-1] if some else None
            if y and y[1] == x[1] and y[3] == '-' and x[2] == '-' and x[3] != '-' and (x[0] - y[0]).days == 1: y[3] = x[3] + '+1'
            elif not (y and y[1] == x[1] and y[0] == x[0] and (y[2] == x[2] or '-' in (y[2], x[2]))): some.append(x)
        for x, y in list(zip(some, some[1:])):  # Off in the evening and back in the same port the next morning: a change of plan, mostly, and the old day is still in the list.
            if x[1] != y[1] or (y[0] - x[0]).days != 1 or '-' in (x[3], y[2]) or '+' in x[3]: continue
            # The one that fits what it does two weeks before or after goes on. When neither or both do, it stays overnight.
            fits = [any(z[1] == x[1] and abs((z[0] - w[0]).days) in (7, 14) for z in some) for w in (x, y)]
            if fits[0] != fits[1]: w = y if fits[0] else x; some.remove(w); twice.append('%s %s %s' % (w[5 + 1], w[0], w[1]) + ' ' + mmsi)
            elif not fits[0]: x[3] = y[3] + '+1'; some.remove(y)
        bad = set()
        for i, (x, y) in enumerate(zip(some, some[1:])):  # Two that no ship can manage: neither is to be trusted.
            gap = when(y[0], y[2], hours(y[1], y[0]), 24) - when(x[0], x[3], hours(x[1], x[0]), 0)
            if x[1] != y[1] and km(x[1], y[1]) > max(gap, 0) * 27 * KNOT + 5 or x[1] == y[1] and gap < 0: bad |= {i, i + 1}; dropped.append('%s %s %s / %s %s' % (x[5 + 1], x[0], x[1], y[0], y[1]) + ' ' + mmsi)
        some = [x for i, x in enumerate(some) if i not in bad]
        more = []
        for i, x in enumerate(some):
            for name, step in ((x[4], -1), (x[5], 1)):
                p = port(name) if name else ''
                if name and not p and name not in NEAR: nowhere.add(name)
                if not p or p == x[1] or x[2] == '-' or x[3] == '-' or hours(p, x[0]) is None: continue
                room = 7 + int(x[2][:2]) if step < 0 else 24 - int(x[3][:2]) + 9  # As if it had left the port before at 5 PM, or comes to the next one by 9 AM.
                day = x[0] + D.timedelta(step)
                if '+' in x[3] or km(p, x[1]) > room * 20 * KNOT or not 0 <= (day - today).days < DAYS: continue
                if any(z[0] <= day <= z[0] + D.timedelta('+' in z[3]) for z in some + more): continue
                more.append([day, '~' + p, '-', '-', '', '', ''])
        guessed += len(more); calls += len(some)
        over = set()
        for day, p in often.get(mmsi, []):
            if not 0 <= (day - today).days < DAYS or p not in spots or hours(p, day) is None or (p, day.weekday()) in over: continue
            sure = some + more
            if any(z[1].strip('~') == p and abs((z[0] - day).days) <= 2 for z in sure): continue
            if day <= until.get(p, day - D.timedelta(1)) and any(z[1] == p and z[0] > day and z[0].weekday() == day.weekday() for z in sure): continue  # Left out once, but the calendar has it back.
            # A calendar that knows better ends the habit: the ship is elsewhere that day, or can't get here from there or there from here.
            x = [day, '~' + p, '-', '-', '', '', '']
            if day <= until.get(p, today - D.timedelta(1)) or any(z[0] <= day <= z[0] + D.timedelta('+' in z[3]) for z in sure) or any(
                    far(p, z[1].strip('~')) > max(24 * abs((z[0] - day).days) - 8, 0) * 20 * KNOT for z in sure): over.add((p, day.weekday())); continue
            more.append(x); weekly += 1
        text = ';'.join('%s %d %s %s %g' % (p, (d - today).days, a, b, hours(p.strip('~'), d)) for d, p, a, b, *_ in sorted(some + more, key=lambda x: (x[0], x[2])))
        if text: out.append('Q calls\t%s\t%s\t%s' % (mmsi, today.strftime('%Y%m%d'), text))
    out += ['Q listed\t%s\t%s' % (p, d.strftime('%Y%m%d')) for p, d in sorted(until.items()) if d > today]
    say('%d ships with %d calls, %d likely ones and %d out of habit, %d KB; dropped as impossible: %d%s' % (sum(l.startswith('Q calls') for l in out), calls, guessed, weekly, sum(map(len, out)) / 1024, len(dropped), ''.join('\n  ' + d for d in dropped)))
    say('two days in a row, one left out: ' + ', '.join(twice))
    say('no drawing: ' + ', '.join(sorted(unknown)))
    say('names that lead to no port: ' + ', '.join(sorted(nowhere)))
    return out


if __name__ == '__main__': print('\n'.join(lines()[:3]))
