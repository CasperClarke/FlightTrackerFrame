"""Reads the calendars that ports publish of the cruise ships due there, into tools/liveries/calls.txt. For the monthly job.

    python tools/look/calendars.py            all of them; needs pdftotext (poppler-utils)
    python tools/look/calendars.py aruba      some, keeping what the file has of the others

Then make_liveries.py, which takes from calls.txt the ships that have a drawing and the next four months.
Only calendars that the port or its agent publishes itself, and whose terms don't forbid it. docs/drawings/ports.md, part 8, says which
were looked at and must not be used. One that fails or shrank by half keeps its old lines, and says so.
"""
import datetime as D, html, json, os, re, subprocess, sys, tempfile, time, urllib.request
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'liveries', 'calls.txt')
TODAY = D.date.today()
MONTHS = 'JAN FEB MAR APR MAY JUN JUL AUG SEP OCT NOV DEC'.split()


def get(url):
    time.sleep(1)
    return urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'FlightFrame calendar reader'}), timeout=60).read()


def pdf(url, *how):
    with tempfile.NamedTemporaryFile(suffix='.pdf') as f:
        f.write(get(url)); f.flush()
        return subprocess.run(['pdftotext', *how, f.name, '-'], capture_output=True, text=True, check=True).stdout


def clock(s):
    """8:00 AM, 11.30 or 18:00 as 0800. '-' when there is none."""
    m = re.match(r'(\d{1,2})[:.](\d\d) ?([AP]M)?', s.strip())
    if not m: return '-'
    h = int(m[1]) % 12 + 12 * (m[3] == 'PM') if m[3] else int(m[1])
    if h == 24: return '2359'
    assert h < 24 and int(m[2]) < 60, s
    return '%02d%s' % (h, m[2])


def virgin_islands():
    """Two of the lists on that page: Crown Bay on Saint Thomas and Frederiksted on Saint Croix. They name the ports before and after too."""
    page = get('https://www.viport.com/schedule-cruise-ports').decode()
    for url in sorted(set(re.findall(r'https://www\.viport\.com/_files/ugd/\w+\.pdf', page))):
        for l in pdf(url, '-layout').splitlines():
            if re.search('CXL|CANCEL', l, re.I): continue
            m = re.match(r'\s*(\d+)-([A-Z][a-z]+)-(\d{4})\s+\w+\s+(AMNS|AMSS)\s+(\d+:\d\d [AP]M)\s+(\d+:\d\d [AP]M)\s+(.+?)\s{2,}\S+\s{2,}(.+?)\s{2,}(.+?)\s*$', l)
            if m: yield 'VISTT', D.date(int(m[3]), MONTHS.index(m[2][:3].upper()) + 1, int(m[1])), clock(m[5]), clock(m[6]), m[7], m[8], m[9]; continue
            m = re.match(r'\s*(\d+)/(\d+)/(\d{4})\s+\w+\s+FSTED(?: [NS]B\*)?\s+(\d+:\d\d)\s+(\d+:\d\d)\s+(.+?)\s{2,}(\S+)\s+(\S+)', l)
            if m: yield 'VISTX', D.date(int(m[3]), int(m[1]), int(m[2])), clock(m[4]), clock(m[5]), m[6], m[7], m[8]


def global_ports(code, host, site):
    """Nassau and San Juan show ten calls at a time."""
    seen = set()
    for i in range(0, 1500, 10):
        t = get('https://%s/wp-content/themes/mbcglobalports/includes/api/schedule.php?site_id=%d&startIndex=%d&param2=%s&param4=%s' % (host, site, i, TODAY, TODAY + D.timedelta(150))).decode()
        t = re.sub(r'(\| ?)+', '|', re.sub(r'\s+', ' ', html.unescape(re.sub('<[^>]+>', '|', t))))
        new = set(re.findall(r'Arrival\|(\d+ \w+ \d{4}) ?\|(\d\d:\d\d)\|Departure\|(\d+ \w+ \d{4}) ?\|(\d\d:\d\d)\|Ship\|([^|]+)\|', t)) - seen
        if not new: break
        seen |= new
        for a, at, b, to, ship in new:
            a, b = (D.datetime.strptime(x, '%d %b %Y').date() for x in (a, b))
            yield code, a, clock(at), clock(to) + ('+%d' % (b - a).days if b > a else ''), ship, '', ''


def nassau(): return global_ports('BSNAS', 'nassaucruiseport.com', 30)
def san_juan(): return global_ports('USSJU', 'sanjuancruiseport.com', 40)


