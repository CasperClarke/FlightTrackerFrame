"""Pretend services for an app built with `tools/build.sh emulator pretend`: busy airspace that is the same every time, and no load on the free services.

    python3 tools/sim/traffic.py [aircraft]      how many are within 60 miles of wherever the map is (default 120); stop it with Ctrl+C

Everything is made up. Aircraft fly in straight lines around any place that is asked about; N123TS crosses the USA all day, to try following with.
Norwegian Sun is in the Gatun Locks of the Panama Canal, in a thunderstorm: search for it to see a picture with everything that moves.
Map pictures are noise, and everything else (other ships, launches, names) is answered with 404, as if it were down. Listens on port 8099, and the emulator reaches it as 10.0.2.2.
"""
import http.server, json, math, random, re, struct, sys, time, zlib

MANY = int(sys.argv[1]) if len(sys.argv) > 1 else 120
TYPES = [("A320", "AAL"), ("B738", "DAL"), ("E75L", "RPA"), ("CRJ9", "EDV"), ("B77W", "UAL"), ("C172", ""), ("A21N", "JBU"), ("B407", "")]
START = time.time()
PLACES = [(40.64, -73.78), (41.98, -87.90), (39.86, -104.67), (33.94, -118.41), (37.62, -122.38), (47.45, -122.31), (44.88, -93.22), (33.64, -84.43)]
LEG = 2700  # seconds from one to the next


def picture(seed):
    """A 256 x 256 PNG of 8 x 8 blocks in muted greens."""
    r = random.Random(seed % 40)
    rows = []
    for _ in range(32):
        line = b"\0" + b"".join(bytes((r.randrange(20, 60), r.randrange(45, 90), r.randrange(25, 60))) * 8 for _ in range(32))
        rows += [line] * 8
    part = lambda kind, data: struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    return b"\x89PNG\r\n\x1a\n" + part(b"IHDR", struct.pack(">IIBBBBB", 256, 256, 8, 2, 0, 0, 0)) + part(b"IDAT", zlib.compress(b"".join(rows))) + part(b"IEND", b"")


PICTURES = [picture(i) for i in range(40)]


def plane(hex_, reg, call, kind, lat, lon, alt, knots, track, climb=0):
    return {"hex": hex_, "r": reg, "flight": call, "t": kind, "lat": lat, "lon": lon, "alt_baro": alt, "gs": knots, "track": track, "baro_rate": climb, "seen": 0.1, "seen_pos": 0.2, "category": "A3", "squawk": "1200"}


def traveler():
    t = time.time() - START
    a, b = PLACES[int(t / LEG) % len(PLACES)], PLACES[(int(t / LEG) + 1) % len(PLACES)]
    f = min(1, max(0, t % LEG / LEG * 1.1 - 0.05))
    miles = math.hypot((b[0] - a[0]) * 60, (b[1] - a[1]) * 46)
    ground = f in (0, 1)
    return plane("a05f7e", "N123TS", "N123TS", "GLF5", a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, "ground" if ground else int(min(39000, min(f, 1 - f) * miles * 320 + 500)),
                 3 if ground else miles / (LEG / 1.1) * 3600, math.degrees(math.atan2((b[1] - a[1]) * 0.77, b[0] - a[0])) % 360)


def around(lat, lon, within):
    """Aircraft belong to squares of 2 degrees, so the same ones are there when the map comes back."""
    out, t = [], time.time() - START
    for y in range(round(lat / 2) - 1, round(lat / 2) + 2):
        for x in range(round(lon / 2) - 1, round(lon / 2) + 2):
            r = random.Random(y * 1000 + x)
            for i in range(MANY):
                kind, line = r.choice(TYPES)
                track, knots, far = r.uniform(0, 360), r.uniform(90, 480), r.uniform(-1, 1)
                along = ((t * knots / 3600 / 60 + r.uniform(0, 2)) % 2) - 1  # degrees from the middle, and in again on the other side
                a = math.radians(track)
                la, lo = y * 2 + along * math.cos(a) - far * math.sin(a), x * 2 + (along * math.sin(a) + far * math.cos(a)) / max(0.2, math.cos(math.radians(y * 2)))
                if math.hypot(la - lat, (lo - lon) * math.cos(math.radians(lat))) * 60 > within:
                    continue
                n = (y * 7919 + x * 104729 + i * 31) & 0xFFFFF
                out.append(plane("%06x" % (0xB00000 + n), "", "%s%d" % (line, 100 + n % 8900) if line else "N%dXX" % (n % 900 + 100), kind, la, lo, int(r.uniform(2000, 39000)), knots, track))
    me = traveler()
    if math.hypot(me["lat"] - lat, (me["lon"] - lon) * math.cos(math.radians(lat))) * 60 < within:
        out.append(me)
    return out


class Answers(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    def do_GET(self):
        p, body = self.path, None
        spot = re.search(r"/lat/([-.\d]+)/lon/([-.\d]+)/dist/([.\d]+)", p)
        if spot:
            found = around(*map(float, spot.groups()))
        elif re.search(r"/(registration|hex|callsign|sqk|type)/", p):
            me = traveler()
            found = [me] if me["r"] in p or me["hex"] in p else []
        else:
            found = None
        if found is not None:
            body = json.dumps({"ac": found, "now": int(time.time() * 1000), "total": len(found), "msg": "No error"}).encode()
        elif "/v1/vessels" in p:
            there = {"mmsi": 311109000, "name": "NORWEGIAN SUN", "position_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "cog": 160, "heading": 160, "sog": 2, "nav_status": 0, "destination": "CRPAS"}
            body = json.dumps({"features": [{"properties": there, "geometry": {"coordinates": [-79.918, 9.2725]}}] if "311109000" in p else []}).encode()
        elif "/v1/forecast" in p and "weather_code" in p:
            body = b'{"current":{"weather_code":95,"cloud_cover":100,"wind_speed_10m":15,"wind_direction_10m":90}}'
        elif p.endswith("/planet"):
            body = b'{"tiles":["https://tiles.openfreemap.org/x/{z}/{x}/{y}.pbf"]}'
        elif p.endswith(".pbf"):
            body = b""
        elif re.search(r"gibs|maps\.eox|nationalmap", p):
            body = PICTURES[zlib.crc32(p.encode()) % 40]
        self.send_response(404 if body is None else 200)
        self.send_header("Content-Length", str(len(body or b"")))
        self.end_headers()
        self.wfile.write(body or b"")


if __name__ == "__main__":
    print("answering on port 8099")
    http.server.ThreadingHTTPServer(("0.0.0.0", 8099), Answers).serve_forever()
