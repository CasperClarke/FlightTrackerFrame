"""Lists that go with the drawings, lines Q. make_liveries.py puts them in the livery file.

    kind <tab> field <tab> field ...

Versions before 1.14.0 skip these lines and use what is in their code. From 1.14.0 on a line here goes before the app's own copy, which
only counts when the file has nothing that fits. "yes" and "no" stand for true and false. A pattern is a regular expression, found
anywhere in the name; the first line that fits counts.

    site      number, name, region, tilt, southward, polar southward
              A launch site by its number in Launch Library (pad > location > id): how the card calls it, the usual tilt of low orbits from
              there in degrees, and whether rockets to low and to polar orbits leave toward the south.
    tilt      pattern, degrees            the tilt of the orbit by the name of the mission
    starlink  group, degrees              the same by Starlink group: "Starlink Group 10-9" is group 10
    crew      pattern, ship, tilt, American?      a crew's way home by the name of the event: which spacecraft it is
    place     pattern, words, latitude, longitude, water?     where crews land, by the place in the list, and how to say it
    flame     fuel, outside, middle, inside       colors of the flame with their opacity in front; the fuel's letter as in rockets.py
    leg       rocket, out, up, degrees    where the leg turns, in meters out from the middle of the foot and up from it (both above 0), and how far it opens. The leg itself is
              the drawing "<rocket> leg" in spacecraft.py or places.py: folded, on the right side, 0,0 where it turns. Without both, the app draws plain ones.
    catch     x, hold, arms, near, far    the tower that catches Starship's booster: where it stands, how high it holds the booster's foot, how
              high its arms are above that, and how far the ends of the near and the far arm are away from shut. All in meters.
    rare      T, R or A, which, title, sentence   from assets/rare.txt: aircraft the map points out. Edit them there.
    tour      the same from assets/tour.txt: more that the world tour goes to. Edit them there.
    pace      where, what, km,knots ...   how fast ships leave and arrive (from 1.15.0 on). Edit them in ship_paces.py.
    usual     ship, steps                 how long ships stay in ports and where they go next, for those nobody hears (from 1.16.0 on). See ship_usual.py.
    way       port>port, places          which way ships really sail between two ports (from 1.18.0 on). See ship_lanes.py.
    been      ship, day, stops            where ships have been lying lately, to see what they do next (from 1.19.0 on). See ship_been.py.
    party     name, latitude, longitude, berths     where lost ships go (from 1.19.0 on). See ship_party.py.
    page      ship, site, page            what a site calls the page of that ship (from the version after 1.19.0 on). See ship_plans.py.
    plan      ship, day, stops            what three web sites say of the coming weeks (from the version after 1.19.0 on). See ship_plans.py.
    scene     name, name, words, circles, drawing, movements    what a ship's card shows at a place that it sails past, like a glacier (from the version after 1.20.0 on). See ship_scenes.py.
    pass      name, name, in schedules, hours, always?, turn, tempo, path    when and how ships go there (from the version after 1.20.0 on). See ship_scenes.py.
    listed    port, day                   until when a port's calendar has every ship (from 1.19.0 on). See ship_calls.py.
    lane      name, places                from assets/lanes.txt: a way for ships that the coastline has no room for, such as a canal, from one open end to the other. Edit them there.
    sea       row, lengths                sea.bin with FIXES, for version 1.14.0 only: for each row from the north how many squares are water, land, water and so on

From 1.15.0 on ships find their way on assets/coast.bin, made by tools/make_coast.py. The way into a port is the port's own track.
"""
import os

from ship_paces import paces
from ship_usual import lines as usual
from ship_lanes import lines as ways
from ship_been import lines as been
from ship_party import lines as party
from ship_scenes import lines as scenes

SITES = [
    (11, 'Vandenberg', 'California', 70, 'yes', 'yes'),
    (12, 'Cape Canaveral', 'Florida', 51.6, 'no', 'yes'),
    (27, 'Kennedy Space Center', 'Florida', 51.6, 'no', 'yes'),
    (21, 'Wallops Island', 'Virginia', 45, 'yes', 'yes'),
    (143, 'Starbase', 'Texas', 26.5, 'yes', 'yes'),
    (10, 'Mahia', 'New Zealand', 45, 'yes', 'yes'),
    (8, 'Wenchang', 'China', 86.5, 'yes', 'yes'),
    (17, 'Jiuquan', 'China', 41.5, 'yes', 'yes'),
    (16, 'Xichang', 'China', 86.5, 'yes', 'yes'),
    (19, 'Taiyuan', 'China', 86.5, 'yes', 'yes'),
    (185, 'Haiyang', 'China', 50, 'yes', 'yes'),
    (6, 'Plesetsk', 'Russia', 62.8, 'no', 'no'),
    (15, 'Baikonur', 'Kazakhstan', 51.6, 'no', 'no'),
    (18, 'Vostochny', 'Russia', 51.6, 'no', 'no'),
    (13, 'Kourou', 'French Guiana', 51.6, 'no', 'no'),
    (26, 'Tanegashima', 'Japan', 51.6, 'yes', 'yes'),
    (24, 'Uchinoura', 'Japan', 31, 'yes', 'yes'),
    (14, 'Sriharikota', 'India', 45, 'yes', 'yes'),
    (161, 'Andøya', 'Norway', 97, 'no', 'no'),
    (157, 'SaxaVord', 'Shetland', 97, 'no', 'no'),
    (166, 'Kii', 'Japan', 97, 'yes', 'yes'),
    (181, 'Bowen', 'Australia', 97, 'yes', 'yes'),
]