def aruba():
    page = get('https://www.arubaports.com/main/cruiseship-schedules/').decode()
    for url in sorted(set(re.findall(r'https://www\.arubaports\.com/[^"]*?\.pdf', page))):
        up = re.search(r'/uploads/(\d{4})/', url)
        if up and int(up[1]) < TODAY.year - 1: continue  # The page keeps those of years past.
        day = None; t = pdf(url, '-layout')
        m = re.search(r'\b(%s)\w* (20\d\d)' % '|'.join(MONTHS), t.upper())
        if not m: continue
        for l in t.splitlines():
            m2 = re.match(r'\s*(?:(?:SUN|MON|TUE|WED|THU|FRI|SAT)\w*\s+(\d\d?))?\s+(.+?)\s{2,}(\d\d?[.:]\d\d|\*+)\s+(\d\d?[.:]\d\d|\*+)', l)
            if not m2: continue
            if m2[1]: day = int(m2[1])
            if day and 'DEPT' not in m2[2]: yield 'AWORJ', D.date(int(m[2]), MONTHS.index(m[1]) + 1, day), clock(m2[3]), clock(m2[4]), m2[2], '', ''


ALASKA = dict(JNU='USJNU', KTN='USKTN', SKG='USSGY', SIT='USSIT', ISP='USICY', WHT='USWHT', SEW='USSWD', SEA='USSEA', VAN='CAVAN', LAX='USLAX')
SIGHTS = dict(GB='*glacier-bay', HUB='*hubbard', TA='*tracy-arm', END='*tracy-arm', CFJ='*college-fjord')  # No ports: ice that ships go to see. Passes of ship_scenes.py.
def alaska():
    """The ships' agents there: a sheet for each week, a column for each day, two lines for each call. Seattle and Vancouver are in it, and the days at the glaciers."""
    page = get('https://claalaska.com/?page_id=1250').decode()
    x = pdf(re.search(r'https://claalaska\.com/[^"]*All-Ports-All-Vessels-\d{4}\.pdf', page)[0], '-bbox')
    for sheet in x.split('<page ')[2:]:
        words = [(float(a), float(b), html.unescape(w)) for a, b, w in re.findall(r'xMin="([\d.]+)" yMin="([\d.]+)"[^>]*>([^<]*)<', sheet)]
        year = int(re.search(r'Calendar.*?for.*?>(\d{4})<', sheet, re.S)[1])
        rows = {}
        for a, b, w in words:
            if w != '-': rows.setdefault(round(b), []).append((a, w))
        rows = [sorted(rows[k]) for k in sorted(rows)]
        cut = next((r for r in rows if sum(w.rstrip(',') in ('Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday') for _, w in r) == 7), None)
        if not cut: continue
        left = [a for a, w in cut if w.rstrip(',').endswith('day')]
        cells = lambda r: [' '.join(w for a, w in r if left[i] - 3 <= a < (left + [9999])[i + 1] - 3) for i in range(7)]
        days = [D.datetime.strptime(c.split(', ')[1] + ' %d' % year, '%B %d %Y').date() for c in cells(cut)]
        open_ = [None] * 7
        for r in rows[rows.index(cut) + 1:]:
            for i, c in enumerate(cells(r)):
                m = re.match(r'(\d\d:\d\d) ?(\d\d:\d\d)?$', c)
                if m and open_[i]:  # One time alone: on the left it arrives, on the right it leaves.
                    port, ship = open_[i]; open_[i] = None
                    late = not m[2] and min(a for a, w in r if a >= left[i] - 3) - left[i] > 25
                    where = ALASKA.get(port) or SIGHTS.get(port)
                    if where: yield where, days[i], '-' if late else clock(m[1]), clock(m[1] if late else m[2] or ''), ship, '', ''
                else:
                    n = re.match(r'([A-Z]{2,3}) ([A-Z].+)$', c)
                    if n: open_[i] = n[1], n[2]


def san_diego():
    """Days only. The site is in the public domain."""
    page = get('https://www.portofsandiego.org/experiences/plan-your-cruise').decode()
    for l in pdf(re.search(r'https://[^"]*Cruise-Schedule\.pdf', page)[0], '-layout').splitlines():
        m = re.match(r'\s*(\d+)/(\d+)/(\d\d)\s+(.+?)\s{2,}', l)
        if m: yield 'USSAN', D.date(2000 + int(m[3]), int(m[1]), int(m[2])), '-', '-', m[4], '', ''


