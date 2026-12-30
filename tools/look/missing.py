#!/usr/bin/env python3
"""What is flying, launching and sailing now that assets/liveries.txt has no drawing for. Needs only the internet.

    missing.py planes          planes in the air near 19 big cities, one minute
    missing.py rockets [45]    launches of the coming days
    missing.py ships           cruise ships around North America, two minutes. Don't run it twice at once.

Each prints the most frequent, soonest or longest first. A name that fits isn't proof: look whether a new variant is taken for an older one.
"""
import collections, datetime, json, os, re, sys, time, urllib.parse, urllib.request
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
LINES = open(os.path.join(ROOT, 'assets', 'liveries.txt'), encoding='utf-8').read().split('\n')


def ask(url): return json.load(urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'livery-check/1.0'}), timeout=60))
def words(kind): return [l.split(' ') for l in LINES if l.startswith(kind + ' ')]


def planes():
    side = {t for w in words('T') for t in w[2:]}
    top = {t for w in words('O') for t in w[2].split(',')}
    codes, tails = {w[1] for w in words('C')}, {w[1] for w in words('R')}
    owners = [l[2:].split(' ', 1)[1].lstrip('=') for l in LINES if l.startswith('N ')]
    america = [(40.7, -74), (41.9, -88), (33.7, -84.4), (28.4, -81.4), (32.9, -97), (39.8, -104.9), (33.4, -112), (34, -118), (37.6, -122), (47.4, -122.3)]
    world = [(51.5, -.4), (49, 2.5), (50, 8.6), (41, 29), (25.2, 55.4), (28.6, 77.1), (1.4, 104), (35.6, 139.8), (-33.9, 151.2)]
    for name, spots in (('USA', america), ('elsewhere', world)):
        seen = {}
        for a, b in spots:
            try:
                for x in ask('https://opendata.adsb.fi/api/v3/lat/%s/lon/%s/dist/250' % (a, b)).get('ac', []):
                    if x.get('t') and x.get('r') and x['t'] not in ('TWR', 'GND', 'SERV', 'EMER'): seen[x['hex']] = x  # Those are vehicles and masts.
            except OSError as e: print('no answer for', a, b, e)
            time.sleep(4)
        if not seen: continue
        bare, flat, plain = collections.Counter(), collections.Counter(), collections.Counter()
        airline = painted = 0
        who = {}
        for x in seen.values():
            if x['t'] not in side: bare[x['t']] += 1
            if x['t'] not in top: flat[x['t']] += 1
            flight = re.match(r'([A-Z]{3})\d', (x.get('flight') or '').strip())
            if not flight: continue
            airline += 1
            owner = (x.get('ownOp') or '').lower()
            if flight[1] in codes or x['r'] in tails or any(owner.startswith(o) for o in owners): painted += 1
            else:
                plain[flight[1]] += 1
                who.setdefault(flight[1], owner)
        n = len(seen)
        print('%s: %d planes. With a side view %.1f%%, a view from above %.1f%%. Of %d flights with an airline code %.1f%% in real paint.' % (name, n, 100 - 100 * sum(bare.values()) / n, 100 - 100 * sum(flat.values()) / n, airline, 100 * painted / max(1, airline)))
        for title, c in (('  types without a side view:', bare), ('  types without a view from above:', flat), ('  busiest without a paint:', collections.Counter({'%s (%s)' % (k, who[k] or '?'): v for k, v in plain.items()}))):
            print(title, ', '.join('%s %d' % p for p in c.most_common(25)) or 'none')


