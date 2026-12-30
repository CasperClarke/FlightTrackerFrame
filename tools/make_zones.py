"""Writes assets/zones.bin: which time zone each place on earth is in, and what its clocks do until 2037.

    pip install timezonefinder tzdata
    python tools/make_zones.py

The frame can't rely on Android for this: Android 6 has the rules of 2016, and no map. The borders are those of the
timezone-boundary-builder project, made from OpenStreetMap (Open Database License); the rules are the tz database's.
Run it again when a country changes its clocks (https://www.iana.org/time-zones), with both packages updated.

The file, all numbers big endian:
    u16 how many clocks, then for each: u8 how many names, the zones' names (u8 length, ASCII); u16 how many spells, and
        for each: i32 minutes since 1970 when it begins, i16 minutes east of Greenwich, what it is called (u8 length, ASCII)
    u16 rows from the north pole down, u16 cells in a row; for each row: u16 how many runs, for each run: u16 first cell, u8 clock (255: sea)
    u16 how many places the cells get wrong: i32 latitude and i32 longitude in 1/10000 degrees, u8 clock
"""
import datetime, os, struct, sys
from importlib.metadata import version
from zoneinfo import ZoneInfo
import zoneinfo
from timezonefinder import TimezoneFinder

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "assets")
CELL = 20  # To a degree.
SEA = 255
UTC = datetime.timezone.utc

# Short names that people know, and how far from Greenwich they are, in minutes. The same letters mean other things
# elsewhere (China and Cuba have a CST too), so a name only counts with its own offset. All others are shown as GMT+8.
KNOWN = {"NST": -210, "NDT": -150, "AST": -240, "ADT": -180, "EST": -300, "EDT": -240, "CST": -360, "CDT": -300, "MST": -420, "MDT": -360,
         "PST": -480, "PDT": -420, "AKST": -540, "AKDT": -480, "HST": -600, "HDT": -540, "SST": -660, "ChST": 600,
         "GMT": 0, "BST": 60, "WET": 0, "WEST": 60, "CET": 60, "CEST": 120, "EET": 120, "EEST": 180, "MSK": 180,
         "WAT": 60, "CAT": 120, "SAST": 120, "EAT": 180, "PKT": 300, "IST": 330, "HKT": 480, "JST": 540, "KST": 540,
         "AWST": 480, "ACST": 570, "ACDT": 630, "AEST": 600, "AEDT": 660, "NZST": 720, "NZDT": 780}


def called(name, minutes):
    if KNOWN.get(name) == minutes: return name
    m = abs(minutes)
    return "GMT" + ("" if m == 0 else ("+" if minutes > 0 else "-") + str(m // 60) + (":%02d" % (m % 60) if m % 60 else ""))


def spells(zone):
    """When its clocks change from 2026 on, to the minute."""
    z, out = ZoneInfo(zone), []
    def at(t):
        d = datetime.datetime.fromtimestamp(t * 60, UTC).astimezone(z)
        o = round(d.utcoffset().total_seconds() / 60)
        return o, called(d.tzname(), o)
    t, end = int(datetime.datetime(2026, 1, 1, tzinfo=UTC).timestamp()) // 60, int(datetime.datetime(2038, 1, 1, tzinfo=UTC).timestamp()) // 60
    now = at(t)
    out.append((t, *now))
    while t < end:
        n = t + 1440 * 7  # Morocco's shortest spell is a month.
        if at(n) != now:
            low, high = t, n
            while high - low > 1:
                mid = (low + high) // 2
                if at(mid) == now: low = mid
                else: high = mid
            now = at(high)
            out.append((high, *now))
        t = n
    return tuple(out)


def main():
    zoneinfo.reset_tzpath([])  # The package's rules, not this computer's.
    finder, clocks, number = TimezoneFinder(in_memory=True) if "in_memory" in TimezoneFinder.__init__.__code__.co_varnames else TimezoneFinder(), {}, {}
    def clock(lat, lon):
        zone = finder.timezone_at(lat=lat, lng=lon)
        if zone is None or zone.startswith("Etc/"): return SEA
        if zone not in number:
            s = spells(zone)
            number[zone] = clocks.setdefault(s, len(clocks))
        return number[zone]

    rows, cells, grid = 180 * CELL, 360 * CELL, []
    for r in range(rows):
        lat, runs = 90 - (r + 0.5) / CELL, []
        for x in range(cells):
            k = clock(lat, (x + 0.5) / CELL - 180)
            if not runs or runs[-1][1] != k: runs.append((x, k))
        grid.append(runs)
        if r % 200 == 0: print("row", r, file=sys.stderr)

    def cell(lat, lon):
        r, x = min(rows - 1, int((90 - lat) * CELL)), int((lon + 180) * CELL) % cells
        k = SEA
        for first, c in grid[r]:
            if first > x: break
            k = c
        return k

    wrong = {}
    places = []
    for line in open(os.path.join(ASSETS, "airports.txt"), encoding="utf-8"):
        f = line.rstrip("\n").split("\t")
        if len(f) == 7: places.append((float(f[3]), float(f[4])))
    for line in open(os.path.join(ASSETS, "liveries.txt"), encoding="utf-8"):
        f = line.rstrip("\n").split("\t")
        if line[0] == "D": places.append((float(f[2]), float(f[3])))  # The ports.
    for lat, lon in places:
        k = clock(lat, lon)
        if k != SEA and k != cell(lat, lon): wrong[round(lat * 10000), round(lon * 10000)] = k

    for zone in zoneinfo.available_timezones():  # Those a frame can be set to, under their other names too.
        if "/" in zone and not zone.startswith(("Etc/", "SystemV/", "posix", "right")) and zone not in number:
            s = spells(zone)
            if s in clocks or len(clocks) < SEA: number[zone] = clocks.setdefault(s, len(clocks))

    text = lambda s: bytes([len(s)]) + s.encode("ascii")
    out = bytearray(struct.pack(">H", len(clocks)))
    for s, k in clocks.items():
        names = sorted(z for z in number if number[z] == k)
        out += bytes([len(names)]) + b"".join(map(text, names)) + struct.pack(">H", len(s))
        for t, minutes, name in s: out += struct.pack(">ih", t, minutes) + text(name)
    out += struct.pack(">HH", rows, cells)
    for runs in grid: out += struct.pack(">H", len(runs)) + b"".join(struct.pack(">HB", *r) for r in runs)
    out += struct.pack(">H", len(wrong)) + b"".join(struct.pack(">iiB", a, b, k) for (a, b), k in sorted(wrong.items()))
    open(os.path.join(ASSETS, "zones.bin"), "wb").write(out)
    print(len(out), "bytes,", len(clocks), "clocks,", len(number), "zones,", sum(map(len, grid)), "runs,", len(wrong), "of", len(places), "places apart; tzdata", version("tzdata"))


if __name__ == "__main__": main()