def galveston():
    """Days only: when each cruise begins, and when it ends. The page's own calendar asks for a month, but a year is one question too."""
    for e in json.loads(get('https://www.portofgalveston.com/wp-admin/admin-ajax.php?action=meeting_calender&start=%s&end=%s' % (TODAY - D.timedelta(20), TODAY + D.timedelta(400)))):
        ship, text = (html.unescape(re.sub('<[^>]+>', '', s)).strip() for s in (e['title'], e['content']))
        line = html.unescape(re.findall('<h3>(.*?)</h3>', e['content'])[0]).strip().upper()
        day = D.date.fromisoformat(e['start'][:10])
        if line in ('CARNIVAL', 'MSC', 'NORWEGIAN', 'DISNEY') and not ship.upper().startswith(line): ship = line + ' ' + ship
        yield 'USGLS', day, '-', '-', ship, '', ''
        m = re.search(r'to\s+\w+ (\w{3}) (\d+)', text)
        if m:  # The year there is the one it begins in.
            end = D.date(day.year, MONTHS.index(m[1].upper()) + 1, int(m[2]))
            if end < day: end = end.replace(year=day.year + 1)
            if (end - day).days < 40: yield 'USGLS', end, '-', '-', ship, '', ''


def san_francisco():
    """A year in one PDF. The page that links to it refuses programs, the file doesn't: put a new one's address here (search the web for "2028 San Francisco cruise schedule pdf sfport")."""
    for l in pdf('https://www.sfport.com/files/2026-08/2027_san_francisco_cruise_schedule_8-13-26.pdf', '-layout').splitlines():
        day, at = r'([A-Z][a-z]{2})-(\d\d)-(\d{4})', r'(\d+:\d\d [AP]M)?'
        m = re.match(r'\s*\d+\s+(.+?)\s{2,}\w+day\s+%s\s+%s\s+(.*?)\s*\b\w+day\s+%s\s+%s\s+(.*?)\s*Pier' % (day, at, day, at), l)
        if not m: continue
        a, b = (D.date(int(m[i + 2]), MONTHS.index(m[i].upper()) + 1, int(m[i + 1])) for i in (2, 7))
        yield 'USSFO', a, clock(m[5] or ''), clock(m[10] or '') + ('+%d' % (b - a).days if b > a else ''), m[1], m[6].replace('N/A', ''), m[11].replace('N/A', '')


def cozumel():
    """All piers there and the anchorage, from the state's port authority. It knows only about ten days ahead, but also what was called off (red)."""
    for i in range(3):
        m = TODAY.month - 1 + i
        t = get('https://servicios.apiqroo.com.mx/programacion/controller.php?anio=%d&mes=%02d&status=0&doAction=arribos.history.get' % (TODAY.year + m // 12, m % 12 + 1)).decode()
        for row in re.findall(r'<tr id="tr-id-.*?</tr>', t, re.S):
            c = [html.unescape(re.sub('<[^>]+>', '', x)).strip() for x in re.findall(r'<td>(.*?)</td>', row, re.S)]
            if 'circle_red' in row: continue
            a, b = clock(c[4]), clock(c[5])
            yield 'MXCZM', D.datetime.strptime(c[3], '%d/%m/%Y').date(), a, b + ('+1' if '-' not in (a, b) and b < a else ''), re.sub(r'^M/?[SVY]\.? ', '', c[2]), '', ''


ALL = dict(virgin_islands=virgin_islands, nassau=nassau, san_juan=san_juan, aruba=aruba, alaska=alaska, san_diego=san_diego, galveston=galveston, san_francisco=san_francisco, cozumel=cozumel)


def main(which):
    had = {}
    if os.path.exists(OUT):
        for l in open(OUT, encoding='utf-8'):
            if '|' in l and l[0] != '#': had.setdefault(l.split('|')[0], []).append(l.rstrip('\n'))
    for name in which:
        try: got = sorted({'|'.join((name, c, str(d), a, b, ' '.join(s.upper().split()), f.strip(), t.strip())) for c, d, a, b, s, f, t in ALL[name]() if d >= TODAY})
        except Exception as e: print('%-15s FAILED, old lines kept: %s' % (name, repr(e)[:150])); continue
        old = [l for l in had.get(name, []) if l.split('|')[2] >= str(TODAY)]
        if len(got) < len(old) / 2 or not got: print('%-15s only %d calls, had %d: old lines kept. Look at the page.' % (name, len(got), len(old))); continue
        had[name] = got
        print('%-15s %4d calls, %3d ships, until %s' % (name, len(got), len({l.split('|')[5] for l in got}), max(l.split('|')[2] for l in got)))
    with open(OUT, 'w', encoding='utf-8', newline='\n') as f:
        f.write('# Made by tools/look/calendars.py on %s. calendar|port|day|arrives|leaves|ship|port before|port after; local time, - when not known\n' % TODAY)
        for name in ALL: f.writelines(l + '\n' for l in had.get(name, []))


if __name__ == '__main__': main(sys.argv[1:] or ALL)
