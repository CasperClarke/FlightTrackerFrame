"""Makes assets/lands.bin: what the land looks like, all over the world, for the picture behind an aircraft on its card (PlaneScene, Lands).

    python tools/make_lands.py FOLDER [map.png]       gets about 65 MB into FOLDER the first time. Needs Pillow and numpy

A square is a quarter of a degree. Its kinds: w water, c coast, m mountains, h hills, f forest, p farmland, d desert, u city, i ice. From Natural Earth (public
domain: land, lakes, cities, glaciers, and the colors of its land cover picture) and the heights of Mapzen's terrain tiles on AWS (their sources are named in the README).
The file: for each of the 720 rows from north to south the number of its bytes (two bytes, the larger part first), then the rows. A byte is the kind times 16, plus how
many more such squares follow it, up to 15.
"""
import glob, json, os, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw
Image.MAX_IMAGE_PIXELS = None
KINDS = 'wcmhfpdui'; W, H, FINE = 1440, 720, 4

def get(folder):
    os.makedirs(folder + '/e', exist_ok=True); want = []
    for f in ('ne_50m_land', 'ne_50m_lakes', 'ne_50m_urban_areas', 'ne_50m_glaciated_areas'): want.append(('https://raw.githubusercontent.com/nvkelso/natural-earth-vector/master/geojson/%s.geojson' % f, f + '.json'))
    want.append(('https://naturalearth.s3.amazonaws.com/50m_raster/NE2_50M_SR.zip', 'ne2.zip'))
    want += [('https://elevation-tiles-prod.s3.amazonaws.com/terrarium/5/%d/%d.png' % (x, y), 'e/%d_%d.png' % (x, y)) for x in range(32) for y in range(32)]
    want = [(u, folder + '/' + f) for u, f in want if not os.path.exists(folder + '/' + f)]
    if want:
        with open(folder + '/list.txt', 'w') as o: o.write(''.join('url = "%s"\noutput = "%s"\n' % w for w in want))
        subprocess.run(['curl', '-sf', '-Z', '--parallel-max', '12', '-K', folder + '/list.txt'], check=True)
    if not glob.glob(folder + '/ne2/**/*.tif', recursive=True): subprocess.run(['unzip', '-qo', folder + '/ne2.zip', '-d', folder + '/ne2'], check=True)

def share(folder, name, keep=lambda p: True):
    """How much of each square lies in these areas, from 0 to 1."""
    im = Image.new('L', (W * FINE, H * FINE)); d = ImageDraw.Draw(im)
    for f in json.load(open('%s/%s.json' % (folder, name), encoding='utf-8'))['features']:
        g = f['geometry']
        if not g or not keep({k.lower(): v for k, v in f['properties'].items()}): continue
        for poly in (g['coordinates'] if g['type'] == 'MultiPolygon' else [g['coordinates']]):
            for i, ring in enumerate(poly): d.polygon([((p[0] + 180) * 4 * FINE, (90 - p[1]) * 4 * FINE) for p in ring], fill=0 if i else 255)
    return np.asarray(im, float).reshape(H, FINE, W, FINE).mean((1, 3)) / 255

def relief(folder):
    """How far apart high and low lie in each square, in meters."""
    n = 32 * 256; z = np.zeros((n, n), np.float32)
    for x in range(32):
        for y in range(32):
            a = np.asarray(Image.open('%s/e/%d_%d.png' % (folder, x, y)).convert('RGB'), np.float32); z[y * 256:y * 256 + 256, x * 256:x * 256 + 256] = a[..., 0] * 256 + a[..., 1] + a[..., 2] / 256 - 32768
    z = np.maximum(z, 0); out = np.zeros((H, W), np.float32)
    to = lambda lat: (1 - np.arcsinh(np.tan(np.radians(np.clip(lat, -85, 85)))) / np.pi) / 2 * n
    for r in range(H):
        lat = 90 - (r + .5) / 4
        if abs(lat) > 84.5: continue
        half = max(2, int(round(.14 / 360 * n / np.cos(np.radians(lat))))); m = int(to(lat)); rows = z[max(0, m - half):m + half + 1]
        cols = ((np.arange(W) + .5) * n / W).astype(int)[:, None] + np.arange(-3, 4)
        out[r] = np.diff(np.percentile(rows[:, cols % n].transpose(1, 0, 2).reshape(W, -1), (10, 90), axis=1), axis=0)[0]
    return out

def near(a): return np.any([np.roll(np.roll(a, i, 0), j, 1) for i in (-1, 0, 1) for j in (-1, 0, 1)], 0)

def kinds(folder):
    land, lake = share(folder, 'ne_50m_land'), share(folder, 'ne_50m_lakes', lambda p: (p.get('scalerank') or 0) <= 2)
    water = (land < .5) | (lake > .5)
    c = np.asarray(Image.open(glob.glob(folder + '/ne2/**/*.tif', recursive=True)[0]).convert('RGB').resize((W, H), Image.BOX), float); r, g, b = c[..., 0], c[..., 1], c[..., 2]
    lat = (90 - (np.arange(H) + .5) / 4)[:, None] * np.ones((1, W)); lon = ((np.arange(W) + .5) / 4 - 180)[None, :] * np.ones((H, 1)); up = relief(folder)
    europe = (lat > 36.5) & (lon > -11) & (lon < 42)
    o = np.full((H, W), 'p'); o[up > 130] = 'h'; o[g - r >= 27] = 'f'
    o[(r > g + 2) & (r - b > 11) & ~europe & (abs(lat) < 52)] = 'd'
    o[(o == 'p') & (abs(lat) > 61)] = 'h'  # No fields up there.
    o[up > 480] = 'm'; o[~water & near(water)] = 'c'; o[(share(folder, 'ne_50m_urban_areas') > .3) & ~water] = 'u'
    o[(share(folder, 'ne_50m_glaciated_areas') > .5) | (lat < -66)] = 'i'; o[water & (o != 'i')] = 'w'; o[water & (lat > -66)] = 'w'
    return o

def pack(o):
    rows = []
    for row in o:
        b = bytearray(); i = 0
        while i < W:
            n = 1
            while n < 16 and i + n < W and row[i + n] == row[i]: n += 1
            b.append(KINDS.index(row[i]) * 16 + n - 1); i += n
        rows.append(bytes(b))
    return b''.join(len(r).to_bytes(2, 'big') for r in rows) + b''.join(rows)

if __name__ == '__main__':
    get(sys.argv[1]); o = kinds(sys.argv[1]); b = pack(o)
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'lands.bin'), 'wb') as f: f.write(b)
    print(len(b), 'bytes,', ', '.join('%s %d%%' % (k, round(100 * (o == k).sum() / (o != 'w').sum())) for k in KINDS[1:]))
    if len(sys.argv) > 2:
        C = dict(zip(KINDS, ((70, 120, 160), (240, 220, 120), (130, 110, 100), (150, 190, 110), (40, 110, 60), (220, 210, 140), (225, 160, 100), (200, 40, 60), (250, 250, 255))))
        Image.fromarray(np.array([[C[k] for k in r] for r in o], np.uint8)).save(sys.argv[2])
