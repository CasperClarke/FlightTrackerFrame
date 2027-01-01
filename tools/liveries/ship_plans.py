"""Where ships plan to call, by web sites: lines Q plan. From plans.txt, which tools/look/plans.sh writes once a month.

    Q plan <tab> MMSI <tab> first day <tab> PORT day arrives leaves;PORT day arrives leaves;...

day counts from the first day, 20270101. Times are minutes of that day on the port's clock, more than 1440 on the day after, -1 when not
known. And lines Q page: MMSI, "crew", "shore" or "radar", and what Crew Center (crew-center.com), OnShore (www.onshoreday.com) or Schiffsradar24
(schiffsradar24.de) calls that ship's page, for the frames and for plans.sh. From pages.txt: new ships are added there by hand, these pages link to them:
https://crew-center.com/cruise-ship-itineraries (AIDA's have no days), https://www.onshoreday.com/hub-sitemap.xml, https://schiffsradar24.de/page-sitemap.xml.

A stop like *canal is a place that the ship sails through and is seen from it: a "pass" of ship_scenes.py.

Every ship has a line, "-" when there is nothing. CruiseTimetables.com keeps Claude out, so Claude never
reads it. Its part, timetables.txt, is a list that Zack made with tools/look/get-cruise-schedules.ps1; the frames read that site themselves.
"""
import datetime as D, os
HERE = os.path.dirname(os.path.abspath(__file__))


def lines(say=print):
    from ship_calls import DAYS, sights
    from ship_fleet import fleet
    ships = {}
    with open(os.path.join(HERE, 'plans.txt'), encoding='utf-8') as f: rows = [l.split() for l in f if l.strip() and l[0] != '#']
    # A ship that only comes to Colon for an evening has been in the canal since the morning, as far as Gatun Lake and back: a partial transit. Few lists say so.
    days = [(r[0], r[2]) for r in rows]
    rows += [[r[0], '*canal', r[2], '-1', '-1'] for r in rows if r[1] == 'PAONX' and int(r[3]) >= 16 * 60 and int(r[3]) < int(r[4]) <= 23 * 60 and days.count((r[0], r[2])) == 1]
    had = {(r[0], r[1], r[2]) for r in rows}
    rows += [r for r in sights(D.date.today() + D.timedelta(DAYS)) if (r[0], r[1], r[2]) not in had]
    rows.sort(key=lambda r: (r[0], r[2], int(r[3])))
    first = min(D.date.fromisoformat(r[2]) for r in rows)
    for mmsi, port, day, comes, goes in rows: ships.setdefault(mmsi, []).append('%s %d %s %s' % (port, (D.date.fromisoformat(day) - first).days, comes, goes))
    ids = sorted({f[0].split(',')[0] for f in fleet()})
    assert not set(ships) - set(ids), 'plans of ships that are not in the list'
    out = ['Q plan\t%s\t%s\t%s' % (i, first.strftime('%Y%m%d'), ';'.join(ships.get(i, ['-']))) for i in ids]
    with open(os.path.join(HERE, 'pages.txt'), encoding='utf-8') as f: pages = [l.split() for l in f if l.strip() and l[0] != '#']
    assert not {p[0] for p in pages} - set(ids), 'pages of ships that are not in the list'
    out += ['Q page\t%s\t%s\t%s' % tuple(p) for p in pages]
    say('plans: %d ships with %d calls, until %s, %d KB' % (len(ships), len(rows), max(r[2] for r in rows), sum(map(len, out)) / 1024))
    return out
