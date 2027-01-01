"""Where ships have been lying in the last four months, lines Q been: the app finds the time in it that is most like now, and goes on as the ship did then.

    python tools/liveries/ship_been.py STOPS.json      once a month, writes been.txt from the same file as ship_usual.py

    Q been <tab> MMSI <tab> first day <tab> PORT comes goes;PORT comes goes;...      in hours since that day began, UTC

Every frame adds what it hears itself, so this matters most for one that has just been set up. Used from version 1.19.0 on.
Tried on 900 times in November and December 2026, on ships that said where they go: with stops known up to then the place was a median of 170 km off after four
days and 295 after five, against 290 and 550 for "usual"; with stops that end three weeks before, no better than that.
"""
import datetime as D, json, os, sys
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from ship_usual import hours, real
DAYS = 125


def text(stops, known, now):
    """(first day, stops) of one ship."""
    some = [x for x in stops if x[0] in known and now - hours(x[2]) < DAYS * 24]
    if len(some) < 4: return None
    first = D.datetime.fromtimestamp(hours(some[0][1]) * 3600, D.timezone.utc).date(); start = hours(f'{first}T00:00:00')
    return first.strftime('%Y%m%d'), ';'.join('%s %.0f %.0f' % (x[0], max(0, hours(x[1]) - start), hours(x[2]) - start) for x in some)


def lines():
    """(number, first day, stops) for the livery file. Ports that it doesn't have are an error."""
    from ship_ports import ports
    known = {p[0] for p in ports()}; out = []
    with open(os.path.join(HERE, 'been.txt'), encoding='utf-8') as f:
        for l in f:
            if l[0] == '#': continue
            n, day, all_ = l.strip().split('|')
            assert all(x.split(' ')[0] in known and int(x.split(' ')[2]) >= int(x.split(' ')[1]) >= 0 for x in all_.split(';')), l[:80]
            out.append((n, day, all_))
    return out


if __name__ == '__main__':
    from ship_ports import ports
    ships = json.load(open(sys.argv[1], encoding='utf-8'))['ships']; known = {p[0] for p in ports()}
    now = max(hours(x[2]) for s in ships.values() for x in s['stops']); n = 0
    with open(os.path.join(HERE, 'been.txt'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('# Where ships have been lying, made by ship_been.py, which explains it. Seen until %s.\n' % D.datetime.fromtimestamp(now * 3600, D.timezone.utc).date())
        for k, s in sorted(ships.items()):
            t = text(real(s['stops']), known, now)
            if t: f.write('|'.join((k, *t)) + '\n'); n += 1
    print(n, 'ships')