TILTS = [
    ('Shenzhou|Tianzhou', 41.5),
    (r'Crew-\d|CRS|Dragon|Cygnus|Starliner|Progress|Soyuz MS|Ax-\d|Axiom|Dream Chaser', 51.6),
    ('OneWeb', 87.9),
    ('Amazon Leo|Kuiper', 51.9),
]

STARLINK = {1: 53, 2: 70, 3: 97.6, 4: 53.2, 5: 43, 6: 43, 7: 53, 8: 53, 9: 53, 10: 53.2, 11: 53, 12: 43, 13: 43, 14: 43, 15: 70, 17: 97.6}

CREWS = [
    (r'Crew-\d|Crew Dragon|Ax-\d|Axiom|Polaris|Vast', 'Crew Dragon', 51.6, 'yes'),
    ('Starliner', 'Starliner', 51.6, 'yes'),
    ('Orion|Artemis', 'Orion', 33, 'yes'),
    ('Soyuz MS', 'Soyuz', 51.6, 'no'),
    ('Shenzhou', 'Shenzhou', 41.5, 'no'),
    ('Gaganyaan', 'Gaganyaan', 51.5, 'no'),
]

PLACES = [
    ('White Sands', 'in New Mexico', 32.94, -106.42, 'no'),
    ('Dongfeng|Jiuquan|Inner Mongolia', 'in Inner Mongolia', 41.6, 100.1, 'no'),
    ('Kazakh', 'in Kazakhstan', 47.4, 69.6, 'no'),
    ('San Diego|Pacific|California', 'off California', 32.6, -118.3, 'yes'),
    ('Gulf|Pensacola|Tallahassee|Panama City', 'in the Gulf, off Florida', 29.7, -86.2, 'yes'),
    ('Atlantic|Jacksonville|Daytona|Cape Canaveral', "off Florida's east coast", 29.6, -80.6, 'yes'),
    ('Kennedy', 'in Florida', 28.61, -80.69, 'no'),
]

FLAMES = [
    ('K', '80ff8a2a', 'd0ffc04d', 'fffff3c4'),
    ('M', '60c98cff', 'b0ffb07a', 'f0fff2df'),
    ('H', '409db8ff', '80cfe0ff', 'e0f4f8ff'),
    ('S', '90ffb347', 'd0ffe08a', 'fffffbe6'),
    ('Y', '50ff9a5c', '90ffc79a', 'e0fff0e0'),
]

LEGS = []

CATCH = (-26, 46, 61, 17, 14)

# Where the chart is wrong for ships: north, south, west and east edge in degrees, and what is there. Every square whose middle is inside changes.
FIXES = [
    # (9.5, 8.75, -80, -79.25, 'water'),    as an example: opens the Panama Canal
]

WIDE, TALL, NORTH = 1440, 580, 80
ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'assets')


def listed(name):
    out = []
    for l in open(os.path.join(ASSETS, name + '.txt'), encoding='utf-8').read().split('\n'):
        if not l or l[0] == '#': continue
        assert l.count('\t') == 3 and l[0] in 'TRA', name + ': ' + l
        out.append((name, *l.split('\t')))
    return out


def lanes():
    out = []
    for l in open(os.path.join(ASSETS, 'lanes.txt'), encoding='utf-8').read().split('\n'):
        if not l or l[0] == '#': continue
        name, way = l.split('\t')
        assert len(way.split()) > 1 and all(-65 <= float(a) <= 80 and -180 <= float(b) <= 180 for a, b in (p.split(',') for p in way.split())), name
        out.append(('lane', name, way))
    return out


def sea():
    bits = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'sea.bin'), 'rb').read()
    out = []
    for r in range(TALL):
        row = [bits[(r * WIDE + c) >> 3] >> (7 - (r * WIDE + c & 7)) & 1 for c in range(WIDE)]
        for north, south, west, east, what in FIXES:
            assert north > south and what in ('water', 'land')
            if south < NORTH - (r + .5) / 4 < north:
                for c in range(WIDE):
                    if west < (c + .5) / 4 - 180 < east: row[c] = int(what == 'land')
        runs, land, n = [], 0, 0
        for v in row:
            if v != land: runs.append(n); land = v; n = 0
            n += 1
        out.append(('sea', r, ' '.join(map(str, runs + [n]))))
    return out


def lines():
    all = [('site', *s) for s in SITES] + [('tilt', *t) for t in TILTS] + [('starlink', *g) for g in STARLINK.items()] + [('crew', *c) for c in CREWS] + [('place', *p) for p in PLACES]
    all += [('flame', *f) for f in FLAMES] + [('leg', *l) for l in LEGS] + [('catch', *CATCH)] + listed('rare') + listed('tour') + lanes() + [('pace', *p) for p in paces()] + [('usual', *u) for u in usual()] + [('way', *w) for w in ways()] + [('been', *b) for b in been()] + [('party', *p) for p in party()] + scenes() + sea()
    out = ['Q ' + '\t'.join(map(str, f)) for f in all]
    assert not [l for l in out if '\n' in l or l.endswith('\t') or '\t\t' in l], 'an empty field'
    return out
