"""How fast real cruise ships leave and arrive: python3 tempo.py FOLDER   (about an hour, 12 questions a minute are allowed)

Takes two weeks of tracks of the ships in the livery file from Open Waters (no key), finds their calls at ports, takes those again minute by
minute, and prints the middle, slowest and fastest tenth of the speeds by the distance from the berth. AWAY, OPEN and HOME in Sea.java
come from this: 114 departures and arrivals of 31 ships at 33 places, December 2026. A second run goes on where the first ended.
"""
import datetime as D, glob, json, math, os, statistics as S, subprocess, sys, time
HERE = os.path.dirname(os.path.abspath(__file__))
BINS = [.05, .1, .25, .5, 1, 1.5, 2, 3, 5, 8, 12, 20, 30]

def km(a, b): return math.hypot((b[0] - a[0]) * math.cos(math.radians((a[1] + b[1]) / 2)), b[1] - a[1]) * 111.2
def clock(s): return D.datetime.fromisoformat(s.replace('Z', '+00:00')).timestamp()
def iso(t): return D.datetime.fromtimestamp(t, D.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')

def track(to, mmsi, query):
    if not os.path.exists(to):
        r = subprocess.run(['curl', '-sS', '-m', '40', '-A', 'FlightFrame/1.0', '-w', '%{http_code}', '-o', to + '.part', f'https://ais.openwaters.io/v1/vessels/{mmsi}/track?limit=1000&{query}'], capture_output=True, text=True)
        time.sleep(5.3)
        if r.stdout != '200': return []
        os.rename(to + '.part', to)
    d = json.load(open(to)); g, q = d['geometry'], d['properties']
    if not g or g['type'] != 'LineString': return []
    return [(clock(t), c, s) for t, c, s in zip(q['times'], g['coordinates'], q['sog']) if s is not None]

def calls(p):
    i = 0
    while i < len(p):
        j = i
        while p[i][2] < 0.6 and j + 1 < len(p) and km(p[i][1], p[j + 1][1]) < 0.12: j += 1
        if 2 * 3600 < p[j][0] - p[i][0] < 40 * 3600: yield p[i][0], p[j][0]
        i = j + 1

def minutes(p):
    """[(km from the berth along its way, minutes since it began to move)]; None with gaps. p begins at the berth."""
    m = next((k for k in range(1, len(p)) if km(p[k][1], p[0][1]) > 0.03), None)
    if m is None: return None
    d = km(p[m][1], p[0][1])  # The last report from the berth can be half an hour old: when it cast off follows from the first one after.
    out, far, begun = [(0, 0), (d, min(abs(p[m][0] - p[0][0]) / 60, max(1, d * 2 / max(0.8, p[m][2]) / 1.852 * 60)))], d, None
    for a, b in zip(p[m:], p[m + 1:]):
        dt = abs(b[0] - a[0]) / 60
        if dt > 6 and far < 8: return None
        far += km(a[1], b[1]); out.append((far, out[-1][1] + dt))
    return out if far > 10 else None

def at(c, k):
    for (a, s), (b, t) in zip(c, c[1:]):
        if b >= k: return s + (t - s) * (k - a) / (b - a) if b > a else t

if __name__ == '__main__':
    to = sys.argv[1]; os.makedirs(to, exist_ok=True); now = time.time(); found = {'leaving': [], 'coming': []}
    ships = [l[1:].split('\t')[0].split(',')[0] for l in open(os.path.join(HERE, '..', '..', 'assets', 'liveries.txt'), encoding='utf-8') if l[0] == 'B']
    for u in ships:
        for came, left in calls(track(f'{to}/{u}.json', u, 'from=' + iso(now - 14 * 86400))):
            p = track(f'{to}/{u}-{int(came)}.json', u, f'from={iso(came - 3 * 3600)}&to={iso(min(now, left + 3.5 * 3600))}&interval=60s')
            still = [k for k in range(len(p)) if came - 600 <= p[k][0] <= left + 600 and p[k][2] < 1]
            if still: found['leaving'].append(minutes(p[still[-1]:])); found['coming'].append(minutes(p[:still[0] + 1][::-1]))
    for way, all in found.items():
        all = [c for c in all if c]; print(way, len(all))
        for a, b in zip(BINS, BINS[1:]):
            v = [(b - a) / (y - x) * 60 / 1.852 for x, y in ((at(c, a), at(c, b)) for c in all) if x is not None and y is not None and y > x]
            if len(v) > 4: q = S.quantiles(v, n=10); print(f'  {a:5} to {b:<4} km  {len(v):4} ships  {q[4]:5.1f} knots, {q[0]:.1f} to {q[8]:.1f}')
