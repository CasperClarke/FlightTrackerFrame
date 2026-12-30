"""Builds sea.bin beside it, the chart of version 1.14.0: where there is water, for the way a cruise ship is thought to take.

    python3 tools/liveries/make_sea.py ne_10m_land.geojson ne_10m_minor_islands.geojson

Both files are from Natural Earth (public domain), https://github.com/nvkelso/natural-earth-vector/tree/master/geojson.
One bit for each quarter of a degree, 1 for land, from 80 degrees north to 65 degrees south and from 180 degrees west,
the highest bit of a byte first. A square counts as land when at least 60% of it is, so narrow straits stay open.
"""
import json, os, sys
from PIL import Image, ImageDraw

FINE, WIDE, TALL, NORTH = 8, 1440, 580, 80
im = Image.new('L', (WIDE * FINE, TALL * FINE), 0)
d = ImageDraw.Draw(im)
at = lambda p: ((p[0] + 180) * 4 * FINE, (NORTH - p[1]) * 4 * FINE)
for f in sys.argv[1:]:
    for x in json.load(open(f))['features']:
        g = x['geometry']
        for poly in [g['coordinates']] if g['type'] == 'Polygon' else g['coordinates']:
            d.polygon([at(p) for p in poly[0]], fill=255)
            for hole in poly[1:]: d.polygon([at(p) for p in hole], fill=0)
small = im.resize((WIDE, TALL), Image.BOX).tobytes()
bits = bytearray(WIDE * TALL // 8)
for i, v in enumerate(small):
    if v >= 153: bits[i >> 3] |= 0x80 >> (i & 7)
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'sea.bin')
open(out, 'wb').write(bits)
print(len(bits), 'bytes,', sum(bin(b).count('1') for b in bits) * 100 // (WIDE * TALL), '% land')
