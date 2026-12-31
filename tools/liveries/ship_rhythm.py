"""Calls that come round every week or two weeks: the home ports and the regular stops that no calendar lists. For ship_calls.py, which marks them as likely.

    python tools/liveries/ship_rhythm.py STOPS.json      once a month, writes rhythm.txt from where ships really stopped (ship_usual.py explains that file)

A ship that lay in a port on the same weekday at least four times in six weeks, or three times out of four two weeks apart, and was never found
elsewhere then, is taken to go on for five weeks after the last stop in the file. Times when nobody heard it don't count against it. Tried on nine days of 2026, each time with only what had been seen until then: of the
calls that could be checked because the ship was heard that day, 95 of 100 were right in the first two weeks and 87 in the fifth.

rhythm.txt: number|port|first day|days between|last day
"""
import collections, datetime as D, json, os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
AHEAD = 35


def days(stops):
    """port -> the days it arrived there, by the sun of that place."""
    out = collections.defaultdict(set)
    for s in stops:
        if s[0]: out[s[0]].add((D.datetime.fromisoformat(s[1].replace('Z', '')) + D.timedelta(hours=s[4] / 15)).date())
    return out


def elsewhere(at, port, day, end):
    """Whether it was in another port that day, or in this one the day before or after."""
    return any(day in s for p, s in at.items() if p != port) or any(day + D.timedelta(k) in at[port] and day + D.timedelta(k) <= end for k in (-1, 1))


def rhythms(at, end):
    """(port, first day after end, 7 or 14) for one ship. Two ports on one day: then neither is sure."""
    found = {}
    for port, seen in at.items():
        for every, times, weeks in ((7, 4, 6), (14, 3, 4)):
            for back in range(every):
                last = end - D.timedelta(back); some = [last - D.timedelta(every * k) for k in range(weeks)]
                if sum(d in seen for d in some) < times or any(d not in seen and elsewhere(at, port, d, end) for d in some): continue
                if not any((port, last + D.timedelta(k), 7) in found for k in (7, 14)): found[port, last + D.timedelta(every), every] = 1
    return sorted(found)


def expand(some, end):
    """day -> port."""
    out = collections.defaultdict(set)
    for port, day, every in some:
        while day <= end + D.timedelta(AHEAD):
            if day > end: out[day].add(port)
            day += D.timedelta(every)
    return {d: p.copy().pop() for d, p in out.items() if len(p) == 1}


def calls():
    """number -> [(day, port)], from rhythm.txt."""
    out = collections.defaultdict(set)
    for l in open(os.path.join(HERE, 'rhythm.txt'), encoding='utf-8'):
        if l[0] == '#': continue
        n, port, day, every, last = l.strip().split('|')
        day, last = D.date.fromisoformat(day), D.date.fromisoformat(last)
        while day <= last: out[n].add((day, port)); day += D.timedelta(int(every))
    twice = {n: {d for d, k in collections.Counter(d for d, p in c).items() if k > 1} for n, c in out.items()}
    return {n: sorted(x for x in c if x[0] not in twice[n]) for n, c in out.items()}


if __name__ == '__main__':
    ships = json.load(open(sys.argv[1], encoding='utf-8'))['ships']
    end = max(D.date.fromisoformat(s[1][:10]) for v in ships.values() for s in v['stops'])
    some = [(n, p, d, e) for n, v in sorted(ships.items()) for p, d, e in rhythms(days(v['stops']), end)]
    with open(os.path.join(HERE, 'rhythm.txt'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('# Calls that come round, made by ship_rhythm.py, which explains it. Seen until %s.\n' % end)
        for n, p, d, e in some: f.write('%s|%s|%s|%d|%s\n' % (n, p, d, e, end + D.timedelta(AHEAD)))
    print('%d rhythms of %d ships, until %s' % (len(some), len({s[0] for s in some}), end + D.timedelta(AHEAD)))
