"""Builds assets/airports.txt from OurAirports (public domain).

Usage: python tools/make_airports.py [airports.csv]

One airport a line: kind, code, IATA code, latitude, longitude, elevation in feet, place. Kind is L, M or S by size,
or N for a medium one without airline service; small ones with it count as M.
"""
import csv
import io
import os
import sys
import urllib.request

URL = "https://davidmegginson.github.io/ourairports-data/airports.csv"
if len(sys.argv) > 1:
    text = open(sys.argv[1], encoding="utf-8").read()
else:
    request = urllib.request.Request(URL, headers={"User-Agent": "FlightFrame/1.0"})
    text = urllib.request.urlopen(request, timeout=120).read().decode("utf-8")
KIND = {"large_airport": "L", "medium_airport": "M", "small_airport": "S"}
rows = []
for r in csv.DictReader(io.StringIO(text)):
    kind = KIND.get(r["type"])
    if not kind:
        continue
    if kind == "S" and r["scheduled_service"] == "yes":
        kind = "M"
    elif kind == "M" and r["scheduled_service"] != "yes":
        kind = "N"
    place = (r["municipality"] or r["name"]).split("(")[0].split(",")[0].split("/")[0].strip()[:28]
    code = r["icao_code"] or r["gps_code"] or r["ident"]
    if kind == "S" and r["local_code"]:
        code = r["local_code"]  # What pilots call a small field in the US, like 1C5.
    rows.append((kind, code, r["iata_code"], "%.4f" % float(r["latitude_deg"]), "%.4f" % float(r["longitude_deg"]),
                 r["elevation_ft"] or "0", place))
rows.sort(key=lambda r: "LMNS".index(r[0]))
path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "assets", "airports.txt")
with open(path, "w", encoding="utf-8", newline="\n") as f:
    f.writelines("\t".join(r) + "\n" for r in rows)
print("%d airports, %d KB" % (len(rows), os.path.getsize(path) // 1024))