def rockets(days):
    kinds = [l[2:].split('|')[0] for l in LINES if l.startswith('K ')]
    crafts = {l[2:].split('|')[0] for l in LINES if l.startswith('E ')}
    sites = {l.split('\t')[1] for l in LINES if l.startswith('Q site\t')}
    end = datetime.datetime.now(datetime.timezone.utc) + datetime.timedelta(days)

    def kind(name):  # As Rocket.of in the app.
        fits = [k for k in kinds if name.startswith(k) and not (len(name) > len(k) and k[-1].isdigit() and name[len(k)].isdigit() and not k.startswith('Ariane'))]
        return max(fits, key=len, default=None)
    url = 'https://ll.thespacedevs.com/2.3.0/launches/upcoming/?' + urllib.parse.urlencode({'mode': 'detailed', 'limit': 100, 'hide_recent_previous': 'true', 'net__lte': end.strftime('%Y-%m-%dT%H:%M:%SZ')})
    seen, ships, places, n = {}, set(), {}, 0
    while url:  # 15 questions an hour are allowed.
        d = ask(url)
        url = d.get('next')
        for l in d['results']:
            n += 1
            seen.setdefault(l['rocket']['configuration']['full_name'], []).append((l['net'][:10], (l.get('mission') or {}).get('name') or l['name']))
            s = l['rocket'].get('spacecraft_stage') or []
            ships |= {x['spacecraft']['spacecraft_config']['name'] for x in (s if isinstance(s, list) else [s])}
            where = (l.get('pad') or {}).get('location') or {}
            if str(where.get('id')) not in sites: places[where.get('id')] = where.get('name')
    print('%d launches until %s, %d kinds of rocket' % (n, end.date(), len(seen)))
    for name, ls in seen.items(): print('%-8s %-34s as %-22s %d, first %s %s' % ('ok' if kind(name) else 'MISSING', name, kind(name) or 'a plain white one', len(ls), *ls[0]))
    print('launch sites without a line in tables.py:', places or 'none')
    print('spacecraft that fly:', ', '.join(sorted(ships)) or 'none')
    print('spacecraft drawn:', ', '.join(sorted({c.rsplit(' ', 1)[0] for c in crafts if c.endswith((' up', ' load', ' launch'))})), '(some are called otherwise in the list, such as CST-100 Starliner)')


def ships():
    have, ports = set(), set()
    for l in LINES:
        if l.startswith('B') and '\t' in l: have.update(int(i) for i in l[1:l.index('\t')].split(','))
        if l.startswith('D') and '\t' in l: ports.add(l[1:l.index('\t')])
    # South, west, north, east: at most 100 square degrees each.
    areas = ['24,-82,30,-74', '18,-82,24,-74', '17,-74,24,-66', '10,-66,20,-58', '10,-72,17,-66', '8,-84,16,-74', '15,-90,24,-82', '24,-90,31,-82', '24,-98,31,-90', '18,-98,24,-90',
             '30,-82,40,-73', '40,-76,46,-66', '43,-66,49,-56', '46,-75,50,-66', '31,-66,34,-63', '32,-122,38,-116', '38,-126,48,-120', '48,-130,53,-122', '53,-138,60,-129', '57,-154,62,-145', '18,-161,23,-154', '20,-112,28,-104', '15,-106,21,-96', '28,-119,33,-114']
    seen = {}

    def look(box, deep=0):
        time.sleep(3.3)  # 20 questions a minute are allowed.
        try: d = ask('https://ais.openwaters.io/v1/vessels?type=60,61,62,63,64,65,66,67,68,69&max_age_moving=72h&bbox=' + box)
        except OSError as e: print('no answer for', box, e); return
        if d.get('truncated') and deep < 3:
            s, w, n, e = map(float, box.split(','))
            look('%s,%s,%s,%s' % (s, w, n, (w + e) / 2), deep + 1)
            look('%s,%s,%s,%s' % (s, (w + e) / 2, n, e), deep + 1)
            return
        for v in d['features']:
            p = v['properties']
            if 60 <= (p.get('type') or 0) <= 69 and (p.get('length') or 0) >= 90: seen[p['mmsi']] = (p, v['geometry']['coordinates'])
    for a in areas: look(a)
    new = sorted((p for p, _ in seen.values() if p['mmsi'] not in have), key=lambda p: -p['length'])
    print('%d passenger ships of 90 m and more, %d have a drawing. Ferries are among the rest: look a name up before drawing it.' % (len(seen), len(seen) - len(new)))
    for p in new: print('%4d m  %-22s MMSI %s  IMO %s  to %s  heard %s' % (p['length'], p.get('name'), p['mmsi'], p.get('imo'), p.get('destination'), p['position_at'][:16]))
    odd = {}
    for p, _ in seen.values():
        if p['mmsi'] not in have: continue
        for a, b in re.findall(r'\b([A-Z]{2}) ?([A-Z]{3})\b', p.get('destination') or ''):
            if a + b not in ports and a in 'US CA MX BS PR VI KY JM HN BZ CR PA CO DO HT TC VG KN AG DM MQ GP LC VC BB GD TT AW CW BQ SX BM GT'.split(): odd.setdefault(a + b, []).append(p['name'])
    print('port codes that drawn ships send and the file has no line for (some are misspelled, or known under another name):', odd or 'none')


what = sys.argv[1] if len(sys.argv) > 1 else ''
if what == 'planes': planes()
elif what == 'rockets': rockets(int(sys.argv[2]) if len(sys.argv) > 2 else 45)
elif what == 'ships': ships()
else: print(__doc__)
