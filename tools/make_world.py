"""Builds assets/world_* and night_*: the whole-earth picture, by day and with its city lights, behind the globe, and under map tiles that haven't loaded.

(No subfolder: aapt2 on Windows packs those under names Android cannot open.)

Usage: python tools/make_world.py [download-folder]      (needs Pillow)

Pictures: NASA Blue Marble and Black Marble, through GIBS. Borders and country names: Natural Earth (public domain).
"""
import json
import os
import sys
import tempfile
import urllib.request

from PIL import Image, ImageDraw, ImageEnhance

W, H, COLS, ROWS = 4096, 2048, 16, 8
GIBS = ("https://gibs.earthdata.nasa.gov/wms/epsg4326/best/wms.cgi?SERVICE=WMS&REQUEST=GetMap&VERSION=1.1.1&SRS=EPSG:4326"
        "&LAYERS=%s&STYLES=&FORMAT=image/jpeg&WIDTH=2048&HEIGHT=1024&BBOX=%d,%d,%d,%d")
NATURAL_EARTH = "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/v5.1.2/geojson/%s.geojson"
folder = sys.argv[1] if len(sys.argv) > 1 else tempfile.mkdtemp()
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "assets")


def fetch(name, url):
    path = os.path.join(folder, name)
    if not os.path.exists(path):
        request = urllib.request.Request(url, headers={"User-Agent": "FlightFrame/1.0"})
        with urllib.request.urlopen(request, timeout=120) as r, open(path, "wb") as f:
            f.write(r.read())
    return path


def geo(name):
    with open(fetch(name + ".json", NATURAL_EARTH % name), encoding="utf-8") as f:
        return json.load(f)["features"]


def picture(layer, short):
    world = Image.new("RGB", (W, H))
    for i in range(2):
        for j in range(2):
            west, south = i * 180 - 180, j * 90 - 90
            part = Image.open(fetch("%s_%d%d.jpg" % (short, i, j), GIBS % (layer, west, south, west + 180, south + 90)))
            world.paste(part, (i * 2048, (1 - j) * 1024))
    return ImageEnhance.Color(world).enhance(0.88)


# The same toning as Tiles.photo() gives the map up close.
day = ImageEnhance.Brightness(picture("BlueMarble_ShadedRelief_Bathymetry", "bm")).enhance(0.86)
night = ImageEnhance.Brightness(picture("VIIRS_Black_Marble&TIME=2016-01-01", "night")).enhance(0.8)
r, g, b = night.split()
night = Image.merge("RGB", (r, g, b.point(lambda v: v + 6)))

# Borders, drawn at double size and shrunk so they are smooth.
lines = Image.new("L", (W * 2, H * 2))
pen = ImageDraw.Draw(lines)
for name, bright in (("ne_50m_admin_1_states_provinces_lines", 70), ("ne_50m_admin_0_boundary_lines_land", 150)):
    for f in geo(name):
        g = f["geometry"]
        for line in [g["coordinates"]] if g["type"] == "LineString" else g["coordinates"]:
            pen.line([((x + 180) / 360 * W * 2, (90 - y) / 180 * H * 2) for x, y in line], fill=bright, width=3, joint="curve")
lines = lines.resize((W, H), Image.LANCZOS)
os.makedirs(out, exist_ok=True)
size = W // COLS
for world, name in ((day, "world"), (night, "night")):
    world.paste((255, 255, 255), (0, 0), lines)
    for row in range(ROWS):
        for col in range(COLS):
            world.crop((col * size, row * size, (col + 1) * size, (row + 1) * size)).save(
                os.path.join(out, "%s_%d_%d.jpg" % (name, row, col)), quality=88, subsampling=0)
    world.resize((1024, 512), Image.LANCZOS).save(os.path.join(out, name + "_small.jpg"), quality=88)

names = []
for f in geo("ne_110m_admin_0_countries"):
    p = f["properties"]
    if p["NAME_EN"] and p["LABELRANK"] <= 5:
        names.append([p["LABELRANK"], p["NAME_EN"] if len(p["NAME_EN"]) < 22 else p["NAME"], round(p["LABEL_X"], 2), round(p["LABEL_Y"], 2)])
names.sort(key=lambda n: n[0])
with open(os.path.join(out, "world_countries.json"), "w", encoding="utf-8") as f:
    json.dump(names, f, ensure_ascii=False)
print("%d countries, %d KB" % (len(names), sum(os.path.getsize(os.path.join(out, x)) for x in os.listdir(out) if x.startswith(("world_", "night_"))) // 1024))
